package com.greenloop.ui.community

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.paging.compose.collectAsLazyPagingItems
import com.greenloop.domain.ActionEvent
import com.greenloop.domain.FeedPost
import com.greenloop.domain.ProfileVisibility
import com.greenloop.domain.ProofStatus
import com.greenloop.ui.components.GreenLoopCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.components.StatusPill
import com.greenloop.ui.theme.*
import com.greenloop.viewmodel.GreenLoopViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Screen 13: My Profile
@Composable
fun MyProfileScreen(
    vm: GreenLoopViewModel,
    onEditProfile: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenConnections: () -> Unit,
    onOpenMyProducts: () -> Unit,
    onOpenPost: (String) -> Unit,
    onLogout: () -> Unit
) {
    val snap by vm.state.collectAsState()
    val p = snap.profile
    var tab by remember { mutableStateOf(0) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(
            title = "GreenLoop",
            trailing = {
                Row {
                    IconButton(onClick = onOpenNotifications) { Icon(Icons.Default.Notifications, contentDescription = "Notifications") }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = "Privacy Settings") }
                    IconButton(onClick = { showLogoutConfirm = true }) { Icon(Icons.Default.Logout, contentDescription = "Log out") }
                }
            }
        )

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GreenLoopCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(p.displayName.ifBlank { "Member" }, style = MaterialTheme.typography.headlineMedium)
                            if (p.hasVerifiedBadge) {
                                Icon(Icons.Default.Verified, contentDescription = "Verified Green User", tint = GreenLoopSuccess, modifier = Modifier.size(20.dp))
                            }
                        }
                        Text(
                            if (p.handle.isNotBlank()) "@${p.handle} • ${p.visibility.label}" else p.visibility.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = GreenLoopOnSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onEditProfile, shape = CircleShape) { Text("Edit") }
                }
                if (p.bio.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(p.bio, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatCell("${p.verifiedCount}", "Verified")
                    StatCell("${String.format("%.1f", p.totalCo2eKg)} kg", "CO2e saved")
                    Box(modifier = Modifier.clickable { onOpenConnections() }) {
                        StatCell("${p.followersCount}", "Followers")
                    }
                }
            }

            TabRow(selectedTabIndex = tab, containerColor = GreenLoopSurface) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("My products") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Posts") })
            }

            if (tab == 0) {
                val owned = snap.products.filter { snap.myProductIds.contains(it.id) }
                if (owned.isEmpty()) {
                    GreenLoopCard {
                        Text(
                            "No registered products yet. Scan a product QR code to add your first item.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GreenLoopOnSurfaceVariant
                        )
                    }
                } else {
                    owned.forEach { prod ->
                        GreenLoopCard(modifier = Modifier.clickable { onOpenMyProducts() }) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(prod.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${snap.events.count { it.productId == prod.id && it.status == ProofStatus.VERIFIED }} verified actions logged", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null)
                            }
                        }
                    }
                }
            } else {
                val myPosts = snap.posts.filter { it.authorId == p.userId }
                if (myPosts.isEmpty()) {
                    GreenLoopCard {
                        Text(
                            "No posts yet. Share a verified repair from the Feed tab!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GreenLoopOnSurfaceVariant
                        )
                    }
                } else {
                    myPosts.forEach { post -> PostCard(post, onClick = { onOpenPost(post.id) }, onLike = { vm.toggleLike(post.id) }, onAuthorClick = {}) }
                }
            }

            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = { showLogoutConfirm = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = CircleShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GreenLoopError)
            ) {
                Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Log out")
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Log out of GreenLoop?") },
            text = { Text("You will be signed out on this device and returned to login.") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutConfirm = false
                    vm.signOut(onLogout)
                }) { Text("Log out", color = GreenLoopError) }
            },
            dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StatCell(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = GreenLoopOnSurfaceVariant)
    }
}

