package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ShopProfile
import com.example.data.model.UdharCustomer
import com.example.data.model.UdharEntry
import com.example.data.model.UdharEntryType
import com.example.data.model.UdharPaymentMode
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.monoTextStyle
import com.example.util.buildUdharReminderText
import com.example.util.formatDisplayDateTime
import com.example.util.formatRupees
import com.example.util.initialsOf
import com.example.util.shareTextOnWhatsApp

@Composable
fun UdharScreen(
    shopProfile: ShopProfile,
    customersState: UiState<List<UdharCustomer>>,
    entriesState: UiState<List<UdharEntry>>,
    onRecordTransaction: (
        customer: UdharCustomer?,
        name: String,
        phone: String,
        type: UdharEntryType,
        mode: UdharPaymentMode,
        amount: Double,
        note: String,
        onDone: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var activeTxCustomer by remember { mutableStateOf<UdharCustomer?>(null) }
    var activeTxType by remember { mutableStateOf(UdharEntryType.PAYMENT) }
    var showTxDialog by remember { mutableStateOf(false) }
    var selectedHistoryCustomerId by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text("Udhar Khata", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Track customer credit and record Jama payments",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (customersState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.padding(16.dp)) {
                    EmptyStateCard(Icons.Filled.AccountBalanceWallet, "Could not load Udhar", customersState.message)
                }
                is UiState.Success -> {
                    val customers = customersState.data
                    val totalDue = remember(customers) { customers.sumOf { it.totalDue } }
                    val pendingCount = remember(customers) { customers.count { it.totalDue > 0.0 } }

                    // Summary KPI card
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL PENDING UDHAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = formatRupees(totalDue),
                                    style = monoTextStyle(fontSize = 26, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "$pendingCount pending",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (customers.isNotEmpty()) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search customer name or phone...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (search.isNotEmpty()) {
                                    IconButton(onClick = { search = "" }) {
                                        Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    val filtered = remember(customers, search) {
                        val q = search.trim()
                        customers.filter {
                            q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.phone.contains(q)
                        }
                    }

                    if (customers.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Filled.AccountBalanceWallet,
                                title = "No Udhar accounts yet",
                                subtitle = "Bills marked as Udhar automatically appear here, or tap + to add a customer balance.",
                                primaryActionLabel = "Add Udhar Entry",
                                onPrimaryAction = {
                                    activeTxCustomer = null
                                    activeTxType = UdharEntryType.CREDIT
                                    showTxDialog = true
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { cust ->
                                UdharCustomerCard(
                                    customer = cust,
                                    onOpenHistory = { selectedHistoryCustomerId = cust.id },
                                    onCollectPayment = {
                                        activeTxCustomer = cust
                                        activeTxType = UdharEntryType.PAYMENT
                                        showTxDialog = true
                                    },
                                    onSendReminder = {
                                        val msg = buildUdharReminderText(shopProfile, cust)
                                        shareTextOnWhatsApp(context, cust.phone, msg)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                activeTxCustomer = null
                activeTxType = UdharEntryType.CREDIT
                showTxDialog = true
            },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_udhar_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Udhar entry")
        }
    }

    if (showTxDialog) {
        UdharTransactionDialog(
            existingCustomer = activeTxCustomer,
            initialType = activeTxType,
            onDismiss = { showTxDialog = false },
            onSubmit = { name, phone, type, mode, amount, note ->
                onRecordTransaction(activeTxCustomer, name, phone, type, mode, amount, note) {
                    showTxDialog = false
                }
            }
        )
    }

    val liveHistoryCustomer = remember(customersState, selectedHistoryCustomerId) {
        val id = selectedHistoryCustomerId ?: return@remember null
        (customersState as? UiState.Success)?.data?.firstOrNull { it.id == id }
    }
    liveHistoryCustomer?.let { cust ->
        val entries = (entriesState as? UiState.Success)?.data
            ?.filter { it.customerId == cust.id }
            .orEmpty()
        CustomerLedgerSheet(
            customer = cust,
            entries = entries,
            onDismiss = { selectedHistoryCustomerId = null },
            onAddCredit = {
                activeTxCustomer = cust
                activeTxType = UdharEntryType.CREDIT
                showTxDialog = true
            },
            onCollectPayment = {
                activeTxCustomer = cust
                activeTxType = UdharEntryType.PAYMENT
                showTxDialog = true
            }
        )
    }
}

@Composable
private fun UdharCustomerCard(
    customer: UdharCustomer,
    onOpenHistory: () -> Unit,
    onCollectPayment: () -> Unit,
    onSendReminder: () -> Unit
) {
    val hasDue = customer.totalDue > 0.0
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenHistory)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (hasDue) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initialsOf(customer.name),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (hasDue) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(customer.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (customer.phone.isNotBlank()) "+91 ${customer.phone}" else "No phone added",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatRupees(customer.totalDue),
                        style = monoTextStyle(fontSize = 18, fontWeight = FontWeight.Bold),
                        color = if (hasDue) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (hasDue) "Due" else "Settled",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasDue) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (hasDue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSendReminder,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WhatsAppGreen)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remind")
                    }
                    Button(
                        onClick = onCollectPayment,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Collect (Jama)")
                    }
                }
            }
        }
    }
}

@Composable
private fun UdharTransactionDialog(
    existingCustomer: UdharCustomer?,
    initialType: UdharEntryType,
    onDismiss: () -> Unit,
    onSubmit: (String, String, UdharEntryType, UdharPaymentMode, Double, String) -> Unit
) {
    var type by remember { mutableStateOf(initialType) }
    var name by remember(existingCustomer) { mutableStateOf(existingCustomer?.name.orEmpty()) }
    var phone by remember(existingCustomer) { mutableStateOf(existingCustomer?.phone.orEmpty()) }
    var amountText by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(UdharPaymentMode.CASH) }
    var note by remember { mutableStateOf("") }

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val valid = name.trim().isNotEmpty() && amount > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (type == UdharEntryType.PAYMENT) "Collect Payment (Jama)"
                else "Add Udhar (Credit)"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = type == UdharEntryType.PAYMENT,
                        onClick = { type = UdharEntryType.PAYMENT },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Got Paid") }
                    SegmentedButton(
                        selected = type == UdharEntryType.CREDIT,
                        onClick = { type = UdharEntryType.CREDIT },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Gave Udhar") }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() }.take(10) },
                    label = { Text("Phone (for WhatsApp)") },
                    prefix = { Text("+91 ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        if (raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) {
                            amountText = raw
                        }
                    },
                    label = { Text("Amount (₹) *") },
                    prefix = { Text("₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == UdharEntryType.PAYMENT) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = mode == UdharPaymentMode.CASH,
                            onClick = { mode = UdharPaymentMode.CASH },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("Cash") }
                        SegmentedButton(
                            selected = mode == UdharPaymentMode.UPI,
                            onClick = { mode = UdharPaymentMode.UPI },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("UPI") }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(160) },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosenMode = if (type == UdharEntryType.CREDIT) UdharPaymentMode.BILL else mode
                    onSubmit(name.trim(), phone.trim(), type, chosenMode, amount, note.trim())
                },
                enabled = valid
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerLedgerSheet(
    customer: UdharCustomer,
    entries: List<UdharEntry>,
    onDismiss: () -> Unit,
    onAddCredit: () -> Unit,
    onCollectPayment: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(customer.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Balance: ${formatRupees(customer.totalDue)}",
                        style = monoTextStyle(fontSize = 15, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onAddCredit, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Give Udhar")
                }
                Button(onClick = onCollectPayment, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Collect (Jama)")
                }
            }

            HorizontalDivider()

            if (entries.isEmpty()) {
                Text(
                    "No transactions recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        val isCredit = entry.parsedType() == UdharEntryType.CREDIT
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isCredit) MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.primaryContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCredit) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                    contentDescription = null,
                                    tint = if (isCredit) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isCredit -> "Udhar Given"
                                        entry.parsedMode() == UdharPaymentMode.BILL -> "Voided Bill Reversal"
                                        else -> "Payment (${entry.parsedMode().label})"
                                    },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = (if (entry.note.isNotBlank()) "${entry.note} · " else "") +
                                        formatDisplayDateTime(entry.createdAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = (if (isCredit) "+" else "-") + formatRupees(entry.amount),
                                style = monoTextStyle(fontSize = 15, fontWeight = FontWeight.Bold),
                                color = if (isCredit) MaterialTheme.colorScheme.secondary else Color(0xFF0B6B4F)
                            )
                        }
                    }
                }
            }
        }
    }
}
