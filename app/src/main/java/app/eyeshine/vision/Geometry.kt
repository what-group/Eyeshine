package app.eyeshine.vision

import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    fun norm(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val n = norm()
        return if (n < 1e-9f) this else Vec3(x / n, y / n, z / n)
    }

    infix fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
}

data class ImagePoint(val x: Float, val y: Float)

/**
 * Converts between image positions and world directions.
 *
 * The rotation matrix is Android's row-major 3x3 matrix from
 * SensorManager.getRotationMatrixFromVector: world = R * device, with world X east,
 * Y north and Z up. The back camera looks along device -Z; in an upright portrait image
 * "right" is device +X and "down" is device -Y. The front camera looks along +Z and its
 * (unmirrored) image is flipped left to right relative to the device.
 *
 * Image coordinates are always for the upright image (after applying the frame's
 * rotationDegrees), with [focalPx] the focal length in pixels at that size.
 */
object Directions {
    private const val RAD = 180f / Math.PI.toFloat()

    fun mul(r: FloatArray, v: Vec3) = Vec3(
        r[0] * v.x + r[1] * v.y + r[2] * v.z,
        r[3] * v.x + r[4] * v.y + r[5] * v.z,
        r[6] * v.x + r[7] * v.y + r[8] * v.z,
    )

    fun mulTransposed(r: FloatArray, v: Vec3) = Vec3(
        r[0] * v.x + r[3] * v.y + r[6] * v.z,
        r[1] * v.x + r[4] * v.y + r[7] * v.z,
        r[2] * v.x + r[5] * v.y + r[8] * v.z,
    )

    val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    fun cameraAxis(r: FloatArray, front: Boolean): Vec3 =
        mul(r, if (front) Vec3(0f, 0f, 1f) else Vec3(0f, 0f, -1f))

    fun ray(r: FloatArray, p: ImagePoint, cx: Float, cy: Float, focalPx: Float, front: Boolean): Vec3 {
        val nx = (p.x - cx) / focalPx
        val ny = (p.y - cy) / focalPx
        val device = if (front) Vec3(-nx, -ny, 1f) else Vec3(nx, -ny, -1f)
        return mul(r, device).normalized()
    }

    /** Projects a world direction into the upright image, or null when it is behind the camera. */
    fun project(r: FloatArray, dir: Vec3, cx: Float, cy: Float, focalPx: Float, front: Boolean): ImagePoint? {
        val d = mulTransposed(r, dir)
        return if (front) {
            if (d.z <= 1e-3f) null else ImagePoint(cx - focalPx * d.x / d.z, cy - focalPx * d.y / d.z)
        } else {
            if (d.z >= -1e-3f) null else ImagePoint(cx + focalPx * d.x / -d.z, cy - focalPx * d.y / -d.z)
        }
    }

    /** Compass bearing in degrees, 0 = north, 90 = east. */
    fun azimuth(v: Vec3): Float = ((atan2(v.x, v.y) * RAD) + 360f) % 360f

    fun elevation(v: Vec3): Float = asin(v.z.coerceIn(-1f, 1f)) * RAD

    fun fromAzEl(azimuthDeg: Float, elevationDeg: Float): Vec3 {
        val a = azimuthDeg / RAD
        val e = elevationDeg / RAD
        return Vec3(cos(e) * sin(a), cos(e) * cos(a), sin(e))
    }

    fun angleDeg(a: Vec3, b: Vec3): Float =
        acos((a.normalized() dot b.normalized()).coerceIn(-1f, 1f)) * RAD

    private val compass = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    fun compassPoint(azimuthDeg: Float): String =
        compass[(((azimuthDeg + 22.5f) % 360f + 360f) % 360f / 45f).toInt() % 8]
}
