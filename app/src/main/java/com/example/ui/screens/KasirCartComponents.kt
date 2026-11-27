package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CustomerEntity
import com.example.ui.CartItem
import com.example.ui.CheckoutDraft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.CurrencyFormatter
import java.util.Locale

internal enum class KasirCheckoutStep {
    CART,
    PAYMENT
}

@Composable
internal fun SeparatedCartAndPaymentFlow(
    step: KasirCheckoutStep,
    onStepChange: (KasirCheckoutStep) -> Unit,
    cartItems: List<CartItem>,
    customers: List<CustomerEntity>,
    draft: CheckoutDraft,
    isCheckingOut: Boolean,
    onIncrementLine: (CartItem) -> Unit,
    onDecrementLine: (CartItem) -> Unit,
    onRemoveLine: (CartItem) -> Unit,
    onClearCart: () -> Unit,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    onUpdateDraft: ((CheckoutDraft) -> CheckoutDraft) -> Unit,
    onSetExactCash: (Long) -> Unit,
    onCompleteCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = step == KasirCheckoutStep.PAYMENT) {
        onStepChange(KasirCheckoutStep.CART)
    }

    AnimatedContent(
        targetState = step,
        label = "cart_payment_step_transition",
        modifier = modifier.fillMaxWidth()
    ) { activeStep ->
        when (activeStep) {
            KasirCheckoutStep.CART -> {
                CartListView(
                    cartItems = cartItems,
                    customers = customers,
                    selectedCustomerId = draft.selectedCustomerId,
                    customerName = draft.customerName,
                    onSelectCustomer = onSelectCustomer,
                    onCustomerNameChange = { v ->
                        onUpdateDraft { it.copy(selectedCustomerId = null, customerName = v) }
                    },
                    onIncrementLine = onIncrementLine,
                    onDecrementLine = onDecrementLine,
                    onRemoveLine = onRemoveLine,
                    onClearCart = onClearCart,
                    onProceedToPayment = { onStepChange(KasirCheckoutStep.PAYMENT) }
                )
            }

            KasirCheckoutStep.PAYMENT -> {
                PaymentCheckoutView(
                    cartItems = cartItems,
                    customers = customers,
                    draft = draft,
                    isCheckingOut = isCheckingOut,
                    onBackToCart = { onStepChange(KasirCheckoutStep.CART) },
                    onSelectCustomer = onSelectCustomer,
                    onUpdateDraft = onUpdateDraft,
                    onSetExactCash = onSetExactCash,
                    onCompleteCheckout = onCompleteCheckout
                )
            }
        }
    }
}

@Composable
private fun CartListView(
    cartItems: List<CartItem>,
    customers: List<CustomerEntity>,
    selectedCustomerId: Long?,
    customerName: String,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    onCustomerNameChange: (String) -> Unit,
    onIncrementLine: (CartItem) -> Unit,
    onDecrementLine: (CartItem) -> Unit,
    onRemoveLine: (CartItem) -> Unit,
    onClearCart: () -> Unit,
    onProceedToPayment: () -> Unit
) {
    val subtotal = remember(cartItems) { cartItems.sumOf { it.lineTotal } }
    val totalQty = remember(cartItems) { cartItems.sumOf { it.quantity } }
    val selectedCustomer = remember(customers, selectedCustomerId) {
        customers.firstOrNull { it.id == selectedCustomerId }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Keranjang Belanja",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "$totalQty item dipilih",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (cartItems.isNotEmpty()) {
                TextButton(
                    onClick = onClearCart,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("clear_cart_button")
                ) {
                    Text("Kosongkan")
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        if (cartItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.ShoppingBag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Pilih produk di katalog",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(cartItems, key = { "${it.product.id}_${it.unit.id}" }) { item ->
                    CartLineRow(
                        item = item,
                        onIncrement = { onIncrementLine(item) },
                        onDecrement = { onDecrementLine(item) },
                        onRemove = { onRemoveLine(item) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    if (customers.isNotEmpty()) {
                        val sortedCustomers = remember(customers) {
                            customers.sortedBy { it.name.lowercase(Locale.getDefault()) }
                        }
                        var customerDropdownExpanded by remember { mutableStateOf(false) }

                        Text(
                            text = "Pelanggan Terdaftar (Urut A-Z)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                onClick = { customerDropdownExpanded = true },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cart_customer_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = selectedCustomer?.let { c ->
                                            if (c.kasbonBalance > 0L) {
                                                "${c.name} (Kasbon: ${CurrencyFormatter.formatRupiah(c.kasbonBalance)})"
                                            } else {
                                                c.name
                                            }
                                        } ?: "Pelanggan Umum (Pilih Pelanggan)",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (selectedCustomer != null) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDropDown,
                                        contentDescription = "Pilih pelanggan terdaftar"
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = customerDropdownExpanded,
                                onDismissRequest = { customerDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Pelanggan Umum") },
                                    trailingIcon = if (selectedCustomerId == null) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        onSelectCustomer(null)
                                        customerDropdownExpanded = false
                                    },
                                    modifier = Modifier.testTag("cart_customer_option_umum")
                                )
                                sortedCustomers.forEach { customer ->
                                    val isSelected = selectedCustomerId == customer.id
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = customer.name,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                )
                                                if (customer.kasbonBalance > 0L) {
                                                    Text(
                                                        text = "Kasbon: ${CurrencyFormatter.formatRupiah(customer.kasbonBalance)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = WarningAmber
                                                    )
                                                }
                                            }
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
                                            customerDropdownExpanded = false
                                        },
                                        modifier = Modifier.testTag("cart_customer_chip_${customer.id}")
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = onCustomerNameChange,
                        label = { Text("Pelanggan (Opsional)") },
                        placeholder = { Text("Pelanggan Umum") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.PersonOutline, contentDescription = null)
                        },
                        supportingText = selectedCustomer?.let { c ->
                            {
                                Text(
                                    text = "Terdaftar • Saldo Kasbon: ${CurrencyFormatter.formatRupiah(c.kasbonBalance)}",
                                    color = if (c.kasbonBalance > 0L) WarningAmber else SuccessGreen
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_customer_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Subtotal Belanja",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = CurrencyFormatter.formatRupiah(subtotal),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            Button(
                onClick = onProceedToPayment,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("proceed_to_payment_button")
            ) {
                Text(
                    text = "Lanjut ke Pembayaran",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CartLineRow(
    item: CartItem,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.product.name} (${item.unit.unitName})",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${CurrencyFormatter.formatRupiah(item.unit.price)} x ${item.quantity} = ${CurrencyFormatter.formatRupiah(item.lineTotal)}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.testTag("cart_dec_${item.product.id}_${item.unit.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Kurangi jumlah"
                    )
                }
                Text(
                    text = item.quantity.toString(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.testTag("cart_inc_${item.product.id}_${item.unit.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Tambah jumlah"
                    )
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("cart_remove_${item.product.id}_${item.unit.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Hapus dari keranjang",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
