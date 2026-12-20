package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OldXRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "niitschneider@gmail.com"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun isBootstrappedAdmin(email: String?, emailVerified: Boolean): Boolean {
        return emailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    // --- USER PROFILE & AADHAAR KYC ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = user.displayName?.trim()?.takeIf { it.isNotBlank() }?.take(80)
                    ?: user.email?.substringBefore("@")?.take(80)
                    ?: "OldX Member"
                val safeEmail = user.email?.trim()?.takeIf { it.length >= 3 }?.take(150)
                    ?: "member@oldx.local"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "phoneVisibility" to PhoneVisibility.NONE.name,
                    "city" to "Bengaluru",
                    "state" to "Karnataka",
                    "role" to "USER",
                    "aadhaarStatus" to AadhaarStatus.UNVERIFIED.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun updateBasicProfile(
        displayName: String,
        phone: String,
        phoneVisibility: PhoneVisibility,
        city: String,
        state: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim()
            val cleanPhone = phone.trim()
            val phoneDigits = cleanPhone.filter { it.isDigit() }
            require(cleanName.length in 1..80) { "Display name must be 1 to 80 characters." }
            require(phoneDigits.length in 10..15 && cleanPhone.length in 10..20) {
                "Contact number is mandatory. Enter a valid mobile number (at least 10 digits)."
            }
            require(city.trim().length in 2..60) { "City must be 2 to 60 characters." }
            require(state.trim().length in 2..60) { "State must be 2 to 60 characters." }

            val updates = mapOf<String, Any>(
                "displayName" to cleanName,
                "phone" to cleanPhone,
                "phoneVisibility" to phoneVisibility.name,
                "city" to city.trim(),
                "state" to state.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()

            // Sync sellerPhone across the user's non-SOLD ads so visibility toggle applies immediately
            runCatching {
                val publicPhone = if (phoneVisibility == PhoneVisibility.EVERYONE) cleanPhone else ""
                val myAdsSnap = db.collection("ads")
                    .whereEqualTo("sellerId", uid)
                    .get()
                    .await()
                myAdsSnap.documents.forEach { doc ->
                    val status = doc.getString("status")
                    if (status != AdStatus.SOLD.name) {
                        doc.reference.update(
                            mapOf(
                                "sellerPhone" to publicPhone,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitAadhaarKyc(
        fullName: String,
        rawAadhaarDigits: String,
        address: String,
        city: String,
        state: String,
        method: AadhaarMethod = AadhaarMethod.DIGILOCKER
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = fullName.trim()
            val cleanAddress = address.trim()
            require(cleanName.length in 2..80) { "Full name on Aadhaar must be 2 to 80 characters." }
            require(AadhaarValidator.isValidFormat(rawAadhaarDigits)) {
                "Enter a valid 12-digit Aadhaar number (cannot begin with 0 or 1)."
            }
            require(cleanAddress.length in 5..300) {
                "Enter your complete address as printed on Aadhaar (5 to 300 characters)."
            }
            require(city.trim().length in 2..60) { "Select a valid city." }
            require(state.trim().length in 2..60) { "Select a valid state." }

            val sanitized = AadhaarValidator.sanitizeDigits(rawAadhaarDigits)
            val last4 = sanitized.takeLast(4)
            val sha256Hash = AadhaarValidator.computeSaltedSha256(sanitized, uid)

            val updates = mapOf(
                "aadhaarStatus" to AadhaarStatus.PENDING.name,
                "aadhaarLast4" to last4,
                "aadhaarHash" to sha256Hash,
                "aadhaarFullName" to cleanName,
                "aadhaarAddress" to cleanAddress,
                "aadhaarMethod" to method.name,
                "aadhaarCity" to city.trim(),
                "aadhaarState" to state.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CLASSIFIED ADS ---

    fun observePublishedAds(): Flow<List<ClassifiedAd>> = flow {
        val uid = requireUserId()
        val path = "ads"
        emitAll(
            db.collection("ads")
                .whereEqualTo("status", AdStatus.PUBLISHED.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ClassifiedAd::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMyAds(userId: String): Flow<List<ClassifiedAd>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "ads"
        emitAll(
            db.collection("ads")
                .whereEqualTo("sellerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ClassifiedAd::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createAd(
        sellerProfile: UserProfile,
        title: String,
        description: String,
        category: AdCategory,
        condition: AdCondition,
        priceInr: Long,
        negotiable: Boolean,
        city: String,
        locality: String,
        state: String,
        latitude: Double,
        longitude: Double,
        imageBase64: String?
    ): Result<String> {
        var path = "ads"
        return try {
            val uid = requireUserId()
            check(sellerProfile.parsedAadhaarStatus == AadhaarStatus.VERIFIED) {
                "Government Aadhaar verification is required before posting ads."
            }
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanCity = city.trim()
            val cleanLocality = locality.trim()
            val cleanState = state.trim()
            require(cleanTitle.length in 3..100) { "Title must be between 3 and 100 characters." }
            require(cleanDesc.length in 10..1500) { "Description must be between 10 and 1500 characters." }
            require(priceInr in 1L..100_000_000L) { "Price must be between ₹1 and ₹10,00,00,000." }
            require(cleanCity.length in 2..60) { "City must be 2 to 60 characters." }
            require(cleanLocality.length in 2..80) { "Locality must be 2 to 80 characters." }
            require(cleanState.length in 2..60) { "State must be 2 to 60 characters." }
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0) { "Invalid coordinates." }

            val docRef = db.collection("ads").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("sellerId", uid)
                put("sellerName", sellerProfile.displayName.ifBlank { "Verified Seller" }.take(80))
                val visiblePhone = sellerProfile.phone?.trim()?.takeIf {
                    it.length in 10..20 && sellerProfile.parsedPhoneVisibility == PhoneVisibility.EVERYONE
                }
                if (visiblePhone != null) {
                    put("sellerPhone", visiblePhone)
                }
                put("sellerVerified", true)
                put("title", cleanTitle)
                put("description", cleanDesc)
                put("category", category.name)
                put("condition", condition.name)
                put("priceInr", priceInr)
                put("negotiable", negotiable)
                put("city", cleanCity)
                put("locality", cleanLocality)
                put("state", cleanState)
                put("latitude", latitude)
                put("longitude", longitude)
                if (!imageBase64.isNullOrBlank() && imageBase64.length <= 160_000) {
                    put("imageBase64", imageBase64)
                }
                put("status", AdStatus.PENDING_APPROVAL.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAdAsSold(adId: String): Result<Unit> {
        val path = "ads/$adId"
        return try {
            requireUserId()
            require(adId.isNotBlank()) { "Ad ID cannot be blank" }
            db.collection("ads").document(adId).update(
                mapOf(
                    "status" to AdStatus.SOLD.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAd(adId: String): Result<Unit> {
        val path = "ads/$adId"
        return try {
            requireUserId()
            require(adId.isNotBlank()) { "Ad ID cannot be blank" }
            db.collection("ads").document(adId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- FAVORITES ---

    fun observeFavoriteIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/favorites"
        emitAll(
            db.collection("users").document(uid).collection("favorites")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun toggleFavorite(adId: String, currentlyFavorite: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favorites/$adId"
        return try {
            require(adId.isNotBlank()) { "Ad ID cannot be blank" }
            val ref = db.collection("users").document(uid).collection("favorites").document(adId)
            if (currentlyFavorite) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "adId" to adId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlyFavorite) OperationType.DELETE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- REAL-TIME SECURE CHAT ---

    fun observeMyChats(userId: String): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeChatMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun getOrCreateChat(ad: ClassifiedAd, buyerProfile: UserProfile): Result<String> {
        val buyerUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val chatId = "${ad.id}_$buyerUid"
        val path = "chats/$chatId"
        return try {
            require(ad.id.isNotBlank()) { "Invalid ad" }
            require(ad.sellerId != buyerUid) { "You cannot start a chat on your own listing." }
            require(ad.parsedStatus == AdStatus.PUBLISHED) { "Chats can only be started on live published ads." }

            val chatRef = db.collection("chats").document(chatId)
            val existing = chatRef.get().await()
            if (!existing.exists()) {
                val participants = listOf(buyerUid, ad.sellerId)
                val initialText = "Hi ${ad.sellerName}, is \"${ad.title}\" still available?"
                val chatPayload = mapOf(
                    "adId" to ad.id,
                    "adTitle" to ad.title.take(100),
                    "adPriceInr" to ad.priceInr,
                    "adCity" to ad.city.take(60),
                    "buyerId" to buyerUid,
                    "buyerName" to buyerProfile.displayName.ifBlank { "OldX Buyer" }.take(80),
                    "sellerId" to ad.sellerId,
                    "sellerName" to ad.sellerName.ifBlank { "Verified Seller" }.take(80),
                    "participantIds" to participants,
                    "lastMessage" to initialText.take(1000),
                    "lastSenderId" to buyerUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chatRef.set(chatPayload).await()

                val msgRef = chatRef.collection("messages").document()
                val msgPayload = mapOf(
                    "chatId" to chatId,
                    "senderId" to buyerUid,
                    "senderName" to buyerProfile.displayName.ifBlank { "OldX Buyer" }.take(80),
                    "text" to initialText.take(1000),
                    "participantIds" to participants,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                msgRef.set(msgPayload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chat: ChatThread,
        senderName: String,
        text: String,
        offerAmountInr: Long? = null,
        flaggedAbusive: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/${chat.id}/messages"
        return try {
            val cleanText = text.trim()
            require(cleanText.length in 1..1000) { "Message must be between 1 and 1000 characters." }
            if (offerAmountInr != null) {
                require(offerAmountInr in 1L..100_000_000L) { "Offer amount must be positive." }
            }
            require(uid in chat.participantIds) { "You are not a participant in this chat." }

            val chatRef = db.collection("chats").document(chat.id)
            val msgRef = chatRef.collection("messages").document()
            val msgPayload = buildMap<String, Any> {
                put("chatId", chat.id)
                put("senderId", uid)
                put("senderName", senderName.ifBlank { "OldX User" }.take(80))
                put("text", cleanText)
                if (offerAmountInr != null) put("offerAmountInr", offerAmountInr)
                if (flaggedAbusive) put("flaggedAbusive", true)
                put("participantIds", chat.participantIds)
                put("createdAt", FieldValue.serverTimestamp())
            }
            msgRef.set(msgPayload).await()

            val preview = if (offerAmountInr != null) {
                "Offer ${InrFormatter.format(offerAmountInr)}: $cleanText"
            } else {
                cleanText
            }.take(1000)

            chatRef.update(
                mapOf(
                    "lastMessage" to preview,
                    "lastSenderId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN MODERATION BACKEND ---

    fun observePendingAds(): Flow<List<ClassifiedAd>> = flow {
        val uid = requireUserId()
        val path = "ads"
        emitAll(
            db.collection("ads")
                .whereEqualTo("status", AdStatus.PENDING_APPROVAL.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ClassifiedAd::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePendingKycUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .whereEqualTo("aadhaarStatus", AadhaarStatus.PENDING.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun reviewAd(
        adId: String,
        approve: Boolean,
        rejectionReason: String? = null
    ): Result<Unit> {
        val adminUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "ads/$adId"
        return try {
            require(adId.isNotBlank()) { "Ad ID required" }
            val nextStatus = if (approve) AdStatus.PUBLISHED.name else AdStatus.REJECTED.name
            val cleanReason = rejectionReason?.trim()?.take(300)
            val updates = buildMap<String, Any> {
                put("status", nextStatus)
                put("reviewedBy", adminUid)
                if (!approve && !cleanReason.isNullOrBlank()) {
                    put("rejectionReason", cleanReason)
                } else if (approve) {
                    put("rejectionReason", "")
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("ads").document(adId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewKyc(
        targetUserId: String,
        approve: Boolean,
        rejectionReason: String? = null
    ): Result<Unit> {
        val adminUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$targetUserId"
        return try {
            require(targetUserId.isNotBlank()) { "User ID required" }
            val nextStatus = if (approve) AadhaarStatus.VERIFIED.name else AadhaarStatus.REJECTED.name
            val cleanReason = rejectionReason?.trim()?.take(300)
            val updates = buildMap<String, Any> {
                put("aadhaarStatus", nextStatus)
                put("aadhaarVerifiedBy", adminUid)
                if (!approve && !cleanReason.isNullOrBlank()) {
                    put("aadhaarRejectionReason", cleanReason)
                } else if (approve) {
                    put("aadhaarRejectionReason", "")
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(targetUserId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SAFETY REPORTS & ABUSIVE LANGUAGE ALERTS ---

    suspend fun createSafetyReport(
        type: ReportType,
        reporterName: String,
        targetUserId: String,
        targetUserName: String,
        reason: ReportReason,
        details: String,
        adId: String? = null,
        adTitle: String? = null,
        chatId: String? = null,
        flaggedExcerpt: String? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        var path = "reports"
        return try {
            require(targetUserId.isNotBlank()) { "Target user required." }
            if (type != ReportType.ABUSE_ALERT) {
                require(targetUserId != uid) { "You cannot report your own account." }
            }
            val cleanDetails = details.trim()
            require(cleanDetails.length in 3..600) { "Please provide at least 3 characters explaining the issue." }
            val severity = if (type == ReportType.ABUSE_ALERT || reason == ReportReason.ABUSIVE_LANGUAGE || reason == ReportReason.HARASSMENT) {
                "HIGH"
            } else {
                "NORMAL"
            }

            val docRef = db.collection("reports").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("type", type.name)
                put("severity", severity)
                put("reporterId", uid)
                put("reporterName", reporterName.ifBlank { "OldX User" }.take(80))
                put("targetUserId", targetUserId.take(128))
                put("targetUserName", targetUserName.ifBlank { "OldX Member" }.take(80))
                if (!adId.isNullOrBlank()) put("adId", adId.take(128))
                if (!adTitle.isNullOrBlank()) put("adTitle", adTitle.take(100))
                if (!chatId.isNullOrBlank()) put("chatId", chatId.take(128))
                put("reason", reason.name)
                put("details", cleanDetails)
                if (!flaggedExcerpt.isNullOrBlank()) put("flaggedExcerpt", flaggedExcerpt.trim().take(500))
                put("status", ReportStatus.OPEN.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAllReports(): Flow<List<SafetyReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<SafetyReport> { it.parsedStatus != ReportStatus.OPEN }
                                .thenBy { !it.isHighSeverity }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun updateReportStatus(
        reportId: String,
        status: ReportStatus,
        adminActionNote: String? = null
    ): Result<Unit> {
        val adminUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "reports/$reportId"
        return try {
            require(reportId.isNotBlank()) { "Report ID required" }
            val updates = buildMap<String, Any> {
                put("status", status.name)
                put("reviewedBy", adminUid)
                if (!adminActionNote.isNullOrBlank()) {
                    put("adminActionNote", adminActionNote.trim().take(300))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("reports").document(reportId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- USER BLOCKLIST ---

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/blockedUsers"
        emitAll(
            db.collection("users").document(uid).collection("blockedUsers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun blockUser(
        targetUserId: String,
        targetUserName: String,
        reason: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/blockedUsers/$targetUserId"
        return try {
            require(targetUserId.isNotBlank() && targetUserId != uid) { "Cannot block yourself." }
            val payload = buildMap<String, Any> {
                put("blockedUserId", targetUserId.take(128))
                put("blockedUserName", targetUserName.ifBlank { "OldX Member" }.take(80))
                if (!reason.isNullOrBlank()) put("reason", reason.trim().take(200))
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid)
                .collection("blockedUsers").document(targetUserId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUserId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/blockedUsers/$targetUserId"
        return try {
            require(targetUserId.isNotBlank()) { "User ID required" }
            db.collection("users").document(uid)
                .collection("blockedUsers").document(targetUserId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN WARNINGS TO USERS ---

    fun observeMyWarnings(userId: String): Flow<List<AdminWarning>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/warnings"
        emitAll(
            db.collection("users").document(uid).collection("warnings")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminWarning::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun sendAdminWarning(
        targetUserId: String,
        severity: WarningSeverity,
        title: String,
        message: String,
        relatedReportId: String? = null
    ): Result<Unit> {
        val adminUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        var path = "users/$targetUserId/warnings"
        return try {
            require(targetUserId.isNotBlank()) { "Target user required" }
            val cleanTitle = title.trim()
            val cleanMsg = message.trim()
            require(cleanTitle.length in 3..100) { "Warning title must be 3 to 100 characters." }
            require(cleanMsg.length in 5..600) { "Warning message must be 5 to 600 characters." }

            val docRef = db.collection("users").document(targetUserId)
                .collection("warnings").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("targetUserId", targetUserId.take(128))
                put("issuedBy", adminUid)
                put("severity", severity.name)
                put("title", cleanTitle)
                put("message", cleanMsg)
                if (!relatedReportId.isNullOrBlank()) put("relatedReportId", relatedReportId.take(128))
                put("acknowledged", false)
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()

            if (!relatedReportId.isNullOrBlank()) {
                updateReportStatus(
                    reportId = relatedReportId,
                    status = ReportStatus.WARNED,
                    adminActionNote = "Issued ${severity.label}: $cleanTitle"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeWarning(warningId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/warnings/$warningId"
        return try {
            require(warningId.isNotBlank()) { "Warning ID required" }
            db.collection("users").document(uid)
                .collection("warnings").document(warningId)
                .update(mapOf("acknowledged" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfSignedIn(
        error: Throwable,
        uid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
