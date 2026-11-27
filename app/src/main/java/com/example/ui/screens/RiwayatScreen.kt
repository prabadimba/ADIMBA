package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerEntity
import com.example.data.model.EditableTxLineInput
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductWithUnits
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionWithItems
import com.example.data.model.UserRole
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EditTransactionSheet
import com.example.ui.components.TransactionStatusBadge
import com.example.ui.components.formatConciseTransactionSummary
import com.example.ui.theme.MonoNumberStyle
import com.example.utils.formatDateTime
import com.example.utils.formatRupiah

private enum class HistoryStatusFilter(val label: String) {
    ALL("Semua"),
    COMPLETED("Lunas"),
    UNPAID("Kasbon"),
    VOIDED("Dibatalkan"),
}

@Composable
fun RiwayatScreen(
    activeRole: UserRole,
    transactionsWithItems: List<TransactionWithItems>,
    productsWithUnits: List<ProductWithUnits>,
    customers: List<CustomerEntity>,
    onShowReceipt: (TransactionWithItems) -> Unit,
    onCopyToCart: (TransactionWithItems) -> Unit,
    onEditTransaction: (TransactionWithItems) -> Unit,
    onVoidTransaction: (Long) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onAddPastTransaction: (
        lines: List<EditableTxLineInput>,
        discount: Long,
        method: PaymentMethod,
        cashReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        createdAt: Long,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAdmin = activeRole == UserRole.ADMIN
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(HistoryStatusFilter.ALL) }
    var showAddPastSheet by remember { mutableStateOf(false) }
    var voidCandidate by remember { mutableStateOf<TransactionWithItems?>(null) }
    var deleteCandidate by remember { mutableStateOf<TransactionWithItems?>(null) }

    val filtered = remember(transactionsWithItems, searchQuery, statusFilter) {
        transactionsWithItems.filter { tx ->
            val t = tx.transaction
            val st = TransactionStatus.fromName(t.status)
            val statusOk = when (statusFilter) {
                HistoryStatusFilter.ALL -> true
                HistoryStatusFilter.COMPLETED -> st == TransactionStatus.COMPLETED
                HistoryStatusFilter.UNPAID -> st == TransactionStatus.UNPAID
                HistoryStatusFilter.VOIDED -> st == TransactionStatus.VOIDED
            }
            val qOk = searchQuery.isBlank() ||
                t.receiptNumber.contains(searchQuery, ignoreCase = true) ||
                t.customerName.contains(searchQuery, ignoreCase = true) ||
                tx.items.any { it.productName.contains(searchQuery, ignoreCase = true) }
            statusOk && qOk
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari no. nota, pelanggan, atau produk...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Hapus Pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("riwayat_search_input"),
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HistoryStatusFilter.entries.forEach { f ->
                    FilterChip(
                        selected = statusFilter == f,
                        onClick = { statusFilter = f },
                        label = { Text(f.label) },
                        modifier = Modifier.testTag("riwayat_filter_${f.name.lowercase()}"),
                    )
                }
            }

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Belum ada riwayat transaksi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Transaksi dari menu Kasir akan tampil secara otomatis di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(filtered, key = { it.transaction.id }) { txWithItems ->
                        val t = txWithItems.transaction
                        val status = TransactionStatus.fromName(t.status)
                        val canEdit = isAdmin || status == TransactionStatus.UNPAID

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onShowReceipt(txWithItems) }
                                .testTag("riwayat_card_${t.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = t.receiptNumber,
                                        style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    TransactionStatusBadge(status = status)
                                }

                                Text(
                                    text = formatConciseTransactionSummary(txWithItems),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = "${t.customerName} • ${PaymentMethod.displayLabelFor(t.paymentMethod)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "${formatDateTime(t.createdAt)} • ${t.cashierName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = formatRupiah(t.totalAmount),
                                        style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 15.sp),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    IconButton(onClick = { onCopyToCart(txWithItems) }) {
                                        Icon(Icons.Filled.AddShoppingCart, contentDescription = "Salin ke Keranjang", modifier = Modifier.size(18.dp))
                                    }
                                    if (canEdit) {
                                        IconButton(onClick = { onEditTransaction(txWithItems) }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit Nota", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    if (status != TransactionStatus.VOIDED) {
                                        IconButton(onClick = { voidCandidate = txWithItems }) {
                                            Icon(
                                                Icons.Filled.Cancel,
                                                contentDescription = "Batalkan Transaksi",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    if (isAdmin) {
                                        IconButton(onClick = { deleteCandidate = txWithItems }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Hapus Nota",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isAdmin) {
            FloatingActionButton(
                onClick = { showAddPastSheet = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("riwayat_fab_add_past"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Transaksi Lampau")
            }
        }
    }

    if (showAddPastSheet) {
        EditTransactionSheet(
            existingTx = null,
            activeRole = activeRole,
            productsWithUnits = productsWithUnits,
            customers = customers,
            onSaveEdit = { _, _, _, _, _, _, _, _, _ -> },
            onAddPastTransaction = { lines, discount, method, cashReceived, customerId, customerName, notes, createdAt ->
                onAddPastTransaction(lines, discount, method, cashReceived, customerId, customerName, notes, createdAt)
                showAddPastSheet = false
            },
            onDismiss = { showAddPastSheet = false },
        )
    }

    if (voidCandidate != null) {
        ConfirmDialog(
            title = "Batalkan Nota ${voidCandidate!!.transaction.receiptNumber}?",
            message = "Stok barang akan dikembalikan otomatis dan saldo kasbon (jika ada) dikurangi.",
            confirmLabel = "Ya, Batalkan Nota",
            isDestructive = true,
            onConfirm = {
                onVoidTransaction(voidCandidate!!.transaction.id)
                voidCandidate = null
            },
            onDismiss = { voidCandidate = null },
        )
    }

    if (deleteCandidate != null) {
        ConfirmDialog(
            title = "Hapus Nota Permanen?",
            message = "Nota ${deleteCandidate!!.transaction.receiptNumber} akan dihapus dari riwayat.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                onDeleteTransaction(deleteCandidate!!.transaction.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
    }
}
