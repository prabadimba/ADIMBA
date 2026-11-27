package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerEntity
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionWithItems
import com.example.data.model.UserRole
import com.example.ui.components.AlphabetFilterBar
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.TransactionStatusBadge
import com.example.ui.components.formatConciseTransactionSummary
import com.example.ui.components.matchesAlphabetFilter
import com.example.ui.theme.LocalAdimbaColors
import com.example.ui.theme.MonoNumberStyle
import com.example.utils.formatDateTime
import com.example.utils.formatRupiah

@Composable
fun PelangganScreen(
    activeRole: UserRole,
    customers: List<CustomerEntity>,
    transactionsWithItems: List<TransactionWithItems>,
    onSaveCustomer: (
        existingId: Long?,
        name: String,
        phone: String,
        address: String,
        kasbonBalance: Long,
        notes: String,
    ) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onPayKasbon: (customerId: Long, paidAmount: Long) -> Unit,
    onSeedStarterCustomers: () -> Unit,
    onShowReceipt: (TransactionWithItems) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAdmin = activeRole == UserRole.ADMIN
    val adimbaColors = LocalAdimbaColors.current

    var searchQuery by remember { mutableStateOf("") }
    var onlyWithKasbon by remember { mutableStateOf(false) }
    var alphaFilter by remember { mutableStateOf("Semua") }

    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var payKasbonCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var historyCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<CustomerEntity?>(null) }

    val totalKasbon = remember(customers) { customers.sumOf { maxOf(0L, it.kasbonBalance) } }
    val filtered = remember(customers, searchQuery, onlyWithKasbon, alphaFilter) {
        customers.filter { c ->
            val qMatch = searchQuery.isBlank() ||
                c.name.contains(searchQuery, ignoreCase = true) ||
                c.phone.contains(searchQuery, ignoreCase = true)
            val kMatch = !onlyWithKasbon || c.kasbonBalance > 0L
            val aMatch = matchesAlphabetFilter(c.name, alphaFilter)
            qMatch && kMatch && aMatch
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Total Pelanggan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${customers.size} Orang", style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 15.sp))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (totalKasbon > 0L) adimbaColors.warningContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Total Piutang Kasbon", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            formatRupiah(totalKasbon),
                            style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 15.sp),
                            color = if (totalKasbon > 0L) adimbaColors.warning else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama / No. HP...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Hapus")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("pelanggan_search_input"),
                )
                FilterChip(
                    selected = onlyWithKasbon,
                    onClick = { onlyWithKasbon = !onlyWithKasbon },
                    label = { Text("Kasbon Saja") },
                    modifier = Modifier.testTag("pelanggan_filter_kasbon"),
                )
            }

            AlphabetFilterBar(
                selectedLetter = alphaFilter,
                onSelectLetter = { alphaFilter = it },
            )

            if (customers.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Daftar Pelanggan Kosong", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Tambahkan pelanggan terdaftar untuk mencatat transaksi Kasbon/hutang.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = onSeedStarterCustomers, modifier = Modifier.testTag("pelanggan_seed_button")) {
                            Text("Muat Contoh Pelanggan")
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(filtered, key = { it.id }) { cust ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(8.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            listOfNotNull(
                                                cust.phone.takeIf { it.isNotBlank() },
                                                cust.address.takeIf { it.isNotBlank() },
                                            ).joinToString(" • ").ifEmpty { "Tanpa info kontak" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingCustomer = cust
                                            showEditDialog = true
                                        },
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit ${cust.name}", modifier = Modifier.size(18.dp))
                                    }
                                    if (isAdmin) {
                                        IconButton(onClick = { deleteCandidate = cust }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Hapus ${cust.name}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        color = if (cust.kasbonBalance > 0L) adimbaColors.warningContainer else adimbaColors.successContainer,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = if (cust.kasbonBalance > 0L) "Kasbon: ${formatRupiah(cust.kasbonBalance)}" else "Lunas (Rp 0)",
                                            style = MonoNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                            color = if (cust.kasbonBalance > 0L) adimbaColors.warning else adimbaColors.success,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { historyCustomer = cust }) {
                                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Histori")
                                        }
                                        if (cust.kasbonBalance > 0L) {
                                            Button(
                                                onClick = { payKasbonCustomer = cust },
                                                modifier = Modifier.testTag("pelanggan_pay_${cust.id}"),
                                            ) {
                                                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Bayar")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingCustomer = null
                showEditDialog = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("pelanggan_fab_add"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Tambah Pelanggan")
        }
    }

    if (showEditDialog) {
        var name by remember(editingCustomer) { mutableStateOf(editingCustomer?.name ?: "") }
        var phone by remember(editingCustomer) { mutableStateOf(editingCustomer?.phone ?: "") }
        var address by remember(editingCustomer) { mutableStateOf(editingCustomer?.address ?: "") }
        var kasbonText by remember(editingCustomer) {
            mutableStateOf(editingCustomer?.kasbonBalance?.toString() ?: "0")
        }
        var notes by remember(editingCustomer) { mutableStateOf(editingCustomer?.notes ?: "") }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = {
                Text(if (editingCustomer != null) "Edit Pelanggan" else "Pelanggan Baru", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Pelanggan *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("customer_name_input"),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("No. HP / WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Alamat") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (isAdmin || editingCustomer == null) {
                        OutlinedTextField(
                            value = kasbonText,
                            onValueChange = { kasbonText = it.filter { c -> c.isDigit() } },
                            label = { Text("Saldo Kasbon Awal (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Catatan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomer(
                            editingCustomer?.id,
                            name,
                            phone,
                            address,
                            kasbonText.toLongOrNull() ?: (editingCustomer?.kasbonBalance ?: 0L),
                            notes,
                        )
                        showEditDialog = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("customer_save_button"),
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Batal") }
            },
        )
    }

    if (payKasbonCustomer != null) {
        val cust = payKasbonCustomer!!
        var payInput by remember(cust) { mutableStateOf(cust.kasbonBalance.toString()) }
        val amount = payInput.filter { it.isDigit() }.toLongOrNull() ?: 0L

        AlertDialog(
            onDismissRequest = { payKasbonCustomer = null },
            title = { Text("Bayar Kasbon - ${cust.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Sisa Hutang Kasbon: ${formatRupiah(cust.kasbonBalance)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = payInput,
                        onValueChange = { payInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Nominal Pembayaran (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("kasbon_pay_amount_input"),
                    )
                    OutlinedButton(
                        onClick = { payInput = cust.kasbonBalance.toString() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Lunasi Penuh (${formatRupiah(cust.kasbonBalance)})")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (amount > 0L) {
                            onPayKasbon(cust.id, amount)
                        }
                        payKasbonCustomer = null
                    },
                    enabled = amount > 0L,
                    modifier = Modifier.testTag("kasbon_pay_confirm"),
                ) { Text("Catat Bayar") }
            },
            dismissButton = {
                TextButton(onClick = { payKasbonCustomer = null }) { Text("Batal") }
            },
        )
    }

    if (historyCustomer != null) {
        val cust = historyCustomer!!
        var onlyUnpaid by remember { mutableStateOf(false) }
        val custTxs = transactionsWithItems.filter { tx ->
            (tx.transaction.customerId == cust.id || tx.transaction.customerName.equals(cust.name, ignoreCase = true)) &&
                (!onlyUnpaid || TransactionStatus.fromName(tx.transaction.status) == TransactionStatus.UNPAID)
        }
        AlertDialog(
            onDismissRequest = { historyCustomer = null },
            title = { Text("Histori Belanja - ${cust.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !onlyUnpaid, onClick = { onlyUnpaid = false }, label = { Text("Semua") })
                        FilterChip(selected = onlyUnpaid, onClick = { onlyUnpaid = true }, label = { Text("Kasbon Belum Lunas") })
                    }
                    if (custTxs.isEmpty()) {
                        Text("Belum ada transaksi untuk pelanggan ini.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(custTxs, key = { it.transaction.id }) { tx ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            historyCustomer = null
                                            onShowReceipt(tx)
                                        },
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(tx.transaction.receiptNumber, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                            TransactionStatusBadge(TransactionStatus.fromName(tx.transaction.status))
                                        }
                                        Text(formatConciseTransactionSummary(tx), style = MaterialTheme.typography.bodySmall)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(formatDateTime(tx.transaction.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(formatRupiah(tx.transaction.totalAmount), style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { historyCustomer = null }) { Text("Tutup") }
            },
        )
    }

    if (deleteCandidate != null) {
        ConfirmDialog(
            title = "Hapus Pelanggan?",
            message = "Data pelanggan \"${deleteCandidate!!.name}\" akan dihapus permanen.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                onDeleteCustomer(deleteCandidate!!.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
    }
}
