package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.entity.StoreProfileEntity
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionWithItems
import com.example.data.local.entity.UserRole
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.CurrencyFormatter
import com.example.util.InvoicePaperSize
import com.example.util.InvoicePrintHelper

@Composable
fun ReceiptDialog(
    transactionWithItems: TransactionWithItems,
    storeProfile: StoreProfileEntity,
    activeRole: UserRole,
    fromCheckout: Boolean,
    allowCopyEditDelete: Boolean = true,
    onEditTransaction: (TransactionWithItems) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onVoidTransaction: (Long) -> Unit,
    onCopyVoidedToCart: ((TransactionWithItems) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tx = transactionWithItems.transaction
    val isVoided = tx.status == TransactionStatus.VOIDED
    val isUnpaid = tx.status == TransactionStatus.UNPAID
    var showVoidConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCopyConfirm by remember { mutableStateOf(false) }
    var selectedPaperSize by remember { mutableStateOf(InvoicePaperSize.A6) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                // Dialog Status Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isVoided -> MaterialTheme.colorScheme.errorContainer
                                        isUnpaid -> WarningAmberContainer
                                        else -> SuccessGreenContainer
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isVoided -> Icons.Filled.Block
                                    isUnpaid -> Icons.Filled.Schedule
                                    else -> Icons.Filled.CheckCircle
                                },
                                contentDescription = null,
                                tint = when {
                                    isVoided -> MaterialTheme.colorScheme.error
                                    isUnpaid -> WarningAmber
                                    else -> SuccessGreen
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = when {
                                    isVoided -> "Nota Dibatalkan"
                                    isUnpaid -> "Nota Kasbon (Belum Bayar)"
                                    fromCheckout -> "Transaksi Berhasil"
                                    else -> "Nota Penjualan"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Siap cetak A6 / A5 & tersimpan offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_receipt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup Nota"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                ReceiptSheetPreviewCard(
                    transactionWithItems = transactionWithItems,
                    storeProfile = storeProfile,
                    isUnpaid = isUnpaid
                )

                if (!fromCheckout && tx.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transaction_detail_notes_box")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Notes,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Catatan Transaksi",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = tx.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Paper Size Selector: A6 first (left), A5 second (right)
                Text(
                    text = "Cetak Nota ke Printer Reguler",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InvoicePaperSize.entries.forEach { size ->
                        val selected = selectedPaperSize == size
                        Surface(
                            onClick = { selectedPaperSize = size },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("paper_size_${size.label}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Kertas ${size.label}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = size.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        InvoicePrintHelper.printInvoice(
                            context = context,
                            transactionWithItems = transactionWithItems,
                            storeProfile = storeProfile,
                            paperSize = selectedPaperSize
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("print_invoice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Print,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cetak Nota (${selectedPaperSize.label})")
                }

                if (!fromCheckout && allowCopyEditDelete && onCopyVoidedToCart != null && activeRole != UserRole.SO) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { showCopyConfirm = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("copy_voided_to_cart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Salin Daftar Produk ke Keranjang")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val text = CurrencyFormatter.buildPlainTextReceipt(
                                transactionWithItems,
                                storeProfile
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Nota ${tx.receiptNumber}")
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(
                                Intent.createChooser(intent, "Bagikan Nota Penjualan")
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_receipt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan")
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("receipt_done_button")
                    ) {
                        Text(if (fromCheckout) "Transaksi Baru" else "Tutup")
                    }
                }

                val canManageTransaction = activeRole == UserRole.ADMIN ||
                    (activeRole == UserRole.KASIR && tx.isCustomerKasbon())
                if (!fromCheckout && allowCopyEditDelete && canManageTransaction) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onEditTransaction(transactionWithItems) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("receipt_edit_button")
                        ) {
                            Text("Edit Detail")
                        }
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("receipt_delete_button")
                        ) {
                            Text("Hapus Riwayat")
                        }
                    }
                }

                if (!fromCheckout && !isVoided) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = { showVoidConfirm = true },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("void_transaction_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Batalkan Transaksi (Void & Kembalikan Stok)")
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Riwayat Transaksi?") },
            text = {
                Text(
                    "Nota ${tx.receiptNumber} akan dihapus permanen. Jika status belum dibatalkan, stok barang dan saldo Kasbon akan disesuaikan otomatis."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteTransaction(tx.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_receipt_delete_button")
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showCopyConfirm && onCopyVoidedToCart != null) {
        AlertDialog(
            onDismissRequest = { showCopyConfirm = false },
            title = { Text("Salin ke Keranjang?") },
            text = {
                Text(
                    "Semua produk pada nota ${tx.receiptNumber} (${transactionWithItems.items.size} jenis barang) akan disalin ke Keranjang di menu Kasir."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCopyConfirm = false
                        onCopyVoidedToCart(transactionWithItems)
                    },
                    modifier = Modifier.testTag("confirm_receipt_copy_button")
                ) {
                    Text("Ya, Salin")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCopyConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showVoidConfirm) {
        AlertDialog(
            onDismissRequest = { showVoidConfirm = false },
            title = { Text("Batalkan Transaksi?") },
            text = {
                Text(
                    "Nota ${tx.receiptNumber} akan ditandai sebagai DIBATALKAN dan stok produk pada transaksi ini akan dikembalikan otomatis."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showVoidConfirm = false
                        onVoidTransaction(tx.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_void_button")
                ) {
                    Text("Ya, Batalkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showVoidConfirm = false }) {
                    Text("Kembali")
                }
            }
        )
    }
}
