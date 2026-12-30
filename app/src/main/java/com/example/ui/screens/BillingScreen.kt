package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CartLine
import com.example.data.model.Product
import com.example.data.model.ProductUnit
import com.example.data.model.ShopProfile
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.monoTextStyle
import com.example.ui.viewmodel.BillingCartState
import com.example.util.formatQty
import com.example.util.formatRupees
import com.example.util.formatStockCompact

private enum class BillingFilter(val label: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    PACK("Packaged"),
    LOOSE("Loose (kg)")
}

@Composable
fun BillingScreen(
    shopProfile: ShopProfile,
    productsState: UiState<List<Product>>,
    cart: BillingCartState,
    onAddPack: (Product) -> Unit,
    onRemovePack: (Product) -> Unit,
    onSelectLooseProduct: (Product) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenCheckout: () -> Unit,
    onOpenAddProduct: () -> Unit,
    onLoadEssentials: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(BillingFilter.ALL) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Merchant Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shopProfile.shopName.ifBlank { "My Kirana Store" },
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = "Synced",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Bill #${shopProfile.billPrefix}-${shopProfile.nextBillSeq.toString().padStart(4, '0')}",
                            style = monoTextStyle(fontSize = 12, fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onOpenScanner,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("billing_scan_barcode_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCodeScanner,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Search bar
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search item or barcode...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("billing_search_input")
            )

            // Quick Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(BillingFilter.entries) { entry ->
                    FilterChip(
                        selected = filter == entry,
                        onClick = { filter = entry },
                        label = { Text(entry.label) },
                        leadingIcon = when (entry) {
                            BillingFilter.FAVORITES -> {
                                { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            }
                            BillingFilter.LOOSE -> {
                                { Icon(Icons.Filled.Scale, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            }
                            else -> null
                        }
                    )
                }
            }

            when (productsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Filled.Inventory2,
                            title = "Could not load catalog",
                            subtitle = productsState.message
                        )
                    }
                }
                is UiState.Success -> {
                    val allProducts = productsState.data
                    if (allProducts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            EmptyStateCard(
                                icon = Icons.Filled.ShoppingBag,
                                title = "Start your digital counter",
                                subtitle = "Add your fastest-selling packaged and loose Kirana items, or load 24 common essentials in one tap.",
                                primaryActionLabel = stringResource(R.string.action_load_essentials),
                                onPrimaryAction = onLoadEssentials,
                                secondaryActionLabel = "Add a product manually",
                                onSecondaryAction = onOpenAddProduct
                            )
                        }
                    } else {
                        val filtered = remember(allProducts, query, filter) {
                            allProducts.filter { p ->
                                val matchesFilter = when (filter) {
                                    BillingFilter.ALL -> true
                                    BillingFilter.FAVORITES -> p.favorite
                                    BillingFilter.PACK -> p.parsedUnit() == ProductUnit.PACK
                                    BillingFilter.LOOSE -> p.parsedUnit() == ProductUnit.KG
                                }
                                val q = query.trim()
                                val matchesQuery = q.isEmpty() ||
                                    p.name.contains(q, ignoreCase = true) ||
                                    p.barcode.contains(q, ignoreCase = true) ||
                                    p.category.contains(q, ignoreCase = true)
                                matchesFilter && matchesQuery
                            }
                        }

                        val cartMap = remember(cart.lines) {
                            cart.lines.associateBy { it.product.id }
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val cols = when {
                                maxWidth >= 840.dp -> 4
                                maxWidth >= 560.dp -> 3
                                else -> 2
                            }
                            if (filtered.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    EmptyStateCard(
                                        icon = Icons.Filled.Search,
                                        title = "No matching items",
                                        subtitle = "Try another name, barcode, or switch filter.",
                                        primaryActionLabel = "Add Product",
                                        onPrimaryAction = onOpenAddProduct
                                    )
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(cols),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 2.dp,
                                        bottom = if (cart.itemCount > 0) 98.dp else 20.dp
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(filtered, key = { it.id }) { product ->
                                        ProductBillingCard(
                                            product = product,
                                            cartLine = cartMap[product.id],
                                            onTap = {
                                                if (product.parsedUnit() == ProductUnit.KG) {
                                                    onSelectLooseProduct(product)
                                                } else {
                                                    onAddPack(product)
                                                }
                                            },
                                            onDecrement = { onRemovePack(product) },
                                            onIncrement = {
                                                if (product.parsedUnit() == ProductUnit.KG) {
                                                    onSelectLooseProduct(product)
                                                } else {
                                                    onAddPack(product)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Floating Cart Dock
        AnimatedVisibility(
            visible = cart.itemCount > 0,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenCheckout)
                    .testTag("floating_cart_bar"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cart.itemCount.toString(),
                                style = monoTextStyle(fontSize = 14, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = formatRupees(cart.totalAmount),
                                style = monoTextStyle(fontSize = 20, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "${cart.itemCount} item${if (cart.itemCount > 1) "s" else ""} in bill",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Pay / Bill",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open checkout",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductBillingCard(
    product: Product,
    cartLine: CartLine?,
    onTap: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val isLoose = product.parsedUnit() == ProductUnit.KG
    val inCart = cartLine != null
    val borderColor = when {
        inCart -> MaterialTheme.colorScheme.primary
        isLoose -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .testTag("billing_product_${product.id}"),
        shape = MaterialTheme.shapes.medium,
        color = if (inCart) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (inCart) 1.6.dp else 1.dp, borderColor),
        tonalElevation = if (inCart) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isLoose) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (isLoose) {
                            Icon(
                                Icons.Filled.Scale,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                        Text(
                            text = if (isLoose) "KG" else "PC",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLoose) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (product.favorite) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Favorite",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(40.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = formatRupees(product.sellingPrice) + if (isLoose) "/kg" else "",
                        style = monoTextStyle(fontSize = 15, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = formatStockCompact(product.stockQty, product.parsedUnit()),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (product.hasLowStock()) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (cartLine != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoose) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${formatQty(cartLine.quantity, ProductUnit.KG)} · ${formatRupees(cartLine.lineTotal)}",
                                style = monoTextStyle(fontSize = 12, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onDecrement) {
                                Icon(
                                    Icons.Filled.Remove,
                                    contentDescription = "Remove one",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = cartLine.quantity.toInt().toString(),
                                style = monoTextStyle(fontSize = 15, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            IconButton(onClick = onIncrement) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = "Add one",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
