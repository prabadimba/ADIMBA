package com.example.util

data class UnitConversionDraft(
    val value: Long,
    val referenceIndex: Int = -1,
    val isInverted: Boolean = false
)

data class NormalizedConversionResult(
    val stockScale: Int,
    val unitFactors: List<Int>
)

object UnitConversionHelper {
    fun resolveConversionsRelativeToDefault(drafts: List<UnitConversionDraft>): NormalizedConversionResult {
        if (drafts.isEmpty()) return NormalizedConversionResult(stockScale = 1, unitFactors = emptyList())

        val numerators = LongArray(drafts.size) { 1L }
        val denominators = LongArray(drafts.size) { 1L }

        // Index 0 is ALWAYS Satuan Default (Nilai Stok Dasar = 1/1)
        numerators[0] = 1L
        denominators[0] = 1L

        for (i in 1 until drafts.size) {
            var num = 1L
            var den = 1L
            var curr = i
            var steps = 0
            val visited = mutableSetOf<Int>()

            while (curr in 1 until drafts.size && steps <= drafts.size) {
                if (!visited.add(curr)) break
                val row = drafts[curr]
                val factor = row.value.coerceAtLeast(1L)
                if (row.isInverted) {
                    den = (den * factor).coerceAtMost(1_000_000L)
                } else {
                    num = (num * factor).coerceAtMost(1_000_000L)
                }
                val common = gcd(num, den)
                num /= common
                den /= common

                val ref = row.referenceIndex
                // Reference -1 or 0 anchors cleanly to index 0 (Satuan Default = 1/1)
                if (ref <= 0 || ref !in drafts.indices) break
                curr = ref
                steps++
            }
            numerators[i] = num
            denominators[i] = den
        }

        var commonDen = 1L
        for (d in denominators) {
            commonDen = lcm(commonDen, d).coerceAtMost(1_000_000L)
        }

        val scale = commonDen.coerceIn(1L, 1_000_000L).toInt()
        val factors = drafts.indices.map { i ->
            ((numerators[i] * (commonDen / denominators[i])).coerceIn(1L, 1_000_000L)).toInt()
        }
        return NormalizedConversionResult(stockScale = scale, unitFactors = factors)
    }

    fun resolveNormalizedBaseFactors(drafts: List<UnitConversionDraft>): List<Int> {
        return resolveConversionsRelativeToDefault(drafts).unitFactors
    }

    private fun gcd(a: Long, b: Long): Long {
        var x = kotlin.math.abs(a).coerceAtLeast(1L)
        var y = kotlin.math.abs(b)
        while (y != 0L) {
            val t = x % y
            x = y
            y = t
        }
        return x.coerceAtLeast(1L)
    }

    private fun lcm(a: Long, b: Long): Long {
        if (a <= 0L || b <= 0L) return 1L
        return (a / gcd(a, b)) * b
    }
}
