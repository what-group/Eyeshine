package app.eyeshine.radio

import android.content.res.AssetManager

enum class VendorKind { CAMERA, MAKER, MODULE }

data class OuiVendor(val label: String, val kind: VendorKind)

/**
 * Camera-maker MAC prefixes (24-bit OUIs) from the IEEE registry, bundled as
 * assets/camera_oui.tsv. Only the first three octets are compared.
 */
class OuiDatabase(private val prefixes: Map<String, OuiVendor>) {

    val size: Int get() = prefixes.size

    /**
     * @param allowDerived also try the address with the "locally administered" bit
     * cleared. Some devices derive their hotspot address from their real one by setting
     * that bit, so this catches more camera hotspots at a tiny false-match cost.
     */
    fun lookup(mac: String?, allowDerived: Boolean = false): OuiVendor? {
        val norm = normalize(mac) ?: return null
        val first = norm.substring(0, 2).toInt(16)
        if (first and 0x02 == 0) return prefixes[norm.substring(0, 8)]
        if (!allowDerived) return null
        val cleared = "%02X".format(first and 0x02.inv()) + norm.substring(2, 8)
        return prefixes[cleared]
    }

    companion object {
        private val macRegex = Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){2}")

        fun normalize(mac: String?): String? {
            if (mac == null) return null
            val n = mac.trim().uppercase().replace('-', ':')
            return if (macRegex.containsMatchIn(n)) n else null
        }

        fun parse(lines: Sequence<String>): OuiDatabase {
            val map = HashMap<String, OuiVendor>()
            lines.forEach { line ->
                if (line.isBlank() || line.startsWith("#")) return@forEach
                val cols = line.split('\t')
                if (cols.size < 3) return@forEach
                val prefix = normalize(cols[0]) ?: return@forEach
                map[prefix.substring(0, 8)] = OuiVendor(cols[1].trim(), kindOf(cols[2].trim()))
            }
            return OuiDatabase(map)
        }

        private fun kindOf(s: String) = when (s) {
            "camera" -> VendorKind.CAMERA
            "module" -> VendorKind.MODULE
            else -> VendorKind.MAKER
        }

        fun load(assets: AssetManager): OuiDatabase =
            assets.open("camera_oui.tsv").bufferedReader().useLines { parse(it) }
    }
}
