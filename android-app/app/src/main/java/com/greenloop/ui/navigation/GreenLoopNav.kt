package com.greenloop.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.greenloop.ui.auth.ConsentScreen
import com.greenloop.ui.auth.ProfileSetupScreen
import com.greenloop.ui.auth.WelcomeLoginScreen
import com.greenloop.ui.components.FloatingBottomDock
import com.greenloop.ui.feed.CreatePostScreen
import com.greenloop.ui.feed.FeedScreen
import com.greenloop.ui.feed.PostDetailScreen
import com.greenloop.ui.feed.ReportBlockScreen
import com.greenloop.ui.leaderboard.LeaderboardScreen
import com.greenloop.ui.products.MyProductsScreen
import com.greenloop.ui.profile.EditProfileScreen
import com.greenloop.ui.profile.FollowersFollowingScreen
import com.greenloop.ui.profile.MyProfileScreen
import com.greenloop.ui.profile.PublicProfileScreen
import com.greenloop.ui.proof.ActionConfirmationScreen
import com.greenloop.ui.proof.ProofStatusScreen
import com.greenloop.ui.proof.ProofUploadScreen
import com.greenloop.ui.rewards.ImpactScreen
import com.greenloop.ui.rewards.RewardRedemptionScreen
import com.greenloop.ui.rewards.RewardsScreen
import com.greenloop.ui.rewards.ShareImpactCardScreen
import com.greenloop.ui.scan.ProductDetailsScreen
import com.greenloop.ui.scan.ScanScreen
import com.greenloop.ui.scan.SelectActionScreen
import com.greenloop.ui.settings.NotificationsScreen
import com.greenloop.ui.settings.PrivacySettingsScreen
import com.greenloop.viewmodel.*

private val TOP_LEVEL_ROUTES = setOf("scan", "feed", "impact", "my_profile")

