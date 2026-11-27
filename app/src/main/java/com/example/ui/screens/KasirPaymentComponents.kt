package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.PaymentMethods
import com.example.ui.CartItem
import com.example.ui.CheckoutDraft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.CurrencyFormatter
import com.example.util.DiscountCalculator
import java.util.Locale

@Composable
internal fun PaymentCheckoutView(
    cartItems: List<CartItem>,
    customers: List<CustomerEntity>,
    draft: CheckoutDraft,
    isCheckingOut: Boolean,
    onBackToCart: () -> Unit,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    onUpdateDraft: ((CheckoutDraft) -> CheckoutDraft) -> Unit,
    onSetExactCash: (Long) -> Unit,
    onCompleteCheckout: () -> Unit
) {
    val subtotal = remember(cartItems) { cartItems.sumOf { it.lineTotal } }
    val rawTanpaPersenan = remember(subtotal) {
        DiscountCalculator.computeTanpaPersenanRawDiscount(subtotal)
    }
    val roundedTanpaPersenan = remember(subtotal) {
        DiscountCalculator.calculateTanpaPersenanDiscount(subtotal)
    }
    val discount = draft.effectiveDiscount(subtotal)
    val total = (subtotal - discount).coerceAtLeast(0L)
    val cashReceived = draft.cashReceivedAmount
    val change = (cashReceived - total).coerceAtLeast(0L)
    val isCashValid = draft.paymentMethod != PaymentMethods.TUNAI || cashReceived >= total
    val selectedCustomer = remember(customers, draft.selectedCustomerId) {
        customers.firstOrNull { it.id == draft.selectedCustomerId }
    }
    val isKasbonMethod = draft.paymentMethod == PaymentMethods.KASBON
    val isKasbonValid = !isKasbonMethod || selectedCustomer != null

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackToCart,
                    modifier = Modifier.testTag("back_to_cart_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke Keranjang"
                    )
                }
                Column {
                    Text(
                        text = "Pembayaran",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Pelanggan: ${draft.customerName.ifBlank { "Pelanggan Umum" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(onClick = onBackToCart) {
                Text("Ubah Keranjang")
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = if (draft.isTanpaPersenan) {
                    CurrencyFormatter.formatCompactNumber(roundedTanpaPersenan)
                } else {
                    draft.discountText
                },
                onValueChange = { v ->
                    onUpdateDraft { it.copy(discountText = v.filter(Char::isDigit)) }
                },
                enabled = !draft.isTanpaPersenan,
                label = { Text(if (draft.isTanpaPersenan) "Diskon Tanpa Persenan (Rp)" else "Diskon (Rp)") },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_discount_input")
            )

            TanpaPersenanDiscountCard(
                checked = draft.isTanpaPersenan,
                subtotal = subtotal,
                rawDiscount = rawTanpaPersenan,
                roundedDiscount = roundedTanpaPersenan,
                onToggle = { nextChecked ->
                    onUpdateDraft { it.copy(isTanpaPersenan = nextChecked) }
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Metode Pembayaran",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethods.all.forEach { method ->
                        FilterChip(
                            selected = draft.paymentMethod == method,
                            onClick = {
                                onUpdateDraft { it.copy(paymentMethod = method) }
                            },
                            label = { Text(PaymentMethods.displayLabel(method)) },
                            modifier = Modifier.testTag("payment_method_$method")
                        )
                    }
                }
            }

            if (isKasbonMethod) {
                KasbonCustomerSection(
                    customers = customers,
                    selectedCustomer = selectedCustomer,
                    selectedCustomerId = draft.selectedCustomerId,
                    total = total,
                    onSelectCustomer = onSelectCustomer
                )
            }

            if (draft.paymentMethod == PaymentMethods.TUNAI) {
                CashReceivedSection(
                    cashReceivedText = draft.cashReceivedText,
                    cashReceived = cashReceived,
                    total = total,
                    onCashTextChange = { v ->
                        onUpdateDraft { it.copy(cashReceivedText = v.filter(Char::isDigit)) }
                    },
                    onSetExactCash = { onSetExactCash(total) },
                    onQuickCash = { nominal ->
                        onUpdateDraft { it.copy(cashReceivedText = nominal.toString()) }
                    }
                )
            }

            OutlinedTextField(
                value = draft.notes,
                onValueChange = { v ->
                    onUpdateDraft { it.copy(notes = v) }
                },
                label = { Text("Catatan (Opsional)") },
                placeholder = { Text("Catatan transaksi (tidak tercetak di struk)") },
                leadingIcon = {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Notes, contentDescription = null)
                },
                minLines = 1,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_notes_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SummaryRow(
                        label = "Subtotal (${cartItems.sumOf { it.quantity }} item)",
                        value = CurrencyFormatter.formatRupiah(subtotal)
                    )
                    if (discount > 0L) {
                        SummaryRow(
                            label = if (draft.isTanpaPersenan) "Diskon (Tanpa Persenan)" else "Diskon",
                            value = "-${CurrencyFormatter.formatRupiah(discount)}"
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isKasbonMethod) "Total Kasbon" else "Total Bayar",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = CurrencyFormatter.formatRupiah(total),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isKasbonMethod) WarningAmber else MaterialTheme.colorScheme.primary
                        )
                    }
                    if (draft.paymentMethod == PaymentMethods.TUNAI && cashReceived >= total && total > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Kembalian",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SuccessGreen
                            )
                            Text(
                                text = CurrencyFormatter.formatRupiah(change),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SuccessGreen
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onCompleteCheckout,
            enabled = !isCheckingOut && isCashValid && isKasbonValid && cartItems.isNotEmpty(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("complete_checkout_button")
        ) {
            Text(
                text = when {
                    isCheckingOut -> "Menyimpan..."
                    isKasbonMethod -> "Simpan Nota Kasbon (${CurrencyFormatter.formatRupiah(total)})"
                    else -> "Bayar & Simpan (${CurrencyFormatter.formatRupiah(total)})"
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun TanpaPersenanDiscountCard(
    checked: Boolean,
    subtotal: Long,
    rawDiscount: Long,
    roundedDiscount: Long,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        onClick = { onToggle(!checked) },
        shape = RoundedCornerShape(14.dp),
        color = if (checked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (checked) 1.5.dp else 1.dp,
            color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("tanpa_persenan_row")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("tanpa_persenan_checkbox")
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tanpa Persenan",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "-${CurrencyFormatter.formatRupiah(roundedDiscount)}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val roundingRuleText = if (subtotal <= DiscountCalculator.TANPA_PERSENAN_THRESHOLD) {
                    "Pembulatan ke bawah kelipatan Rp 5.000"
                } else {
                    "Pembulatan ke bawah kelipatan Rp 10.000"
                }
                Text(
                    text = "9% (${CurrencyFormatter.formatRupiah(rawDiscount)}) • $roundingRuleText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun KasbonCustomerSection(
    customers: List<CustomerEntity>,
    selectedCustomer: CustomerEntity?,
    selectedCustomerId: Long?,
    total: Long,
    onSelectCustomer: (CustomerEntity?) -> Unit
) {
    Surface(
        color = WarningAmberContainer.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, WarningAmber),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Metode Kasbon (Khusus Pelanggan Terdaftar)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = WarningAmber
            )
            if (customers.isEmpty()) {
                Text(
                    text = "Belum ada data pelanggan. Silakan tambah pelanggan di tab Pelanggan terlebih dahulu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                val sortedCustomers = remember(customers) {
                    customers.sortedBy { it.name.lowercase(Locale.getDefault()) }
                }
                var kasbonCustomerMenuExpanded by remember { mutableStateOf(false) }

                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { kasbonCustomerMenuExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_kasbon_customer_dropdown")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedCustomer?.let {
                                    "${it.name} (${CurrencyFormatter.formatRupiah(it.kasbonBalance)})"
                                } ?: "Pilih Pelanggan Kasbon (A-Z)…",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (selectedCustomer != null) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Pilih pelanggan kasbon"
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = kasbonCustomerMenuExpanded,
                        onDismissRequest = { kasbonCustomerMenuExpanded = false }
                    ) {
                        sortedCustomers.forEach { customer ->
                            val isSelected = selectedCustomerId == customer.id
                            DropdownMenuItem(
                                text = {
                                    Text("${customer.name} (${CurrencyFormatter.formatRupiah(customer.kasbonBalance)})")
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else null,
                                onClick = {
                                    onSelectCustomer(customer)
                                    kasbonCustomerMenuExpanded = false
                                },
                                modifier = Modifier.testTag("payment_kasbon_customer_${customer.id}")
                            )
                        }
                    }
                }
                Text(
                    text = if (selectedCustomer != null) {
                        "Status nota: Belum Bayar • Saldo Kasbon ${selectedCustomer.name} akan bertambah ${CurrencyFormatter.formatRupiah(total)}"
                    } else {
                        "Pilih salah satu pelanggan di atas agar transaksi Kasbon dapat disimpan."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selectedCustomer != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun CashReceivedSection(
    cashReceivedText: String,
    cashReceived: Long,
    total: Long,
    onCashTextChange: (String) -> Unit,
    onSetExactCash: () -> Unit,
    onQuickCash: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = cashReceivedText,
            onValueChange = onCashTextChange,
            label = { Text("Uang Tunai Diterima (Rp)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            leadingIcon = {
                Icon(imageVector = Icons.Filled.Payments, contentDescription = null)
            },
            isError = cashReceivedText.isNotEmpty() && cashReceived < total,
            supportingText = {
                if (cashReceivedText.isNotEmpty() && cashReceived < total) {
                    Text("Kurang ${CurrencyFormatter.formatRupiah(total - cashReceived)}")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkout_cash_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onSetExactCash,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.testTag("quick_cash_exact")
            ) {
                Text(
                    text = "Uang Pas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            listOf(20_000L, 50_000L, 100_000L).forEach { nominal ->
                Surface(
                    onClick = { onQuickCash(nominal) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.testTag("quick_cash_$nominal")
                ) {
                    Text(
                        text = CurrencyFormatter.formatRupiah(nominal),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFamily
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}
