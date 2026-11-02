package com.signswipe.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.signswipe.app.R
import com.signswipe.app.di.AppContainer
import com.signswipe.app.ui.common.LocalSeason
import com.signswipe.app.ui.components.BottomTabs
import com.signswipe.app.ui.components.TabItem
import com.signswipe.app.ui.components.ToastHost
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.splash.SplashRoute
import com.signswipe.app.ui.onboarding.CategoriesRoute
import com.signswipe.app.ui.home.HomeRoute
import com.signswipe.app.ui.session.SessionRoute
import com.signswipe.app.ui.result.ResultRoute
import com.signswipe.app.ui.saved.SavedRoute
import com.signswipe.app.ui.help.ChartRoute
import com.signswipe.app.ui.help.CreditsRoute
import com.signswipe.app.ui.settings.SettingsNav
import com.signswipe.app.ui.settings.SettingsRoute
import com.signswipe.app.ui.settings.TopicsRoute
import com.signswipe.app.ui.progress.ProgressRoute
import com.signswipe.app.ui.detail.DetailRoute
import com.signswipe.app.ui.onboarding.OnboardingRoute
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.app.ui.theme.dottedBackground

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
val LocalToast = staticCompositionLocalOf { ToastState() }

/** Root of the UI: theme, DI, toast host and the navigation graph (PRD §12.2). */
@Composable
fun AppRoot(container: AppContainer, nav: NavHostController = rememberNavController()) {
    val toast = remember { ToastState() }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route?.substringBefore('?')?.substringBefore('/')
    // v1.15 FR-201: the seasonal touches follow the date and the setting; re-checked on every screen change.
    val season by container.seasonDecor.collectAsState()
    LaunchedEffect(container, route) { container.refreshSeason() }
    SignSwipeTheme {
        CompositionLocalProvider(LocalAppContainer provides container, LocalToast provides toast, LocalSeason provides season) {
            Box(Modifier.fillMaxSize().dottedBackground()) {
                AppNavHost(nav)
                // QA Q-01: the app draws edge to edge, so the system navigation bar is added on every screen.
                val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ToastHost(toast, toastBottom(route, navBar))
            }
        }
    }
}

/** FR-123: above the tab bar on tab screens, above the buttons in a session — always above the system [navBar]. */
internal fun toastBottom(route: String?, navBar: Dp): Dp = navBar + when (route) {
    in Routes.TABS -> 80.dp
    Routes.SESSION -> 150.dp
    else -> 24.dp
}

