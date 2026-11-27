package com.example.utils

const val TANPA_PERSENAN_RATE_PERCENT = 9L
const val TANPA_PERSENAN_THRESHOLD = 1_000_000L
const val TANPA_PERSENAN_STEP_SMALL = 5_000L
const val TANPA_PERSENAN_STEP_LARGE = 10_000L

fun computeTanpaPersenanRawDiscount(baseTotal: Long): Long {
    if (baseTotal <= 0L) return 0L
    return (baseTotal * TANPA_PERSENAN_RATE_PERCENT) / 100L
}

fun roundDownTanpaPersenanDiscount(rawDiscount: Long, baseTotal: Long): Long {
    if (rawDiscount <= 0L || baseTotal <= 0L) return 0L
    val step = if (baseTotal <= TANPA_PERSENAN_THRESHOLD) {
        TANPA_PERSENAN_STEP_SMALL
    } else {
        TANPA_PERSENAN_STEP_LARGE
    }
    return (rawDiscount / step) * step
}

fun calculateTanpaPersenanDiscount(baseTotal: Long): Long {
    if (baseTotal <= 0L) return 0L
    val raw = computeTanpaPersenanRawDiscount(baseTotal)
    val rounded = roundDownTanpaPersenanDiscount(raw, baseTotal)
    return rounded.coerceIn(0L, baseTotal)
}

fun computeTanpaPersenanFinalTotal(baseTotal: Long): Long {
    if (baseTotal <= 0L) return 0L
    return (baseTotal - calculateTanpaPersenanDiscount(baseTotal)).coerceAtLeast(0L)
}

fun calculateEffectiveDiscount(
    subtotal: Long,
    manualDiscount: Long,
    isTanpaPersenan: Boolean,
): Long {
    if (subtotal <= 0L) return 0L
    return if (isTanpaPersenan) {
        calculateTanpaPersenanDiscount(subtotal)
    } else {
        manualDiscount.coerceIn(0L, subtotal)
    }
}
