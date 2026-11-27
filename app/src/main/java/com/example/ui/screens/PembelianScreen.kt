package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.entity.ProductWithUnits
import com.example.data.local.entity.PurchaseWithItems
import com.example.data.repository.PurchaseLineInput
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.util.CurrencyFormatter
import java.io.File

@Composable
fun PembelianScreen(
    purchases: List<PurchaseWithItems>,
    catalogProducts: List<ProductWithUnits>,
    onCreatePurchase: (
        supplierName: String,
        createdAt: Long,
        notes: String,
        lines: List<PurchaseLineInput>,
        invoiceImagePath: String
    ) -> Unit,
    onDeletePurchase: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateSheet by remember { mutableStateOf(false) }
    var deletingPurchase by remember { mutableStateOf<PurchaseWithItems?>(null) }
    var previewInvoicePath by remember { mutableStateOf<String?>(null) }

    val totalSpend = remember(purchases) { purchases.sumOf { it.purchase.totalAmount } }
    val catalogMap = remember(catalogProducts) { catalogProducts.associateBy { it.product.id } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_purchase_fab")
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Catat Pembelian Restock")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total Pembelian Restock",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = CurrencyFormatter.formatRupiah(totalSpend),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        color = SuccessGreenContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${purchases.size} PO",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = SuccessGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (purchases.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Belum Ada Pembelian Restock",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Catat kulakan / restock dari supplier agar stok barang bertambah otomatis sesuai konversi satuan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(purchases, key = { it.purchase.id }) { po ->
                        PurchaseOrderCard(
                            po = po,
                            catalogMap = catalogMap,
                            onPreviewInvoice = { previewInvoicePath = it },
                            onDelete = { deletingPurchase = po }
                        )
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreatePurchaseSheet(
            catalogProducts = catalogProducts,
            onSave = { supplier, dateMillis, notes, lines, invoiceImagePath ->
                onCreatePurchase(supplier, dateMillis, notes, lines, invoiceImagePath)
                showCreateSheet = false
            },
            onDismiss = { showCreateSheet = false }
        )
    }

    previewInvoicePath?.let { path ->
        PurchaseInvoicePreviewDialog(
            invoicePath = path,
            onDismiss = { previewInvoicePath = null }
        )
    }

    deletingPurchase?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingPurchase = null },
            title = { Text("Hapus Pembelian Restock?") },
            text = {
                Text("${target.purchase.purchaseNumber} akan dihapus dan penambahan stok dari pembelian ini akan dikurangi kembali.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePurchase(target.purchase.id)
                        deletingPurchase = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPurchase = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun PurchaseOrderCard(
    po: PurchaseWithItems,
    catalogMap: Map<Long, ProductWithUnits>,
    onPreviewInvoice: (String) -> Unit,
    onDelete: () -> Unit
) {
    val totalAddedItems = remember(po.items) { po.items.sumOf { it.quantity } }
    val invoiceFile = remember(po.purchase.invoiceImagePath) {
        po.purchase.invoiceImagePath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = po.purchase.purchaseNumber,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    color = SuccessGreenContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "+$totalAddedItems Qty Masuk",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SuccessGreen,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "Supplier: ${po.purchase.supplierName}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = CurrencyFormatter.formatDateTime(po.purchase.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            po.items.forEach { item ->
                val catalogItem = catalogMap[item.productId]
                val scale = catalogItem?.product?.stockScale ?: 1
                val defaultName = catalogItem?.defaultUnit?.unitName ?: item.unitName
                val addedDefault = CurrencyFormatter.formatStockAmount(
                    item.quantity * item.conversionFactor,
                    scale
                )
                Text(
                    text = "• ${item.productName}: ${item.quantity} ${item.unitName} (+$addedDefault $defaultName) @ ${CurrencyFormatter.formatRupiah(item.unitCost)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
            if (invoiceFile != null) {
                Surface(
                    onClick = { onPreviewInvoice(po.purchase.invoiceImagePath) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("view_purchase_invoice_${po.purchase.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = invoiceFile,
                            contentDescription = "Foto bukti faktur ${po.purchase.purchaseNumber}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bukti Faktur Supplier",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Ketuk untuk memperbesar foto faktur",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Receipt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total: ${CurrencyFormatter.formatRupiah(po.purchase.totalAmount)}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Hapus ${po.purchase.purchaseNumber}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
