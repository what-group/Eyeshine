package app.eyeshine.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.ui.components.Glyph
import app.eyeshine.ui.components.Heading
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.IconButton
import app.eyeshine.ui.components.Separator
import app.eyeshine.ui.theme.Tokens
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton

private data class TabItem(val tab: Tab, val icon: Icon, val label: Int)

private val tabItems = listOf(
    TabItem(Tab.SCAN, Icon.SCAN, R.string.tab_scan),
    TabItem(Tab.CAMERA, Icon.CAMERA, R.string.tab_camera),
)

@Composable
fun BottomBar(current: Tab, flags: Int, onSelect: (Tab) -> Unit) {
    val c = Tokens.colors
    Column(Modifier.fillMaxWidth().background(c.background)) {
        Separator()
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp).selectableGroup(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            tabItems.forEach { item ->
                TabButton(item, item.tab == current, if (item.tab == Tab.SCAN) flags else 0) { onSelect(item.tab) }
            }
        }
    }
}

@Composable
private fun RowScope.TabButton(item: TabItem, selected: Boolean, badge: Int, onClick: () -> Unit) {
    val c = Tokens.colors
    val label = stringResource(item.label)
    val badgeText = if (badge > 0) pluralStringResource(R.plurals.check_done_flags, badge, badge) else null
    val pill by animateColorAsState(if (selected) c.secondary else Color.Transparent, label = "pill")
    val tint by animateColorAsState(if (selected) c.foreground else c.mutedForeground, label = "tint")
    UnstyledButton(
        onClick = onClick,
        role = Role.Tab,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(Tokens.radius.xl))
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.Tab
                contentDescription = label
                if (badgeText != null) stateDescription = badgeText
            },
        indication = LocalIndication.current,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(pill).padding(horizontal = 18.dp, vertical = 4.dp)) {
                Glyph(item.icon, size = 22.dp, color = tint)
                if (badge > 0) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 8.dp, y = (-2).dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(c.destructive),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(badge.coerceAtMost(9).toString(), style = Tokens.type.caption, color = c.destructiveForeground)
                    }
                }
            }
            Text(label, style = Tokens.type.caption, color = tint)
        }
    }
}

@Composable
fun TopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 56.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(Icon.BACK, stringResource(R.string.action_back), onBack)
        } else {
            Box(Modifier.size(12.dp))
        }
        Heading(title, Modifier.weight(1f).padding(horizontal = 4.dp), style = Tokens.type.heading)
        actions()
    }
}

@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Tokens.colors.background)) {
        TopBar(title, onBack = onBack, actions = actions)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun TabPage(
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Tokens.colors.background)) {
        TopBar(title, actions = actions)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}
