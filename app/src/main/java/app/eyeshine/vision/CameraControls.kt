package app.eyeshine.vision

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** What the open camera lets the app set by hand. Every phone differs, so each control checks here. */
data class CameraAbilities(
    /** Exposure compensation in the camera's own steps, and the EV of one step. */
    val evSteps: IntRange,
    val evStep: Float,
    val maxZoom: Float,
    /** Closest focus, in diopters (1 / metres); 0 for a fixed-focus lens. */
    val minFocusDiopters: Float,
    /** The lens can be focused at a set distance with autofocus off. */
    val manualFocus: Boolean,
    /** Tapping the picture can focus there (autofocus with a focus area). */
    val tapFocus: Boolean,
    /** ISO and shutter speed can be set by hand (Camera2 manual sensor control). */
    val manualSensor: Boolean,
    val isoRange: IntRange,
    val exposureRangeNs: LongRange,
    /** More than one means the aperture can be chosen; almost every phone has one. */
    val apertures: List<Float>,
    /** The slowest frame rates auto-exposure may use, which allows longer exposures in the dark. */
    val slowestFps: IntRange?,
) {
    val ev: Boolean get() = evStep > 0f && (evSteps.first < 0 || evSteps.last > 0)
    val zoom: Boolean get() = maxZoom > 1.05f
    val focus: Boolean get() = manualFocus
    val aperture: Boolean get() = apertures.size > 1
}

/** Settings chosen by hand. Null leaves that control on Auto. */
data class ManualSettings(
    val evStep: Int? = null,
    val zoom: Float? = null,
    val focusDiopters: Float? = null,
    val iso: Int? = null,
    val exposureNs: Long? = null,
    val aperture: Float? = null,
) {
    val allAuto: Boolean get() = this == ManualSettings()

    /** ISO or shutter speed is set, so auto-exposure is off. */
    val manualExposure: Boolean get() = iso != null || exposureNs != null

    /** Everything but zoom, which the camera changes without metering again. */
    val exposureAndFocus: ManualSettings get() = copy(zoom = null)
}

/** How the camera should expose and focus a check's frames. */
data class CapturePlan(
    val aeLock: Boolean = false,
    val noiseReductionOff: Boolean = false,
    /** Exposure compensation, in the camera's steps. */
    val evStep: Int = 0,
    /** Auto-exposure off at this ISO and exposure time (either may be null: the other is kept from auto). */
    val iso: Int? = null,
    val exposureNs: Long? = null,
    /** Autofocus off, focused at this distance in diopters. */
    val focusDiopters: Float? = null,
    val aperture: Float? = null,
    /** Frame rates auto-exposure may use; the slowest allow the longest exposures. */
    val fps: IntRange? = null,
) {
    val manualExposure: Boolean get() = iso != null || exposureNs != null

    companion object {
        /**
         * The best plan for [night] or the lens check on this camera, with [manual] choices on top.
         *
         * Night: a long exposure (1/10 s, ISO 3200) where ISO and shutter can be set; elsewhere
         * auto-exposure at the slowest frame rate, so it can expose longer. Focus is fixed near
         * 1.5 m where the lens allows it: autofocus can't find anything in the dark, and from
         * there the depth of field reaches the far wall.
         * Lens check: auto-exposure, metered with the torch off and then locked ([aeLock]).
         */
        fun of(
            night: Boolean,
            abilities: CameraAbilities?,
            manual: ManualSettings,
            aeLock: Boolean,
            noiseReductionOff: Boolean,
            allowLongExposure: Boolean = true,
        ): CapturePlan {
            val a = abilities
            val longExposure = night && allowLongExposure && a != null && a.manualSensor && !manual.manualExposure
            return CapturePlan(
                aeLock = aeLock && !manual.manualExposure,
                noiseReductionOff = noiseReductionOff,
                evStep = manual.evStep ?: 0,
                iso = manual.iso ?: if (longExposure) minOf(a!!.isoRange.last, NIGHT_ISO) else null,
                exposureNs = manual.exposureNs ?: if (longExposure) minOf(a!!.exposureRangeNs.last, NIGHT_EXPOSURE_NS) else null,
                focusDiopters = manual.focusDiopters ?: if (night && a?.manualFocus == true) minOf(a.minFocusDiopters, NIGHT_FOCUS_DIOPTERS) else null,
                aperture = manual.aperture,
                fps = if (night) a?.slowestFps else null,
            )
        }

        private const val NIGHT_ISO = 3200
        private const val NIGHT_EXPOSURE_NS = 100_000_000L
        private const val NIGHT_FOCUS_DIOPTERS = 0.65f
    }
}

