package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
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
import com.example.data.model.EditableTxLineInput
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductWithUnits
import com.example.data.model.TransactionWithItems
import com.example.data.model.UserRole
import com.example.ui.theme.MonoNumberStyle
import com.example.utils.calculateEffectiveDiscount
import com.example.utils.formatDateOnly
import com.example.utils.formatRupiah
import com.example.utils.formatTimeOnly
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditTransactionSheet(
    existingTx: TransactionWithItems?,
    activeRole: UserRole,
    productsWithUnits: List<ProductWithUnits>,
    customers: List<CustomerEntity>,
    onSaveEdit: (
        txId: Long,
        lines: List<EditableTxLineInput>,
        discount: Long,
        method: PaymentMethod,
        cashReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        newCreatedAt: Long?,
    ) -> Unit,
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
    onDismiss: () -> Unit,
) {
    val isAddMode = existingTx == null
    val isAdmin = activeRole == UserRole.ADMIN
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var lines by remember(existingTx) {
        mutableStateOf<List<EditableTxLineInput>>(
            existingTx?.items?.map {
                EditableTxLineInput(
                    productId = it.productId,
                    productName = it.productName,
                    unitName = it.unitName,
                    conversionFactor = maxOf(1, it.conversionFactor),
                    unitPrice = it.unitPrice,
                    quantity = it.quantity,
                )
            } ?: emptyList()
        )
    }

    var txTimestamp by remember(existingTx) {
        mutableLongStateOf(existingTx?.transaction?.createdAt ?: System.currentTimeMillis())
    }
    var selectedCustomerId by remember(existingTx) {
        mutableStateOf(existingTx?.transaction?.customerId)
    }
    var customerName by remember(existingTx) {
        mutableStateOf(existingTx?.transaction?.customerName ?: "")
    }
    var discountInput by remember(existingTx) {
        mutableStateOf(
            existingTx?.transaction?.discountAmount?.takeIf { it > 0L }?.toString() ?: ""
        )
    }
    var isTanpaPersenan by remember(existingTx) { mutableStateOf(false) }
    var paymentMethod by remember(existingTx) {
        mutableStateOf(
            existingTx?.let { PaymentMethod.fromName(it.transaction.paymentMethod) } ?: PaymentMethod.TUNAI
        )
    }
    var cashReceivedInput by remember(existingTx) {
        mutableStateOf(
            existingTx?.transaction?.amountReceived?.takeIf { it > 0L }?.toString() ?: ""
        )
    }
    var notes by remember(existingTx) { mutableStateOf(existingTx?.transaction?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showProductPicker by remember { mutableStateOf(false) }
    var productPickerSearch by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var customerDropdownExpanded by remember { mutableStateOf(false) }

    val subtotal = lines.sumOf { it.unitPrice * it.quantity.toLong() }
    val manualDisc = discountInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val effectiveDiscount = calculateEffectiveDiscount(subtotal, manualDisc, isTanpaPersenan)
    val totalAmount = maxOf(0L, subtotal - effectiveDiscount)
    val cashNum = cashReceivedInput.filter { it.isDigit() }.toLongOrNull() ?: totalAmount

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (isAddMode) "Tambah Transaksi Lampau" else "Edit Nota ${existingTx.transaction.receiptNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Perubahan stok & kasbon disinkronkan otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup")
                }
            }

            if (isAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(formatDateOnly(txTimestamp))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(formatTimeOnly(txTimestamp))
                    }
                }
            }

            // Customer picker
            ExposedDropdownMenuBox(
                expanded = customerDropdownExpanded,
                onExpandedChange = { customerDropdownExpanded = it },
            ) {
                val selectedCustLabel = customers.firstOrNull { it.id == selectedCustomerId }?.name
                    ?: "Pelanggan Umum / Manual"
                OutlinedTextField(
                    value = selectedCustLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Pelanggan Terdaftar") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerDropdownExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = customerDropdownExpanded,
                    onDismissRequest = { customerDropdownExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Pelanggan Umum / Manual") },
                        onClick = {
                            selectedCustomerId = null
                            customerDropdownExpanded = false
                        },
                    )
                    customers.forEach { cust ->
                        DropdownMenuItem(
                            text = { Text("${cust.name} ${if (cust.kasbonBalance > 0) "(Kasbon ${formatRupiah(cust.kasbonBalance)})" else ""}") },
                            onClick = {
                                selectedCustomerId = cust.id
                                customerName = cust.name
                                customerDropdownExpanded = false
                            },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = customerName,
                onValueChange = { customerName = it },
                label = { Text("Nama di Struk") },
                placeholder = { Text("Pelanggan Umum") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Items Header + Add button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Daftar Barang (${lines.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(
                    onClick = { showProductPicker = true },
                    modifier = Modifier.testTag("edit_tx_add_product"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah Barang")
                }
            }

            lines.forEachIndexed { idx, line ->
                val matchedProd = productsWithUnits.firstOrNull { it.product.id == line.productId }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = line.productName,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    lines = lines.filterIndexed { i, _ -> i != idx }
                                },
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Hapus Baris",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        if (matchedProd != null && matchedProd.units.size > 1) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                matchedProd.units.forEach { u ->
                                    FilterChip(
                                        selected = u.unitName.equals(line.unitName, ignoreCase = true),
                                        onClick = {
                                            lines = lines.mapIndexed { i, cur ->
                                                if (i == idx) {
                                                    cur.copy(
                                                        unitName = u.unitName,
                                                        conversionFactor = maxOf(1, u.conversionFactor),
                                                        unitPrice = u.price,
                                                    )
                                                } else cur
                                            }
                                        },
                                        label = { Text("${u.unitName} (${formatRupiah(u.price)})") },
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${line.unitName} × ${formatRupiah(line.unitPrice)}",
                                style = MonoNumberStyle.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (line.quantity > 1) {
                                            lines = lines.mapIndexed { i, c ->
                                                if (i == idx) c.copy(quantity = c.quantity - 1) else c
                                            }
                                        } else {
                                            lines = lines.filterIndexed { i, _ -> i != idx }
                                        }
                                    },
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Kurangi")
                                }
                                Text(
                                    text = line.quantity.toString(),
                                    style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                )
                                IconButton(
                                    onClick = {
                                        lines = lines.mapIndexed { i, c ->
                                            if (i == idx) c.copy(quantity = c.quantity + 1) else c
                                        }
                                    },
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Tambah")
                                }
                            }
                        }
                    }
                }
            }

            // Discount
            OutlinedTextField(
                value = if (isTanpaPersenan) effectiveDiscount.toString() else discountInput,
                onValueChange = {
                    if (!isTanpaPersenan) discountInput = it.filter { ch -> ch.isDigit() }
                },
                enabled = !isTanpaPersenan,
                label = { Text("Diskon (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { isTanpaPersenan = !isTanpaPersenan },
            ) {
                Checkbox(checked = isTanpaPersenan, onCheckedChange = { isTanpaPersenan = it })
                Text("Diskon Tanpa Persenan (9% dibulatkan ke bawah)", style = MaterialTheme.typography.bodySmall)
            }

            // Payment Method
            Text("Metode Pembayaran", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentMethod.ALL.forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        label = { Text(method.displayLabel) },
                    )
                }
            }

            if (paymentMethod == PaymentMethod.TUNAI) {
                OutlinedTextField(
                    value = cashReceivedInput,
                    onValueChange = { cashReceivedInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Uang Tunai Diterima (kosong = uang pas)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan Internal (Opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Total Akhir", fontWeight = FontWeight.Bold)
                    Text(
                        formatRupiah(totalAmount),
                        style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Button(
                onClick = {
                    if (lines.isEmpty()) {
                        validationError = "Minimal pilih 1 barang"
                        return@Button
                    }
                    if (paymentMethod == PaymentMethod.KASBON && selectedCustomerId == null) {
                        validationError = "Metode Kasbon wajib memilih pelanggan terdaftar"
                        return@Button
                    }
                    if (paymentMethod == PaymentMethod.TUNAI && cashNum < totalAmount) {
                        validationError = "Uang tunai kurang dari total bayar"
                        return@Button
                    }
                    validationError = null
                    if (isAddMode) {
                        onAddPastTransaction(
                            lines,
                            effectiveDiscount,
                            paymentMethod,
                            cashNum,
                            selectedCustomerId,
                            customerName,
                            notes,
                            txTimestamp,
                        )
                    } else {
                        onSaveEdit(
                            existingTx.transaction.id,
                            lines,
                            effectiveDiscount,
                            paymentMethod,
                            cashNum,
                            selectedCustomerId,
                            customerName,
                            notes,
                            if (isAdmin) txTimestamp else null,
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("edit_tx_save_button"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isAddMode) "Simpan Transaksi Lampau" else "Simpan Perubahan Nota")
            }
        }
    }

    if (showProductPicker) {
        val filtered = productsWithUnits.filter {
            productPickerSearch.isBlank() ||
                it.product.name.contains(productPickerSearch, ignoreCase = true) ||
                it.product.sku.contains(productPickerSearch, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { showProductPicker = false },
            title = { Text("Pilih Barang", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = productPickerSearch,
                        onValueChange = { productPickerSearch = it },
                        label = { Text("Cari nama / SKU...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.product.id }) { pw ->
                            val u = pw.units.first()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val existingIdx = lines.indexOfFirst {
                                            it.productId == pw.product.id && it.unitName == u.unitName
                                        }
                                        lines = if (existingIdx >= 0) {
                                            lines.mapIndexed { i, c ->
                                                if (i == existingIdx) c.copy(quantity = c.quantity + 1) else c
                                            }
                                        } else {
                                            lines + EditableTxLineInput(
                                                productId = pw.product.id,
                                                productName = pw.product.name,
                                                unitName = u.unitName,
                                                conversionFactor = maxOf(1, u.conversionFactor),
                                                unitPrice = u.price,
                                                quantity = 1,
                                            )
                                        }
                                        showProductPicker = false
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(pw.product.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(formatRupiah(u.price), style = MonoNumberStyle)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProductPicker = false }) { Text("Tutup") }
            },
        )
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = txTimestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { pickedDate ->
                            val oldCal = Calendar.getInstance().apply { timeInMillis = txTimestamp }
                            val newCal = Calendar.getInstance().apply {
                                timeInMillis = pickedDate
                                set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY))
                                set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE))
                            }
                            txTimestamp = newCal.timeInMillis
                        }
                        showDatePicker = false
                    },
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            },
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = txTimestamp }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pilih Jam") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        cal.set(Calendar.HOUR_OF_DAY, timeState.hour)
                        cal.set(Calendar.MINUTE, timeState.minute)
                        txTimestamp = cal.timeInMillis
                        showTimePicker = false
                    },
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Batal") }
            },
        )
    }
}
