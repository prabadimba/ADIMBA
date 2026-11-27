package com.example.util

object DiscountCalculator {
    const val TANPA_PERSENAN_RATE_PERCENT = 9L
    const val TANPA_PERSENAN_THRESHOLD = 1_000_000L
    const val TANPA_PERSENAN_STEP_SMALL = 5_000L
    const val TANPA_PERSENAN_STEP_LARGE = 10_000L

    /**
     * Computes raw 'Tanpa Persenan' discount = 9% of [baseTotal] before rounding down.
     */
    fun computeTanpaPersenanRawDiscount(baseTotal: Long): Long {
        if (baseTotal <= 0L) return 0L
        return (baseTotal * TANPA_PERSENAN_RATE_PERCENT) / 100L
    }

    /**
     * Rounds [rawDiscount] down according to [baseTotal]:
     * - If [baseTotal] <= 1,000,000: round down to nearest multiple of 5,000 (5,000 / tens of thousands).
     *   Examples: 82,300 -> 80,000; 48,730 -> 45,000.
     * - If [baseTotal] > 1,000,000: round down to nearest multiple of 10,000 (tens of thousands).
     *   Examples: 92,300 -> 90,000; 439,730 -> 430,000.
     */
    fun roundDownTanpaPersenanDiscount(rawDiscount: Long, baseTotal: Long): Long {
        if (rawDiscount <= 0L || baseTotal <= 0L) return 0L
        val step = if (baseTotal <= TANPA_PERSENAN_THRESHOLD) {
            TANPA_PERSENAN_STEP_SMALL
        } else {
            TANPA_PERSENAN_STEP_LARGE
        }
        return (rawDiscount / step) * step
    }

    /**
     * Returns the rounded Rupiah discount amount for the 'Tanpa Persenan' option.
     */
    fun calculateTanpaPersenanDiscount(baseTotal: Long): Long {
        if (baseTotal <= 0L) return 0L
        val rawDiscount = computeTanpaPersenanRawDiscount(baseTotal)
        return roundDownTanpaPersenanDiscount(rawDiscount, baseTotal).coerceIn(0L, baseTotal)
    }

    /**
     * Computes final total = [baseTotal] - rounded 'Tanpa Persenan' discount.
     */
    fun computeTanpaPersenanFinalTotal(baseTotal: Long): Long {
        if (baseTotal <= 0L) return 0L
        return (baseTotal - calculateTanpaPersenanDiscount(baseTotal)).coerceAtLeast(0L)
    }

    fun calculateEffectiveDiscount(
        subtotal: Long,
        manualDiscount: Long,
        isTanpaPersenan: Boolean
    ): Long {
        if (subtotal <= 0L) return 0L
        return if (isTanpaPersenan) {
            calculateTanpaPersenanDiscount(subtotal)
        } else {
            manualDiscount.coerceIn(0L, subtotal)
        }
    }
}
