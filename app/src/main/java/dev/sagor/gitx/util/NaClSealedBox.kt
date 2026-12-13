package dev.sagor.gitx.util

import java.security.SecureRandom
import kotlin.experimental.xor
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Pure-Kotlin NaCl crypto_box_seal compatible with Libsodium sealed boxes
 * used by GitHub Actions Secrets API (Curve25519 + Blake2b-192 nonce + XSalsa20-Poly1305).
 */
@OptIn(ExperimentalEncodingApi::class)
object NaClSealedBox {

    fun sealToBase64(plainText: String, publicKeyBase64: String): String {
        val recipientPk = Base64.decode(publicKeyBase64.trim())
        require(recipientPk.size == 32) { "Invalid public key length: ${recipientPk.size}" }
        val sealed = seal(plainText.toByteArray(Charsets.UTF_8), recipientPk)
        return Base64.encode(sealed)
    }

    fun seal(message: ByteArray, recipientPk: ByteArray): ByteArray {
        val ephSk = ByteArray(32)
        SecureRandom().nextBytes(ephSk)
        ephSk[0] = (ephSk[0].toInt() and 248).toByte()
        ephSk[31] = ((ephSk[31].toInt() and 127) or 64).toByte()

        val basePoint = ByteArray(32).apply { this[0] = 9 }
        val ephPk = curve25519ScalarMult(ephSk, basePoint)
        val sharedSecret = curve25519ScalarMult(ephSk, recipientPk)
        val boxKey = hsalsa20Zero(sharedSecret)
        val nonce = blake2b24(ephPk + recipientPk)

        val encrypted = xsalsa20Poly1305Encrypt(message, nonce, boxKey)
        return ephPk + encrypted
    }

    // --- Curve25519 Montgomery Ladder ---
    private fun curve25519ScalarMult(n: ByteArray, p: ByteArray): ByteArray {
        val e = n.copyOf()
        e[0] = (e[0].toInt() and 248).toByte()
        e[31] = ((e[31].toInt() and 127) or 64).toByte()

        val x1 = unpack25519(p)
        val x2 = LongArray(16).apply { this[0] = 1 }
        val z2 = LongArray(16)
        val x3 = x1.copyOf()
        val z3 = LongArray(16).apply { this[0] = 1 }
        val a = LongArray(16)
        val aa = LongArray(16)
        val b = LongArray(16)
        val bb = LongArray(16)
        val c = LongArray(16)
        val d = LongArray(16)
        val da = LongArray(16)
        val cb = LongArray(16)
        val eBuf = LongArray(16)
        val f = LongArray(16)
        val a24 = LongArray(16).apply { this[0] = 0xDB41; this[1] = 1 } // 121665 = 0x1DB41
        var swap = 0

        for (pos in 254 downTo 0) {
            val bit = (e[pos ushr 3].toInt() ushr (pos and 7)) and 1
            swap = swap xor bit
            sel25519(x2, x3, swap)
            sel25519(z2, z3, swap)
            swap = bit

            add25519(a, x2, z2)
            mul25519(aa, a, a)
            sub25519(b, x2, z2)
            mul25519(bb, b, b)
            sub25519(eBuf, aa, bb)
            add25519(c, x3, z3)
            sub25519(d, x3, z3)
            mul25519(da, d, a)
            mul25519(cb, c, b)
            add25519(f, da, cb)
            mul25519(x3, f, f)
            sub25519(f, da, cb)
            mul25519(f, f, f)
            mul25519(z3, x1, f)
            mul25519(x2, aa, bb)
            mul25519(f, a24, eBuf)
            add25519(f, aa, f)
            mul25519(z2, eBuf, f)
        }
        sel25519(x2, x3, swap)
        sel25519(z2, z3, swap)
        val invZ2 = inv25519(z2)
        val out = LongArray(16)
        mul25519(out, x2, invZ2)
        return pack25519(out)
    }

    private fun unpack25519(n: ByteArray): LongArray {
        val o = LongArray(16)
        for (i in 0 until 16) {
            o[i] = ((n[2 * i].toInt() and 0xff) + ((n[2 * i + 1].toInt() and 0xff) shl 8)).toLong()
        }
        o[15] = o[15] and 0x7fff
        return o
    }

    private fun pack25519(n: LongArray): ByteArray {
        val t = n.copyOf()
        car25519(t); car25519(t); car25519(t)
        val m = LongArray(16)
        for (j in 0 until 2) {
            m[0] = t[0] - 0xffed
            for (i in 1..14) {
                m[i] = t[i] - 0xffff - ((m[i - 1] shr 16) and 1)
                m[i - 1] = m[i - 1] and 0xffff
            }
            m[15] = t[15] - 0x7fff - ((m[14] shr 16) and 1)
            val b = ((m[15] shr 16) and 1).toInt()
            m[14] = m[14] and 0xffff
            sel25519(t, m, 1 - b)
        }
        val o = ByteArray(32)
        for (i in 0 until 16) {
            o[2 * i] = (t[i] and 0xff).toByte()
            o[2 * i + 1] = ((t[i] shr 8) and 0xff).toByte()
        }
        return o
    }

