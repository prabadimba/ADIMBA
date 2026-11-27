package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionWithItems
import com.example.ui.theme.LocalAdimbaColors
import com.example.ui.theme.PRODUCT_TAG_PALETTE
import java.io.File

private val ALPHABET_BUTTONS = listOf("Semua") + ('A'..'Z').map { it.toString() }

fun matchesAlphabetFilter(name: String, letterFilter: String): Boolean {
    if (letterFilter == "Semua") return true
    val first = name.trim().uppercase().firstOrNull() ?: return false
    return first.toString() == letterFilter
}

fun resolveTagColor(colorIndex: Int): Color {
    val n = PRODUCT_TAG_PALETTE.size
    return PRODUCT_TAG_PALETTE[((colorIndex % n) + n) % n]
}

fun formatConciseTransactionSummary(txWithItems: TransactionWithItems): String {
    val items = txWithItems.items
    if (items.isEmpty()) return "0 item"
    val first = items.first()
    val base = "${first.productName} ×${first.quantity}"
    return if (items.size > 1) "$base + ${items.size - 1} lainnya" else base
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun sharePlainText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Ya, Lanjutkan",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.testTag("confirm_dialog_ok_button"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("confirm_dialog_cancel_button"),
            ) {
                Text("Batal")
            }
        },
    )
}

@Composable
fun TransactionStatusBadge(status: TransactionStatus) {
    val adimbaColors = LocalAdimbaColors.current
    val (bg, fg, label) = when (status) {
        TransactionStatus.COMPLETED -> Triple(
            adimbaColors.successContainer,
            adimbaColors.success,
            "Lunas",
        )
        TransactionStatus.UNPAID -> Triple(
            adimbaColors.warningContainer,
            adimbaColors.warning,
            "Belum Bayar",
        )
        TransactionStatus.VOIDED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error,
            "Dibatalkan",
        )
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun AlphabetFilterBar(
    selectedLetter: String,
    onSelectLetter: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ALPHABET_BUTTONS.forEach { letter ->
            val selected = selectedLetter == letter
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { onSelectLetter(letter) }
                    .testTag("alpha_filter_$letter"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(
                        horizontal = if (letter == "Semua") 12.dp else 10.dp,
                        vertical = 6.dp,
                    ),
                ) {
                    Text(
                        text = letter,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryFilterRow(
    categories: List<String>,
    selectedCategory: String,
    categoryColorsMap: Map<String, Int>,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = selectedCategory == "Semua",
            onClick = { onSelectCategory("Semua") },
            label = { Text("Semua") },
            modifier = Modifier.testTag("category_chip_semua"),
        )
        categories.forEach { cat ->
            val colorIdx = categoryColorsMap[cat.lowercase()] ?: 0
            val dotColor = resolveTagColor(colorIdx)
            val isSelected = selectedCategory.equals(cat, ignoreCase = true)
            FilterChip(
                selected = isSelected,
                onClick = { onSelectCategory(cat) },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else dotColor)
                    )
                },
                label = {
                    Text(
                        text = cat,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(),
                modifier = Modifier.testTag("category_chip_${cat.lowercase().replace(' ', '_')}"),
            )
        }
    }
}

@Composable
fun ProductThumbnail(
    name: String,
    imagePath: String,
    colorTagIndex: Int,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val accent = resolveTagColor(colorTagIndex)
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"
    val file = imagePath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = "Foto $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = initial,
                color = accent,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.42f).sp,
            )
        }
    }
}
