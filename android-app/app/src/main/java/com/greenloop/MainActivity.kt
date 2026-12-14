package com.greenloop

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.greenloop.BuildConfig
import com.greenloop.R
import com.greenloop.security.SecurityGuard
import com.greenloop.ui.auth.ConsentScreen
import com.greenloop.ui.auth.ProfileSetupScreen
import com.greenloop.ui.auth.WelcomeLoginScreen
import com.greenloop.ui.community.*
import com.greenloop.ui.components.GreenLoopBottomBar
import com.greenloop.ui.components.GreenLoopRefreshContainer
import com.greenloop.ui.components.Routes
import com.greenloop.ui.impact.*
import com.greenloop.ui.scan.*
import com.greenloop.ui.theme.GreenLoopPrimary
import com.greenloop.ui.theme.GreenLoopOnSurfaceVariant
import com.greenloop.ui.theme.GreenLoopSurface
import com.greenloop.ui.theme.GreenLoopTheme
import com.greenloop.viewmodel.GreenLoopViewModel
import com.greenloop.viewmodel.StartupAuthState
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BuildConfig.DEBUG) {
            if (!SecurityGuard.isRuntimeTrusted(applicationContext)) {
                finishAffinity()
                return
            }
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }
        setContent {
            GreenLoopTheme {
                GreenLoopRootNav()
            }
        }
    }
}

