package app.eyeshine.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.IconButton
import app.eyeshine.ui.theme.Palette
import app.eyeshine.ui.theme.Tokens
import app.eyeshine.ui.theme.ToneSurface
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton

val ScreenEdge = 20.dp

/** Landscape phones and tablets put things side by side instead of on top of each other. */
val LocalWide = compositionLocalOf { false }
val WideFrom = 600.dp

/** A phone on its side has no height to spare. */
val LocalShort = compositionLocalOf { false }
val ShortUnder = 480.dp
val ReadingWidth = 640.dp
private const val LEAD_SHARE = 0.42f
private val TabsWidth = 320.dp

/** Keeps content off the edge, and clear of a camera cutout when the phone is on its side. */
@Composable
fun Modifier.screenEdge(sides: WindowInsetsSides = WindowInsetsSides.Horizontal): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(sides)).padding(horizontal = ScreenEdge)

private val BottomBarSpace = 96.dp

private data class TabItem(val tab: Tab, val icon: Icon, val label: Int)

private val tabItems = listOf(
    TabItem(Tab.SCAN, Icon.SCAN, R.string.tab_scan),
    TabItem(Tab.CAMERA, Icon.CAMERA, R.string.tab_camera),
)

private class BarColors(val bar: Color, val pill: Color, val on: Color, val off: Color)

private fun barColors(c: Palette) = if (c.dark) {
    BarColors(c.foreground.copy(alpha = 0.22f).compositeOver(c.background), c.primary, c.primaryForeground, c.foreground)
} else {
    BarColors(c.primary, c.primaryForeground, c.primary, c.primaryForeground)
}

/** The bar across the top of wide screens: the name, the tabs and the settings, as on a website. */
@Composable
fun WideNav(tab: Tab, flags: Int, onSelect: (Tab) -> Unit, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().screenEdge().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Heading(stringResource(R.string.app_name), Modifier.weight(1f), style = Tokens.type.heading)
        BottomBar(tab, flags, onSelect, Modifier.width(TabsWidth))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            IconButton(Icon.SETTINGS, stringResource(R.string.action_settings), onSettings)
        }
    }
}

/** Fades the page out behind the floating bar, so cards scrolling under it don't run into it. */
@Composable
fun BoxScope.FloatingBar(tone: Color, bar: @Composable () -> Unit) {
    val page = Tokens.colors.background
    if (LocalWide.current) return
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .background(Brush.verticalGradient(0f to page.copy(alpha = 0f), 0.4f to page))
            .padding(horizontal = ScreenEdge)
            .padding(top = 28.dp),
    ) { ToneSurface(tone, bar) }
}

@Composable
fun BottomBar(current: Tab, flags: Int, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val colors = barColors(Tokens.colors)
    val wide = LocalWide.current
    val place = if (wide) modifier else modifier.navigationBarsPadding().padding(bottom = 12.dp)
    Row(
        place
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(colors.bar)
            .padding(if (wide) 4.dp else 6.dp)
            .selectableGroup(),
    ) {
        tabItems.forEach { item ->
            TabButton(item, item.tab == current, if (item.tab == Tab.SCAN) flags else 0, colors) { onSelect(item.tab) }
        }
    }
}

@Composable
private fun RowScope.TabButton(item: TabItem, selected: Boolean, badge: Int, colors: BarColors, onClick: () -> Unit) {
    val label = stringResource(item.label)
    val badgeText = if (badge > 0) pluralStringResource(R.plurals.check_done_flags, badge, badge) else null
    val pill by animateColorAsState(if (selected) colors.pill else colors.pill.copy(alpha = 0f), label = "pill")
    val tint = if (selected) colors.on else colors.off
    UnstyledButton(
        onClick = onClick,
        role = Role.Tab,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = if (LocalWide.current) 48.dp else 56.dp)
            .clip(RoundedCornerShape(50))
            .background(pill)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.Tab
                contentDescription = label
                if (badgeText != null) stateDescription = badgeText
            },
        indication = LocalIndication.current,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(item.icon, size = 22.dp, color = tint)
            Text(label, style = Tokens.type.label, color = tint)
            if (badge > 0) CountDot(badge, Tokens.colors.alarm, Tokens.colors.ink)
        }
    }
}