@Composable
private fun AppNavHost(nav: NavHostController) {
    NavHost(nav, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashRoute(onDone = { onboardingDone ->
                nav.navigate(if (onboardingDone) Routes.HOME else Routes.onboarding(false)) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                }
            })
        }
        composable(
            "${Routes.ONBOARDING}?fromSettings={fromSettings}",
            arguments = listOf(navArgument("fromSettings") { type = NavType.BoolType; defaultValue = false }),
        ) { entry ->
            val fromSettings = entry.arguments?.getBoolean("fromSettings") ?: false
            OnboardingRoute(onFinish = {
                if (fromSettings) {
                    nav.popBackStack()
                } else {
                    nav.navigate(Routes.CATEGORIES) { popUpTo(Routes.ONBOARDING + "?fromSettings={fromSettings}") { inclusive = true } }
                }
            })
        }
        composable(Routes.CATEGORIES) {
            CategoriesRoute(onStarted = { started ->
                nav.navigate(if (started) Routes.SESSION else Routes.HOME) {
                    popUpTo(Routes.CATEGORIES) { inclusive = true }
                }
            })
        }
        composable(Routes.HOME) {
            TabScreen(nav, Routes.HOME) {
                HomeRoute(onOpenSession = { nav.navigate(Routes.SESSION) }, onSeeAll = { nav.goTab(Routes.PROGRESS) }, onScan = { nav.navigate(Routes.SCAN) }, onMap = { nav.goTab(Routes.MAP) })
            }
        }
        composable(Routes.SESSION) {
            SessionRoute(
                onFinished = { nav.navigate(Routes.RESULT) { popUpTo(Routes.SESSION) { inclusive = true } } },
                onClose = { nav.leaveTo(Routes.HOME) },
            )
        }
        composable(Routes.RESULT) {
            ResultRoute(
                onContinue = { nav.leaveTo(Routes.HOME) },
                onAgain = { nav.navigate(Routes.SESSION) { popUpTo(Routes.RESULT) { inclusive = true } } },
                onOpenDetail = { id -> nav.navigate(Routes.detail(id.value, Routes.RESULT)) },
            )
        }
        composable(Routes.SAVED) {
            TabScreen(nav, Routes.SAVED) {
                SavedRoute(onOpenSession = { nav.navigate(Routes.SESSION) }, onOpenDetail = { nav.navigate(Routes.detail(it.value, Routes.SAVED)) })
            }
        }
        composable(
            "${Routes.DETAIL}/{id}?from={from}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }, navArgument("from") { type = NavType.StringType; defaultValue = Routes.SAVED }),
        ) { entry ->
            // FR-63: back goes to where the detail was opened from (saved list or result), which is the previous entry.
            DetailRoute(entry.arguments?.getString("id").orEmpty(), onBack = { if (!nav.popBackStack()) nav.leaveTo(Routes.HOME) })
        }
        composable(Routes.PROGRESS) {
            TabScreen(nav, Routes.PROGRESS) {
                ProgressRoute(onOpenSign = { nav.navigate(Routes.detail(it.value, Routes.PROGRESS)) }, onOpenSession = { nav.navigate(Routes.SESSION) })
            }
        }
        composable(Routes.SETTINGS) {
            TabScreen(nav, Routes.SETTINGS) {
                SettingsRoute(
                    SettingsNav(
                        topics = { nav.navigate(Routes.TOPICS) },
                        chart = { nav.navigate(Routes.CHART) },
                        tutorial = { nav.navigate(Routes.onboarding(fromSettings = true)) },
                        credits = { nav.navigate(Routes.CREDITS) },
                        home = { nav.goTab(Routes.HOME) },
                    ),
                )
            }
        }
        composable(Routes.CHART) { ChartRoute(onBack = { nav.popBackStack() }) }
        composable(Routes.TOPICS) { TopicsRoute(onBack = { nav.popBackStack() }) }
        composable(Routes.CREDITS) { CreditsRoute(onBack = { nav.popBackStack() }) }
        composable(Routes.MAP) {
            TabScreen(nav, Routes.MAP) {
                com.signswipe.app.ui.map.MapRoute(onBack = null, onOpenSession = { nav.navigate(Routes.SESSION) })
            }
        }
        composable(Routes.SCAN) {
            com.signswipe.app.ui.scan.ScanRoute(onBack = { nav.popBackStack() }, onOpenSign = { nav.navigate(Routes.detail(it.value, Routes.SCAN)) })
        }
    }
}

/** Go to [route], dropping everything above it (or the whole stack when it is not there). */
fun NavHostController.leaveTo(route: String) {
    if (!popBackStack(route, inclusive = false)) navigate(route) { popUpTo(graph.id) { inclusive = true } }
}

/** Switch tabs keeping Home at the bottom of the stack (FR-17, FR-122). */
fun NavHostController.goTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Tab screen frame: content + bottom tabs; system back on a non-home tab returns to Home (FR-122). */
@Composable
fun TabScreen(nav: NavHostController, route: String, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(enabled = route != Routes.HOME) { nav.goTab(Routes.HOME) }
    Column(Modifier.fillMaxSize().statusBarsPadding().testTag("screen:$route")) {
        Column(Modifier.weight(1f), content = content)
        BottomTabs(
            items = listOf(
                TabItem(Routes.HOME, Icons.Rounded.Home, stringResource(R.string.tab_learn)),
                TabItem(Routes.SAVED, Icons.Rounded.Bookmark, stringResource(R.string.tab_saved)),
                TabItem(Routes.MAP, Icons.Rounded.Map, stringResource(R.string.tab_map)),
                TabItem(Routes.PROGRESS, Icons.Rounded.Insights, stringResource(R.string.tab_progress)),
                TabItem(Routes.SETTINGS, Icons.Rounded.Person, stringResource(R.string.tab_profile)),
            ),
            current = route,
            onSelect = { if (it != route) nav.goTab(it) },
            modifier = Modifier.navigationBarsPadding(),
        )
    }
}
