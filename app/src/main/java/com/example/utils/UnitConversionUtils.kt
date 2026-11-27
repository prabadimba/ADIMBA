package com.example.utils

import com.example.data.model.NormalizedConversionResult
import com.example.data.model.UnitConversionDraft
import kotlin.math.abs

private fun gcd(a: Int, b: Int): Int {
    var x = maxOf(1, abs(a))
    var y = abs(b)
    while (y != 0) {
        val t = x % y
        x = y
        y = t
    }
    return maxOf(1, x)
}

private fun lcm(a: Int, b: Int): Int {
    if (a <= 0 || b <= 0) return 1
    return (a / gcd(a, b)) * b
}

fun resolveConversionsRelativeToDefault(
    drafts: List<UnitConversionDraft>,
): NormalizedConversionResult {
    if (drafts.isEmpty()) {
        return NormalizedConversionResult(stockScale = 1, unitFactors = emptyList())
    }

    val numerators = IntArray(drafts.size) { 1 }
    val denominators = IntArray(drafts.size) { 1 }

    for (i in 1 until drafts.size) {
        var num = 1L
        var den = 1L
        var curr = i
        var steps = 0
        val visited = HashSet<Int>()

        while (curr in 1 until drafts.size && steps <= drafts.size) {
            if (!visited.add(curr)) break
            val row = drafts[curr]
            val factor = maxOf(1, row.value).toLong()
            if (row.isInverted) {
                den = minOf(1_000_000L, den * factor)
            } else {
                num = minOf(1_000_000L, num * factor)
            }
            val common = gcd(num.toInt(), den.toInt()).toLong()
            num /= common
            den /= common

            val ref = row.referenceIndex
            if (ref <= 0 || ref >= drafts.size) break
            curr = ref
            steps++
        }
        numerators[i] = num.toInt()
        denominators[i] = den.toInt()
    }

    var commonDen = 1
    for (d in denominators) {
        commonDen = minOf(1_000_000, lcm(commonDen, d))
    }

    val stockScale = commonDen.coerceIn(1, 1_000_000)
    val unitFactors = drafts.indices.map { i ->
        val raw = numerators[i].toLong() * (commonDen / denominators[i]).toLong()
        raw.coerceIn(1L, 1_000_000L).toInt()
    }

    return NormalizedConversionResult(stockScale = stockScale, unitFactors = unitFactors)
}
