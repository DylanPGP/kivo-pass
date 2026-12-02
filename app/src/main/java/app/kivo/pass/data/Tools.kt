package app.kivo.pass.data

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PasswordTools {
    private val rng = SecureRandom()
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+[]{};:,.?"

    fun generate(length: Int, symbols: Boolean, digits: Boolean = true): String {
        val pools = ArrayList<String>()
        pools.add(LOWER); pools.add(UPPER)
        if (digits) pools.add(DIGITS)
        if (symbols) pools.add(SYMBOLS)
        val all = pools.joinToString("")
        val chars = ArrayList<Char>()
        for (p in pools) chars.add(p[rng.nextInt(p.length)]) // al menos uno de cada tipo
        while (chars.size < length) chars.add(all[rng.nextInt(all.length)])
        for (i in chars.size - 1 downTo 1) { // Fisher-Yates
            val j = rng.nextInt(i + 1)
            val t = chars[i]; chars[i] = chars[j]; chars[j] = t
        }
        return chars.take(length).joinToString("")
    }

    private val common = setOf("password", "123456", "12345678", "qwerty", "abc123", "111111", "123456789", "contraseña", "iloveyou")

    /** 0 (muy débil) a 4 (fuerte). Estimación local y simple. */
    fun strength(p: String): Int {
        if (p.isEmpty() || p.lowercase() in common) return 0
        var classes = 0
        if (p.any { it.isLowerCase() }) classes++
        if (p.any { it.isUpperCase() }) classes++
        if (p.any { it.isDigit() }) classes++
        if (p.any { !it.isLetterOrDigit() }) classes++
        var s = 0
        if (p.length >= 8) s++
        if (p.length >= 12) s++
        if (classes >= 3) s++
        if (p.length >= 16 && classes >= 2) s++
        if (p.toSet().size < p.length / 2) s = maxOf(0, s - 1)
        return s.coerceIn(0, 4)
    }
}

object CardTools {
    fun digits(number: String): String = number.filter { it.isDigit() }

    fun brand(number: String): String {
        val d = number.filter { it.isDigit() }
        return when {
            d.startsWith("4") -> "VISA"
            d.length >= 2 && (d.substring(0, 2).toIntOrNull() ?: 0) in 51..55 -> "MASTERCARD"
            d.length >= 4 && (d.substring(0, 4).toIntOrNull() ?: 0) in 2221..2720 -> "MASTERCARD"
            d.startsWith("34") || d.startsWith("37") -> "AMEX"
            d.startsWith("6") -> "DISCOVER"
            else -> ""
        }
    }

    fun luhn(number: String): Boolean {
        val d = number.filter { it.isDigit() }
        if (d.length < 12) return false
        var sum = 0
        var alt = false
        for (i in d.length - 1 downTo 0) {
            var n = d[i] - '0'
            if (alt) { n *= 2; if (n > 9) n -= 9 }
            sum += n
            alt = !alt
        }
        return sum % 10 == 0
    }

    fun group(number: String): String {
        val d = number.filter { it.isDigit() }
        return if (d.length == 15) listOf(d.take(4), d.drop(4).take(6), d.drop(10)).filter { it.isNotEmpty() }.joinToString(" ")
        else d.chunked(4).joinToString(" ")
    }

    fun masked(number: String): String {
        val d = number.filter { it.isDigit() }
        if (d.isEmpty()) return "•••• •••• •••• ••••"
        val hidden = "•".repeat(maxOf(0, d.length - 4)) + d.takeLast(4)
        return if (d.length == 15) listOf(hidden.take(4), hidden.drop(4).take(6), hidden.drop(10)).joinToString(" ")
        else hidden.chunked(4).joinToString(" ")
    }
}

object Clip {
    private val handler = Handler(Looper.getMainLooper())
    private var lastText: String? = null
    private var pending: Runnable? = null

    fun copy(ctx: Context, label: String, text: String, clearAfterSec: Int) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        val extras = PersistableBundle()
        if (Build.VERSION.SDK_INT >= 33) extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        else extras.putBoolean("android.content.extra.IS_SENSITIVE", true)
        clip.description.extras = extras
        cm.setPrimaryClip(clip)
        lastText = text
        pending?.let { handler.removeCallbacks(it) }
        if (clearAfterSec > 0) {
            val r = Runnable { clearIfOurs(ctx) }
            pending = r
            handler.postDelayed(r, clearAfterSec * 1000L)
        }
    }

    /** Borra el portapapeles solo si todavía contiene lo que copió Kivo. */
    fun clearIfOurs(ctx: Context) {
        val mine = lastText ?: return
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val cur = cm.primaryClip?.getItemAt(0)?.text?.toString()
            if (cur == mine) {
                if (Build.VERSION.SDK_INT >= 28) cm.clearPrimaryClip() else cm.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        } catch (_: Exception) {
        }
        lastText = null
    }
}

object Audit {
    data class Report(
        val reused: List<List<PasswordItem>>,
        val weak: List<PasswordItem>,
        val noTotp: List<PasswordItem>,
        val old: List<PasswordItem>,
    ) {
        fun issues() = reused.sumOf { it.size } + weak.size + old.size
    }

    fun run(items: List<PasswordItem>): Report {
        val withPass = items.filter { it.password.isNotEmpty() }
        val reused = withPass.groupBy { it.password }.values.filter { it.size > 1 }
        val weak = withPass.filter { PasswordTools.strength(it.password) <= 1 }
        val noTotp = items.filter { it.totp == null && Hosts.host(it.url) != null }
        val yearAgo = System.currentTimeMillis() - 365L * 24 * 3600 * 1000
        val old = withPass.filter { it.updated in 1 until yearAgo }
        return Report(reused, weak, noTotp, old)
    }
}

fun formatDateTime(ms: Long): String =
    if (ms <= 0L) "—" else SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(ms))