@Composable
fun GreenLoopRoot() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val authVm: AuthViewModel = hiltViewModel()
    val scanVm: ScanViewModel = hiltViewModel()
    val proofVm: ProofViewModel = hiltViewModel()
    val impactVm: ImpactViewModel = hiltViewModel()
    val socialVm: SocialViewModel = hiltViewModel()
    val productsVm: ProductsViewModel = hiltViewModel()

    val impactState by impactVm.state.collectAsState()
    val proofState by proofVm.state.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = "welcome") {
            // 1. Welcome / Login
            composable("welcome") {
                WelcomeLoginScreen(authVm) { hasProfile ->
                    if (hasProfile) {
                        impactVm.refreshAll()
                        navController.navigate("scan") { popUpTo("welcome") { inclusive = true } }
                    } else {
                        navController.navigate("consent")
                    }
                }
            }
            // 2. Consent
            composable("consent") {
                ConsentScreen(authVm) { navController.navigate("profile_setup") }
            }
            // 3. Profile Setup
            composable("profile_setup") {
                ProfileSetupScreen(authVm) {
                    impactVm.refreshAll()
                    navController.navigate("scan") { popUpTo("welcome") { inclusive = true } }
                }
            }
            // 4. Scan
            composable("scan") {
                ScanScreen(
                    vm = scanVm,
                    pointsBalance = impactState.rewards.balance_points,
                    onProductFound = { navController.navigate("product_details") },
                    onOpenRewards = { navController.navigate("rewards") },
                )
            }
            // 5. Product Details
            composable("product_details") {
                ProductDetailsScreen(
                    vm = scanVm,
                    onBack = { navController.popBackStack() },
                    onSelectAction = { navController.navigate("select_action") },
                )
            }
            // 6. Select Action
            composable("select_action") {
                SelectActionScreen(
                    vm = scanVm,
                    onBack = { navController.popBackStack() },
                    onNeedsProof = { eventId -> navController.navigate("proof_upload/$eventId") },
                    onSelfReportedDone = { navController.navigate("action_confirmation") },
                )
            }
            // 7. Proof Upload
            composable(
                "proof_upload/{eventId}",
                arguments = listOf(navArgument("eventId") { type = NavType.StringType }),
            ) { entry ->
                val eventId = entry.arguments?.getString("eventId").orEmpty()
                ProofUploadScreen(
                    eventId = eventId,
                    vm = proofVm,
                    onBack = { navController.popBackStack() },
                    onUploaded = { navController.navigate("action_confirmation") },
                )
            }
            // 8. Action Confirmation
            composable("action_confirmation") {
                ActionConfirmationScreen(
                    statusMessage = proofState.statusMessage,
                    onViewProofStatus = { navController.navigate("proof_status") },
                    onBackToScan = { navController.popBackStack("scan", inclusive = false) },
                )
            }
            // 9. Proof Status
            composable("proof_status") {
                ProofStatusScreen(proofVm) { navController.popBackStack() }
            }
            // 10. Rewards
            composable("rewards") {
                RewardsScreen(
                    vm = impactVm,
                    onBack = { navController.popBackStack() },
                    onRedeem = { navController.navigate("reward_redemption") },
                )
            }
            // 11. My Impact
            composable("impact") {
                ImpactScreen(
                    vm = impactVm,
                    onOpenRewards = { navController.navigate("rewards") },
                    onOpenProofStatus = { navController.navigate("proof_status") },
                    onOpenShareCard = { navController.navigate("share_impact_card") },
                )
            }
            // 12. Privacy Settings
            composable("privacy_settings") {
                PrivacySettingsScreen(
                    vm = impactVm,
                    onBack = { navController.popBackStack() },
                    onEditProfile = { navController.navigate("edit_profile") },
                    onAccountDeleted = {
                        navController.navigate("welcome") { popUpTo(0) { inclusive = true } }
                    },
                )
            }
            // 13. My Profile
            composable("my_profile") {
                MyProfileScreen(
                    vm = socialVm,
                    onEditProfile = { navController.navigate("edit_profile") },
                    onOpenPrivacy = { navController.navigate("privacy_settings") },
                    onOpenConnections = { navController.navigate("connections") },
                    onOpenProducts = { navController.navigate("my_products") },
                    onOpenNotifications = { navController.navigate("notifications") },
                )
            }
            // 14. Edit Profile
            composable("edit_profile") {
                EditProfileScreen(socialVm) { navController.popBackStack() }
            }
            // 15. Public Profile
            composable(
                "public_profile/{userId}",
                arguments = listOf(navArgument("userId") { type = NavType.StringType }),
            ) { entry ->
                val uid = entry.arguments?.getString("userId").orEmpty()
                PublicProfileScreen(
                    userId = uid,
                    vm = socialVm,
                    onBack = { navController.popBackStack() },
                    onReportBlock = { targetId ->
                        navController.navigate("report_block/profile/$targetId/$targetId")
                    },
                )
            }
            // 16. Feed
            composable("feed") {
                FeedScreen(
                    vm = socialVm,
                    onOpenLeaderboard = { navController.navigate("leaderboard") },
                    onCreatePost = { navController.navigate("create_post") },
                    onOpenPost = { id -> navController.navigate("post_detail/$id") },
                    onOpenProfile = { uid -> navController.navigate("public_profile/$uid") },
                )
            }
            // 17. Post Detail
            composable(
                "post_detail/{postId}",
                arguments = listOf(navArgument("postId") { type = NavType.StringType }),
            ) { entry ->
                val postId = entry.arguments?.getString("postId").orEmpty()
                PostDetailScreen(
                    postId = postId,
                    vm = socialVm,
                    onBack = { navController.popBackStack() },
                    onReport = { type, id, authorId ->
                        navController.navigate("report_block/$type/$id/$authorId")
                    },
                )
            }
            // 18. Create Post
            composable("create_post") {
                CreatePostScreen(socialVm) { navController.popBackStack() }
            }
            // 19. Followers & Following
            composable("connections") {
                FollowersFollowingScreen(
                    vm = socialVm,
                    onBack = { navController.popBackStack() },
                    onOpenProfile = { uid -> navController.navigate("public_profile/$uid") },
                )
            }
            // 20. Leaderboard
            composable("leaderboard") {
                LeaderboardScreen(
                    vm = socialVm,
                    onBack = { navController.popBackStack() },
                    onOpenProfile = { uid -> navController.navigate("public_profile/$uid") },
                )
            }
            // 21. My Products
            composable("my_products") {
                MyProductsScreen(productsVm) { navController.popBackStack() }
            }
            // 22. Report & Block
            composable(
                "report_block/{targetType}/{targetId}/{userId}",
                arguments = listOf(
                    navArgument("targetType") { type = NavType.StringType },
                    navArgument("targetId") { type = NavType.StringType },
                    navArgument("userId") { type = NavType.StringType },
                ),
            ) { entry ->
                ReportBlockScreen(
                    targetType = entry.arguments?.getString("targetType").orEmpty(),
                    targetId = entry.arguments?.getString("targetId").orEmpty(),
                    targetUserId = entry.arguments?.getString("userId"),
                    vm = socialVm,
                    onBack = { navController.popBackStack() },
                )
            }
            // 23. Share Impact Card
            composable("share_impact_card") {
                ShareImpactCardScreen(impactVm) { navController.popBackStack() }
            }
            // 24. Reward Redemption
            composable("reward_redemption") {
                RewardRedemptionScreen(impactVm) { navController.popBackStack() }
            }
            // 25. Notifications
            composable("notifications") {
                NotificationsScreen(impactVm) { navController.popBackStack() }
            }
        }

        if (currentRoute in TOP_LEVEL_ROUTES) {
            FloatingBottomDock(
                currentRoute = currentRoute.orEmpty(),
                onSelect = { route ->
                    if (route != currentRoute) {
                        navController.navigate(route) {
                            popUpTo("scan") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
