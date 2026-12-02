package app.kivo.pass.data

import android.content.Context
import android.util.AtomicFile
import app.kivo.pass.crypto.Crypto
import org.json.JSONObject
import java.io.File

/** Toda la bóveda se guarda cifrada (AES-256-GCM, nonce nuevo en cada escritura). Nada en texto plano. */
class VaultStore(ctx: Context) {
    private val file = AtomicFile(File(ctx.filesDir, "vault.bin"))
    private val magic = "KVP1".toByteArray()

    fun load(key: ByteArray): VaultData {
        if (!file.baseFile.exists()) return VaultData()
        val raw = file.readFully()
        require(raw.size > 4 + 28) { "vault" }
        val plain = Crypto.open(key, raw.copyOfRange(4, raw.size), magic)
        try {
            return VaultData.from(JSONObject(String(plain, Charsets.UTF_8)))
        } finally {
            plain.fill(0)
        }
    }

    fun save(key: ByteArray, data: VaultData) {
        val plain = data.toJson().toString().toByteArray(Charsets.UTF_8)
        try {
            val blob = magic + Crypto.seal(key, plain, magic)
            val out = file.startWrite()
            try {
                out.write(blob)
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                throw e
            }
        } finally {
            plain.fill(0)
        }
    }

    fun delete() = file.delete()
}
