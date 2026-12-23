package com.axiomos.launcher.nativecore

import kotlin.math.min

/**
 * Type-safe Kotlin wrapper over AxiomOS's native 16 KB-aligned Rust core (`libaxiom_core.so`).
 * Falls back cleanly to pure Kotlin when running inside JVM unit tests (no Android `.so` loaded).
 */
object AxiomRustBridge {
    private var loaded: Boolean = false

    init {
        loaded = try {
            System.loadLibrary("axiom_core")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    val isNativeLoaded: Boolean get() = loaded

    fun version(): String = if (loaded) {
        runCatching { nativeVersion() }.getOrDefault("AxiomRustCore (fallback)")
    } else {
        "Kotlin Fallback Core"
    }

    fun fuzzyScore(query: String, candidate: String): Int {
        if (loaded) {
            return runCatching { nativeFuzzyScore(query, candidate) }.getOrElse { fallbackFuzzy(query, candidate) }
        }
        return fallbackFuzzy(query, candidate)
    }

    fun evalMath(expr: String): Double? {
        val v = if (loaded) {
            runCatching { nativeEvalMath(expr) }.getOrElse { fallbackEvalMath(expr) }
        } else {
            fallbackEvalMath(expr)
        }
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    /** Returns packed `(lumByte shl 24) or (r shl 16) or (g shl 8) or b`. */
    fun analyzeLuminanceAndTint(rgba: ByteArray): Int {
        if (loaded) {
            return runCatching { nativeAnalyzeLuminance(rgba) }.getOrElse { (110 shl 24) or 0x1E3A6A }
        }
        return (110 shl 24) or 0x1E3A6A
    }

    /** Computes API 37 safe RGB_565 `inSampleSize` respecting the `6 * W * H` RemoteViews cap. */
    fun widgetSampleSize(srcW: Int, srcH: Int, targetW: Int, targetH: Int, displayW: Int, displayH: Int): Int {
        if (loaded) {
            return runCatching { nativeWidgetSampleSize(srcW, srcH, targetW, targetH, displayW, displayH) }
                .getOrElse { fallbackSample(srcW, srcH, targetW, targetH, displayW, displayH) }
        }
        return fallbackSample(srcW, srcH, targetW, targetH, displayW, displayH)
    }

    fun compressBackup(bytes: ByteArray): ByteArray = if (loaded) {
        runCatching { nativeCompressBackup(bytes) }.getOrDefault(bytes)
    } else bytes

    fun decompressBackup(bytes: ByteArray): ByteArray? = if (loaded) {
        runCatching { nativeDecompressBackup(bytes) }.getOrNull()?.takeIf { it.isNotEmpty() }
    } else bytes

    fun is16KbAlignedReady(): Boolean = if (loaded) {
        runCatching { nativeVerify16Kb() }.getOrDefault(false)
    } else false

    private fun fallbackFuzzy(query: String, candidate: String): Int {
        val q = query.trim().lowercase()
        val c = candidate.trim().lowercase()
        if (q.isEmpty()) return 100
        if (c == q) return 1000
        if (c.startsWith(q)) return 900 - min(c.length - q.length, 100)
        val idx = c.indexOf(q)
        if (idx >= 0) return 720 - min(idx * 4, 150)
        var qi = 0
        for (ch in c) if (qi < q.length && ch == q[qi]) qi++
        return if (qi == q.length) 260 else 0
    }

    private fun fallbackEvalMath(expr: String): Double {
        val s = expr.replace('×', '*').replace('÷', '/').replace(',', ' ').trim()
        if (s.none { it in "+-*/%^" }) return Double.NaN
        return MathFallbackParser(s).parse()
    }

    private class MathFallbackParser(private val s: String) {
        private var pos = 0

        fun parse(): Double = try {
            val result = parseExpr()
            skip()
            if (pos == s.length && result.isFinite()) result else Double.NaN
        } catch (_: Exception) {
            Double.NaN
        }

        private fun skip() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        private fun parseExpr(): Double {
            var v = parseTerm()
            while (true) {
                skip()
                if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                    val op = s[pos++]
                    val r = parseTerm()
                    v = if (op == '+') v + r else v - r
                } else break
            }
            return v
        }

        private fun parseTerm(): Double {
            var v = parseFactor()
            while (true) {
                skip()
                if (pos < s.length && (s[pos] == '*' || s[pos] == '/')) {
                    val op = s[pos++]
                    val r = parseFactor()
                    if (op == '/' && kotlin.math.abs(r) < 1e-12) return Double.NaN
                    v = if (op == '*') v * r else v / r
                } else break
            }
            return v
        }

        private fun parseFactor(): Double {
            skip()
            if (pos < s.length && s[pos] == '(') {
                pos++
                val v = parseExpr()
                skip()
                if (pos < s.length && s[pos] == ')') pos++
                return v
            }
            val neg = if (pos < s.length && s[pos] == '-') {
                pos++
                true
            } else false
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) return Double.NaN
            val n = s.substring(start, pos).toDouble()
            return if (neg) -n else n
        }
    }

    private fun fallbackSample(srcW: Int, srcH: Int, targetW: Int, targetH: Int, displayW: Int, displayH: Int): Int {
        val cap = 6L * displayW.coerceAtLeast(320) * displayH.coerceAtLeast(480)
        var sample = 1
        while (sample < 32) {
            val bytes = (srcW / sample).coerceAtLeast(1).toLong() * (srcH / sample).coerceAtLeast(1).toLong() * 2L
            if (bytes <= cap / 2 && ((srcW / (sample * 2)) < targetW || (srcH / (sample * 2)) < targetH)) break
            sample *= 2
        }
        return sample
    }

    @JvmStatic external fun nativeVersion(): String
    @JvmStatic external fun nativeFuzzyScore(query: String, candidate: String): Int
    @JvmStatic external fun nativeEvalMath(expr: String): Double
    @JvmStatic external fun nativeAnalyzeLuminance(rgba: ByteArray): Int
    @JvmStatic external fun nativeWidgetSampleSize(srcW: Int, srcH: Int, targetW: Int, targetH: Int, displayW: Int, displayH: Int): Int
    @JvmStatic external fun nativeCompressBackup(input: ByteArray): ByteArray
    @JvmStatic external fun nativeDecompressBackup(input: ByteArray): ByteArray
    @JvmStatic external fun nativeVerify16Kb(): Boolean
}
