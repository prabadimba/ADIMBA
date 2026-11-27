package com.example.utils

import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductEntity
import com.example.data.model.ProductWithUnits
import com.example.data.model.PurchaseWithItems
import com.example.data.model.ReportPeriod
import com.example.data.model.SalesAnalytics
import com.example.data.model.TopSellingProduct
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionWithItems
import java.util.Calendar
import kotlin.math.roundToLong

private fun startOfDaysAgo(daysAgo: Int, baseMillis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = baseMillis
        add(Calendar.DAY_OF_YEAR, -daysAgo)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun computeSalesAnalytics(
    allTransactions: List<TransactionWithItems>,
    allExpenses: List<ExpenseEntity>,
    allPurchases: List<PurchaseWithItems>,
    allProducts: List<ProductWithUnits>,
    period: ReportPeriod,
    nowMillis: Long = System.currentTimeMillis(),
): SalesAnalytics {
    val threshold = when (period) {
        ReportPeriod.TODAY -> startOfDaysAgo(0, nowMillis)
        ReportPeriod.SEVEN_DAYS -> startOfDaysAgo(6, nowMillis)
        ReportPeriod.THIRTY_DAYS -> startOfDaysAgo(29, nowMillis)
        ReportPeriod.ALL -> 0L
    }

    val productMap = HashMap<Long, ProductEntity>(allProducts.size)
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

    val paymentTotals = linkedMapOf<PaymentMethod, Long>()
    for (m in PaymentMethod.ALL) {
        paymentTotals[m] = 0L
    }

    val productAggQty = HashMap<String, Int>()
    val productAggRev = HashMap<String, Long>()

    for (txWithItems in allTransactions) {
        val tx = txWithItems.transaction
        if (tx.createdAt < threshold) continue

        val status = TransactionStatus.fromName(tx.status)
        if (status == TransactionStatus.VOIDED) {
            voidedCount++
            continue
        }
        if (status == TransactionStatus.UNPAID) {
            unpaidKasbonCount++
            unpaidKasbonTotal += tx.totalAmount
        } else if (status == TransactionStatus.COMPLETED) {
            completedCount++
            totalRevenue += tx.totalAmount
        }

        val method = PaymentMethod.fromName(tx.paymentMethod)
        paymentTotals[method] = (paymentTotals[method] ?: 0L) + tx.totalAmount

        val isCompleted = status == TransactionStatus.COMPLETED
        for (item in txWithItems.items) {
            totalItemsSold += item.quantity
            val key = "${item.productName} (${item.unitName})"
            productAggQty[key] = (productAggQty[key] ?: 0) + item.quantity
            productAggRev[key] = (productAggRev[key] ?: 0L) + item.lineTotal

            if (isCompleted) {
                var unitCost = 0L
                if (item.unitPurchasePrice > 0L) {
                    unitCost = item.unitPurchasePrice
                } else {
                    val prod = productMap[item.productId]
                    if (prod != null && prod.purchasePrice > 0L) {
                        val scale = maxOf(1, prod.stockScale).toDouble()
                        val factor = maxOf(1, item.conversionFactor).toDouble()
                        unitCost = ((prod.purchasePrice.toDouble() * factor) / scale).roundToLong()
                    }
                }
                totalCogs += unitCost * item.quantity.toLong()
            }
        }
    }

    var totalExpenses = 0L
    for (exp in allExpenses) {
        if (exp.createdAt >= threshold) {
            totalExpenses += exp.amount
        }
    }

    var totalPurchases = 0L
    for (p in allPurchases) {
        if (p.purchase.createdAt >= threshold) {
            totalPurchases += p.purchase.totalAmount
        }
    }

    val grossProfit = totalRevenue - totalCogs
    val netProfit = grossProfit - totalExpenses
    val averageBasket = if (completedCount > 0) totalRevenue / completedCount else 0L

    val paymentBreakdown = linkedMapOf<PaymentMethod, Long>()
    for ((method, value) in paymentTotals) {
        if (value > 0L) {
            paymentBreakdown[method] = value
        }
    }

    val topProducts = productAggQty.entries
        .sortedByDescending { it.value }
        .take(5)
        .map { (name, qty) ->
            TopSellingProduct(
                productName = name,
                quantitySold = qty,
                revenue = productAggRev[name] ?: 0L,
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
        topProducts = topProducts,
    )
}
