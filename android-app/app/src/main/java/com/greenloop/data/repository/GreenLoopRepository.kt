package com.greenloop.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.greenloop.data.local.CachedProductEntity
import com.greenloop.data.local.ProductCacheDao
import com.greenloop.data.local.TokenStore
import com.greenloop.data.model.*
import com.greenloop.data.paging.FeedPagingSource
import com.greenloop.data.remote.GreenLoopApi
import kotlinx.coroutines.flow.Flow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GreenLoopRepository @Inject constructor(
    private val api: GreenLoopApi,
    private val tokenStore: TokenStore,
    private val productDao: ProductCacheDao,
) {
    val tokenFlow: Flow<String?> = tokenStore.tokenFlow

    suspend fun login(identifier: String, password: String): AuthResponse {
        val res = api.login(LoginRequest(identifier, password))
        tokenStore.saveSession(res.access_token, res.user_id)
        return res
    }

    suspend fun register(identifier: String, password: String, fullName: String?): AuthResponse {
        val res = api.register(RegisterRequest(identifier, password, fullName))
        tokenStore.saveSession(res.access_token, res.user_id)
        return res
    }

    suspend fun logout() = tokenStore.clear()

    suspend fun getConsent() = api.getConsent()
    suspend fun updateConsent(consent: ConsentDto) = api.updateConsent(consent)
    suspend fun exportMyData() = api.exportMyData()
    suspend fun deleteAccount() {
        api.deleteAccount()
        tokenStore.clear()
    }

    suspend fun getMyProfile() = api.getMyProfile()
    suspend fun upsertMyProfile(req: ProfileUpsertRequest) = api.upsertMyProfile(req)
    suspend fun getPublicProfile(userId: String) = api.getPublicProfile(userId)

    suspend fun scanQrCode(qrCode: String): ProductDto {
        val prod = api.scanQrCode(qrCode)
        productDao.upsert(
            CachedProductEntity(
                id = prod.id,
                qrCode = prod.qr_code,
                name = prod.name,
                category = prod.category,
                materialInfo = prod.material_info,
                embodiedCo2e = prod.embodied_co2e,
                cachedAtMillis = System.currentTimeMillis(),
            )
        )
        return prod
    }

    suspend fun getRecentCachedProducts() = productDao.getRecentProducts()
    suspend fun getMyProducts() = api.getMyProducts().items

    suspend fun createEvent(req: CreateEventRequest) = api.createEvent(req)
    suspend fun getMyEvents() = api.getMyEvents().items

    suspend fun uploadProofFile(eventId: String, file: File): ProofUploadResponse {
        val part = MultipartBody.Part.createFormData(
            "file",
            file.name,
            file.asRequestBody("image/jpeg".toMediaType()),
        )
        return api.uploadProof(
            eventId = eventId.toRequestBody("text/plain".toMediaType()),
            exifStripped = "true".toRequestBody("text/plain".toMediaType()),
            file = part,
        )
    }

    suspend fun getMyProofs() = api.getMyProofs().items
    suspend fun getRewardBalance() = api.getRewardBalance()
    suspend fun getRewardOffers() = api.getRewardOffers().items
    suspend fun redeemOffer(offerId: String) = api.redeemOffer(RedeemRequest(offerId))
    suspend fun getImpactSummary() = api.getImpactSummary()

    fun feedStream(verifiedOnly: Boolean = false): Flow<PagingData<PostDto>> {
        return Pager(PagingConfig(pageSize = 20, enablePlaceholders = false)) {
            FeedPagingSource(api, verifiedOnly)
        }.flow
    }

    suspend fun getPost(postId: String) = api.getPost(postId)
    suspend fun toggleLike(postId: String) = api.toggleLike(postId)

    suspend fun createPost(text: String, eventId: String?, isBlurred: Boolean, file: File?): PostDto {
        val part = file?.let {
            MultipartBody.Part.createFormData("file", it.name, it.asRequestBody("image/jpeg".toMediaType()))
        }
        return api.createPost(
            text = text.toRequestBody("text/plain".toMediaType()),
            eventId = eventId?.toRequestBody("text/plain".toMediaType()),
            isBlurred = isBlurred.toString().toRequestBody("text/plain".toMediaType()),
            file = part,
        )
    }

    suspend fun followUser(userId: String) = api.followUser(userId)
    suspend fun unfollowUser(userId: String) = api.unfollowUser(userId)
    suspend fun getConnections() = api.getConnections()
    suspend fun getLeaderboard() = api.getLeaderboard()
    suspend fun submitReport(targetType: String, targetId: String, reason: String) =
        api.submitReport(ReportRequest(targetType, targetId, reason))
    suspend fun blockUser(userId: String) = api.blockUser(userId)
    suspend fun getNotifications() = api.getNotifications().items
}
