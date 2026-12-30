package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.ui.theme.CashGreen
import com.example.ui.theme.SaffronSecondary
import com.example.ui.theme.UpiTertiary
import com.example.ui.theme.monoTextStyle
import com.example.util.formatQty
import com.example.util.formatRupees
import com.example.util.generateUpiQrBitmap
import com.example.data.model.ProductUnit
import kotlin.math.round

@Composable
fun PaymentBadge(
    method: PaymentMethod,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon) = when (method) {
        PaymentMethod.UPI -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Filled.QrCode2
        )
        PaymentMethod.CASH -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Filled.CurrencyRupee
        )
        PaymentMethod.UDHAR -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Filled.AccountBalanceWallet
        )
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = method.label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun QrCodeCard(
    upiUri: String,
    upiId: String,
    amount: Double,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(upiUri) { generateUpiQrBitmap(upiUri, 520) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatRupees(amount),
                style = monoTextStyle(fontSize = 26, fontWeight = FontWeight.Bold),
                color = Color(0xFF1A1916)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Scan with any UPI app",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF5D5950)
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "UPI payment QR code for ${formatRupees(amount)}",
                    modifier = Modifier
                        .size(210.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = Color(0xFFF3F4F6),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = upiId,
                    style = monoTextStyle(fontSize = 12, fontWeight = FontWeight.Medium),
                    color = Color(0xFF1E1B4B),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LooseWeightDialog(
    product: Product,
    initialQtyKg: Double = 0.5,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    // mode 0 = By Weight (kg/g), mode 1 = By ₹ Amount ("₹50 ki cheeni")
    var mode by remember { mutableIntStateOf(0) }
    var weightInput by remember {
        mutableStateOf(
            if (initialQtyKg > 0.0) initialQtyKg.toString().removeSuffix(".0") else "0.5"
        )
    }
    var amountInput by remember { mutableStateOf("") }

    val computedKg = remember(mode, weightInput, amountInput, product.sellingPrice) {
        if (mode == 0) {
            (weightInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        } else {
            val rs = amountInput.toDoubleOrNull() ?: 0.0
            com.example.util.computeWeightFromAmount(rs, product.sellingPrice)
        }
    }
    val computedTotal = remember(computedKg, product.sellingPrice) {
        round(computedKg * product.sellingPrice * 100.0) / 100.0
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Scale,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${formatRupees(product.sellingPrice)} / kg",
                    style = monoTextStyle(fontSize = 14, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("By Weight") }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("By ₹ Amount") }
                }

                if (mode == 0) {
                    val presets = listOf(0.1 to "100g", 0.25 to "250g", 0.5 to "500g", 0.75 to "750g", 1.0 to "1 kg", 2.0 to "2 kg", 5.0 to "5 kg")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        presets.forEach { (kg, label) ->
                            val selected = kotlin.math.abs(computedKg - kg) < 0.001
                            FilterChip(
                                selected = selected,
                                onClick = { weightInput = kg.toString() },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { raw ->
                            if (raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) {
                                weightInput = raw
                            }
                        },
                        label = { Text("Weight in kg") },
                        suffix = { Text("kg") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("loose_weight_input")
                    )
                } else {
                    val rupeePresets = listOf(20, 50, 100, 200, 500)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rupeePresets.forEach { amt ->
                            FilterChip(
                                selected = amountInput == amt.toString(),
                                onClick = { amountInput = amt.toString() },
                                label = { Text("₹$amt") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { raw ->
                            if (raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) {
                                amountInput = raw
                            }
                        },
                        label = { Text("Customer wants worth (₹)") },
                        prefix = { Text("₹") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (computedKg > 0) formatQty(computedKg, ProductUnit.KG) else "0 g",
                            style = monoTextStyle(fontSize = 15, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = formatRupees(computedTotal),
                            style = monoTextStyle(fontSize = 20, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (computedKg > 0.0) onConfirm(computedKg) },
                enabled = computedKg > 0.0,
                modifier = Modifier.testTag("confirm_loose_weight_button")
            ) {
                Text("Add to Bill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SegmentedPaymentBar(
    upiTotal: Double,
    cashTotal: Double,
    udharTotal: Double,
    modifier: Modifier = Modifier
) {
    val total = (upiTotal + cashTotal + udharTotal).coerceAtLeast(0.0)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(RoundedCornerShape(999.dp))
    ) {
        drawRoundRect(color = trackColor, cornerRadius = CornerRadius(size.height / 2, size.height / 2))
        if (total <= 0.0) return@Canvas
        val upiW = ((upiTotal / total) * size.width).toFloat()
        val cashW = ((cashTotal / total) * size.width).toFloat()
        val udharW = (size.width - upiW - cashW).coerceAtLeast(0f)

        var x = 0f
        if (upiW > 0f) {
            drawRect(color = UpiTertiary, topLeft = Offset(x, 0f), size = Size(upiW, size.height))
            x += upiW
        }
        if (cashW > 0f) {
            drawRect(color = CashGreen, topLeft = Offset(x, 0f), size = Size(cashW, size.height))
            x += cashW
        }
        if (udharW > 0f) {
            drawRect(color = SaffronSecondary, topLeft = Offset(x, 0f), size = Size(udharW, size.height))
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(onClick = onPrimaryAction) {
                    Text(primaryActionLabel)
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onSecondaryAction) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    accentColor: Color,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = monoTextStyle(fontSize = 18, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
