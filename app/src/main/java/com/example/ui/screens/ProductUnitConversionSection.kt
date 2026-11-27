package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.util.CurrencyFormatter
import com.example.util.NormalizedConversionResult
import com.example.util.UnitConversionDraft
import com.example.util.UnitConversionHelper

internal data class UnitDraftRow(
    val unitName: String,
    val priceText: String,
    val factorText: String,
    val referenceIndex: Int = -1,
    val isInverted: Boolean = false
)

internal fun computeConversionsRelativeToDefault(rows: List<UnitDraftRow>): NormalizedConversionResult {
    val drafts = rows.mapIndexed { idx, row ->
        if (idx == 0) {
            UnitConversionDraft(value = 1L, referenceIndex = -1, isInverted = false)
        } else {
            UnitConversionDraft(
                value = (row.factorText.filter(Char::isDigit).toLongOrNull() ?: 1L).coerceAtLeast(1L),
                referenceIndex = row.referenceIndex.coerceAtLeast(0),
                isInverted = row.isInverted
            )
        }
    }
    return UnitConversionHelper.resolveConversionsRelativeToDefault(drafts)
}

@Composable
internal fun ProductUnitDraftCard(
    index: Int,
    row: UnitDraftRow,
    allRows: List<UnitDraftRow>,
    baseUnitName: String,
    baseFactor: Int,
    currentScale: Int,
    scaledStock: Int,
    canDelete: Boolean,
    onUpdateRow: (UnitDraftRow) -> Unit,
    onDeleteRow: () -> Unit
) {
    val isDefaultUnit = index == 0
    val localMultiplier = if (isDefaultUnit) {
        1
    } else {
        (row.factorText.filter(Char::isDigit).toIntOrNull() ?: 1).coerceAtLeast(1)
    }
    val effectiveRefIdx = if (isDefaultUnit) -1 else row.referenceIndex.coerceIn(0, allRows.lastIndex)
    val refRow = if (!isDefaultUnit && effectiveRefIdx != index) {
        allRows[effectiveRefIdx]
    } else {
        allRows.firstOrNull()
    }
    val refDisplayName = if (effectiveRefIdx == 0) {
        "${refRow?.unitName?.ifBlank { "Satuan #1" } ?: "Satuan #1"} (Default)"
    } else {
        refRow?.unitName?.ifBlank { "Satuan #${effectiveRefIdx + 1}" } ?: baseUnitName
    }
    var refMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (isDefaultUnit) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isDefaultUnit) "Satuan #1 (Default • Stok Dasar)" else "Satuan #${index + 1}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isDefaultUnit) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (canDelete && !isDefaultUnit) {
                    IconButton(
                        onClick = onDeleteRow,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus satuan",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = row.unitName,
                    onValueChange = { v -> onUpdateRow(row.copy(unitName = v)) },
                    label = { Text("Satuan") },
                    placeholder = { Text("Pcs/Dus") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("unit_name_input_$index")
                )
                OutlinedTextField(
                    value = row.priceText,
                    onValueChange = { v -> onUpdateRow(row.copy(priceText = v.filter(Char::isDigit))) },
                    label = { Text("Harga (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1.15f)
                        .testTag("unit_price_input_$index")
                )
                OutlinedTextField(
                    value = if (isDefaultUnit) "1" else row.factorText,
                    onValueChange = { v ->
                        if (!isDefaultUnit) {
                            onUpdateRow(row.copy(factorText = v.filter(Char::isDigit)))
                        }
                    },
                    readOnly = isDefaultUnit,
                    enabled = !isDefaultUnit,
                    label = { Text(if (isDefaultUnit) "Dasar" else "Nilai Konv.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("unit_factor_input_$index")
                )
            }

            if (isDefaultUnit) {
                Text(
                    text = "Acuan nilai stok dasar (1x) • Stok: ${CurrencyFormatter.formatStockAmount(scaledStock, currentScale)} ${row.unitName.ifBlank { "Unit" }}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(10.dp)
                                )
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { refMenuExpanded = true }
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                                .testTag("unit_ref_dropdown_$index"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Terhadap: $refDisplayName",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Pilih satuan acuan konversi",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = refMenuExpanded,
                            onDismissRequest = { refMenuExpanded = false }
                        ) {
                            allRows.forEachIndexed { candidateIdx, candidate ->
                                if (candidateIdx != index) {
                                    val candidateName = candidate.unitName.ifBlank { "Satuan #${candidateIdx + 1}" }
                                    val label = if (candidateIdx == 0) {
                                        "$candidateName (Default / Stok Dasar)"
                                    } else {
                                        "$candidateName (Satuan #${candidateIdx + 1})"
                                    }
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            onUpdateRow(row.copy(referenceIndex = candidateIdx))
                                            refMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    FilterChip(
                        selected = row.isInverted,
                        onClick = { onUpdateRow(row.copy(isInverted = !row.isInverted)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = "Balik arah konversi",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (row.isInverted) "Dibalik" else "Balik",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("unit_invert_toggle_$index")
                    )
                }

                if (row.unitName.isNotBlank()) {
                    val safeBaseFactor = baseFactor.coerceAtLeast(1)
                    val convertedAvail = scaledStock / safeBaseFactor
                    val refCleanName = refRow?.unitName?.ifBlank { "Satuan #${effectiveRefIdx + 1}" } ?: baseUnitName
                    val relationExpr = if (row.isInverted) {
                        "1 $refCleanName = $localMultiplier ${row.unitName}"
                    } else {
                        "1 ${row.unitName} = $localMultiplier $refCleanName"
                    }
                    val vsDefaultExpr = CurrencyFormatter.formatUnitRelation(
                        unitFactor = safeBaseFactor,
                        defaultFactor = currentScale,
                        unitName = row.unitName,
                        defaultUnitName = baseUnitName
                    )
                    Text(
                        text = "$relationExpr ($vsDefaultExpr) • Tersedia: $convertedAvail ${row.unitName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
