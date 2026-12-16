package com.pocketcloud.client.presentation.navigation

sealed class Screen(val route: String) {
    object Login : Screen("login")
    object Explorer : Screen("explorer")
    object Settings : Screen("settings")
}
