
package app.kivo.pass

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.kivo.pass.crypto.AccessManager
import app.kivo.pass.crypto.AccessManager.Mode
import app.kivo.pass.crypto.Crypto
import app.kivo.pass.data.AppSettings
import app.kivo.pass.data.Backup
import app.kivo.pass.data.CardItem
import app.kivo.pass.data.Clip
import app.kivo.pass.data.PasswordItem
import app.kivo.pass.data.SeedItem
import app.kivo.pass.data.TotpAccount
import app.kivo.pass.data.VaultData
import app.kivo.pass.data.VaultStore
import app.kivo.pass.data.tr
import app.kivo.pass.totp.OtpAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.crypto.Cipher

sealed interface Screen {
    data object Welcome : Screen
    data class AccessSelect(val changing: Boolean) : Screen
    data class SetSecret(val mode: Mode, val changing: Boolean) : Screen
    data object Unlock : Screen
    data object Home : Screen
    data class PasswordDetail(val id: String) : Screen
    data class PasswordForm(val id: String?) : Screen
    data class TotpForm(val id: String?, val draft: TotpAccount?) : Screen
    data class CardDetail(val id: String) : Screen
    data class CardForm(val id: String?) : Screen
    data class SeedDetail(val id: String) : Screen
    data class SeedForm(val id: String?) : Screen
    data object Settings : Screen
    data object Audit : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val settings = AppSettings(app)
    val access = AccessManager(app)
    private val store = VaultStore(app)
    private val ctx get() = getApplication<Application>()

    val stack = mutableStateListOf<Screen>(Screen.Welcome)

    var configured by mutableStateOf(access.isConfigured())
        private set

    var unlocked by mutableStateOf(false)
        private set

    var data by mutableStateOf(VaultData())
        private set

    var busy by mutableStateOf(false)
        private set

    var toast by mutableStateOf<String?>(null)
    var unlockError by mutableStateOf<String?>(null)

    // Estado de Home
    var tab by mutableIntStateOf(0)
    var query by mutableStateOf("")
    var favOnly by mutableStateOf(false)

    /** Evita bloquear al volver de pantallas del sistema. */
    var suppressLock = false

    private var vaultKey: ByteArray? = null
    private var pendingAudit = false

    // ---------- Navegación ----------

