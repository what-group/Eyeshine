package app.eyeshine.explain

import app.eyeshine.capability.DeviceCapabilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which model a phone is offered for download, from the memory Android reports for it. */
class ModelCatalogTest {
    @Test
    fun `a 4 GB phone is offered no model`() {
        assertNull(offered(GALAXY_A14_5G))
        // No 4 GB phone reports more than all of its 4 GB.
        assertNull(offered(4 * GIB))
    }

    @Test
    fun `a 6 GB phone is offered the small model`() {
        // Even one that keeps 1 GB for itself (the Galaxy A14 5G keeps 0.6 GB).
        assertEquals(ModelCatalog.small, offered(6 * GIB - GIB))
    }

    @Test
    fun `an 8 GB phone is offered the large model`() {
        assertEquals(ModelCatalog.large, offered(8 * GIB - GIB))
    }

    @Test
    fun `a 32-bit phone is offered no model`() {
        assertNull(offered(8 * GIB, is64Bit = false))
    }

    private fun offered(ramBytes: Long, is64Bit: Boolean = true): ModelOption? {
        val phone = phone(ramBytes, is64Bit)
        return if (phone.languageModelCapable) ModelCatalog.pick(phone) else null
    }

    /** A phone that has everything but the memory being tested. */
    private fun phone(ramBytes: Long, is64Bit: Boolean) = DeviceCapabilities(
        sdk = 34, release = "14", model = "Test phone",
        wifi = true, ble = true, rearCamera = true, frontCamera = true, torch = true,
        lightSensor = true, accelerometer = true, gyroscope = true, rotationVector = true,
        gameRotationVector = true, magnetometer = true, hardwareLevel = "FULL", manualSensor = true,
        noiseReductionOff = true, teleRatio = null, mainEquivalentMm = null, lensEquivalentsMm = emptyMap(),
        photoMegapixels = 12f, vibrator = true, amplitudeControl = true,
        totalRamBytes = ramBytes, supports64BitModelRuntime = is64Bit,
        socManufacturer = null, socModel = null, mediaPerformanceClass = 0,
    )

    private companion object {
        const val GIB = 1L shl 30

        /**
         * MemTotal 3,549,956 kB, as Android reports it. With the model loaded, Android closed
         * the app here for memory while it was on screen (20 December 2026).
         */
        const val GALAXY_A14_5G = 3_549_956L * 1024
    }
}
