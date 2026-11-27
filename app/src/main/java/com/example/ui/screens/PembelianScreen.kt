package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.ProductWithUnits
import com.example.data.model.PurchaseLineInput
import com.example.data.model.PurchaseWithItems
import com.example.ui.components.ConfirmDialog
import com.example.ui.theme.MonoNumberStyle
import com.example.utils.formatDateOnly
import com.example.utils.formatRupiah
import com.example.utils.saveCompressedImageFromUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class PurchaseDraftLine(
    val pw: ProductWithUnits,
    val unitIndex: Int,
    val unitCostText: String,
    val quantity: Int,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PembelianScreen(
    purchasesWithItems: List<PurchaseWithItems>,
    productsWithUnits: List<ProductWithUnits>,
    onCreatePurchase: (
        supplierName: String,
        createdAt: Long,
        notes: String,
        lines: List<PurchaseLineInput>,
        invoiceImagePath: String,
        onComplete: () -> Unit,
    ) -> Unit,
    onDeletePurchase: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showCreateSheet by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<PurchaseWithItems?>(null) }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }

    val totalPurchases = remember(purchasesWithItems) {
        purchasesWithItems.sumOf { it.purchase.totalAmount }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            "Total Pembelian / Restock",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            formatRupiah(totalPurchases),
                            style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    Icon(
                        Icons.Filled.LocalShipping,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            if (purchasesWithItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Belum ada catatan pembelian", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Buat PO / restock barang dari supplier agar stok produk bertambah otomatis.",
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
                    items(purchasesWithItems, key = { it.purchase.id }) { item ->
                        val p = item.purchase
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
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
                                        text = p.purchaseNumber,
                                        style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = formatDateOnly(p.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(p.supplierName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                item.items.forEach { line ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            "• ${line.productName} (${line.quantity} ${line.unitName})",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(formatRupiah(line.lineTotal), style = MonoNumberStyle.copy(fontSize = 12.sp))
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (p.invoiceImagePath.isNotBlank() && File(p.invoiceImagePath).exists()) {
                                            OutlinedButton(onClick = { previewPhotoPath = p.invoiceImagePath }) {
                                                Icon(Icons.Filled.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Foto Nota")
                                            }
                                        }
                                        Text(
                                            formatRupiah(p.totalAmount),
                                            style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 14.sp),
                                        )
                                    }
                                    IconButton(onClick = { deleteCandidate = item }) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Hapus PO ${p.purchaseNumber}",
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

        FloatingActionButton(
            onClick = { showCreateSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("pembelian_fab_add"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Buat Pembelian Baru")
        }
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var supplierName by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var purchaseDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var invoicePath by remember { mutableStateOf("") }
        val lines = remember { mutableStateListOf<PurchaseDraftLine>() }
        var showProductPicker by remember { mutableStateOf(false) }
        var productSearch by remember { mutableStateOf("") }
        var showDatePicker by remember { mutableStateOf(false) }

        val photoPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            saveCompressedImageFromUri(context, uri, "invoice")
                        }
                    }.onSuccess { invoicePath = it }
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Buat Pembelian / Restock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = { showCreateSheet = false }) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup")
                    }
                }

                OutlinedTextField(
                    value = supplierName,
                    onValueChange = { supplierName = it },
                    label = { Text("Nama Supplier / Grosir") },
                    placeholder = { Text("Supplier Umum") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("purchase_supplier_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(formatDateOnly(purchaseDate))
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (invoicePath.isNotBlank()) "Ganti Foto" else "Foto Faktur")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Barang Restock (${lines.size})", fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = { showProductPicker = true },
                        modifier = Modifier.testTag("purchase_pick_product"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pilih Produk")
                    }
                }

                lines.forEachIndexed { idx, line ->
                    val unit = line.pw.units.getOrElse(line.unitIndex) { line.pw.units.first() }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(line.pw.product.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                IconButton(onClick = { lines.removeAt(idx) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (line.pw.units.size > 1) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    line.pw.units.forEachIndexed { uIdx, u ->
                                        FilterChip(
                                            selected = uIdx == line.unitIndex,
                                            onClick = {
                                                lines[idx] = line.copy(
                                                    unitIndex = uIdx,
                                                    unitCostText = u.purchasePrice.toString(),
                                                )
                                            },
                                            label = { Text(u.unitName) },
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = line.unitCostText,
                                    onValueChange = { v ->
                                        lines[idx] = line.copy(unitCostText = v.filter { it.isDigit() })
                                    },
                                    label = { Text("Harga Beli / ${unit.unitName}") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (line.quantity > 1) lines[idx] = line.copy(quantity = line.quantity - 1)
                                        },
                                    ) { Icon(Icons.Filled.Remove, contentDescription = "Kurang") }
                                    Text(line.quantity.toString(), style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
                                    IconButton(
                                        onClick = { lines[idx] = line.copy(quantity = line.quantity + 1) },
                                    ) { Icon(Icons.Filled.Add, contentDescription = "Tambah") }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Pembelian") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                val draftTotal = lines.sumOf {
                    (it.unitCostText.toLongOrNull() ?: 0L) * it.quantity.toLong()
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Total Pembelian", fontWeight = FontWeight.Bold)
                        Text(formatRupiah(draftTotal), style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold))
                    }
                }

                Button(
                    onClick = {
                        val payload = lines.map { d ->
                            val u = d.pw.units.getOrElse(d.unitIndex) { d.pw.units.first() }
                            PurchaseLineInput(
                                product = d.pw.product,
                                unitName = u.unitName,
                                conversionFactor = maxOf(1, u.conversionFactor),
                                unitCost = d.unitCostText.toLongOrNull() ?: 0L,
                                quantity = d.quantity,
                            )
                        }
                        onCreatePurchase(
                            supplierName,
                            purchaseDate,
                            notes,
                            payload,
                            invoicePath,
                        ) { showCreateSheet = false }
                    },
                    enabled = lines.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("purchase_save_button"),
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Simpan Pembelian & Tambah Stok", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (showProductPicker) {
            val filteredProds = productsWithUnits.filter {
                productSearch.isBlank() || it.product.name.contains(productSearch, ignoreCase = true)
            }
            AlertDialog(
                onDismissRequest = { showProductPicker = false },
                title = { Text("Pilih Produk Restock", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = productSearch,
                            onValueChange = { productSearch = it },
                            label = { Text("Cari produk...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredProds, key = { it.product.id }) { pw ->
                                val u = pw.units.first()
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            lines.add(
                                                PurchaseDraftLine(
                                                    pw = pw,
                                                    unitIndex = 0,
                                                    unitCostText = u.purchasePrice.toString(),
                                                    quantity = 1,
                                                )
                                            )
                                            showProductPicker = false
                                        },
                                ) {
                                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(pw.product.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                        Text("${u.unitName} • Beli ${formatRupiah(u.purchasePrice)}", style = MaterialTheme.typography.labelSmall)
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
            val dateState = rememberDatePickerState(initialSelectedDateMillis = purchaseDate)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            dateState.selectedDateMillis?.let { purchaseDate = it }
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
    }

    if (previewPhotoPath != null) {
        AlertDialog(
            onDismissRequest = { previewPhotoPath = null },
            title = { Text("Foto Nota Pembelian", fontWeight = FontWeight.Bold) },
            text = {
                AsyncImage(
                    model = File(previewPhotoPath!!),
                    contentDescription = "Foto Faktur Supplier",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            },
            confirmButton = {
                TextButton(onClick = { previewPhotoPath = null }) { Text("Tutup") }
            },
        )
    }

    if (deleteCandidate != null) {
        ConfirmDialog(
            title = "Hapus Catatan Pembelian?",
            message = "PO ${deleteCandidate!!.purchase.purchaseNumber} akan dihapus dan stok barang dikurangi kembali.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                onDeletePurchase(deleteCandidate!!.purchase.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null },
        )
    }
}
