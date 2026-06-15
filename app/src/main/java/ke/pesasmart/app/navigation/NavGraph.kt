package ke.pesasmart.app.navigation

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.*
import androidx.navigation.compose.*
import ke.pesasmart.app.ui.analytics.AnalyticsScreen
import ke.pesasmart.app.ui.budgets.BudgetsScreen
import ke.pesasmart.app.ui.dashboard.DashboardScreen
import ke.pesasmart.app.ui.onboarding.OnboardingScreen
import ke.pesasmart.app.ui.add.AddTransactionScreen
import ke.pesasmart.app.ui.search.SearchScreen
import ke.pesasmart.app.ui.settings.SettingsScreen
import ke.pesasmart.app.ui.transactions.TransactionDetailScreen
import ke.pesasmart.app.ui.transactions.TransactionsScreen

import ke.pesasmart.app.ui.received.ReceivedScreen

sealed class Screen(val route: String) {
    object Onboarding    : Screen("onboarding")
    object Dashboard     : Screen("dashboard")
    object Transactions  : Screen("transactions")
    object Analytics     : Screen("analytics")
    object Budgets       : Screen("budgets")
    object Received      : Screen("received")
    object Search        : Screen("search")
    object Settings      : Screen("settings")
    object AddManual     : Screen("add_transaction?id={id}") {
        fun route(id: Long? = null) = if (id != null) "add_transaction?id=$id" else "add_transaction"
    }
    object Detail        : Screen("transaction/{id}") {
        fun route(id: Long) = "transaction/$id"
    }
}

@Composable
fun PesaNavGraph(
    modifier: Modifier = Modifier,
    startDestination: String = Screen.Dashboard.route,
    navController: NavHostController = rememberNavController()
) {

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onComplete = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Dashboard.route) {
            DashboardScreen(
                navController = navController,
                onNavigateToTransactions = { navController.navigate(Screen.Transactions.route) },
                onNavigateToAnalytics    = { navController.navigate(Screen.Analytics.route) },
                onNavigateToBudgets      = { navController.navigate(Screen.Budgets.route) },
                onNavigateToSearch       = { navController.navigate(Screen.Search.route) },
                onNavigateToSettings     = { navController.navigate(Screen.Settings.route) },
                onNavigateToDetail       = { id -> navController.navigate(Screen.Detail.route(id)) },
                onAddTransaction         = { navController.navigate(Screen.AddManual.route()) }
            )
        }

        composable(Screen.Transactions.route) {
            TransactionsScreen(
                navController = navController,
                onNavigateToDetail  = { id -> navController.navigate(Screen.Detail.route(id)) },
                onAddTransaction    = { navController.navigate(Screen.AddManual.route()) }
            )
        }

        composable(Screen.Analytics.route) {
            AnalyticsScreen(navController = navController)
        }

        composable(Screen.Received.route) {
            ReceivedScreen(
                navController = navController,
                onNavigateToDetail = { id -> navController.navigate(Screen.Detail.route(id)) }
            )
        }

        composable(Screen.Budgets.route) {
            BudgetsScreen(navController = navController)
        }

        composable(Screen.Search.route) {
            SearchScreen(
                navController = navController,
                onNavigateToDetail = { id -> navController.navigate(Screen.Detail.route(id)) }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(navController = navController)
        }

        composable(
            route = "add_transaction?id={id}",
            arguments = listOf(navArgument("id") {
                type = NavType.LongType
                defaultValue = -1L
            })
        ) { backStack ->
            val id = backStack.arguments?.getLong("id").takeIf { it != -1L }
            AddTransactionScreen(
                transactionId = id,
                onSaved = { navController.popBackStack() },
                onBack  = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.Detail.route,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { backStack ->
            val id = backStack.arguments?.getLong("id") ?: return@composable
            TransactionDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Screen.AddManual.route(id)) }
            )
        }
    }
}
