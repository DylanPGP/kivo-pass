package app.kivo.pass.totp

import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class OtpAlgo(val jca: String) {
    SHA1("HmacSHA1"), SHA256("HmacSHA256"), SHA512("HmacSHA512");

    companion object {
        fun from(s: String?): OtpAlgo? = when (s?.uppercase()?.replace("-", "")) {
            null, "", "SHA1" -> SHA1
            "SHA256" -> SHA256
            "SHA512" -> SHA512
            else -> null
        }
    }
}

/** Parámetros de un TOTP (RFC 6238). El secreto va en Base32 normalizado. */
data class TotpParams(
    val secret: String,
    val algo: OtpAlgo = OtpAlgo.SHA1,
    val digits: Int = 6,
    val period: Int = 30,
)

data class ParsedAccount(val issuer: String, val account: String, val params: TotpParams)

object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun normalize(s: String): String =
        s.uppercase().filter { it != ' ' && it != '-' && it != '=' && it != '\n' && it != '\t' && it != '\r' }

    fun decode(input: String): ByteArray? {
        val s = normalize(input)
        if (s.isEmpty()) return null
        var buffer = 0
        var bits = 0
        val out = ByteArrayOutputStream()
        for (c in s) {
            val v = ALPHABET.indexOf(c)
            if (v < 0) return null
            buffer = (buffer shl 5) or v
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
                buffer = buffer and ((1 shl bits) - 1)
            }
        }
        return out.toByteArray()
    }

    fun encode(data: ByteArray): String {
        val sb = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in data) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                sb.append(ALPHABET[(buffer shr bits) and 31])
            }
            buffer = buffer and ((1 shl bits) - 1)
        }
        if (bits > 0) sb.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return sb.toString()
    }
}

object Totp {
    /** HOTP (RFC 4226) con truncado dinámico. HMAC lo aporta javax.crypto. */
    fun hotp(key: ByteArray, counter: Long, algo: OtpAlgo, digits: Int): String {
        val msg = ByteArray(8) { i -> (counter shr (8 * (7 - i))).toByte() }
        val mac = Mac.getInstance(algo.jca)
        mac.init(SecretKeySpec(key, algo.jca))
        val h = mac.doFinal(msg)
        val off = h[h.size - 1].toInt() and 0x0F
        val bin = ((h[off].toInt() and 0x7F) shl 24) or
            ((h[off + 1].toInt() and 0xFF) shl 16) or
            ((h[off + 2].toInt() and 0xFF) shl 8) or
            (h[off + 3].toInt() and 0xFF)
        var mod = 1L
        repeat(digits) { mod *= 10 }
        return (bin.toLong() % mod).toString().padStart(digits, '0')
    }

    fun code(p: TotpParams, timeMillis: Long): String? {
        val key = Base32.decode(p.secret) ?: return null
        if (key.isEmpty()) return null
        return hotp(key, timeMillis / 1000L / p.period, p.algo, p.digits)
    }

    fun secondsLeft(period: Int, timeMillis: Long): Int = period - ((timeMillis / 1000L) % period).toInt()

    fun progressLeft(period: Int, timeMillis: Long): Float {
        val into = (timeMillis % (period * 1000L)).toFloat()
        return 1f - into / (period * 1000f)
    }

    fun isValid(p: TotpParams): Boolean = Base32.decode(p.secret)?.isNotEmpty() == true

    fun group(code: String): String =
        if (code.length % 2 == 0 && code.length >= 8) code.chunked(code.length / 2).joinToString(" ")
        else if (code.length >= 6) code.substring(0, code.length / 2) + " " + code.substring(code.length / 2)
        else code
}

object OtpAuth {
    /** Acepta otpauth://totp/... y otpauth-migration://offline?data=... (Google Authenticator). */
    fun parse(raw: String): List<ParsedAccount> = try {
        val t = raw.trim()
        when {
            t.startsWith("otpauth://", true) -> listOfNotNull(parseSingle(t))
            t.startsWith("otpauth-migration://", true) -> parseMigration(t)
            else -> emptyList()
        }
    } catch (e: Exception) {
        emptyList()
    }

    /** Campo de texto libre: secreto Base32 suelto o URI otpauth. */
    fun parseInput(text: String): TotpParams? {
        val t = text.trim()
        if (t.isEmpty()) return null
        if (t.startsWith("otpauth://", true)) return parse(t).firstOrNull()?.params
        val p = TotpParams(Base32.normalize(t))
        return if (Totp.isValid(p)) p else null
    }

