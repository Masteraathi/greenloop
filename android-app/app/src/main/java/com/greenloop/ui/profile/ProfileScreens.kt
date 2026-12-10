package com.greenloop.ui.profile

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
import androidx.compose.ui.unit.dp
import com.greenloop.ui.components.GreenCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.theme.MonoMetricStyle
import com.greenloop.ui.theme.SuccessGreen
import com.greenloop.viewmodel.SocialViewModel

/** Screen #13: My Profile */
@Composable
fun MyProfileScreen(
    vm: SocialViewModel,
    onEditProfile: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenConnections: () -> Unit,
    onOpenProducts: () -> Unit,
    onOpenNotifications: () -> Unit,
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.loadMyProfile() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 96.dp),
    ) {
        GreenLoopTopBar(
            title = "My profile",
            trailing = {
                Row {
                    IconButton(onClick = onOpenNotifications) { Icon(Icons.Default.Notifications, contentDescription = "Notifications") }
                    IconButton(onClick = onOpenPrivacy) { Icon(Icons.Default.Settings, contentDescription = "Privacy settings") }
                }
            },
        )
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val profile = state.myProfile
            if (profile == null) {
                GreenCard { Text(state.error ?: "Loading profile...") }
            } else {
                GreenCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(profile.display_name, style = MaterialTheme.typography.headlineMedium)
                        if (profile.verified_badge) {
                            Icon(Icons.Default.Verified, contentDescription = "Verified", tint = SuccessGreen)
                        }
                    }
                    Text("@${profile.handle} • ${profile.visibility}", style = MaterialTheme.typography.labelSmall)
                    if (profile.bio.isNotBlank()) Text(profile.bio, style = MaterialTheme.typography.bodyMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Verified CO2e", style = MaterialTheme.typography.labelSmall)
                            Text("${"%.3f".format(profile.verified_co2e_kg)} kg", style = MonoMetricStyle.copy(color = SuccessGreen))
                        }
                        Column {
                            Text("Verified actions", style = MaterialTheme.typography.labelSmall)
                            Text("${profile.verified_actions_count}", style = MonoMetricStyle)
                        }
                        TextButton(onClick = onOpenConnections) {
                            Text("${profile.followers_count} followers • ${profile.following_count} following")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onEditProfile, shape = CircleShape) { Text("Edit profile") }
                        Button(onClick = onOpenProducts, shape = CircleShape) { Text("My products") }
                    }
                }
            }
        }
    }
}

/** Screen #14: Edit Profile */
@Composable
fun EditProfileScreen(
    vm: SocialViewModel,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsState()
    val p = state.myProfile
    var displayName by remember(p) { mutableStateOf(p?.display_name ?: "") }
    var handle by remember(p) { mutableStateOf(p?.handle ?: "") }
    var bio by remember(p) { mutableStateOf(p?.bio ?: "") }
    var visibility by remember(p) { mutableStateOf(p?.visibility ?: "private") }

    Scaffold(topBar = { GreenLoopTopBar("Edit profile", onBack = onBack) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GreenCard {
                OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text("Handle") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, modifier = Modifier.fillMaxWidth())
                Text("Visibility", style = MaterialTheme.typography.titleMedium)
                listOf("private", "followers", "public").forEach { vis ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = visibility == vis, onClick = { visibility = vis })
                        Text(vis.replaceFirstChar { it.uppercase() })
                    }
                }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { vm.updateMyProfile(handle, displayName, bio, visibility, onBack) },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save profile")
            }
        }
    }
}

/** Screen #15: Public Profile (other consumer) */
@Composable
fun PublicProfileScreen(
    userId: String,
    vm: SocialViewModel,
    onBack: () -> Unit,
    onReportBlock: (String) -> Unit,
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(userId) { vm.loadPublicProfile(userId) }

    Scaffold(topBar = { GreenLoopTopBar("Consumer profile", onBack = onBack) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val target = state.viewedProfile
            if (target == null) {
                GreenCard { Text(state.error ?: "Loading profile...") }
            } else {
                GreenCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(target.display_name, style = MaterialTheme.typography.headlineMedium)
                        if (target.verified_badge) Icon(Icons.Default.Verified, contentDescription = null, tint = SuccessGreen)
                    }
                    Text("@${target.handle}", style = MaterialTheme.typography.labelSmall)
                    Text("Verified: ${"%.3f".format(target.verified_co2e_kg)} kg CO2e • ${target.verified_actions_count} actions", style = MonoMetricStyle)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.toggleFollow(target.user_id, target.is_following) },
                            shape = CircleShape,
                        ) {
                            Text(if (target.is_following) "Following" else "Follow")
                        }
                        OutlinedButton(onClick = { onReportBlock(target.user_id) }, shape = CircleShape) {
                            Text("Report / Block")
                        }
                    }
                }
                Text("Posts", style = MaterialTheme.typography.titleMedium)
                target.posts.forEach { post ->
                    GreenCard { Text(post.text, style = MaterialTheme.typography.bodyLarge) }
                }
            }
        }
    }
}

/** Screen #19: Followers & Following */
@Composable
fun FollowersFollowingScreen(
    vm: SocialViewModel,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val state by vm.state.collectAsState()
    var showFollowing by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { vm.loadConnections() }

    val list = if (showFollowing) state.connections.following else state.connections.followers

    Scaffold(topBar = { GreenLoopTopBar("Connections", onBack = onBack) }) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = showFollowing, onClick = { showFollowing = true }, label = { Text("Following (${state.connections.following.size})") })
                FilterChip(selected = !showFollowing, onClick = { showFollowing = false }, label = { Text("Followers (${state.connections.followers.size})") })
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list) { u ->
                    GreenCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(u.display_name, style = MaterialTheme.typography.titleMedium)
                                Text("@${u.handle}", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { onOpenProfile(u.user_id) }) { Text("View") }
                        }
                    }
                }
            }
        }
    }
}
