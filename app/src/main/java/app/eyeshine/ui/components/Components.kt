package app.eyeshine.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType

/** Panel with a thin outline and the deck's little corner screws. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    padding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Es.Panel)
            .border(BorderStroke(1.dp, if (highlight) Es.Yellow else Es.Line), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .drawBehind {
                val r = 2.5.dp.toPx()
                val inset = 7.dp.toPx()
                listOf(
                    Offset(inset, inset),
                    Offset(size.width - inset, inset),
                    Offset(inset, size.height - inset),
                    Offset(size.width - inset, size.height - inset),
                ).forEach { drawCircle(Es.LineStrong, r, it) }
            }
            .padding(padding),
        content = content,
    )
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = Es.TextDim) {
    Text(text.uppercase(), style = EsType.Label.copy(color = color), modifier = modifier)
}

/** "● ──── 03 — LIGHTS OFF" */
@Composable
fun StepHeader(number: Int, label: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(Es.Text))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.width(28.dp).height(1.dp).background(Es.LineStrong))
        Spacer(Modifier.width(8.dp))
        Text("%02d".format(number), style = EsType.Label.copy(color = Es.Yellow))
        Spacer(Modifier.width(6.dp))
        Box(Modifier.width(10.dp).height(1.dp).background(Es.LineStrong))
        Spacer(Modifier.width(6.dp))
        Label(label, color = Es.Text)
    }
}

@Composable
fun Headline(text: String, modifier: Modifier = Modifier, big: Boolean = false) {
    Text(text.uppercase(), style = if (big) EsType.Display else EsType.Headline, modifier = modifier)
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) Es.Yellow else Es.Panel2)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            style = EsType.Button.copy(color = if (enabled) Es.OnYellow else Es.TextFaint),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(50))
            .border(1.dp, if (enabled) Es.LineStrong else Es.Line, RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            style = EsType.Button.copy(color = if (enabled) Es.Text else Es.TextFaint, fontSize = EsType.Label.fontSize),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Es.Yellow) {
    Text(
        text,
        style = EsType.Body.copy(color = color),
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 8.dp),
    )
}

enum class Tone { FLAG, NOTE, PLAIN, GONE }

@Composable
fun Tag(text: String, tone: Tone, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    val base = modifier.clip(shape)
    val styled = when (tone) {
        Tone.FLAG -> base.background(Es.Yellow)
        Tone.NOTE -> base.border(1.dp, Es.Yellow, shape)
        Tone.PLAIN -> base.border(1.dp, Es.LineStrong, shape)
        Tone.GONE -> base.border(1.dp, Es.Yellow, shape).background(Es.YellowSoft)
    }
    Text(
        text.uppercase(),
        style = EsType.Label.copy(
            fontSize = EsType.Label.fontSize * 0.85f,
            letterSpacing = EsType.Label.letterSpacing * 0.7f,
            color = when (tone) {
                Tone.FLAG -> Es.OnYellow
                Tone.NOTE, Tone.GONE -> Es.Yellow
                Tone.PLAIN -> Es.TextDim
            },
        ),
        modifier = styled.padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

/** Four signal bars from RSSI: strong ≥ -60, ≥ -70, ≥ -80, else weak. */
@Composable
fun SignalBars(rssi: Int, modifier: Modifier = Modifier, highlight: Boolean = false) {
    val level = when {
        rssi >= -60 -> 4
        rssi >= -70 -> 3
        rssi >= -80 -> 2
        else -> 1
    }
    Canvas(modifier.size(width = 22.dp, height = 14.dp)) {
        val bw = size.width / 5.5f
        for (i in 0 until 4) {
            val h = size.height * (i + 1) / 4f
            drawRect(
                color = if (i < level) (if (highlight) Es.Yellow else Es.Text) else Es.Line,
                topLeft = Offset(i * bw * 1.45f, size.height - h),
                size = Size(bw, h),
            )
        }
    }
}

/** 36 slices of 10°, north at the top. Lit slices are directions already checked. */
@Composable
fun CoverageRing(covered: List<Boolean>, modifier: Modifier = Modifier, heading: Float? = null, size: Dp = 72.dp) {
    Canvas(modifier.size(size)) {
        val n = covered.size.takeIf { it > 0 } ?: 36
        val sweep = 360f / n
        val stroke = this.size.minDimension * 0.16f
        val inset = stroke / 2
        for (i in 0 until n) {
            drawArc(
                color = if (covered.getOrElse(i) { false }) Es.Yellow else Es.Line,
                startAngle = -90f + i * sweep + 0.8f,
                sweepAngle = sweep - 1.6f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - stroke, this.size.height - stroke),
                style = Stroke(width = stroke),
            )
        }
        heading?.let { h ->
            val a = Math.toRadians((h - 90f).toDouble())
            val r = this.size.minDimension / 2 - stroke * 1.4f
            val c = center
            drawLine(Es.Text, c, Offset(c.x + (r * kotlin.math.cos(a)).toFloat(), c.y + (r * kotlin.math.sin(a)).toFloat()), strokeWidth = 2.dp.toPx())
            drawCircle(Es.Text, 2.5.dp.toPx(), c)
        }
    }
}

@Composable
fun Bullet(text: String, modifier: Modifier = Modifier, filled: Boolean = true, style: androidx.compose.ui.text.TextStyle = EsType.Body) {
    Row(modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(7.dp)
                .then(if (filled) Modifier.background(Es.Yellow) else Modifier.border(1.dp, Es.TextDim)),
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = style)
    }
}

@Composable
fun KeyValue(key: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(key, style = EsType.Small, modifier = Modifier.weight(0.42f))
        Text(value, style = EsType.Body, modifier = Modifier.weight(0.58f))
    }
}

@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Es.Line))
}

@Composable
fun ButtonRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun Gap(h: Dp = 16.dp) = Spacer(Modifier.height(h))
