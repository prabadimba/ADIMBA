package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemeMode
import com.example.data.model.CashierUserEntity
import com.example.data.model.CategoryColorEntity
import com.example.data.model.StoreProfileEntity
import com.example.data.model.UserRole
import com.example.ui.theme.PRODUCT_TAG_PALETTE

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreSettingsSheet(
    storeProfile: StoreProfileEntity,
    categories: List<CategoryColorEntity>,
    cashierUsers: List<CashierUserEntity>,
    onUpdateTheme: (AppThemeMode) -> Unit,
    onSaveProfile: (StoreProfileEntity) -> Unit,
    onSaveCategory: (oldName: String?, newName: String, colorIndex: Int) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onAddCashier: (name: String, username: String, pin: String) -> Unit,
    onDeleteCashier: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeRole = UserRole.fromName(storeProfile.activeRole)
    val isAdmin = activeRole == UserRole.ADMIN
    val canEditStore = activeRole == UserRole.ADMIN || activeRole == UserRole.SO
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var storeName by remember(storeProfile) { mutableStateOf(storeProfile.storeName) }
    var storePhone by remember(storeProfile) { mutableStateOf(storeProfile.storePhone) }
    var storeAddress by remember(storeProfile) { mutableStateOf(storeProfile.storeAddress) }
    var receiptFooter by remember(storeProfile) { mutableStateOf(storeProfile.receiptFooter) }
    var receiptPrefix by remember(storeProfile) { mutableStateOf(storeProfile.receiptPrefix) }
    var adminUsername by remember(storeProfile) { mutableStateOf(storeProfile.adminUsername) }
    var adminPin by remember(storeProfile) { mutableStateOf(storeProfile.adminPin) }
    var soUsername by remember(storeProfile) { mutableStateOf(storeProfile.soUsername) }
    var soPin by remember(storeProfile) { mutableStateOf(storeProfile.soPin) }

    var editingCatOldName by remember { mutableStateOf<String?>(null) }
    var showCatDialog by remember { mutableStateOf(false) }
    var catNameInput by remember { mutableStateOf("") }
    var catColorIdx by remember { mutableIntStateOf(0) }
    var catToDelete by remember { mutableStateOf<String?>(null) }

    var newCashierName by remember { mutableStateOf("") }
    var newCashierUsername by remember { mutableStateOf("") }
    var newCashierPin by remember { mutableStateOf("") }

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Pengaturan Toko",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (isAdmin) "Tampilan, profil nota, kategori warna & akun"
                        else if (canEditStore) "Tampilan & profil nota toko"
                        else "Tampilan aplikasi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup")
                }
            }

            // Theme selector
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Tema Tampilan",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    val currentTheme = AppThemeMode.fromName(storeProfile.themeMode)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = currentTheme == mode,
                                onClick = { onUpdateTheme(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            if (canEditStore) {
                // Store Profile
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Profil Toko & Struk",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedTextField(
                            value = storeName,
                            onValueChange = { storeName = it },
                            label = { Text("Nama Toko") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_store_name"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = storePhone,
                                onValueChange = { storePhone = it },
                                label = { Text("No. Telepon") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = receiptPrefix,
                                onValueChange = { receiptPrefix = it.take(5).uppercase() },
                                label = { Text("Prefix Nota") },
                                singleLine = true,
                                modifier = Modifier.width(120.dp),
                            )
                        }
                        OutlinedTextField(
                            value = storeAddress,
                            onValueChange = { storeAddress = it },
                            label = { Text("Alamat Toko") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = receiptFooter,
                            onValueChange = { receiptFooter = it },
                            label = { Text("Catatan Kaki Struk") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (isAdmin) {
                // Categories & Unique 12-Color Tags
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Palette,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Kategori & Warna Tag",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val used = categories.map { it.colorIndex }.toSet()
                                    val free = PRODUCT_TAG_PALETTE.indices.firstOrNull { it !in used } ?: 0
                                    editingCatOldName = null
                                    catNameInput = ""
                                    catColorIdx = free
                                    showCatDialog = true
                                },
                                modifier = Modifier.testTag("settings_add_category"),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Tambah")
                            }
                        }

                        categories.forEach { cat ->
                            val dotColor = resolveTagColor(cat.colorIndex)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = cat.categoryName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            editingCatOldName = cat.categoryName
                                            catNameInput = cat.categoryName
                                            catColorIdx = cat.colorIndex
                                            showCatDialog = true
                                        },
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Kategori", modifier = Modifier.size(18.dp))
                                    }
                                    if (!cat.categoryName.equals("Lainnya", ignoreCase = true)) {
                                        IconButton(onClick = { catToDelete = cat.categoryName }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Hapus Kategori",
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

                // Credentials & Multi-Cashier Management
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Keamanan PIN & Akun Peran",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = adminUsername,
                                onValueChange = { adminUsername = it },
                                label = { Text("User Admin") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = adminPin,
                                onValueChange = { adminPin = it },
                                label = { Text("PIN Admin") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = soUsername,
                                onValueChange = { soUsername = it },
                                label = { Text("User SO / Gudang") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = soPin,
                                onValueChange = { soPin = it },
                                label = { Text("PIN SO") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Daftar Akun Kasir (${cashierUsers.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        cashierUsers.forEach { cu ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cu.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "@${cu.username} • PIN ${"•".repeat(cu.pin.length.coerceAtLeast(4))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (cashierUsers.size > 1) {
                                        IconButton(onClick = { onDeleteCashier(cu.id) }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Hapus Kasir ${cu.name}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newCashierName,
                                onValueChange = { newCashierName = it },
                                label = { Text("Nama Kasir") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = newCashierUsername,
                                onValueChange = { newCashierUsername = it },
                                label = { Text("Username") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = newCashierPin,
                                onValueChange = { newCashierPin = it },
                                label = { Text("PIN") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier.width(84.dp),
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onAddCashier(newCashierName, newCashierUsername, newCashierPin)
                                newCashierName = ""
                                newCashierUsername = ""
                                newCashierPin = ""
                            },
                            enabled = newCashierName.isNotBlank() && newCashierUsername.isNotBlank() && newCashierPin.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().testTag("settings_add_cashier"),
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tambah Akun Kasir")
                        }
                    }
                }
            }

            if (canEditStore) {
                Button(
                    onClick = {
                        onSaveProfile(
                            storeProfile.copy(
                                storeName = storeName,
                                storePhone = storePhone,
                                storeAddress = storeAddress,
                                receiptFooter = receiptFooter,
                                receiptPrefix = receiptPrefix,
                                adminUsername = adminUsername,
                                adminPin = adminPin,
                                soUsername = soUsername,
                                soPin = soPin,
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_save_button"),
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Simpan Pengaturan")
                }
            }
        }
    }

    if (showCatDialog) {
        val usedByOthers = categories
            .filter {
                !it.categoryName.equals(editingCatOldName ?: "", ignoreCase = true) &&
                    !it.categoryName.equals(catNameInput.trim(), ignoreCase = true)
            }
            .map { ((it.colorIndex % PRODUCT_TAG_PALETTE.size) + PRODUCT_TAG_PALETTE.size) % PRODUCT_TAG_PALETTE.size }
            .toSet()

        AlertDialog(
            onDismissRequest = { showCatDialog = false },
            title = {
                Text(
                    if (editingCatOldName != null) "Edit Kategori" else "Kategori Baru",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = catNameInput,
                        onValueChange = { catNameInput = it },
                        label = { Text("Nama Kategori") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Pilih Warna Unik (12 palet):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PRODUCT_TAG_PALETTE.forEachIndexed { idx, color ->
                            val isUsed = idx in usedByOthers
                            val isSelected = idx == catColorIdx
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isUsed) color.copy(alpha = 0.25f) else color)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .clickable(enabled = !isUsed) { catColorIdx = idx },
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = "Terpilih",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCategory(editingCatOldName, catNameInput, catColorIdx)
                        showCatDialog = false
                    },
                    enabled = catNameInput.isNotBlank(),
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCatDialog = false }) { Text("Batal") }
            },
        )
    }

    if (catToDelete != null) {
        ConfirmDialog(
            title = "Hapus Kategori?",
            message = "Semua produk pada kategori \"$catToDelete\" akan dipindahkan ke kategori \"Lainnya\".",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                onDeleteCategory(catToDelete!!)
                catToDelete = null
            },
            onDismiss = { catToDelete = null },
        )
    }
}
