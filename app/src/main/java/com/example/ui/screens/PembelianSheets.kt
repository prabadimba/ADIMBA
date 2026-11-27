package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductUnitEntity
import com.example.data.local.entity.ProductWithUnits
import com.example.data.repository.PurchaseLineInput
import com.example.ui.components.dismissKeyboardOnTap
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.util.CurrencyFormatter
import com.example.util.ProductImageHelper
import kotlinx.coroutines.launch
import java.io.File

internal data class RestockDraftLine(
    val product: ProductEntity,
    val units: List<ProductUnitEntity>,
    val selectedUnit: ProductUnitEntity,
    val defaultUnitName: String,
    val stockScale: Int,
    val manualFactorText: String,
    val unitCostText: String,
    val quantity: Int
) {
    val effectiveFactor: Int
        get() = (manualFactorText.filter(Char::isDigit).toIntOrNull() ?: selectedUnit.conversionFactor)
            .coerceAtLeast(1)
    val unitCost: Long get() = unitCostText.filter(Char::isDigit).toLongOrNull() ?: 0L
    val addedStockBase: Int get() = quantity * effectiveFactor
    val lineTotal: Long get() = unitCost * quantity
}

@Composable
internal fun PurchaseInvoicePreviewDialog(
    invoicePath: String,
    onDismiss: () -> Unit
) {
    val file = remember(invoicePath) { File(invoicePath).takeIf { it.exists() } }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Foto / Bukti Faktur",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup pratinjau faktur")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (file != null) {
                    AsyncImage(
                        model = file,
                        contentDescription = "Bukti faktur pembelian",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreatePurchaseSheet(
    catalogProducts: List<ProductWithUnits>,
    onSave: (
        supplierName: String,
        createdAt: Long,
        notes: String,
        lines: List<PurchaseLineInput>,
        invoiceImagePath: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var supplierName by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var invoiceImagePath by remember { mutableStateOf("") }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }
    val draftLines = remember { mutableStateListOf<RestockDraftLine>() }

    val invoicePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = ProductImageHelper.copyInvoiceImageToInternalStorage(context, uri)
                if (savedPath != null) {
                    invoiceImagePath = savedPath
                }
            }
        }
    }

    val totalAmount = draftLines.sumOf { it.lineTotal }
    val totalAddedQty = draftLines.sumOf { it.quantity }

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
                Text(
                    text = "Catat Pembelian / Restock",
                    style = MaterialTheme.typography.headlineSmall
                )
                OutlinedButton(
                    onClick = { showProductPicker = true },
                    modifier = Modifier.testTag("restock_pick_product_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pilih Barang")
                }
            }

            OutlinedTextField(
                value = supplierName,
                onValueChange = { supplierName = it },
                label = { Text("Nama Supplier / Grosir") },
                placeholder = { Text("Supplier Umum") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("restock_supplier_input")
            )

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tanggal Pembelian: ${CurrencyFormatter.formatDateOnly(selectedDateMillis)}")
            }

            if (draftLines.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tekan \"Pilih Barang\" untuk menambahkan barang yang akan direstock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                draftLines.forEachIndexed { idx, line ->
                    RestockDraftLineCard(
                        line = line,
                        onUpdateLine = { draftLines[idx] = it },
                        onRemoveLine = { draftLines.removeAt(idx) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan Pembelian") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Photo / Proof of Invoice Picker
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val pickedFile = remember(invoiceImagePath) {
                        invoiceImagePath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .clickable {
                                invoicePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("pick_purchase_invoice_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (pickedFile != null) {
                            AsyncImage(
                                model = pickedFile,
                                contentDescription = "Foto bukti faktur",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = "Tambah foto bukti faktur",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Foto / Bukti Faktur",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Opsional. Lampirkan foto nota/faktur dari supplier.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    invoicePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Text(if (invoiceImagePath.isBlank()) "Pilih Bukti" else "Ganti Bukti")
                            }
                            if (invoiceImagePath.isNotBlank()) {
                                TextButton(
                                    onClick = { invoiceImagePath = "" },
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Text("Hapus")
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Total Pembelian", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "${draftLines.size} barang ($totalAddedQty qty)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessGreen
                        )
                    }
                    Text(
                        text = CurrencyFormatter.formatRupiah(totalAmount),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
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
                    onClick = {
                        onSave(
                            supplierName,
                            selectedDateMillis,
                            notes,
                            draftLines.map {
                                PurchaseLineInput(
                                    product = it.product,
                                    unitName = it.selectedUnit.unitName,
                                    conversionFactor = it.effectiveFactor,
                                    unitCost = it.unitCost,
                                    quantity = it.quantity
                                )
                            },
                            invoiceImagePath
                        )
                    },
                    enabled = draftLines.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_purchase_button")
                ) {
                    Text("Simpan Restock")
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { selectedDateMillis = it }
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

    if (showProductPicker) {
        RestockProductPickerDialog(
            catalogProducts = catalogProducts,
            onPickProduct = { item ->
                val u = item.defaultUnit
                draftLines.add(
                    RestockDraftLine(
                        product = item.product,
                        units = item.units,
                        selectedUnit = u,
                        defaultUnitName = u.unitName,
                        stockScale = item.product.stockScale.coerceAtLeast(1),
                        manualFactorText = u.conversionFactor.toString(),
                        unitCostText = (u.price * 8 / 10).toString(),
                        quantity = 1
                    )
                )
                showProductPicker = false
            },
            onDismiss = { showProductPicker = false }
        )
    }
}

@Composable
private fun RestockDraftLineCard(
    line: RestockDraftLine,
    onUpdateLine: (RestockDraftLine) -> Unit,
    onRemoveLine: () -> Unit
) {
    var unitExpanded by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = line.product.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRemoveLine,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Hapus baris",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { unitExpanded = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = line.selectedUnit.unitName,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = unitExpanded,
                        onDismissRequest = { unitExpanded = false }
                    ) {
                        line.units.forEachIndexed { uIdx, u ->
                            val defaultFactor = line.units.firstOrNull()?.conversionFactor ?: line.stockScale
                            val label = if (uIdx == 0) {
                                "${u.unitName} (Default / Stok Dasar)"
                            } else {
                                "${u.unitName} (${CurrencyFormatter.formatUnitRelation(u.conversionFactor, defaultFactor, u.unitName, line.defaultUnitName)})"
                            }
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    onUpdateLine(
                                        line.copy(
                                            selectedUnit = u,
                                            manualFactorText = u.conversionFactor.toString()
                                        )
                                    )
                                    unitExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (line.quantity > 1) onUpdateLine(line.copy(quantity = line.quantity - 1))
                        },
                        enabled = line.quantity > 1
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Kurangi")
                    }
                    Text(
                        text = line.quantity.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    IconButton(
                        onClick = { onUpdateLine(line.copy(quantity = line.quantity + 1)) }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Tambah")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = line.manualFactorText,
                    onValueChange = { v ->
                        onUpdateLine(line.copy(manualFactorText = v.filter(Char::isDigit)))
                    },
                    label = { Text("Konversi/Unit") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = line.unitCostText,
                    onValueChange = { v ->
                        onUpdateLine(line.copy(unitCostText = v.filter(Char::isDigit)))
                    },
                    label = { Text("Harga Beli/${line.selectedUnit.unitName} (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1.3f)
                )
            }

            val addedDefaultFormatted = CurrencyFormatter.formatStockAmount(
                line.addedStockBase,
                line.stockScale
            )
            Text(
                text = "+$addedDefaultFormatted ${line.defaultUnitName} • Subtotal: ${CurrencyFormatter.formatRupiah(line.lineTotal)}",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = SuccessGreen
            )
        }
    }
}

@Composable
private fun RestockProductPickerDialog(
    catalogProducts: List<ProductWithUnits>,
    onPickProduct: (ProductWithUnits) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(catalogProducts, searchQuery) {
        val q = searchQuery.trim()
        catalogProducts.filter {
            q.isEmpty() || it.product.name.contains(q, ignoreCase = true) ||
                it.product.sku.contains(q, ignoreCase = true)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Barang untuk Restock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari barang…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.product.id }) { item ->
                        val u = item.defaultUnit
                        Surface(
                            onClick = { onPickProduct(item) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.product.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "Stok saat ini: ${CurrencyFormatter.formatStockAmount(item.product.stock, item.product.stockScale)} ${u.unitName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CurrencyFormatter.formatRupiah(u.price),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
