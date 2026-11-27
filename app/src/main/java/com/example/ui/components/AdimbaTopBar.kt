package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.UserRole
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdimbaTopBar(
    storeName: String,
    activeRole: UserRole,
    activeUserName: String = activeRole.label,
    unreadNotificationCount: Int,
    themeMode: AppThemeMode,
    onOpenRoleSwitcher: () -> Unit,
    onOpenAdminInbox: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onOpenStoreSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storefront,
                        contentDescription = "Logo ADIMBA POS Retail",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = "ADIMBA",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = storeName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        actions = {
            // Active Role Pill (Admin / Kasir / SO)
            val isAdmin = activeRole == UserRole.ADMIN
            val pillContainerColor = when (activeRole) {
                UserRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer
                UserRole.KASIR -> MaterialTheme.colorScheme.secondaryContainer
                UserRole.SO -> MaterialTheme.colorScheme.tertiaryContainer
            }
            val pillContentColor = when (activeRole) {
                UserRole.ADMIN -> MaterialTheme.colorScheme.onPrimaryContainer
                UserRole.KASIR -> MaterialTheme.colorScheme.onSecondaryContainer
                UserRole.SO -> MaterialTheme.colorScheme.onTertiaryContainer
            }
            val pillIconColor = when (activeRole) {
                UserRole.ADMIN -> MaterialTheme.colorScheme.primary
                UserRole.KASIR -> MaterialTheme.colorScheme.secondary
                UserRole.SO -> MaterialTheme.colorScheme.tertiary
            }
            val pillIcon = when (activeRole) {
                UserRole.ADMIN -> Icons.Filled.AdminPanelSettings
                UserRole.KASIR -> Icons.Filled.Badge
                UserRole.SO -> Icons.Filled.Inventory2
            }
            val pillLabel = if (activeRole == UserRole.KASIR && activeUserName.isNotBlank() && !activeUserName.equals("Kasir", ignoreCase = true)) {
                activeUserName
            } else {
                activeRole.label
            }
            Surface(
                color = pillContainerColor,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenRoleSwitcher)
                    .testTag("role_switcher_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = pillIcon,
                        contentDescription = "Wewenang ${activeRole.label}",
                        tint = pillIconColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = pillContentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Offline status dot
            Surface(
                color = SuccessGreenContainer,
                shape = CircleShape,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .border(1.dp, SuccessGreen.copy(alpha = 0.25f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = "Mode Offline Aktif",
                    tint = SuccessGreen,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(14.dp)
                )
            }

            // Admin Notification Inbox Bell
            if (isAdmin) {
                IconButton(
                    onClick = onOpenAdminInbox,
                    modifier = Modifier.testTag("admin_inbox_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotificationCount > 0) {
                                Badge {
                                    Text(
                                        text = if (unreadNotificationCount > 99) "99+"
                                        else unreadNotificationCount.toString()
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = "Kotak Masuk Pemberitahuan Admin",
                            tint = if (unreadNotificationCount > 0) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            IconButton(
                onClick = onCycleThemeMode,
                modifier = Modifier.testTag("cycle_theme_button")
            ) {
                val themeIcon = when (themeMode) {
                    AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                    AppThemeMode.LIGHT -> Icons.Filled.LightMode
                    AppThemeMode.DARK -> Icons.Filled.DarkMode
                }
                Icon(
                    imageVector = themeIcon,
                    contentDescription = "Ubah tema tampilan (${themeMode.label})",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            IconButton(
                onClick = onOpenStoreSettings,
                modifier = Modifier.testTag("open_store_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Pengaturan Profil Toko dan Tema",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
