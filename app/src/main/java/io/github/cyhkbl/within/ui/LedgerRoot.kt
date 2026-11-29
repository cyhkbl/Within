package io.github.cyhkbl.within.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.cyhkbl.within.LedgerApp
import io.github.cyhkbl.within.data.LedgerRepository
import io.github.cyhkbl.within.data.db.TransactionEntity
import io.github.cyhkbl.within.ui.assets.AssetsScreen
import io.github.cyhkbl.within.ui.calendar.CalendarScreen
import io.github.cyhkbl.within.ui.components.SymbolText
import io.github.cyhkbl.within.ui.detail.TransactionDetailScreen
import io.github.cyhkbl.within.ui.entry.EntryScreen
import io.github.cyhkbl.within.ui.entry.EntryViewModel
import io.github.cyhkbl.within.ui.home.HomeScreen
import io.github.cyhkbl.within.ui.home.HomeViewModel
import io.github.cyhkbl.within.ui.more.MoreScreen
import io.github.cyhkbl.within.ui.stats.StatsScreen
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import io.github.cyhkbl.within.R

private data class Destination(val route: String, @StringRes val label: Int, val icon: String)

private val destinations = listOf(
    Destination("home", R.string.nav_00, "receipt_long"),
    Destination("stats", R.string.nav_01, "pie_chart"),
    Destination("assets", R.string.nav_02, "account_balance_wallet"),
    Destination("more", R.string.nav_03, "menu")
)

@Composable
fun LedgerRoot(repo: LedgerRepository) {
    val nav = rememberNavController()
    val factory = remember(repo) {
        viewModelFactory {
            initializer { HomeViewModel(repo) }
        }
    }

    NavHost(
        navController = nav,
        startDestination = "home",
        // 底部四个 tab 平级，来回切换同一套「轻微横移 + 淡入」，
        // 纯淡入淡出时长太短会让人以为没有动画
        enterTransition = {
            fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 16 }
        },
        exitTransition = {
            fadeOut(tween(180, easing = FastOutLinearInEasing)) +
                slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it / 20 }
        },
        popEnterTransition = {
            fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 16 }
        },
        popExitTransition = {
            fadeOut(tween(180, easing = FastOutLinearInEasing)) +
                slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 20 }
        }
    ) {
        composable("home") {
            val vm: HomeViewModel = viewModel(factory = factory)
            val state by vm.state.collectAsState()
            MainShell(
                nav = nav,
                currentRoute = "home",
                onNavigate = { nav.navigate(it) { launchSingleTop = true; popUpTo("home") { saveState = true } } }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .padding(padding)
                        .statusBarsPadding()
                ) {
                    HomeScreen(
                        state = state,
                        onPrevMonth = vm::previousMonth,
                        onNextMonth = vm::nextMonth,
                    onSelectMonth = vm::setMonth,
                        onAdd = { nav.navigate("entry?txId=-1") },
                        onOpenCalendar = { nav.navigate("calendar") },
                        onTxClick = { tx -> nav.navigate("detail/${tx.id}") }
                    )
                }
            }
        }

        composable(
            route = "entry?txId={txId}",
            arguments = listOf(
                navArgument("txId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            ),
            enterTransition = { slideInVertically(tween(280)) { it } + fadeIn(tween(180)) },
            exitTransition = { slideOutVertically(tween(260)) { it } + fadeOut(tween(160)) }
        ) { backStackEntry ->
            val editingId = backStackEntry.arguments?.getLong("txId")?.takeIf { it > 0 }
            val entryFactory = remember(repo, editingId) {
                viewModelFactory { initializer { EntryViewModel(repo, editingId = editingId) } }
            }
            val vm: EntryViewModel = viewModel(factory = entryFactory)
            val state by vm.state.collectAsState()
            EntryScreen(
                state = state,
                onKindChange = vm::switchKind,
                onCategory = vm::selectCategory,
                onKey = vm::pressKey,
                onNote = vm::setNote,
                onAccount = vm::selectAccount,
                onToAccount = vm::selectToAccount,
                onTimestamp = vm::setTimestamp,
                onSave = { vm.save { nav.popBackStack() } },
                onClose = { nav.popBackStack() }
            )
        }

        composable("calendar") {
            CalendarScreen(
                repo = repo,
                onBack = { nav.popBackStack() },
                onTxClick = { id -> nav.navigate("detail/$id") }
            )
        }

        composable(
            route = "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { backStackEntry ->
            TransactionDetailScreen(
                repo = repo,
                txId = backStackEntry.arguments?.getLong("id") ?: 0L,
                onBack = { nav.popBackStack() },
                onEdit = { id -> nav.navigate("entry?txId=$id") }
            )
        }

        composable("stats") {
            MainShell(
                nav = nav,
                currentRoute = "stats",
                onNavigate = { nav.navigate(it) { launchSingleTop = true; popUpTo("home") { saveState = true } } }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .padding(padding)
                        .statusBarsPadding()
                ) { StatsScreen(repo) }
            }
        }

        composable("assets") {
            MainShell(
                nav = nav,
                currentRoute = "assets",
                onNavigate = { nav.navigate(it) { launchSingleTop = true; popUpTo("home") { saveState = true } } }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .padding(padding)
                        .statusBarsPadding()
                ) { AssetsScreen(repo) }
            }
        }

        composable("more") {
            MainShell(
                nav = nav,
                currentRoute = "more",
                onNavigate = { nav.navigate(it) { launchSingleTop = true; popUpTo("home") { saveState = true } } }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .padding(padding)
                        .statusBarsPadding()
                ) { MoreScreen(repo) }
            }
        }
    }
}

@Composable
private fun MainShell(
    nav: NavHostController,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0)
            ) {
                destinations.forEach { dest ->
                    val selected = currentRoute == dest.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onNavigate(dest.route) },
                        icon = {
                            val scale by animateFloatAsState(
                                targetValue = if (selected) 1f else 0.92f,
                                animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
                                label = "navIconScale"
                            )
                            SymbolText(
                                name = dest.icon,
                                size = (26 * scale).dp,
                                color = if (selected)
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = {
                            Text(
                                stringResource(dest.label),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold
                                else androidx.compose.ui.text.font.FontWeight.Normal
                            )
                        },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { padding -> content(padding) }
}