// Screen 14: Edit Profile
@Composable
fun EditProfileScreen(vm: GreenLoopViewModel, onBack: () -> Unit) {
    val snap by vm.state.collectAsState()
    val errorMsg by vm.statusMessage.collectAsState()
    val isBusy by vm.isBusy.collectAsState()

    var name by remember(snap.profile.userId, snap.profile.displayName) { mutableStateOf(snap.profile.displayName) }
    var handle by remember(snap.profile.userId, snap.profile.handle) { mutableStateOf(snap.profile.handle) }
    var bio by remember(snap.profile.userId, snap.profile.bio) { mutableStateOf(snap.profile.bio) }
    var vis by remember(snap.profile.userId, snap.profile.visibility) { mutableStateOf(snap.profile.visibility) }

    val canChangeHandle = snap.profile.canEditHandle()
    val daysRemaining = snap.profile.daysUntilHandleEditable()
    val duplicateLocal = remember(handle, snap.connections, snap.profile.handle) {
        val norm = handle.trim().lowercase()
        norm.isNotBlank() &&
            norm != snap.profile.handle.lowercase() &&
            snap.connections.any { it.handle.equals(norm, ignoreCase = true) }
    }

    LaunchedEffect(Unit) { vm.clearMessage() }

    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface).verticalScroll(rememberScrollState())) {
        GreenLoopTopBar(title = "Edit profile", onBack = onBack)
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(100) },
                label = { Text("Display name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = handle,
                onValueChange = {
                    if (canChangeHandle) {
                        handle = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(30)
                        vm.clearMessage()
                    }
                },
                enabled = canChangeHandle,
                label = { Text("Username (unique @handle)") },
                prefix = { Text("@") },
                supportingText = {
                    when {
                        !canChangeHandle -> Text("Username can be changed again in $daysRemaining day(s) (14-day cooldown).")
                        duplicateLocal -> Text("This username is already taken.", color = GreenLoopError)
                        else -> Text("Unique handle (min 3 chars). Changing it starts a 14-day cooldown.")
                    }
                },
                isError = duplicateLocal,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(500) },
                label = { Text("Bio") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            Text("Visibility", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfileVisibility.entries.forEach { v ->
                    FilterChip(selected = vis == v, onClick = { vis = v }, label = { Text(v.label) })
                }
            }

            if (errorMsg != null) {
                GreenLoopCard(containerColor = GreenLoopErrorContainer) {
                    Text(errorMsg!!, color = GreenLoopError, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Button(
                onClick = {
                    vm.updateProfile(name, handle, bio, vis) {
                        onBack()
                    }
                },
                enabled = !isBusy && name.isNotBlank() && handle.length >= 3 && !duplicateLocal,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Save changes")
                }
            }
        }
    }
}

// Screen 15: Public Profile (Other Consumer)
@Composable
fun PublicProfileScreen(
    vm: GreenLoopViewModel,
    userId: String,
    onBack: () -> Unit,
    onReportBlock: (String) -> Unit,
    onOpenPost: (String) -> Unit
) {
    val snap by vm.state.collectAsState()
    val user = snap.connections.firstOrNull { it.userId == userId }
    val userPosts = snap.posts.filter { it.authorId == userId }

    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface).verticalScroll(rememberScrollState())) {
        GreenLoopTopBar(
            title = user?.let { "@${it.handle}" } ?: "Profile",
            onBack = onBack,
            trailing = {
                if (user != null) {
                    IconButton(onClick = { onReportBlock(user.userId) }) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "Report or block")
                    }
                }
            }
        )

        if (user == null) {
            Box(Modifier.padding(16.dp)) {
                GreenLoopCard { Text("This profile is private or unavailable.", color = GreenLoopOnSurfaceVariant) }
            }
            return
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GreenLoopCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(user.displayName, style = MaterialTheme.typography.headlineMedium)
                            Icon(Icons.Default.Verified, contentDescription = null, tint = GreenLoopSuccess, modifier = Modifier.size(18.dp))
                        }
                        Text("@${user.handle}", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                    }
                    Button(
                        onClick = { vm.toggleFollow(user.userId) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (user.isFollowing) GreenLoopSurfaceContainer else GreenLoopPrimary,
                            contentColor = if (user.isFollowing) GreenLoopOnSurface else MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(if (user.isFollowing) "Following" else "Follow")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatCell("${user.verifiedCount}", "Verified")
                    StatCell("${user.totalCo2eKg.toInt()} kg", "CO2e saved")
                    StatCell("${user.followersCount}", "Followers")
                }
            }

            Text("Posts", style = MaterialTheme.typography.titleMedium)
            if (userPosts.isEmpty()) {
                GreenLoopCard { Text("No visible posts yet.", color = GreenLoopOnSurfaceVariant) }
            } else {
                userPosts.forEach { post ->
                    PostCard(post, onClick = { onOpenPost(post.id) }, onLike = { vm.toggleLike(post.id) }, onAuthorClick = {})
                }
            }
        }
    }
}

