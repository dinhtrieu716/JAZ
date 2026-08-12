package com.jaz.app.core.navigation

/** Định nghĩa tất cả màn hình trong ứng dụng JAZ. */
sealed class Screen(val route: String) {

    // --- Auth ---
    data object Login : Screen("login")
    data object Register : Screen("register")

    // --- Onboarding (lần đầu sử dụng) ---
    data object Onboarding : Screen("onboarding")

    // --- Main ---
    data object Home : Screen("home")
    data object Learning : Screen("learning")
    data object Notifications : Screen("notifications")
    data object Profile : Screen("profile")

    data object Chat : Screen("chat/{topicId}") {
        fun createRoute(topicId: String = "general") = "chat/$topicId"
    }

    // --- AI Chat ---
    data object AskAi : Screen("ask_ai")
    data object AiAnswer : Screen("ai_answer")

    // --- Thư viện cá nhân (lịch sử câu hỏi Ask AI) ---
    data object PersonalLibrary : Screen("personal_library")

    // --- Quiz ôn tập ---
    data object Quiz : Screen("quiz")

    // --- Bảo mật & An toàn ---
    data object Security : Screen("security")
}
