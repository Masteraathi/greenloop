package com.greenloop.data

import android.content.Context
import com.greenloop.data.local.CachedProductEntity
import com.greenloop.data.local.ProductCacheDao
import com.greenloop.data.local.SessionPreferences
import com.greenloop.data.remote.RealtimeConnectionState
import com.greenloop.data.remote.SupabaseApiClient
import com.greenloop.data.remote.SupabaseRealtimeClient
import com.greenloop.domain.*
import com.greenloop.security.SecurityGuard
import com.greenloop.work.ProofUploadWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class GreenLoopDataSnapshot(
    val isAuthenticated: Boolean = false,
    val isRealtimeLive: Boolean = false,
    val profile: ConsumerProfile = ConsumerProfile.empty(),
    val products: List<Product> = emptyList(),
    val careGuides: List<CareGuide> = emptyList(),
    val myProductIds: Set<String> = emptySet(),
    val events: List<ActionEvent> = emptyList(),
    val rewardHistory: List<RewardHistoryItem> = emptyList(),
    val rewardOffers: List<RewardOffer> = emptyList(),
    val pointsBalance: Int = 0,
    val posts: List<FeedPost> = emptyList(),
    val connections: List<ConnectionUser> = emptyList(),
    val blockedUserIds: Set<String> = emptySet(),
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val recentProofHashes: Set<String> = emptySet()
)

