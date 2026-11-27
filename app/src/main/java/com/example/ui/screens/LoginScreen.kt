package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CashierUserEntity
import com.example.data.model.LoginResult
import com.example.data.model.PendingAccountSwitch
import com.example.data.model.StoreProfileEntity

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    storeProfile: StoreProfileEntity,
    cashierUsers: List<CashierUserEntity>,
    pendingSwitch: PendingAccountSwitch?,
    onLogin: (username: String, pin: String) -> LoginResult,
    onClearPendingSwitch: () -> Unit,
) {
    var username by remember {
        mutableStateOf(
            pendingSwitch?.targetUsername
                ?: storeProfile.adminUsername.ifBlank { "admin" }
        )
    }
    var pin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingSwitch) {
        if (pendingSwitch != null) {
            username = pendingSwitch.targetUsername ?: storeProfile.adminUsername
            pin = ""
            errorMessage = null
        }
    }

    fun submitLogin() {
        val result = onLogin(username, pin)
        if (result is LoginResult.Error) {
            errorMessage = result.message
        } else {
            errorMessage = null
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        val isWide = maxWidth >= 720.dp

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 2.dp,
            modifier = Modifier.widthIn(max = if (isWide) 860.dp else 460.dp).fillMaxWidth(),
        ) {
            if (isWide) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    BrandHeaderPanel(
                        storeName = storeProfile.storeName,
                        modifier = Modifier
                            .weight(1f)
                            .height(470.dp),
                    )
                    LoginFormPanel(
                        storeProfile = storeProfile,
                        cashierUsers = cashierUsers,
                        pendingSwitch = pendingSwitch,
                        username = username,
                        pin = pin,
                        showPin = showPin,
                        errorMessage = errorMessage,
                        onSelectPresetUsername = {
                            username = it
                            pin = ""
                            errorMessage = null
                        },
                        onUsernameChange = { username = it; errorMessage = null },
                        onPinChange = { pin = it; errorMessage = null },
                        onToggleShowPin = { showPin = !showPin },
                        onClearPendingSwitch = onClearPendingSwitch,
                        onSubmit = ::submitLogin,
                        modifier = Modifier.weight(1f).padding(24.dp),
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BrandHeaderPanel(
                        storeName = storeProfile.storeName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp),
                    )
                    LoginFormPanel(
                        storeProfile = storeProfile,
                        cashierUsers = cashierUsers,
                        pendingSwitch = pendingSwitch,
                        username = username,
                        pin = pin,
                        showPin = showPin,
                        errorMessage = errorMessage,
                        onSelectPresetUsername = {
                            username = it
                            pin = ""
                            errorMessage = null
                        },
                        onUsernameChange = { username = it; errorMessage = null },
                        onPinChange = { pin = it; errorMessage = null },
                        onToggleShowPin = { showPin = !showPin },
                        onClearPendingSwitch = onClearPendingSwitch,
                        onSubmit = ::submitLogin,
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandHeaderPanel(
    storeName: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Image(
            painter = painterResource(R.drawable.img_umkm_banner),
            contentDescription = "Ilustrasi Toko UMKM ADIMBA",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0F172A).copy(alpha = 0.55f),
                            Color(0xFF1E40AF).copy(alpha = 0.88f),
                        )
                    )
                )
        )
        Column(
            verticalArrangement = Arrangement.Bottom,
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.adimba_launcher_icon),
                    contentDescription = "Logo ADIMBA",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = storeName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                    )
                    Text(
                        text = "ADIMBA POS Retail • 100% Offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoginFormPanel(
    storeProfile: StoreProfileEntity,
    cashierUsers: List<CashierUserEntity>,
    pendingSwitch: PendingAccountSwitch?,
    username: String,
    pin: String,
    showPin: Boolean,
    errorMessage: String?,
    onSelectPresetUsername: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onToggleShowPin: () -> Unit,
    onClearPendingSwitch: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (pendingSwitch != null) {
                "Verifikasi PIN Pindah Akun (${pendingSwitch.role.label})"
            } else {
                "Masuk ke Kasir & Manajemen"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
        )

        Text(
            text = "Pilih Akun Cepat:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(
                selected = username.equals(storeProfile.adminUsername, ignoreCase = true),
                onClick = { onSelectPresetUsername(storeProfile.adminUsername) },
                label = { Text("Admin") },
                modifier = Modifier.testTag("login_chip_admin"),
            )
            if (cashierUsers.isNotEmpty()) {
                cashierUsers.forEach { cu ->
                    FilterChip(
                        selected = username.equals(cu.username, ignoreCase = true),
                        onClick = { onSelectPresetUsername(cu.username) },
                        label = { Text(cu.name) },
                        modifier = Modifier.testTag("login_chip_${cu.username}"),
                    )
                }
            } else {
                FilterChip(
                    selected = username.equals(storeProfile.kasirUsername, ignoreCase = true),
                    onClick = { onSelectPresetUsername(storeProfile.kasirUsername) },
                    label = { Text("Kasir") },
                    modifier = Modifier.testTag("login_chip_kasir"),
                )
            }
            FilterChip(
                selected = username.equals(storeProfile.soUsername, ignoreCase = true),
                onClick = { onSelectPresetUsername(storeProfile.soUsername) },
                label = { Text("SO / Gudang") },
                modifier = Modifier.testTag("login_chip_so"),
            )
        }

        OutlinedTextField(
            value = username,
            onValueChange = onUsernameChange,
            label = { Text("Username") },
            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_username_input"),
        )

        OutlinedTextField(
            value = pin,
            onValueChange = onPinChange,
            label = { Text("PIN Akses (default: 1234)") },
            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = onToggleShowPin) {
                    Icon(
                        imageVector = if (showPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showPin) "Sembunyikan PIN" else "Tampilkan PIN",
                    )
                }
            },
            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_pin_input"),
        )

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Button(
            onClick = onSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("login_submit_button"),
        ) {
            Text("Masuk Aplikasi", fontWeight = FontWeight.Bold)
        }

        if (pendingSwitch != null) {
            Button(
                onClick = onClearPendingSwitch,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Batal Pindah Akun")
            }
        }
    }
}
