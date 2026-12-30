package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CartLine
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductUnit
import com.example.data.model.ShopProfile
import com.example.ui.theme.monoTextStyle
import com.example.ui.viewmodel.BillingCartState
import com.example.util.buildUpiPaymentUri
import com.example.util.formatQty
import com.example.util.formatRupees
import com.example.util.isValidUpiId
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutSheet(
    cart: BillingCartState,
    shopProfile: ShopProfile,
    onDismiss: () -> Unit,
    onIncrementPack: (CartLine) -> Unit,
    onDecrementPack: (CartLine) -> Unit,
    onEditLoose: (CartLine) -> Unit,
    onRemoveLine: (String) -> Unit,
    onDiscountChange: (Double) -> Unit,
    onCustomerNameChange: (String) -> Unit,
    onCustomerPhoneChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    onCashTenderedChange: (String) -> Unit,
    onClearCart: () -> Unit,
    onConfirmBill: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var discountText by remember {
        mutableStateOf(if (cart.discountAmount > 0.0) cart.discountAmount.toString().removeSuffix(".0") else "")
    }

    val tenderedAmount = cart.cashTenderedText.toDoubleOrNull() ?: cart.totalAmount
    val changeToReturn = max(0.0, tenderedAmount - cart.totalAmount)
    val hasValidUpi = isValidUpiId(shopProfile.upiId)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Checkout (${cart.itemCount} items)",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Next Bill: ${shopProfile.billPrefix}-${shopProfile.nextBillSeq.toString().padStart(4, '0')}",
                        style = monoTextStyle(fontSize = 12, fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        onClearCart()
                        onDismiss()
                    }) {
                        Text("Clear", color = MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close checkout")
                    }
                }
            }

            // Line items
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    cart.lines.forEachIndexed { idx, line ->
                        val unit = line.product.parsedUnit()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = line.product.name,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${formatQty(line.quantity, unit)} × ${formatRupees(line.product.sellingPrice)}",
                                    style = monoTextStyle(fontSize = 12, fontWeight = FontWeight.Normal),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (unit == ProductUnit.PACK) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onDecrementPack(line) }) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = line.quantity.toInt().toString(),
                                        style = monoTextStyle(fontSize = 14, fontWeight = FontWeight.Bold)
                                    )
                                    IconButton(onClick = { onIncrementPack(line) }) {
                                        Icon(Icons.Filled.Add, contentDescription = "Increase quantity", modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else {
                                TextButton(onClick = { onEditLoose(line) }) {
                                    Text("Edit wt")
                                }
                            }
                            Text(
                                text = formatRupees(line.lineTotal),
                                style = monoTextStyle(fontSize = 14, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(start = 4.dp)
                            )
                            IconButton(onClick = { onRemoveLine(line.product.id) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Remove item",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < cart.lines.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }

            // Discount & Totals
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = discountText,
                    onValueChange = { raw ->
                        if (raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) {
                            discountText = raw
                            onDiscountChange(raw.toDoubleOrNull() ?: 0.0)
                        }
                    },
                    label = { Text("Discount (₹)") },
                    prefix = { Text("₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1.2f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "TOTAL PAYABLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = formatRupees(cart.totalAmount),
                            style = monoTextStyle(fontSize = 22, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Payment Mode Selector
            Text(
                text = "Payment Method",
                style = MaterialTheme.typography.titleMedium
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                PaymentMethod.entries.forEachIndexed { idx, method ->
                    val icon = when (method) {
                        PaymentMethod.UPI -> Icons.Filled.QrCode2
                        PaymentMethod.CASH -> Icons.Filled.CurrencyRupee
                        PaymentMethod.UDHAR -> Icons.Filled.AccountBalanceWallet
                    }
                    SegmentedButton(
                        selected = cart.paymentMethod == method,
                        onClick = { onPaymentMethodChange(method) },
                        shape = SegmentedButtonDefaults.itemShape(idx, PaymentMethod.entries.size),
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("payment_method_${method.name.lowercase()}")
                    ) {
                        Text(method.label)
                    }
                }
            }

            // Conditional Payment Panel
            when (cart.paymentMethod) {
                PaymentMethod.UPI -> {
                    if (hasValidUpi) {
                        val uri = remember(shopProfile.upiId, shopProfile.shopName, cart.totalAmount, shopProfile.nextBillSeq) {
                            buildUpiPaymentUri(
                                upiId = shopProfile.upiId,
                                payeeName = shopProfile.shopName,
                                amount = cart.totalAmount,
                                note = "Bill ${shopProfile.billPrefix}-${shopProfile.nextBillSeq}"
                            )
                        }
                        QrCodeCard(
                            upiUri = uri,
                            upiId = shopProfile.upiId,
                            amount = cart.totalAmount
                        )
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Add your Shop UPI ID in the Shop tab to display a scannable payment QR code here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                PaymentMethod.CASH -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Quick Cash Received", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(100, 200, 500, 2000).forEach { noteVal ->
                                    FilterChip(
                                        selected = cart.cashTenderedText == noteVal.toString(),
                                        onClick = { onCashTenderedChange(noteVal.toString()) },
                                        label = { Text("₹$noteVal") }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = cart.cashTenderedText,
                                onValueChange = { raw ->
                                    if (raw.all { it.isDigit() || it == '.' }) onCashTenderedChange(raw)
                                },
                                label = { Text("Cash Received (optional)") },
                                prefix = { Text("₹") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (cart.cashTenderedText.isNotBlank()) {
                                val rawTendered = cart.cashTenderedText.toDoubleOrNull() ?: 0.0
                                val isShort = rawTendered < cart.totalAmount
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isShort) "Short by:" else "Change to return:",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = formatRupees(
                                            if (isShort) cart.totalAmount - rawTendered else changeToReturn
                                        ),
                                        style = monoTextStyle(fontSize = 18, fontWeight = FontWeight.Bold),
                                        color = if (isShort) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                PaymentMethod.UDHAR -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "This bill will be added to the customer's Udhar (credit) ledger automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Customer details (for WhatsApp & Udhar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = cart.customerName,
                    onValueChange = onCustomerNameChange,
                    label = {
                        Text(if (cart.paymentMethod == PaymentMethod.UDHAR) "Customer Name *" else "Customer Name")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_customer_name")
                )
                OutlinedTextField(
                    value = cart.customerPhone,
                    onValueChange = onCustomerPhoneChange,
                    label = { Text("WhatsApp No.") },
                    prefix = { Text("+91 ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_customer_phone")
                )
            }
            Text(
                text = stringResource(R.string.whatsapp_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = cart.note,
                onValueChange = onNoteChange,
                label = { Text("Bill Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onConfirmBill,
                enabled = !cart.isSubmitting && cart.lines.isNotEmpty() &&
                    (cart.paymentMethod != PaymentMethod.UDHAR || cart.customerName.trim().isNotEmpty()),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("complete_bill_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                if (cart.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Saving Bill...")
                } else {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (cart.paymentMethod) {
                            PaymentMethod.UPI -> "Payment Received · Save Bill"
                            PaymentMethod.CASH -> "Save Cash Bill (${formatRupees(cart.totalAmount)})"
                            PaymentMethod.UDHAR -> "Add to Udhar · Save Bill"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
