package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionWithItems
import com.example.data.local.entity.UserRole
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.CurrencyFormatter
import java.util.Locale

@Composable
fun PelangganScreen(
    customers: List<CustomerEntity>,
    transactions: List<TransactionWithItems>,
    activeRole: UserRole = UserRole.ADMIN,
    onSaveCustomer: (
        existingId: Long?,
        name: String,
        phone: String,
        address: String,
        kasbonBalance: Long,
        notes: String
    ) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit,
    onPayKasbon: (CustomerEntity, Long) -> Unit,
    onSelectKasbonTransactionForEdit: (TransactionWithItems) -> Unit,
    onSelectCustomerTransaction: (TransactionWithItems) -> Unit = {},
    onSeedStarterCustomers: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyWithKasbon by remember { mutableStateOf(false) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var kasbonPickerCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var historyCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var payingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var deletingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    val unpaidKasbonByCustomer = remember(transactions) {
        transactions
            .filter {
                it.transaction.customerId != null &&
                    it.transaction.status == TransactionStatus.UNPAID
            }
            .groupBy { it.transaction.customerId!! }
    }
    val txCountsByCustomer = remember(transactions) {
        val byId = HashMap<Long, Int>()
        val byName = HashMap<String, Int>()
        for (txWithItems in transactions) {
            val cid = txWithItems.transaction.customerId
            if (cid != null) {
                byId[cid] = (byId[cid] ?: 0) + 1
            } else {
                val key = txWithItems.transaction.customerName.trim().lowercase(Locale.ROOT)
                if (key.isNotEmpty()) {
                    byName[key] = (byName[key] ?: 0) + 1
                }
            }
        }
        byId to byName
    }

    val totalKasbon = remember(customers) { customers.sumOf { it.kasbonBalance } }
    val kasbonCustomerCount = remember(customers) { customers.count { it.kasbonBalance > 0L } }

    val filtered = remember(customers, searchQuery, onlyWithKasbon) {
        val q = searchQuery.trim()
        customers.filter { c ->
            val matchesFilter = !onlyWithKasbon || c.kasbonBalance > 0L
            val matchesSearch = q.isEmpty() ||
                c.name.contains(q, ignoreCase = true) ||
                c.phone.contains(q, ignoreCase = true) ||
                c.address.contains(q, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showEditorSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Tambah Pelanggan")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CustomerSummaryBanner(
                customerCount = customers.size,
                totalKasbon = totalKasbon,
                kasbonCustomerCount = kasbonCustomerCount
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari nama, no. HP, atau alamat pelanggan…") },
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
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("pelanggan_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !onlyWithKasbon,
                    onClick = { onlyWithKasbon = false },
                    label = { Text("Semua (${customers.size})") }
                )
                FilterChip(
                    selected = onlyWithKasbon,
                    onClick = { onlyWithKasbon = true },
                    label = { Text("Ada Kasbon ($kasbonCustomerCount)") }
                )
            }

            if (customers.isEmpty()) {
                EmptyCustomersState(
                    onSeedStarterCustomers = onSeedStarterCustomers,
                    onAddCustomer = {
                        editingCustomer = null
                        showEditorSheet = true
                    }
                )
            } else if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Pelanggan tidak ditemukan",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { customer ->
                        val customerUnpaidTxs = unpaidKasbonByCustomer[customer.id].orEmpty()
                        val (byIdCounts, byNameCounts) = txCountsByCustomer
                        val customerTxCount = (byIdCounts[customer.id] ?: 0) +
                            (byNameCounts[customer.name.trim().lowercase(Locale.ROOT)] ?: 0)
                        CustomerCard(
                            customer = customer,
                            unpaidTxCount = customerUnpaidTxs.size,
                            customerTxCount = customerTxCount,
                            canDelete = activeRole != UserRole.KASIR,
                            onOpenHistory = { historyCustomer = customer },
                            onEdit = {
                                editingCustomer = customer
                                showEditorSheet = true
                            },
                            onDelete = { deletingCustomer = customer },
                            onOpenKasbon = { kasbonPickerCustomer = customer }
                        )
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        CustomerEditorSheet(
            initialCustomer = editingCustomer,
            onSave = { name, phone, address, kasbon, notes ->
                onSaveCustomer(editingCustomer?.id, name, phone, address, kasbon, notes)
                showEditorSheet = false
                editingCustomer = null
            },
            onDismiss = {
                showEditorSheet = false
                editingCustomer = null
            }
        )
    }

    kasbonPickerCustomer?.let { target ->
        val customerUnpaidTxs = unpaidKasbonByCustomer[target.id].orEmpty()
        CustomerKasbonTransactionsDialog(
            customer = target,
            unpaidTransactions = customerUnpaidTxs,
            onSelectTransaction = { txWithItems ->
                kasbonPickerCustomer = null
                onSelectKasbonTransactionForEdit(txWithItems)
            },
            onManualSettle = {
                kasbonPickerCustomer = null
                payingCustomer = target
            },
            onDismiss = { kasbonPickerCustomer = null }
        )
    }

    payingCustomer?.let { target ->
        PayKasbonDialog(
            customer = target,
            onConfirmPay = { amount ->
                onPayKasbon(target, amount)
                payingCustomer = null
            },
            onDismiss = { payingCustomer = null }
        )
    }

    historyCustomer?.let { target ->
        val latestCustomer = customers.firstOrNull { it.id == target.id } ?: target
        val customerTransactions = remember(transactions, latestCustomer.id, latestCustomer.name) {
            transactions.filter { txWithItems ->
                txWithItems.transaction.customerId == latestCustomer.id ||
                    (txWithItems.transaction.customerId == null &&
                        txWithItems.transaction.customerName.equals(latestCustomer.name, ignoreCase = true))
            }
        }
        CustomerTransactionHistorySheet(
            customer = latestCustomer,
            transactions = customerTransactions,
            onSelectTransaction = onSelectCustomerTransaction,
            onDismiss = { historyCustomer = null }
        )
    }

    deletingCustomer?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCustomer = null },
            title = { Text("Hapus Pelanggan?") },
            text = {
                Text("Hapus \"${target.name}\" dari daftar pelanggan? Saldo kasbon saat ini: ${CurrencyFormatter.formatRupiah(target.kasbonBalance)}.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomer(target)
                        deletingCustomer = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCustomer = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun CustomerSummaryBanner(
    customerCount: Int,
    totalKasbon: Long,
    kasbonCustomerCount: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Total Pelanggan",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$customerCount Orang",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
        Surface(
            color = if (totalKasbon > 0L) WarningAmberContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (totalKasbon > 0L) WarningAmber else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.weight(1.3f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Total Kasbon ($kasbonCustomerCount aktif)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = CurrencyFormatter.formatRupiah(totalKasbon),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (totalKasbon > 0L) WarningAmber else SuccessGreen
                )
            }
        }
    }
}

@Composable
private fun EmptyCustomersState(
    onSeedStarterCustomers: () -> Unit,
    onAddCustomer: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.Groups,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = "Belum Ada Data Pelanggan", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tambahkan pelanggan agar dapat mencatat transaksi dengan metode bayar Kasbon.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onSeedStarterCustomers) {
                    Text("Muat Contoh")
                }
                Button(onClick = onAddCustomer) {
                    Text("Tambah Pelanggan")
                }
            }
        }
    }
}

