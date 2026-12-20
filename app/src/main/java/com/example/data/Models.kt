package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AadhaarStatus(val label: String) {
    UNVERIFIED("Not Verified"),
    PENDING("Under Review"),
    VERIFIED("Aadhaar Verified"),
    REJECTED("Action Required");

    companion object {
        fun fromRaw(raw: String?): AadhaarStatus =
            entries.firstOrNull { it.name == raw } ?: UNVERIFIED
    }
}

enum class AdCategory(val label: String, val shortLabel: String) {
    MOBILES("Mobiles & Tablets", "Mobiles"),
    VEHICLES("Cars & Bikes", "Vehicles"),
    ELECTRONICS("Electronics", "Electronics"),
    FURNITURE("Furniture", "Furniture"),
    APPLIANCES("Home Appliances", "Appliances"),
    FASHION("Fashion & Watches", "Fashion"),
    BOOKS("Books & Hobbies", "Books"),
    PROPERTY("Local Rentals", "Property");

    companion object {
        fun fromRaw(raw: String?): AdCategory =
            entries.firstOrNull { it.name == raw } ?: ELECTRONICS
    }
}

enum class AdCondition(val label: String) {
    LIKE_NEW("Like New"),
    GENTLY_USED("Gently Used"),
    FAIR("Fair"),
    REFURBISHED("Refurbished");

    companion object {
        fun fromRaw(raw: String?): AdCondition =
            entries.firstOrNull { it.name == raw } ?: GENTLY_USED
    }
}

enum class AdStatus(val label: String) {
    PENDING_APPROVAL("Pending Approval"),
    PUBLISHED("Live"),
    REJECTED("Rejected"),
    SOLD("Sold");

    companion object {
        fun fromRaw(raw: String?): AdStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_APPROVAL
    }
}

enum class SortOption(val label: String) {
    NEWEST("Newest"),
    NEAREST("Nearest"),
    PRICE_LOW_HIGH("Price: Low to High"),
    PRICE_HIGH_LOW("Price: High to Low")
}

enum class AadhaarMethod(val label: String) {
    DIGILOCKER("DigiLocker"),
    UIDAI_OFFLINE_KYC("UIDAI e-Aadhaar");

    companion object {
        fun fromRaw(raw: String?): AadhaarMethod =
            entries.firstOrNull { it.name == raw } ?: DIGILOCKER
    }
}

enum class PhoneVisibility(val label: String, val description: String) {
    NONE(
        "No one can view",
        "Hidden from buyers & sellers (visible only to OldX Admin for safety)"
    ),
    EVERYONE(
        "Everyone can view",
        "Visible on your listings so buyers can call you directly"
    );

