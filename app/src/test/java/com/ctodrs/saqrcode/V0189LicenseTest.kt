package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.services.payments.Ed25519
import com.ctodrs.saqrcode.services.payments.LicenseCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.1.89 · Ed25519 license signatures: RFC 8032 vectors, tamper checks, SQ1 retirement. */
class V0189LicenseTest {

    private fun hex(s: String): ByteArray = ByteArray(s.length / 2) { i -> s.substring(i * 2, i * 2 + 2).toInt(16).toByte() }

    private data class Vector(val seed: String, val pub: String, val msg: String, val sig: String)

    // RFC 8032 §7.1, TEST 1–3
    private val vectors = listOf(
        Vector(
            "9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60",
            "d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a",
            "",
            "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e065224901555fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b",
        ),
        Vector(
            "4ccd089b28ff96da9db6c346ec114e0f5b8a319f35aba624da8cf6ed4fb8a6fb",
            "3d4017c3e843895a92b70aa74d1b7ebc9c982ccf2ec4968cc0cd55f12af4660c",
            "72",
            "92a009a9f0d4cab8720e820b5f642540a2b27b5416503f8fb3762223ebdb69da085ac1e43e15996e458f3613d0f11d8c387b2eaeb4302aeeb00d291612bb0c00",
        ),
        Vector(
            "c5aa8df43f9f837bedb7442f31dcb7b166d38535076f094b85ce3a2e0b4458f7",
            "fc51cd8e6218a1a38da47ed00230f0580816ed13ba3303ac5deb911548908025",
            "af82",
            "6291d657deec24024827e69c3abe01a30ce548a284743a445e3680d7db5ac3ac18ff9b538d16f290ae67f760984dc6594a7c15e9716ed28dc027beceea1ec40a",
        ),
    )

    @Test
    fun `rfc 8032 vectors derive the public key sign and verify`() {
        vectors.forEach { v ->
            assertArrayEquals(hex(v.pub), Ed25519.publicKey(hex(v.seed)))
            assertArrayEquals(hex(v.sig), Ed25519.sign(hex(v.seed), hex(v.msg)))
            assertTrue(Ed25519.verify(hex(v.pub), hex(v.msg), hex(v.sig)))
        }
    }

    @Test
    fun `flipped bits wrong keys and bad sizes are rejected`() {
        val v = vectors[2]
        val sig = hex(v.sig)
        for (i in listOf(0, 31, 32, 63)) {
            val bad = sig.copyOf().also { it[i] = (it[i].toInt() xor 1).toByte() }
            assertFalse(Ed25519.verify(hex(v.pub), hex(v.msg), bad))
        }
        assertFalse(Ed25519.verify(hex(v.pub), hex("af83"), sig))
        assertFalse(Ed25519.verify(hex(vectors[0].pub), hex(v.msg), sig))
        assertFalse(Ed25519.verify(hex(v.pub), hex(v.msg), sig.copyOf(63)))
        assertFalse(Ed25519.verify(ByteArray(31), hex(v.msg), sig))
    }

    @Test
    fun `fresh keys roundtrip and the shipped public key is well formed`() {
        val seed = LicenseCodec.generateKey()
        val msg = "صقر كود".toByteArray()
        val sig = Ed25519.sign(seed, msg)
        assertEquals(64, sig.size)
        assertTrue(Ed25519.verify(LicenseCodec.publicKeyOf(seed), msg, sig))
        assertEquals(32, LicenseCodec.decodeKey(BuildConfig.SAQR_LICENSE_PUBKEY)!!.size)
    }

    @Test
    fun `sq1 tokens are retired and keys must be exactly 32 bytes of hex`() {
        val pub = hex(vectors[0].pub)
        assertEquals("legacy token", LicenseCodec.verify("SQ1.e30.AAAA", pub, 0L).exceptionOrNull()!!.message)
        assertEquals("malformed", LicenseCodec.verify("SQ2.!!.??", pub, 0L).exceptionOrNull()!!.message)
        assertNull(LicenseCodec.decodeKey("00"))
        assertNull(LicenseCodec.decodeKey("zz".repeat(32)))
        assertNull(LicenseCodec.decodeKey("0".repeat(66)))
    }
}
