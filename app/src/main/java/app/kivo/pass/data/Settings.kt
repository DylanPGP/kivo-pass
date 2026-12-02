package app.kivo.pass.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Textos es/en sin recursos XML: leer I18n.lang desde un composable lo recompone al cambiar. */
object I18n {
    var lang by mutableStateOf("es")
    fun t(es: String, en: String): String = if (lang == "en") en else es
}

fun tr(es: String, en: String): String = I18n.t(es, en)

class AppSettings(ctx: Context) {
    private val p = ctx.getSharedPreferences("kivo_settings", Context.MODE_PRIVATE)

    var lang by mutableStateOf(p.getString("lang", if (Locale.getDefault().language == "en") "en" else "es") ?: "es")
        private set
    var autoLockSec by mutableStateOf(p.getInt("autolock", 30))
        private set
    var secureScreen by mutableStateOf(p.getBoolean("secure", true))
        private set
    var clipClearSec by mutableStateOf(p.getInt("clip", 30))
        private set
    var siteIcons by mutableStateOf(p.getBoolean("icons", false))
        private set
    var hintSeen by mutableStateOf(p.getBoolean("hint", false))
        private set

    init { I18n.lang = lang }

    fun changeLang(v: String) { lang = v; I18n.lang = v; p.edit().putString("lang", v).apply() }
    fun setAutoLock(v: Int) { autoLockSec = v; p.edit().putInt("autolock", v).apply() }
    fun changeSecureScreen(v: Boolean) { secureScreen = v; p.edit().putBoolean("secure", v).apply() }
    fun setClipClear(v: Int) { clipClearSec = v; p.edit().putInt("clip", v).apply() }
    fun changeSiteIcons(v: Boolean) { siteIcons = v; p.edit().putBoolean("icons", v).apply() }
    fun setHintSeen() { hintSeen = true; p.edit().putBoolean("hint", true).apply() }
    fun clear() { p.edit().clear().apply() }
}
