package com.greenloop.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.greenloop.data.model.*
import com.greenloop.data.repository.GreenLoopRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SocialUiState(
    val myProfile: ProfileDto? = null,
    val viewedProfile: ProfileDto? = null,
    val selectedPost: PostDto? = null,
    val connections: ConnectionsResponse = ConnectionsResponse(),
    val leaderboard: LeaderboardResponse = LeaderboardResponse(),
    val verifiedOnlyFeed: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

@HiltViewModel
class SocialViewModel @Inject constructor(
    private val repo: GreenLoopRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SocialUiState())
    val state: StateFlow<SocialUiState> = _state.asStateFlow()

    private val verifiedFilter = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val feedPosts: Flow<PagingData<PostDto>> = verifiedFilter
        .flatMapLatest { repo.feedStream(it) }
        .cachedIn(viewModelScope)

    fun toggleFeedFilter(verifiedOnly: Boolean) {
        verifiedFilter.value = verifiedOnly
        _state.value = _state.value.copy(verifiedOnlyFeed = verifiedOnly)
    }

    fun loadMyProfile() {
        viewModelScope.launch {
            runCatching { repo.getMyProfile() }
                .onSuccess { p -> _state.value = _state.value.copy(myProfile = p, error = null) }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message) }
        }
    }

    fun updateMyProfile(handle: String, displayName: String, bio: String, visibility: String, onDone: () -> Unit) {
        viewModelScope.launch {
            runCatching { repo.upsertMyProfile(ProfileUpsertRequest(handle, displayName, bio, visibility)) }
                .onSuccess { p ->
                    _state.value = _state.value.copy(myProfile = p, message = "Profile updated")
                    onDone()
                }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message) }
        }
    }

    fun loadPublicProfile(userId: String) {
        viewModelScope.launch {
            runCatching { repo.getPublicProfile(userId) }
                .onSuccess { p -> _state.value = _state.value.copy(viewedProfile = p, error = null) }
                .onFailure { e -> _state.value = _state.value.copy(viewedProfile = null, error = e.message) }
        }
    }

    fun toggleFollow(userId: String, currentlyFollowing: Boolean) {
        viewModelScope.launch {
            runCatching {
                if (currentlyFollowing) repo.unfollowUser(userId) else repo.followUser(userId)
            }.onSuccess { loadPublicProfile(userId) }
        }
    }

    fun loadPost(postId: String) {
        viewModelScope.launch {
            runCatching { repo.getPost(postId) }
                .onSuccess { p -> _state.value = _state.value.copy(selectedPost = p) }
        }
    }

    fun toggleLike(postId: String) {
        viewModelScope.launch {
            runCatching { repo.toggleLike(postId) }
                .onSuccess { loadPost(postId) }
        }
    }

    fun createPost(text: String, eventId: String?, isBlurred: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            runCatching { repo.createPost(text, eventId, isBlurred, null) }
                .onSuccess {
                    _state.value = _state.value.copy(message = "Post published")
                    onDone()
                }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message) }
        }
    }

    fun loadConnections() {
        viewModelScope.launch {
            runCatching { repo.getConnections() }
                .onSuccess { c -> _state.value = _state.value.copy(connections = c) }
        }
    }

    fun loadLeaderboard() {
        viewModelScope.launch {
            runCatching { repo.getLeaderboard() }
                .onSuccess { lb -> _state.value = _state.value.copy(leaderboard = lb) }
        }
    }

    fun reportAndOptionallyBlock(targetType: String, targetId: String, reason: String, blockUserId: String?, onDone: () -> Unit) {
        viewModelScope.launch {
            runCatching {
                repo.submitReport(targetType, targetId, reason)
                if (blockUserId != null) repo.blockUser(blockUserId)
            }.onSuccess {
                _state.value = _state.value.copy(message = "Report submitted to moderation queue")
                onDone()
            }
        }
    }
}
