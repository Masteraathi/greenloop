package com.greenloop.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class ProfileVisibility(val label: String) {
    PRIVATE("Private"),
    FOLLOWERS_ONLY("Followers only"),
    PUBLIC("Public")
}

enum class ActionType(val apiValue: String, val label: String, val basePoints: Int, val subtitle: String) {
    REPAIR("repair", "Repair", 50, "Fixed a part or replaced a seal"),
    RETURN("return", "Return", 20, "Returned appliance or parts for recycling"),
    COLD_WASH("cold_wash", "Cold Wash", 10, "Ran cycle at 30°C or below"),
    SLOW_DELIVERY("slow_delivery", "Slow Delivery", 5, "Chose consolidated eco shipping")
}

enum class ProofStatus { PENDING, VERIFIED, FLAGGED, REJECTED }

@Serializable
data class RepairStep(
    val step: Int,
    val title: String,
    val minutes: Int
)

@Serializable
data class Product(
    val id: String,
    @SerialName("brand_id") val brandId: String = "",
    val sku: String,
    @SerialName("qr_code") val qrCode: String,
    val name: String,
    val category: String,
    val description: String,
    @SerialName("primary_materials") val primaryMaterials: String,
    @SerialName("embodied_co2e_kg") val embodiedCo2eKg: Double,
    @SerialName("repair_guide") val repairGuide: List<RepairStep> = emptyList()
)

data class ConsumerProfile(
    val userId: String,
    val displayName: String,
    val handle: String,
    val bio: String,
    val visibility: ProfileVisibility,
    val consentProofStorage: Boolean,
    val consentPublicProfile: Boolean,
    val consentAggregatedBrandStats: Boolean,
    val leaderboardOptIn: Boolean,
    val verifiedCount: Int,
    val totalCo2eKg: Double,
    val followersCount: Int,
    val followingCount: Int,
    val hasVerifiedBadge: Boolean,
    val handleUpdatedAtEpochMs: Long = 0L,
    val handleCustomized: Boolean = false
) {
    fun canEditHandle(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!handleCustomized || handleUpdatedAtEpochMs <= 0L) return true
        return nowMs >= handleUpdatedAtEpochMs + HANDLE_COOLDOWN_MS
    }

    fun daysUntilHandleEditable(nowMs: Long = System.currentTimeMillis()): Int {
        if (canEditHandle(nowMs)) return 0
        val remaining = (handleUpdatedAtEpochMs + HANDLE_COOLDOWN_MS) - nowMs
        return kotlin.math.ceil(remaining / 86_400_000.0).toInt().coerceAtLeast(1)
    }

    companion object {
        const val HANDLE_COOLDOWN_MS = 14L * 24L * 60L * 60L * 1000L

        fun empty() = ConsumerProfile(
            userId = "",
            displayName = "",
            handle = "",
            bio = "",
            visibility = ProfileVisibility.PRIVATE,
            consentProofStorage = false,
            consentPublicProfile = false,
            consentAggregatedBrandStats = true,
            leaderboardOptIn = false,
            verifiedCount = 0,
            totalCo2eKg = 0.0,
            followersCount = 0,
            followingCount = 0,
            hasVerifiedBadge = false,
            handleUpdatedAtEpochMs = 0L,
            handleCustomized = false
        )
    }
}

data class ActionEvent(
    val id: String,
    val eventGroupId: String,
    val eventCode: String,
    val productId: String,
    val productName: String,
    val actionType: ActionType,
    val tier: Int,
    val status: ProofStatus,
    val co2eSavedKg: Double,
    val pointsAwarded: Int,
    val reason: String? = null,
    val proofSha256: String? = null,
    val factorVersion: String = "v2026.1",
    val timestampLabel: String = "Just now"
)

data class RewardHistoryItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val pointsDelta: Int
)

data class RewardOffer(
    val id: String,
    val title: String,
    val subtitle: String,
    val pointsCost: Int
)

data class FeedPost(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorHasBadge: Boolean,
    val text: String,
    val timeAgo: String,
    val linkedEventId: String?,
    val linkedActionLabel: String?,
    val linkedCo2eKg: Double?,
    val likeCount: Int,
    val likedByMe: Boolean,
    val edited: Boolean = false
)

data class ConnectionUser(
    val userId: String,
    val displayName: String,
    val handle: String,
    val totalCo2eKg: Double,
    val verifiedCount: Int,
    val followersCount: Int = 0,
    val isFollowing: Boolean,
    val isFollower: Boolean,
    val visibility: ProfileVisibility = ProfileVisibility.PUBLIC,
    val bio: String = "",
    val hasVerifiedBadge: Boolean = false
)

data class LeaderboardEntry(
    val rank: Int,
    val userId: String,
    val displayName: String,
    val handle: String,
    val scoreKg: Double,
    val isCurrentUser: Boolean = false
)

data class NotificationItem(
    val id: String,
    val kind: String, // verified, follow, warning
    val title: String,
    val timeAgo: String
)

@Serializable
data class CareGuideStep(
    val step: Int = 1,
    val title: String = "",
    val detail: String = ""
)

@Serializable
data class CareGuide(
    val id: String,
    @SerialName("brand_id") val brandId: String = "",
    @SerialName("product_id") val productId: String? = null,
    @SerialName("error_code") val errorCode: String = "",
    @SerialName("issue_title") val issueTitle: String = "",
    @SerialName("appliance_category") val applianceCategory: String = "Appliances",
    val severity: String = "moderate",
    @SerialName("recommended_action") val recommendedAction: String = "repair",
    val symptoms: String = "",
    @SerialName("safety_warning") val safetyWarning: String = "",
    @SerialName("repair_steps") val repairSteps: List<CareGuideStep> = emptyList(),
    @SerialName("disposal_steps") val disposalSteps: List<CareGuideStep> = emptyList(),
    @SerialName("ai_keywords") val aiKeywords: List<String> = emptyList(),
    @SerialName("is_active") val isActive: Boolean = true
)

@Serializable
data class AiDiagnosisResult(
    val source: String = "brand-knowledge-ai",
    @SerialName("matched_guide_id") val matchedGuideId: String? = null,
    @SerialName("error_code") val errorCode: String = "",
    val diagnosis: String = "",
    val severity: String = "moderate",
    @SerialName("recommended_action") val recommendedAction: String = "repair",
    @SerialName("safety_warning") val safetyWarning: String = "",
    @SerialName("repair_steps") val repairSteps: List<CareGuideStep> = emptyList(),
    @SerialName("disposal_steps") val disposalSteps: List<CareGuideStep> = emptyList()
)