    private fun sel25519(p: LongArray, q: LongArray, b: Int) {
        val c = -(b.toLong())
        for (i in 0 until 16) {
            val t = c and (p[i] xor q[i])
            p[i] = p[i] xor t
            q[i] = q[i] xor t
        }
    }

    private fun add25519(o: LongArray, a: LongArray, b: LongArray) {
        for (i in 0 until 16) o[i] = a[i] + b[i]
    }

    private fun sub25519(o: LongArray, a: LongArray, b: LongArray) {
        for (i in 0 until 16) o[i] = a[i] - b[i]
    }

    private fun car25519(o: LongArray) {
        for (i in 0 until 16) {
            o[i] += 1L shl 16
            val c = o[i] shr 16
            o[(i + 1) * (if (i < 15) 1 else 0)] += c - 1 + 37 * (c - 1) * (if (i == 15) 1 else 0)
            o[i] -= c shl 16
        }
    }

    private fun mul25519(o: LongArray, a: LongArray, b: LongArray) {
        val t = LongArray(31)
        for (i in 0 until 16) {
            for (j in 0 until 16) t[i + j] += a[i] * b[j]
        }
        for (i in 0 until 15) t[i] += 38 * t[i + 16]
        for (i in 0 until 16) o[i] = t[i]
        car25519(o); car25519(o)
    }

    private fun inv25519(i: LongArray): LongArray {
        var c = i.copyOf()
        for (a in 253 downTo 0) {
            mul25519(c, c, c)
            if (a != 2 && a != 4) mul25519(c, c, i)
        }
        return c
    }

    // --- Salsa20 / HSalsa20 / XSalsa20 ---
    private val sigma = "expand 32-byte k".toByteArray(Charsets.US_ASCII)

    private fun load32LE(x: ByteArray, off: Int): Int =
        (x[off].toInt() and 0xff) or
            ((x[off + 1].toInt() and 0xff) shl 8) or
            ((x[off + 2].toInt() and 0xff) shl 16) or
            ((x[off + 3].toInt() and 0xff) shl 24)

    private fun store32LE(out: ByteArray, off: Int, u: Int) {
        out[off] = (u and 0xff).toByte()
        out[off + 1] = ((u ushr 8) and 0xff).toByte()
        out[off + 2] = ((u ushr 16) and 0xff).toByte()
        out[off + 3] = ((u ushr 24) and 0xff).toByte()
    }

    private fun rotl32(u: Int, c: Int): Int = (u shl c) or (u ushr (32 - c))

    private fun coreSalsa(out: ByteArray, input: ByteArray, k: ByteArray, c: ByteArray, hsalsa: Boolean) {
        val x = IntArray(16)
        x[0] = load32LE(c, 0); x[5] = load32LE(c, 4); x[10] = load32LE(c, 8); x[15] = load32LE(c, 12)
        x[1] = load32LE(k, 0); x[2] = load32LE(k, 4); x[3] = load32LE(k, 8); x[4] = load32LE(k, 12)
        x[11] = load32LE(k, 16); x[12] = load32LE(k, 20); x[13] = load32LE(k, 24); x[14] = load32LE(k, 28)
        x[6] = load32LE(input, 0); x[7] = load32LE(input, 4); x[8] = load32LE(input, 8); x[9] = load32LE(input, 12)

        val w = x.copyOf()
        repeat(10) {
            w[4] = w[4] xor rotl32(w[0] + w[12], 7); w[8] = w[8] xor rotl32(w[4] + w[0], 9)
            w[12] = w[12] xor rotl32(w[8] + w[4], 13); w[0] = w[0] xor rotl32(w[12] + w[8], 18)
            w[9] = w[9] xor rotl32(w[5] + w[1], 7); w[13] = w[13] xor rotl32(w[9] + w[5], 9)
            w[1] = w[1] xor rotl32(w[13] + w[9], 13); w[5] = w[5] xor rotl32(w[1] + w[13], 18)
            w[14] = w[14] xor rotl32(w[10] + w[6], 7); w[2] = w[2] xor rotl32(w[14] + w[10], 9)
            w[6] = w[6] xor rotl32(w[2] + w[14], 13); w[10] = w[10] xor rotl32(w[6] + w[2], 18)
            w[3] = w[3] xor rotl32(w[15] + w[11], 7); w[7] = w[7] xor rotl32(w[3] + w[15], 9)
            w[11] = w[11] xor rotl32(w[7] + w[3], 13); w[15] = w[15] xor rotl32(w[11] + w[7], 18)
            w[1] = w[1] xor rotl32(w[0] + w[3], 7); w[2] = w[2] xor rotl32(w[1] + w[0], 9)
            w[3] = w[3] xor rotl32(w[2] + w[1], 13); w[0] = w[0] xor rotl32(w[3] + w[2], 18)
            w[6] = w[6] xor rotl32(w[5] + w[4], 7); w[7] = w[7] xor rotl32(w[6] + w[5], 9)
            w[4] = w[4] xor rotl32(w[7] + w[6], 13); w[5] = w[5] xor rotl32(w[4] + w[7], 18)
            w[11] = w[11] xor rotl32(w[10] + w[9], 7); w[8] = w[8] xor rotl32(w[11] + w[10], 9)
            w[9] = w[9] xor rotl32(w[8] + w[11], 13); w[10] = w[10] xor rotl32(w[9] + w[8], 18)
            w[12] = w[12] xor rotl32(w[15] + w[14], 7); w[13] = w[13] xor rotl32(w[12] + w[15], 9)
            w[14] = w[14] xor rotl32(w[13] + w[12], 13); w[15] = w[15] xor rotl32(w[14] + w[13], 18)
        }
        if (hsalsa) {
            store32LE(out, 0, w[0]); store32LE(out, 4, w[5]); store32LE(out, 8, w[10]); store32LE(out, 12, w[15])
            store32LE(out, 16, w[6]); store32LE(out, 20, w[7]); store32LE(out, 24, w[8]); store32LE(out, 28, w[9])
        } else {
            for (i in 0 until 16) store32LE(out, i * 4, w[i] + x[i])
        }
    }

