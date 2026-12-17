package app.eyeshine.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import app.eyeshine.AppContainer
import app.eyeshine.ui.capabilities.CapabilitiesScreen
import app.eyeshine.ui.help.FoundCameraScreen
import app.eyeshine.ui.help.LimitsScreen
import app.eyeshine.ui.home.HomeScreen
import app.eyeshine.ui.model.ModelScreen
import app.eyeshine.ui.onboarding.BeforeYouStartScreen
import app.eyeshine.ui.onboarding.PermissionsScreen
import app.eyeshine.ui.sweep.SweepScreen
import app.eyeshine.ui.sweep.SweepViewModel
import app.eyeshine.ui.theme.Es

sealed interface Route {
    data object Before : Route
    data class Permissions(val firstRun: Boolean) : Route
    data class Capabilities(val firstRun: Boolean) : Route
    data object Home : Route
    data class Sweep(val token: Long) : Route
    data class Report(val sweepId: Long) : Route
    data object Model : Route
    data object Found : Route
    data object Limits : Route
}

class Nav(private val stack: SnapshotStateList<Route>) {
    fun push(r: Route) {
        stack.add(r)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun replaceAll(r: Route) {
        stack.clear()
        stack.add(r)
    }

    fun replaceTop(r: Route) {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
        stack.add(r)
    }
}

@Composable
fun EyeshineRoot(container: AppContainer) {
    val stack = remember {
        mutableStateListOf<Route>(if (container.prefs.onboardingDone) Route.Home else Route.Before)
    }
    val nav = remember { Nav(stack) }
    BackHandler(enabled = stack.size > 1) { nav.pop() }

    Box(Modifier.fillMaxSize().background(Es.Bg)) {
        when (val r = stack.last()) {
            Route.Before -> BeforeYouStartScreen(onUnderstand = { nav.push(Route.Permissions(firstRun = true)) })
            is Route.Permissions -> PermissionsScreen(
                onContinue = {
                    if (r.firstRun) nav.push(Route.Capabilities(firstRun = true)) else nav.pop()
                },
            )
            is Route.Capabilities -> CapabilitiesScreen(
                container = container,
                onContinue = {
                    if (r.firstRun) {
                        container.prefs.onboardingDone = true
                        nav.replaceAll(Route.Home)
                    } else {
                        nav.pop()
                    }
                },
            )
            Route.Home -> HomeScreen(container, nav)
            is Route.Sweep -> {
                val vm: SweepViewModel = viewModel(key = "sweep-${r.token}")
                SweepScreen(vm, container, nav)
            }
            is Route.Report -> {
                val vm: SweepViewModel = viewModel(key = "report-${r.sweepId}")
                LaunchedEffect(r.sweepId) { vm.load(r.sweepId) }
                SweepScreen(vm, container, nav)
            }
            Route.Model -> ModelScreen(container, onBack = nav::pop)
            Route.Found -> FoundCameraScreen(onBack = nav::pop)
            Route.Limits -> LimitsScreen(onBack = nav::pop)
        }
    }
}
