package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CartItem
import com.example.data.model.CheckoutStep
import com.example.data.model.CustomerEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductUnitEntity
import com.example.ui.theme.LocalAdimbaColors
import com.example.ui.theme.MonoNumberStyle
import com.example.utils.formatRupiah

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun KasirCartContent(
    cartItems: List<CartItem>,
    checkoutStep: CheckoutStep,
    subtotal: Long,
    discountAmount: Long,
    totalAmount: Long,
    discountText: String,
    isTanpaPersenan: Boolean,
    paymentMethod: PaymentMethod,
    cashReceivedText: String,
    customers: List<CustomerEntity>,
    selectedCustomerId: Long?,
    customerNameText: String,
    transactionNotes: String,
    onIncrementItem: (Int) -> Unit,
    onDecrementItem: (Int) -> Unit,
    onChangeItemUnit: (Int, ProductUnitEntity) -> Unit,
    onClearCart: () -> Unit,
    onSetStep: (CheckoutStep) -> Unit,
    onDiscountTextChange: (String) -> Unit,
    onToggleTanpaPersenan: (Boolean) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    onCashReceivedChange: (String) -> Unit,
    onSelectCustomer: (Long?) -> Unit,
    onCustomerNameChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmitCheckout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val adimbaColors = LocalAdimbaColors.current
    var customerDropdownExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = if (checkoutStep == CheckoutStep.CART) "Keranjang Belanja" else "Pembayaran & Nota",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${cartItems.sumOf { it.quantity }} item • Total ${formatRupiah(totalAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (cartItems.isNotEmpty() && checkoutStep == CheckoutStep.CART) {
                TextButton(
                    onClick = onClearCart,
                    modifier = Modifier.testTag("cart_clear_button"),
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Kosongkan", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (cartItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.drawable.img_empty_cart),
                    contentDescription = "Keranjang Kosong",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(18.dp)),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Keranjang masih kosong",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Tap produk di katalog untuk mulai mencatat belanja pelanggan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return
        }

        if (checkoutStep == CheckoutStep.CART) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                cartItems.forEachIndexed { idx, item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.product.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formatRupiah(item.selectedUnit.price * item.quantity.toLong()),
                                    style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            if (item.availableUnits.size > 1) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item.availableUnits.forEach { u ->
                                        FilterChip(
                                            selected = u.unitName == item.selectedUnit.unitName,
                                            onClick = { onChangeItemUnit(idx, u) },
                                            label = { Text("${u.unitName} (${formatRupiah(u.price)})") },
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${item.selectedUnit.unitName} × ${formatRupiah(item.selectedUnit.price)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onDecrementItem(idx) },
                                        modifier = Modifier.testTag("cart_dec_$idx"),
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Kurangi ${item.product.name}")
                                    }
                                    Text(
                                        text = item.quantity.toString(),
                                        style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold),
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                    )
                                    IconButton(
                                        onClick = { onIncrementItem(idx) },
                                        modifier = Modifier.testTag("cart_inc_$idx"),
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Tambah ${item.product.name}")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Subtotal", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatRupiah(subtotal), style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
            }

            Button(
                onClick = { onSetStep(CheckoutStep.PAYMENT) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("cart_proceed_payment"),
            ) {
                Text("Lanjut ke Pembayaran", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        } else {
            // STEP 2: PAYMENT & CHECKOUT DETAILS
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Discount + Tanpa Persenan (9%)
                OutlinedTextField(
                    value = if (isTanpaPersenan) discountAmount.toString() else discountText,
                    onValueChange = { if (!isTanpaPersenan) onDiscountTextChange(it) },
                    enabled = !isTanpaPersenan,
                    label = { Text("Diskon Manual (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("checkout_discount_input"),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleTanpaPersenan(!isTanpaPersenan) }
                        .testTag("checkout_tanpa_persenan_checkbox"),
                ) {
                    Checkbox(
                        checked = isTanpaPersenan,
                        onCheckedChange = onToggleTanpaPersenan,
                    )
                    Column {
                        Text(
                            text = "Diskon Tanpa Persenan (9%)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Potongan 9% dibulatkan ke bawah kelipatan 5.000 / 10.000",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Payment Methods
                Text("Metode Pembayaran", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PaymentMethod.ALL.forEach { method ->
                        FilterChip(
                            selected = paymentMethod == method,
                            onClick = { onPaymentMethodChange(method) },
                            label = { Text(method.displayLabel) },
                            modifier = Modifier.testTag("checkout_method_${method.name.lowercase()}"),
                        )
                    }
                }

                // Cash Presets if Tunai
                if (paymentMethod == PaymentMethod.TUNAI) {
                    OutlinedTextField(
                        value = cashReceivedText,
                        onValueChange = onCashReceivedChange,
                        label = { Text("Uang Diterima (kosong = Uang Pas)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_cash_input"),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "Uang Pas" to totalAmount,
                            "20.000" to 20_000L,
                            "50.000" to 50_000L,
                            "100.000" to 100_000L,
                        ).forEach { (label, preset) ->
                            OutlinedButton(
                                onClick = { onCashReceivedChange(preset.toString()) },
                                modifier = Modifier.testTag("cash_preset_${label.lowercase().replace(" ", "_")}"),
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    val enteredCash = cashReceivedText.filter { it.isDigit() }.toLongOrNull() ?: totalAmount
                    val change = maxOf(0L, enteredCash - totalAmount)
                    Surface(
                        color = adimbaColors.successContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Kembalian", fontWeight = FontWeight.Bold, color = adimbaColors.success)
                            Text(
                                formatRupiah(change),
                                style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold),
                                color = adimbaColors.success,
                            )
                        }
                    }
                }

                // Customer selector
                ExposedDropdownMenuBox(
                    expanded = customerDropdownExpanded,
                    onExpandedChange = { customerDropdownExpanded = it },
                ) {
                    val selectedName = customers.firstOrNull { it.id == selectedCustomerId }?.name
                        ?: if (paymentMethod == PaymentMethod.KASBON) "Wajib Pilih Pelanggan..." else "Pelanggan Umum / Manual"
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = {},
                        readOnly = true,
                        label = {
                            Text(
                                if (paymentMethod == PaymentMethod.KASBON) "Pelanggan Kasbon (Wajib)"
                                else "Pilih Pelanggan (Opsional)"
                            )
                        },
                        isError = paymentMethod == PaymentMethod.KASBON && selectedCustomerId == null,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("checkout_customer_dropdown"),
                    )
                    ExposedDropdownMenu(
                        expanded = customerDropdownExpanded,
                        onDismissRequest = { customerDropdownExpanded = false },
                    ) {
                        if (paymentMethod != PaymentMethod.KASBON) {
                            DropdownMenuItem(
                                text = { Text("Pelanggan Umum / Manual") },
                                onClick = {
                                    onSelectCustomer(null)
                                    customerDropdownExpanded = false
                                },
                            )
                        }
                        customers.forEach { cust ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "${cust.name} ${if (cust.kasbonBalance > 0) "• Kasbon ${formatRupiah(cust.kasbonBalance)}" else ""}"
                                    )
                                },
                                onClick = {
                                    onSelectCustomer(cust.id)
                                    customerDropdownExpanded = false
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = customerNameText,
                    onValueChange = onCustomerNameChange,
                    label = { Text("Nama di Struk (Opsional)") },
                    placeholder = { Text("Pelanggan Umum") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = transactionNotes,
                    onValueChange = onNotesChange,
                    label = { Text("Catatan Internal Nota (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (discountAmount > 0L) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal", style = MaterialTheme.typography.bodySmall)
                            Text(formatRupiah(subtotal), style = MonoNumberStyle.copy(fontSize = 12.sp))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Diskon", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            Text("-${formatRupiah(discountAmount)}", style = MonoNumberStyle.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (paymentMethod == PaymentMethod.KASBON) "Total Kasbon" else "Total Bayar",
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            formatRupiah(totalAmount),
                            style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onSetStep(CheckoutStep.CART) },
                    modifier = Modifier.weight(0.9f).height(50.dp).testTag("checkout_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Kembali")
                }
                Button(
                    onClick = onSubmitCheckout,
                    modifier = Modifier.weight(1.4f).height(50.dp).testTag("checkout_submit_button"),
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (paymentMethod == PaymentMethod.KASBON) "Simpan Kasbon" else "Selesaikan Nota",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