    private fun hsalsa20Zero(k: ByteArray): ByteArray {
        val out = ByteArray(32)
        coreSalsa(out, ByteArray(16), k, sigma, hsalsa = true)
        return out
    }

    private fun xsalsa20Xor(c: ByteArray, m: ByteArray, n: ByteArray, k: ByteArray) {
        val subkey = ByteArray(32)
        coreSalsa(subkey, n.copyOfRange(0, 16), k, sigma, hsalsa = true)
        val blockNonce = ByteArray(16)
        System.arraycopy(n, 16, blockNonce, 0, 8)
        val block = ByteArray(64)
        var offset = 0
        var counter = 0L
        while (offset < m.size) {
            for (i in 0 until 8) blockNonce[8 + i] = ((counter ushr (8 * i)) and 0xff).toByte()
            coreSalsa(block, blockNonce, subkey, sigma, hsalsa = false)
            val take = minOf(64, m.size - offset)
            for (i in 0 until take) c[offset + i] = m[offset + i] xor block[i]
            offset += take
            counter++
        }
    }

    private fun xsalsa20Poly1305Encrypt(m: ByteArray, n: ByteArray, k: ByteArray): ByteArray {
        val padded = ByteArray(32 + m.size)
        System.arraycopy(m, 0, padded, 32, m.size)
        val out = ByteArray(padded.size)
        xsalsa20Xor(out, padded, n, k)
        val macKey = out.copyOfRange(0, 32)
        val cipher = out.copyOfRange(32, out.size)
        val tag = poly1305Auth(cipher, macKey)
        return tag + cipher
    }

    private fun poly1305Auth(msg: ByteArray, key: ByteArray): ByteArray {
        val r = IntArray(17)
        val h = IntArray(17)
        val c = IntArray(17)
        val minusp = intArrayOf(5, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 252)
        for (j in 0 until 16) r[j] = key[j].toInt() and 0xff
        r[3] = r[3] and 15; r[7] = r[7] and 15; r[11] = r[11] and 15; r[15] = r[15] and 15
        r[4] = r[4] and 252; r[8] = r[8] and 252; r[12] = r[12] and 252

        var off = 0
        while (off < msg.size) {
            c.fill(0)
            val chunk = minOf(16, msg.size - off)
            for (j in 0 until chunk) c[j] = msg[off + j].toInt() and 0xff
            c[chunk] = 1
            for (j in 0 until 17) h[j] += c[j]
            polyAdd(h)
            val hr = IntArray(17)
            for (i in 0 until 17) {
                var u = 0
                for (j in 0..i) u += h[j] * r[i - j]
                for (j in i + 1 until 17) u += 320 * h[j] * r[i + 17 - j]
                hr[i] = u
            }
            System.arraycopy(hr, 0, h, 0, 17)
            polyAdd(h)
            off += 16
        }
        // Freeze
        val hr = h.copyOf()
        for (j in 0 until 17) hr[j] += minusp[j]
        polyAdd(hr)
        val neg = -((hr[16] shr 7) and 1)
        for (j in 0 until 17) h[j] = h[j] xor (neg and (hr[j] xor h[j]))

        for (j in 0 until 16) c[j] = key[j + 16].toInt() and 0xff
        c[16] = 0
        for (j in 0 until 17) h[j] += c[j]
        polyAdd(h)
        return ByteArray(16) { h[it].toByte() }
    }

