package app.eyeshine.ui.tools

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import app.eyeshine.ui.components.drawEye
import app.eyeshine.ui.components.svgPath
import app.eyeshine.ui.theme.LightPalette

/** The room is drawn on a 400 by 500 grid, the same one the website uses. */
val RoomGrid = Size(400f, 500f)
private const val FLOOR_Y = 384f
private const val BLEED = 800f
private const val LINE = 7f

private val tone = LightPalette

/** [spot] is its place in R.array.spots, so a checked thing is stored the way the list always was. */
class Thing(val spot: Int, val box: Rect, val iris: Color, private val eye: Rect, private val art: DrawScope.() -> Unit) {
    fun draw(scope: DrawScope, open: Float) = with(scope) {
        art()
        drawEye(eye.center, eye.width / 2, iris, tone.ink, open)
    }
}

private fun box(x: Int, y: Int, width: Int, height: Int) = Rect(Offset(x.toFloat(), y.toFloat()), Size(width.toFloat(), height.toFloat()))
private fun eye(x: Int, y: Int, size: Int) = box(x, y, size, size)

private fun line(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.shape(path: Path, fill: Color? = null, width: Float = LINE) {
    if (fill != null) drawPath(path, fill)
    drawPath(path, tone.ink, style = line(width))
}

private fun DrawScope.block(area: Rect, corner: Float, fill: Color) {
    drawRoundRect(fill, area.topLeft, area.size, CornerRadius(corner))
    drawRoundRect(tone.ink, area.topLeft, area.size, CornerRadius(corner), style = line(LINE))
}

private fun DrawScope.disc(x: Float, y: Float, radius: Float, fill: Color, width: Float = LINE) {
    drawCircle(fill, radius, Offset(x, y))
    drawCircle(tone.ink, radius, Offset(x, y), style = line(width))
}

private val smokeCase = svgPath("M14 4h72v8a36 36 0 0 1-72 0z")
private val acSlat = svgPath("M62 44h50")
private val books = svgPath("M18 62V22h16v40M34 62V14h16v48")
private val shelfBoard = svgPath("M6 64h100")
private val hills = svgPath("M12 80 42 50l20 18 14-12 24 24z")
private val antennas = svgPath("M20 40V10M78 40V10")
private val cracks = svgPath("M10 18 22 24M54 8 46 18M58 46 48 40")
private val mirrorShine = svgPath("M52 98 62 80M42 98l4-7")
private val hookRail = svgPath("M10 14h66")
private val hanger = svgPath("M43 50v8L12 84h62L43 58")
private val lampStand = svgPath("M41 56v30M22 88h38")
private val lampShade = svgPath("M24 8h34l16 48H8z")
private val clockLegs = svgPath("M14 78l8-10M48 78l-8-10")
private val chargerCable = svgPath("M28 54c0 14 10 12 14 20")
private val tvAerial = svgPath("M40 18 26 4M66 18 80 4")
private val boardCable = svgPath("M116 28c10 0 10-14 20-14")
private val leaves = svgPath("M49 48C20 46 14 26 16 10c20 2 34 14 33 38C50 22 64 8 84 8c2 22-10 38-35 40z")
private val pot = svgPath("M20 48h58l-8 42H28z")

const val CLOCK = 1
const val CHARGER = 2
const val BOARD = 3
const val TV = 4
const val LAMP = 5
const val FAN = 6
const val ROUTER = 12

/** In the order to check them: high corners, then the walls, then beside the bed, then the floor. */
val roomThings: List<Thing> = listOf(
    Thing(0, box(140, 0, 100, 62), tone.alarm, eye(31, 10, 38)) { shape(smokeCase, tone.eyeWhite) },
    Thing(FAN, box(258, 38, 134, 68), tone.signal, eye(16, 16, 34)) {
        block(box(6, 8, 122, 50), 14f, tone.eyeWhite)
        shape(acSlat)
    },
    Thing(11, box(6, 52, 112, 74), tone.leaf, eye(60, 22, 38)) {
        shape(books, tone.signal)
        shape(shelfBoard, width = 10f)
    },
    Thing(8, box(140, 92, 112, 92), tone.light, eye(56, 16, 36)) {
        block(box(8, 8, 96, 76), 10f, tone.signal)
        shape(hills, tone.leaf)
    },
    Thing(ROUTER, box(296, 112, 98, 74), tone.alarm, eye(33, 30, 34)) {
        shape(antennas)
        block(box(8, 34, 82, 34), 12f, tone.light)
    },
    Thing(13, box(12, 142, 66, 60), tone.calm, eye(15, 12, 38)) { shape(cracks, width = 5f) },
    Thing(7, box(306, 190, 84, 122), tone.signal, eye(20, 28, 44)) {
        drawOval(tone.eyeWhite, Offset(7f, 7f), Size(70f, 108f))
        drawOval(tone.ink, Offset(7f, 7f), Size(70f, 108f), style = line(LINE))
        shape(mirrorShine, width = 5f)
    },
    Thing(10, box(8, 212, 86, 96), tone.alarm, eye(26, 14, 34)) {
        shape(hookRail, width = 10f)
        shape(hanger, tone.light)
    },
    Thing(LAMP, box(8, 314, 82, 92), tone.calm, eye(24, 17, 34)) {
        shape(lampStand)
        shape(lampShade, tone.light)
    },
    Thing(CLOCK, box(282, 316, 62, 82), tone.light, eye(13, 26, 36)) {
        shape(clockLegs)
        disc(13f, 18f, 9f, tone.eyeWhite, 5f)
        disc(49f, 18f, 9f, tone.eyeWhite, 5f)
        disc(31f, 44f, 25f, tone.alarm)
    },
    Thing(CHARGER, box(342, 322, 56, 78), tone.alarm, eye(13, 14, 30)) {
        shape(chargerCable)
        block(box(7, 6, 42, 48), 12f, tone.eyeWhite)
    },
    Thing(TV, box(6, 410, 108, 86), tone.light, eye(28, 24, 50)) {
        shape(tvAerial)
        block(box(7, 18, 94, 62), 14f, tone.leaf)
    },
    Thing(BOARD, box(134, 440, 138, 56), tone.signal, eye(45, 11, 34)) {
        shape(boardCable)
        block(box(6, 6, 112, 44), 14f, tone.eyeWhite)
        drawCircle(tone.ink, 6f, Offset(28f, 28f))
        drawCircle(tone.ink, 6f, Offset(96f, 28f))
    },
    Thing(9, box(296, 402, 98, 96), tone.alarm, eye(32, 51, 34)) {
        shape(leaves, tone.leaf)
        shape(pot, tone.signal)
    },
)

private val skirting = svgPath("M-800 384h2000")
private val nightstand = svgPath("M286 396h108M298 396v40M382 396v40")
private val lampTable = svgPath("M10 404h78")
private val blanket = svgPath("M102 330q0-14 14-14h148q14 0 14 14v88H102z")
private val blanketFold = svgPath("M102 356h176")

/** Draws past the grid on every side, so a wide or tall screen has no bare edges. */
fun DrawScope.drawRoom() {
    drawRect(tone.calm, Offset(-BLEED, -BLEED), Size(RoomGrid.width + 2 * BLEED, BLEED + FLOOR_Y))
    drawRect(tone.alarm, Offset(-BLEED, FLOOR_Y), Size(RoomGrid.width + 2 * BLEED, BLEED))
    shape(skirting)
    shape(nightstand)
    shape(lampTable)
    block(box(108, 222, 164, 112), 24f, tone.light)
    block(box(122, 282, 62, 44), 16f, tone.eyeWhite)
    block(box(196, 282, 62, 44), 16f, tone.eyeWhite)
    shape(blanket, tone.signal)
    shape(blanketFold)
}