@Composable
private fun CustomerCard(
    customer: CustomerEntity,
    unpaidTxCount: Int,
    customerTxCount: Int,
    canDelete: Boolean,
    onOpenHistory: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenKasbon: () -> Unit
) {
    val hasKasbon = customer.kasbonBalance > 0L || unpaidTxCount > 0
    Card(
        onClick = onOpenHistory,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (hasKasbon) 1.5.dp else 1.dp,
            color = if (hasKasbon) WarningAmber else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_card_${customer.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = customer.name.take(2).uppercase(Locale.getDefault()),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            text = customer.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (customer.phone.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = customer.phone,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (customer.address.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = customer.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit ${customer.name}",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_customer_${customer.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Hapus ${customer.name}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                color = if (hasKasbon) WarningAmberContainer.copy(alpha = 0.6f)
                else SuccessGreenContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Kasbon",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = CurrencyFormatter.formatRupiah(customer.kasbonBalance),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (hasKasbon) WarningAmber else SuccessGreen
                        )
                    }
                    if (hasKasbon) {
                        Button(
                            onClick = onOpenKasbon,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("pick_kasbon_tx_${customer.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (unpaidTxCount > 0) "Transaksi Kasbon ($unpaidTxCount)" else "Transaksi Kasbon"
                            )
                        }
                    } else {
                        Text(
                            text = "Lunas",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = SuccessGreen
                        )
                    }
                }
            }

            Text(
                text = if (customerTxCount > 0) {
                    "$customerTxCount riwayat transaksi • Ketuk kartu untuk melihat detail"
                } else {
                    "Belum ada transaksi • Ketuk kartu untuk lihat riwayat"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
