package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionWithItems
import com.example.data.local.entity.UserRole
import com.example.ui.components.TransactionStatusPill
import com.example.ui.components.formatConciseTransactionSummary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WarningAmber
import com.example.util.CurrencyFormatter

private enum class HistoryStatusFilter(val label: String) {
    ALL("Semua"),
    COMPLETED("Lunas"),
    UNPAID("Belum Bayar"),
    VOIDED("Dibatalkan")
}

@Composable
fun RiwayatScreen(
    transactions: List<TransactionWithItems>,
    activeRole: UserRole,
    unreadNotificationCount: Int,
    onOpenAdminInbox: () -> Unit,
    onSelectTransaction: (TransactionWithItems) -> Unit,
    onEditTransaction: (TransactionWithItems) -> Unit,
    onAddPastTransaction: () -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onCopyVoidedToCart: (TransactionWithItems) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(HistoryStatusFilter.ALL) }
    var pendingDeleteTx by remember { mutableStateOf<TransactionWithItems?>(null) }
    var pendingCopyTx by remember { mutableStateOf<TransactionWithItems?>(null) }

    val filtered = remember(transactions, searchQuery, statusFilter) {
        val q = searchQuery.trim()
        transactions.filter { txWithItems ->
            val tx = txWithItems.transaction
            val matchesStatus = when (statusFilter) {
                HistoryStatusFilter.ALL -> true
                HistoryStatusFilter.COMPLETED -> tx.status == TransactionStatus.COMPLETED
                HistoryStatusFilter.UNPAID -> tx.status == TransactionStatus.UNPAID
                HistoryStatusFilter.VOIDED -> tx.status == TransactionStatus.VOIDED
            }
            val matchesQuery = q.isEmpty() ||
                tx.receiptNumber.contains(q, ignoreCase = true) ||
                tx.customerName.contains(q, ignoreCase = true) ||
                tx.paymentMethod.contains(q, ignoreCase = true)
            matchesStatus && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (activeRole == UserRole.ADMIN) {
                FloatingActionButton(
                    onClick = onAddPastTransaction,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_past_transaction_fab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Tambah Transaksi Lampau (Admin)"
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (activeRole == UserRole.ADMIN && unreadNotificationCount > 0) {
                Surface(
                    onClick = onOpenAdminInbox,
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("history_admin_inbox_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "$unreadNotificationCount pemberitahuan aktivitas Kasir/Edit belum dibaca. Ketuk untuk buka.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari no. nota, pelanggan, atau metode…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("riwayat_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryStatusFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = statusFilter == filter,
                        onClick = { statusFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("history_filter_${filter.name}")
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (transactions.isEmpty()) "Belum Ada Transaksi" else "Transaksi Tidak Ditemukan",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (transactions.isEmpty()) {
                                "Setiap penjualan dari menu Kasir otomatis tersimpan di sini secara offline."
                            } else {
                                "Ubah filter atau kata kunci pencarian Anda."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.transaction.id }) { txWithItems ->
                        val canManage = activeRole == UserRole.ADMIN ||
                            (activeRole == UserRole.KASIR && txWithItems.transaction.isCustomerKasbon())
                        TransactionHistoryCard(
                            transactionWithItems = txWithItems,
                            canManage = canManage,
                            onClick = { onSelectTransaction(txWithItems) },
                            onCopyToCart = { pendingCopyTx = txWithItems },
                            onEdit = { onEditTransaction(txWithItems) },
                            onDeleteClick = { pendingDeleteTx = txWithItems }
                        )
                    }
                }
            }
        }
    }

    pendingCopyTx?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingCopyTx = null },
            title = { Text("Salin Daftar Produk ke Keranjang?") },
            text = {
                Text(
                    "Semua produk pada nota ${target.transaction.receiptNumber} (${target.items.size} jenis barang) akan disalin ke Keranjang di menu Kasir."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCopyVoidedToCart(target)
                        pendingCopyTx = null
                    },
                    modifier = Modifier.testTag("confirm_copy_history_tx_button")
                ) {
                    Text("Ya, Salin")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCopyTx = null }) {
                    Text("Batal")
                }
            }
        )
    }

    pendingDeleteTx?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTx = null },
            title = { Text("Hapus Riwayat Transaksi?") },
            text = {
                Text(
                    "Nota ${target.transaction.receiptNumber} senilai ${CurrencyFormatter.formatRupiah(target.transaction.totalAmount)} akan dihapus permanen. Jika belum dibatalkan, stok barang & saldo Kasbon akan disesuaikan otomatis."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(target.transaction.id)
                        pendingDeleteTx = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_history_tx_button")
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTx = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun TransactionHistoryCard(
    transactionWithItems: TransactionWithItems,
    canManage: Boolean,
    onClick: () -> Unit,
    onCopyToCart: () -> Unit,
    onEdit: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val tx = transactionWithItems.transaction
    val isVoided = tx.status == TransactionStatus.VOIDED
    val isUnpaid = tx.status == TransactionStatus.UNPAID
    val conciseItemSummary = formatConciseTransactionSummary(transactionWithItems)

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isUnpaid) 1.5.dp else 1.dp,
            color = if (isUnpaid) WarningAmber else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_card_${tx.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tx.receiptNumber,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Text(
                        text = "• ${CurrencyFormatter.formatDateTime(tx.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                TransactionStatusPill(
                    status = tx.status,
                    paymentMethod = tx.paymentMethod
                )
            }

            // Bottom condensed line: Customer + 1-line item summary | Total + compact Admin actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${tx.customerName} • $conciseItemSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = CurrencyFormatter.formatRupiah(tx.totalAmount),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = when {
                            isVoided -> MaterialTheme.colorScheme.onSurfaceVariant
                            isUnpaid -> WarningAmber
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )

                    IconButton(
                        onClick = onCopyToCart,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("history_copy_void_button_${tx.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Salin produk ke keranjang",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (canManage) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("history_edit_button_${tx.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit transaksi ${tx.receiptNumber}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("history_delete_button_${tx.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Hapus transaksi ${tx.receiptNumber}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
