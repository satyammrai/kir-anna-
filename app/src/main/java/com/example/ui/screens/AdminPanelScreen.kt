package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminShopDetail
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.monoTextStyle
import com.example.util.exportAdminUsersCsv
import com.example.util.formatDisplayDateTime
import com.example.util.formatIndianNumber
import com.example.util.formatRupees
import com.example.util.initialsOf
import com.example.util.offsetDateKey
import com.example.util.todayDateKey

private enum class AdminUserFilter(val label: String) {
    ALL("All"),
    ACTIVE_TODAY("Active Today"),
    ACTIVE_WEEK("Active 7d"),
    WITH_BILLS("With Bills"),
    NEW_ONLY("No Bills Yet")
}

@Composable
fun AdminPanelScreen(
    ownerEmail: String,
    usersState: UiState<List<UserAccount>>,
    selectedShopDetail: UiState<AdminShopDetail>?,
    onSelectUser: (UserAccount) -> Unit,
    onDismissShopDetail: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(AdminUserFilter.ALL) }

    val todayKey = remember { todayDateKey() }
    val weekStartKey = remember { offsetDateKey(6) }

    val allUsers = (usersState as? UiState.Success)?.data.orEmpty()
    val filteredUsers = remember(allUsers, searchQuery, activeFilter, todayKey, weekStartKey) {
        val q = searchQuery.trim().lowercase()
        allUsers.filter { u ->
            val matchesFilter = when (activeFilter) {
                AdminUserFilter.ALL -> true
                AdminUserFilter.ACTIVE_TODAY -> u.lastActiveDateKey == todayKey
                AdminUserFilter.ACTIVE_WEEK -> u.lastActiveDateKey >= weekStartKey && u.lastActiveDateKey <= todayKey
                AdminUserFilter.WITH_BILLS -> u.billCount > 0L
                AdminUserFilter.NEW_ONLY -> u.billCount == 0L
            }
            val matchesQuery = q.isEmpty() ||
                u.displayName.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                u.shopName.lowercase().contains(q) ||
                u.userId.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val totalSignups = allUsers.size
    val activeToday = remember(allUsers, todayKey) { allUsers.count { it.lastActiveDateKey == todayKey } }
    val activeWeek = remember(allUsers, todayKey, weekStartKey) {
        allUsers.count { it.lastActiveDateKey >= weekStartKey && it.lastActiveDateKey <= todayKey }
    }
    val totalBills = remember(allUsers) { allUsers.sumOf { it.billCount } }
    val totalSales = remember(allUsers) { allUsers.sumOf { it.totalSales } }
    val totalProducts = remember(allUsers) { allUsers.sumOf { it.productCount } }
    val totalUdharCustomers = remember(allUsers) { allUsers.sumOf { it.udharCustomerCount } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Shop Settings"
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Admin Panel",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Owner read-only • $ownerEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { exportAdminUsersCsv(context, allUsers) },
                    enabled = allUsers.isNotEmpty(),
                    modifier = Modifier.testTag("admin_export_users_button")
                ) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = "Export users CSV",
                        tint = if (allUsers.isNotEmpty()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }
        }

        // Hero Platform Overview Banner
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
                color = Color.Transparent
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.9f)
                                )
                            ),
                            shape = MaterialTheme.shapes.large
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "LIVE PLATFORM SUMMARY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminHeroMetric(
                                label = "Total Signups",
                                value = formatIndianNumber(totalSignups.toDouble(), false),
                                icon = Icons.Filled.Group,
                                modifier = Modifier.weight(1f)
                            )
                            AdminHeroMetric(
                                label = "Active Today",
                                value = formatIndianNumber(activeToday.toDouble(), false),
                                icon = Icons.Filled.Today,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminHeroMetric(
                                label = "Total Bills",
                                value = formatIndianNumber(totalBills.toDouble(), false),
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                modifier = Modifier.weight(1f)
                            )
                            AdminHeroMetric(
                                label = "Total Sales",
                                value = formatRupees(totalSales),
                                icon = Icons.Filled.CurrencyRupee,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Secondary Totals Strip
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
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MiniStatColumn("Active 7d", formatIndianNumber(activeWeek.toDouble(), false))
                    MiniStatColumn("Products", formatIndianNumber(totalProducts.toDouble(), false))
                    MiniStatColumn("Udhar Accts", formatIndianNumber(totalUdharCustomers.toDouble(), false))
                }
            }
        }

        // Search Input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, email, shop, or UID...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_search_input")
            )
        }

        // Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdminUserFilter.entries) { entry ->
                    FilterChip(
                        selected = activeFilter == entry,
                        onClick = { activeFilter = entry },
                        label = { Text(entry.label) },
                        modifier = Modifier.testTag("admin_filter_${entry.name.lowercase()}")
                    )
                }
            }
        }

        // State Handling
        when (usersState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = "Admin Data Unavailable",
                        subtitle = usersState.message
                    )
                }
            }
            is UiState.Success -> {
                item {
                    Text(
                        text = "Registered Users (${filteredUsers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (filteredUsers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Group,
                            title = if (allUsers.isEmpty()) "No users synced yet" else "No matching users",
                            subtitle = if (allUsers.isEmpty()) {
                                "Users appear automatically when they sign in to KiranaBill v1.1+."
                            } else {
                                "Try clearing your search or choosing a different filter."
                            }
                        )
                    }
                } else {
                    items(filteredUsers, key = { it.userId.ifBlank { it.id } }) { user ->
                        AdminUserCard(
                            user = user,
                            isActiveToday = user.lastActiveDateKey == todayKey,
                            onClick = { onSelectUser(user) }
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (selectedShopDetail != null) {
        AdminShopDetailSheet(
            detailState = selectedShopDetail,
            onDismiss = onDismissShopDetail
        )
    }
}

@Composable
private fun AdminHeroMetric(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
            Text(
                value,
                style = monoTextStyle(18, FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = monoTextStyle(15, FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AdminUserCard(
    user: UserAccount,
    isActiveToday: Boolean,
    onClick: () -> Unit
) {
    val uid = user.userId.ifBlank { user.id }
    val avatarBg = if (isActiveToday) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val avatarFg = if (isActiveToday) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("admin_user_card_$uid")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(avatarBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initialsOf(user.displayName.ifBlank { user.email }),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = avatarFg
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user.displayName.ifBlank { "Kirana Owner" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActiveToday) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (user.shopName.isNotBlank()) {
                        Text(
                            text = user.shopName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = user.email.ifBlank { uid },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "v${user.appVersion.ifBlank { "1.1" }}",
                        style = monoTextStyle(10, FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Metrics strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminUserStatPill("Bills", user.billCount.toString(), Modifier.weight(1f))
                AdminUserStatPill("Sales", formatRupees(user.totalSales), Modifier.weight(1.3f))
                AdminUserStatPill("Items", user.productCount.toString(), Modifier.weight(1f))
                AdminUserStatPill("Udhar", user.udharCustomerCount.toString(), Modifier.weight(1f))
            }

            // Dates row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Joined: ${formatDisplayDateTime(user.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Seen: ${user.lastActiveDateKey.ifBlank { "-" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AdminUserStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = monoTextStyle(12, FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