    fun push(s: Screen) {
        stack.add(s)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    private fun resetTo(vararg s: Screen) {
        stack.clear()
        stack.addAll(s)
    }

    private fun popToSettings() {
        while (stack.size > 1 && stack.last() !is Screen.Settings) {
            stack.removeAt(stack.lastIndex)
        }
    }

    // ---------- Acceso ----------

    fun startLogin(audit: Boolean, activity: FragmentActivity) {
        pendingAudit = audit

        if (!configured) {
            push(Screen.AccessSelect(false))
            return
        }

        when (access.mode()) {
            Mode.QUICK -> runCatching { access.unlockQuick() }
                .onSuccess { finishUnlock(it) }
                .onFailure {
                    toast = tr(
                        "No se pudo abrir la bóveda",
                        "Could not open the vault"
                    )
                }

            Mode.BIOMETRIC -> biometricUnlock(activity)

            Mode.PATTERN, Mode.PASSWORD -> {
                unlockError = null
                push(Screen.Unlock)
            }

            null -> {
                toast = tr(
                    "Configuración de acceso dañada",
                    "Access configuration is damaged"
                )
            }
        }
    }

    private fun biometricUnlock(activity: FragmentActivity) {
        val cipher = try {
            access.biometricDecryptCipher()
        } catch (e: Exception) {
            toast = tr(
                "La biometría cambió y la clave quedó invalidada. Restaura una copia de seguridad.",
                "Biometrics changed and the key was invalidated. Restore a backup."
            )
            return
        }

        BiometricHelper.authenticate(
            activity,
            tr("Desbloquear Kivo", "Unlock Kivo"),
            tr("Confirma que eres tú", "Confirm it's you"),
            cipher,
            onSuccess = { c ->
                runCatching { access.finishBiometric(c) }
                    .onSuccess { finishUnlock(it) }
                    .onFailure {
                        toast = tr(
                            "No se pudo abrir la bóveda",
                            "Could not open the vault"
                        )
                    }
            },
            onError = { toast = it }
        )
    }

    fun unlockSecret(secret: ByteArray) {
        if (busy) return

        busy = true
        unlockError = null

        viewModelScope.launch {
            val r = withContext(Dispatchers.Default) {
                runCatching { access.unlockSecret(secret) }
            }

            secret.fill(0)
            busy = false

            r.onSuccess {
                finishUnlock(it)
            }.onFailure { e ->
                unlockError = when (e) {
                    is AccessManager.WrongSecret ->
                        tr("Incorrecto, inténtalo de nuevo", "Incorrect, try again")

                    is AccessManager.LockedOut ->
                        tr(
                            "Demasiados intentos. Espera ${(e.remainingMs / 1000) + 1} s",
                            "Too many attempts. Wait ${(e.remainingMs / 1000) + 1} s"
                        )

                    else ->
                        tr("No se pudo abrir la bóveda", "Could not open the vault")
                }
            }
        }
    }

    private fun finishUnlock(key: ByteArray) {
        val loaded = runCatching { store.load(key) }.getOrNull()

        if (loaded == null) {
            key.fill(0)
            toast = tr(
                "No se pudo leer la bóveda",
                "Could not read the vault"
            )
            return
        }

        vaultKey = key
        data = loaded
        unlocked = true
        tab = 0
        query = ""
        favOnly = false

        if (pendingAudit) {
            resetTo(Screen.Home, Screen.Audit)
        } else {
            resetTo(Screen.Home)
        }

        pendingAudit = false
    }

    fun createVault(mode: Mode, secret: ByteArray?) {
        if (busy) return

        busy = true

        viewModelScope.launch {
            val key = Crypto.random(32)

            val r = withContext(Dispatchers.Default) {
                runCatching {
                    if (mode == Mode.QUICK) {
                        access.setupQuick(key)
                    } else {
                        access.setupSecret(mode, secret!!, key)
                    }

                    store.save(key, VaultData())
                }
            }

            secret?.fill(0)
            busy = false

            r.onSuccess {
                openNew(key)
            }.onFailure {
                key.fill(0)
                access.reset()
                toast = tr(
                    "No se pudo crear la bóveda",
                    "Could not create the vault"
                )
            }
        }
    }

    fun createVaultBiometric(cipher: Cipher) {
        val key = Crypto.random(32)

        runCatching {
            access.setupBiometric(key, cipher)
            store.save(key, VaultData())
        }.onSuccess {
            openNew(key)
        }.onFailure {
            key.fill(0)
            access.reset()
            toast = tr(
                "No se pudo crear la bóveda",
                "Could not create the vault"
            )
        }
    }

    private fun openNew(key: ByteArray) {
        configured = true
        vaultKey = key
        data = VaultData()
        unlocked = true
        tab = 0
        query = ""
        favOnly = false

        if (pendingAudit) {
            resetTo(Screen.Home, Screen.Audit)
        } else {
            resetTo(Screen.Home)
        }

        pendingAudit = false
    }

    fun lock() {
        if (!unlocked) return

        vaultKey?.fill(0)
        vaultKey = null
        data = VaultData()
        unlocked = false

        Clip.clearIfOurs(ctx)
        query = ""
        unlockError = null

        resetTo(Screen.Welcome)
    }

    fun changeAccess(mode: Mode, secret: ByteArray?, cipher: Cipher?) {
        val key = vaultKey ?: return
        if (busy) return

        busy = true

        viewModelScope.launch {
            val r = withContext(Dispatchers.Default) {
                runCatching {
                    when (mode) {
                        Mode.QUICK -> access.setupQuick(key)
                        Mode.BIOMETRIC -> access.setupBiometric(key, cipher!!)
                        else -> access.setupSecret(mode, secret!!, key)
                    }
                }
            }

            secret?.fill(0)
            busy = false

            r.onSuccess {
                toast = tr(
                    "Método de acceso actualizado",
                    "Access method updated"
                )
                popToSettings()
            }.onFailure {
                toast = tr(
                    "No se pudo cambiar el método",
                    "Could not change the method"
                )
            }
        }
    }

    fun wipeAll() {
        vaultKey?.fill(0)
        vaultKey = null

        access.reset()
        store.delete()

        data = VaultData()
        unlocked = false
        configured = false

        resetTo(Screen.Welcome)
    }

    // ---------- Persistencia ----------

    private fun commit(new: VaultData) {
        val k = vaultKey ?: return

        try {
            store.save(k, new)
            data = new
        } catch (e: Exception) {
            toast = tr("No se pudo guardar", "Could not save")
        }
    }

    private fun <T> List<T>.upsert(
        item: T,
        id: (T) -> String
    ): List<T> {
        val i = indexOfFirst { id(it) == id(item) }

        return if (i >= 0) {
            toMutableList().also { it[i] = item }
        } else {
            this + item
        }
    }

    fun savePassword(p: PasswordItem) =
        commit(
            data.copy(
                passwords = data.passwords.upsert(
                    p.copy(updated = System.currentTimeMillis())
                ) { it.id }
            )
        )

    fun deletePassword(id: String) =
        commit(data.copy(passwords = data.passwords.filterNot { it.id == id }))

    fun togglePasswordFav(id: String) =
        commit(
            data.copy(
                passwords = data.passwords.map {
                    if (it.id == id) it.copy(favorite = !it.favorite) else it
                }
            )
        )

    fun saveTotp(t: TotpAccount) =
        commit(data.copy(totps = data.totps.upsert(t) { it.id }))

    fun deleteTotp(id: String) =
        commit(data.copy(totps = data.totps.filterNot { it.id == id }))

    fun toggleTotpFav(id: String) =
        commit(
            data.copy(
                totps = data.totps.map {
                    if (it.id == id) it.copy(favorite = !it.favorite) else it
                }
            )
        )

    fun moveTotp(id: String, delta: Int) {
        val l = data.totps.toMutableList()
        val i = l.indexOfFirst { it.id == id }
        val j = i + delta

        if (i < 0 || j < 0 || j >= l.size) return

        val t = l[i]
        l[i] = l[j]
        l[j] = t

        commit(data.copy(totps = l))
    }

    fun saveCard(c: CardItem) =
        commit(data.copy(cards = data.cards.upsert(c) { it.id }))

    fun deleteCard(id: String) =
        commit(data.copy(cards = data.cards.filterNot { it.id == id }))

    fun toggleCardFav(id: String) =
        commit(
            data.copy(
                cards = data.cards.map {
                    if (it.id == id) it.copy(favorite = !it.favorite) else it
                }
            )
        )

    fun saveSeed(s: SeedItem) =
        commit(data.copy(seeds = data.seeds.upsert(s) { it.id }))

    fun deleteSeed(id: String) =
        commit(data.copy(seeds = data.seeds.filterNot { it.id == id }))

    fun toggleSeedFav(id: String) =
        commit(
            data.copy(
                seeds = data.seeds.map {
                    if (it.id == id) it.copy(favorite = !it.favorite) else it
                }
            )
        )

    // ---------- QR ----------

    /** Devuelve true si el texto era un TOTP válido (y ya se gestionó). */
    fun handleScan(raw: String): Boolean {
        val parsed = OtpAuth.parse(raw)

        if (parsed.isEmpty()) {
            toast = tr(
                "Este código QR no es un TOTP válido",
                "This QR code is not a valid TOTP"
            )
            return false
        }

        if (parsed.size == 1) {
            val p = parsed[0]

            push(
                Screen.TotpForm(
                    null,
                    TotpAccount(
                        issuer = p.issuer,
                        account = p.account,
                        params = p.params
                    )
                )
            )
        } else {
            val known = data.totps.map { it.params.secret }.toSet()

            val fresh = parsed
                .filter { it.params.secret !in known }
                .map {
                    TotpAccount(
                        issuer = it.issuer,
                        account = it.account,
                        params = it.params
                    )
                }

            commit(data.copy(totps = data.totps + fresh))

            toast = tr(
                "${fresh.size} cuentas importadas",
                "${fresh.size} accounts imported"
            )
        }

        return true
    }

    // ---------- Copia de seguridad ----------

    fun exportBackup(uri: Uri, password: String) {
        if (busy) return

        busy = true
        val snapshot = data

        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
<<<<<<< HEAD
                runCatching {
                    val pw = password.toCharArray()
                    val bytes = try { Backup.export(snapshot, pw) } finally { pw.fill('\u0000') }
                    ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
                }.isSuccess
=======
                val pw = password.toCharArray()
                var bytes: ByteArray? = null

                try {
                    bytes = Backup.export(snapshot, pw)

                    ctx.contentResolver.openOutputStream(uri, "wt")!!.use {
                        it.write(bytes)
                    }

                    true
                } catch (e: Exception) {
                    false
                } finally {
                    pw.fill('\u0000')
                    bytes?.fill(0)
                }
>>>>>>> 17aceb8ff729f8913a3224ecab71636e7e9fa8c7
            }

            busy = false

            toast = if (ok) {
                tr("Copia guardada", "Backup saved")
            } else {
                tr(
                    "No se pudo guardar la copia",
                    "Could not save the backup"
                )
            }
        }
    }

    fun importBackup(uri: Uri, password: String) {
        if (busy) return

        busy = true

        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
<<<<<<< HEAD
                runCatching {
                    val bytes = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                    val pw = password.toCharArray()
                    try { Backup.import(bytes, pw) } finally { pw.fill('\u0000') }
=======
                val pw = password.toCharArray()
                var bytes: ByteArray? = null

                try {
                    bytes = ctx.contentResolver.openInputStream(uri)!!.use {
                        it.readBytes()
                    }

                    Result.success(Backup.import(bytes, pw))
                } catch (e: Exception) {
                    Result.failure(e)
                } finally {
                    pw.fill('\u0000')
                    bytes?.fill(0)
>>>>>>> 17aceb8ff729f8913a3224ecab71636e7e9fa8c7
                }
            }

            busy = false

            r.onSuccess { b ->
                val cur = data

                val merged = VaultData(
                    cur.passwords + b.passwords.filter {
                        n -> cur.passwords.none { it.id == n.id }
                    },
                    cur.totps + b.totps.filter {
                        n -> cur.totps.none { it.id == n.id }
                    },
                    cur.cards + b.cards.filter {
                        n -> cur.cards.none { it.id == n.id }
                    },
                    cur.seeds + b.seeds.filter {
                        n -> cur.seeds.none { it.id == n.id }
                    }
                )

                commit(merged)

                toast = tr(
                    "Copia importada",
                    "Backup imported"
                )
            }.onFailure {
                toast = tr(
                    "Contraseña incorrecta o archivo no válido",
                    "Wrong password or invalid file"
                )
            }
        }
    }

    override fun onCleared() {
        vaultKey?.fill(0)
        super.onCleared()
    }
}
