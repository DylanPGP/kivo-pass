package app.kivo.pass

import app.kivo.pass.totp.Base32
import app.kivo.pass.totp.OtpAlgo
import app.kivo.pass.totp.OtpAuth
import app.kivo.pass.totp.Totp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TotpTest {
    private val k1 = "12345678901234567890".toByteArray()
    private val k256 = "12345678901234567890123456789012".toByteArray()
    private val k512 = "1234567890123456789012345678901234567890123456789012345678901234".toByteArray()

    private fun at(t: Long, sha1: String, sha256: String, sha512: String) {
        val c = t / 30
        assertEquals(sha1, Totp.hotp(k1, c, OtpAlgo.SHA1, 8))
        assertEquals(sha256, Totp.hotp(k256, c, OtpAlgo.SHA256, 8))
        assertEquals(sha512, Totp.hotp(k512, c, OtpAlgo.SHA512, 8))
    }

    @Test fun rfc6238Vectors() {
        at(59, "94287082", "46119246", "90693936")
        at(1111111109, "07081804", "68084774", "25091201")
        at(1111111111, "14050471", "67062674", "99943326")
        at(1234567890, "89005924", "91819424", "93441116")
        at(2000000000, "69279037", "90698825", "38618901")
        at(20000000000, "65353130", "77737706", "47863826")
    }

    @Test fun base32RoundTrip() {
        val data = "Hello!".toByteArray() + byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte())
        assertEquals("JBSWY3DPEHPK3PXP", Base32.encode(data))
        assertEquals(data.toList(), Base32.decode("jbsw y3dp-ehpk3pxp")!!.toList())
        assertNull(Base32.decode("not*base32"))
    }

    @Test fun otpauthUri() {
        val a = OtpAuth.parse("otpauth://totp/Example%3Aalice%40mail.com?secret=JBSWY3DPEHPK3PXP&issuer=Example&digits=6&period=30")
        assertEquals(1, a.size)
        assertEquals("Example", a[0].issuer)
        assertEquals("alice@mail.com", a[0].account)
        assertEquals("JBSWY3DPEHPK3PXP", a[0].params.secret)
        assertNotNull(OtpAuth.parseInput("JBSWY3DPEHPK3PXP"))
        assertNull(OtpAuth.parseInput("otpauth://hotp/x?secret=JBSWY3DPEHPK3PXP&counter=1"))
        assertEquals(0, OtpAuth.parse("https://example.com").size)
    }
}
