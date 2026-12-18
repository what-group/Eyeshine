package app.eyeshine.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    private val release = Json.parseToJsonElement(
        """
        {"tag_name": "v0.3.0", "assets": [
          {"name": "SHA256SUMS", "size": 92, "browser_download_url": "https://example.test/SHA256SUMS"},
          {"name": "eyeshine-v0.3.0-arm64.apk", "size": 57920488, "digest": "sha256:e470a501",
           "browser_download_url": "https://example.test/eyeshine-v0.3.0-arm64.apk"}
        ]}
        """,
    ).jsonObject

    @Test
    fun `newer versions are compared part by part`() {
        assertTrue(Updater.newer("0.3.0", "0.2.0"))
        assertTrue(Updater.newer("v0.10.0", "0.9.9"))
        assertFalse(Updater.newer("0.2.0", "0.2.0"))
        assertFalse(Updater.newer("0.1.9", "0.2.0"))
    }

    @Test
    fun `the arm64 apk is picked from the latest release`() {
        val r = Updater.parse(release, "arm64-v8a")!!
        assertEquals("0.3.0", r.version)
        assertEquals(57920488L, r.bytes)
        assertEquals("e470a501", r.sha256)
        assertEquals("https://example.test/eyeshine-v0.3.0-arm64.apk", r.url)
    }

    @Test
    fun `phones without an arm64 build get no update`() {
        assertNull(Updater.parse(release, "armeabi-v7a"))
    }
}