    private fun dec(s: String) = URLDecoder.decode(s, "UTF-8")

    private fun parseSingle(uri: String): ParsedAccount? {
        val rest = uri.substring("otpauth://".length)
        val type = rest.substringBefore('/').lowercase()
        if (type != "totp") return null
        val afterType = rest.substringAfter('/', "")
        val label = dec(afterType.substringBefore('?'))
        val query = afterType.substringAfter('?', "")
        val q = HashMap<String, String>()
        for (part in query.split('&')) {
            if (part.isEmpty()) continue
            val k = dec(part.substringBefore('=')).lowercase()
            q[k] = dec(part.substringAfter('=', ""))
        }
        val secret = Base32.normalize(q["secret"] ?: return null)
        val algo = OtpAlgo.from(q["algorithm"]) ?: return null
        val digits = (q["digits"]?.toIntOrNull() ?: 6)
        if (digits !in 6..8) return null
        val period = (q["period"]?.toIntOrNull() ?: 30)
        if (period !in 1..300) return null
        var issuer = q["issuer"].orEmpty()
        var account = label.trim()
        if (':' in label) {
            val i = label.substringBefore(':').trim()
            account = label.substringAfter(':').trim()
            if (issuer.isEmpty()) issuer = i
        }
        val params = TotpParams(secret, algo, digits, period)
        if (!Totp.isValid(params)) return null
        return ParsedAccount(issuer, account, params)
    }

    // ---- Google Authenticator: exportación por lotes (protobuf) ----
    private fun parseMigration(uri: String): List<ParsedAccount> {
        val data = dec(uri.substringAfter("data=", "").substringBefore('&')).replace(' ', '+')
        val bytes = try {
            java.util.Base64.getDecoder().decode(data)
        } catch (e: IllegalArgumentException) {
            java.util.Base64.getUrlDecoder().decode(data)
        }
        val r = Reader(bytes)
        val out = ArrayList<ParsedAccount>()
        while (!r.eof()) {
            val tag = r.varint().toInt()
            if ((tag shr 3) == 1 && (tag and 7) == 2) {
                parseOtp(r.bytes())?.let { out.add(it) }
            } else r.skip(tag and 7)
        }
        return out
    }

    private fun parseOtp(b: ByteArray): ParsedAccount? {
        val r = Reader(b)
        var secret = ByteArray(0)
        var name = ""
        var issuer = ""
        var algo = 1
        var digits = 1
        var type = 2
        while (!r.eof()) {
            val tag = r.varint().toInt()
            when (tag shr 3) {
                1 -> secret = r.bytes()
                2 -> name = String(r.bytes(), Charsets.UTF_8)
                3 -> issuer = String(r.bytes(), Charsets.UTF_8)
                4 -> algo = r.varint().toInt()
                5 -> digits = r.varint().toInt()
                6 -> type = r.varint().toInt()
                else -> r.skip(tag and 7)
            }
        }
        if (type == 1 || secret.isEmpty()) return null // HOTP no soportado
        val a = when (algo) {
            0, 1 -> OtpAlgo.SHA1
            2 -> OtpAlgo.SHA256
            3 -> OtpAlgo.SHA512
            else -> return null
        }
        val d = if (digits == 2) 8 else 6
        var account = name
        if (':' in name) {
            if (issuer.isEmpty()) issuer = name.substringBefore(':').trim()
            account = name.substringAfter(':').trim()
        }
        return ParsedAccount(issuer, account, TotpParams(Base32.encode(secret), a, d, 30))
    }

    private class Reader(val b: ByteArray) {
        var p = 0
        fun eof() = p >= b.size
        fun varint(): Long {
            var r = 0L
            var s = 0
            while (true) {
                if (p >= b.size || s > 63) throw IllegalArgumentException("varint")
                val x = b[p++].toInt() and 0xFF
                r = r or ((x and 0x7F).toLong() shl s)
                if ((x and 0x80) == 0) return r
                s += 7
            }
        }

        fun bytes(): ByteArray {
            val n = varint().toInt()
            if (n < 0 || p + n > b.size) throw IllegalArgumentException("len")
            val out = b.copyOfRange(p, p + n)
            p += n
            return out
        }

        fun skip(wire: Int) {
            when (wire) {
                0 -> varint()
                1 -> p += 8
                2 -> bytes()
                5 -> p += 4
                else -> throw IllegalArgumentException("wire")
            }
        }
    }
}
