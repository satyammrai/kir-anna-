package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.AdminRepository
import com.example.data.firestore.KiranaRepository
import com.example.data.firestore.userFacingFirestoreMessage
import com.example.data.model.Bill
import com.example.data.model.BillStatus
import com.example.data.model.CartLine
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ProductUnit
import com.example.data.model.ShopProfile
import com.example.data.model.UdharCustomer
import com.example.data.model.UdharEntry
import com.example.data.model.UdharEntryType
import com.example.data.model.UdharPaymentMode
import com.example.data.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.round

data class BillingCartState(
    val lines: List<CartLine> = emptyList(),
    val discountAmount: Double = 0.0,
    val customerName: String = "",
    val customerPhone: String = "",
    val note: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.UPI,
    val cashTenderedText: String = "",
    val isSubmitting: Boolean = false
) {
    val subtotal: Double get() = round(lines.sumOf { it.lineTotal } * 100.0) / 100.0
    val effectiveDiscount: Double get() = discountAmount.coerceIn(0.0, subtotal)
    val totalAmount: Double get() = round(max(0.0, subtotal - effectiveDiscount) * 100.0) / 100.0
    val itemCount: Int get() = lines.size
}

sealed interface UiEvent {
    data class Toast(val message: String) : UiEvent
    data class BillCompleted(val bill: Bill) : UiEvent
    data class UnknownBarcodeScanned(val barcode: String) : UiEvent
}

