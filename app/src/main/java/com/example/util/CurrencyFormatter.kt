package com.example.util

import com.example.data.local.entity.PaymentMethods
import com.example.data.local.entity.StoreProfileEntity
import com.example.data.local.entity.TransactionWithItems
import com.example.data.local.entity.UserRole
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CurrencyFormatter {
    private val indonesiaLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    private val integerNumberFormat = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(indonesiaLocale)
    }

    private val stockDecimalFormatId = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(indonesiaLocale).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
            isGroupingUsed = false
        }
    }

    private val stockDecimalFormatUs = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
            isGroupingUsed = false
        }
    }

    private val dateTimeFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd MMM yyyy • HH:mm", indonesiaLocale)
    }

    private val dateOnlyFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd MMM yyyy", indonesiaLocale)
    }

    private val timeOnlyFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm", indonesiaLocale)
    }

    private val fileStampFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
    }

    private val receiptDateCodeFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyMMdd", Locale.US)
    }

    fun formatRupiah(amount: Long): String {
        val formatter = integerNumberFormat.get()!!
        return "Rp ${formatter.format(amount)}"
    }

    fun formatCompactNumber(amount: Long): String {
        val formatter = integerNumberFormat.get()!!
        return formatter.format(amount)
    }

    fun formatStockAmount(rawStock: Int, stockScale: Int): String {
        val safeScale = stockScale.coerceAtLeast(1)
        if (safeScale == 1 || rawStock % safeScale == 0) {
            return (rawStock / safeScale).toString()
        }
        val decimal = rawStock.toDouble() / safeScale.toDouble()
        return stockDecimalFormatId.get()!!.format(decimal)
    }

    fun formatEditableStockInput(rawStock: Int, stockScale: Int): String {
        val safeScale = stockScale.coerceAtLeast(1)
        if (safeScale == 1 || rawStock % safeScale == 0) {
            return (rawStock / safeScale).toString()
        }
        val decimal = rawStock.toDouble() / safeScale.toDouble()
        return stockDecimalFormatUs.get()!!.format(decimal)
    }

    fun formatUnitRelation(
        unitFactor: Int,
        defaultFactor: Int,
        unitName: String,
        defaultUnitName: String
    ): String {
        val u = unitFactor.coerceAtLeast(1)
        val d = defaultFactor.coerceAtLeast(1)
        val nf = stockDecimalFormatId.get()!!
        return when {
            u == d -> "1 $unitName = 1 $defaultUnitName"
            u > d -> {
                val ratioText = if (u % d == 0) (u / d).toString() else nf.format(u.toDouble() / d.toDouble())
                "1 $unitName = $ratioText $defaultUnitName"
            }
            else -> {
                val ratioText = if (d % u == 0) (d / u).toString() else nf.format(d.toDouble() / u.toDouble())
                "1 $defaultUnitName = $ratioText $unitName"
            }
        }
    }

    fun formatDateTime(millis: Long): String = dateTimeFormat.get()!!.format(Date(millis))

    fun formatDateOnly(millis: Long): String = dateOnlyFormat.get()!!.format(Date(millis))

    fun formatTimeOnly(millis: Long): String = timeOnlyFormat.get()!!.format(Date(millis))

    fun formatFileStamp(millis: Long = System.currentTimeMillis()): String = fileStampFormat.get()!!.format(Date(millis))

    fun formatReceiptDateCode(millis: Long): String = receiptDateCodeFormat.get()!!.format(Date(millis))

    fun buildPlainTextReceipt(
        txWithItems: TransactionWithItems,
        profile: StoreProfileEntity
    ): String {
        val tx = txWithItems.transaction
        val sb = StringBuilder()
        val resolvedCashierName = tx.cashierName.ifBlank {
            profile.activeUserName.ifBlank { UserRole.fromStorageKey(profile.activeRole).label }
        }
        sb.appendLine("====================================")
        sb.appendLine(profile.storeName.uppercase(indonesiaLocale))
        if (profile.storeAddress.isNotBlank()) sb.appendLine(profile.storeAddress)
        if (profile.storePhone.isNotBlank()) {
            sb.appendLine("Telp: ${profile.storePhone} | Kasir: $resolvedCashierName")
        } else {
            sb.appendLine("Kasir: $resolvedCashierName")
        }
        sb.appendLine("====================================")
        sb.appendLine("NOTA")
        sb.appendLine("No. Nota   : ${tx.receiptNumber}")
        sb.appendLine("Tanggal    : ${formatDateTime(tx.createdAt)}")
        sb.appendLine("Pelanggan  : ${tx.customerName}")
        sb.appendLine("Metode     : ${PaymentMethods.displayLabel(tx.paymentMethod)}")
        sb.appendLine("------------------------------------")
        sb.appendLine("Nama Barang | Qty | Harga | Total")
        sb.appendLine("------------------------------------")
        txWithItems.items.forEach { item ->
            sb.appendLine(
                "${item.productName} (${item.unitName}) | ${item.quantity} | ${formatRupiah(item.unitPrice)} | ${formatRupiah(item.lineTotal)}"
            )
        }
        sb.appendLine("------------------------------------")
        sb.appendLine("Subtotal   : ${formatRupiah(tx.subtotal)}")
        if (tx.discountAmount > 0L) {
            sb.appendLine("Diskon     : -${formatRupiah(tx.discountAmount)}")
        }
        sb.appendLine("TOTAL BAYAR: ${formatRupiah(tx.totalAmount)}")
        sb.appendLine("====================================")
        sb.appendLine(profile.receiptFooter)
        sb.appendLine("Dicatat offline via ADIMBA POS Retail")
        return sb.toString()
    }

    fun buildSalesReportText(
        periodLabel: String,
        storeName: String,
        revenue: Long,
        txCount: Int,
        itemsSold: Int,
        avgBasket: Long,
        paymentBreakdown: Map<String, Long>,
        totalExpenses: Long = 0L,
        totalPurchases: Long = 0L,
        totalUnpaidKasbon: Long = 0L,
        totalCogs: Long = 0L,
        grossProfit: Long = revenue - totalCogs,
        netProfit: Long = grossProfit - totalExpenses
    ): String {
        val sb = StringBuilder()
        sb.appendLine("LAPORAN USAHA - $storeName")
        sb.appendLine("Periode: $periodLabel")
        sb.appendLine("================================")
        sb.appendLine("Omzet Lunas       : ${formatRupiah(revenue)}")
        sb.appendLine("Modal Barang (HPP): ${formatRupiah(totalCogs)}")
        sb.appendLine("Laba Kotor        : ${formatRupiah(grossProfit)}")
        sb.appendLine("Pengeluaran       : ${formatRupiah(totalExpenses)}")
        sb.appendLine("Laba Bersih       : ${formatRupiah(netProfit)}")
        sb.appendLine("Piutang Kasbon    : ${formatRupiah(totalUnpaidKasbon)}")
        sb.appendLine("Pembelian Restock : ${formatRupiah(totalPurchases)}")
        sb.appendLine("Jumlah Transaksi  : $txCount")
        sb.appendLine("Total Item Terjual: $itemsSold")
        sb.appendLine("Rata-rata Struk   : ${formatRupiah(avgBasket)}")
        sb.appendLine("--------------------------------")
        sb.appendLine("Rincian Metode Bayar:")
        paymentBreakdown.forEach { (method, total) ->
            sb.appendLine("- ${PaymentMethods.displayLabel(method)}: ${formatRupiah(total)}")
        }
        sb.appendLine("================================")
        sb.appendLine("Dibuat offline oleh ADIMBA POS")
        return sb.toString()
    }
}
