package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.PaymentMethods
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductUnitEntity
import com.example.data.local.entity.ProductWithUnits
import com.example.data.local.entity.TransactionWithItems
import com.example.data.repository.CheckoutLineInput
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.CurrencyFormatter
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionSheet(
    transactionWithItems: TransactionWithItems?,
    overrideTimestampMillis: Long? = null,
    catalogProducts: List<ProductWithUnits>,
    customers: List<CustomerEntity>,
    onConfirmSaveEdit: (
        transactionId: Long,
        newLines: List<CheckoutLineInput>,
        discountAmount: Long,
        paymentMethod: String,
        cashReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        newCreatedAt: Long
    ) -> Unit,
    onConfirmAddPast: (
        newLines: List<CheckoutLineInput>,
        discountAmount: Long,
        paymentMethod: String,
        cashReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        createdAt: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val isAddMode = transactionWithItems == null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tx = transactionWithItems?.transaction

    val editableLines = remember(transactionWithItems, catalogProducts) {
        val catalogMap = catalogProducts.associateBy { it.product.id }
        mutableStateListOf<EditableTxLine>().apply {
            transactionWithItems?.items?.forEach { oldItem ->
                val catalogMatch = catalogMap[oldItem.productId]
                val product = catalogMatch?.product ?: ProductEntity(
                    id = oldItem.productId,
                    name = oldItem.productName,
                    category = "Lainnya",
                    price = oldItem.unitPrice,
                    stock = 999
                )
                val fallbackUnit = ProductUnitEntity(
                    id = -oldItem.id,
                    productId = oldItem.productId,
                    unitName = oldItem.unitName,
                    price = oldItem.unitPrice,
                    conversionFactor = oldItem.conversionFactor,
                    sortOrder = 0
                )
                val units = catalogMatch?.units ?: listOf(fallbackUnit)
                val matchedUnit = units.firstOrNull {
                    it.unitName.equals(oldItem.unitName, ignoreCase = true)
                } ?: fallbackUnit
                add(
                    EditableTxLine(
                        product = product,
                        availableUnits = if (units.contains(matchedUnit)) units else listOf(matchedUnit) + units,
                        selectedUnit = matchedUnit,
                        quantity = oldItem.quantity.coerceAtLeast(1)
                    )
                )
            }
        }
    }

    var selectedTimestamp by remember(tx, overrideTimestampMillis) {
        mutableLongStateOf(
            overrideTimestampMillis ?: tx?.createdAt ?: (System.currentTimeMillis() - 86_400_000L)
        )
    }
    var selectedCustomerId by remember(tx) { mutableStateOf(tx?.customerId) }
    var customerName by remember(tx) { mutableStateOf(tx?.customerName ?: "") }
    var discountText by remember(tx) {
        mutableStateOf(if ((tx?.discountAmount ?: 0L) > 0L) tx!!.discountAmount.toString() else "")
    }
    var paymentMethod by remember(tx) { mutableStateOf(tx?.paymentMethod ?: PaymentMethods.TUNAI) }
    var cashReceivedText by remember(tx) { mutableStateOf(tx?.cashReceived?.toString() ?: "") }
    var notes by remember(tx) { mutableStateOf(tx?.notes ?: "") }

    var showAddProductPicker by remember { mutableStateOf(false) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showSaveConfirmDialog by remember { mutableStateOf(false) }

    val subtotal = editableLines.sumOf { it.lineTotal }
    val discount = (discountText.filter(Char::isDigit).toLongOrNull() ?: 0L).coerceIn(0L, subtotal)
    val total = (subtotal - discount).coerceAtLeast(0L)
    val cashReceived = cashReceivedText.filter(Char::isDigit).toLongOrNull() ?: 0L
    val change = (cashReceived - total).coerceAtLeast(0L)
    val isCashValid = paymentMethod != PaymentMethods.TUNAI || cashReceived >= total
    val isKasbonValid = paymentMethod != PaymentMethods.KASBON || selectedCustomerId != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .dismissKeyboardOnTap()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAddMode) "Tambah Transaksi Lampau" else "Edit Transaksi (Admin)",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = tx?.receiptNumber ?: "Input riwayat penjualan terdahulu",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedButton(
                    onClick = { showAddProductPicker = true },
                    modifier = Modifier.testTag("edit_tx_add_product_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah Barang")
                }
            }

            // Date & Time Selector Row (Admin can pick past date & time!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("tx_pick_date_button")
                ) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(CurrencyFormatter.formatDateOnly(selectedTimestamp))
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("tx_pick_time_button")
                ) {
                    Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(CurrencyFormatter.formatTimeOnly(selectedTimestamp))
                }
            }

            if (overrideTimestampMillis != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tanggal & waktu transaksi diperbarui ke waktu saat ini.",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (editableLines.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Transaksi minimal memiliki 1 barang. Tekan \"Tambah Barang\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                editableLines.forEachIndexed { idx, line ->
                    EditableTransactionLineCard(
                        index = idx,
                        line = line,
                        onUpdateLine = { editableLines[idx] = it },
                        onRemoveLine = { editableLines.removeAt(idx) }
                    )
                }
            }

            // Customer picker + manual name + discount
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = {
                        customerName = it
                        selectedCustomerId = null
                    },
                    label = { Text("Pelanggan") },
                    placeholder = { Text("Pelanggan Umum") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = discountText,
                    onValueChange = { discountText = it.filter(Char::isDigit) },
                    label = { Text("Diskon (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.9f)
                )
            }

            if (customers.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showCustomerPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (selectedCustomerId != null) {
                            "Pelanggan Terdaftar: $customerName (Ubah)"
                        } else {
                            "Pilih dari Data Pelanggan (Wajib untuk Kasbon)"
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethods.all.forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        label = { Text(PaymentMethods.displayLabel(method)) }
                    )
                }
            }

            if (paymentMethod == PaymentMethods.KASBON) {
                Surface(
                    color = WarningAmberContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (!isKasbonValid) {
                            "Metode Kasbon wajib memilih pelanggan dari Data Pelanggan & status transaksi menjadi Belum Bayar."
                        } else {
                            "Status transaksi metode Kasbon: Belum Bayar (ubah metode bayar ke Tunai/QRIS/Transfer jika transaksi ini dilunasi)."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = WarningAmber,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (paymentMethod == PaymentMethods.TUNAI) {
                OutlinedTextField(
                    value = cashReceivedText,
                    onValueChange = { cashReceivedText = it.filter(Char::isDigit) },
                    label = { Text("Tunai Diterima (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = !isCashValid,
                    supportingText = {
                        if (!isCashValid) {
                            Text("Tunai kurang ${CurrencyFormatter.formatRupiah(total - cashReceived)}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isAddMode) "Total Nota" else "Total Baru",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = CurrencyFormatter.formatRupiah(total),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (paymentMethod == PaymentMethods.TUNAI && isCashValid) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Kembalian", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = CurrencyFormatter.formatRupiah(change),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = { showSaveConfirmDialog = true },
                    enabled = editableLines.isNotEmpty() && isCashValid && isKasbonValid,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("edit_tx_save_button")
                ) {
                    Text(if (isAddMode) "Simpan Nota" else "Simpan Perubahan")
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedTimestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { pickedDate ->
                            val oldCal = Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
                            val newCal = Calendar.getInstance().apply {
                                timeInMillis = pickedDate
                                set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY))
                                set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE))
                                set(Calendar.SECOND, 0)
                            }
                            selectedTimestamp = newCal.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val cal = remember(selectedTimestamp) {
            Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
        }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pilih Waktu Transaksi") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = Calendar.getInstance().apply {
                            timeInMillis = selectedTimestamp
                            set(Calendar.HOUR_OF_DAY, timeState.hour)
                            set(Calendar.MINUTE, timeState.minute)
                            set(Calendar.SECOND, 0)
                        }
                        selectedTimestamp = updated.timeInMillis
                        showTimePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Batal") }
            }
        )
    }

    if (showCustomerPicker) {
        TxCustomerPickerDialog(
            customers = customers,
            onSelectCustomer = { cust ->
                selectedCustomerId = cust.id
                customerName = cust.name
                showCustomerPicker = false
            },
            onDismiss = { showCustomerPicker = false }
        )
    }

    if (showAddProductPicker) {
        TxAddProductPickerDialog(
            catalogProducts = catalogProducts,
            onPickProduct = { item ->
                val defaultUnit = item.defaultUnit
                val existingIdx = editableLines.indexOfFirst {
                    it.product.id == item.product.id && it.selectedUnit.id == defaultUnit.id
                }
                if (existingIdx >= 0) {
                    val current = editableLines[existingIdx]
                    editableLines[existingIdx] = current.copy(quantity = current.quantity + 1)
                } else {
                    editableLines.add(
                        EditableTxLine(
                            product = item.product,
                            availableUnits = item.units,
                            selectedUnit = defaultUnit,
                            quantity = 1
                        )
                    )
                }
                showAddProductPicker = false
            },
            onDismiss = { showAddProductPicker = false }
        )
    }

    if (showSaveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSaveConfirmDialog = false },
            title = {
                Text(if (isAddMode) "Simpan Transaksi Lampau?" else "Simpan Perubahan Transaksi?")
            },
            text = {
                Text(
                    if (isAddMode) {
                        "Transaksi tanggal ${CurrencyFormatter.formatDateTime(selectedTimestamp)} senilai ${CurrencyFormatter.formatRupiah(total)} akan disimpan dan stok barang akan disesuaikan."
                    } else {
                        "Nota ${tx!!.receiptNumber} akan diperbarui dari ${CurrencyFormatter.formatRupiah(tx.totalAmount)} menjadi ${CurrencyFormatter.formatRupiah(total)} dan stok barang akan disesuaikan otomatis."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveConfirmDialog = false
                        val mappedLines = editableLines.map {
                            CheckoutLineInput(
                                product = it.product,
                                unit = it.selectedUnit,
                                quantity = it.quantity
                            )
                        }
                        val resolvedCash = when (paymentMethod) {
                            PaymentMethods.TUNAI -> cashReceived
                            PaymentMethods.KASBON -> 0L
                            else -> total
                        }
                        if (isAddMode) {
                            onConfirmAddPast(
                                mappedLines,
                                discount,
                                paymentMethod,
                                resolvedCash,
                                selectedCustomerId,
                                customerName,
                                notes,
                                selectedTimestamp
                            )
                        } else {
                            onConfirmSaveEdit(
                                tx!!.id,
                                mappedLines,
                                discount,
                                paymentMethod,
                                resolvedCash,
                                selectedCustomerId,
                                customerName,
                                notes,
                                selectedTimestamp
                            )
                        }
                    },
                    modifier = Modifier.testTag("confirm_save_edit_tx_button")
                ) {
                    Text("Ya, Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveConfirmDialog = false }) {
                    Text("Periksa Lagi")
                }
            }
        )
    }
}
