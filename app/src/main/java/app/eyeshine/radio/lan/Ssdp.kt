package app.eyeshine.radio.lan

/**
 * UPnP / SSDP discovery. Many cheap cameras answer M-SEARCH with a SERVER header that
 * names them. Eyeshine reads the reply headers only and never fetches LOCATION.
 */
object Ssdp {
    const val ADDRESS = "239.255.255.250"
    const val PORT = 1900

    fun search(): String =
        "M-SEARCH * HTTP/1.1\r\n" +
            "HOST: 239.255.255.250:1900\r\n" +
            "MAN: \"ssdp:discover\"\r\n" +
            "MX: 2\r\n" +
            "ST: ssdp:all\r\n" +
            "USER-AGENT: Android UPnP/1.1 Eyeshine/0.1\r\n\r\n"

    data class Response(val headers: Map<String, String>) {
        val server: String? get() = headers["server"]
        val st: String? get() = headers["st"] ?: headers["nt"]
        val usn: String? get() = headers["usn"]

        val uuid: String?
            get() = usn?.let { Regex("uuid:([0-9A-Za-z-]+)").find(it)?.groupValues?.get(1) }

        fun summary(): String = listOfNotNull(server, st, usn).joinToString(" ")
    }

    fun parse(text: String): Response? {
        val lines = text.split("\r\n", "\n")
        val first = lines.firstOrNull()?.trim() ?: return null
        if (!first.startsWith("HTTP/1.1 200", ignoreCase = true) && !first.startsWith("NOTIFY", ignoreCase = true)) {
            return null
        }
        val headers = LinkedHashMap<String, String>()
        for (line in lines.drop(1)) {
            val i = line.indexOf(':')
            if (i <= 0) continue
            headers[line.substring(0, i).trim().lowercase()] = line.substring(i + 1).trim()
        }
        return Response(headers)
    }
}
