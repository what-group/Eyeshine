package app.eyeshine.sensors

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Finds steady tones too high for most people to hear (17–21.5 kHz) in microphone audio.
 *
 * Each block of [fftSize] samples is windowed and transformed; a tone is a narrow peak
 * [minAboveDb] above the band's median level. A tone becomes [Tone.confirmed] once it has
 * been heard in most blocks for [confirmSeconds]. Plain Kotlin, so tests can feed it sine
 * waves.
 */
class ToneDetector(
    val sampleRate: Int,
    val fftSize: Int = 4096,
    lowHz: Float = 17_000f,
    highHz: Float = 21_500f,
    private val minAboveDb: Float = 18f,
    private val confirmSeconds: Float = 2f,
    private val bars: Int = 36,
) {
    /** One block: [levels] are dB above the band's median, one per bar, for drawing. */
    class Frame(val levels: FloatArray, val peakKhz: Float?, val peakAboveDb: Float)

    class Tone(val khz: Float, val firstBlock: Int) {
        var blocks = 0
            internal set
        var lastBlock = firstBlock
            internal set
        var peakAboveDb = 0f
            internal set
        var confirmed = false
            internal set
    }

    private val binHz = sampleRate.toFloat() / fftSize
    private val lowBin = ceil(lowHz / binHz).toInt()
    private val highBin = min(floor(min(highHz, sampleRate / 2f - 200f) / binHz).toInt(), fftSize / 2 - 3)
    private val window = FloatArray(fftSize) { (0.5 - 0.5 * cos(2 * PI * it / (fftSize - 1))).toFloat() }
    private val re = FloatArray(fftSize)
    private val im = FloatArray(fftSize)
    private val db = FloatArray(fftSize / 2)
    private val blocksPerSecond = sampleRate.toFloat() / fftSize
    private var block = 0
    private val tracked = ArrayList<Tone>()

    /** True when the microphone's sample rate leaves room for the band at all. */
    val usable: Boolean get() = highBin - lowBin > 8

    val confirmed: List<Tone> get() = tracked.filter { it.confirmed }

    fun secondsOf(t: Tone): Float = t.blocks / blocksPerSecond

    /** [samples] holds at least [fftSize] values from -1 to 1. */
    fun process(samples: FloatArray): Frame {
        for (i in 0 until fftSize) {
            re[i] = samples[i] * window[i]
            im[i] = 0f
        }
        fft(re, im)
        for (k in lowBin - 2..highBin + 2) db[k] = (10 * log10(re[k] * re[k] + im[k] * im[k] + 1e-20)).toFloat()
        val floor = median(lowBin, highBin)
        var peakBin = -1
        var peakAbove = 0f
        val peaks = ArrayList<Pair<Float, Float>>(3)
        for (k in lowBin..highBin) {
            val above = db[k] - floor
            if (above < minAboveDb) continue
            if (db[k] < db[k - 1] || db[k] < db[k + 1] || db[k] < db[k - 2] || db[k] < db[k + 2]) continue
            // Parabolic interpolation between neighbouring bins for a finer frequency.
            val a = db[k - 1]
            val b = db[k]
            val c = db[k + 1]
            val denom = a - 2 * b + c
            val offset = if (abs(denom) > 1e-6f) (0.5f * (a - c) / denom).coerceIn(-0.5f, 0.5f) else 0f
            val khz = (k + offset) * binHz / 1000f
            peaks += khz to above
            if (above > peakAbove) {
                peakAbove = above
                peakBin = k
            }
        }
        track(peaks.sortedByDescending { it.second }.take(3))
        block++
        val levels = FloatArray(bars) { i ->
            val from = lowBin + (highBin - lowBin) * i / bars
            val to = max(from + 1, lowBin + (highBin - lowBin) * (i + 1) / bars)
            var m = 0f
            for (k in from until to) m = max(m, db[k] - floor)
            m.coerceIn(0f, 48f)
        }
        val peakKhz = if (peakBin >= 0) peaks.maxByOrNull { it.second }?.first else null
        return Frame(levels, peakKhz, peakAbove)
    }

    private fun track(peaks: List<Pair<Float, Float>>) {
        for ((khz, above) in peaks) {
            val t = tracked.firstOrNull { abs(it.khz - khz) <= MATCH_KHZ } ?: Tone(khz, block).also { tracked += it }
            if (t.lastBlock == block && t.blocks > 0) continue
            t.blocks++
            t.lastBlock = block
            t.peakAboveDb = max(t.peakAboveDb, above)
            val span = block - t.firstBlock + 1
            if (!t.confirmed && t.blocks >= confirmSeconds * blocksPerSecond && t.blocks >= span * PRESENT_SHARE) t.confirmed = true
        }
        // Forget unconfirmed tones that stopped, so a passing chirp never adds up across the room.
        tracked.removeAll { !it.confirmed && block - it.lastBlock > blocksPerSecond * FORGET_SECONDS }
    }

    private fun median(from: Int, to: Int): Float {
        val values = db.copyOfRange(from, to + 1)
        values.sort()
        return values[values.size / 2]
    }

    private companion object {
        const val MATCH_KHZ = 0.06f
        const val PRESENT_SHARE = 0.6f
        const val FORGET_SECONDS = 1.5f

        /** In-place radix-2 FFT; the size must be a power of two. */
        fun fft(re: FloatArray, im: FloatArray) {
            val n = re.size
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j xor bit
                if (i < j) {
                    var t = re[i]; re[i] = re[j]; re[j] = t
                    t = im[i]; im[i] = im[j]; im[j] = t
                }
            }
            var len = 2
            while (len <= n) {
                val ang = -2 * PI / len
                val wr = cos(ang).toFloat()
                val wi = sin(ang).toFloat()
                var i = 0
                while (i < n) {
                    var cr = 1f
                    var ci = 0f
                    for (k in 0 until len / 2) {
                        val a = i + k
                        val b = a + len / 2
                        val xr = re[b] * cr - im[b] * ci
                        val xi = re[b] * ci + im[b] * cr
                        re[b] = re[a] - xr
                        im[b] = im[a] - xi
                        re[a] += xr
                        im[a] += xi
                        val nr = cr * wr - ci * wi
                        ci = cr * wi + ci * wr
                        cr = nr
                    }
                    i += len
                }
                len = len shl 1
            }
        }
    }
}