class KiranaViewModel(
    private val repository: KiranaRepository,
    val currentUserId: String,
    private val adminRepository: AdminRepository? = null
) : ViewModel() {

    val shopProfileState: StateFlow<UiState<ShopProfile>> = repository
        .observeShopProfile(currentUserId)
        .asUiState("Failed to load shop profile")

    val productsState: StateFlow<UiState<List<Product>>> = repository
        .observeProducts(currentUserId)
        .asUiState("Failed to load products")

    val billsState: StateFlow<UiState<List<Bill>>> = repository
        .observeBills(currentUserId)
        .asUiState("Failed to load bills")

    val udharCustomersState: StateFlow<UiState<List<UdharCustomer>>> = repository
        .observeUdharCustomers(currentUserId)
        .asUiState("Failed to load Udhar customers")

    val udharEntriesState: StateFlow<UiState<List<UdharEntry>>> = repository
        .observeUdharEntries(currentUserId)
        .asUiState("Failed to load Udhar history")

    private val _cartState = MutableStateFlow(BillingCartState())
    val cartState: StateFlow<BillingCartState> = _cartState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        if (adminRepository != null) {
            viewModelScope.launch {
                combine(
                    shopProfileState,
                    productsState,
                    billsState,
                    udharCustomersState
                ) { shop, products, bills, customers ->
                    if (shop is UiState.Success &&
                        products is UiState.Success &&
                        bills is UiState.Success &&
                        customers is UiState.Success
                    ) {
                        val completedBills = bills.data.filter { it.parsedStatus() == BillStatus.COMPLETED }
                        val totalSales = round(completedBills.sumOf { it.totalAmount } * 100.0) / 100.0
                        DirectorySyncSnapshot(
                            shopName = shop.data.shopName,
                            billCount = completedBills.size,
                            productCount = products.data.size,
                            udharCustomerCount = customers.data.size,
                            totalSales = totalSales
                        )
                    } else {
                        null
                    }
                }
                    .distinctUntilChanged()
                    .collect { snap ->
                        if (snap != null) {
                            adminRepository.syncUserAccount(
                                userId = currentUserId,
                                shopName = snap.shopName,
                                billCount = snap.billCount,
                                productCount = snap.productCount,
                                udharCustomerCount = snap.udharCustomerCount,
                                totalSales = snap.totalSales
                            )
                        }
                    }
            }
        }
    }

    private data class DirectorySyncSnapshot(
        val shopName: String,
        val billCount: Int,
        val productCount: Int,
        val udharCustomerCount: Int,
        val totalSales: Double
    )

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> = this
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).userFacingFirestoreMessage(fallbackError)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    // --- Cart Operations ---

    fun addPackProduct(product: Product, deltaQty: Double = 1.0) {
        _cartState.update { state ->
            val idx = state.lines.indexOfFirst { it.product.id == product.id }
            val updated = state.lines.toMutableList()
            if (idx >= 0) {
                val newQty = round((updated[idx].quantity + deltaQty) * 1000.0) / 1000.0
                if (newQty <= 0.0) updated.removeAt(idx)
                else updated[idx] = updated[idx].copy(product = product, quantity = newQty)
            } else if (deltaQty > 0.0) {
                updated.add(CartLine(product = product, quantity = deltaQty))
            }
            state.copy(lines = updated)
        }
    }

    fun setProductQuantity(product: Product, exactQty: Double) {
        val clean = round(exactQty * 1000.0) / 1000.0
        _cartState.update { state ->
            val idx = state.lines.indexOfFirst { it.product.id == product.id }
            val updated = state.lines.toMutableList()
            if (clean <= 0.0) {
                if (idx >= 0) updated.removeAt(idx)
            } else if (idx >= 0) {
                updated[idx] = updated[idx].copy(product = product, quantity = clean)
            } else {
                updated.add(CartLine(product = product, quantity = clean))
            }
            state.copy(lines = updated)
        }
    }

    fun removeCartLine(productId: String) {
        _cartState.update { state ->
            state.copy(lines = state.lines.filterNot { it.product.id == productId })
        }
    }

    fun updateDiscount(amount: Double) {
        _cartState.update { it.copy(discountAmount = max(0.0, amount)) }
    }

    fun updateCustomerName(name: String) {
        _cartState.update { it.copy(customerName = name.take(80)) }
    }

    fun updateCustomerPhone(phone: String) {
        _cartState.update { it.copy(customerPhone = phone.filter { c -> c.isDigit() }.take(10)) }
    }

    fun updateNote(note: String) {
        _cartState.update { it.copy(note = note.take(200)) }
    }

    fun updatePaymentMethod(method: PaymentMethod) {
        _cartState.update { it.copy(paymentMethod = method) }
    }

    fun updateCashTenderedText(text: String) {
        _cartState.update { it.copy(cashTenderedText = text) }
    }

    fun clearCart() {
        _cartState.value = BillingCartState()
    }

    fun handleBarcodeScannedForBilling(rawBarcode: String): Product? {
        val code = rawBarcode.trim()
        val products = (productsState.value as? UiState.Success)?.data.orEmpty()
        val found = products.firstOrNull {
            com.example.util.barcodesMatch(it.barcode, code)
        }
        if (found != null) {
            if (found.parsedUnit() == ProductUnit.PACK) {
                addPackProduct(found, 1.0)
                _events.tryEmit(UiEvent.Toast("Added ${found.name}"))
            }
            return found
        }
        _events.tryEmit(UiEvent.UnknownBarcodeScanned(code))
        return null
    }

    fun completeCurrentBill() {
        val cart = _cartState.value
        if (cart.isSubmitting || cart.lines.isEmpty()) return
        if (cart.paymentMethod == PaymentMethod.UDHAR && cart.customerName.trim().isEmpty()) {
            _events.tryEmit(UiEvent.Toast("Please enter customer name for Udhar bill."))
            return
        }
        val profile = (shopProfileState.value as? UiState.Success)?.data ?: ShopProfile(userId = currentUserId)
        val customers = (udharCustomersState.value as? UiState.Success)?.data.orEmpty()
        val cashTendered = cart.cashTenderedText.toDoubleOrNull() ?: cart.totalAmount

        viewModelScope.launch {
            _cartState.update { it.copy(isSubmitting = true) }
            val result = repository.createBillAtomic(
                userId = currentUserId,
                profile = profile,
                cartLines = cart.lines,
                discount = cart.effectiveDiscount,
                paymentMethod = cart.paymentMethod,
                cashTendered = cashTendered,
                customerName = cart.customerName,
                customerPhone = cart.customerPhone,
                note = cart.note,
                existingCustomers = customers
            )
            result.onSuccess { bill ->
                _cartState.value = BillingCartState()
                _events.emit(UiEvent.BillCompleted(bill))
            }.onFailure { err ->
                _cartState.update { it.copy(isSubmitting = false) }
                _events.emit(UiEvent.Toast(err.userFacingFirestoreMessage("Could not save bill.")))
            }
        }
    }

    // --- Catalog Actions ---

    fun saveProduct(
        existingId: String?,
        name: String,
        barcode: String,
        category: String,
        unit: ProductUnit,
        sellingPrice: Double,
        stockQty: Double,
        lowStockAt: Double,
        favorite: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.upsertProduct(
                userId = currentUserId,
                existingId = existingId,
                name = name,
                barcode = barcode,
                category = category,
                unit = unit.name,
                sellingPrice = sellingPrice,
                stockQty = stockQty,
                lowStockAt = lowStockAt,
                favorite = favorite
            )
            result.onSuccess {
                _events.emit(UiEvent.Toast(if (existingId == null) "Product added" else "Product updated"))
                onDone()
            }.onFailure { err ->
                _events.emit(UiEvent.Toast(err.userFacingFirestoreMessage("Failed to save product.")))
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(currentUserId, product.id)
                .onSuccess { _events.emit(UiEvent.Toast("Removed ${product.name}")) }
                .onFailure { _events.emit(UiEvent.Toast(it.userFacingFirestoreMessage("Delete failed."))) }
        }
    }

    fun loadStarterCatalog() {
        val current = (productsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.loadStarterEssentials(currentUserId, current)
                .onSuccess { count ->
                    val msg = if (count > 0) "Loaded $count Kirana essentials!" else "All starter items are already in your catalog."
                    _events.emit(UiEvent.Toast(msg))
                }
                .onFailure { err ->
                    _events.emit(UiEvent.Toast(err.userFacingFirestoreMessage("Could not load essentials.")))
                }
        }
    }

    // --- Bills & Reports ---

    fun voidBill(bill: Bill, reason: String) {
        if (bill.parsedStatus() == BillStatus.VOIDED) return
        val products = (productsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.voidBill(currentUserId, bill, reason, products)
                .onSuccess { _events.emit(UiEvent.Toast("Bill ${bill.billNumber} voided & stock restored")) }
                .onFailure { _events.emit(UiEvent.Toast(it.userFacingFirestoreMessage("Could not void bill."))) }
        }
    }

    // --- Udhar Actions ---

    fun recordUdharTransaction(
        customer: UdharCustomer?,
        customerName: String,
        customerPhone: String,
        entryType: UdharEntryType,
        paymentMode: UdharPaymentMode,
        amount: Double,
        note: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordUdharTransaction(
                userId = currentUserId,
                customer = customer,
                customerName = customerName,
                customerPhone = customerPhone,
                entryType = entryType,
                paymentMode = paymentMode,
                amount = amount,
                note = note
            ).onSuccess {
                val msg = if (entryType == UdharEntryType.PAYMENT) "Payment collected (Jama)" else "Udhar recorded"
                _events.emit(UiEvent.Toast(msg))
                onDone()
            }.onFailure { err ->
                _events.emit(UiEvent.Toast(err.userFacingFirestoreMessage("Failed to update Udhar.")))
            }
        }
    }

    // --- Shop Profile ---

    fun saveShopProfile(
        shopName: String,
        phone: String,
        address: String,
        gstNumber: String,
        upiId: String,
        upiVerified: Boolean,
        billPrefix: String,
        receiptFooter: String,
        onDone: () -> Unit = {}
    ) {
        val existing = (shopProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            repository.saveShopProfile(
                userId = currentUserId,
                shopName = shopName,
                phone = phone,
                address = address,
                gstNumber = gstNumber,
                upiId = upiId,
                upiVerified = upiVerified,
                billPrefix = billPrefix,
                receiptFooter = receiptFooter,
                existingProfile = existing
            ).onSuccess {
                _events.emit(UiEvent.Toast("Shop settings saved"))
                onDone()
            }.onFailure { err ->
                _events.emit(UiEvent.Toast(err.userFacingFirestoreMessage("Could not save settings.")))
            }
        }
    }

    fun markUpiTestVerified() {
        val profile = (shopProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.markUpiVerified(currentUserId, profile)
                .onSuccess { _events.emit(UiEvent.Toast("UPI payment verified!")) }
                .onFailure { _events.emit(UiEvent.Toast(it.userFacingFirestoreMessage("Could not update UPI status."))) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
