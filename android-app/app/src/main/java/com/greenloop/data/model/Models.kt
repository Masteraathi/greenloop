package com.greenloop.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(val identifier: String, val password: String)

@Serializable
data class RegisterRequest(val identifier: String, val password: String, val full_name: String? = null)

@Serializable
data class AuthResponse(
    val access_token: String,
    val token_type: String = "bearer",
    val user_id: String,
    val role: String,
    val display_name: String? = null,
    val has_profile: Boolean = false,
)

@Serializable
data class ConsentDto(
    val proof_storage_opt_in: Boolean = false,
    val public_profile_opt_in: Boolean = false,
    val leaderboard_opt_in: Boolean = false,
)

@Serializable
data class ProfileUpsertRequest(
    val handle: String,
    val display_name: String,
    val bio: String = "",
    val visibility: String = "private",
)

@Serializable
data class ProfileDto(
    val user_id: String,
    val handle: String,
    val display_name: String,
    val bio: String = "",
    val photo_url: String? = null,
    val visibility: String = "private",
    val verified_co2e_kg: Double = 0.0,
    val verified_actions_count: Int = 0,
    val verified_badge: Boolean = false,
    val followers_count: Int = 0,
    val following_count: Int = 0,
    val is_following: Boolean = false,
    val posts: List<PublicPostSummaryDto> = emptyList(),
)

@Serializable
data class PublicPostSummaryDto(
    val id: String,
    val text: String,
    val event_id: String? = null,
    val is_edited: Boolean = false,
    val created_at: String,
)

@Serializable
data class ProductDto(
    val id: String,
    val brand_id: String,
    val brand_name: String = "",
    val qr_code: String,
    val name: String,
    val category: String,
    val material_info: String = "",
    val repair_guide_url: String = "",
    val repair_steps: List<String> = emptyList(),
    val embodied_co2e: Double = 18.5,
    val default_weight_kg: Double = 2.0,
)

@Serializable
data class MyProductDto(
    val id: String,
    val brand_name: String = "",
    val qr_code: String,
    val name: String,
    val category: String,
    val actions_count: Int = 0,
    val verified_co2e_kg: Double = 0.0,
    val timeline: List<ProductTimelineDto> = emptyList(),
)

@Serializable
data class ProductTimelineDto(
    val event_id: String,
    val action_type: String,
    val status: String,
    val co2e_kg: Double = 0.0,
    val points_awarded: Int = 0,
    val created_at: String,
)

@Serializable
data class MyProductsResponse(val items: List<MyProductDto> = emptyList())

@Serializable
data class CreateEventRequest(
    val product_id: String,
    val action_type: String,
    val self_reported_only: Boolean = false,
    val region: String = "IN",
    val kwh_hot: Double = 1.25,
    val kwh_cold: Double = 0.68,
    val repair_share: Double = 0.2,
    val distance_km: Double = 250.0,
    val recovered_kg: Double = 2.0,
)

@Serializable
data class EventDto(
    val id: String,
    val product_id: String,
    val product_name: String = "",
    val brand_id: String = "",
    val action_type: String,
    val status: String,
    val verification_tier: Int = 1,
    val co2e_kg: Double = 0.0,
    val factor_version: String = "v2026.1",
    val formula_summary: String = "",
    val points_awarded: Int = 0,
    val flag_reason: String? = null,
    val rejection_reason: String? = null,
    val created_at: String = "",
)

@Serializable
data class EventsListResponse(val items: List<EventDto> = emptyList())

@Serializable
data class ProofUploadResponse(
    val proof_id: String,
    val event_id: String,
    val status: String,
    val verification_tier: Int,
    val co2e_kg: Double,
    val points_awarded: Int,
    val sha256_hash: String,
    val signed_url: String,
)

@Serializable
data class ProofItemDto(
    val id: String,
    val event_id: String,
    val product_name: String = "",
    val action_type: String = "",
    val status: String,
    val verification_tier: Int = 1,
    val co2e_kg: Double = 0.0,
    val points_awarded: Int = 0,
    val reason: String? = null,
    val sha256_hash: String = "",
    val signed_url: String = "",
    val created_at: String = "",
)

@Serializable
data class ProofListResponse(val items: List<ProofItemDto> = emptyList())

@Serializable
data class RewardBalanceDto(
    val balance_points: Int = 0,
    val history: List<RewardHistoryDto> = emptyList(),
)

@Serializable
data class RewardHistoryDto(
    val id: String,
    val delta_points: Int,
    val reason: String,
    val created_at: String,
)

@Serializable
data class RewardOfferDto(
    val id: String,
    val brand_name: String,
    val title: String,
    val description: String,
    val points_cost: Int,
)

@Serializable
data class RewardOffersResponse(val items: List<RewardOfferDto> = emptyList())

@Serializable
data class RedeemRequest(val offer_id: String)

@Serializable
data class RedeemResponse(
    val redeemed: Boolean,
    val offer_title: String,
    val discount_code: String,
    val remaining_points: Int,
)

@Serializable
data class ImpactSummaryDto(
    val total_verified_co2e_kg: Double = 0.0,
    val verified_actions_count: Int = 0,
    val pending_actions_count: Int = 0,
    val active_factor_version: String = "v2026.1",
    val by_action: List<ActionImpactDto> = emptyList(),
    val methodology_notes: List<String> = emptyList(),
)

@Serializable
data class ActionImpactDto(
    val action_type: String,
    val count: Int,
    val co2e_kg: Double,
)

@Serializable
data class LinkedEventDto(
    val id: String,
    val action_type: String,
    val co2e_kg: Double,
    val verification_tier: Int,
)

@Serializable
data class PostMediaDto(
    val id: String,
    val signed_url: String,
    val is_blurred: Boolean = false,
)

@Serializable
data class PostDto(
    val id: String,
    val author_id: String,
    val author_handle: String,
    val author_name: String,
    val text: String,
    val status: String = "published",
    val is_edited: Boolean = false,
    val verified_badge: Boolean = false,
    val linked_event: LinkedEventDto? = null,
    val media: List<PostMediaDto> = emptyList(),
    val likes_count: Int = 0,
    val liked_by_me: Boolean = false,
    val created_at: String = "",
)

@Serializable
data class FeedResponse(
    val items: List<PostDto> = emptyList(),
    val next_cursor: Int? = null,
    val total: Int = 0,
)

@Serializable
data class LikeResponse(val liked: Boolean, val likes_count: Int)

@Serializable
data class ConnectionsResponse(
    val followers: List<ConnectionUserDto> = emptyList(),
    val following: List<ConnectionUserDto> = emptyList(),
)

@Serializable
data class ConnectionUserDto(
    val user_id: String,
    val handle: String,
    val display_name: String,
    val visibility: String,
)

@Serializable
data class LeaderboardEntryDto(
    val rank: Int,
    val user_id: String,
    val handle: String,
    val display_name: String,
    val score_co2e_kg: Double,
    val verified_events_count: Int,
    val is_me: Boolean = false,
)

@Serializable
data class LeaderboardResponse(
    val period: String = "",
    val items: List<LeaderboardEntryDto> = emptyList(),
)

@Serializable
data class ReportRequest(val target_type: String, val target_id: String, val reason: String)

@Serializable
data class NotificationDto(
    val id: String,
    val title: String,
    val body: String,
    val category: String,
    val is_read: Boolean,
    val created_at: String,
)

@Serializable
data class NotificationsResponse(val items: List<NotificationDto> = emptyList())