/** The values each control's dial offers, and how they read. */
object Dials {
    /** Exposure compensation about every third of a stop (or every step, if steps are bigger), with 0 and both ends. */
    fun ev(a: CameraAbilities): List<Int> {
        if (!a.ev) return listOf(0)
        val every = max(1, (1f / 3f / a.evStep).roundToInt())
        return a.evSteps.filter { it % every == 0 || it == a.evSteps.first || it == a.evSteps.last }
    }

    private val ISO_STOPS = listOf(
        25, 32, 40, 50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800,
        1000, 1250, 1600, 2000, 2500, 3200, 4000, 5000, 6400, 8000, 10000, 12800,
    )

    fun iso(a: CameraAbilities): List<Int> = ISO_STOPS.filter { it in a.isoRange }.ifEmpty { listOf(a.isoRange.first) }

    private val SHUTTER_DENOMINATORS = listOf(
        8000, 6400, 5000, 4000, 3200, 2500, 2000, 1600, 1250, 1000, 800, 640, 500, 400, 320, 250,
        200, 160, 125, 100, 80, 60, 50, 40, 30, 25, 20, 15, 13, 10, 8, 6, 5, 4,
    )

    /** Shutter speeds in third stops, from 1/8000 s to 1/4 s, as long as the sensor allows. */
    fun shutter(a: CameraAbilities): List<Long> =
        SHUTTER_DENOMINATORS.map { 1_000_000_000L / it }.filter { it in a.exposureRangeNs }.ifEmpty { listOf(a.exposureRangeNs.first) }

    /** Focus from far (0, infinity) to the closest the lens allows, in 24 steps. */
    fun focus(a: CameraAbilities): List<Float> = (0..24).map { a.minFocusDiopters * it / 24f }

    /** Zoom in tenths up to 3×, then halves. */
    fun zoom(a: CameraAbilities): List<Float> {
        val fine = (10..30).map { it / 10f }.filter { it <= a.maxZoom + 1e-3f }
        val coarse = generateSequence(3.5f) { it + 0.5f }.takeWhile { it <= a.maxZoom + 1e-3f }.toList()
        return fine + coarse
    }

    fun nearest(choices: List<Float>, value: Float): Int = choices.indices.minByOrNull { abs(choices[it] - value) } ?: 0

    fun formatEv(steps: Int, a: CameraAbilities): String {
        val ev = steps * a.evStep
        return when {
            abs(ev) < 0.05f -> "0"
            ev > 0 -> String.format(Locale.ROOT, "+%.1f", ev)
            else -> String.format(Locale.ROOT, "−%.1f", -ev)
        }
    }

    fun formatShutter(ns: Long): String =
        if (ns >= 300_000_000L) String.format(Locale.ROOT, "%.1f s", ns / 1e9) else "1/${(1e9 / ns).roundToInt()}"

    /** Diopters as a distance: 0 is infinity. */
    fun formatFocus(diopters: Float): String = when {
        diopters < 0.05f -> "∞"
        1f / diopters >= 10f -> String.format(Locale.ROOT, "%.0f m", 1f / diopters)
        else -> String.format(Locale.ROOT, "%.1f m", 1f / diopters)
    }

    fun formatZoom(zoom: Float): String = String.format(Locale.ROOT, "%.1f×", zoom)

    fun formatAperture(f: Float): String = String.format(Locale.ROOT, "f/%.1f", f)
}
