package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentMethod
import com.example.data.model.StoreProfileEntity
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionWithItems
import com.example.data.model.UserRole
import com.example.ui.theme.MonoNumberStyle
import com.example.utils.formatCompactNumber
import com.example.utils.formatDateTime
import com.example.utils.formatRupiah

@Composable
fun ReceiptPreviewCard(
    txWithItems: TransactionWithItems,
    storeProfile: StoreProfileEntity,
    modifier: Modifier = Modifier,
) {
    val tx = txWithItems.transaction
    val status = TransactionStatus.fromName(tx.status)
    val cashier = tx.cashierName.ifBlank {
        storeProfile.activeUserName.ifBlank { UserRole.fromName(storeProfile.activeRole).label }
    }

    // Printable paper card always uses crisp high-contrast black-on-white paper aesthetics
    val paperBg = Color.White
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF475569)
    val headerFill = Color(0xFFF1F5F9)
    val borderInk = Color(0xFF94A3B8)

    Surface(
        color = paperBg,
        contentColor = ink,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderInk),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = storeProfile.storeName.uppercase(),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = ink,
                        )
                        if (storeProfile.storeAddress.isNotBlank()) {
                            Text(
                                text = storeProfile.storeAddress,
                                fontSize = 11.sp,
                                color = mutedInk,
                            )
                        }
                        Text(
                            text = if (storeProfile.storePhone.isNotBlank()) {
                                "Telp: ${storeProfile.storePhone} | Kasir: $cashier"
                            } else {
                                "Kasir: $cashier"
                            },
                            fontSize = 11.sp,
                            color = mutedInk,
                        )
                    }
                    Surface(
                        color = headerFill,
                        border = BorderStroke(1.dp, ink),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = "NOTA",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = ink,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                HorizontalDivider(color = ink, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = tx.receiptNumber,
                        style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = ink,
                    )
                    Text(
                        text = formatDateTime(tx.createdAt),
                        fontSize = 11.sp,
                        color = mutedInk,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Pelanggan: ${tx.customerName}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                    )
                    Text(
                        text = PaymentMethod.displayLabelFor(tx.paymentMethod),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                    )
                }

                // 4-Column Invoice Table
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ink)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(headerFill)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                    ) {
                        Text("Nama Barang", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.weight(2.2f))
                        Text("Qty", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink, textAlign = TextAlign.Center, modifier = Modifier.weight(0.6f))
                        Text("Harga", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        Text("Total", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                    }
                    txWithItems.items.forEach { item ->
                        HorizontalDivider(color = borderInk, thickness = 0.5.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${item.productName} (${item.unitName})",
                                fontSize = 11.sp,
                                color = ink,
                                modifier = Modifier.weight(2.2f),
                            )
                            Text(
                                text = item.quantity.toString(),
                                style = MonoNumberStyle.copy(fontSize = 11.sp),
                                color = ink,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.6f),
                            )
                            Text(
                                text = formatCompactNumber(item.unitPrice),
                                style = MonoNumberStyle.copy(fontSize = 11.sp),
                                color = ink,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatCompactNumber(item.lineTotal),
                                style = MonoNumberStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = ink,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.1f),
                            )
                        }
                    }
                }

                // Totals
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Subtotal", fontSize = 11.sp, color = mutedInk)
                    Text(formatRupiah(tx.subtotal), style = MonoNumberStyle.copy(fontSize = 11.sp), color = ink)
                }
                if (tx.discountAmount > 0L) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Diskon", fontSize = 11.sp, color = mutedInk)
                        Text("-${formatRupiah(tx.discountAmount)}", style = MonoNumberStyle.copy(fontSize = 11.sp), color = ink)
                    }
                }

                Surface(
                    color = headerFill,
                    border = BorderStroke(1.dp, ink),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (status == TransactionStatus.UNPAID) "TOTAL KASBON" else "TOTAL BAYAR",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ink,
                        )
                        Text(
                            text = formatRupiah(tx.totalAmount),
                            style = MonoNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                            color = ink,
                        )
                    }
                }

                if (PaymentMethod.fromName(tx.paymentMethod) == PaymentMethod.TUNAI && status == TransactionStatus.COMPLETED) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Diterima: ${formatRupiah(tx.amountReceived)}", fontSize = 11.sp, color = mutedInk)
                        Text("Kembalian: ${formatRupiah(tx.changeAmount)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ink)
                    }
                }

                HorizontalDivider(color = borderInk)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(storeProfile.receiptFooter, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ink)
                    Text("ADIMBA POS", fontSize = 10.sp, color = mutedInk)
                }
            }

            if (status == TransactionStatus.UNPAID || status == TransactionStatus.VOIDED) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .padding(16.dp),
                ) {
                    Text(
                        text = if (status == TransactionStatus.UNPAID) "BELUM BAYAR / KASBON" else "DIBATALKAN",
                        color = Color(0xFFDC2626).copy(alpha = 0.25f),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .rotate(-22f)
                            .border(3.dp, Color(0xFFDC2626).copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
