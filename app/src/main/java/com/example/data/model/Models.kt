package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ProductUnit(val label: String, val shortLabel: String) {
    PACK("Packaged (pc)", "pc"),
    KG("Loose (kg)", "kg");

    companion object {
        fun fromRaw(raw: String?): ProductUnit =
            entries.firstOrNull { it.name == raw } ?: PACK
    }
}

enum class PaymentMethod(val label: String) {
    UPI("UPI QR"),
    CASH("Cash"),
    UDHAR("Udhar");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class BillStatus {
    COMPLETED,
    VOIDED;

    companion object {
        fun fromRaw(raw: String?): BillStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class UdharEntryType {
    CREDIT,
    PAYMENT;

    companion object {
        fun fromRaw(raw: String?): UdharEntryType =
            entries.firstOrNull { it.name == raw } ?: CREDIT
    }
}

enum class UdharPaymentMode(val label: String) {
    BILL("Bill Udhar"),
    CASH("Cash"),
    UPI("UPI");

    companion object {
        fun fromRaw(raw: String?): UdharPaymentMode =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

/**
 * Owner email authorized for the read-only Admin Panel (strictly mirrored in firestore.rules).
 */
const val ADMIN_EMAIL = "satya.dcee@gmail.com"

fun isAdminEmail(email: String?, emailVerified: Boolean): Boolean =
    emailVerified && email?.trim().equals(ADMIN_EMAIL, ignoreCase = true)

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val shopName: String = "",
    val appVersion: String = "1.1",
    val billCount: Long = 0L,
    val productCount: Long = 0L,
    val udharCustomerCount: Long = 0L,
    val totalSales: Double = 0.0,
    val lastActiveDateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AdminShopDetail(
    val user: UserAccount,
    val profile: ShopProfile,
    val recentBills: List<Bill>,
    val productCount: Int,
    val totalUdharDue: Double,
    val udharCustomerCount: Int
)

@Keep
@IgnoreExtraProperties
data class ShopProfile(
    @DocumentId val id: String = "profile",
    val userId: String = "",
    val shopName: String = "My Kirana Store",
    val phone: String = "",
    val address: String = "",
    val gstNumber: String = "",
    val upiId: String = "",
    val upiVerified: Boolean = false,
    val billPrefix: String = "KB",
    val nextBillSeq: Long = 1L,
    val receiptFooter: String = "Thank you for shopping! Visit again.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val barcode: String = "",
    val category: String = "General",
    val unit: String = ProductUnit.PACK.name,
    val sellingPrice: Double = 0.0,
    val stockQty: Double = 0.0,
    val lowStockAt: Double = 5.0,
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedUnit(): ProductUnit = ProductUnit.fromRaw(unit)
    fun hasLowStock(): Boolean = stockQty <= lowStockAt
}

@Keep
@IgnoreExtraProperties
data class BillItem(
    val productId: String = "",
    val name: String = "",
    val unit: String = ProductUnit.PACK.name,
    val unitPrice: Double = 0.0,
    val quantity: Double = 0.0,
    val lineTotal: Double = 0.0
) {
    fun parsedUnit(): ProductUnit = ProductUnit.fromRaw(unit)
}

@Keep
@IgnoreExtraProperties
data class Bill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val billNumber: String = "",
    val items: List<BillItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val cashTendered: Double = 0.0,
    val customerName: String = "",
    val customerPhone: String = "",
    val note: String = "",
    val dateKey: String = "",
    val status: String = BillStatus.COMPLETED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedPaymentMethod(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
    fun parsedStatus(): BillStatus = BillStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class UdharCustomer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val totalDue: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UdharEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val entryType: String = UdharEntryType.CREDIT.name,
    val paymentMode: String = UdharPaymentMode.BILL.name,
    val amount: Double = 0.0,
    val note: String = "",
    val billNumber: String = "",
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedType(): UdharEntryType = UdharEntryType.fromRaw(entryType)
    fun parsedMode(): UdharPaymentMode = UdharPaymentMode.fromRaw(paymentMode)
}

data class CartLine(
    val product: Product,
    val quantity: Double
) {
    val lineTotal: Double
        get() = kotlin.math.round(product.sellingPrice * quantity * 100.0) / 100.0
}

val PRODUCT_CATEGORIES = listOf(
    "Grains & Atta",
    "Dal & Pulses",
    "Oil & Ghee",
    "Dairy & Bread",
    "Snacks & Biscuits",
    "Beverages",
    "Spices & Masala",
    "Household & Soap",
    "General"
)

data class StarterProduct(
    val name: String,
    val barcode: String,
    val category: String,
    val unit: ProductUnit,
    val sellingPrice: Double,
    val stockQty: Double,
    val lowStockAt: Double,
    val favorite: Boolean
)

/**
 * Standard Indian Kirana essential product templates (explicitly user-triggered from empty state/catalog).
 * Zero fake bills or customers are seeded.
 */
object KiranaStarterCatalog {
    val essentials: List<StarterProduct> = listOf(
        StarterProduct("Aashirvaad Atta 5kg", "8901725121211", "Grains & Atta", ProductUnit.PACK, 245.0, 20.0, 4.0, true),
        StarterProduct("Loose Chakki Atta", "", "Grains & Atta", ProductUnit.KG, 42.0, 50.0, 10.0, true),
        StarterProduct("Loose Basmati Rice", "", "Grains & Atta", ProductUnit.KG, 85.0, 40.0, 8.0, true),
        StarterProduct("Loose Sugar (Cheeni)", "", "Grains & Atta", ProductUnit.KG, 44.0, 60.0, 10.0, true),
        StarterProduct("Loose Toor Dal", "", "Dal & Pulses", ProductUnit.KG, 148.0, 25.0, 5.0, true),
        StarterProduct("Loose Moong Dal", "", "Dal & Pulses", ProductUnit.KG, 118.0, 20.0, 5.0, false),
        StarterProduct("Loose Chana Dal", "", "Dal & Pulses", ProductUnit.KG, 88.0, 20.0, 5.0, false),
        StarterProduct("Fortune Sunflower Oil 1L", "8906007281213", "Oil & Ghee", ProductUnit.PACK, 145.0, 24.0, 6.0, true),
        StarterProduct("Amul Taaza Milk 500ml", "8901262010016", "Dairy & Bread", ProductUnit.PACK, 28.0, 30.0, 6.0, true),
        StarterProduct("Amul Butter 100g", "8901262010122", "Dairy & Bread", ProductUnit.PACK, 60.0, 18.0, 4.0, false),
        StarterProduct("Maggi 2-Min Noodles 70g", "8901058851298", "Snacks & Biscuits", ProductUnit.PACK, 14.0, 60.0, 12.0, true),
        StarterProduct("Parle-G Gold 100g", "8901719101014", "Snacks & Biscuits", ProductUnit.PACK, 10.0, 80.0, 15.0, true),
        StarterProduct("Britannia Good Day 100g", "8901063015012", "Snacks & Biscuits", ProductUnit.PACK, 20.0, 40.0, 8.0, false),
        StarterProduct("Tata Salt 1kg", "8904043901015", "Spices & Masala", ProductUnit.PACK, 28.0, 35.0, 8.0, true),
        StarterProduct("Tata Tea Gold 250g", "8901052001026", "Beverages", ProductUnit.PACK, 145.0, 20.0, 4.0, false),
        StarterProduct("Nescafe Classic 50g", "8901058852424", "Beverages", ProductUnit.PACK, 165.0, 12.0, 3.0, false),
        StarterProduct("Haldi Powder (Loose)", "", "Spices & Masala", ProductUnit.KG, 240.0, 5.0, 1.0, false),
        StarterProduct("Jeera Whole (Loose)", "", "Spices & Masala", ProductUnit.KG, 380.0, 4.0, 1.0, false),
        StarterProduct("Poha Thick (Loose)", "", "Grains & Atta", ProductUnit.KG, 56.0, 25.0, 5.0, false),
        StarterProduct("Sooji / Rava (Loose)", "", "Grains & Atta", ProductUnit.KG, 48.0, 20.0, 4.0, false),
        StarterProduct("Surf Excel Easy Wash 500g", "8901030676017", "Household & Soap", ProductUnit.PACK, 72.0, 20.0, 5.0, false),
        StarterProduct("Dettol Original Soap 125g", "8901396385011", "Household & Soap", ProductUnit.PACK, 45.0, 25.0, 5.0, false),
        StarterProduct("Colgate Strong Teeth 100g", "8901314010018", "Household & Soap", ProductUnit.PACK, 65.0, 18.0, 4.0, false),
        StarterProduct("Vim Dishwash Bar 200g", "8901030704017", "Household & Soap", ProductUnit.PACK, 20.0, 36.0, 8.0, false)
    )
}
