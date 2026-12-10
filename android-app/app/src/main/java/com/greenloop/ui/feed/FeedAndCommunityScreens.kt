package com.greenloop.ui.feed

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.compose.collectAsLazyPagingItems
import com.greenloop.data.model.PostDto
import com.greenloop.ui.components.GreenCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.theme.MonoMetricStyle
import com.greenloop.ui.theme.SuccessContainer
import com.greenloop.ui.theme.SuccessGreen
import com.greenloop.viewmodel.SocialViewModel

/** Screen #16: Feed (Home) with Paging 3 */
@Composable
fun FeedScreen(
    vm: SocialViewModel,
    onOpenLeaderboard: () -> Unit,
    onCreatePost: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val state by vm.state.collectAsState()
    val items = vm.feedPosts.collectAsLazyPagingItems()

    Column(modifier = Modifier.fillMaxSize()) {
        GreenLoopTopBar(
            title = "GreenLoop",
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenLeaderboard, shape = CircleShape) {
                        Text("Leaderboard")
                    }
                    IconButton(onClick = onCreatePost) {
                        Icon(Icons.Default.AddCircle, contentDescription = "Create post", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            },
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !state.verifiedOnlyFeed,
                onClick = { vm.toggleFeedFilter(false) },
                label = { Text("Following") },
            )
            FilterChip(
                selected = state.verifiedOnlyFeed,
                onClick = { vm.toggleFeedFilter(true) },
                label = { Text("Verified only") },
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 100.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items.itemCount) { index ->
                items[index]?.let { post ->
                    PostCard(
                        post = post,
                        onOpenPost = { onOpenPost(post.id) },
                        onOpenAuthor = { onOpenProfile(post.author_id) },
                    )
                }
            }
        }
    }
}

@Composable
fun PostCard(
    post: PostDto,
    onOpenPost: () -> Unit,
    onOpenAuthor: () -> Unit,
) {
    GreenCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onOpenAuthor, contentPadding = PaddingValues(0.dp)) {
                Text("${post.author_name} (@${post.author_handle})", style = MaterialTheme.typography.titleMedium)
            }
            if (post.verified_badge) {
                Surface(shape = CircleShape, color = SuccessContainer) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(14.dp))
                        Text("Verified", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                    }
                }
            }
        }
        Text(post.text, style = MaterialTheme.typography.bodyLarge)
        post.linked_event?.let { ev ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Linked: ${ev.action_type}", style = MaterialTheme.typography.labelSmall)
                    Text("${ev.co2e_kg} kg CO2e", style = MonoMetricStyle.copy(color = SuccessGreen))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${post.likes_count} likes", style = MaterialTheme.typography.labelSmall)
            TextButton(onClick = onOpenPost) { Text("Open post") }
        }
    }
}

/** Screen #17: Post Detail */
@Composable
fun PostDetailScreen(
    postId: String,
    vm: SocialViewModel,
    onBack: () -> Unit,
    onReport: (targetType: String, targetId: String, authorId: String) -> Unit,
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(postId) { vm.loadPost(postId) }

    Scaffold(topBar = { GreenLoopTopBar("Post", onBack = onBack) }) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val post = state.selectedPost
            if (post == null) {
                Text("Loading post...")
            } else {
                PostCard(post = post, onOpenPost = {}, onOpenAuthor = {})
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.toggleLike(post.id) }, shape = CircleShape) {
                        Icon(Icons.Default.Favorite, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (post.liked_by_me) "Liked (${post.likes_count})" else "Like (${post.likes_count})")
                    }
                    OutlinedButton(onClick = { onReport("post", post.id, post.author_id) }, shape = CircleShape) {
                        Text("Report / Block")
                    }
                }
            }
        }
    }
}

/** Screen #18: Create Post */
@Composable
fun CreatePostScreen(
    vm: SocialViewModel,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var text by remember { mutableStateOf("") }
    var eventId by remember { mutableStateOf("") }
    var blurSensitive by remember { mutableStateOf(true) }

    Scaffold(topBar = { GreenLoopTopBar("Create post", onBack = onBack) }) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            GreenCard {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Share your repair or circularity tip") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = eventId,
                    onValueChange = { eventId = it },
                    label = { Text("Optional verified event ID (to earn Verified badge)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = blurSensitive, onCheckedChange = { blurSensitive = it })
                    Text("Blur faces and street addresses if photo attached")
                }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { vm.createPost(text, eventId.ifBlank { null }, blurSensitive, onBack) },
                enabled = text.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Publish post")
            }
        }
    }
}

/** Screen #22: Report & Block */
@Composable
fun ReportBlockScreen(
    targetType: String,
    targetId: String,
    targetUserId: String?,
    vm: SocialViewModel,
    onBack: () -> Unit,
) {
    var reason by remember { mutableStateOf("Suspicious or fake sustainability claim") }
    var alsoBlock by remember { mutableStateOf(true) }
    val reasons = listOf(
        "Suspicious or fake sustainability claim",
        "Spam or promotional content",
        "Harassment or abusive language",
        "Personal info / privacy exposure",
    )

    Scaffold(topBar = { GreenLoopTopBar("Report or block", onBack = onBack) }) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Select a reason", style = MaterialTheme.typography.headlineMedium)
            GreenCard {
                reasons.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == r, onClick = { reason = r })
                        Text(r, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (targetUserId != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoBlock, onCheckedChange = { alsoBlock = it })
                        Text("Also block this user from viewing my profile & posts")
                    }
                }
            }
            Button(
                onClick = {
                    vm.reportAndOptionallyBlock(targetType, targetId, reason, if (alsoBlock) targetUserId else null, onBack)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Submit report")
            }
        }
    }
}
