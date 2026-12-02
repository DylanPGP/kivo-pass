package app.kivo.pass.crypto

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import javax.crypto.BadPaddingException
import javax.crypto.Cipher

/**
 * Protege la clave de la bóveda (32 bytes aleatorios) según el método elegido:
 *  - QUICK: envuelta con una clave de Android Keystore (sin contraseña).
 *  - PATTERN / PASSWORD: Argon2id(secreto) -> AES-GCM, y el resultado se vuelve a cifrar con Keystore.
 *  - BIOMETRIC: clave de Keystore que exige huella/rostro fuerte en cada uso.
 */
class AccessManager(private val ctx: Context) {
    enum class Mode { QUICK, PATTERN, PASSWORD, BIOMETRIC }

    class WrongSecret : Exception()
    class LockedOut(val remainingMs: Long) : Exception()

    private val file = AtomicFile(File(ctx.filesDir, "access.json"))
    private val wrapQuick = KeystoreWrap("kivo_wrap_v1", false)
    private val wrapBio = KeystoreWrap("kivo_bio_v1", true)
    private val prefs = ctx.getSharedPreferences("kivo_lock", Context.MODE_PRIVATE)
    private val aadKs = "kivo.ks.v1".toByteArray()
    private val aadVk = "kivo.vk.v1".toByteArray()

    fun isConfigured(): Boolean = file.baseFile.exists()

    private fun read(): JSONObject = JSONObject(String(file.readFully(), Charsets.UTF_8))

    private fun write(j: JSONObject) {
        val out = file.startWrite()
        try {
            out.write(j.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)

    fun mode(): Mode? = try {
        Mode.valueOf(read().getString("mode"))
    } catch (e: Exception) {
        null
    }

    // ---------- Configurar ----------
    fun setupQuick(vaultKey: ByteArray) {
        write(JSONObject().put("v", 1).put("mode", Mode.QUICK.name).put("w", b64(wrapQuick.encrypt(vaultKey, aadKs))))
        cleanup(Mode.QUICK)
    }

    fun setupSecret(mode: Mode, secret: ByteArray, vaultKey: ByteArray) {
        require(mode == Mode.PATTERN || mode == Mode.PASSWORD)
        val salt = Crypto.random(16)
        val kp = KdfParams()
        val kek = Crypto.argon2id(secret, salt, kp)
        try {
            val inner = Crypto.seal(kek, vaultKey, aadVk)
            val w = wrapQuick.encrypt(inner, aadKs)
            write(
                JSONObject().put("v", 1).put("mode", mode.name).put("salt", b64(salt))
                    .put("t", kp.t).put("m", kp.m).put("p", kp.p).put("w", b64(w))
            )
        } finally {
            kek.fill(0)
        }
        cleanup(mode)
    }

    fun biometricEncryptCipher(): Cipher = wrapBio.freshEncryptCipher()

    /** El cipher ya fue autenticado con BiometricPrompt. */
    fun setupBiometric(vaultKey: ByteArray, cipher: Cipher) {
        cipher.updateAAD(aadKs)
        val ct = cipher.doFinal(vaultKey)
        write(JSONObject().put("v", 1).put("mode", Mode.BIOMETRIC.name).put("w", b64(cipher.iv + ct)))
        cleanup(Mode.BIOMETRIC)
    }

    private fun cleanup(newMode: Mode) {
        if (newMode != Mode.BIOMETRIC) wrapBio.delete()
        clearFails()
    }

    // ---------- Desbloquear ----------
    fun unlockQuick(): ByteArray = wrapQuick.decrypt(unb64(read().getString("w")), aadKs)

    fun unlockSecret(secret: ByteArray): ByteArray {
        val left = lockRemainingMs()
        if (left > 0) throw LockedOut(left)
        val j = read()
        val kek = Crypto.argon2id(
            secret, unb64(j.getString("salt")),
            KdfParams(j.getInt("t"), j.getInt("m"), j.getInt("p"))
        )
        try {
            val inner = wrapQuick.decrypt(unb64(j.getString("w")), aadKs)
            val vk = Crypto.open(kek, inner, aadVk)
            clearFails()
            return vk
        } catch (e: BadPaddingException) {
            registerFail()
            throw WrongSecret()
        } finally {
            kek.fill(0)
        }
    }

    fun biometricDecryptCipher(): Cipher {
        val blob = unb64(read().getString("w"))
        return wrapBio.decryptCipher(blob.copyOfRange(0, 12))
    }

    fun finishBiometric(cipher: Cipher): ByteArray {
        val blob = unb64(read().getString("w"))
        cipher.updateAAD(aadKs)
        return cipher.doFinal(blob, 12, blob.size - 12)
    }

    // ---------- Intentos fallidos ----------
    fun lockRemainingMs(): Long = (prefs.getLong("until", 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    private fun registerFail() {
        val n = prefs.getInt("fails", 0) + 1
        var until = 0L
        if (n >= 5) {
            val delay = minOf(30_000L shl minOf(n - 5, 5), 900_000L)
            until = System.currentTimeMillis() + delay
        }
        prefs.edit().putInt("fails", n).putLong("until", until).apply()
    }

    private fun clearFails() {
        prefs.edit().putInt("fails", 0).putLong("until", 0L).apply()
    }

    fun reset() {
        file.delete()
        wrapQuick.delete()
        wrapBio.delete()
        prefs.edit().clear().apply()
    }
}
