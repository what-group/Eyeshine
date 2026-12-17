package app.eyeshine.radio.lan

import java.io.ByteArrayOutputStream

/**
 * Just enough DNS to browse mDNS services (RFC 1035 / RFC 6762): PTR queries out,
 * PTR / SRV / TXT / A records in. Queries are sent from an ordinary port, which makes
 * them "legacy unicast" queries: responders answer straight back to that port.
 */
object Dns {
    const val TYPE_A = 1
    const val TYPE_PTR = 12
    const val TYPE_TXT = 16
    const val TYPE_AAAA = 28
    const val TYPE_SRV = 33
    const val CLASS_IN = 1

    const val MDNS_ADDRESS = "224.0.0.251"
    const val MDNS_PORT = 5353
    const val SERVICES_META_QUERY = "_services._dns-sd._udp.local"

    data class Question(val name: String, val type: Int)

    sealed interface Record {
        val name: String
        val ttl: Long
    }

    data class Ptr(override val name: String, override val ttl: Long, val target: String) : Record
    data class Srv(
        override val name: String,
        override val ttl: Long,
        val priority: Int,
        val weight: Int,
        val port: Int,
        val target: String,
    ) : Record

    data class Txt(override val name: String, override val ttl: Long, val entries: Map<String, String>) : Record
    data class A(override val name: String, override val ttl: Long, val address: String) : Record

    data class Message(
        val id: Int,
        val isResponse: Boolean,
        val questions: List<Question>,
        val records: List<Record>,
    )

    fun encodeQuery(id: Int, questions: List<Question>): ByteArray {
        val out = ByteArrayOutputStream()
        out.u16(id)
        out.u16(0) // standard query
        out.u16(questions.size)
        out.u16(0)
        out.u16(0)
        out.u16(0)
        for (q in questions) {
            writeName(out, q.name)
            out.u16(q.type)
            out.u16(CLASS_IN)
        }
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.u16(v: Int) {
        write((v shr 8) and 0xFF)
        write(v and 0xFF)
    }

    private fun writeName(out: ByteArrayOutputStream, name: String) {
        name.trimEnd('.').split('.').filter { it.isNotEmpty() }.forEach { label ->
            val bytes = label.toByteArray(Charsets.UTF_8)
            require(bytes.size in 1..63) { "Bad DNS label: $label" }
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
    }

    /** Parses a DNS message; returns null for anything malformed instead of throwing. */
    fun decode(data: ByteArray, length: Int = data.size): Message? = try {
        Reader(data, length).message()
    } catch (_: IndexOutOfBoundsException) {
        null
    } catch (_: IllegalStateException) {
        null
    }

    private class Reader(private val b: ByteArray, private val len: Int) {
        private var pos = 0

        fun message(): Message {
            val id = u16()
            val flags = u16()
            val qd = u16()
            val an = u16()
            val ns = u16()
            val ar = u16()
            val questions = ArrayList<Question>()
            repeat(qd) {
                val name = name()
                val type = u16()
                u16() // class
                questions += Question(name, type)
            }
            val records = ArrayList<Record>()
            repeat(an + ns + ar) { record()?.let(records::add) }
            return Message(id, flags and 0x8000 != 0, questions, records)
        }

        private fun record(): Record? {
            val name = name()
            val type = u16()
            u16() // class (top bit is the cache-flush flag in mDNS)
            val ttl = u32()
            val rdLength = u16()
            val start = pos
            check(start + rdLength <= len) { "rdata past end" }
            val rec: Record? = when (type) {
                TYPE_PTR -> Ptr(name, ttl, name())
                TYPE_SRV -> Srv(name, ttl, u16(), u16(), u16(), name())
                TYPE_TXT -> Txt(name, ttl, txt(start + rdLength))
                TYPE_A -> if (rdLength == 4) {
                    A(name, ttl, (0 until 4).joinToString(".") { (b[start + it].toInt() and 0xFF).toString() })
                } else {
                    null
                }
                else -> null
            }
            pos = start + rdLength
            return rec
        }

        private fun txt(end: Int): Map<String, String> {
            val map = LinkedHashMap<String, String>()
            while (pos < end) {
                val l = byte()
                check(pos + l <= end) { "txt past end" }
                val s = String(b, pos, l, Charsets.UTF_8)
                pos += l
                if (s.isEmpty()) continue
                val eq = s.indexOf('=')
                if (eq < 0) map[s.lowercase()] = "" else map[s.substring(0, eq).lowercase()] = s.substring(eq + 1)
            }
            return map
        }

        /** Reads a possibly compressed name starting at [pos]. */
        fun name(): String {
            val labels = ArrayList<String>()
            var p = pos
            var jumped = false
            var jumps = 0
            while (true) {
                check(p < len) { "name past end" }
                val l = b[p].toInt() and 0xFF
                when {
                    l == 0 -> {
                        p += 1
                        break
                    }
                    l and 0xC0 == 0xC0 -> {
                        check(p + 1 < len) { "pointer past end" }
                        val target = ((l and 0x3F) shl 8) or (b[p + 1].toInt() and 0xFF)
                        if (!jumped) pos = p + 2
                        jumped = true
                        check(++jumps < 32) { "pointer loop" }
                        check(target < len) { "pointer target past end" }
                        p = target
                    }
                    else -> {
                        check(p + 1 + l <= len) { "label past end" }
                        labels += String(b, p + 1, l, Charsets.UTF_8)
                        p += 1 + l
                    }
                }
            }
            if (!jumped) pos = p
            return labels.joinToString(".")
        }

        private fun byte(): Int {
            check(pos < len) { "byte past end" }
            return b[pos++].toInt() and 0xFF
        }

        private fun u16(): Int = (byte() shl 8) or byte()

        private fun u32(): Long = (u16().toLong() shl 16) or u16().toLong()
    }
}
