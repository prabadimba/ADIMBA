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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CashierUserEntity
import com.example.data.local.entity.CategoryColorEntity
import com.example.data.local.entity.StoreProfileEntity
import com.example.data.local.entity.UserRole
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.ProductTagPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreSettingsSheet(
    currentProfile: StoreProfileEntity,
    activeRole: UserRole,
    managedCategories: List<CategoryColorEntity> = emptyList(),
    cashierUsers: List<CashierUserEntity> = emptyList(),
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSave: (StoreProfileEntity) -> Unit,
    onSaveCategory: (oldName: String?, newName: String, colorIndex: Int) -> Unit = { _, _, _ -> },
    onDeleteCategory: (String) -> Unit = {},
    onAddCashierUser: (name: String, username: String, pin: String) -> Unit = { _, _, _ -> },
    onDeleteCashierUser: (CashierUserEntity) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var storeName by remember(currentProfile) { mutableStateOf(currentProfile.storeName) }
    var storeAddress by remember(currentProfile) { mutableStateOf(currentProfile.storeAddress) }
    var storePhone by remember(currentProfile) { mutableStateOf(currentProfile.storePhone) }
    var receiptPrefix by remember(currentProfile) { mutableStateOf(currentProfile.receiptPrefix) }
    var receiptFooter by remember(currentProfile) { mutableStateOf(currentProfile.receiptFooter) }
    var adminUsername by remember(currentProfile) { mutableStateOf(currentProfile.adminUsername) }
    var adminPin by remember(currentProfile) { mutableStateOf(currentProfile.adminPin) }
    var soUsername by remember(currentProfile) { mutableStateOf(currentProfile.soUsername) }
    var soPin by remember(currentProfile) { mutableStateOf(currentProfile.soPin) }
    var selectedTheme by remember(currentProfile.themeMode) {
        mutableStateOf(AppThemeMode.fromStorageKey(currentProfile.themeMode))
    }

    var showCategoryEditor by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryColorEntity?>(null) }
    var deletingCategory by remember { mutableStateOf<CategoryColorEntity?>(null) }

    var showAddCashierDialog by remember { mutableStateOf(false) }
    var deletingCashier by remember { mutableStateOf<CashierUserEntity?>(null) }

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
            Text(
                text = if (activeRole == UserRole.KASIR) "Tampilan Aplikasi" else "Pengaturan Toko & Akun",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = if (activeRole == UserRole.KASIR) {
                    "Wewenang Kasir hanya dapat mengatur tema tampilan aplikasi. Pengaturan toko dan akun dikelola oleh Admin."
                } else {
                    "Atur tema tampilan, identitas nota, kategori barang, dan akun masuk aplikasi."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Tampilan Aplikasi",
                style = MaterialTheme.typography.titleSmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppThemeMode.entries.forEach { mode ->
                    val isSelected = selectedTheme == mode
                    val icon = when (mode) {
                        AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                        AppThemeMode.LIGHT -> Icons.Filled.LightMode
                        AppThemeMode.DARK -> Icons.Filled.DarkMode
                    }
                    Surface(
                        onClick = {
                            selectedTheme = mode
                            onSelectThemeMode(mode)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_option_${mode.storageKey}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.label,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (activeRole != UserRole.KASIR) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Nama Toko Retail") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_name_input")
                )
                OutlinedTextField(
                    value = storeAddress,
                    onValueChange = { storeAddress = it },
                    label = { Text("Alamat Toko") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_address_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = storePhone,
                        onValueChange = { storePhone = it },
                        label = { Text("No. Telepon") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("store_phone_input")
                    )
                    OutlinedTextField(
                        value = receiptPrefix,
                        onValueChange = { receiptPrefix = it.take(5).uppercase() },
                        label = { Text("Prefix Nota") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("store_prefix_input")
                    )
                }
                OutlinedTextField(
                    value = receiptFooter,
                    onValueChange = { receiptFooter = it },
                    label = { Text("Catatan Kaki Nota") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_footer_input")
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kategori Barang",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Atur daftar kategori produk beserta warna label uniknya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            editingCategory = null
                            showCategoryEditor = true
                        },
                        modifier = Modifier.testTag("add_category_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tambah")
                    }
                }

                if (managedCategories.isEmpty()) {
                    Text(
                        text = "Belum ada kategori tersimpan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        managedCategories.forEach { cat ->
                            val swatch = ProductTagPalette[cat.colorIndex.mod(ProductTagPalette.size)]
                            val isProtected = cat.categoryName.equals("Lainnya", ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_category_${cat.categoryName}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                        )
                                        Text(
                                            text = cat.categoryName,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                editingCategory = cat
                                                showCategoryEditor = true
                                            },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("edit_category_${cat.categoryName}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Edit ${cat.categoryName}",
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        if (!isProtected) {
                                            IconButton(
                                                onClick = { deletingCategory = cat },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("delete_category_${cat.categoryName}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Hapus ${cat.categoryName}",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(17.dp)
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

            if (activeRole == UserRole.ADMIN) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Manajemen User Kasir",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Tambah atau hapus akun Kasir untuk login & cetak nama di struk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { showAddCashierDialog = true },
                        modifier = Modifier.testTag("add_kasir_user_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tambah Kasir")
                    }
                }

                if (cashierUsers.isEmpty()) {
                    Text(
                        text = "Belum ada user Kasir aktif. Tambahkan user Kasir agar kasir bisa login.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        cashierUsers.forEach { user ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_kasir_row_${user.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Text(
                                            text = "@${user.username} • ${if (user.pin.isNotBlank()) "PIN aktif" else "Tanpa PIN"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingCashier = user },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("delete_kasir_${user.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Hapus user ${user.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = "Kredensial Akun Admin & SO",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = adminUsername,
                        onValueChange = { adminUsername = it },
                        label = { Text("User Admin") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = adminPin,
                        onValueChange = { adminPin = it.filter(Char::isDigit).take(6) },
                        label = { Text("PIN Admin") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("store_admin_pin_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = soUsername,
                        onValueChange = { soUsername = it },
                        label = { Text("User SO") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = soPin,
                        onValueChange = { soPin = it.filter(Char::isDigit).take(6) },
                        label = { Text("PIN SO") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("store_so_pin_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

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
                    Text("Tutup")
                }
                if (activeRole != UserRole.KASIR) {
                    Button(
                        onClick = {
                            onSave(
                                currentProfile.copy(
                                    storeName = storeName,
                                    storeAddress = storeAddress,
                                    storePhone = storePhone,
                                    receiptPrefix = receiptPrefix,
                                    receiptFooter = receiptFooter,
                                    themeMode = selectedTheme.storageKey,
                                    adminUsername = adminUsername,
                                    adminPin = adminPin,
                                    soUsername = soUsername,
                                    soPin = soPin
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_store_settings_button")
                    ) {
                        Text("Simpan Profil")
                    }
                }
            }
        }
    }

    if (showCategoryEditor) {
        SettingsCategoryEditorDialog(
            initialCategory = editingCategory,
            existingCategories = managedCategories,
            onConfirm = { newName, colorIdx ->
                onSaveCategory(editingCategory?.categoryName, newName, colorIdx)
                showCategoryEditor = false
                editingCategory = null
            },
            onDismiss = {
                showCategoryEditor = false
                editingCategory = null
            }
        )
    }

    deletingCategory?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            title = { Text("Hapus Kategori?") },
            text = {
                Text("Hapus kategori \"${target.categoryName}\"? Produk pada kategori ini akan dipindahkan ke kategori Lainnya.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCategory(target.categoryName)
                        deletingCategory = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showAddCashierDialog) {
        AddCashierUserDialog(
            onConfirm = { name, username, pin ->
                onAddCashierUser(name, username, pin)
                showAddCashierDialog = false
            },
            onDismiss = { showAddCashierDialog = false }
        )
    }

    deletingCashier?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCashier = null },
            title = { Text("Hapus User Kasir?") },
            text = {
                Text("User Kasir \"${target.name}\" (@${target.username}) akan dihapus dan tidak dapat digunakan untuk login lagi.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCashierUser(target)
                        deletingCashier = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCashier = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCategoryEditorDialog(
    initialCategory: CategoryColorEntity?,
    existingCategories: List<CategoryColorEntity>,
    onConfirm: (name: String, colorIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var categoryName by remember(initialCategory) {
        mutableStateOf(initialCategory?.categoryName ?: "")
    }
    val initialColor = remember(initialCategory, existingCategories) {
        initialCategory?.colorIndex?.mod(ProductTagPalette.size) ?: run {
            val used = existingCategories.map { it.colorIndex.mod(ProductTagPalette.size) }.toSet()
            ProductTagPalette.indices.firstOrNull { it !in used } ?: 0
        }
    }
    var selectedColor by remember(initialColor) { mutableIntStateOf(initialColor) }
    var showError by remember { mutableStateOf(false) }

    val editingKey = initialCategory?.categoryName?.trim()?.lowercase() ?: categoryName.trim().lowercase()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialCategory == null) "Tambah Kategori" else "Edit Kategori") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = {
                        categoryName = it
                        showError = false
                    },
                    label = { Text("Nama Kategori *") },
                    singleLine = true,
                    isError = showError && categoryName.isBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_category_name_input")
                )
                Text(
                    text = "Pilih Warna Unik Label",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProductTagPalette.forEachIndexed { idx, color ->
                        val isUsedByOther = existingCategories.any {
                            it.colorIndex.mod(ProductTagPalette.size) == idx &&
                                !it.categoryName.equals(editingKey, ignoreCase = true)
                        }
                        val isSelected = selectedColor == idx && !isUsedByOther
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .alpha(if (isUsedByOther) 0.32f else 1f)
                                .background(color)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else Modifier
                                )
                                .clickable(enabled = !isUsedByOther) { selectedColor = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Dipilih",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else if (isUsedByOther) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Sudah dipakai",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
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
                    if (categoryName.isBlank()) {
                        showError = true
                    } else {
                        onConfirm(categoryName, selectedColor)
                    }
                },
                modifier = Modifier.testTag("confirm_save_category_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun AddCashierUserDialog(
    onConfirm: (name: String, username: String, pin: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah User Kasir") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        showError = false
                    },
                    label = { Text("Nama Kasir (tampil di struk) *") },
                    singleLine = true,
                    isError = showError && name.isBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_kasir_name_input")
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it.replace(" ", "")
                        showError = false
                    },
                    label = { Text("Username Login *") },
                    singleLine = true,
                    isError = showError && username.isBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_kasir_username_input")
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                    label = { Text("PIN (4-6 digit, opsional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_kasir_pin_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank() || username.isBlank()) {
                        showError = true
                    } else {
                        onConfirm(name, username, pin)
                    }
                },
                modifier = Modifier.testTag("confirm_add_kasir_button")
            ) {
                Text("Tambah")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
