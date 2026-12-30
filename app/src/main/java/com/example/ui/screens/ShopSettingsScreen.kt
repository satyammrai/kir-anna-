package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Bill
import com.example.data.model.Product
import com.example.data.model.ShopProfile
import com.example.data.model.UdharCustomer
import com.example.data.model.UdharEntry
import com.example.ui.components.QrCodeCard
import com.example.ui.theme.ThemePreference
import com.example.util.buildUpiPaymentUri
import com.example.util.exportFullBackupJson
import com.example.util.isValidUpiId
import com.example.util.launchUpiTestIntent

@Composable
fun ShopSettingsScreen(
    userEmail: String,
    shopProfile: ShopProfile,
    products: List<Product>,
    bills: List<Bill>,
    customers: List<UdharCustomer>,
    udharEntries: List<UdharEntry>,
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    onSaveProfile: (
        shopName: String,
        phone: String,
        address: String,
        gstNumber: String,
        upiId: String,
        upiVerified: Boolean,
        billPrefix: String,
        receiptFooter: String
    ) -> Unit,
    onSignOut: () -> Unit,
    onOpenAdminPanel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var shopName by remember(shopProfile.shopName) { mutableStateOf(shopProfile.shopName) }
    var phone by remember(shopProfile.phone) { mutableStateOf(shopProfile.phone) }
    var address by remember(shopProfile.address) { mutableStateOf(shopProfile.address) }
    var gstNumber by remember(shopProfile.gstNumber) { mutableStateOf(shopProfile.gstNumber) }
    var upiId by remember(shopProfile.upiId) { mutableStateOf(shopProfile.upiId) }
    var billPrefix by remember(shopProfile.billPrefix) { mutableStateOf(shopProfile.billPrefix) }
    var footer by remember(shopProfile.receiptFooter) { mutableStateOf(shopProfile.receiptFooter) }
    var showTestQrDialog by remember { mutableStateOf(false) }

    val upiValid = upiId.isBlank() || isValidUpiId(upiId)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Shop Settings", style = MaterialTheme.typography.headlineSmall)

        // Cloud Account Status
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Cloud Backup Active", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = userEmail.ifBlank { "Google Account" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
                TextButton(onClick = onSignOut) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_sign_out))
                }
            }
        }

        // Owner-only Admin Panel entry (strictly hidden from regular users)
        if (onOpenAdminPanel != null) {
            Surface(
                onClick = onOpenAdminPanel,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_admin_panel_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                "Owner Admin Panel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                "View total signups, active shops & billing stats",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = "Open Admin Panel",
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        // Shop Info Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Store Profile & Receipt Header", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it.take(80) },
                    label = { Text("Shop Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("shop_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.filter { c -> c.isDigit() }.take(10) },
                        label = { Text("Shop Phone") },
                        prefix = { Text("+91 ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = billPrefix,
                        onValueChange = { billPrefix = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                        label = { Text("Bill Prefix") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(200) },
                    label = { Text("Shop Address") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gstNumber,
                    onValueChange = { gstNumber = it.uppercase().take(20) },
                    label = { Text("GST Number (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = footer,
                    onValueChange = { footer = it.take(160) },
                    label = { Text("Receipt Footer Message") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // UPI Payment QR Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("UPI QR Payments", style = MaterialTheme.typography.titleMedium)
                    }
                    if (shopProfile.upiVerified && isValidUpiId(upiId)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = "Verified",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Verified",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it.trim().take(100) },
                    label = { Text("Merchant UPI ID (e.g. store@okaxis)") },
                    isError = !upiValid,
                    supportingText = {
                        if (!upiValid) Text("Enter a valid UPI ID like name@upi or number@ybl")
                        else Text(stringResource(R.string.upi_test_note))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("shop_upi_input")
                )
                OutlinedButton(
                    onClick = { showTestQrDialog = true },
                    enabled = isValidUpiId(upiId),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Test ₹1 UPI Payment QR")
                }
            }
        }

        Button(
            onClick = {
                val keepVerified = shopProfile.upiVerified && upiId.trim() == shopProfile.upiId.trim()
                onSaveProfile(shopName, phone, address, gstNumber, upiId, keepVerified, billPrefix, footer)
            },
            enabled = shopName.trim().isNotEmpty() && upiValid,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_shop_settings_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save Shop Settings")
        }

        // Appearance Theme
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemePreference.entries.forEachIndexed { idx, pref ->
                        SegmentedButton(
                            selected = themePreference == pref,
                            onClick = { onThemeChange(pref) },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3)
                        ) {
                            Text(
                                when (pref) {
                                    ThemePreference.SYSTEM -> "Auto"
                                    ThemePreference.LIGHT -> "Light"
                                    ThemePreference.DARK -> "Dark"
                                }
                            )
                        }
                    }
                }
            }
        }

        // Safety & Precautions Card (from PDF Section 7)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Store Safety & Best Practices", style = MaterialTheme.typography.titleMedium)
                }
                Text("• Send WhatsApp bills only to customers who shared their phone number.", style = MaterialTheme.typography.bodySmall)
                Text("• Test your UPI QR with a small ₹1 payment before regular billing.", style = MaterialTheme.typography.bodySmall)
                Text("• Export a JSON/CSV backup periodically for extra peace of mind.", style = MaterialTheme.typography.bodySmall)
                Text("• Use Image / Print on receipts to print via any Bluetooth thermal printer app.", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        exportFullBackupJson(context, shopProfile, products, bills, customers, udharEntries)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_export_backup))
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    if (showTestQrDialog && isValidUpiId(upiId)) {
        val testUri = remember(upiId, shopName) {
            buildUpiPaymentUri(upiId, shopName.ifBlank { "Kirana Store" }, 1.0, "KiranaBill UPI Test")
        }
        AlertDialog(
            onDismissRequest = { showTestQrDialog = false },
            title = { Text("Test ₹1 UPI Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QrCodeCard(upiUri = testUri, upiId = upiId, amount = 1.0)
                    OutlinedButton(
                        onClick = { launchUpiTestIntent(context, upiId, shopName, 1.0) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open UPI App on This Phone")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveProfile(shopName, phone, address, gstNumber, upiId, true, billPrefix, footer)
                        showTestQrDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text("Mark Verified") }
            },
            dismissButton = {
                TextButton(onClick = { showTestQrDialog = false }) { Text("Close") }
            }
        )
    }
}
