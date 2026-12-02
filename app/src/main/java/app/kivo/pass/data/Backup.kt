package app.kivo.pass.data

import app.kivo.pass.crypto.Crypto
import org.json.JSONObject

/** Copia de seguridad cifrada: "KVB1" | sal(16) | nonce+AES-GCM(JSON) con clave Argon2id(contraseña). */
object Backup {
    private val magic = "KVB1".toByteArray()

    fun export(data: VaultData, password: CharArray): ByteArray {
        val pw = String(password).toByteArray(Charsets.UTF_8)
        val salt = Crypto.random(16)
        val key = Crypto.argon2id(pw, salt)
        val plain = data.toJson().toString().toByteArray(Charsets.UTF_8)
        try {
            return magic + salt + Crypto.seal(key, plain, magic)
        } finally {
            pw.fill(0); key.fill(0); plain.fill(0)
        }
    }

    /** Lanza BadPaddingException si la contraseña es incorrecta. */
    fun import(blob: ByteArray, password: CharArray): VaultData {
        require(blob.size > 4 + 16 + 28 && blob.copyOfRange(0, 4).contentEquals(magic)) { "format" }
        val pw = String(password).toByteArray(Charsets.UTF_8)
        val key = Crypto.argon2id(pw, blob.copyOfRange(4, 20))
        try {
            val plain = Crypto.open(key, blob.copyOfRange(20, blob.size), magic)
            try {
                return VaultData.from(JSONObject(String(plain, Charsets.UTF_8)))
            } finally {
                plain.fill(0)
            }
        } finally {
            pw.fill(0); key.fill(0)
        }
    }
}