    private fun polyAdd(h: IntArray) {
        var u = 0
        for (j in 0 until 16) {
            u += h[j]
            h[j] = u and 255
            u = u ushr 8
        }
        u += h[16]
        h[16] = u and 3
        u = 5 * (u ushr 2)
        for (j in 0 until 16) {
            u += h[j]
            h[j] = u and 255
            u = u ushr 8
        }
        h[16] += u
    }

    // --- Blake2b-192 (24 bytes) ---
    private val blake2bIV = longArrayOf(
        0x6a09e667f3bcc908L, -0x4498517a7b3558c5L, 0x3c6ef372fe94f82bL, -0x5ab00ac5a0e2c90fL,
        0x510e527fade682d1L, -0x64fa9773d4c193e1L, 0x1f83d9abfb41bd6bL, 0x5be0cd19137e2179L
    )

    private val blake2bSigma = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
        intArrayOf(14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3),
        intArrayOf(11, 8, 12, 0, 5, 2, 15, 13, 10, 14, 3, 6, 7, 1, 9, 4),
        intArrayOf(7, 9, 3, 1, 13, 12, 11, 14, 2, 6, 5, 10, 4, 0, 15, 8),
        intArrayOf(9, 0, 5, 7, 2, 4, 10, 15, 14, 1, 11, 12, 6, 8, 3, 13),
        intArrayOf(2, 12, 6, 10, 0, 11, 8, 3, 4, 13, 7, 5, 15, 14, 1, 9),
        intArrayOf(12, 5, 1, 15, 14, 13, 4, 10, 0, 7, 6, 3, 9, 2, 8, 11),
        intArrayOf(13, 11, 7, 14, 12, 1, 3, 9, 5, 0, 15, 4, 8, 6, 2, 10),
        intArrayOf(6, 15, 14, 9, 11, 3, 0, 8, 12, 2, 13, 7, 1, 4, 10, 5),
        intArrayOf(10, 2, 8, 4, 7, 6, 1, 5, 15, 11, 9, 14, 3, 12, 13, 0),
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15),
        intArrayOf(14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3)
    )

    private fun blake2b24(input: ByteArray): ByteArray {
        val h = blake2bIV.copyOf()
        h[0] = h[0] xor (0x01010000L or 24L)
        val block = ByteArray(128)
        System.arraycopy(input, 0, block, 0, minOf(input.size, 128))
        val m = LongArray(16) { idx ->
            var v = 0L
            for (b in 0 until 8) v = v or ((block[idx * 8 + b].toLong() and 0xffL) shl (8 * b))
            v
        }
        val v = LongArray(16)
        System.arraycopy(h, 0, v, 0, 8)
        System.arraycopy(blake2bIV, 0, v, 8, 8)
        v[12] = v[12] xor input.size.toLong()
        v[14] = v[14].inv()

        fun rotr64(x: Long, c: Int) = (x ushr c) or (x shl (64 - c))
        fun g(a: Int, b: Int, c: Int, d: Int, x: Long, y: Long) {
            v[a] = v[a] + v[b] + x; v[d] = rotr64(v[d] xor v[a], 32)
            v[c] = v[c] + v[d]; v[b] = rotr64(v[b] xor v[c], 24)
            v[a] = v[a] + v[b] + y; v[d] = rotr64(v[d] xor v[a], 16)
            v[c] = v[c] + v[d]; v[b] = rotr64(v[b] xor v[c], 63)
        }

        for (r in 0 until 12) {
            val s = blake2bSigma[r]
            g(0, 4, 8, 12, m[s[0]], m[s[1]])
            g(1, 5, 9, 13, m[s[2]], m[s[3]])
            g(2, 6, 10, 14, m[s[4]], m[s[5]])
            g(3, 7, 11, 15, m[s[6]], m[s[7]])
            g(0, 5, 10, 15, m[s[8]], m[s[9]])
            g(1, 6, 11, 12, m[s[10]], m[s[11]])
            g(2, 7, 8, 13, m[s[12]], m[s[13]])
            g(3, 4, 9, 14, m[s[14]], m[s[15]])
        }
        for (i in 0 until 8) h[i] = h[i] xor v[i] xor v[i + 8]
        val out = ByteArray(24)
        for (i in 0 until 24) out[i] = ((h[i / 8] ushr (8 * (i % 8))) and 0xff).toByte()
        return out
    }
}
