package app.eyeshine.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.eyeshine.AppContainer
import app.eyeshine.data.Prefs
import app.eyeshine.report.AppInfo
import app.eyeshine.ui.camera.CameraTab
import app.eyeshine.ui.components.LocalToaster
import app.eyeshine.ui.components.Toaster
import app.eyeshine.ui.help.FoundScreen
import app.eyeshine.ui.room.RoomViewModel
import app.eyeshine.ui.scan.ScanTab
import app.eyeshine.ui.settings.AboutScreen
import app.eyeshine.ui.settings.CapabilitiesScreen
import app.eyeshine.ui.settings.LimitsScreen
import app.eyeshine.ui.settings.ModelScreen
import app.eyeshine.ui.settings.PermissionsScreen
import app.eyeshine.ui.settings.SettingsScreen
import app.eyeshine.ui.settings.TermsScreen
import app.eyeshine.ui.settings.UpdateReadyDialog
import app.eyeshine.ui.shared.Problem
import app.eyeshine.ui.shared.ProblemSheet
import app.eyeshine.ui.shared.VoiceDialog
import app.eyeshine.ui.shared.ReportPreview
import app.eyeshine.ui.theme.Tokens
import app.eyeshine.ui.tools.ListenTool
import app.eyeshine.ui.tools.MagnetTool
import app.eyeshine.ui.tools.PlacesScreen
import app.eyeshine.ui.tools.UnplugTool
import app.eyeshine.ui.welcome.SplashScreen
import app.eyeshine.ui.welcome.TermsGate
import app.eyeshine.ui.welcome.WelcomeScreen
import com.composeunstyled.TooltipHost

enum class Tab { SCAN, CAMERA }

sealed interface Route {
    data object Main : Route
    data object Found : Route
    data object Settings : Route
    data object Model : Route
    data object Capabilities : Route
    data object Permissions : Route
    data object Limits : Route
    data object Unplug : Route
    data object Magnet : Route
    data object Listen : Route
    data object Places : Route
    data object Terms : Route
    data object About : Route
    data class Preview(val path: String) : Route
}

class Nav(private val stack: SnapshotStateList<Route>, private val tabState: MutableState<Tab>) {
    val top: Route get() = stack.last()
    val depth: Int get() = stack.size
    var tab: Tab
        get() = tabState.value
        set(v) {
            tabState.value = v
        }

    /** Where the tapped tile was, so the next screen's color can grow from it. Null for a plain slide. */
    var origin: Offset? = null
        private set

    fun push(r: Route) {
        origin = null
        stack.add(r)
    }

    fun open(r: Route, from: Offset) {
        origin = from
        stack.add(r)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun openTab(t: Tab) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        tab = t
    }
}

@Composable
fun EyeshineRoot(container: AppContainer) {
    var welcomed by rememberSaveable { mutableStateOf(container.prefs.onboardingDone) }
    var agreed by rememberSaveable { mutableStateOf(container.prefs.agreedToTerms) }
    var splashed by rememberSaveable { mutableStateOf(false) }
    val activity = LocalActivity.current
    val toaster = remember { Toaster() }
    CompositionLocalProvider(LocalToaster provides toaster) {
        TooltipHost(Modifier.fillMaxSize().background(Tokens.colors.background)) {
            Screen {
                if (!splashed) {
                    SplashScreen(onDone = { splashed = true })
                } else if (!welcomed) {
                    WelcomeScreen(onNext = { welcomed = true })
                } else if (!agreed) {
                    TermsGate(
                        updated = container.prefs.onboardingDone,
                        onAgree = {
                            container.prefs.termsAgreed = Prefs.TERMS_VERSION
                            container.prefs.onboardingDone = true
                            agreed = true
                        },
                        onDecline = { activity?.finish() },
                    )
                } else {
                    Main(container)
                }
                toaster.Host(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp))
            }
        }
    }
}

@Composable
private fun Screen(content: @Composable BoxScope.() -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val wide = maxWidth >= WideFrom
    CompositionLocalProvider(LocalWide provides wide, LocalShort provides (wide && maxHeight < ShortUnder)) { content() }
}

@Composable
private fun Main(container: AppContainer) {
    val stack = remember { mutableStateListOf<Route>(Route.Main) }
    val tabState = rememberSaveable { mutableStateOf(Tab.SCAN) }
    val nav = remember { Nav(stack, tabState) }
    val room: RoomViewModel = viewModel()
    val context = LocalContext.current
    var problem by remember { mutableStateOf(container.crashLog.pending()?.let { Problem(it, crash = true) }) }
    BackHandler(enabled = nav.depth > 1 || nav.tab != Tab.SCAN) {
        if (nav.depth > 1) nav.pop() else nav.tab = Tab.SCAN
    }
    AnimatedContent(
        targetState = nav.top,
        transitionSpec = {
            val forward = targetState != Route.Main
            if (nav.origin != null) return@AnimatedContent grow(forward)
            (slideInHorizontally(tween(240)) { if (forward) it / 6 else -it / 6 } + fadeIn(tween(200))) togetherWith
                (slideOutHorizontally(tween(240)) { if (forward) -it / 6 else it / 6 } + fadeOut(tween(160)))
        },
        label = "route",
    ) { route ->
        val shown by transition.animateFloat({ tween(GROW_MS) }, label = "grow") { if (it == EnterExitState.Visible) 1f else 0f }
        Box(if (route == Route.Main) Modifier else Modifier.growFrom(nav.origin) { shown }) {
            when (route) {
                Route.Main -> Tabs(container, nav, room)
                Route.Found -> FoundScreen(onBack = nav::pop)
                Route.Settings -> SettingsScreen(container, nav, onProblem = { problem = Problem(AppInfo.text(context), crash = false) })
                Route.Terms -> TermsScreen(onBack = nav::pop)
                Route.About -> AboutScreen(onBack = nav::pop)
                is Route.Preview -> ReportPreview(route.path, onBack = nav::pop)
                Route.Model -> ModelScreen(container, onBack = nav::pop)
                Route.Capabilities -> CapabilitiesScreen(container, onBack = nav::pop)
                Route.Permissions -> PermissionsScreen(onBack = nav::pop)
                Route.Limits -> LimitsScreen(onBack = nav::pop)
                Route.Unplug -> UnplugTool(room, container, onBack = nav::pop)
                Route.Magnet -> MagnetTool(room, container, onBack = nav::pop)
                Route.Listen -> ListenTool(room, container, onBack = nav::pop)
                Route.Places -> PlacesScreen(room, container, onBack = nav::pop)
            }
        }
    }
    UpdateReadyDialog(container)
    VoiceDialog(container.speaker)
    ProblemSheet(problem, onDismiss = {
        if (problem?.crash == true) container.crashLog.clear()
        problem = null
    })
}

@Composable
private fun Tabs(container: AppContainer, nav: Nav, room: RoomViewModel) {
    val ui by room.ui.collectAsState()
    val bar: @Composable () -> Unit = {
        if (LocalWide.current) {
            WideNav(nav.tab, ui.flags.size, onSelect = { nav.tab = it }, onSettings = { nav.push(Route.Settings) })
        } else {
            BottomBar(nav.tab, ui.flags.size, onSelect = { nav.tab = it })
        }
    }
    when (nav.tab) {
        Tab.SCAN -> ScanTab(room, ui, container, nav, bar)
        Tab.CAMERA -> CameraTab(room, ui, container, bar)
    }
}
