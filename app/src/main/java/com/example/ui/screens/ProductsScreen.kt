package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PRODUCT_CATEGORIES
import com.example.data.model.Product
import com.example.data.model.ProductUnit
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.monoTextStyle
import com.example.util.formatRupees
import com.example.util.formatStockCompact

private enum class CatalogFilter(val label: String) {
    ALL("All"),
    LOW_STOCK("Low Stock"),
    PACK("Packaged"),
    LOOSE("Loose (kg)")
}

@Composable
fun ProductsScreen(
    productsState: UiState<List<Product>>,
    onOpenAddProduct: () -> Unit,
    onEditProduct: (Product) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onLoadEssentials: () -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CatalogFilter.ALL) }
    var deleteCandidate by remember { mutableStateOf<Product?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Products Catalog", style = MaterialTheme.typography.headlineSmall)
                    val countText = (productsState as? UiState.Success)?.data?.let { list ->
                        val low = list.count { it.hasLowStock() }
                        "${list.size} items · $low low stock"
                    } ?: "Manage packaged & loose items"
                    Text(
                        text = countText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onLoadEssentials,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Essentials")
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search name or barcode...") },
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

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CatalogFilter.entries) { entry ->
                    FilterChip(
                        selected = filter == entry,
                        onClick = { filter = entry },
                        label = { Text(entry.label) },
                        leadingIcon = if (entry == CatalogFilter.LOW_STOCK) {
                            { Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        } else null
                    )
                }
            }

            when (productsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.padding(16.dp)) {
                    EmptyStateCard(Icons.Filled.Inventory2, "Error loading products", productsState.message)
                }
                is UiState.Success -> {
                    val items = remember(productsState.data, search, filter) {
                        productsState.data.filter { p ->
                            val matchesFilter = when (filter) {
                                CatalogFilter.ALL -> true
                                CatalogFilter.LOW_STOCK -> p.hasLowStock()
                                CatalogFilter.PACK -> p.parsedUnit() == ProductUnit.PACK
                                CatalogFilter.LOOSE -> p.parsedUnit() == ProductUnit.KG
                            }
                            val q = search.trim()
                            val matchesQuery = q.isEmpty() ||
                                p.name.contains(q, ignoreCase = true) ||
                                p.barcode.contains(q, ignoreCase = true) ||
                                p.category.contains(q, ignoreCase = true)
                            matchesFilter && matchesQuery
                        }
                    }

                    if (productsState.data.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Filled.Inventory2,
                                title = "No products yet",
                                subtitle = "Scan packaged product barcodes or add loose items priced per kg.",
                                primaryActionLabel = stringResource(R.string.action_load_essentials),
                                onPrimaryAction = onLoadEssentials,
                                secondaryActionLabel = "Add First Product",
                                onSecondaryAction = onOpenAddProduct
                            )
                        }
                    } else if (items.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Filled.Search,
                                title = "Nothing matches",
                                subtitle = "Clear your filter or add a new item."
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 92.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(items, key = { it.id }) { product ->
                                ProductCatalogRow(
                                    product = product,
                                    onEdit = { onEditProduct(product) },
                                    onDelete = { deleteCandidate = product }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenAddProduct,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_product_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add product")
        }
    }

    deleteCandidate?.let { prod ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete ${prod.name}?") },
            text = { Text("This removes the product from your billing catalog. Past bills remain intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(prod)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProductCatalogRow(
    product: Product,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isLoose = product.parsedUnit() == ProductUnit.KG
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (product.favorite) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = "Favorite",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = product.category,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (product.barcode.isNotBlank()) {
                        Text(
                            text = product.barcode,
                            style = monoTextStyle(fontSize = 11, fontWeight = FontWeight.Normal),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (isLoose) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Scale, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Loose / kg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatRupees(product.sellingPrice) + if (isLoose) "/kg" else "",
                        style = monoTextStyle(fontSize = 15, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = formatStockCompact(product.stockQty, product.parsedUnit()),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (product.hasLowStock()) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (product.hasLowStock()) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit product", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = "Delete product",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditorSheet(
    existingProduct: Product?,
    prefilledBarcode: String = "",
    onScanBarcodeRequested: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        barcode: String,
        category: String,
        unit: ProductUnit,
        sellingPrice: Double,
        stockQty: Double,
        lowStockAt: Double,
        favorite: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(existingProduct) { mutableStateOf(existingProduct?.name.orEmpty()) }
    var barcode by remember(existingProduct, prefilledBarcode) {
        mutableStateOf(prefilledBarcode.ifEmpty { existingProduct?.barcode.orEmpty() })
    }
    var category by remember(existingProduct) {
        mutableStateOf(existingProduct?.category?.ifEmpty { "General" } ?: "Grains & Atta")
    }
    var unit by remember(existingProduct) {
        mutableStateOf(existingProduct?.parsedUnit() ?: ProductUnit.PACK)
    }
    var priceText by remember(existingProduct) {
        mutableStateOf(existingProduct?.sellingPrice?.let { it.toString().removeSuffix(".0") }.orEmpty())
    }
    var stockText by remember(existingProduct) {
        mutableStateOf(existingProduct?.stockQty?.let { it.toString().removeSuffix(".0") } ?: "10")
    }
    var lowStockText by remember(existingProduct) {
        mutableStateOf(existingProduct?.lowStockAt?.let { it.toString().removeSuffix(".0") } ?: "5")
    }
    var favorite by remember(existingProduct) { mutableStateOf(existingProduct?.favorite ?: false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }

    val parsedPrice = priceText.toDoubleOrNull()
    val isValid = name.trim().isNotEmpty() && parsedPrice != null && parsedPrice >= 0.0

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingProduct == null) "Add Product" else "Edit Product",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ProductUnit.entries.forEachIndexed { idx, entry ->
                    SegmentedButton(
                        selected = unit == entry,
                        onClick = { unit = entry },
                        shape = SegmentedButtonDefaults.itemShape(idx, 2)
                    ) { Text(entry.label) }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                label = { Text("Product Name *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it.trim().take(64) },
                    label = { Text(if (unit == ProductUnit.KG) "Barcode (optional)" else "Packet Barcode") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onScanBarcodeRequested,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("editor_scan_barcode_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan barcode")
                }
            }

            ExposedDropdownMenuBox(
                expanded = categoryMenuOpen,
                onExpandedChange = { categoryMenuOpen = !categoryMenuOpen }
            ) {
                OutlinedTextField(
                    value = category,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuOpen) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = categoryMenuOpen,
                    onDismissRequest = { categoryMenuOpen = false }
                ) {
                    PRODUCT_CATEGORIES.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                category = cat
                                categoryMenuOpen = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { raw ->
                        if (raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) priceText = raw
                    },
                    label = { Text(if (unit == ProductUnit.KG) "Price / kg *" else "Selling Price *") },
                    prefix = { Text("₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_price_input")
                )
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { raw ->
                        if (raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) stockText = raw
                    },
                    label = { Text(if (unit == ProductUnit.KG) "Stock (kg)" else "Stock (pc)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = lowStockText,
                    onValueChange = { raw ->
                        if (raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) lowStockText = raw
                    },
                    label = { Text("Low Stock Alert") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Favorite", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = favorite, onCheckedChange = { favorite = it })
                }
            }

            Button(
                onClick = {
                    if (isValid && parsedPrice != null) {
                        onSave(
                            existingProduct?.id,
                            name.trim(),
                            barcode.trim(),
                            category,
                            unit,
                            parsedPrice,
                            stockText.toDoubleOrNull() ?: 0.0,
                            lowStockText.toDoubleOrNull() ?: 5.0,
                            favorite
                        )
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_product_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (existingProduct == null) "Save Product" else "Update Product")
            }
        }
    }
}
