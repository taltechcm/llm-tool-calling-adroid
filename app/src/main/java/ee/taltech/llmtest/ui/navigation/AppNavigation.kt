package ee.taltech.llmtest.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import ee.taltech.llmtest.ui.screens.ChatScreen
import ee.taltech.llmtest.ui.screens.LogViewerScreen

/**
 * Navigation route definitions
 */
sealed class Screen(val route: String) {
    object Chat : Screen("chat")
    object Logs : Screen("logs")
}

/**
 * Main navigation host for the app
 */
@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    
    NavHost(
        navController = navController,
        startDestination = Screen.Chat.route
    ) {
        composable(Screen.Chat.route) {
            ChatScreen(
                onNavigateToLogs = {
                    navController.navigate(Screen.Logs.route)
                }
            )
        }
        
        composable(Screen.Logs.route) {
            LogViewerScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}