@OptIn(FlowPreview::class)
@Singleton
class GreenLoopRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: SupabaseApiClient,
    private val realtime: SupabaseRealtimeClient,
    private val prefs: SessionPreferences,
    private val productDao: ProductCacheDao
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val _state = MutableStateFlow(GreenLoopDataSnapshot())
    val state: StateFlow<GreenLoopDataSnapshot> = _state.asStateFlow()

    val isSupabaseConfigured: Boolean get() = api.isConfigured

    init {
        repoScope.launch {
            realtime.connectionState.collect { connState ->
                _state.update { it.copy(isRealtimeLive = connState == RealtimeConnectionState.LIVE) }
            }
        }
        repoScope.launch {
            realtime.changes
                .debounce(350L)
                .collect {
                    if (_state.value.isAuthenticated) {
                        refreshFromSupabase()
                    }
                }
        }
    }

    suspend fun restoreSessionIfPresent(): Boolean {
        if (!api.isConfigured || !SecurityGuard.isRuntimeTrusted(context)) {
            prefs.clear()
            _state.value = GreenLoopDataSnapshot(isAuthenticated = false)
            return false
        }
        val storedToken = prefs.accessToken.firstOrNull().orEmpty()
        val storedRefresh = prefs.refreshToken.firstOrNull().orEmpty()
        val rawUid = prefs.userId.firstOrNull().orEmpty()
        if ((storedToken.isBlank() && storedRefresh.isBlank()) || !SecurityGuard.isValidUuid(rawUid)) {
            return false
        }
        val uid = SecurityGuard.requireUuid(rawUid, "user")

        var activeToken = storedToken
        val check = if (activeToken.isNotBlank()) {
            api.getTable("profiles", "user_id=eq.$uid&select=user_id", activeToken)
        } else {
            Result.failure(IllegalStateException("Missing access token"))
        }

        if (check.isFailure) {
            if (storedRefresh.isNotBlank()) {
                val refreshed = api.refreshSession(storedRefresh)
                if (refreshed.isSuccess) {
                    val bundle = refreshed.getOrThrow()
                    val resolvedUid = if (SecurityGuard.isValidUuid(bundle.userId)) bundle.userId else uid
                    prefs.saveSession(bundle.accessToken, bundle.refreshToken, resolvedUid)
                    activeToken = bundle.accessToken
                } else {
                    val errMsg = refreshed.exceptionOrNull()?.message.orEmpty()
                    if (errMsg.startsWith("AUTH_400") || errMsg.startsWith("AUTH_401") || errMsg.startsWith("AUTH_403")) {
                        prefs.clear()
                        _state.value = GreenLoopDataSnapshot(isAuthenticated = false)
                        return false
                    }
                    // Transient offline startup with valid stored session: stay signed in on cached data
                    _state.update { it.copy(isAuthenticated = true) }
                    return true
                }
            } else {
                prefs.clear()
                _state.value = GreenLoopDataSnapshot(isAuthenticated = false)
                return false
            }
        }

        syncAllFromSupabase(activeToken, uid)
        realtime.connect(activeToken, uid)
        _state.update { it.copy(isAuthenticated = true) }
        return true
    }

    suspend fun signIn(emailOrPhone: String, password: String, isSignUp: Boolean): Result<Unit> {
        val cleanInput = emailOrPhone.trim()
        if (cleanInput.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter your email and password"))
        }

        if (!api.isConfigured) {
            return Result.failure(IllegalStateException("Supabase credentials are not configured in local.properties"))
        }
        if (!SecurityGuard.isRuntimeTrusted(context)) {
            return Result.failure(SecurityException("Untrusted runtime environment detected"))
        }

        if (!cleanInput.contains("@")) {
            return Result.failure(IllegalArgumentException("Please sign in with a valid email address"))
        }

        // Clear any prior user snapshot before authenticating the new session
        _state.value = GreenLoopDataSnapshot(isAuthenticated = false)
        prefs.setPendingOnboarding(isSignUp)

        val res = if (isSignUp) api.signUpInstant(cleanInput, password)
        else api.signInWithPassword(cleanInput, password)

        if (res.isFailure) {
            return Result.failure(res.exceptionOrNull() ?: Exception("Authentication failed"))
        }

        val bundle = res.getOrThrow()
        prefs.saveSession(bundle.accessToken, bundle.refreshToken, bundle.userId)
        ensureProfileExists(bundle.accessToken, bundle.userId, cleanInput)
        syncAllFromSupabase(bundle.accessToken, bundle.userId)
        realtime.connect(bundle.accessToken, bundle.userId)
        _state.update { it.copy(isAuthenticated = true) }
        return Result.success(Unit)
    }

    suspend fun markOnboardingComplete() {
        prefs.setPendingOnboarding(false)
    }

    private suspend fun ensureProfileExists(token: String, uid: String, email: String) {
        val safeUid = SecurityGuard.requireUuid(uid, "user")
        val existing = api.getTable("profiles", "user_id=eq.$safeUid&select=user_id", token).getOrNull()
        if (!existing.isNullOrBlank() && existing.contains(safeUid)) return

        val rawHandle = email.substringBefore("@").lowercase().replace(Regex("[^a-z0-9_]"), "")
        val handle = if (rawHandle.length >= 3) "${rawHandle}_${safeUid.take(4)}" else "user_${safeUid.take(6)}"
        val displayName = email.substringBefore("@").replaceFirstChar { it.uppercase() }
        val payload = buildJsonObject {
            put("user_id", safeUid)
            put("handle", handle.take(30))
            put("display_name", displayName)
            put("visibility", "private")
        }.toString()
        api.upsertTable("profiles", "user_id", token, payload)
    }

    suspend fun refreshFromSupabase() {
        val token = prefs.accessToken.firstOrNull().orEmpty()
        val refresh = prefs.refreshToken.firstOrNull().orEmpty()
        val rawUid = prefs.userId.firstOrNull().orEmpty()
        if (!SecurityGuard.isValidUuid(rawUid)) return
        val uid = SecurityGuard.requireUuid(rawUid, "user")

        var activeToken = token
        val check = if (activeToken.isNotBlank()) {
            api.getTable("profiles", "user_id=eq.$uid&select=user_id", activeToken)
        } else {
            Result.failure(IllegalStateException("Missing token"))
        }
        if (check.isFailure && refresh.isNotBlank()) {
            val refreshed = api.refreshSession(refresh)
            if (refreshed.isSuccess) {
                val bundle = refreshed.getOrThrow()
                prefs.saveSession(bundle.accessToken, bundle.refreshToken, uid)
                activeToken = bundle.accessToken
                realtime.connect(activeToken, uid)
            }
        }
        if (activeToken.isNotBlank()) {
            syncAllFromSupabase(activeToken, uid)
        }
    }

    private suspend fun syncAllFromSupabase(token: String, rawUid: String) {
        if (token.isBlank() || rawUid.isBlank() || !SecurityGuard.isValidUuid(rawUid)) return
        val uid = SecurityGuard.requireUuid(rawUid, "user")
        syncMutex.withLock {
            coroutineScope {
                val productsDef = async {
                    api.getTable("products", "select=*", token).getOrNull()?.let { raw ->
                        runCatching { json.decodeFromString<List<Product>>(raw) }.getOrNull()
                    } ?: emptyList()
                }
                val careGuidesDef = async {
                    api.getTable("product_care_guides", "is_active=eq.true&order=updated_at.desc", token).getOrNull()?.let { raw ->
                        runCatching { json.decodeFromString<List<CareGuide>>(raw) }.getOrNull()
                    } ?: emptyList()
                }
                val myProdDef = async {
                    api.getTable("user_products", "user_id=eq.$uid&select=product_id", token).getOrNull()?.let { raw ->
                        runCatching {
                            json.parseToJsonElement(raw).jsonArray.mapNotNull { it.jsonObject["product_id"]?.jsonPrimitive?.content }.toSet()
                        }.getOrNull()
                    } ?: emptySet()
                }
                val rawEventsDef = async { api.getTable("latest_events", "user_id=eq.$uid&order=created_at.desc", token).getOrNull() }
                val profileDef = async {
                    api.getTable("profiles", "user_id=eq.$uid&select=*", token).getOrNull()?.let { raw ->
                        runCatching { json.parseToJsonElement(raw).jsonArray.firstOrNull()?.jsonObject }.getOrNull()
                    }
                }
                val badgeDef = async {
                    api.callRpc("has_verified_badge", token, buildJsonObject { put("p_user_id", uid) })
                        .getOrNull()?.jsonPrimitive?.booleanOrNull ?: false
                }
                val followingDef = async {
                    api.getTable("follows", "follower_id=eq.$uid&select=followee_id", token).getOrNull()?.let { raw ->
                        runCatching {
                            json.parseToJsonElement(raw).jsonArray.mapNotNull { it.jsonObject["followee_id"]?.jsonPrimitive?.content }.toSet()
                        }.getOrNull()
                    } ?: emptySet()
                }
                val followersDef = async {
                    api.getTable("follows", "followee_id=eq.$uid&select=follower_id", token).getOrNull()?.let { raw ->
                        runCatching {
                            json.parseToJsonElement(raw).jsonArray.mapNotNull { it.jsonObject["follower_id"]?.jsonPrimitive?.content }.toSet()
                        }.getOrNull()
                    } ?: emptySet()
                }
                val rewardsDef = async {
                    api.getTable("reward_ledger", "user_id=eq.$uid&order=created_at.desc", token).getOrNull()?.let { raw ->
                        runCatching {
                            json.parseToJsonElement(raw).jsonArray.map { el ->
                                val o = el.jsonObject
                                val delta = o["points_delta"]?.jsonPrimitive?.intOrNull ?: 0
                                RewardHistoryItem(
                                    id = o["id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString(),
                                    title = o["description"]?.jsonPrimitive?.content ?: "Reward entry",
                                    subtitle = o["created_at"]?.jsonPrimitive?.content?.take(10) ?: "",
                                    pointsDelta = delta
                                )
                            }
                        }.getOrNull()
                    } ?: emptyList()
                }
                val offersDef = async {
                    api.getTable("reward_offers", "active=eq.true&order=points_cost.asc", token).getOrNull()?.let { raw ->
                        runCatching {
                            json.parseToJsonElement(raw).jsonArray.map { el ->
                                val o = el.jsonObject
                                RewardOffer(
                                    id = o["id"]?.jsonPrimitive?.content ?: "",
                                    title = o["title"]?.jsonPrimitive?.content ?: "",
                                    subtitle = o["subtitle"]?.jsonPrimitive?.content ?: "",
                                    pointsCost = o["points_cost"]?.jsonPrimitive?.intOrNull ?: 0
                                )
                            }
                        }.getOrNull()
                    } ?: emptyList()
                }
                val feedDef = async { fetchFeedPosts(token) ?: emptyList() }
                val allFollowsDef = async {
                    api.getTable("follows", "select=follower_id,followee_id", token).getOrNull()?.let { raw ->
                        runCatching { json.parseToJsonElement(raw).jsonArray }.getOrNull()
                    }
                }
                val profilesRawDef = async { api.getTable("profiles", "select=user_id,display_name,handle,bio,visibility", token).getOrNull() }
                val notifsDef = async {
                    api.getTable("notifications", "user_id=eq.$uid&order=created_at.desc&limit=25", token).getOrNull()?.let { raw ->
                        runCatching {
                            json.parseToJsonElement(raw).jsonArray.map { el ->
                                val o = el.jsonObject
                                NotificationItem(
                                    id = o["id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString(),
                                    kind = o["kind"]?.jsonPrimitive?.content ?: "verified",
                                    title = o["title"]?.jsonPrimitive?.content ?: "",
                                    timeAgo = o["created_at"]?.jsonPrimitive?.content?.take(10) ?: ""
                                )
                            }
                        }.getOrNull()
                    } ?: emptyList()
                }
                val leaderboardRawDef = async { api.getTable("leaderboard_snapshots", "order=rank.asc&limit=20", token).getOrNull() }

                val decodedProducts = productsDef.await()
                val productMap = decodedProducts.associateBy { it.id }
                if (decodedProducts.isNotEmpty()) {
                    productDao.upsertAll(decodedProducts.map {
                        CachedProductEntity(it.id, it.sku, it.qrCode, it.name, it.category, it.description, it.primaryMaterials, it.embodiedCo2eKg)
                    })
                }

                val myProdIds = myProdDef.await()
                val eventsList = rawEventsDef.await()?.let { raw ->
                    runCatching {
                        json.parseToJsonElement(raw).jsonArray.map { el ->
                            parseEventObject(el.jsonObject, productMap)
                        }
                    }.getOrNull()
                } ?: emptyList()

                val profileObj = profileDef.await()
                val verifiedBadge = badgeDef.await()
                val followingIds = followingDef.await()
                val followersIds = followersDef.await()

                val verifiedEvents = eventsList.filter { it.status == ProofStatus.VERIFIED }
                val totalCo2e = verifiedEvents.sumOf { it.co2eSavedKg }
                val updatedProfile = if (profileObj != null) {
                    ConsumerProfile(
                        userId = uid,
                        displayName = profileObj["display_name"]?.jsonPrimitive?.content ?: "",
                        handle = profileObj["handle"]?.jsonPrimitive?.content ?: "",
                        bio = profileObj["bio"]?.jsonPrimitive?.content.orEmpty(),
                        visibility = when (profileObj["visibility"]?.jsonPrimitive?.content) {
                            "public" -> ProfileVisibility.PUBLIC
                            "followers_only" -> ProfileVisibility.FOLLOWERS_ONLY
                            else -> ProfileVisibility.PRIVATE
                        },
                        consentProofStorage = profileObj["consent_proof_storage"]?.jsonPrimitive?.booleanOrNull ?: false,
                        consentPublicProfile = profileObj["consent_public_profile"]?.jsonPrimitive?.booleanOrNull ?: false,
                        consentAggregatedBrandStats = profileObj["consent_aggregated_brand_stats"]?.jsonPrimitive?.booleanOrNull ?: true,
                        leaderboardOptIn = profileObj["leaderboard_opt_in"]?.jsonPrimitive?.booleanOrNull ?: false,
                        verifiedCount = verifiedEvents.size,
                        totalCo2eKg = totalCo2e,
                        followersCount = followersIds.size,
                        followingCount = followingIds.size,
                        hasVerifiedBadge = verifiedBadge,
                        handleUpdatedAtEpochMs = runCatching {
                            val ts = profileObj["handle_updated_at"]?.jsonPrimitive?.content
                                ?: profileObj["created_at"]?.jsonPrimitive?.content
                            if (!ts.isNullOrBlank()) java.time.OffsetDateTime.parse(ts).toInstant().toEpochMilli() else 0L
                        }.getOrDefault(0L),
                        handleCustomized = profileObj["handle_customized"]?.jsonPrimitive?.booleanOrNull ?: true
                    )
                } else {
                    ConsumerProfile.empty().copy(userId = uid)
                }

                val rewards = rewardsDef.await()
                val balance = rewards.sumOf { it.pointsDelta }
                val offers = offersDef.await()
                val feedPosts = feedDef.await()

                val allFollowRows = allFollowsDef.await()
                val followerCountByUser = mutableMapOf<String, Int>()
                allFollowRows?.forEach { el ->
                    val followee = el.jsonObject["followee_id"]?.jsonPrimitive?.content
                    if (!followee.isNullOrBlank()) {
                        followerCountByUser[followee] = (followerCountByUser[followee] ?: 0) + 1
                    }
                }

                val visibleProfiles = profilesRawDef.await()?.let { raw ->
                    runCatching {
                        json.parseToJsonElement(raw).jsonArray.mapNotNull { el ->
                            val o = el.jsonObject
                            val peerId = o["user_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                            if (peerId == uid) return@mapNotNull null
                            ConnectionUser(
                                userId = peerId,
                                displayName = o["display_name"]?.jsonPrimitive?.content ?: "Member",
                                handle = o["handle"]?.jsonPrimitive?.content ?: "member",
                                totalCo2eKg = 0.0,
                                verifiedCount = 0,
                                followersCount = followerCountByUser[peerId] ?: 0,
                                isFollowing = followingIds.contains(peerId),
                                isFollower = followersIds.contains(peerId),
                                visibility = when (o["visibility"]?.jsonPrimitive?.content) {
                                    "public" -> ProfileVisibility.PUBLIC
                                    "followers_only" -> ProfileVisibility.FOLLOWERS_ONLY
                                    else -> ProfileVisibility.PRIVATE
                                },
                                bio = o["bio"]?.jsonPrimitive?.content.orEmpty()
                            )
                        }
                    }.getOrNull()
                } ?: emptyList()

                val careGuidesList = careGuidesDef.await()
                val notifs = notifsDef.await()
                val peerNameById = visibleProfiles.associateBy { it.userId }
                val leaderboardList = leaderboardRawDef.await()?.let { raw ->
                    runCatching {
                        json.parseToJsonElement(raw).jsonArray.map { el ->
                            val o = el.jsonObject
                            val lbUid = o["user_id"]?.jsonPrimitive?.content ?: ""
                            val isMe = lbUid == uid
                            val peer = peerNameById[lbUid]
                            LeaderboardEntry(
                                rank = o["rank"]?.jsonPrimitive?.intOrNull ?: 1,
                                userId = lbUid,
                                displayName = if (isMe) "${updatedProfile.displayName.ifBlank { "You" }} (You)" else peer?.displayName ?: "Member",
                                handle = if (isMe) updatedProfile.handle else peer?.handle ?: "member",
                                scoreKg = o["score"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                                isCurrentUser = isMe
                            )
                        }
                    }.getOrNull()
                } ?: emptyList()

                _state.update { snap ->
                    snap.copy(
                        profile = updatedProfile,
                        products = decodedProducts,
                        careGuides = careGuidesList,
                        myProductIds = myProdIds,
                        events = eventsList,
                        rewardHistory = rewards,
                        rewardOffers = offers,
                        pointsBalance = balance,
                        posts = feedPosts,
                        connections = visibleProfiles,
                        notifications = notifs,
                        leaderboard = leaderboardList,
                        recentProofHashes = eventsList.mapNotNull { it.proofSha256 }.toSet()
                    )
                }
            }
        }
    }

    private suspend fun fetchFeedPosts(token: String): List<FeedPost>? {
        val el = api.callRpc(
            "get_consumer_feed",
            token,
            buildJsonObject {
                put("p_limit", 25)
                put("p_offset", 0)
                put("p_mode", "discover")
            }
        ).getOrNull() ?: return null
        return runCatching {
            el.jsonArray.map { row ->
                val o = row.jsonObject
                val actionApi = o["linked_action_type"]?.jsonPrimitive?.content
                val prodName = o["linked_product_name"]?.jsonPrimitive?.content
                val actionLabel = if (!actionApi.isNullOrBlank()) {
                    val friendly = ActionType.entries.firstOrNull { it.apiValue == actionApi }?.label ?: actionApi
                    if (!prodName.isNullOrBlank()) "$friendly • $prodName" else friendly
                } else null

                FeedPost(
                    id = o["post_id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString(),
                    authorId = o["author_id"]?.jsonPrimitive?.content ?: "",
                    authorName = o["author_display_name"]?.jsonPrimitive?.content ?: "Member",
                    authorHandle = o["author_handle"]?.jsonPrimitive?.content ?: "member",
                    authorHasBadge = o["author_has_badge"]?.jsonPrimitive?.booleanOrNull ?: false,
                    text = o["text"]?.jsonPrimitive?.content ?: "",
                    timeAgo = o["created_at"]?.jsonPrimitive?.content?.take(10) ?: "",
                    linkedEventId = o["event_id"]?.jsonPrimitive?.content?.takeIf { it != "null" },
                    linkedActionLabel = actionLabel,
                    linkedCo2eKg = o["linked_co2e_kg"]?.jsonPrimitive?.doubleOrNull,
                    likeCount = o["like_count"]?.jsonPrimitive?.intOrNull ?: 0,
                    likedByMe = o["liked_by_me"]?.jsonPrimitive?.booleanOrNull ?: false,
                    edited = o["edited_at"] != null && o["edited_at"]?.jsonPrimitive?.content != "null"
                )
            }
        }.getOrNull()
    }

    private fun parseEventObject(o: JsonObject, productMap: Map<String, Product>): ActionEvent {
        val productId = o["product_id"]?.jsonPrimitive?.content ?: ""
        val actionApi = o["action_type"]?.jsonPrimitive?.content ?: "repair"
        val action = ActionType.entries.firstOrNull { it.apiValue == actionApi } ?: ActionType.REPAIR
        val statusStr = o["status"]?.jsonPrimitive?.content ?: "pending"
        val status = when (statusStr) {
            "verified" -> ProofStatus.VERIFIED
            "flagged" -> ProofStatus.FLAGGED
            "rejected" -> ProofStatus.REJECTED
            else -> ProofStatus.PENDING
        }
        val pts = o["points_awarded"]?.jsonPrimitive?.intOrNull ?: 0
        val flagReason = o["flag_reason"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
        val rejectReason = o["rejection_reason"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
        return ActionEvent(
            id = o["id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString(),
            eventGroupId = o["event_group_id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString(),
            eventCode = o["event_code"]?.jsonPrimitive?.content ?: "#GL-0000",
            productId = productId,
            productName = productMap[productId]?.name ?: "Registered Product",
            actionType = action,
            tier = o["tier"]?.jsonPrimitive?.intOrNull ?: 1,
            status = status,
            co2eSavedKg = o["co2e_saved_kg"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
            pointsAwarded = pts,
            reason = flagReason ?: rejectReason,
            proofSha256 = o["proof_sha256"]?.jsonPrimitive?.content?.takeIf { it != "null" },
            factorVersion = o["factor_version"]?.jsonPrimitive?.content ?: "v2026.1",
            timestampLabel = when (status) {
                ProofStatus.VERIFIED -> "Verified • +$pts pts"
                ProofStatus.FLAGGED -> "Flagged • Re-upload clearer proof"
                ProofStatus.REJECTED -> "Rejected"
                ProofStatus.PENDING -> "Pending brand verification"
            }
        )
    }

    suspend fun saveConsent(proofStorage: Boolean, publicProfile: Boolean, brandStats: Boolean) {
        prefs.saveConsents(proofStorage, publicProfile, brandStats)
        val token = prefs.accessToken.firstOrNull()
        val uid = prefs.userId.firstOrNull()
        if (!token.isNullOrBlank() && !uid.isNullOrBlank()) {
            val payload = buildJsonObject {
                put("consent_proof_storage", proofStorage)
                put("consent_public_profile", publicProfile)
                put("consent_aggregated_brand_stats", brandStats)
            }.toString()
            api.patchTable("profiles", "user_id=eq.$uid", token, payload)
        }
        _state.update {
            it.copy(
                profile = it.profile.copy(
                    consentProofStorage = proofStorage,
                    consentPublicProfile = publicProfile,
                    consentAggregatedBrandStats = brandStats
                )
            )
        }
    }

    suspend fun updateProfile(displayName: String, handle: String, bio: String, visibility: ProfileVisibility): Result<Unit> {
        val current = _state.value.profile
        val cleanHandle = handle.lowercase().replace(Regex("[^a-z0-9_]"), "").take(30)
        val handleChanged = cleanHandle.isNotBlank() && cleanHandle != current.handle
        if (handleChanged) {
            if (cleanHandle.length < 3) {
                return Result.failure(IllegalArgumentException("Username must be at least 3 characters (letters, numbers, underscores)."))
            }
            if (!current.canEditHandle()) {
                val days = current.daysUntilHandleEditable()
                return Result.failure(IllegalStateException("Username can only be changed 14 days after creation or last change ($days day(s) remaining)."))
            }
        }
        val finalHandle = if (handleChanged) cleanHandle else current.handle
        val finalName = SecurityGuard.sanitizeText(displayName, 100).ifBlank { current.displayName.ifBlank { "Member" } }
        val cleanBio = SecurityGuard.sanitizeText(bio, 500)

        val token = prefs.accessToken.firstOrNull()
        val uid = prefs.userId.firstOrNull()
        if (!token.isNullOrBlank() && !uid.isNullOrBlank()) {
            val safeUid = SecurityGuard.requireUuid(uid, "user")
            val visStr = when (visibility) {
                ProfileVisibility.PUBLIC -> "public"
                ProfileVisibility.FOLLOWERS_ONLY -> "followers_only"
                ProfileVisibility.PRIVATE -> "private"
            }
            val patchPayload = buildJsonObject {
                put("display_name", finalName)
                put("bio", cleanBio)
                put("visibility", visStr)
                if (handleChanged || !current.handleCustomized) {
                    put("handle", finalHandle)
                }
            }.toString()

            val patchRes = api.patchTable("profiles", "user_id=eq.$safeUid", token, patchPayload)
            if (patchRes.isFailure) {
                return Result.failure(patchRes.exceptionOrNull() ?: Exception("Profile update failed"))
            }
            syncAllFromSupabase(token, safeUid)
            return Result.success(Unit)
        }

        _state.update {
            it.copy(
                profile = it.profile.copy(
                    displayName = finalName,
                    handle = finalHandle,
                    bio = cleanBio,
                    visibility = visibility
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun searchUsers(query: String): List<ConnectionUser> {
        val token = prefs.accessToken.firstOrNull()
        if (token.isNullOrBlank()) return emptyList()
        val cleanQuery = SecurityGuard.sanitizeText(query, 60)
        val el = api.callRpc(
            "search_consumer_profiles",
            token,
            buildJsonObject { put("p_query", cleanQuery) }
        ).getOrNull() ?: return emptyList()

        val found = runCatching {
            el.jsonArray.mapNotNull { item ->
                val o = item.jsonObject
                val peerId = o["user_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                ConnectionUser(
                    userId = peerId,
                    displayName = o["display_name"]?.jsonPrimitive?.content ?: "Member",
                    handle = o["handle"]?.jsonPrimitive?.content ?: "member",
                    totalCo2eKg = 0.0,
                    verifiedCount = 0,
                    followersCount = o["followers_count"]?.jsonPrimitive?.intOrNull ?: 0,
                    isFollowing = o["is_following"]?.jsonPrimitive?.booleanOrNull ?: false,
                    isFollower = o["is_follower"]?.jsonPrimitive?.booleanOrNull ?: false,
                    visibility = when (o["visibility"]?.jsonPrimitive?.content) {
                        "public" -> ProfileVisibility.PUBLIC
                        "followers_only" -> ProfileVisibility.FOLLOWERS_ONLY
                        else -> ProfileVisibility.PRIVATE
                    },
                    bio = o["bio"]?.jsonPrimitive?.content.orEmpty(),
                    hasVerifiedBadge = o["has_verified_badge"]?.jsonPrimitive?.booleanOrNull ?: false
                )
            }
        }.getOrElse { emptyList() }

        if (found.isNotEmpty()) {
            _state.update { snap ->
                val byId = snap.connections.associateBy { it.userId }.toMutableMap()
                found.forEach { byId[it.userId] = it }
                snap.copy(connections = byId.values.toList())
            }
        }
        return found
    }

    suspend fun toggleLeaderboardOptIn(optIn: Boolean) {
        val token = prefs.accessToken.firstOrNull()
        val uid = prefs.userId.firstOrNull()
        if (!token.isNullOrBlank() && !uid.isNullOrBlank()) {
            val payload = buildJsonObject { put("leaderboard_opt_in", optIn) }.toString()
            api.patchTable("profiles", "user_id=eq.$uid", token, payload)
            syncAllFromSupabase(token, uid)
        } else {
            _state.update { it.copy(profile = it.profile.copy(leaderboardOptIn = optIn)) }
        }
    }

    fun lookupProductByCode(rawCode: String): Product? {
        val norm = rawCode.trim().removePrefix("greenloop://product/").uppercase()
        if (norm.isBlank()) return null
        return _state.value.products.firstOrNull {
            it.qrCode.equals(norm, ignoreCase = true) || it.sku.equals(norm, ignoreCase = true)
        }
    }

    suspend fun submitActionEvent(
        product: Product,
        actionType: ActionType,
        tier: Int,
        proofFile: File?,
        proofSha256: String?,
        isBlurred: Boolean
    ): Result<ActionEvent> {
        val token = prefs.accessToken.firstOrNull()
        val uid = prefs.userId.firstOrNull()
        if (token.isNullOrBlank() || uid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Sign in required to submit action proof"))
        }
        if (!SecurityGuard.isRuntimeTrusted(context)) {
            return Result.failure(SecurityException("Untrusted runtime environment detected"))
        }
        val safeUid = SecurityGuard.requireUuid(uid, "user")
        val safeProdId = SecurityGuard.requireUuid(product.id, "product")

        val objKey = "$safeUid/${UUID.randomUUID()}.jpg"
        if (proofFile != null) {
            ProofUploadWorker.enqueue(context, proofFile.absolutePath, objKey)
        }

        val rpcRes = api.callRpc(
            "submit_action_event",
            token,
            buildJsonObject {
                put("p_product_id", safeProdId)
                put("p_action_type", actionType.apiValue)
                put("p_tier", tier)
                if (proofFile != null) {
                    put("p_proof_storage_key", objKey)
                    put("p_proof_mime", "image/jpeg")
                }
                if (proofSha256 != null) put("p_proof_sha256", proofSha256)
                put("p_proof_is_blurred", isBlurred)
            }
        )

        if (rpcRes.isFailure) {
            return Result.failure(rpcRes.exceptionOrNull() ?: Exception("Action submission failed"))
        }

        val serverEvent = parseEventObject(rpcRes.getOrThrow().jsonObject, mapOf(product.id to product))
        syncAllFromSupabase(token, uid)
        return Result.success(serverEvent)
    }

    suspend fun createPost(text: String, linkedEvent: ActionEvent?) {
        val token = prefs.accessToken.firstOrNull()
        val uid = prefs.userId.firstOrNull()
        if (token.isNullOrBlank() || uid.isNullOrBlank()) return
        val safeUid = SecurityGuard.requireUuid(uid, "user")
        val cleanText = SecurityGuard.sanitizeText(text, 2000)
        if (cleanText.isBlank()) return

        val payload = buildJsonObject {
            put("author_id", safeUid)
            put("text", cleanText)
            if (linkedEvent != null && SecurityGuard.isValidUuid(linkedEvent.id)) {
                put("event_id", linkedEvent.id)
            }
        }.toString()
        val res = api.postTable("posts", token, payload)
        if (res.isSuccess) {
            syncAllFromSupabase(token, uid)
        }
    }

    suspend fun toggleLike(postId: String) {
        if (!SecurityGuard.isValidUuid(postId)) return
        val safePostId = SecurityGuard.requireUuid(postId, "post")
        val existing = _state.value.posts.firstOrNull { it.id == safePostId }
        val nextLiked = !(existing?.likedByMe ?: false)

        val token = prefs.accessToken.firstOrNull()
        val uid = prefs.userId.firstOrNull()
        if (!token.isNullOrBlank() && !uid.isNullOrBlank()) {
            val safeUid = SecurityGuard.requireUuid(uid, "user")
            if (nextLiked) {
                val payload = buildJsonObject {
                    put("post_id", safePostId)
                    put("user_id", safeUid)
                }.toString()
                api.upsertTable("post_likes", "post_id,user_id", token, payload)
            } else {
                api.deleteTable("post_likes", "post_id=eq.$safePostId&user_id=eq.$safeUid", token)
            }
        }

        _state.update { snap ->
            snap.copy(
                posts = snap.posts.map {
                    if (it.id == postId) {
                        it.copy(likedByMe = nextLiked, likeCount = (it.likeCount + if (nextLiked) 1 else -1).coerceAtLeast(0))
                    } else it
                }
            )
        }
    }

    suspend fun toggleFollow(userId: String) {
        if (!SecurityGuard.isValidUuid(userId)) return
        val safeTargetId = SecurityGuard.requireUuid(userId, "target user")
        val currentlyFollowing = _state.value.connections.firstOrNull { it.userId == safeTargetId }?.isFollowing ?: false
        val token = prefs.accessToken.firstOrNull()
        val uid = prefs.userId.firstOrNull()
        if (!token.isNullOrBlank() && !uid.isNullOrBlank()) {
            val safeUid = SecurityGuard.requireUuid(uid, "user")
            if (!currentlyFollowing) {
                val payload = buildJsonObject {
                    put("follower_id", safeUid)
                    put("followee_id", safeTargetId)
                }.toString()
                api.postTable("follows", token, payload)
            } else {
                api.deleteTable("follows", "follower_id=eq.$safeUid&followee_id=eq.$safeTargetId", token)
            }
            syncAllFromSupabase(token, safeUid)
        }
    }

    suspend fun reportAndBlock(targetId: String, reason: String, alsoBlock: Boolean) {
        if (!SecurityGuard.isValidUuid(targetId)) return
        val safeTargetId = SecurityGuard.requireUuid(targetId, "target")
        val cleanReason = SecurityGuard.sanitizeText(reason, 500).ifBlank { "Inappropriate content" }
        val token = prefs.accessToken.firstOrNull()
        val uid = prefs.userId.firstOrNull()
        if (!token.isNullOrBlank() && !uid.isNullOrBlank()) {
            val safeUid = SecurityGuard.requireUuid(uid, "user")
            val repPayload = buildJsonObject {
                put("reporter_id", safeUid)
                put("target_type", "post")
                put("target_id", safeTargetId)
                put("reason", cleanReason)
            }.toString()
            api.postTable("reports", token, repPayload)
            if (alsoBlock) {
                val blkPayload = buildJsonObject {
                    put("blocker_id", safeUid)
                    put("blocked_id", safeTargetId)
                }.toString()
                api.upsertTable("blocks", "blocker_id,blocked_id", token, blkPayload)
            }
            syncAllFromSupabase(token, safeUid)
        }
    }

    suspend fun redeemOffer(offer: RewardOffer): Result<String> {
        val token = prefs.accessToken.firstOrNull()
        val uid = prefs.userId.firstOrNull()
        if (token.isNullOrBlank() || uid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Sign in required to redeem vouchers"))
        }

        val res = api.callRpc(
            "redeem_reward_offer",
            token,
            buildJsonObject { put("p_offer_id", offer.id) }
        )
        return if (res.isSuccess) {
            val code = res.getOrThrow().jsonObject["voucher_code"]?.jsonPrimitive?.content ?: "GL-REDEEMED"
            syncAllFromSupabase(token, uid)
            Result.success(code)
        } else {
            Result.failure(res.exceptionOrNull() ?: IllegalStateException("Redemption failed"))
        }
    }

    suspend fun exportUserDataJsonRemote(): Result<String> {
        val token = prefs.accessToken.firstOrNull()
        if (token.isNullOrBlank()) {
            return Result.success(exportUserDataJson())
        }
        return api.callRpc("export_my_data", token, buildJsonObject {}).map { it.toString() }
    }

    fun exportUserDataJson(): String {
        val snap = _state.value
        return """
            {
              "user_id": "${snap.profile.userId}",
              "profile": { "handle": "@${snap.profile.handle}", "visibility": "${snap.profile.visibility.name}" },
              "verified_events": ${snap.events.count { it.status == ProofStatus.VERIFIED }},
              "total_co2e_kg": ${snap.profile.totalCo2eKg},
              "points_balance": ${snap.pointsBalance}
            }
        """.trimIndent()
    }

    suspend fun diagnoseIssue(product: Product, problemText: String, errorCode: String): Result<AiDiagnosisResult> {
        val token = prefs.accessToken.firstOrNull()
        if (token.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Sign in required to run AI diagnosis"))
        }
        val safeProdId = SecurityGuard.requireUuid(product.id, "product")
        val cleanProblem = SecurityGuard.sanitizeText(problemText, 600)
        val cleanCode = SecurityGuard.sanitizeText(errorCode, 40).uppercase()
        val payload = buildJsonObject {
            put("productId", safeProdId)
            put("problemText", cleanProblem)
            put("errorCode", cleanCode)
        }.toString()
        val res = api.invokeEdgeFunction("diagnose-issue", token, payload)
        return res.mapCatching { raw ->
            json.decodeFromString<AiDiagnosisResult>(raw)
        }
    }

    suspend fun signOut() {
        realtime.disconnect()
        prefs.clear()
        _state.value = GreenLoopDataSnapshot(isAuthenticated = false)
    }

    suspend fun deleteAccount() {
        realtime.disconnect()
        val token = prefs.accessToken.firstOrNull()
        if (!token.isNullOrBlank()) {
            api.invokeEdgeFunction("delete-account", token)
        }
        prefs.clear()
        _state.value = GreenLoopDataSnapshot(isAuthenticated = false)
    }
}