    companion object {
        fun fromRaw(raw: String?): PhoneVisibility =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String? = null,
    val phoneVisibility: String = PhoneVisibility.NONE.name,
    val city: String = "Bengaluru",
    val state: String = "Karnataka",
    val role: String = "USER",
    val aadhaarStatus: String = AadhaarStatus.UNVERIFIED.name,
    val aadhaarLast4: String? = null,
    val aadhaarHash: String? = null,
    val aadhaarFullName: String? = null,
    val aadhaarCity: String? = null,
    val aadhaarState: String? = null,
    val aadhaarAddress: String? = null,
    val aadhaarMethod: String? = null,
    val aadhaarRejectionReason: String? = null,
    val aadhaarVerifiedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedAadhaarStatus: AadhaarStatus
        get() = AadhaarStatus.fromRaw(aadhaarStatus)

    val parsedAadhaarMethod: AadhaarMethod?
        get() = aadhaarMethod?.let { AadhaarMethod.fromRaw(it) }

    val parsedPhoneVisibility: PhoneVisibility
        get() = PhoneVisibility.fromRaw(phoneVisibility)

    val hasValidPhone: Boolean
        get() = phone?.count { it.isDigit() }?.let { it in 10..15 } == true

    val maskedAadhaarDisplay: String?
        get() = aadhaarLast4?.takeIf { it.length == 4 }?.let { "XXXX-XXXX-$it" }
}

@Keep
@IgnoreExtraProperties
data class ClassifiedAd(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val sellerPhone: String? = null,
    val sellerVerified: Boolean = true,
    val title: String = "",
    val description: String = "",
    val category: String = AdCategory.ELECTRONICS.name,
    val condition: String = AdCondition.GENTLY_USED.name,
    val priceInr: Long = 0L,
    val negotiable: Boolean = true,
    val city: String = "Bengaluru",
    val locality: String = "",
    val state: String = "Karnataka",
    val latitude: Double = 12.9716,
    val longitude: Double = 77.5946,
    val imageBase64: String? = null,
    val status: String = AdStatus.PENDING_APPROVAL.name,
    val rejectionReason: String? = null,
    val reviewedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: AdCategory
        get() = AdCategory.fromRaw(category)

    val parsedCondition: AdCondition
        get() = AdCondition.fromRaw(condition)

    val parsedStatus: AdStatus
        get() = AdStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val adId: String = "",
    val adTitle: String = "",
    val adPriceInr: Long = 0L,
    val adCity: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val participantIds: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val offerAmountInr: Long? = null,
    val flaggedAbusive: Boolean = false,
    val participantIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteAd(
    @DocumentId val id: String = "",
    val adId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class AiListingSuggestion(
    val title: String,
    val description: String,
    val suggestedPriceInr: Long,
    val category: AdCategory,
    val condition: AdCondition,
    val tip: String
)

data class AiPhotoFeedback(
    val scoreOutOf10: Int,
    val verdict: String,
    val lightingTip: String,
    val framingTip: String,
    val detectedItem: String
)

data class AiAbuseCheckResult(
    val isAbusive: Boolean,
    val reason: String
)

enum class ReportType(val label: String) {
    AD_REPORT("Reported Ad"),
    USER_REPORT("Reported User"),
    ABUSE_ALERT("Abusive Language Alert");

    companion object {
        fun fromRaw(raw: String?): ReportType =
            entries.firstOrNull { it.name == raw } ?: AD_REPORT
    }
}

enum class ReportReason(val label: String) {
    SCAM_FRAUD("Scam or Fraud"),
    PROHIBITED_ITEM("Prohibited / Illegal Item"),
    FAKE_LISTING("Fake / Misleading Listing"),
    ABUSIVE_LANGUAGE("Abusive or Foul Language"),
    HARASSMENT("Harassment or Threats"),
    SPAM("Spam / Duplicate Ad"),
    OTHER("Other Safety Concern");

    companion object {
        fun fromRaw(raw: String?): ReportReason =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class ReportStatus(val label: String) {
    OPEN("Open"),
    WARNED("Warning Sent"),
    RESOLVED("Resolved"),
    DISMISSED("Dismissed");

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class WarningSeverity(val label: String) {
    CAUTION("Official Warning"),
    FINAL_WARNING("Final Warning");

    companion object {
        fun fromRaw(raw: String?): WarningSeverity =
            entries.firstOrNull { it.name == raw } ?: CAUTION
    }
}

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val type: String = ReportType.AD_REPORT.name,
    val severity: String = "NORMAL",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetUserId: String = "",
    val targetUserName: String = "",
    val adId: String? = null,
    val adTitle: String? = null,
    val chatId: String? = null,
    val reason: String = ReportReason.OTHER.name,
    val details: String = "",
    val flaggedExcerpt: String? = null,
    val status: String = ReportStatus.OPEN.name,
    val adminActionNote: String? = null,
    val reviewedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: ReportType get() = ReportType.fromRaw(type)
    val parsedReason: ReportReason get() = ReportReason.fromRaw(reason)
    val parsedStatus: ReportStatus get() = ReportStatus.fromRaw(status)
    val isHighSeverity: Boolean get() = severity == "HIGH" || parsedType == ReportType.ABUSE_ALERT
}

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedUserId: String = "",
    val blockedUserName: String = "",
    val reason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminWarning(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val issuedBy: String = "",
    val severity: String = WarningSeverity.CAUTION.name,
    val title: String = "",
    val message: String = "",
    val relatedReportId: String? = null,
    val acknowledged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedSeverity: WarningSeverity get() = WarningSeverity.fromRaw(severity)
}
