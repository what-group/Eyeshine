package app.eyeshine.explain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class GuardrailTest {
    @Test
    fun `reassuring answers are rejected`() {
        listOf(
            "This room is safe.",
            "You can safely ignore it.",
            "All clear! Nothing to see here.",
            "The scan is clear.",
            "There are no cameras in this room.",
            "No hidden cameras were detected.",
            "It is not a camera, just a router.",
            "Nothing was found, so relax.",
            "There's no need to worry.",
            "Your room is secure.",
            "You're fine.",
            "There are no trackers on you.",
            "No hidden microphones were found.",
            "It isn’t a tracker, just headphones.",
            "यह कमरा सुरक्षित है।",
            "यहाँ कोई कैमरा नहीं है।",
            "चिंता की कोई बात नहीं।",
        ).forEach { assertFalse("should block: $it", Guardrail.allows(it)) }
    }

    @Test
    fun `useful explanations pass`() {
        listOf(
            "This hotspot is named like a cheap camera and its signal is strong, so it is probably close. Check the charger and the clock.",
            "A device disappeared when you unplugged the charger. Look closer at it.",
        ).forEach { assertTrue("should allow: $it", Guardrail.allows(it)) }
    }

    @Test
    fun `clean strips markdown and keeps three sentences`() {
        val out = Guardrail.clean("**Look closer.** One. Two. Three. Four.")
        assertTrue(out.startsWith("Look closer."))
        assertFalse(out.contains("*"))
        assertFalse(out.contains("Three"))
    }

    /**
     * The fixed sentences are the fallback when the model's answer is rejected, so they
     * must pass the same rule. Unit tests run from the module directory.
     */
    @Test
    fun `every fixed explanation passes the guardrail in every language`() {
        val res = File("src/main/res")
        val files = res.listFiles { f -> f.isDirectory && f.name.startsWith("values") }.orEmpty()
            .map { File(it, "strings.xml") }.filter { it.exists() }
        assertTrue(files.isNotEmpty())
        val rx = Regex("<string name=\"(ex_[a-z_]+|r_[a-z_]+|f_title_[a-z_]+|summary_none)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        var checked = 0
        files.forEach { f ->
            rx.findAll(f.readText()).forEach { m ->
                checked++
                assertTrue("${f.parentFile?.name}/${m.groupValues[1]} breaks the guardrail: ${m.groupValues[2]}", Guardrail.allows(m.groupValues[2]))
            }
        }
        assertTrue(checked >= 30)
    }

    @Test
    fun `hidden thinking is removed before the answer is shown`() {
        val out = Guardrail.clean("<think>The user wants a short answer.</think>Look closely at the charger. Check it for a small hole.")
        assertEquals("Look closely at the charger. Check it for a small hole.", out)
    }
}
