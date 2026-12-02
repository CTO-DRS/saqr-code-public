package com.ctodrs.saqrcode.services.payments

import java.math.BigInteger
import java.security.MessageDigest

/**
 * v0.1.89 · Ed25519 (RFC 8032 §5.1) in plain Kotlin — no dependency, because `java.security`
 * only offers Ed25519 from API 33 and the app's minSdk is 26.
 *
 * Used for offline license tokens: the APK carries only the 32-byte PUBLIC key and verifies;
 * minting needs the private seed, which never ships. Reference arithmetic on [BigInteger]
 * (extended twisted-Edwards coordinates). It is not constant-time, which is fine for verifying
 * public tokens; signing happens only on the merchant's own device or machine.
 * Checked against the RFC 8032 test vectors in V0189LicenseTest.
 */
object Ed25519 {

    private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val L: BigInteger = BigInteger.ONE.shiftLeft(252).add(BigInteger("27742317777372353535851937790883648493"))
    private val TWO = BigInteger.valueOf(2)
    private val D: BigInteger = BigInteger.valueOf(-121665).multiply(inv(BigInteger.valueOf(121666))).mod(P)
    private val SQRT_M1: BigInteger = TWO.modPow(P.subtract(BigInteger.ONE).shiftRight(2), P)

    private class Point(val x: BigInteger, val y: BigInteger, val z: BigInteger, val t: BigInteger)

    private val IDENTITY = Point(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)
    private val G: Point = run {
        val gy = BigInteger.valueOf(4).multiply(inv(BigInteger.valueOf(5))).mod(P)
        val gx = recoverX(gy, 0) ?: error("base point")
        Point(gx, gy, BigInteger.ONE, gx.multiply(gy).mod(P))
    }

    private fun inv(v: BigInteger): BigInteger = v.modPow(P.subtract(TWO), P)

    private fun sha512(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-512")
        parts.forEach { md.update(it) }
        return md.digest()
    }

    private fun add(a: Point, b: Point): Point {
        val aa = a.y.subtract(a.x).multiply(b.y.subtract(b.x)).mod(P)
        val bb = a.y.add(a.x).multiply(b.y.add(b.x)).mod(P)
        val cc = TWO.multiply(a.t).multiply(b.t).multiply(D).mod(P)
        val dd = TWO.multiply(a.z).multiply(b.z).mod(P)
        val e = bb.subtract(aa)
        val f = dd.subtract(cc)
        val g = dd.add(cc)
        val h = bb.add(aa)
        return Point(e.multiply(f).mod(P), g.multiply(h).mod(P), f.multiply(g).mod(P), e.multiply(h).mod(P))
    }

    private fun mul(scalar: BigInteger, point: Point): Point {
        var q = IDENTITY
        var p = point
        var s = scalar
        while (s.signum() > 0) {
            if (s.testBit(0)) q = add(q, p)
            p = add(p, p)
            s = s.shiftRight(1)
        }
        return q
    }

    private fun same(a: Point, b: Point): Boolean =
        a.x.multiply(b.z).subtract(b.x.multiply(a.z)).mod(P).signum() == 0 &&
            a.y.multiply(b.z).subtract(b.y.multiply(a.z)).mod(P).signum() == 0

    private fun recoverX(y: BigInteger, sign: Int): BigInteger? {
        if (y >= P) return null
        val y2 = y.multiply(y)
        val x2 = y2.subtract(BigInteger.ONE).multiply(inv(D.multiply(y2).add(BigInteger.ONE))).mod(P)
        if (x2.signum() == 0) return if (sign != 0) null else BigInteger.ZERO
        var x = x2.modPow(P.add(BigInteger.valueOf(3)).shiftRight(3), P)
        if (x.multiply(x).subtract(x2).mod(P).signum() != 0) x = x.multiply(SQRT_M1).mod(P)
        if (x.multiply(x).subtract(x2).mod(P).signum() != 0) return null
        if ((if (x.testBit(0)) 1 else 0) != sign) x = P.subtract(x)
        return x
    }

    /** Little-endian 32 bytes → non-negative integer. */
    private fun leInt(bytes: ByteArray): BigInteger = BigInteger(1, bytes.reversedArray())

    /** Non-negative integer → little-endian, exactly [size] bytes. */
    private fun leBytes(v: BigInteger, size: Int = 32): ByteArray {
        val be = v.toByteArray().let { if (it.size > size) it.copyOfRange(it.size - size, it.size) else it }
        val out = ByteArray(size)
        for (i in be.indices) out[i] = be[be.size - 1 - i]
        return out
    }

    private fun compress(p: Point): ByteArray {
        val zi = inv(p.z)
        val x = p.x.multiply(zi).mod(P)
        val y = p.y.multiply(zi).mod(P)
        val v = if (x.testBit(0)) y.setBit(255) else y
        return leBytes(v)
    }

    private fun decompress(s: ByteArray): Point? {
        if (s.size != 32) return null
        val raw = leInt(s)
        val sign = if (raw.testBit(255)) 1 else 0
        val y = raw.clearBit(255)
        val x = recoverX(y, sign) ?: return null
        return Point(x, y, BigInteger.ONE, x.multiply(y).mod(P))
    }

    private fun expand(seed: ByteArray): Pair<BigInteger, ByteArray> {
        require(seed.size == 32) { "seed must be 32 bytes" }
        val h = sha512(seed)
        val a = h.copyOfRange(0, 32)
        a[0] = (a[0].toInt() and 248).toByte()
        a[31] = ((a[31].toInt() and 127) or 64).toByte()
        return leInt(a) to h.copyOfRange(32, 64)
    }

    /** The 32-byte public key for a 32-byte private seed. */
    fun publicKey(seed: ByteArray): ByteArray = compress(mul(expand(seed).first, G))

    /** A 64-byte signature of [message] with the 32-byte private [seed]. */
    fun sign(seed: ByteArray, message: ByteArray): ByteArray {
        val (a, prefix) = expand(seed)
        val pub = compress(mul(a, G))
        val r = leInt(sha512(prefix, message)).mod(L)
        val rEnc = compress(mul(r, G))
        val h = leInt(sha512(rEnc, pub, message)).mod(L)
        val s = r.add(h.multiply(a)).mod(L)
        return rEnc + leBytes(s)
    }

    /** True only for a valid 64-byte signature of [message] under the 32-byte [publicKey]. */
    fun verify(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean = runCatching {
        if (publicKey.size != 32 || signature.size != 64) return false
        val a = decompress(publicKey) ?: return false
        val rEnc = signature.copyOfRange(0, 32)
        val r = decompress(rEnc) ?: return false
        val s = leInt(signature.copyOfRange(32, 64))
        if (s >= L) return false
        val h = leInt(sha512(rEnc, publicKey, message)).mod(L)
        same(mul(s, G), add(r, mul(h, a)))
    }.getOrDefault(false)
}
