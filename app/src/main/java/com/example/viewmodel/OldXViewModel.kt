package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.OldXAiService
import com.example.data.AadhaarMethod
import com.example.data.AadhaarStatus
import com.example.data.AbusiveLanguageDetector
import com.example.data.AdCategory
import com.example.data.AdCondition
import com.example.data.AdminWarning
import com.example.data.AiListingSuggestion
import com.example.data.AiPhotoFeedback
import com.example.data.BlockedUser
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.ClassifiedAd
import com.example.data.ImageUtils
import com.example.data.IndiaLocationCatalog
import com.example.data.IndianCity
import com.example.data.OldXRepository
import com.example.data.PhoneVisibility
import com.example.data.ReportReason
import com.example.data.ReportStatus
import com.example.data.ReportType
import com.example.data.SafetyReport
import com.example.data.SortOption
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WarningSeverity
import com.example.location.DetectedLocation
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AiActionState<out T> {
    data object Idle : AiActionState<Nothing>
    data object Loading : AiActionState<Nothing>
    data class Success<T>(val data: T) : AiActionState<T>
    data class Error(val message: String) : AiActionState<Nothing>
}

data class MarketplaceFilters(
    val searchQuery: String = "",
    val selectedCategory: AdCategory? = null,
    val selectedState: String? = null, // null = All India
    val selectedCity: String? = null, // null = All cities in selected state or All India
    val referenceLat: Double? = null,
    val referenceLng: Double? = null,
    val detectedLocationLabel: String? = null,
    val sortOption: SortOption = SortOption.NEWEST,
    val onlyFavorites: Boolean = false
)

data class AdWithDistance(
    val ad: ClassifiedAd,
    val distanceKm: Double?
)

