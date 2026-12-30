package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOutFromGoogle
import com.example.data.firestore.AdminRepository
import com.example.data.firestore.KiranaRepository
import com.example.data.model.Bill
import com.example.data.model.Product
import com.example.data.model.ProductUnit
import com.example.data.model.ShopProfile
import com.example.data.model.UiState
import com.example.data.model.isAdminEmail
import com.example.ui.components.BarcodeScannerSheet
import com.example.ui.components.CheckoutSheet
import com.example.ui.components.LooseWeightDialog
import com.example.ui.components.ReceiptSheet
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.BillingScreen
import com.example.ui.screens.ProductEditorSheet
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ShopSettingsScreen
import com.example.ui.screens.UdharScreen
import com.example.ui.theme.KiranaBillTheme
import com.example.ui.theme.ThemePreference
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.KiranaViewModel
import com.example.ui.viewmodel.UiEvent
import com.example.util.PrefsStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    BILLING("billing", "Bill", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    PRODUCTS("products", "Items", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    UDHAR("udhar", "Udhar", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    REPORTS("reports", "Reports", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    SHOP("shop", "Shop", Icons.Filled.Storefront, Icons.Outlined.Storefront)
}

private const val ROUTE_ADMIN = "admin"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefsStore = PrefsStore(this)
        setContent {
            var themePref by remember { mutableStateOf(prefsStore.loadThemePreference()) }
            KiranaBillTheme(themePreference = themePref) {
                KiranaRoot(
                    themePreference = themePref,
                    onThemeChange = { next ->
                        themePref = next
                        prefsStore.saveThemePreference(next)
                    }
                )
            }
        }
    }
}

@Composable
private fun KiranaRoot(
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            KiranaAuthenticatedApp(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                isAdmin = isAdminEmail(user.email, user.isEmailVerified),
                themePreference = themePreference,
                onThemeChange = onThemeChange,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun KiranaAuthenticatedApp(
    currentUserId: String,
    userEmail: String,
    isAdmin: Boolean,
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KiranaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                KiranaViewModel(
                    repository = KiranaRepository(db),
                    currentUserId = currentUserId,
                    adminRepository = AdminRepository(db)
                )
            }
        }
    )

    val shopState by viewModel.shopProfileState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val billsState by viewModel.billsState.collectAsStateWithLifecycle()
    val udharCustomersState by viewModel.udharCustomersState.collectAsStateWithLifecycle()
    val udharEntriesState by viewModel.udharEntriesState.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()

    val shopProfile = (shopState as? UiState.Success)?.data ?: ShopProfile(userId = currentUserId)
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val bills = (billsState as? UiState.Success)?.data.orEmpty()
    val customers = (udharCustomersState as? UiState.Success)?.data.orEmpty()
    val udharEntries = (udharEntriesState as? UiState.Success)?.data.orEmpty()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: AppTab.BILLING.route

    // Shared modal state
    var showScannerForBilling by remember { mutableStateOf(false) }
    var showScannerForEditor by remember { mutableStateOf(false) }
    var showCheckoutSheet by remember { mutableStateOf(false) }
    var activeLooseProduct by remember { mutableStateOf<Product?>(null) }
    var activeReceiptBill by remember { mutableStateOf<Bill?>(null) }
    var showProductEditor by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var prefilledBarcode by remember { mutableStateOf("") }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Toast -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.BillCompleted -> {
                    showCheckoutSheet = false
                    activeReceiptBill = event.bill
                }
                is UiEvent.UnknownBarcodeScanned -> {
                    prefilledBarcode = event.barcode
                    editingProduct = null
                    showProductEditor = true
                    snackbarHostState.showSnackbar("New barcode ${event.barcode} — add product details")
                }
            }
        }
    }

    val lowStockCount = remember(products) { products.count { it.hasLowStock() } }
    val pendingUdharCount = remember(customers) { customers.count { it.totalDue > 0.0 } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route ||
                                (tab == AppTab.SHOP && currentRoute == ROUTE_ADMIN)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(AppTab.BILLING.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    val badgeCount = when (tab) {
                                        AppTab.PRODUCTS -> lowStockCount
                                        AppTab.UDHAR -> pendingUdharCount
                                        else -> 0
                                    }
                                    if (badgeCount > 0) {
                                        BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
                                            Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route ||
                                (tab == AppTab.SHOP && currentRoute == ROUTE_ADMIN)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(AppTab.BILLING.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppTab.BILLING.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppTab.BILLING.route) {
                        BillingScreen(
                            shopProfile = shopProfile,
                            productsState = productsState,
                            cart = cartState,
                            onAddPack = { viewModel.addPackProduct(it, 1.0) },
                            onRemovePack = { viewModel.addPackProduct(it, -1.0) },
                            onSelectLooseProduct = { activeLooseProduct = it },
                            onOpenScanner = { showScannerForBilling = true },
                            onOpenCheckout = { showCheckoutSheet = true },
                            onOpenAddProduct = {
                                editingProduct = null
                                prefilledBarcode = ""
                                showProductEditor = true
                            },
                            onLoadEssentials = { viewModel.loadStarterCatalog() }
                        )
                    }
                    composable(AppTab.PRODUCTS.route) {
                        ProductsScreen(
                            productsState = productsState,
                            onOpenAddProduct = {
                                editingProduct = null
                                prefilledBarcode = ""
                                showProductEditor = true
                            },
                            onEditProduct = { prod ->
                                editingProduct = prod
                                prefilledBarcode = ""
                                showProductEditor = true
                            },
                            onDeleteProduct = { viewModel.deleteProduct(it) },
                            onLoadEssentials = { viewModel.loadStarterCatalog() }
                        )
                    }
                    composable(AppTab.UDHAR.route) {
                        UdharScreen(
                            shopProfile = shopProfile,
                            customersState = udharCustomersState,
                            entriesState = udharEntriesState,
                            onRecordTransaction = { cust, name, phone, type, mode, amount, note, onDone ->
                                viewModel.recordUdharTransaction(cust, name, phone, type, mode, amount, note, onDone)
                            }
                        )
                    }
                    composable(AppTab.REPORTS.route) {
                        ReportsScreen(
                            shopProfile = shopProfile,
                            products = products,
                            billsState = billsState,
                            customers = customers,
                            udharEntries = udharEntries,
                            onOpenBillReceipt = { activeReceiptBill = it }
                        )
                    }
                    composable(AppTab.SHOP.route) {
                        ShopSettingsScreen(
                            userEmail = userEmail,
                            shopProfile = shopProfile,
                            products = products,
                            bills = bills,
                            customers = customers,
                            udharEntries = udharEntries,
                            themePreference = themePreference,
                            onThemeChange = onThemeChange,
                            onSaveProfile = { shopName, phone, addr, gst, upi, verified, prefix, footer ->
                                viewModel.saveShopProfile(shopName, phone, addr, gst, upi, verified, prefix, footer)
                            },
                            onSignOut = {
                                signOutFromGoogle(credentialManager, scope) {
                                    onSignedOut()
                                }
                            },
                            onOpenAdminPanel = if (isAdmin) {
                                {
                                    navController.navigate(ROUTE_ADMIN) {
                                        launchSingleTop = true
                                    }
                                }
                            } else null
                        )
                    }
                    if (isAdmin) {
                        composable(ROUTE_ADMIN) {
                            val adminViewModel: AdminViewModel = viewModel(
                                key = "admin_$currentUserId",
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY]) {
                                            "APPLICATION_KEY missing from CreationExtras"
                                        }
                                        val databaseId = app.getString(R.string.firestore_database_id)
                                        val db = FirebaseFirestore.getInstance(databaseId)
                                        AdminViewModel(AdminRepository(db))
                                    }
                                }
                            )
                            val usersState by adminViewModel.usersState.collectAsStateWithLifecycle()
                            val detailState by adminViewModel.selectedShopDetail.collectAsStateWithLifecycle()
                            AdminPanelScreen(
                                ownerEmail = userEmail,
                                usersState = usersState,
                                selectedShopDetail = detailState,
                                onSelectUser = { adminViewModel.openShopDetail(it) },
                                onDismissShopDetail = { adminViewModel.dismissShopDetail() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Modals & Sheets ---

    activeLooseProduct?.let { product ->
        val existingQty = cartState.lines.firstOrNull { it.product.id == product.id }?.quantity ?: 0.5
        LooseWeightDialog(
            product = product,
            initialQtyKg = existingQty,
            onDismiss = { activeLooseProduct = null },
            onConfirm = { kg ->
                viewModel.setProductQuantity(product, kg)
                activeLooseProduct = null
            }
        )
    }

    if (showScannerForBilling) {
        BarcodeScannerSheet(
            title = "Scan Item to Add to Bill",
            onBarcodeDetected = { raw ->
                showScannerForBilling = false
                val found = viewModel.handleBarcodeScannedForBilling(raw)
                if (found != null && found.parsedUnit() == ProductUnit.KG) {
                    activeLooseProduct = found
                }
            },
            onDismiss = { showScannerForBilling = false }
        )
    }

    if (showScannerForEditor) {
        BarcodeScannerSheet(
            title = "Scan Product Barcode",
            onBarcodeDetected = { raw ->
                showScannerForEditor = false
                prefilledBarcode = raw
            },
            onDismiss = { showScannerForEditor = false }
        )
    }

    if (showCheckoutSheet && cartState.itemCount > 0) {
        CheckoutSheet(
            cart = cartState,
            shopProfile = shopProfile,
            onDismiss = { showCheckoutSheet = false },
            onIncrementPack = { viewModel.addPackProduct(it.product, 1.0) },
            onDecrementPack = { viewModel.addPackProduct(it.product, -1.0) },
            onEditLoose = { activeLooseProduct = it.product },
            onRemoveLine = { viewModel.removeCartLine(it) },
            onDiscountChange = { viewModel.updateDiscount(it) },
            onCustomerNameChange = { viewModel.updateCustomerName(it) },
            onCustomerPhoneChange = { viewModel.updateCustomerPhone(it) },
            onNoteChange = { viewModel.updateNote(it) },
            onPaymentMethodChange = { viewModel.updatePaymentMethod(it) },
            onCashTenderedChange = { viewModel.updateCashTenderedText(it) },
            onClearCart = { viewModel.clearCart() },
            onConfirmBill = { viewModel.completeCurrentBill() }
        )
    }

    activeReceiptBill?.let { bill ->
        ReceiptSheet(
            bill = bill,
            shop = shopProfile,
            onDismiss = { activeReceiptBill = null },
            onVoidBill = { reason -> viewModel.voidBill(bill, reason) }
        )
    }

    if (showProductEditor) {
        ProductEditorSheet(
            existingProduct = editingProduct,
            prefilledBarcode = prefilledBarcode,
            onScanBarcodeRequested = { showScannerForEditor = true },
            onDismiss = {
                showProductEditor = false
                editingProduct = null
                prefilledBarcode = ""
            },
            onSave = { id, name, barcode, category, unit, price, stock, low, fav ->
                viewModel.saveProduct(id, name, barcode, category, unit, price, stock, low, fav) {
                    showProductEditor = false
                    editingProduct = null
                    prefilledBarcode = ""
                }
            }
        )
    }
}
