package app.kivo.pass.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Clave AES-256-GCM no exportable guardada en Android Keystore. */
class KeystoreWrap(private val alias: String, private val authRequired: Boolean) {
    private val ks: KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private val transformation = "AES/GCM/NoPadding"

    fun delete() {
        if (ks.containsAlias(alias)) ks.deleteEntry(alias)
    }

    private fun generate(): SecretKey {
        val b = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
        if (authRequired) {
            b.setUserAuthenticationRequired(true)
            if (Build.VERSION.SDK_INT >= 30) {
                b.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            } else {
                @Suppress("DEPRECATION")
                b.setUserAuthenticationValidityDurationSeconds(-1)
            }
            b.setInvalidatedByBiometricEnrollment(true)
        }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(b.build())
        return gen.generateKey()
    }

    private fun key(): SecretKey = (ks.getKey(alias, null) as? SecretKey) ?: generate()

    // ---- Sin autenticación por uso ----
    fun encrypt(plain: ByteArray, aad: ByteArray): ByteArray {
        val c = Cipher.getInstance(transformation)
        c.init(Cipher.ENCRYPT_MODE, key())
        c.updateAAD(aad)
        return c.iv + c.doFinal(plain)
    }

    fun decrypt(blob: ByteArray, aad: ByteArray): ByteArray {
        val c = Cipher.getInstance(transformation)
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, blob.copyOfRange(0, 12)))
        c.updateAAD(aad)
        return c.doFinal(blob, 12, blob.size - 12)
    }

    // ---- Con biometría: el Cipher se entrega a BiometricPrompt (CryptoObject) ----
    fun freshEncryptCipher(): Cipher {
        delete()
        val c = Cipher.getInstance(transformation)
        c.init(Cipher.ENCRYPT_MODE, key())
        return c
    }

    fun decryptCipher(iv: ByteArray): Cipher {
        val c = Cipher.getInstance(transformation)
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return c
    }
}