// Screen 16: Feed (Home) with Paging 3 + User Profile Search
@Composable
fun FeedScreen(
    vm: GreenLoopViewModel,
    onOpenLeaderboard: () -> Unit,
    onCreatePost: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenProfile: (String) -> Unit
) {
    val pagingItems = vm.pagedFeed.collectAsLazyPagingItems()
    val snap by vm.state.collectAsState()
    val remoteResults by vm.searchResults.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(searchQuery) {
        if (searchQuery.trim().length >= 2) {
            vm.searchUsers(searchQuery.trim())
        }
    }

    val matchingUsers = remember(searchQuery, snap.connections, remoteResults) {
        val q = searchQuery.trim().lowercase().removePrefix("@")
        if (q.isBlank()) emptyList()
        else {
            val combined = (remoteResults + snap.connections).distinctBy { it.userId }
            combined.filter {
                it.handle.lowercase().contains(q) || it.displayName.lowercase().contains(q)
            }
        }
    }

    Scaffold(
        containerColor = GreenLoopSurface,
        floatingActionButton = {
            FloatingActionButton(onClick = onCreatePost, containerColor = GreenLoopPrimary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                Icon(Icons.Default.Add, contentDescription = "Create post")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            GreenLoopTopBar(
                title = "GreenLoop",
                trailing = {
                    OutlinedButton(onClick = onOpenLeaderboard, shape = CircleShape) {
                        Icon(Icons.Default.Leaderboard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Leaderboard")
                    }
                }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(60) },
                        placeholder = { Text("Search user profiles by @username or name") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (searchQuery.isNotBlank()) {
                    if (matchingUsers.isEmpty()) {
                        item {
                            GreenLoopCard {
                                Text(
                                    "No visible profiles matched \"${searchQuery.trim()}\". Private accounts stay hidden by default.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GreenLoopOnSurfaceVariant
                                )
                            }
                        }
                    } else {
                        item {
                            Text("Matching profiles (${matchingUsers.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(matchingUsers, key = { it.userId }) { user ->
                            GreenLoopCard(modifier = Modifier.clickable { onOpenProfile(user.userId) }) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                            if (user.hasVerifiedBadge) {
                                                Icon(Icons.Default.Verified, contentDescription = null, tint = GreenLoopSuccess, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text(
                                            "@${user.handle} • ${user.followersCount} followers",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = GreenLoopOnSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(onClick = { vm.toggleFollow(user.userId) }, shape = CircleShape) {
                                        Text(if (user.isFollowing) "Following" else "Follow")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("Discover", GreenLoopPrimary, MaterialTheme.colorScheme.onPrimary)
                        StatusPill("Verified first", GreenLoopSuccessContainer, GreenLoopOnSuccessContainer)
                        if (snap.isRealtimeLive) {
                            StatusPill("Live WS", GreenLoopSuccessContainer, GreenLoopSuccess)
                        }
                    }
                }
                if (pagingItems.itemCount == 0) {
                    item {
                        GreenLoopCard {
                            Text(
                                "No community posts yet. Share your first repair or eco action using +!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = GreenLoopOnSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(pagingItems.itemCount) { index ->
                        val post = pagingItems[index]
                        if (post != null) {
                            PostCard(
                                post = post,
                                onClick = { onOpenPost(post.id) },
                                onLike = { vm.toggleLike(post.id) },
                                onAuthorClick = { onOpenProfile(post.authorId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PostCard(
    post: FeedPost,
    onClick: () -> Unit,
    onLike: () -> Unit,
    onAuthorClick: () -> Unit
) {
    GreenLoopCard(modifier = Modifier.clickable { onClick() }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.clickable { onAuthorClick() }
            ) {
                Text(post.authorName, style = MaterialTheme.typography.titleMedium)
                if (post.timeAgo.isNotBlank()) {
                    Text("• ${post.timeAgo}", style = MaterialTheme.typography.labelSmall, color = GreenLoopOnSurfaceVariant)
                }
            }
            if (post.linkedEventId != null) {
                StatusPill("Verified", GreenLoopSuccessContainer, GreenLoopOnSuccessContainer)
            } else {
                StatusPill("Text post", GreenLoopSurfaceContainer, GreenLoopOnSurfaceVariant)
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(post.text, style = MaterialTheme.typography.bodyMedium)

        if (post.linkedActionLabel != null && post.linkedCo2eKg != null) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GreenLoopSurfaceLow, shape = MaterialTheme.shapes.medium)
                    .padding(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Linked: ${post.linkedActionLabel}", style = MaterialTheme.typography.labelLarge, color = GreenLoopPrimary)
                    Text("${post.linkedCo2eKg} kg CO2e", style = MaterialTheme.typography.labelLarge, color = GreenLoopSuccess)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onLike, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (post.likedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (post.likedByMe) GreenLoopSecondary else GreenLoopOnSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text("${post.likeCount}", style = MaterialTheme.typography.labelSmall, color = GreenLoopOnSurfaceVariant)
        }
    }
}

// Screen 17: Post Detail
@Composable
fun PostDetailScreen(
    vm: GreenLoopViewModel,
    postId: String,
    onBack: () -> Unit,
    onReport: (String) -> Unit
) {
    val snap by vm.state.collectAsState()
    val post = snap.posts.firstOrNull { it.id == postId }

    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface).verticalScroll(rememberScrollState())) {
        GreenLoopTopBar(
            title = "Post",
            onBack = onBack,
            trailing = {
                if (post != null) {
                    IconButton(onClick = { onReport(post.authorId) }) {
                        Icon(Icons.Default.Flag, contentDescription = "Report")
                    }
                }
            }
        )
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (post == null) {
                GreenLoopCard { Text("Post not found.", color = GreenLoopOnSurfaceVariant) }
            } else {
                PostCard(post, onClick = {}, onLike = { vm.toggleLike(post.id) }, onAuthorClick = {})
                Text("Likes do not affect feed rank. Verified posts always appear first.", style = MaterialTheme.typography.labelSmall, color = GreenLoopOnSurfaceVariant)
            }
        }
    }
}

// Screen 18: Create Post
@Composable
fun CreatePostScreen(vm: GreenLoopViewModel, onBack: () -> Unit) {
    val snap by vm.state.collectAsState()
    var text by remember { mutableStateOf("") }
    val verifiedEvents = snap.events.filter { it.status == ProofStatus.VERIFIED }
    var linkedEvent by remember { mutableStateOf<ActionEvent?>(verifiedEvents.firstOrNull()) }

    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface).verticalScroll(rememberScrollState())) {
        GreenLoopTopBar(title = "Create post", onBack = onBack)
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Share what you repaired or saved") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Link a verified action (optional)", style = MaterialTheme.typography.titleMedium)
            Text("Only posts linked to a verified event show a Verified badge.", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)

            verifiedEvents.forEach { ev ->
                val selected = linkedEvent?.id == ev.id
                GreenLoopCard(
                    modifier = Modifier.clickable { linkedEvent = if (selected) null else ev },
                    containerColor = if (selected) GreenLoopSuccessContainer else MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${ev.actionType.label} • ${ev.productName}", fontWeight = FontWeight.SemiBold)
                        Text("${ev.co2eSavedKg} kg CO2e saved", color = GreenLoopSuccess)
                    }
                }
            }

            Button(
                onClick = { vm.createPost(text, linkedEvent, onBack) },
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
            ) {
                Text("Publish post")
            }
        }
    }
}

// Screen 19: Followers, Following & People Search
@Composable
fun ConnectionsScreen(vm: GreenLoopViewModel, onBack: () -> Unit, onOpenProfile: (String) -> Unit) {
    val snap by vm.state.collectAsState()
    val remoteResults by vm.searchResults.collectAsState()
    var tab by remember { mutableStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(searchQuery) {
        if (searchQuery.trim().length >= 2) {
            vm.searchUsers(searchQuery.trim())
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface)) {
        GreenLoopTopBar(title = "Connections", onBack = onBack)

        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it.take(60)
                    if (it.isNotBlank()) tab = 2
                },
                placeholder = { Text("Search users by @username or name") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        TabRow(selectedTabIndex = tab, containerColor = GreenLoopSurface) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Followers (${snap.profile.followersCount})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Following (${snap.profile.followingCount})") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Find people") })
        }

        val combinedPool = remember(snap.connections, remoteResults) {
            (remoteResults + snap.connections).distinctBy { it.userId }
        }
        val baseList = when (tab) {
            0 -> snap.connections.filter { it.isFollower }
            1 -> snap.connections.filter { it.isFollowing }
            else -> combinedPool
        }
        val q = searchQuery.trim().lowercase().removePrefix("@")
        val list = if (q.isBlank()) baseList else baseList.filter {
            it.handle.lowercase().contains(q) || it.displayName.lowercase().contains(q)
        }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (list.isEmpty()) {
                item {
                    GreenLoopCard {
                        Text(
                            when {
                                q.isNotBlank() -> "No visible profiles matched \"${searchQuery.trim()}\"."
                                tab == 0 -> "No followers yet."
                                tab == 1 -> "You aren't following anyone yet."
                                else -> "No public profiles available yet."
                            },
                            color = GreenLoopOnSurfaceVariant
                        )
                    }
                }
            } else {
                items(list, key = { it.userId }) { user ->
                    GreenLoopCard(modifier = Modifier.clickable { onOpenProfile(user.userId) }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                    if (user.hasVerifiedBadge) {
                                        Icon(Icons.Default.Verified, contentDescription = null, tint = GreenLoopSuccess, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text("@${user.handle}", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                            }
                            OutlinedButton(onClick = { vm.toggleFollow(user.userId) }, shape = CircleShape) {
                                Text(if (user.isFollowing) "Remove" else "Follow")
                            }
                        }
                    }
                }
            }
        }
    }
}

// Screen 20: Leaderboard
@Composable
fun LeaderboardScreen(vm: GreenLoopViewModel, onBack: () -> Unit) {
    val snap by vm.state.collectAsState()
    val monthTitle = remember {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
    }

    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface).verticalScroll(rememberScrollState())) {
        GreenLoopTopBar(title = "Leaderboard", onBack = onBack)
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("$monthTitle Green Score", style = MaterialTheme.typography.titleMedium)
                StatusPill("Verified only", GreenLoopSuccessContainer, GreenLoopOnSuccessContainer)
            }

            if (snap.leaderboard.isEmpty()) {
                GreenLoopCard {
                    Text(
                        "No ranked members yet for $monthTitle. Opt in below and log 2+ verified actions to qualify.",
                        color = GreenLoopOnSurfaceVariant
                    )
                }
            } else {
                snap.leaderboard.forEach { row ->
                    GreenLoopCard(
                        containerColor = if (row.isCurrentUser) GreenLoopSuccessContainer else MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("#${row.rank}", style = MaterialTheme.typography.titleLarge, color = GreenLoopPrimary)
                                Text(row.displayName, style = MaterialTheme.typography.titleMedium)
                            }
                            Text("${row.scoreKg.toInt()} kg", style = MaterialTheme.typography.titleMedium, color = GreenLoopSuccess)
                        }
                    }
                }
            }

            GreenLoopCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Show me on leaderboard", style = MaterialTheme.typography.titleMedium)
                        Text("Requires 2+ verified actions this month", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                    }
                    Switch(checked = snap.profile.leaderboardOptIn, onCheckedChange = { vm.toggleLeaderboardOptIn(it) })
                }
            }
        }
    }
}

// Screen 21: My Products
@Composable
fun MyProductsScreen(vm: GreenLoopViewModel, onBack: () -> Unit, onAddViaQr: () -> Unit, onLogAction: (com.greenloop.domain.Product) -> Unit) {
    val snap by vm.state.collectAsState()
    val owned = snap.products.filter { snap.myProductIds.contains(it.id) }

    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface).verticalScroll(rememberScrollState())) {
        GreenLoopTopBar(
            title = "My products",
            onBack = onBack,
            trailing = { TextButton(onClick = onAddViaQr) { Text("+ Add via QR") } }
        )

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (owned.isEmpty()) {
                GreenLoopCard {
                    Text(
                        "No registered products yet. Tap '+ Add via QR' to register an appliance or garment.",
                        color = GreenLoopOnSurfaceVariant
                    )
                }
            } else {
                owned.forEach { prod ->
                    val prodEvents = snap.events.filter { it.productId == prod.id }
                    GreenLoopCard {
                        Text(prod.name, style = MaterialTheme.typography.titleLarge)
                        Text("${prod.category} • ${prodEvents.size} actions logged", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        prodEvents.forEach { ev ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${ev.actionType.label} (${ev.eventCode})", style = MaterialTheme.typography.bodyMedium)
                                Text(ev.status.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = GreenLoopPrimary)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { onLogAction(prod) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Log new action")
                        }
                    }
                }
            }
        }
    }
}

