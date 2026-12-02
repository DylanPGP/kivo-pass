package app.kivo.pass.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections

/** Lectura de QR 100% local con ZXing. */
object QrDecoder {
    private val hints = mapOf<DecodeHintType, Any>(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
    )

    private fun tryDecode(source: LuminanceSource): String? {
        val reader = MultiFormatReader()
        reader.setHints(hints)
        for (inverted in listOf(false, true)) {
            val s = if (inverted) source.invert() else source
            try {
                return reader.decodeWithState(BinaryBitmap(HybridBinarizer(s))).text
            } catch (_: Exception) {
            } finally {
                reader.reset()
            }
        }
        return null
    }

    fun decodeLuma(y: ByteArray, rowStride: Int, width: Int, height: Int): String? =
        tryDecode(PlanarYUVLuminanceSource(y, rowStride, height, 0, 0, width, height, false))

    private fun decodeBitmap(bm: Bitmap): String? {
        val w = bm.width
        val h = bm.height
        val px = IntArray(w * h)
        bm.getPixels(px, 0, w, 0, 0, w, h)
        return tryDecode(RGBLuminanceSource(w, h, px))
    }

    fun decodeUri(ctx: Context, uri: Uri): String? {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
        for (s in listOf(sample, sample * 2)) {
            val o = BitmapFactory.Options().apply { inSampleSize = s }
            val bm = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } ?: continue
            try {
                decodeBitmap(bm)?.let { return it }
            } finally {
                bm.recycle()
            }
        }
        return null
    }
}

/**
 * Iconos de sitios (opcional, desactivado por defecto): se descargan directamente del propio
 * sitio guardado por el usuario (sin servicios de terceros) y solo se guardan en memoria.
 */
object Favicons {
    private val cache = LruCache<String, Bitmap>(64)
    private val failed: MutableSet<String> = Collections.synchronizedSet(HashSet())

    suspend fun load(host: String): Bitmap? = withContext(Dispatchers.IO) {
        cache.get(host)?.let { return@withContext it }
        if (host in failed) return@withContext null
        for (path in listOf("/favicon.ico", "/apple-touch-icon.png")) {
            fetch("https://$host$path")?.let {
                cache.put(host, it)
                return@withContext it
            }
        }
        failed.add(host)
        null
    }

    private fun readLimited(s: InputStream, max: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = s.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > max) return null
        }
        return out.toByteArray()
    }

    private fun fetch(u: String): Bitmap? = try {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 4000
        c.readTimeout = 4000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        if (c.responseCode != 200) null
        else c.inputStream.use { s -> readLimited(s, 256 * 1024)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } }
    } catch (e: Exception) {
        null
    }
}
