package com.jaz.app.core.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jaz.app.feature.auth.presentation.LoginScreen
import com.jaz.app.feature.auth.presentation.RegisterScreen
import com.jaz.app.feature.chat.presentation.AiAnswerScreen
import com.jaz.app.feature.chat.presentation.AskAiScreen
import com.jaz.app.feature.chat.presentation.ChatScreen
import com.jaz.app.feature.home.presentation.HomeScreen
import com.jaz.app.feature.learning.presentation.LearningScreen
import com.jaz.app.feature.library.presentation.PersonalLibraryScreen
import com.jaz.app.feature.notifications.presentation.NotificationsScreen
import com.jaz.app.feature.onboarding.presentation.OnboardingScreen
import com.jaz.app.feature.profile.presentation.ProfileScreen
import com.jaz.app.feature.quiz.presentation.QuizScreen
import com.jaz.app.feature.security.presentation.SecuritySettingsScreen

private data class BottomNavItem(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val screen: Screen
)

private val bottomNavItems = listOf(
    BottomNavItem("Trang chủ", Icons.Default.Home, Screen.Home),
    BottomNavItem("Thông báo", Icons.Default.Notifications, Screen.Notifications),
    BottomNavItem("Chat AI", Icons.Default.Chat, Screen.AskAi),
    BottomNavItem("Thư viện", Icons.Default.CollectionsBookmark, Screen.PersonalLibrary),
    BottomNavItem("Cá nhân", Icons.Default.Person, Screen.Profile)
)

private val screensWithBottomBar = setOf(
    Screen.Home.route,
    Screen.Learning.route,
    Screen.Notifications.route,
    Screen.AskAi.route,
    Screen.AiAnswer.route,
    Screen.PersonalLibrary.route,
    Screen.Profile.route
)

@Composable
fun AppNavGraph(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Login.route
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in screensWithBottomBar ||
        currentRoute?.startsWith("chat/") == true

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { item ->
                        val isSelected = navBackStackEntry?.destination?.hierarchy?.any {
                            it.route == item.screen.route ||
                                (item.screen == Screen.AskAi && it.route == Screen.AiAnswer.route)
                        } == true
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                navController.navigate(item.screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = null,
                            alwaysShowLabel = false
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            // --- Auth ---
            composable(Screen.Login.route) {
                LoginScreen(
                    onNavigateToRegister = { navController.navigate(Screen.Register.route) },
                    onLoginSuccess = { needsOnboarding ->
                        val destination = if (needsOnboarding) Screen.Onboarding.route else Screen.Home.route
                        navController.navigate(destination) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.Register.route) {
                RegisterScreen(
                    onNavigateToLogin = { navController.popBackStack() },
                    // Tài khoản mới → luôn đến Onboarding
                    onRegisterSuccess = {
                        navController.navigate(Screen.Onboarding.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    }
                )
            }

            // --- Onboarding ---
            composable(Screen.Onboarding.route) {
                OnboardingScreen(
                    onComplete = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }

            // --- Main ---
            composable(Screen.Home.route) {
                HomeScreen(
                    onNavigateToChat = { navController.navigate(Screen.AskAi.route) },
                    onNavigateToLearning = { navController.navigate(Screen.Learning.route) }
                )
            }
            composable(Screen.Learning.route) {
                LearningScreen(
                    onNavigateToChat = { topicId ->
                        navController.navigate(Screen.Chat.createRoute(topicId))
                    }
                )
            }
            composable(Screen.Notifications.route) {
                NotificationsScreen(
                    onNavigateToAnswer = { navController.navigate(Screen.AiAnswer.route) }
                )
            }
            composable(
                route = Screen.Chat.route,
                arguments = listOf(navArgument("topicId") {
                    type = NavType.StringType
                    defaultValue = "general"
                })
            ) { backStackEntry ->
                ChatScreen(
                    topicId = backStackEntry.arguments?.getString("topicId") ?: "general"
                )
            }
            composable(Screen.Profile.route) {
                ProfileScreen(
                    onSignOut = {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onNavigateToSecurity = { navController.navigate(Screen.Security.route) }
                )
            }

            // --- AI Chat ---
            composable(Screen.AskAi.route) {
                AskAiScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToAnswer = {
                        navController.navigate(Screen.AiAnswer.route)
                    }
                )
            }
            composable(Screen.AiAnswer.route) {
                AiAnswerScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onAskAgain = {
                        navController.navigate(Screen.AskAi.route) {
                            popUpTo(Screen.AskAi.route) { inclusive = true }
                        }
                    },
                    onNavigateToQuiz = { navController.navigate(Screen.Quiz.route) }
                )
            }

            // --- Thư viện cá nhân ---
            composable(Screen.PersonalLibrary.route) {
                PersonalLibraryScreen(
                    onNavigateToAnswer = { navController.navigate(Screen.AiAnswer.route) },
                    onNavigateToQuiz = { navController.navigate(Screen.Quiz.route) }
                )
            }

            // --- Quiz ôn tập ---
            composable(Screen.Quiz.route) {
                QuizScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            // --- Bảo mật & An toàn ---
            composable(Screen.Security.route) {
                SecuritySettingsScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
