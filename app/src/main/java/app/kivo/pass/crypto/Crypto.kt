package app.kivo.pass.crypto

import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class KdfParams(val t: Int = 3, val m: Int = 65536, val p: Int = 2)

/** Solo primitivas estándar: AES-256-GCM (JCA) y Argon2id (biblioteca nativa de referencia). */
object Crypto {
    private val rng = SecureRandom()

    fun random(n: Int): ByteArray = ByteArray(n).also { rng.nextBytes(it) }

    /** Devuelve nonce(12) || cifrado || etiqueta(16). */
    fun seal(key: ByteArray, plain: ByteArray, aad: ByteArray): ByteArray {
        val nonce = random(12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        c.updateAAD(aad)
        return nonce + c.doFinal(plain)
    }

    /** Lanza AEADBadTagException (BadPaddingException) si la clave o los datos no coinciden. */
    fun open(key: ByteArray, blob: ByteArray, aad: ByteArray): ByteArray {
        require(blob.size > 28) { "blob" }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, blob.copyOfRange(0, 12)))
        c.updateAAD(aad)
        return c.doFinal(blob, 12, blob.size - 12)
    }

    fun argon2id(secret: ByteArray, salt: ByteArray, p: KdfParams = KdfParams()): ByteArray =
        Argon2Kt().hash(Argon2Mode.ARGON2_ID, secret, salt, p.t, p.m, p.p, 32).rawHashAsByteArray()
}