@Composable
private fun StartupSessionCheckScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_greenloop_mark),
                contentDescription = "GreenLoop",
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(18.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = GreenLoopPrimary,
                strokeWidth = 3.dp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Loading GreenLoop...",
                style = MaterialTheme.typography.bodyMedium,
                color = GreenLoopOnSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ReloadableScreen(reloadKey: Int, content: @Composable () -> Unit) {
    key(reloadKey) {
        content()
    }
}

@Composable
fun GreenLoopRootNav(vm: GreenLoopViewModel = hiltViewModel()) {
    val startupAuthState by vm.startupAuthState.collectAsState()
    if (startupAuthState == StartupAuthState.CHECKING) {
        StartupSessionCheckScreen()
        return
    }

    val startDestination = if (startupAuthState == StartupAuthState.AUTHENTICATED) {
        Routes.SCAN
    } else {
        Routes.WELCOME
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val isRefreshing by vm.isRefreshing.collectAsState()
    val pageReloadKey by vm.pageReloadKey.collectAsState()

    val topLevelRoutes = setOf(Routes.SCAN, Routes.FEED, Routes.MY_IMPACT, Routes.MY_PROFILE)
    val preAuthRoutes = setOf(Routes.WELCOME, Routes.CONSENT, Routes.PROFILE_SETUP)
    val enablePullToRefresh = currentRoute != null && currentRoute !in preAuthRoutes

    Scaffold(
        bottomBar = {
            if (currentRoute in topLevelRoutes) {
                GreenLoopBottomBar(
                    currentRoute = currentRoute ?: Routes.SCAN,
                    onNavigate = { target ->
                        navController.navigate(target) {
                            popUpTo(Routes.SCAN) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        val navContent: @Composable () -> Unit = {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = if (enablePullToRefresh) Modifier else Modifier.padding(innerPadding)
            ) {
            composable(Routes.WELCOME) {
                WelcomeLoginScreen(
                    vm = vm,
                    onNewSignup = { navController.navigate(Routes.CONSENT) },
                    onExistingLogin = {
                        navController.navigate(Routes.SCAN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onOpenPrivacy = { navController.navigate(Routes.PRIVACY_POLICY) },
                    onOpenTerms = { navController.navigate(Routes.TERMS_CONDITIONS) }
                )
            }
            composable(Routes.CONSENT) {
                ConsentScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onAccepted = { navController.navigate(Routes.PROFILE_SETUP) },
                    onOpenPrivacy = { navController.navigate(Routes.PRIVACY_POLICY) },
                    onOpenTerms = { navController.navigate(Routes.TERMS_CONDITIONS) }
                )
            }
            composable(Routes.PROFILE_SETUP) {
                ProfileSetupScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onDone = {
                        vm.completeOnboarding()
                        navController.navigate(Routes.SCAN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.SCAN) {
                ReloadableScreen(pageReloadKey) {
                    ScanScreen(
                        vm = vm,
                        onProductMatched = { navController.navigate(Routes.PRODUCT_DETAILS) },
                        onOpenRewards = { navController.navigate(Routes.REWARDS) }
                    )
                }
            }
            composable(Routes.PRODUCT_DETAILS) {
                ReloadableScreen(pageReloadKey) {
                    ProductDetailsScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onSelectAction = { navController.navigate(Routes.SELECT_ACTION) },
                        onOpenCareAssistant = {
                            vm.clearDiagnosis()
                            navController.navigate(Routes.CARE_ASSISTANT)
                        }
                    )
                }
            }
            composable(Routes.SELECT_ACTION) {
                ReloadableScreen(pageReloadKey) {
                    SelectActionScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onContinue = { navController.navigate(Routes.PROOF_UPLOAD) },
                        onOpenCareAssistant = {
                            vm.clearDiagnosis()
                            navController.navigate(Routes.CARE_ASSISTANT)
                        }
                    )
                }
            }
            composable(Routes.CARE_ASSISTANT) {
                ReloadableScreen(pageReloadKey) {
                    CareAssistantScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onProceedWithAction = { actionType ->
                            vm.selectAction(actionType)
                            navController.navigate(Routes.SELECT_ACTION)
                        }
                    )
                }
            }
            composable(Routes.PROOF_UPLOAD) {
                ReloadableScreen(pageReloadKey) {
                    ProofUploadScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onSubmitted = { navController.navigate(Routes.ACTION_CONFIRMATION) }
                    )
                }
            }
            composable(Routes.ACTION_CONFIRMATION) {
                ReloadableScreen(pageReloadKey) {
                    ActionConfirmationScreen(
                        vm = vm,
                        onTrackStatus = { navController.navigate(Routes.PROOF_STATUS) },
                        onScanAnother = {
                            navController.navigate(Routes.SCAN) {
                                popUpTo(Routes.SCAN) { inclusive = true }
                            }
                        }
                    )
                }
            }
            composable(Routes.PROOF_STATUS) {
                ReloadableScreen(pageReloadKey) {
                    ProofStatusScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onReupload = { navController.navigate(Routes.PROOF_UPLOAD) }
                    )
                }
            }
            composable(Routes.REWARDS) {
                ReloadableScreen(pageReloadKey) {
                    RewardsScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onOpenRedeem = { navController.navigate(Routes.REWARD_REDEMPTION) }
                    )
                }
            }
            composable(Routes.REWARD_REDEMPTION) {
                ReloadableScreen(pageReloadKey) {
                    RewardRedemptionScreen(vm = vm, onBack = { navController.popBackStack() })
                }
            }
            composable(Routes.MY_IMPACT) {
                ReloadableScreen(pageReloadKey) {
                    MyImpactScreen(
                        vm = vm,
                        onOpenRewards = { navController.navigate(Routes.REWARDS) },
                        onOpenProofStatus = { navController.navigate(Routes.PROOF_STATUS) },
                        onShareImpact = { navController.navigate(Routes.SHARE_IMPACT) }
                    )
                }
            }
            composable(Routes.SHARE_IMPACT) {
                ReloadableScreen(pageReloadKey) {
                    ShareImpactCardScreen(vm = vm, onBack = { navController.popBackStack() })
                }
            }
            composable(Routes.PRIVACY_SETTINGS) {
                ReloadableScreen(pageReloadKey) {
                    PrivacySettingsScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onOpenPrivacyPolicy = { navController.navigate(Routes.PRIVACY_POLICY) },
                        onOpenTerms = { navController.navigate(Routes.TERMS_CONDITIONS) },
                        onLogout = {
                            navController.navigate(Routes.WELCOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onDeleted = {
                            navController.navigate(Routes.WELCOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
            }
            composable(Routes.PRIVACY_POLICY) {
                ReloadableScreen(pageReloadKey) {
                    PrivacyPolicyScreen(
                        onBack = { navController.popBackStack() },
                        onOpenTerms = { navController.navigate(Routes.TERMS_CONDITIONS) }
                    )
                }
            }
            composable(Routes.TERMS_CONDITIONS) {
                ReloadableScreen(pageReloadKey) {
                    TermsConditionsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenPrivacy = { navController.navigate(Routes.PRIVACY_POLICY) }
                    )
                }
            }
            composable(Routes.MY_PROFILE) {
                ReloadableScreen(pageReloadKey) {
                    MyProfileScreen(
                        vm = vm,
                        onEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                        onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                        onOpenSettings = { navController.navigate(Routes.PRIVACY_SETTINGS) },
                        onOpenConnections = { navController.navigate(Routes.CONNECTIONS) },
                        onOpenMyProducts = { navController.navigate(Routes.MY_PRODUCTS) },
                        onOpenPost = { id -> navController.navigate("post_detail/$id") },
                        onLogout = {
                            navController.navigate(Routes.WELCOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
            }
            composable(Routes.EDIT_PROFILE) {
                ReloadableScreen(pageReloadKey) {
                    EditProfileScreen(vm = vm, onBack = { navController.popBackStack() })
                }
            }
            composable(
                Routes.PUBLIC_PROFILE,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { entry ->
                val uid = entry.arguments?.getString("userId").orEmpty()
                ReloadableScreen(pageReloadKey) {
                    PublicProfileScreen(
                        vm = vm,
                        userId = uid,
                        onBack = { navController.popBackStack() },
                        onReportBlock = { target -> navController.navigate("report_block/$target") },
                        onOpenPost = { pid -> navController.navigate("post_detail/$pid") }
                    )
                }
            }
            composable(Routes.FEED) {
                ReloadableScreen(pageReloadKey) {
                    FeedScreen(
                        vm = vm,
                        onOpenLeaderboard = { navController.navigate(Routes.LEADERBOARD) },
                        onCreatePost = { navController.navigate(Routes.CREATE_POST) },
                        onOpenPost = { pid -> navController.navigate("post_detail/$pid") },
                        onOpenProfile = { uid -> navController.navigate("public_profile/$uid") }
                    )
                }
            }
            composable(
                Routes.POST_DETAIL,
                arguments = listOf(navArgument("postId") { type = NavType.StringType })
            ) { entry ->
                val pid = entry.arguments?.getString("postId").orEmpty()
                ReloadableScreen(pageReloadKey) {
                    PostDetailScreen(
                        vm = vm,
                        postId = pid,
                        onBack = { navController.popBackStack() },
                        onReport = { target -> navController.navigate("report_block/$target") }
                    )
                }
            }
            composable(Routes.CREATE_POST) {
                ReloadableScreen(pageReloadKey) {
                    CreatePostScreen(vm = vm, onBack = { navController.popBackStack() })
                }
            }
            composable(Routes.CONNECTIONS) {
                ReloadableScreen(pageReloadKey) {
                    ConnectionsScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { uid -> navController.navigate("public_profile/$uid") }
                    )
                }
            }
            composable(Routes.LEADERBOARD) {
                ReloadableScreen(pageReloadKey) {
                    LeaderboardScreen(vm = vm, onBack = { navController.popBackStack() })
                }
            }
            composable(Routes.MY_PRODUCTS) {
                ReloadableScreen(pageReloadKey) {
                    MyProductsScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onAddViaQr = { navController.navigate(Routes.SCAN) },
                        onLogAction = { prod ->
                            vm.selectProduct(prod)
                            navController.navigate(Routes.SELECT_ACTION)
                        }
                    )
                }
            }
            composable(
                Routes.REPORT_BLOCK,
                arguments = listOf(navArgument("targetId") { type = NavType.StringType })
            ) { entry ->
                val target = entry.arguments?.getString("targetId").orEmpty()
                ReloadableScreen(pageReloadKey) {
                    ReportBlockScreen(vm = vm, targetId = target, onBack = { navController.popBackStack() })
                }
            }
            composable(Routes.NOTIFICATIONS) {
                ReloadableScreen(pageReloadKey) {
                    NotificationsScreen(vm = vm, onBack = { navController.popBackStack() })
                }
            }
            }
        }

        if (enablePullToRefresh) {
            GreenLoopRefreshContainer(
                isRefreshing = isRefreshing,
                onRefresh = { vm.refreshAll() },
                modifier = Modifier.padding(innerPadding)
            ) {
                navContent()
            }
        } else {
            navContent()
        }
    }
}