@OptIn(ExperimentalCoroutinesApi::class)
class OldXViewModel(
    private val repository: OldXRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val emailVerified: Boolean,
    private val aiService: OldXAiService = OldXAiService()
) : ViewModel() {

    val isAdmin: Boolean = repository.isBootstrappedAdmin(currentUserEmail, emailVerified)

    private val _filters = MutableStateFlow(MarketplaceFilters())
    val filters: StateFlow<MarketplaceFilters> = _filters.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _aiListingState = MutableStateFlow<AiActionState<AiListingSuggestion>>(AiActionState.Idle)
    val aiListingState: StateFlow<AiActionState<AiListingSuggestion>> = _aiListingState.asStateFlow()

    private val _aiPhotoFeedbackState = MutableStateFlow<AiActionState<AiPhotoFeedback>>(AiActionState.Idle)
    val aiPhotoFeedbackState: StateFlow<AiActionState<AiPhotoFeedback>> = _aiPhotoFeedbackState.asStateFlow()

    private val _aiChatRepliesState = MutableStateFlow<AiActionState<List<String>>>(AiActionState.Idle)
    val aiChatRepliesState: StateFlow<AiActionState<List<String>>> = _aiChatRepliesState.asStateFlow()

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiStateFlow("Failed to load profile")

    val publishedAdsState: StateFlow<UiState<List<ClassifiedAd>>> =
        repository.observePublishedAds()
            .toUiStateFlow("Failed to load marketplace listings")

    val myAdsState: StateFlow<UiState<List<ClassifiedAd>>> =
        repository.observeMyAds(currentUserId)
            .toUiStateFlow("Failed to load your ads")

    val favoriteIds: StateFlow<Set<String>> =
        repository.observeFavoriteIds(currentUserId)
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing favorites", firestoreError ?: error)
                emit(emptySet())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptySet()
            )

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        repository.observeMyChats(currentUserId)
            .toUiStateFlow("Failed to load conversations")

    val activeChatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatId
            .flatMapLatest { chatId ->
                if (chatId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeChatMessages(chatId, currentUserId)
                        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = unwrapFirestoreError(error)
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing chat messages", rootError)
                            emit(UiState.Error(rootError.message ?: "Failed to load messages"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val pendingAdsState: StateFlow<UiState<List<ClassifiedAd>>> =
        if (isAdmin) {
            repository.observePendingAds()
                .toUiStateFlow("Failed to load moderation queue")
        } else {
            MutableStateFlow<UiState<List<ClassifiedAd>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val pendingKycState: StateFlow<UiState<List<UserProfile>>> =
        if (isAdmin) {
            repository.observePendingKycUsers()
                .toUiStateFlow("Failed to load Aadhaar KYC queue")
        } else {
            MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        if (isAdmin) {
            repository.observeAllUsers()
                .toUiStateFlow("Failed to load users database")
        } else {
            MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val reportsState: StateFlow<UiState<List<SafetyReport>>> =
        if (isAdmin) {
            repository.observeAllReports()
                .toUiStateFlow("Failed to load safety reports")
        } else {
            MutableStateFlow<UiState<List<SafetyReport>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val blockedUsersState: StateFlow<List<BlockedUser>> =
        repository.observeBlockedUsers(currentUserId)
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing blocked users", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val blockedUserIds: StateFlow<Set<String>> =
        blockedUsersState
            .map { list -> list.map { it.blockedUserId }.toSet() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptySet()
            )

    val myWarningsState: StateFlow<List<AdminWarning>> =
        repository.observeMyWarnings(currentUserId)
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing warnings", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    /**
     * All India marketplace feed: NEVER filters out ads based on distance (km).
     * Automatically hides ads from users blocked by the current user.
     */
    val filteredAdsState: StateFlow<UiState<List<AdWithDistance>>> =
        combine(publishedAdsState, _filters, favoriteIds, blockedUserIds) { adsState, filter, favs, blocked ->
            when (adsState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> adsState
                is UiState.Success -> {
                    val refCoords = resolveReferenceCoords(filter)
                    val query = filter.searchQuery.trim().lowercase()

                    val mapped = adsState.data
                        .filter { ad -> ad.sellerId !in blocked }
                        .map { ad ->
                            val dist = refCoords?.let { (lat, lng) ->
                                IndiaLocationCatalog.haversineDistanceKm(lat, lng, ad.latitude, ad.longitude)
                            }
                            AdWithDistance(ad, dist)
                        }
                        .filter { (ad, _) ->
                            val matchesSearch = query.isBlank() ||
                                ad.title.lowercase().contains(query) ||
                                ad.description.lowercase().contains(query) ||
                                ad.locality.lowercase().contains(query) ||
                                ad.city.lowercase().contains(query) ||
                                ad.state.lowercase().contains(query)

                            val matchesCategory = filter.selectedCategory == null ||
                                ad.parsedCategory == filter.selectedCategory

                            val matchesFavorites = !filter.onlyFavorites || ad.id in favs

                            val matchesLocation = when {
                                !filter.selectedCity.isNullOrBlank() ->
                                    ad.city.equals(filter.selectedCity, ignoreCase = true)
                                !filter.selectedState.isNullOrBlank() ->
                                    ad.state.equals(filter.selectedState, ignoreCase = true)
                                else -> true // All India
                            }

                            matchesSearch && matchesCategory && matchesFavorites && matchesLocation
                        }

                    val sorted = when (filter.sortOption) {
                        SortOption.NEWEST -> mapped.sortedByDescending { it.ad.createdAt ?: Timestamp(0, 0) }
                        SortOption.NEAREST -> mapped.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
                        SortOption.PRICE_LOW_HIGH -> mapped.sortedBy { it.ad.priceInr }
                        SortOption.PRICE_HIGH_LOW -> mapped.sortedByDescending { it.ad.priceInr }
                    }
                    UiState.Success(sorted)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun bootstrapUserProfile(user: FirebaseUser) {
        viewModelScope.launch {
            repository.ensureUserProfile(user).onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Could not initialize user profile.")
            }
        }
    }

    // --- FILTER CONTROLS (ALL INDIA BY DEFAULT, NO KM EXCLUSION) ---

    fun updateSearchQuery(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun selectCategory(category: AdCategory?) {
        _filters.value = _filters.value.copy(
            selectedCategory = if (_filters.value.selectedCategory == category) null else category
        )
    }

    fun clearLocationFilterToAllIndia() {
        _filters.value = _filters.value.copy(
            selectedState = null,
            selectedCity = null
        )
    }

    fun selectStateAndCityFilter(state: String?, city: IndianCity?) {
        _filters.value = when {
            city != null -> _filters.value.copy(
                selectedState = city.state,
                selectedCity = city.name,
                referenceLat = city.latitude,
                referenceLng = city.longitude
            )
            !state.isNullOrBlank() -> {
                val firstInState = IndiaLocationCatalog.citiesForState(state).firstOrNull()
                _filters.value.copy(
                    selectedState = state,
                    selectedCity = null,
                    referenceLat = firstInState?.latitude ?: _filters.value.referenceLat,
                    referenceLng = firstInState?.longitude ?: _filters.value.referenceLng
                )
            }
            else -> _filters.value.copy(
                selectedState = null,
                selectedCity = null
            )
        }
    }

    fun applyDetectedGpsLocation(location: DetectedLocation) {
        _filters.value = _filters.value.copy(
            selectedState = null,
            selectedCity = null,
            referenceLat = location.latitude,
            referenceLng = location.longitude,
            detectedLocationLabel = "${location.locality}, ${location.city}",
            sortOption = SortOption.NEAREST
        )
        _snackbarMessages.tryEmit("Showing All India ads — sorted nearest to ${location.locality}, ${location.city}")
    }

    fun selectSortOption(option: SortOption) {
        _filters.value = _filters.value.copy(sortOption = option)
    }

    fun toggleOnlyFavorites() {
        _filters.value = _filters.value.copy(onlyFavorites = !_filters.value.onlyFavorites)
    }

    fun openChat(chatId: String?) {
        if (_activeChatId.value != chatId) {
            _aiChatRepliesState.value = AiActionState.Idle
        }
        _activeChatId.value = chatId
    }

    // --- GEMINI AI FEATURES ---

    fun generateAiAdDraft(briefNotes: String, city: String, imageBase64: String?) {
        if (briefNotes.isBlank() && imageBase64.isNullOrBlank()) {
            _snackbarMessages.tryEmit("Add a photo or short notes first so AI can draft your listing.")
            return
        }
        viewModelScope.launch {
            _aiListingState.value = AiActionState.Loading
            try {
                val bitmap = withContext(Dispatchers.Default) {
                    ImageUtils.decodeBase64Bitmap(imageBase64)
                }
                val suggestion = aiService.generateAdListing(briefNotes, city, bitmap)
                _aiListingState.value = AiActionState.Success(suggestion)
                _snackbarMessages.tryEmit("AI listing draft applied! Review and adjust before submitting.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI listing generation failed", e)
                val msg = e.localizedMessage?.take(160) ?: "AI assistant is temporarily unavailable."
                _aiListingState.value = AiActionState.Error(msg)
                _snackbarMessages.tryEmit(msg)
            }
        }
    }

    fun analyzeAdPhoto(imageBase64: String?) {
        if (imageBase64.isNullOrBlank()) {
            _snackbarMessages.tryEmit("Capture or select an item photo first.")
            return
        }
        viewModelScope.launch {
            _aiPhotoFeedbackState.value = AiActionState.Loading
            try {
                val bitmap = withContext(Dispatchers.Default) {
                    ImageUtils.decodeBase64Bitmap(imageBase64)
                } ?: throw IllegalStateException("Could not read selected photo.")
                val feedback = aiService.analyzePhotoQuality(bitmap)
                _aiPhotoFeedbackState.value = AiActionState.Success(feedback)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI photo coach failed", e)
                val msg = e.localizedMessage?.take(160) ?: "Could not analyze photo right now."
                _aiPhotoFeedbackState.value = AiActionState.Error(msg)
            }
        }
    }

    fun generateChatReplies(chat: ChatThread, recentMessages: List<ChatMessage>) {
        viewModelScope.launch {
            _aiChatRepliesState.value = AiActionState.Loading
            try {
                val isBuyer = chat.buyerId == currentUserId
                val replies = aiService.suggestChatReplies(
                    adTitle = chat.adTitle,
                    adPriceInr = chat.adPriceInr,
                    adCity = chat.adCity,
                    isBuyer = isBuyer,
                    recentMessages = recentMessages,
                    currentUserId = currentUserId
                )
                _aiChatRepliesState.value = AiActionState.Success(replies)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI chat reply generation failed", e)
                val msg = e.localizedMessage?.take(160) ?: "Could not suggest replies right now."
                _aiChatRepliesState.value = AiActionState.Error(msg)
            }
        }
    }

    fun clearAiListingState() {
        _aiListingState.value = AiActionState.Idle
    }

    fun clearAiPhotoFeedback() {
        _aiPhotoFeedbackState.value = AiActionState.Idle
    }

    fun clearAiChatReplies() {
        _aiChatRepliesState.value = AiActionState.Idle
    }

    // --- USER ACTIONS ---

    fun updateProfile(
        displayName: String,
        phone: String,
        phoneVisibility: PhoneVisibility,
        city: String,
        state: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateBasicProfile(displayName, phone, phoneVisibility, city, state)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit("Profile & contact privacy updated")
                onComplete(true)
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to update profile")
                onComplete(false)
            }
        }
    }

    fun submitAadhaarKyc(
        fullName: String,
        rawAadhaarDigits: String,
        address: String,
        city: String,
        state: String,
        method: AadhaarMethod,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.submitAadhaarKyc(fullName, rawAadhaarDigits, address, city, state, method)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit("Aadhaar KYC submitted for admin verification")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Aadhaar verification submission failed")
            }
        }
    }

    fun createAd(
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
        imageBase64: String?,
        onSuccess: () -> Unit
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        if (profile == null || profile.parsedAadhaarStatus != AadhaarStatus.VERIFIED) {
            _snackbarMessages.tryEmit("Only Government Aadhaar verified users can post ads.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createAd(
                sellerProfile = profile,
                title = title,
                description = description,
                category = category,
                condition = condition,
                priceInr = priceInr,
                negotiable = negotiable,
                city = city,
                locality = locality,
                state = state,
                latitude = latitude,
                longitude = longitude,
                imageBase64 = imageBase64
            )
            _isBusy.value = false
            result.onSuccess { createdAdId ->
                _aiListingState.value = AiActionState.Idle
                _aiPhotoFeedbackState.value = AiActionState.Idle
                // Check listing content for abusive language and highlight to Admin if flagged
                val combinedText = "$title\n$description"
                val localAbuse = AbusiveLanguageDetector.analyze(combinedText)
                if (localAbuse.isAbusive) {
                    flagAbusiveContentToAdmin(
                        senderName = profile.displayName.ifBlank { currentUserEmail.substringBefore("@") },
                        excerpt = combinedText,
                        details = "${localAbuse.summary} Detected in submitted ad listing.",
                        adId = createdAdId,
                        adTitle = title
                    )
                } else {
                    runBackgroundAiAbuseCheck(
                        senderName = profile.displayName.ifBlank { currentUserEmail.substringBefore("@") },
                        text = combinedText,
                        adId = createdAdId,
                        adTitle = title
                    )
                }
                _snackbarMessages.tryEmit("Ad submitted! It will go live once approved by an admin.")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to submit listing")
            }
        }
    }

    fun markAdAsSold(adId: String) {
        viewModelScope.launch {
            repository.markAdAsSold(adId).onSuccess {
                _snackbarMessages.tryEmit("Listing marked as Sold")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to update listing")
            }
        }
    }

    fun deleteAd(adId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAd(adId).onSuccess {
                _snackbarMessages.tryEmit("Listing deleted")
                onDeleted()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to delete listing")
            }
        }
    }

    fun toggleFavorite(adId: String) {
        val currentlyFav = adId in favoriteIds.value
        viewModelScope.launch {
            repository.toggleFavorite(adId, currentlyFav).onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Could not update saved item")
            }
        }
    }

    fun startOrOpenChat(ad: ClassifiedAd, onChatReady: (String) -> Unit) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: UserProfile(
            userId = currentUserId,
            displayName = currentUserEmail.substringBefore("@")
        )
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.getOrCreateChat(ad, profile)
            _isBusy.value = false
            result.onSuccess { chatId ->
                _activeChatId.value = chatId
                _aiChatRepliesState.value = AiActionState.Idle
                onChatReady(chatId)
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Could not open chat")
            }
        }
    }

    fun sendMessage(chat: ChatThread, text: String, offerAmountInr: Long? = null, onSent: () -> Unit = {}) {
        val otherUserId = if (chat.buyerId == currentUserId) chat.sellerId else chat.buyerId
        if (otherUserId in blockedUserIds.value) {
            _snackbarMessages.tryEmit("You have blocked this user. Unblock them to send messages.")
            return
        }
        val senderName = (userProfileState.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() }
            ?: currentUserEmail.substringBefore("@")
        val localAbuse = AbusiveLanguageDetector.analyze(text)
        viewModelScope.launch {
            val result = repository.sendMessage(
                chat = chat,
                senderName = senderName,
                text = text,
                offerAmountInr = offerAmountInr,
                flaggedAbusive = localAbuse.isAbusive
            )
            result.onSuccess {
                _aiChatRepliesState.value = AiActionState.Idle
                if (localAbuse.isAbusive) {
                    flagAbusiveContentToAdmin(
                        senderName = senderName,
                        excerpt = text,
                        details = "${localAbuse.summary} Detected in real-time chat for \"${chat.adTitle}\".",
                        adId = chat.adId.takeIf { it.isNotBlank() },
                        adTitle = chat.adTitle.takeIf { it.isNotBlank() },
                        chatId = chat.id
                    )
                    _snackbarMessages.tryEmit("Abusive language detected — this message has been highlighted to OldX Admin.")
                } else {
                    runBackgroundAiAbuseCheck(
                        senderName = senderName,
                        text = text,
                        adId = chat.adId.takeIf { it.isNotBlank() },
                        adTitle = chat.adTitle.takeIf { it.isNotBlank() },
                        chatId = chat.id
                    )
                }
                onSent()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Message failed to send")
            }
        }
    }

    // --- SAFETY: REPORT AD/USER, BLOCK/UNBLOCK, ADMIN WARNINGS ---

    fun reportAd(
        ad: ClassifiedAd,
        reason: ReportReason,
        details: String,
        onComplete: () -> Unit = {}
    ) {
        val reporterName = (userProfileState.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() }
            ?: currentUserEmail.substringBefore("@")
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createSafetyReport(
                type = ReportType.AD_REPORT,
                reporterName = reporterName,
                targetUserId = ad.sellerId,
                targetUserName = ad.sellerName,
                reason = reason,
                details = details.ifBlank { reason.label },
                adId = ad.id,
                adTitle = ad.title
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit("Ad reported to OldX Admin for review. Thank you for keeping OldX safe.")
                onComplete()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to submit report")
            }
        }
    }

    fun reportChatUser(
        chat: ChatThread,
        reason: ReportReason,
        details: String,
        flaggedExcerpt: String? = null,
        onComplete: () -> Unit = {}
    ) {
        val isBuyer = chat.buyerId == currentUserId
        val targetId = if (isBuyer) chat.sellerId else chat.buyerId
        val targetName = if (isBuyer) chat.sellerName else chat.buyerName
        val reporterName = (userProfileState.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() }
            ?: currentUserEmail.substringBefore("@")
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createSafetyReport(
                type = ReportType.USER_REPORT,
                reporterName = reporterName,
                targetUserId = targetId,
                targetUserName = targetName,
                reason = reason,
                details = details.ifBlank { reason.label },
                adId = chat.adId.takeIf { it.isNotBlank() },
                adTitle = chat.adTitle.takeIf { it.isNotBlank() },
                chatId = chat.id,
                flaggedExcerpt = flaggedExcerpt
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit("User reported and highlighted to OldX Admin.")
                onComplete()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to report user")
            }
        }
    }

    fun blockUser(
        targetUserId: String,
        targetUserName: String,
        reason: String? = null,
        onBlocked: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.blockUser(targetUserId, targetUserName, reason)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit("Blocked $targetUserName. Their ads and messages are now hidden.")
                onBlocked()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Could not block user")
            }
        }
    }

    fun unblockUser(targetUserId: String, targetUserName: String = "user") {
        viewModelScope.launch {
            repository.unblockUser(targetUserId).onSuccess {
                _snackbarMessages.tryEmit("Unblocked $targetUserName")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Could not unblock user")
            }
        }
    }

    fun acknowledgeWarning(warningId: String) {
        viewModelScope.launch {
            repository.acknowledgeWarning(warningId).onSuccess {
                _snackbarMessages.tryEmit("Warning acknowledged")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Could not acknowledge warning")
            }
        }
    }

    private fun flagAbusiveContentToAdmin(
        senderName: String,
        excerpt: String,
        details: String,
        adId: String? = null,
        adTitle: String? = null,
        chatId: String? = null
    ) {
        viewModelScope.launch {
            repository.createSafetyReport(
                type = ReportType.ABUSE_ALERT,
                reporterName = "OldX Auto-Safety ($senderName)",
                targetUserId = currentUserId,
                targetUserName = senderName,
                reason = ReportReason.ABUSIVE_LANGUAGE,
                details = details,
                adId = adId,
                adTitle = adTitle,
                chatId = chatId,
                flaggedExcerpt = excerpt.take(500)
            )
        }
    }

    private fun runBackgroundAiAbuseCheck(
        senderName: String,
        text: String,
        adId: String? = null,
        adTitle: String? = null,
        chatId: String? = null
    ) {
        viewModelScope.launch {
            runCatching {
                val aiResult = aiService.detectAbusiveLanguage(text)
                if (aiResult.isAbusive) {
                    val detail = aiResult.reason.ifBlank { "AI safety check detected abusive or harassing language." }
                    repository.createSafetyReport(
                        type = ReportType.ABUSE_ALERT,
                        reporterName = "OldX AI Safety ($senderName)",
                        targetUserId = currentUserId,
                        targetUserName = senderName,
                        reason = ReportReason.ABUSIVE_LANGUAGE,
                        details = detail,
                        adId = adId,
                        adTitle = adTitle,
                        chatId = chatId,
                        flaggedExcerpt = text.take(500)
                    )
                }
            }
        }
    }

    // --- ADMIN MODERATION ACTIONS ---

    fun sendAdminWarning(
        targetUserId: String,
        targetUserName: String,
        severity: WarningSeverity,
        title: String,
        message: String,
        relatedReportId: String? = null
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.sendAdminWarning(
                targetUserId = targetUserId,
                severity = severity,
                title = title,
                message = message,
                relatedReportId = relatedReportId
            ).onSuccess {
                _snackbarMessages.tryEmit("${severity.label} sent to $targetUserName")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to send warning")
            }
        }
    }

    fun resolveReport(reportId: String, status: ReportStatus, note: String? = null) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.updateReportStatus(reportId, status, note).onSuccess {
                _snackbarMessages.tryEmit("Report marked as ${status.label}")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to update report")
            }
        }
    }

    fun removeReportedAd(adId: String, reportId: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.deleteAd(adId).onSuccess {
                repository.updateReportStatus(
                    reportId = reportId,
                    status = ReportStatus.RESOLVED,
                    adminActionNote = "Reported ad removed by Admin."
                )
                _snackbarMessages.tryEmit("Reported ad deleted and report resolved")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Could not delete reported ad")
            }
        }
    }

    fun approveAd(adId: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.reviewAd(adId, approve = true).onSuccess {
                _snackbarMessages.tryEmit("Ad approved and published live to OldX!")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to approve ad")
            }
        }
    }

    fun rejectAd(adId: String, reason: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.reviewAd(adId, approve = false, rejectionReason = reason).onSuccess {
                _snackbarMessages.tryEmit("Ad rejected and seller notified")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to reject ad")
            }
        }
    }

    fun approveKyc(targetUserId: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.reviewKyc(targetUserId, approve = true).onSuccess {
                _snackbarMessages.tryEmit("Aadhaar verified! User can now post listings.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to approve KYC")
            }
        }
    }

    fun rejectKyc(targetUserId: String, reason: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.reviewKyc(targetUserId, approve = false, rejectionReason = reason).onSuccess {
                _snackbarMessages.tryEmit("Aadhaar verification rejected")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Failed to reject KYC")
            }
        }
    }

    private fun resolveReferenceCoords(filter: MarketplaceFilters): Pair<Double, Double>? {
        if (filter.referenceLat != null && filter.referenceLng != null) {
            return filter.referenceLat to filter.referenceLng
        }
        val city = filter.selectedCity?.let { IndiaLocationCatalog.findByName(it) }
        return city?.let { it.latitude to it.longitude }
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackMessage: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackMessage, rootError)
                emit(UiState.Error(rootError.message ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "OldXViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
