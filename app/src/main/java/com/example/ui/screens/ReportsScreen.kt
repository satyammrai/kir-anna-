package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Bill
import com.example.data.model.BillStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ShopProfile
import com.example.data.model.UdharCustomer
import com.example.data.model.UdharEntry
import com.example.data.model.UdharEntryType
import com.example.data.model.UdharPaymentMode
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentBadge
import com.example.ui.components.SegmentedPaymentBar
import com.example.ui.components.StatTile
import com.example.ui.theme.CashGreen
import com.example.ui.theme.SaffronSecondary
import com.example.ui.theme.UpiTertiary
import com.example.ui.theme.monoTextStyle
import com.example.util.exportBillsCsv
import com.example.util.exportFullBackupJson
import com.example.util.formatDisplayTime
import com.example.util.formatRupees
import com.example.util.formatShortDate
import com.example.util.offsetDateKey
import com.example.util.todayDateKey

private enum class ReportRange(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    WEEK("7 Days"),
    MONTH("30 Days"),
    ALL("All Time")
}

@Composable
fun ReportsScreen(
    shopProfile: ShopProfile,
    products: List<Product>,
    billsState: UiState<List<Bill>>,
    customers: List<UdharCustomer>,
    udharEntries: List<UdharEntry>,
    onOpenBillReceipt: (Bill) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var range by remember { mutableStateOf(ReportRange.TODAY) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Sales Reports", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "UPI, Cash, Udhar & drawer summary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ReportRange.entries) { entry ->
                FilterChip(
                    selected = range == entry,
                    onClick = { range = entry },
                    label = { Text(entry.label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (billsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Box(Modifier.padding(16.dp)) {
                EmptyStateCard(Icons.Filled.BarChart, "Could not load reports", billsState.message)
            }
            is UiState.Success -> {
                val allBills = billsState.data
                val today = remember { todayDateKey() }
                val yesterday = remember { offsetDateKey(1) }
                val weekStart = remember { offsetDateKey(6) }
                val monthStart = remember { offsetDateKey(29) }

                val inRange: (String) -> Boolean = remember(range, today, yesterday, weekStart, monthStart) {
                    { key: String ->
                        when (range) {
                            ReportRange.TODAY -> key == today
                            ReportRange.YESTERDAY -> key == yesterday
                            ReportRange.WEEK -> key >= weekStart && key <= today
                            ReportRange.MONTH -> key >= monthStart && key <= today
                            ReportRange.ALL -> true
                        }
                    }
                }

                val filteredBills = remember(allBills, inRange) {
                    allBills.filter { inRange(it.dateKey) }
                }
                val validBills = remember(filteredBills) {
                    filteredBills.filter { it.parsedStatus() == BillStatus.COMPLETED }
                }
                val totalSales = remember(validBills) { validBills.sumOf { it.totalAmount } }
                val upiSales = remember(validBills) {
                    validBills.filter { it.parsedPaymentMethod() == PaymentMethod.UPI }.sumOf { it.totalAmount }
                }
                val cashSales = remember(validBills) {
                    validBills.filter { it.parsedPaymentMethod() == PaymentMethod.CASH }.sumOf { it.totalAmount }
                }
                val udharSales = remember(validBills) {
                    validBills.filter { it.parsedPaymentMethod() == PaymentMethod.UDHAR }.sumOf { it.totalAmount }
                }
                val upiCount = validBills.count { it.parsedPaymentMethod() == PaymentMethod.UPI }
                val cashCount = validBills.count { it.parsedPaymentMethod() == PaymentMethod.CASH }
                val udharCount = validBills.count { it.parsedPaymentMethod() == PaymentMethod.UDHAR }

                val udharCashCollected = remember(udharEntries, inRange) {
                    udharEntries.filter {
                        inRange(it.dateKey) &&
                            it.parsedType() == UdharEntryType.PAYMENT &&
                            it.parsedMode() == UdharPaymentMode.CASH
                    }.sumOf { it.amount }
                }
                val udharUpiCollected = remember(udharEntries, inRange) {
                    udharEntries.filter {
                        inRange(it.dateKey) &&
                            it.parsedType() == UdharEntryType.PAYMENT &&
                            it.parsedMode() == UdharPaymentMode.UPI
                    }.sumOf { it.amount }
                }

                val topItems = remember(validBills) {
                    validBills
                        .flatMap { it.items }
                        .groupBy { it.name }
                        .map { (name, list) ->
                            val unit = list.first().parsedUnit()
                            val qty = list.sumOf { it.quantity }
                            val total = list.sumOf { it.lineTotal }
                            Triple(name, qty to unit, total)
                        }
                        .sortedByDescending { it.third }
                        .take(5)
                }

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Hero Total Sales Card
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column {
                                        Text(
                                            text = "${range.label.uppercase()} TOTAL SALES",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = formatRupees(totalSales),
                                            style = monoTextStyle(fontSize = 30, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "${validBills.size} bill${if (validBills.size == 1) "" else "s"}",
                                            style = monoTextStyle(fontSize = 12, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                SegmentedPaymentBar(
                                    upiTotal = upiSales,
                                    cashTotal = cashSales,
                                    udharTotal = udharSales
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Avg bill: ${formatRupees(if (validBills.isEmpty()) 0.0 else totalSales / validBills.size)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Cash in drawer: ${formatRupees(cashSales + udharCashCollected)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Breakdown tiles
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatTile(
                                label = "UPI QR",
                                value = formatRupees(upiSales),
                                accentColor = UpiTertiary,
                                subtitle = "$upiCount bills",
                                modifier = Modifier.weight(1f)
                            )
                            StatTile(
                                label = "Cash",
                                value = formatRupees(cashSales),
                                accentColor = CashGreen,
                                subtitle = "$cashCount bills",
                                modifier = Modifier.weight(1f)
                            )
                            StatTile(
                                label = "Udhar",
                                value = formatRupees(udharSales),
                                accentColor = SaffronSecondary,
                                subtitle = "$udharCount bills",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (udharCashCollected + udharUpiCollected > 0.0) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Udhar Collected (Jama)", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Cash ${formatRupees(udharCashCollected)} · UPI ${formatRupees(udharUpiCollected)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatRupees(udharCashCollected + udharUpiCollected),
                                        style = monoTextStyle(fontSize = 17, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // Export & Backup actions
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { exportBillsCsv(context, filteredBills) },
                                enabled = filteredBills.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export CSV")
                            }
                            OutlinedButton(
                                onClick = {
                                    exportFullBackupJson(context, shopProfile, products, allBills, customers, udharEntries)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("JSON Backup")
                            }
                        }
                    }

                    // Top Selling Items
                    if (topItems.isNotEmpty()) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Top Selling Items", style = MaterialTheme.typography.titleMedium)
                                    topItems.forEachIndexed { idx, (name, qtyAndUnit, amount) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${idx + 1}. $name",
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                Text(
                                                    text = com.example.util.formatQty(qtyAndUnit.first, qtyAndUnit.second) + " sold",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = formatRupees(amount),
                                                style = monoTextStyle(fontSize = 13, fontWeight = FontWeight.SemiBold)
                                            )
                                        }
                                        if (idx < topItems.lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Bills (${filteredBills.size})",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    if (filteredBills.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                title = "No bills in ${range.label.lowercase()}",
                                subtitle = "Completed bills will appear here with instant payment breakdowns and WhatsApp re-share."
                            )
                        }
                    } else {
                        items(filteredBills, key = { it.id }) { bill ->
                            BillHistoryRow(
                                bill = bill,
                                onClick = { onOpenBillReceipt(bill) }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(18.dp)) }
                }
            }
        }
    }
}

@Composable
private fun BillHistoryRow(
    bill: Bill,
    onClick: () -> Unit
) {
    val isVoided = bill.parsedStatus() == BillStatus.VOIDED
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = bill.billNumber,
                        style = monoTextStyle(fontSize = 14, fontWeight = FontWeight.Bold)
                    )
                    PaymentBadge(bill.parsedPaymentMethod())
                    if (isVoided) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "VOIDED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${formatShortDate(bill.dateKey)} · ${formatDisplayTime(bill.createdAt)} · ${bill.items.size} item${if (bill.items.size == 1) "" else "s"}" +
                        if (bill.customerName.isNotBlank()) " · ${bill.customerName}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = formatRupees(bill.totalAmount),
                style = monoTextStyle(fontSize = 16, fontWeight = FontWeight.Bold),
                color = if (isVoided) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
