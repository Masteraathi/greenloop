package com.greenloop.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.greenloop.R
import com.greenloop.ui.theme.*

object Routes {
    const val WELCOME = "welcome"
    const val CONSENT = "consent"
    const val PROFILE_SETUP = "profile_setup"
    const val SCAN = "scan"
    const val PRODUCT_DETAILS = "product_details"
    const val SELECT_ACTION = "select_action"
    const val PROOF_UPLOAD = "proof_upload"
    const val ACTION_CONFIRMATION = "action_confirmation"
    const val PROOF_STATUS = "proof_status"
    const val REWARDS = "rewards"
    const val MY_IMPACT = "my_impact"
    const val PRIVACY_SETTINGS = "privacy_settings"
    const val MY_PROFILE = "my_profile"
    const val EDIT_PROFILE = "edit_profile"
    const val PUBLIC_PROFILE = "public_profile/{userId}"
    const val FEED = "feed"
    const val POST_DETAIL = "post_detail/{postId}"
    const val CREATE_POST = "create_post"
    const val CONNECTIONS = "connections"
    const val LEADERBOARD = "leaderboard"
    const val MY_PRODUCTS = "my_products"
    const val REPORT_BLOCK = "report_block/{targetId}"
    const val SHARE_IMPACT = "share_impact"
    const val REWARD_REDEMPTION = "reward_redemption"
    const val NOTIFICATIONS = "notifications"
    const val PRIVACY_POLICY = "privacy_policy"
    const val TERMS_CONDITIONS = "terms_conditions"
    const val CARE_ASSISTANT = "care_assistant"
}

@Composable
fun GreenLoopTopBar(
    title: String,
    points: Int? = null,
    onBack: (() -> Unit)? = null,
    onPointsClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = GreenLoopOnSurface)
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(GreenLoopPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Eco, contentDescription = null, tint = GreenLoopOnPrimaryContainer, modifier = Modifier.size(18.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.titleLarge, color = GreenLoopOnSurface)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (points != null) {
                Surface(
                    onClick = { onPointsClick?.invoke() },
                    shape = RoundedCornerShape(999.dp),
                    color = GreenLoopSurfaceContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, GreenLoopOutlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Stars, contentDescription = null, tint = GreenLoopSecondary, modifier = Modifier.size(16.dp))
                        Text("$points pts", style = MaterialTheme.typography.labelLarge, color = GreenLoopOnSurface)
                    }
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun GreenLoopBottomBar(
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    NavigationBar(containerColor = GreenLoopSurfaceLow, tonalElevation = 0.dp) {
        val items = listOf(
            Triple(Routes.SCAN, "Scan", Icons.Default.QrCodeScanner),
            Triple(Routes.FEED, "Feed", Icons.Default.DynamicFeed),
            Triple(Routes.MY_IMPACT, "Impact", Icons.Default.Eco),
            Triple(Routes.MY_PROFILE, "Profile", Icons.Default.Person)
        )
        items.forEach { (route, label, icon) ->
            val selected = currentRoute == route
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(route) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = GreenLoopPrimary,
                    selectedTextColor = GreenLoopPrimary,
                    indicatorColor = GreenLoopSuccessContainer
                )
            )
        }
    }
}

@Composable
fun StatusPill(text: String, containerColor: androidx.compose.ui.graphics.Color, contentColor: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = contentColor)
    }
}

@Composable
fun GreenLoopCard(
    modifier: Modifier = Modifier,
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(1.dp, GreenLoopOutlineVariant, RoundedCornerShape(16.dp))
            .padding(16.dp),
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GreenLoopRefreshContainer(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val pullState = rememberPullToRefreshState()
    val infiniteTransition = rememberInfiniteTransition(label = "greenloop_refresh")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "greenloop_logo_spin"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "greenloop_logo_pulse"
    )

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
        indicator = {
            val fraction = if (isRefreshing) 1f else pullState.distanceFraction.coerceIn(0f, 1.25f)
            if (isRefreshing || fraction > 0.04f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .graphicsLayer {
                            val activeScale = if (isRefreshing) pulseScale else fraction.coerceIn(0.35f, 1.05f)
                            scaleX = activeScale
                            scaleY = activeScale
                            alpha = if (isRefreshing) 1f else fraction.coerceIn(0f, 1f)
                            translationY = if (isRefreshing) 16f else (fraction * 56f) - 24f
                        }
                        .size(48.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(GreenLoopSurface)
                        .border(2.dp, GreenLoopPrimary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_greenloop_mark),
                        contentDescription = "Refreshing GreenLoop",
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .graphicsLayer {
                                rotationZ = if (isRefreshing) spinAngle else fraction * 220f
                            }
                    )
                }
            }
        }
    ) {
        content()
    }
}
