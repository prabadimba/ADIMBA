package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.PaymentMethods
import com.example.data.local.entity.StoreProfileEntity
import com.example.data.local.entity.TransactionWithItems
import com.example.data.local.entity.UserRole
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.CurrencyFormatter

@Composable
internal fun ReceiptSheetPreviewCard(
    transactionWithItems: TransactionWithItems,
    storeProfile: StoreProfileEntity,
    isUnpaid: Boolean
) {
    val tx = transactionWithItems.transaction
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = storeProfile.storeName.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                        if (storeProfile.storeAddress.isNotBlank()) {
                            Text(
                                text = storeProfile.storeAddress,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        color = if (isUnpaid) WarningAmberContainer else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "NOTA",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isUnpaid) WarningAmber else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                val resolvedCashierName = tx.cashierName.ifBlank {
                    storeProfile.activeUserName.ifBlank {
                        UserRole.fromStorageKey(storeProfile.activeRole).label
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (storeProfile.storePhone.isNotBlank()) "Telp: ${storeProfile.storePhone}" else "",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Kasir: $resolvedCashierName",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        textAlign = TextAlign.End,
                        modifier = Modifier.testTag("receipt_cashier_name")
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outline
                )

                InvoiceMetaRow("No. Nota", tx.receiptNumber, boldValue = true, monospace = true)
                InvoiceMetaRow("Tanggal", CurrencyFormatter.formatDateTime(tx.createdAt), boldValue = true)
                InvoiceMetaRow("Pelanggan", tx.customerName, boldValue = true)
                InvoiceMetaRow(
                    label = "Pembayaran",
                    value = PaymentMethods.displayLabel(tx.paymentMethod),
                    boldValue = true,
                    valueColor = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Dynamic-Width 4-Column Table: Nama Barang | Qty | Harga | Total
                val textMeasurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val headerColStyle = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                val bodyQtyStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                val bodyPriceStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                val bodyTotalStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(10.dp)
                        )
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    val availableContentWidth = (maxWidth - 20.dp).coerceAtLeast(160.dp)
                    val qtyColWidth = remember(transactionWithItems.items, headerColStyle, bodyQtyStyle, density) {
                        val headerPx = textMeasurer.measure("Qty", TextStyle(fontSize = headerColStyle.fontSize, fontWeight = headerColStyle.fontWeight)).size.width
                        val maxItemPx = transactionWithItems.items.maxOfOrNull { item ->
                            textMeasurer.measure(item.quantity.toString(), bodyQtyStyle).size.width
                        } ?: 0
                        with(density) { maxOf(headerPx, maxItemPx).toDp() + 8.dp }
                    }
                    val priceColWidth = remember(transactionWithItems.items, headerColStyle, bodyPriceStyle, density) {
                        val headerPx = textMeasurer.measure("Harga", TextStyle(fontSize = headerColStyle.fontSize, fontWeight = headerColStyle.fontWeight)).size.width
                        val maxItemPx = transactionWithItems.items.maxOfOrNull { item ->
                            textMeasurer.measure(CurrencyFormatter.formatCompactNumber(item.unitPrice), bodyPriceStyle).size.width
                        } ?: 0
                        with(density) { maxOf(headerPx, maxItemPx).toDp() + 10.dp }
                    }
                    val totalColWidth = remember(transactionWithItems.items, headerColStyle, bodyTotalStyle, density) {
                        val headerPx = textMeasurer.measure("Total", TextStyle(fontSize = headerColStyle.fontSize, fontWeight = headerColStyle.fontWeight)).size.width
                        val maxItemPx = transactionWithItems.items.maxOfOrNull { item ->
                            textMeasurer.measure(CurrencyFormatter.formatCompactNumber(item.lineTotal), bodyTotalStyle).size.width
                        } ?: 0
                        with(density) { maxOf(headerPx, maxItemPx).toDp() + 10.dp }
                    }

                    val maxNumericCombined = availableContentWidth * 0.64f
                    val rawNumericCombined = qtyColWidth + priceColWidth + totalColWidth
                    val widthScale = if (rawNumericCombined > maxNumericCombined && rawNumericCombined.value > 0f) {
                        maxNumericCombined.value / rawNumericCombined.value
                    } else {
                        1f
                    }
                    val finalQtyW = qtyColWidth * widthScale
                    val finalPriceW = priceColWidth * widthScale
                    val finalTotalW = totalColWidth * widthScale

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Nama Barang",
                                style = headerColStyle,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp)
                            )
                            Text(
                                text = "Qty",
                                style = headerColStyle,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(finalQtyW)
                            )
                            Text(
                                text = "Harga",
                                style = headerColStyle,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(finalPriceW)
                            )
                            Text(
                                text = "Total",
                                style = headerColStyle,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(finalTotalW)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        transactionWithItems.items.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${item.productName} (${item.unitName})",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 6.dp)
                                )
                                Text(
                                    text = item.quantity.toString(),
                                    style = bodyQtyStyle,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.width(finalQtyW)
                                )
                                Text(
                                    text = CurrencyFormatter.formatCompactNumber(item.unitPrice),
                                    style = bodyPriceStyle,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.width(finalPriceW)
                                )
                                Text(
                                    text = CurrencyFormatter.formatCompactNumber(item.lineTotal),
                                    style = bodyTotalStyle,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.width(finalTotalW)
                                )
                            }
                            if (index < transactionWithItems.items.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                InvoiceMetaRow(
                    "Subtotal",
                    CurrencyFormatter.formatRupiah(tx.subtotal),
                    boldValue = true,
                    monospace = true
                )
                if (tx.discountAmount > 0L) {
                    InvoiceMetaRow(
                        "Diskon",
                        "-${CurrencyFormatter.formatRupiah(tx.discountAmount)}",
                        boldValue = true,
                        monospace = true,
                        valueColor = MaterialTheme.colorScheme.secondary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = if (isUnpaid) WarningAmberContainer.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isUnpaid) WarningAmber else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isUnpaid) "TOTAL KASBON" else "TOTAL BAYAR",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = CurrencyFormatter.formatRupiah(tx.totalAmount),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isUnpaid) WarningAmber else MaterialTheme.colorScheme.primary
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Text(
                    text = storeProfile.receiptFooter,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isUnpaid) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(3.dp, Color(0xFFD32F2F).copy(alpha = 0.24f)),
                        modifier = Modifier
                            .rotate(-24f)
                            .testTag("receipt_unpaid_watermark")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "BELUM BAYAR",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 2.sp
                                ),
                                color = Color(0xFFD32F2F).copy(alpha = 0.24f),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "KASBON",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 3.sp
                                ),
                                color = Color(0xFFD32F2F).copy(alpha = 0.24f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceMetaRow(
    label: String,
    value: String,
    boldValue: Boolean = false,
    monospace: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (monospace) JetBrainsMonoFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Normal
            ),
            color = valueColor
        )
    }
}
