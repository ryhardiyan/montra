package com.montra.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.montra.app.ui.screen.AddTransactionScreen
import com.montra.app.ui.screen.DashboardScreen
import com.montra.app.ui.screen.WalletsScreen

@Composable
fun MontraNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Dashboard.route,
        modifier = modifier
    ) {
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                onAddTransaction = { navController.navigate(Screen.AddTransaction.route) },
                onOpenWallets = { navController.navigate(Screen.Wallets.route) }
            )
        }

        composable(Screen.Wallets.route) {
            WalletsScreen()
        }

        composable(Screen.AddTransaction.route) {
            AddTransactionScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