// Screen 22: Report & Block
@Composable
fun ReportBlockScreen(vm: GreenLoopViewModel, targetId: String, onBack: () -> Unit) {
    val reasons = listOf(
        "Misleading CO2e or repair claim",
        "Spam or promotional content",
        "Personal info or unblurred face"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var alsoBlock by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface).verticalScroll(rememberScrollState())) {
        GreenLoopTopBar(title = "Report or block", onBack = onBack)
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Select a reason", style = MaterialTheme.typography.titleMedium)
            reasons.forEach { r ->
                GreenLoopCard(modifier = Modifier.clickable { selectedReason = r }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedReason == r, onClick = { selectedReason = r })
                        Text(r, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            GreenLoopCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Also block this user", style = MaterialTheme.typography.titleMedium)
                        Text("You won't see each other's posts or profiles", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                    }
                    Switch(checked = alsoBlock, onCheckedChange = { alsoBlock = it })
                }
            }
            Button(
                onClick = { vm.reportAndBlock(targetId, selectedReason, alsoBlock, onBack) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = GreenLoopError)
            ) {
                Text("Send report to moderation")
            }
        }
    }
}

// Screen 23: Share Impact Card
@Composable
fun ShareImpactCardScreen(vm: GreenLoopViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val snap by vm.state.collectAsState()
    var includeHandle by remember { mutableStateOf(true) }
    var includeCount by remember { mutableStateOf(true) }

    val verifiedEvents = snap.events.filter { it.status == ProofStatus.VERIFIED }
    val monthCo2e = verifiedEvents.sumOf { it.co2eSavedKg }
    val monthLabel = remember {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
    }

    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface).verticalScroll(rememberScrollState())) {
        GreenLoopTopBar(title = "Share impact card", onBack = onBack)
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GreenLoopCard(containerColor = GreenLoopPrimaryContainer) {
                Text("GreenLoop • $monthLabel", style = MaterialTheme.typography.labelLarge, color = GreenLoopOnPrimaryContainer)
                Spacer(Modifier.height(10.dp))
                Text("Verified CO2e avoided", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnPrimaryContainer)
                Text("${String.format("%.1f", monthCo2e)} kg", style = MaterialTheme.typography.displayLarge, color = GreenLoopOnPrimaryContainer)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (includeHandle && snap.profile.handle.isNotBlank()) {
                        Text("@${snap.profile.handle}", color = GreenLoopOnPrimaryContainer, fontWeight = FontWeight.SemiBold)
                    }
                    if (includeCount) {
                        Text("${snap.profile.verifiedCount} verified actions", color = GreenLoopOnPrimaryContainer)
                    }
                }
            }

            GreenLoopCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Include my @handle")
                    Switch(checked = includeHandle, onCheckedChange = { includeHandle = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show verified action count")
                    Switch(checked = includeCount, onCheckedChange = { includeCount = it })
                }
            }

            Button(
                onClick = {
                    val shareText = buildString {
                        append("I avoided ${String.format("%.1f", monthCo2e)} kg CO2e on GreenLoop this month!")
                        if (includeCount) append(" (${snap.profile.verifiedCount} verified actions)")
                        if (includeHandle && snap.profile.handle.isNotBlank()) append(" — @${snap.profile.handle}")
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share verified card"))
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Share verified card")
            }
        }
    }
}