@Composable
fun CountDot(count: Int, fill: Color, color: Color) {
    Box(Modifier.size(24.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
        Text(count.coerceAtMost(9).toString(), style = Tokens.type.caption, color = color)
    }
}

@Composable
fun TopBar(
    title: String?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    width: Dp = Dp.Infinity,
    actions: @Composable RowScope.() -> Unit = {},
    lead: @Composable RowScope.() -> Unit = {},
) {
    Box(modifier.fillMaxWidth().statusBarsPadding().screenEdge(), contentAlignment = Alignment.TopCenter) {
        Row(
            Modifier.widthIn(max = width).fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (onBack != null) IconButton(Icon.BACK, stringResource(R.string.action_back), onBack)
            if (title != null) Heading(title, Modifier.weight(1f), style = Tokens.type.heading)
            lead()
            actions()
        }
    }
}

/** A screen of its own. With a [tone] it fills with that color and leaves the title to its headline. */
@Composable
fun Page(
    title: String?,
    onBack: (() -> Unit)? = null,
    tone: Color? = null,
    scroll: ScrollState = rememberScrollState(),
    actions: @Composable RowScope.() -> Unit = {},
    lead: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val page: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().background(Tokens.colors.background)) {
            TopBar(title, onBack = onBack, width = ReadingWidth, actions = actions, lead = lead)
            Box(Modifier.fillMaxSize().verticalScroll(scroll).screenEdge(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = ReadingWidth).fillMaxWidth().padding(top = 4.dp, bottom = 24.dp).navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )
            }
        }
    }
    if (tone == null) page() else ToneSurface(tone, page)
}

/** Home and scanning: the tone on top, with a light sheet below that slides under the bottom bar. */
@Composable
fun SplitPage(
    tone: Color,
    title: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bar: @Composable () -> Unit = {},
    top: @Composable ColumnScope.() -> Unit,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    val fill = Tokens.colors.on(tone).background
    if (LocalWide.current) {
        WidePage(tone, fill, bar, top, sheet)
        return
    }
    Column(Modifier.fillMaxSize().background(Tokens.colors.background)) {
        ToneSurface(tone) {
            if (title != null) TopBar(title, Modifier.background(fill), actions = actions) else Box(Modifier.fillMaxWidth().background(fill).statusBarsPadding())
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ToneSurface(tone) {
                Column(Modifier.fillMaxWidth().background(fill).padding(horizontal = ScreenEdge).padding(bottom = 24.dp), content = top)
            }
            Box(Modifier.background(fill)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = Tokens.radius.sheet, topEnd = Tokens.radius.sheet))
                        .background(Tokens.colors.background)
                        .padding(horizontal = ScreenEdge)
                        .padding(top = 12.dp, bottom = BottomBarSpace)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = sheet,
                )
            }
        }
    }
}

/** The two parts of a [SplitPage] next to each other under one bar, each with its own scroll. */
@Composable
private fun WidePage(
    tone: Color,
    fill: Color,
    bar: @Composable () -> Unit,
    top: @Composable ColumnScope.() -> Unit,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Tokens.colors.background)) {
        ToneSurface(tone, bar)
        Row(Modifier.weight(1f).screenEdge(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            val short = LocalShort.current
            val lead = Modifier.weight(LEAD_SHARE).fillMaxHeight().padding(bottom = 12.dp).navigationBarsPadding()
            val rest = Modifier.weight(1f - LEAD_SHARE).fillMaxHeight()
            ToneSurface(tone) {
                Column(lead.clip(RoundedCornerShape(Tokens.radius.sheet)).background(fill).verticalScroll(rememberScrollState()).padding(horizontal = if (short) 16.dp else 28.dp, vertical = if (short) 12.dp else 28.dp), verticalArrangement = Arrangement.Center, content = top)
            }
            Column(
                rest.verticalScroll(rememberScrollState()).padding(bottom = 16.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = sheet,
            )
        }
    }
}
