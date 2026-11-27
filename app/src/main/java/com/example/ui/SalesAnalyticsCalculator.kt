package com.example.ui

import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.PaymentMethods
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductWithUnits
import com.example.data.local.entity.PurchaseWithItems
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionWithItems
import java.util.Calendar
import kotlin.math.round

enum class ReportPeriod(val label: String) {
    TODAY("Hari Ini"),
    SEVEN_DAYS("7 Hari"),
    THIRTY_DAYS("30 Hari"),
    ALL("Semua")
}

data class TopSellingProduct(
    val productName: String,
    val quantitySold: Int,
    val revenue: Long
)

data class SalesAnalytics(
    val period: ReportPeriod,
    val totalRevenue: Long,
    val totalCogs: Long = 0L,
    val grossProfit: Long = 0L,
    val netProfit: Long = 0L,
    val completedCount: Int,
    val voidedCount: Int,
    val unpaidKasbonCount: Int,
    val unpaidKasbonTotal: Long,
    val totalExpenses: Long,
    val totalPurchases: Long,
    val totalItemsSold: Int,
    val averageBasket: Long,
    val paymentBreakdown: Map<String, Long>,
    val topProducts: List<TopSellingProduct>
)

object SalesAnalyticsCalculator {

    fun empty(period: ReportPeriod = ReportPeriod.TODAY): SalesAnalytics = SalesAnalytics(
        period = period,
        totalRevenue = 0L,
        totalCogs = 0L,
        grossProfit = 0L,
        netProfit = 0L,
        completedCount = 0,
        voidedCount = 0,
        unpaidKasbonCount = 0,
        unpaidKasbonTotal = 0L,
        totalExpenses = 0L,
        totalPurchases = 0L,
        totalItemsSold = 0,
        averageBasket = 0L,
        paymentBreakdown = emptyMap(),
        topProducts = emptyList()
    )

    fun compute(
        allTransactions: List<TransactionWithItems>,
        allExpenses: List<ExpenseEntity>,
        allPurchases: List<PurchaseWithItems>,
        allProducts: List<ProductWithUnits>,
        period: ReportPeriod,
        nowMillis: Long = System.currentTimeMillis()
    ): SalesAnalytics {
        val threshold = when (period) {
            ReportPeriod.TODAY -> startOfDaysAgo(0, nowMillis)
            ReportPeriod.SEVEN_DAYS -> startOfDaysAgo(6, nowMillis)
            ReportPeriod.THIRTY_DAYS -> startOfDaysAgo(29, nowMillis)
            ReportPeriod.ALL -> 0L
        }

        val productMap = HashMap<Long, ProductEntity>(allProducts.size * 2)
        for (pw in allProducts) {
            productMap[pw.product.id] = pw.product
        }

        var totalRevenue = 0L
        var totalCogs = 0L
        var completedCount = 0
        var voidedCount = 0
        var unpaidKasbonCount = 0
        var unpaidKasbonTotal = 0L
        var totalItemsSold = 0

        val paymentTotals = LinkedHashMap<String, Long>(PaymentMethods.all.size * 2)
        for (method in PaymentMethods.all) {
            paymentTotals[method] = 0L
        }
        val productAggQty = HashMap<String, Int>()
        val productAggRev = HashMap<String, Long>()

        for (txWithItems in allTransactions) {
            val tx = txWithItems.transaction
            if (tx.createdAt < threshold) continue

            when (tx.status) {
                TransactionStatus.VOIDED -> {
                    voidedCount++
                    continue
                }
                TransactionStatus.UNPAID -> {
                    unpaidKasbonCount++
                    unpaidKasbonTotal += tx.totalAmount
                }
                TransactionStatus.COMPLETED -> {
                    completedCount++
                    totalRevenue += tx.totalAmount
                }
            }

            paymentTotals[tx.paymentMethod] = (paymentTotals[tx.paymentMethod] ?: 0L) + tx.totalAmount

            val isCompleted = tx.status == TransactionStatus.COMPLETED
            for (item in txWithItems.items) {
                totalItemsSold += item.quantity

                val key = "${item.productName} (${item.unitName})"
                productAggQty[key] = (productAggQty[key] ?: 0) + item.quantity
                productAggRev[key] = (productAggRev[key] ?: 0L) + item.lineTotal

                if (isCompleted) {
                    val unitCost = if (item.unitPurchasePrice > 0L) {
                        item.unitPurchasePrice
                    } else {
                        val prod = productMap[item.productId]
                        if (prod != null && prod.purchasePrice > 0L) {
                            val scale = prod.stockScale.coerceAtLeast(1).toDouble()
                            val factor = item.conversionFactor.coerceAtLeast(1).toDouble()
                            round(prod.purchasePrice.toDouble() * factor / scale).toLong()
                        } else {
                            0L
                        }
                    }
                    totalCogs += unitCost * item.quantity
                }
            }
        }

        var totalExpenses = 0L
        for (expense in allExpenses) {
            if (expense.createdAt >= threshold) totalExpenses += expense.amount
        }
        var totalPurchases = 0L
        for (purchase in allPurchases) {
            if (purchase.purchase.createdAt >= threshold) totalPurchases += purchase.purchase.totalAmount
        }

        val grossProfit = totalRevenue - totalCogs
        val netProfit = grossProfit - totalExpenses
        val averageBasket = if (completedCount > 0) totalRevenue / completedCount else 0L

        val paymentBreakdown = paymentTotals.filterValues { it > 0L }
        val topProducts = productAggQty.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (name, qty) ->
                TopSellingProduct(
                    productName = name,
                    quantitySold = qty,
                    revenue = productAggRev[name] ?: 0L
                )
            }

        return SalesAnalytics(
            period = period,
            totalRevenue = totalRevenue,
            totalCogs = totalCogs,
            grossProfit = grossProfit,
            netProfit = netProfit,
            completedCount = completedCount,
            voidedCount = voidedCount,
            unpaidKasbonCount = unpaidKasbonCount,
            unpaidKasbonTotal = unpaidKasbonTotal,
            totalExpenses = totalExpenses,
            totalPurchases = totalPurchases,
            totalItemsSold = totalItemsSold,
            averageBasket = averageBasket,
            paymentBreakdown = paymentBreakdown,
            topProducts = topProducts
        )
    }

    private fun startOfDaysAgo(daysAgo: Int, baseMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = baseMillis
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
