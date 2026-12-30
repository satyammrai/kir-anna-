package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.model.Bill
import com.example.data.model.BillStatus
import com.example.data.model.CartLine
import com.example.data.model.KiranaStarterCatalog
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ShopProfile
import com.example.data.model.UdharCustomer
import com.example.data.model.UdharEntry
import com.example.data.model.UdharEntryType
import com.example.data.model.UdharPaymentMode
import com.example.util.todayDateKey
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.math.round

class KiranaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your store data.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Signed-in account changed; please try again.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun profileDoc(uid: String) = userDoc(uid).collection("shop").document("profile")
    private fun productsCol(uid: String) = userDoc(uid).collection("products")
    private fun billsCol(uid: String) = userDoc(uid).collection("bills")
    private fun udharCustomersCol(uid: String) = userDoc(uid).collection("udhar_customers")
    private fun udharEntriesCol(uid: String) = userDoc(uid).collection("udhar_entries")

    // --- Real-time Streams ---

    fun observeShopProfile(userId: String): Flow<ShopProfile> = flow {
        val path = "users/$userId/shop/profile"
        emitAll(
            profileDoc(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        ShopProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: ShopProfile(userId = userId)
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.GET, path, userId) }
        )
    }

    fun observeProducts(userId: String): Flow<List<Product>> = flow {
        val path = "users/$userId/products"
        emitAll(
            productsCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Product> { it.favorite }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeBills(userId: String): Flow<List<Bill>> = flow {
        val path = "users/$userId/bills"
        emitAll(
            billsCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Bill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeUdharCustomers(userId: String): Flow<List<UdharCustomer>> = flow {
        val path = "users/$userId/udhar_customers"
        emitAll(
            udharCustomersCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UdharCustomer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<UdharCustomer> { it.totalDue }
                            .thenByDescending { it.updatedAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeUdharEntries(userId: String): Flow<List<UdharEntry>> = flow {
        val path = "users/$userId/udhar_entries"
        emitAll(
            udharEntriesCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UdharEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, userId) }
        )
    }

    private fun logFlowErrorAndRethrow(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- Shop Profile ---

    suspend fun saveShopProfile(
        userId: String,
        shopName: String,
        phone: String,
        address: String,
        gstNumber: String,
        upiId: String,
        upiVerified: Boolean,
        billPrefix: String,
        receiptFooter: String,
        existingProfile: ShopProfile?
    ): Result<Unit> {
        val path = "users/$userId/shop/profile"
        return try {
            val uid = requireUserId(userId)
            val cleanName = shopName.trim().ifEmpty { "My Kirana Store" }.take(80)
            val cleanPrefix = billPrefix.trim().uppercase()
                .filter { it.isLetterOrDigit() }
                .ifEmpty { "KB" }
                .take(10)
            val ref = profileDoc(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "shopName" to cleanName,
                        "phone" to phone.trim().take(20),
                        "address" to address.trim().take(200),
                        "gstNumber" to gstNumber.trim().uppercase().take(20),
                        "upiId" to upiId.trim().take(100),
                        "upiVerified" to upiVerified,
                        "billPrefix" to cleanPrefix,
                        "receiptFooter" to receiptFooter.trim().take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "shopName" to cleanName,
                        "phone" to phone.trim().take(20),
                        "address" to address.trim().take(200),
                        "gstNumber" to gstNumber.trim().uppercase().take(20),
                        "upiId" to upiId.trim().take(100),
                        "upiVerified" to upiVerified,
                        "billPrefix" to cleanPrefix,
                        "nextBillSeq" to max(1L, existingProfile?.nextBillSeq ?: 1L),
                        "receiptFooter" to receiptFooter.trim().take(160),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markUpiVerified(userId: String, currentProfile: ShopProfile): Result<Unit> {
        return saveShopProfile(
            userId = userId,
            shopName = currentProfile.shopName,
            phone = currentProfile.phone,
            address = currentProfile.address,
            gstNumber = currentProfile.gstNumber,
            upiId = currentProfile.upiId,
            upiVerified = true,
            billPrefix = currentProfile.billPrefix,
            receiptFooter = currentProfile.receiptFooter,
            existingProfile = currentProfile
        )
    }

    // --- Products ---

    suspend fun upsertProduct(
        userId: String,
        existingId: String?,
        name: String,
        barcode: String,
        category: String,
        unit: String,
        sellingPrice: Double,
        stockQty: Double,
        lowStockAt: Double,
        favorite: Boolean
    ): Result<String> {
        var path = "users/$userId/products"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Product name is required." }
            require(sellingPrice >= 0.0 && sellingPrice <= 100_000_000.0) { "Enter a valid price." }
            require(stockQty >= 0.0 && stockQty <= 100_000_000.0) { "Enter valid stock quantity." }
            val safeUnit = if (unit == "KG") "KG" else "PACK"

            val docRef = if (existingId.isNullOrBlank()) {
                productsCol(uid).document()
            } else {
                productsCol(uid).document(existingId)
            }
            path = docRef.path

            if (existingId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "barcode" to barcode.trim().take(64),
                        "category" to category.trim().ifEmpty { "General" }.take(40),
                        "unit" to safeUnit,
                        "sellingPrice" to round2(sellingPrice),
                        "stockQty" to round3(stockQty),
                        "lowStockAt" to round3(max(0.0, lowStockAt)),
                        "favorite" to favorite,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "barcode" to barcode.trim().take(64),
                        "category" to category.trim().ifEmpty { "General" }.take(40),
                        "unit" to safeUnit,
                        "sellingPrice" to round2(sellingPrice),
                        "stockQty" to round3(stockQty),
                        "lowStockAt" to round3(max(0.0, lowStockAt)),
                        "favorite" to favorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
        val path = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            productsCol(uid).document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun loadStarterEssentials(
        userId: String,
        existingProducts: List<Product>
    ): Result<Int> {
        val path = "users/$userId/products"
        return try {
            val uid = requireUserId(userId)
            val existingNames = existingProducts.map { it.name.trim().lowercase() }.toSet()
            val toAdd = KiranaStarterCatalog.essentials.filter {
                it.name.trim().lowercase() !in existingNames
            }
            if (toAdd.isEmpty()) return Result.success(0)

            val batch = db.batch()
            toAdd.forEach { starter ->
                val ref = productsCol(uid).document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to starter.name,
                        "barcode" to starter.barcode,
                        "category" to starter.category,
                        "unit" to starter.unit.name,
                        "sellingPrice" to starter.sellingPrice,
                        "stockQty" to starter.stockQty,
                        "lowStockAt" to starter.lowStockAt,
                        "favorite" to starter.favorite,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(toAdd.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Billing / Atomic Checkout ---

    suspend fun createBillAtomic(
        userId: String,
        profile: ShopProfile,
        cartLines: List<CartLine>,
        discount: Double,
        paymentMethod: PaymentMethod,
        cashTendered: Double,
        customerName: String,
        customerPhone: String,
        note: String,
        existingCustomers: List<UdharCustomer>
    ): Result<Bill> {
        var path = "users/$userId/bills"
        return try {
            val uid = requireUserId(userId)
            require(cartLines.isNotEmpty()) { "Add at least one item to create a bill." }

            val subtotal = round2(cartLines.sumOf { it.lineTotal })
            val safeDiscount = round2(discount.coerceIn(0.0, subtotal))
            val totalAmount = round2(max(0.0, subtotal - safeDiscount))
            require(totalAmount >= 0.0) { "Invalid bill total." }

            if (paymentMethod == PaymentMethod.UDHAR) {
                require(customerName.trim().isNotEmpty()) { "Customer name is required for Udhar bills." }
                require(totalAmount > 0.0) { "Udhar bill amount must be greater than zero." }
            }

            // Read latest profile doc to ensure sequential bill number
            val pRef = profileDoc(uid)
            val pSnap = pRef.get().await()
            val seq = if (pSnap.exists()) max(1L, pSnap.getLong("nextBillSeq") ?: 1L) else max(1L, profile.nextBillSeq)
            val prefix = (if (pSnap.exists()) pSnap.getString("billPrefix") else profile.billPrefix)
                ?.trim()?.uppercase()?.ifEmpty { "KB" }?.take(10) ?: "KB"
            val billNumber = "$prefix-${seq.toString().padStart(4, '0')}"
            val dateKey = todayDateKey()

            val billRef = billsCol(uid).document()
            path = billRef.path

            val itemMaps = cartLines.take(100).map { line ->
                mapOf(
                    "productId" to line.product.id,
                    "name" to line.product.name.take(80),
                    "unit" to line.product.unit,
                    "unitPrice" to round2(line.product.sellingPrice),
                    "quantity" to round3(line.quantity),
                    "lineTotal" to round2(line.lineTotal)
                )
            }

            val cleanCustName = customerName.trim().take(80)
            val cleanCustPhone = customerPhone.filter { it.isDigit() }.takeLast(10)
            val cleanNote = note.trim().take(200)
            val safeCashTendered = if (paymentMethod == PaymentMethod.CASH) round2(max(cashTendered, totalAmount)) else 0.0

            val batch = db.batch()

            // 1. Create Bill document
            val billMap = mutableMapOf<String, Any>(
                "userId" to uid,
                "billNumber" to billNumber,
                "items" to itemMaps,
                "subtotal" to subtotal,
                "discount" to safeDiscount,
                "totalAmount" to totalAmount,
                "paymentMethod" to paymentMethod.name,
                "cashTendered" to safeCashTendered,
                "dateKey" to dateKey,
                "status" to BillStatus.COMPLETED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanCustName.isNotEmpty()) billMap["customerName"] = cleanCustName
            if (cleanCustPhone.isNotEmpty()) billMap["customerPhone"] = cleanCustPhone
            if (cleanNote.isNotEmpty()) billMap["note"] = cleanNote
            batch.set(billRef, billMap)

            // 2. Increment shop bill sequence (create profile doc if first time)
            if (pSnap.exists()) {
                batch.update(
                    pRef,
                    mapOf(
                        "nextBillSeq" to seq + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    pRef,
                    mapOf(
                        "userId" to uid,
                        "shopName" to profile.shopName.ifBlank { "My Kirana Store" }.take(80),
                        "phone" to profile.phone.take(20),
                        "address" to profile.address.take(200),
                        "gstNumber" to profile.gstNumber.take(20),
                        "upiId" to profile.upiId.take(100),
                        "upiVerified" to profile.upiVerified,
                        "billPrefix" to prefix,
                        "nextBillSeq" to seq + 1L,
                        "receiptFooter" to profile.receiptFooter.take(160),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // 3. Read latest stock docs & decrement only for products that still exist
            val distinctProductIds = cartLines.map { it.product.id }.filter { it.isNotBlank() }.distinct()
            val latestStockById = mutableMapOf<String, Double>()
            distinctProductIds.forEach { pid ->
                val prodSnap = productsCol(uid).document(pid).get().await()
                if (prodSnap.exists()) {
                    latestStockById[pid] = prodSnap.getDouble("stockQty") ?: 0.0
                }
            }
            val soldByProduct = cartLines
                .filter { it.product.id in latestStockById }
                .groupBy { it.product.id }
                .mapValues { (_, list) -> list.sumOf { it.quantity } }
            soldByProduct.forEach { (pid, soldQty) ->
                val currentStock = latestStockById[pid] ?: 0.0
                val newStock = round3(max(0.0, currentStock - soldQty))
                batch.update(
                    productsCol(uid).document(pid),
                    mapOf(
                        "stockQty" to newStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // 4. If Udhar, read latest customer balance and atomically update/create + append credit entry
            if (paymentMethod == PaymentMethod.UDHAR) {
                val matchedCustomer = existingCustomers.firstOrNull { cust ->
                    (cleanCustPhone.isNotEmpty() && cust.phone == cleanCustPhone) ||
                        cust.name.equals(cleanCustName, ignoreCase = true)
                }
                val custRef = if (matchedCustomer != null) {
                    udharCustomersCol(uid).document(matchedCustomer.id)
                } else {
                    udharCustomersCol(uid).document()
                }
                val liveCustSnap = if (matchedCustomer != null) custRef.get().await() else null
                if (liveCustSnap != null && liveCustSnap.exists()) {
                    val liveDue = liveCustSnap.getDouble("totalDue") ?: matchedCustomer?.totalDue ?: 0.0
                    val updatedDue = round2(max(0.0, liveDue + totalAmount))
                    batch.update(
                        custRef,
                        mapOf(
                            "name" to cleanCustName,
                            "phone" to cleanCustPhone.ifEmpty { liveCustSnap.getString("phone").orEmpty() },
                            "totalDue" to updatedDue,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        custRef,
                        mapOf(
                            "userId" to uid,
                            "name" to cleanCustName,
                            "phone" to cleanCustPhone,
                            "totalDue" to totalAmount,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val entryRef = udharEntriesCol(uid).document()
                val entryMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "customerId" to custRef.id,
                    "customerName" to cleanCustName,
                    "entryType" to UdharEntryType.CREDIT.name,
                    "paymentMode" to UdharPaymentMode.BILL.name,
                    "amount" to totalAmount,
                    "billNumber" to billNumber,
                    "dateKey" to dateKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanCustPhone.isNotEmpty()) entryMap["customerPhone"] = cleanCustPhone
                entryMap["note"] = cleanNote.ifEmpty { "Bill $billNumber" }
                batch.set(entryRef, entryMap)
            }

            batch.commit().await()

            val createdBill = Bill(
                id = billRef.id,
                userId = uid,
                billNumber = billNumber,
                items = cartLines.map {
                    com.example.data.model.BillItem(
                        productId = it.product.id,
                        name = it.product.name,
                        unit = it.product.unit,
                        unitPrice = round2(it.product.sellingPrice),
                        quantity = round3(it.quantity),
                        lineTotal = round2(it.lineTotal)
                    )
                },
                subtotal = subtotal,
                discount = safeDiscount,
                totalAmount = totalAmount,
                paymentMethod = paymentMethod.name,
                cashTendered = safeCashTendered,
                customerName = cleanCustName,
                customerPhone = cleanCustPhone,
                note = cleanNote,
                dateKey = dateKey,
                status = BillStatus.COMPLETED.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            Result.success(createdBill)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun voidBill(
        userId: String,
        bill: Bill,
        reason: String,
        products: List<Product>
    ): Result<Unit> {
        val path = "users/$userId/bills/${bill.id}"
        return try {
            val uid = requireUserId(userId)
            val billSnap = billsCol(uid).document(bill.id).get().await()
            require(billSnap.exists()) { "Bill not found." }
            require(billSnap.getString("status") != BillStatus.VOIDED.name) { "Bill is already voided." }

            val cleanReason = reason.trim().ifEmpty { "Voided by shopkeeper" }.take(200)
            val batch = db.batch()
            batch.update(
                billsCol(uid).document(bill.id),
                mapOf(
                    "status" to BillStatus.VOIDED.name,
                    "note" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Restore stock using latest server quantities
            val restoredById = bill.items
                .filter { it.productId.isNotBlank() }
                .groupBy { it.productId }
                .mapValues { (_, list) -> list.sumOf { it.quantity } }
            restoredById.forEach { (pid, qtyToRestore) ->
                val prodSnap = productsCol(uid).document(pid).get().await()
                if (prodSnap.exists()) {
                    val liveStock = prodSnap.getDouble("stockQty") ?: products.firstOrNull { it.id == pid }?.stockQty ?: 0.0
                    batch.update(
                        productsCol(uid).document(pid),
                        mapOf(
                            "stockQty" to round3(liveStock + qtyToRestore),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // CRITICAL: Reverse Udhar balance if the voided bill was on Udhar!
            if (bill.parsedPaymentMethod() == PaymentMethod.UDHAR && bill.totalAmount > 0.0) {
                val entryMatches = udharEntriesCol(uid)
                    .whereEqualTo("billNumber", bill.billNumber)
                    .get()
                    .await()
                val originalEntry = entryMatches.documents.firstOrNull {
                    it.getString("entryType") == UdharEntryType.CREDIT.name
                }
                val custId = originalEntry?.getString("customerId").orEmpty()
                if (custId.isNotBlank()) {
                    val custRef = udharCustomersCol(uid).document(custId)
                    val custSnap = custRef.get().await()
                    if (custSnap.exists()) {
                        val liveDue = custSnap.getDouble("totalDue") ?: 0.0
                        val reversedDue = round2(max(0.0, liveDue - bill.totalAmount))
                        batch.update(
                            custRef,
                            mapOf(
                                "totalDue" to reversedDue,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val revEntryRef = udharEntriesCol(uid).document()
                        val revMap = mutableMapOf<String, Any>(
                            "userId" to uid,
                            "customerId" to custId,
                            "customerName" to (custSnap.getString("name") ?: bill.customerName).ifBlank { "Customer" }.take(80),
                            "entryType" to UdharEntryType.PAYMENT.name,
                            "paymentMode" to UdharPaymentMode.BILL.name,
                            "amount" to round2(bill.totalAmount),
                            "billNumber" to bill.billNumber,
                            "note" to "Reversal: Voided ${bill.billNumber}",
                            "dateKey" to todayDateKey(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        val phone = custSnap.getString("phone").orEmpty().ifBlank { bill.customerPhone }
                        if (phone.isNotBlank()) revMap["customerPhone"] = phone.take(20)
                        batch.set(revEntryRef, revMap)
                    }
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Udhar Ledger ---

    suspend fun recordUdharTransaction(
        userId: String,
        customer: UdharCustomer?,
        customerName: String,
        customerPhone: String,
        entryType: UdharEntryType,
        paymentMode: UdharPaymentMode,
        amount: Double,
        note: String
    ): Result<Unit> {
        val path = "users/$userId/udhar_customers"
        return try {
            val uid = requireUserId(userId)
            val cleanName = customerName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Customer name is required." }
            require(amount > 0.0 && amount <= 100_000_000.0) { "Enter a valid amount greater than 0." }
            val cleanPhone = customerPhone.filter { it.isDigit() }.takeLast(10)
            val cleanNote = note.trim().take(200)
            val safeAmount = round2(amount)

            val custRef = if (customer != null && customer.id.isNotBlank()) {
                udharCustomersCol(uid).document(customer.id)
            } else {
                udharCustomersCol(uid).document()
            }

            val liveCustSnap = if (customer != null && customer.id.isNotBlank()) {
                custRef.get().await()
            } else null

            val currentDue = if (liveCustSnap != null && liveCustSnap.exists()) {
                liveCustSnap.getDouble("totalDue") ?: customer?.totalDue ?: 0.0
            } else {
                customer?.totalDue ?: 0.0
            }
            val newDue = when (entryType) {
                UdharEntryType.CREDIT -> round2(currentDue + safeAmount)
                UdharEntryType.PAYMENT -> round2(max(0.0, currentDue - safeAmount))
            }

            val batch = db.batch()
            if (liveCustSnap != null && liveCustSnap.exists()) {
                batch.update(
                    custRef,
                    mapOf(
                        "name" to cleanName,
                        "phone" to cleanPhone.ifEmpty { liveCustSnap.getString("phone").orEmpty() },
                        "totalDue" to newDue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    custRef,
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "totalDue" to newDue,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val entryRef = udharEntriesCol(uid).document()
            val entryMap = mutableMapOf<String, Any>(
                "userId" to uid,
                "customerId" to custRef.id,
                "customerName" to cleanName,
                "entryType" to entryType.name,
                "paymentMode" to paymentMode.name,
                "amount" to safeAmount,
                "dateKey" to todayDateKey(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhone.isNotEmpty()) entryMap["customerPhone"] = cleanPhone
            if (cleanNote.isNotEmpty()) entryMap["note"] = cleanNote
            batch.set(entryRef, entryMap)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
    private fun round3(v: Double): Double = round(v * 1000.0) / 1000.0
}
