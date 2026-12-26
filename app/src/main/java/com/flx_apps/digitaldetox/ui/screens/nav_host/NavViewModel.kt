package com.flx_apps.digitaldetox.ui.screens.nav_host

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flx_apps.digitaldetox.MainActivity
import com.flx_apps.digitaldetox.ui.screens.main.MainTab
import com.flx_apps.digitaldetox.ui.screens.onboarding.OnboardingState
import com.flx_apps.digitaldetox.ui.screens.usage_stats.StatsMetric
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.olshevski.navigation.reimagined.navController
import dev.olshevski.navigation.reimagined.navigate
import dev.olshevski.navigation.reimagined.pop
import dev.olshevski.navigation.reimagined.popUpTo
import dev.olshevski.navigation.reimagined.replaceAll
import javax.inject.Inject
import timber.log.Timber

/**
 * The view model for the navigation host. It is responsible for managing the navigation state.
 */
@HiltViewModel
class NavViewModel @Inject constructor(private val savedStateHandle: SavedStateHandle) :
    ViewModel() {
    companion object {
        private const val TAB_KEY = "mainTab"

        /**
         * A factory function that creates a [NavViewModel]. We need to set the [viewModelStoreOwner]
         * to the [MainActivity] in order to avoid creating multiple instances of the view model.
         */
        @Composable
        fun navViewModel(): NavViewModel =
            viewModel(viewModelStoreOwner = LocalActivity.current as MainActivity)
    }

    /**
     * The navigation controller that manages the navigation state.
     */
    private val navController = navController<NavigationRoutes>(
        startDestination = if (OnboardingState.shouldShowOnboarding()) {
            NavigationRoutes.Onboarding
        } else {
            NavigationRoutes.Home
        }
    )

    // You may either make navController public or just its backstack. The latter is convenient
    // when you don't want to expose navigation methods in the UI layer.
    val backstack get() = navController.backstack
    val isBackHandlerEnabled get() = navController.backstack.entries.size > 1

    /** The page the main screen shows. Kept in the saved state, so it survives the process. */
    var tab: MainTab by mutableStateOf(
        savedStateHandle.get<String>(TAB_KEY)
            ?.let { name -> MainTab.entries.firstOrNull { it.name == name } } ?: MainTab.TODAY
    )
        private set

    /** What a link asks the statistics page to open with, until the page has taken it. */
    var pendingStats: NavigationRoutes.UsageStats? by mutableStateOf(null)
        private set

    /** Which card a link asks the statistics page to show, until the page has turned to it. */
    var askedMetric: StatsMetric? by mutableStateOf(null)

    /** Opens the statistics page on [metric]. */
    fun openStats(metric: StatsMetric) {
        askedMetric = metric
        openTab(MainTab.STATS)
    }

    fun openTab(tab: MainTab) {
        this.tab = tab
        savedStateHandle[TAB_KEY] = tab.name
    }

    /** Hands the statistics page its arguments, once. */
    fun takePendingStats(): NavigationRoutes.UsageStats? = pendingStats.also { pendingStats = null }

    /** Shows [tab] of the main screen, whatever is stacked on top of it. */
    private fun showMain(tab: MainTab) {
        if (!navController.popUpTo(inclusive = false) { it == NavigationRoutes.Home }) {
            navController.replaceAll(NavigationRoutes.Home)
        }
        openTab(tab)
    }

    /**
     * Handles the back press event.
     */
    fun onBackPress() {
        navController.pop()
    }

    /**
     * Leaves the onboarding flow: pops back when it was opened on top of another screen (e.g.
     * from the About screen), otherwise replaces it with the home screen (first run, where
     * onboarding is the only backstack entry).
     */
    fun exitOnboarding() {
        if (navController.backstack.entries.size > 1) {
            navController.pop()
        } else {
            navController.replaceAll(NavigationRoutes.Home)
        }
    }

    /**
     * Opens [route] for a link from outside the app, unless it is in front already or the
     * onboarding has to be finished first. The same screen with other arguments is replaced
     * rather than stacked on, and the start screen is gone back to.
     */
    fun openFromOutside(route: NavigationRoutes) {
        val current = navController.backstack.entries.lastOrNull()?.destination
        if (current == NavigationRoutes.Onboarding) return
        if (current == route && route != NavigationRoutes.Home) return
        when {
            route == NavigationRoutes.Home -> showMain(MainTab.TODAY)

            current != null && current::class == route::class -> {
                // through openRoute, which hands the screen its arguments
                navController.pop()
                openRoute(route)
            }

            else -> openRoute(route)
        }
    }

    /**
     * Opens [route] in place of the screen in front, so going back skips that screen: the setup
     * of a new group hands over to the group it made.
     */
    fun replaceRoute(route: NavigationRoutes) {
        navController.pop()
        openRoute(route)
    }

    /**
     * Opens a route from the [NavigationRoutes] enum.
     */
    fun openRoute(route: NavigationRoutes) {
        Timber.d("Navigating to $route")
        // the pages of the main screen are not screens of their own
        when (route) {
            is NavigationRoutes.UsageStats -> {
                pendingStats = route
                return showMain(MainTab.STATS)
            }

            NavigationRoutes.About -> return showMain(MainTab.SETTINGS)
            else -> {}
        }

        val routeString = route.toString()
        if (routeString.contains("(") && routeString.contains(")")) {
            kotlin.runCatching {
                // put all arguments into the saved state handle, so that they can be retrieved later from
                // child destinations
                val args = routeString.split("(", ")")[1].split(", ")
                for (arg in args) {
                    val split = arg.split("=")
                    if (split.size == 2) {
                        val (key, value) = split
                        savedStateHandle[key] = value
                    }
                }
            }.onFailure {
                Timber.e(it, "Failed to parse arguments from route $route")
            }
        }

        // navigate to the route
        navController.navigate(route)
    }
}