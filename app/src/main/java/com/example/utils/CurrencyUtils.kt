package com.example.utils

import com.example.data.model.PaymentMethod
import com.example.data.model.StoreProfileEntity
import com.example.data.model.TransactionWithItems
import com.example.data.model.UserRole
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val localeId = Locale.Builder().setLanguage("id").setRegion("ID").build()
private val localeUs = Locale.US

private val integerFormatter: NumberFormat
    get() = NumberFormat.getIntegerInstance(localeId).apply {
        maximumFractionDigits = 0
    }

private val stockDecimalFormatterId: NumberFormat
    get() = NumberFormat.getNumberInstance(localeId).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 2
        isGroupingUsed = false
    }

private val stockDecimalFormatterUs: NumberFormat
    get() = NumberFormat.getNumberInstance(localeUs).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 2
        isGroupingUsed = false
    }

fun formatRupiah(amount: Long): String {
    return if (amount < 0) {
        "-Rp ${integerFormatter.format(abs(amount))}"
    } else {
        "Rp ${integerFormatter.format(amount)}"
    }
}

fun formatCompactNumber(amount: Long): String = integerFormatter.format(amount)

fun formatStockAmount(rawStock: Int, stockScale: Int): String {
    val safeScale = maxOf(1, stockScale)
    return if (safeScale == 1 || rawStock % safeScale == 0) {
        (rawStock / safeScale).toString()
    } else {
        stockDecimalFormatterId.format(rawStock.toDouble() / safeScale.toDouble())
    }
}

fun formatEditableStockInput(rawStock: Int, stockScale: Int): String {
    val safeScale = maxOf(1, stockScale)
    return if (safeScale == 1 || rawStock % safeScale == 0) {
        (rawStock / safeScale).toString()
    } else {
        stockDecimalFormatterUs.format(rawStock.toDouble() / safeScale.toDouble())
    }
}

fun formatUnitRelation(
    unitFactor: Int,
    defaultFactor: Int,
    unitName: String,
    defaultUnitName: String,
): String {
    val u = maxOf(1, unitFactor)
    val d = maxOf(1, defaultFactor)
    if (u == d) {
        return "1 $unitName = 1 $defaultUnitName"
    }
    if (u > d) {
        val ratioText = if (u % d == 0) {
            (u / d).toString()
        } else {
            stockDecimalFormatterId.format(u.toDouble() / d.toDouble())
        }
        return "1 $unitName = $ratioText $defaultUnitName"
    }
    val ratioText = if (d % u == 0) {
        (d / u).toString()
    } else {
        stockDecimalFormatterId.format(d.toDouble() / u.toDouble())
    }
    return "1 $defaultUnitName = $ratioText $unitName"
}

fun formatDateTime(millis: Long): String {
    val fmt = SimpleDateFormat("dd MMM yyyy • HH:mm", localeId)
    return fmt.format(Date(millis))
}

fun formatDateOnly(millis: Long): String {
    val fmt = SimpleDateFormat("dd MMM yyyy", localeId)
    return fmt.format(Date(millis))
}

fun formatTimeOnly(millis: Long): String {
    val fmt = SimpleDateFormat("HH:mm", localeId)
    return fmt.format(Date(millis))
}

fun formatFileStamp(millis: Long = System.currentTimeMillis()): String {
    val fmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
    return fmt.format(Date(millis))
}

fun formatReceiptDateCode(millis: Long): String {
    val fmt = SimpleDateFormat("yyMMdd", Locale.US)
    return fmt.format(Date(millis))
}

fun buildPlainTextReceipt(
    txWithItems: TransactionWithItems,
    profile: StoreProfileEntity,
): String {
    val tx = txWithItems.transaction
    val resolvedCashierName = tx.cashierName.trim().ifEmpty {
        profile.activeUserName.trim().ifEmpty {
            UserRole.fromName(profile.activeRole).label
        }
    }

    return buildString {
        appendLine("====================================")
        appendLine(profile.storeName.uppercase(localeId))
        if (profile.storeAddress.trim().isNotEmpty()) {
            appendLine(profile.storeAddress)
        }
        if (profile.storePhone.trim().isNotEmpty()) {
            appendLine("Telp: ${profile.storePhone} | Kasir: $resolvedCashierName")
        } else {
            appendLine("Kasir: $resolvedCashierName")
        }
        appendLine("====================================")
        appendLine("NOTA")
        appendLine("No. Nota   : ${tx.receiptNumber}")
        appendLine("Tanggal    : ${formatDateTime(tx.createdAt)}")
        appendLine("Pelanggan  : ${tx.customerName}")
        appendLine("Metode     : ${PaymentMethod.displayLabelFor(tx.paymentMethod)}")
        appendLine("------------------------------------")
        appendLine("Nama Barang | Qty | Harga | Total")
        appendLine("------------------------------------")
        for (item in txWithItems.items) {
            appendLine(
                "${item.productName} (${item.unitName}) | ${item.quantity} | ${formatRupiah(item.unitPrice)} | ${formatRupiah(item.lineTotal)}"
            )
        }
        appendLine("------------------------------------")
        appendLine("Subtotal   : ${formatRupiah(tx.subtotal)}")
        if (tx.discountAmount > 0) {
            appendLine("Diskon     : -${formatRupiah(tx.discountAmount)}")
        }
        appendLine("TOTAL BAYAR: ${formatRupiah(tx.totalAmount)}")
        appendLine("====================================")
        appendLine(profile.receiptFooter)
        append("Dicatat offline via ADIMBA POS Retail")
    }
}

fun buildSalesReportText(
    periodLabel: String,
    storeName: String,
    revenue: Long,
    txCount: Int,
    itemsSold: Int,
    avgBasket: Long,
    paymentBreakdown: Map<PaymentMethod, Long>,
    totalExpenses: Long = 0,
    totalPurchases: Long = 0,
    totalUnpaidKasbon: Long = 0,
    totalCogs: Long = 0,
    grossProfit: Long = revenue - totalCogs,
    netProfit: Long = grossProfit - totalExpenses,
): String {
    return buildString {
        appendLine("LAPORAN USAHA - $storeName")
        appendLine("Periode: $periodLabel")
        appendLine("================================")
        appendLine("Omzet Lunas       : ${formatRupiah(revenue)}")
        appendLine("Modal Barang (HPP): ${formatRupiah(totalCogs)}")
        appendLine("Laba Kotor        : ${formatRupiah(grossProfit)}")
        appendLine("Pengeluaran       : ${formatRupiah(totalExpenses)}")
        appendLine("Laba Bersih       : ${formatRupiah(netProfit)}")
        appendLine("Piutang Kasbon    : ${formatRupiah(totalUnpaidKasbon)}")
        appendLine("Pembelian Restock : ${formatRupiah(totalPurchases)}")
        appendLine("Jumlah Transaksi  : $txCount")
        appendLine("Total Item Terjual: $itemsSold")
        appendLine("Rata-rata Struk   : ${formatRupiah(avgBasket)}")
        appendLine("--------------------------------")
        appendLine("Rincian Metode Bayar:")
        for ((method, total) in paymentBreakdown) {
            if (total > 0) {
                appendLine("- ${method.displayLabel}: ${formatRupiah(total)}")
            }
        }
        appendLine("================================")
        append("Dibuat offline oleh ADIMBA POS")
    }
}
