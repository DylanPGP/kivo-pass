package app.kivo.pass.data

import app.kivo.pass.totp.OtpAlgo
import app.kivo.pass.totp.TotpParams
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

object Hosts {
    fun host(url: String): String? {
        val t = url.trim()
        if (t.isEmpty()) return null
        val withScheme = if ("://" in t) t else "https://$t"
        val h = runCatching { java.net.URI(withScheme).host }.getOrNull() ?: return null
        return h.removePrefix("www.").ifBlank { null }
    }

    fun webUrl(url: String): String? {
        val t = url.trim()
        if (t.isEmpty()) return null
        return if ("://" in t) t else "https://$t"
    }
}

private fun JSONObject.s(k: String): String = optString(k, "")

private fun TotpParams.toJson() = JSONObject().put("s", secret).put("a", algo.name).put("d", digits).put("p", period)
private fun JSONObject.toTotp() = TotpParams(
    s("s"), OtpAlgo.from(s("a")) ?: OtpAlgo.SHA1, optInt("d", 6), optInt("p", 30)
)

data class PasswordItem(
    val id: String = newId(),
    val name: String = "",
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val notes: String = "",
    val totp: TotpParams? = null,
    val favorite: Boolean = false,
    val created: Long = System.currentTimeMillis(),
    val updated: Long = System.currentTimeMillis(),
) {
    val title: String get() = name.ifBlank { Hosts.host(url) ?: username.ifBlank { "—" } }

    fun toJson() = JSONObject().put("id", id).put("name", name).put("url", url).put("user", username)
        .put("pass", password).put("notes", notes).put("fav", favorite).put("c", created).put("u", updated)
        .also { j -> totp?.let { j.put("totp", it.toJson()) } }

    companion object {
        fun from(j: JSONObject) = PasswordItem(
            j.s("id").ifBlank { newId() }, j.s("name"), j.s("url"), j.s("user"), j.s("pass"), j.s("notes"),
            j.optJSONObject("totp")?.toTotp(), j.optBoolean("fav"), j.optLong("c"), j.optLong("u")
        )
    }
}

data class TotpAccount(
    val id: String = newId(),
    val issuer: String = "",
    val account: String = "",
    val params: TotpParams,
    val favorite: Boolean = false,
    val created: Long = System.currentTimeMillis(),
) {
    val title: String get() = issuer.ifBlank { account.ifBlank { "—" } }

    fun toJson() = JSONObject().put("id", id).put("issuer", issuer).put("account", account)
        .put("totp", params.toJson()).put("fav", favorite).put("c", created)

    companion object {
        fun from(j: JSONObject): TotpAccount? {
            val t = j.optJSONObject("totp")?.toTotp() ?: return null
            return TotpAccount(j.s("id").ifBlank { newId() }, j.s("issuer"), j.s("account"), t, j.optBoolean("fav"), j.optLong("c"))
        }
    }
}

data class CardItem(
    val id: String = newId(),
    val alias: String = "",
    val holder: String = "",
    val number: String = "",
    val expiry: String = "",
    val cvv: String = "",
    val pin: String = "",
    val notes: String = "",
    val theme: Int = 0,
    val favorite: Boolean = false,
    val created: Long = System.currentTimeMillis(),
) {
    fun toJson() = JSONObject().put("id", id).put("alias", alias).put("holder", holder).put("number", number)
        .put("exp", expiry).put("cvv", cvv).put("pin", pin).put("notes", notes).put("theme", theme)
        .put("fav", favorite).put("c", created)

    companion object {
        fun from(j: JSONObject) = CardItem(
            j.s("id").ifBlank { newId() }, j.s("alias"), j.s("holder"), j.s("number"), j.s("exp"), j.s("cvv"),
            j.s("pin"), j.s("notes"), j.optInt("theme"), j.optBoolean("fav"), j.optLong("c")
        )
    }
}

data class SeedItem(
    val id: String = newId(),
    val label: String = "",
    val phrase: String = "",
    val passphrase: String = "",
    val notes: String = "",
    val favorite: Boolean = false,
    val created: Long = System.currentTimeMillis(),
) {
    val words: List<String> get() = phrase.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    fun toJson() = JSONObject().put("id", id).put("label", label).put("phrase", phrase)
        .put("pp", passphrase).put("notes", notes).put("fav", favorite).put("c", created)

    companion object {
        fun from(j: JSONObject) = SeedItem(
            j.s("id").ifBlank { newId() }, j.s("label"), j.s("phrase"), j.s("pp"), j.s("notes"),
            j.optBoolean("fav"), j.optLong("c")
        )
    }
}

data class VaultData(
    val passwords: List<PasswordItem> = emptyList(),
    val totps: List<TotpAccount> = emptyList(),
    val cards: List<CardItem> = emptyList(),
    val seeds: List<SeedItem> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject().put("v", 1)
        .put("passwords", JSONArray().also { a -> passwords.forEach { a.put(it.toJson()) } })
        .put("totps", JSONArray().also { a -> totps.forEach { a.put(it.toJson()) } })
        .put("cards", JSONArray().also { a -> cards.forEach { a.put(it.toJson()) } })
        .put("seeds", JSONArray().also { a -> seeds.forEach { a.put(it.toJson()) } })

    companion object {
        private fun <T> JSONArray?.map(f: (JSONObject) -> T?): List<T> {
            if (this == null) return emptyList()
            val out = ArrayList<T>()
            for (i in 0 until length()) optJSONObject(i)?.let { o -> f(o)?.let { out.add(it) } }
            return out
        }

        fun from(j: JSONObject) = VaultData(
            j.optJSONArray("passwords").map { PasswordItem.from(it) },
            j.optJSONArray("totps").map { TotpAccount.from(it) },
            j.optJSONArray("cards").map { CardItem.from(it) },
            j.optJSONArray("seeds").map { SeedItem.from(it) },
        )
    }
}
