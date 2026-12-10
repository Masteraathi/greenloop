package com.greenloop.data.remote

import com.greenloop.data.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.*

interface GreenLoopApi {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @GET("auth/consent")
    suspend fun getConsent(): ConsentDto

    @PUT("auth/consent")
    suspend fun updateConsent(@Body body: ConsentDto): ConsentDto

    @GET("auth/export-data")
    suspend fun exportMyData(): Map<String, kotlinx.serialization.json.JsonElement>

    @DELETE("auth/account")
    suspend fun deleteAccount(): Map<String, Boolean>

    @GET("profiles/me")
    suspend fun getMyProfile(): ProfileDto

    @PUT("profiles/me")
    suspend fun upsertMyProfile(@Body body: ProfileUpsertRequest): ProfileDto

    @GET("profiles/{userId}")
    suspend fun getPublicProfile(@Path("userId") userId: String): ProfileDto

    @GET("products/scan/{qrCode}")
    suspend fun scanQrCode(@Path("qrCode") qrCode: String): ProductDto

    @GET("products/my")
    suspend fun getMyProducts(): MyProductsResponse

    @POST("events")
    suspend fun createEvent(@Body body: CreateEventRequest): EventDto

    @GET("events/mine")
    suspend fun getMyEvents(): EventsListResponse

    @Multipart
    @POST("proofs/upload")
    suspend fun uploadProof(
        @Part("event_id") eventId: RequestBody,
        @Part("exif_stripped") exifStripped: RequestBody,
        @Part file: MultipartBody.Part,
    ): ProofUploadResponse

    @GET("proofs/mine")
    suspend fun getMyProofs(): ProofListResponse

    @GET("rewards/balance")
    suspend fun getRewardBalance(): RewardBalanceDto

    @GET("rewards/offers")
    suspend fun getRewardOffers(): RewardOffersResponse

    @POST("rewards/redeem")
    suspend fun redeemOffer(@Body body: RedeemRequest): RedeemResponse

    @GET("impact/summary")
    suspend fun getImpactSummary(): ImpactSummaryDto

    @GET("feed")
    suspend fun getFeed(
        @Query("cursor") cursor: Int,
        @Query("limit") limit: Int,
        @Query("verified_only") verifiedOnly: Boolean = false,
    ): FeedResponse

    @GET("posts/{postId}")
    suspend fun getPost(@Path("postId") postId: String): PostDto

    @Multipart
    @POST("posts")
    suspend fun createPost(
        @Part("text") text: RequestBody,
        @Part("event_id") eventId: RequestBody? = null,
        @Part("is_blurred") isBlurred: RequestBody? = null,
        @Part file: MultipartBody.Part? = null,
    ): PostDto

    @POST("posts/{postId}/like")
    suspend fun toggleLike(@Path("postId") postId: String): LikeResponse

    @POST("follows/{userId}")
    suspend fun followUser(@Path("userId") userId: String): Map<String, kotlinx.serialization.json.JsonPrimitive>

    @DELETE("follows/{userId}")
    suspend fun unfollowUser(@Path("userId") userId: String): Map<String, kotlinx.serialization.json.JsonPrimitive>

    @GET("follows/connections")
    suspend fun getConnections(): ConnectionsResponse

    @GET("leaderboard")
    suspend fun getLeaderboard(@Query("period") period: String? = null): LeaderboardResponse

    @POST("reports")
    suspend fun submitReport(@Body body: ReportRequest): Map<String, String>

    @POST("blocks/{userId}")
    suspend fun blockUser(@Path("userId") userId: String): Map<String, kotlinx.serialization.json.JsonPrimitive>

    @GET("notifications")
    suspend fun getNotifications(): NotificationsResponse
}
