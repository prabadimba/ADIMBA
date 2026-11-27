package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ReportPeriod
import com.example.data.model.SalesAnalytics
import com.example.data.model.StoreProfileEntity
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.sharePlainText
import com.example.ui.theme.LocalAdimbaColors
import com.example.ui.theme.MonoNumberStyle
import com.example.utils.buildSalesReportText
import com.example.utils.formatRupiah

@Composable
fun LaporanScreen(
    analytics: SalesAnalytics,
    storeProfile: StoreProfileEntity,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val adimbaColors = LocalAdimbaColors.current

    fun buildReportString(): String = buildSalesReportText(
        periodLabel = analytics.period.label,
        storeName = storeProfile.storeName,
        revenue = analytics.totalRevenue,
        txCount = analytics.completedCount,
        itemsSold = analytics.totalItemsSold,
        avgBasket = analytics.averageBasket,
        paymentBreakdown = analytics.paymentBreakdown,
        totalExpenses = analytics.totalExpenses,
        totalPurchases = analytics.totalPurchases,
        totalUnpaidKasbon = analytics.unpaidKasbonTotal,
        totalCogs = analytics.totalCogs,
        grossProfit = analytics.grossProfit,
        netProfit = analytics.netProfit,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Period Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReportPeriod.entries.forEach { period ->
                FilterChip(
                    selected = analytics.period == period,
                    onClick = { onSelectPeriod(period) },
                    label = { Text(period.label) },
                    modifier = Modifier.testTag("laporan_period_${period.name.lowercase()}"),
                )
            }
        }

        // Share & Copy
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    copyTextToClipboard(context, "Laporan ${analytics.period.label}", buildReportString())
                    onShowMessage("Laporan disalin ke clipboard")
                },
                modifier = Modifier.weight(1f).testTag("laporan_copy_button"),
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Salin Laporan")
            }
            OutlinedButton(
                onClick = {
                    sharePlainText(context, "Laporan ${storeProfile.storeName}", buildReportString())
                },
                modifier = Modifier.weight(1f).testTag("laporan_share_button"),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Bagikan Laporan")
            }
        }

        // Primary Hero Metrics: Omzet & Laba Bersih
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricCard(
                label = "Omzet Lunas",
                value = formatRupiah(analytics.totalRevenue),
                sub = "${analytics.completedCount} transaksi selesai",
                bgColor = MaterialTheme.colorScheme.primaryContainer,
                accentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                label = "Laba Bersih",
                value = formatRupiah(analytics.netProfit),
                sub = "Setelah HPP & Pengeluaran",
                bgColor = if (analytics.netProfit >= 0) adimbaColors.successContainer else MaterialTheme.colorScheme.errorContainer,
                accentColor = if (analytics.netProfit >= 0) adimbaColors.success else MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricCard(
                label = "Modal Barang (HPP)",
                value = formatRupiah(analytics.totalCogs),
                sub = "Total HPP terjual",
                bgColor = MaterialTheme.colorScheme.surface,
                accentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                label = "Laba Kotor",
                value = formatRupiah(analytics.grossProfit),
                sub = "Omzet - Modal HPP",
                bgColor = MaterialTheme.colorScheme.surface,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricCard(
                label = "Pengeluaran",
                value = formatRupiah(analytics.totalExpenses),
                sub = "Biaya operasional",
                bgColor = MaterialTheme.colorScheme.surface,
                accentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                label = "Piutang Kasbon",
                value = formatRupiah(analytics.unpaidKasbonTotal),
                sub = "${analytics.unpaidKasbonCount} nota belum bayar",
                bgColor = adimbaColors.warningContainer,
                accentColor = adimbaColors.warning,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricCard(
                label = "Pembelian Restock",
                value = formatRupiah(analytics.totalPurchases),
                sub = "Kulakan supplier",
                bgColor = MaterialTheme.colorScheme.surface,
                accentColor = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                label = "Rata-rata Struk",
                value = formatRupiah(analytics.averageBasket),
                sub = "${analytics.totalItemsSold} item terjual",
                bgColor = MaterialTheme.colorScheme.surface,
                accentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }

        // Payment Breakdown
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Rincian Metode Pembayaran",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (analytics.paymentBreakdown.isEmpty()) {
                    Text(
                        "Belum ada transaksi pada periode ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val grandSum = analytics.paymentBreakdown.values.sum().coerceAtLeast(1L)
                    analytics.paymentBreakdown.forEach { (method, total) ->
                        val ratio = (total.toFloat() / grandSum.toFloat()).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(method.displayLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(formatRupiah(total), style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp))
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            )
                        }
                    }
                }
            }
        }

        // Top 5 Products
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Top 5 Produk Terlaris",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (analytics.topProducts.isEmpty()) {
                    Text(
                        "Belum ada penjualan produk pada periode ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    analytics.topProducts.forEachIndexed { idx, prod ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. ${prod.productName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${prod.quantitySold} terjual",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                formatRupiah(prod.revenue),
                                style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    sub: String,
    bgColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 15.sp),
                color = accentColor,
            )
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
