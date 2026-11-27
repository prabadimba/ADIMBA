package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CashierUserEntity
import com.example.data.model.StoreProfileEntity
import com.example.data.model.UserRole

@Composable
fun RoleSwitcherDialog(
    storeProfile: StoreProfileEntity,
    cashierUsers: List<CashierUserEntity>,
    onRequestSwitchAccount: (UserRole, String?) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activeRole = UserRole.fromName(storeProfile.activeRole)
    val activeUserName = storeProfile.activeUserName.trim().ifEmpty { activeRole.label }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Ganti Akun / Peran",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Saat ini login sebagai $activeUserName (${activeRole.label}). Berpindah akun membutuhkan PIN akun tujuan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RoleOptionRow(
                    title = "Admin (${storeProfile.adminUsername})",
                    subtitle = UserRole.ADMIN.tagline,
                    icon = Icons.Filled.AdminPanelSettings,
                    isActive = activeRole == UserRole.ADMIN,
                    testTag = "switch_role_admin",
                    onClick = {
                        onRequestSwitchAccount(UserRole.ADMIN, storeProfile.adminUsername)
                        onDismiss()
                    },
                )

                if (cashierUsers.isNotEmpty()) {
                    cashierUsers.forEach { cashier ->
                        val isCurrent = activeRole == UserRole.KASIR &&
                            activeUserName.equals(cashier.name, ignoreCase = true)
                        RoleOptionRow(
                            title = "${cashier.name} (${cashier.username})",
                            subtitle = UserRole.KASIR.tagline,
                            icon = Icons.Filled.PointOfSale,
                            isActive = isCurrent,
                            testTag = "switch_role_kasir_${cashier.username}",
                            onClick = {
                                onRequestSwitchAccount(UserRole.KASIR, cashier.username)
                                onDismiss()
                            },
                        )
                    }
                } else {
                    RoleOptionRow(
                        title = "Kasir (${storeProfile.kasirUsername})",
                        subtitle = UserRole.KASIR.tagline,
                        icon = Icons.Filled.PointOfSale,
                        isActive = activeRole == UserRole.KASIR,
                        testTag = "switch_role_kasir_default",
                        onClick = {
                            onRequestSwitchAccount(UserRole.KASIR, storeProfile.kasirUsername)
                            onDismiss()
                        },
                    )
                }

                RoleOptionRow(
                    title = "SO / Gudang (${storeProfile.soUsername})",
                    subtitle = UserRole.SO.tagline,
                    icon = Icons.Filled.Inventory,
                    isActive = activeRole == UserRole.SO,
                    testTag = "switch_role_so",
                    onClick = {
                        onRequestSwitchAccount(UserRole.SO, storeProfile.soUsername)
                        onDismiss()
                    },
                )

                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        onLogout()
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logout_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Keluar ke Layar Login")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        },
    )
}

@Composable
private fun RoleOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isActive) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Aktif",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