// Screen 25: Notifications
@Composable
fun NotificationsScreen(vm: GreenLoopViewModel, onBack: () -> Unit) {
    val snap by vm.state.collectAsState()
    Column(modifier = Modifier.fillMaxSize().background(GreenLoopSurface).verticalScroll(rememberScrollState())) {
        GreenLoopTopBar(title = "Notifications", onBack = onBack)
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (snap.notifications.isEmpty()) {
                GreenLoopCard {
                    Text("No notifications yet.", color = GreenLoopOnSurfaceVariant)
                }
            } else {
                snap.notifications.forEach { n ->
                    GreenLoopCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                when (n.kind) {
                                    "verified" -> Icons.Default.Verified
                                    "warning" -> Icons.Default.Warning
                                    else -> Icons.Default.PersonAdd
                                },
                                contentDescription = null,
                                tint = when (n.kind) {
                                    "verified" -> GreenLoopSuccess
                                    "warning" -> GreenLoopWarning
                                    else -> GreenLoopPrimary
                                }
                            )
                            Column {
                                Text(n.title, style = MaterialTheme.typography.titleMedium)
                                if (n.timeAgo.isNotBlank()) {
                                    Text(n.timeAgo, style = MaterialTheme.typography.labelSmall, color = GreenLoopOnSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
