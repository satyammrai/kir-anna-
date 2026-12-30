package com.example

import com.example.data.model.CartLine
import com.example.data.model.Product
import com.example.data.model.ProductUnit
import com.example.ui.viewmodel.BillingCartState
import com.example.util.barcodesMatch
import com.example.util.computeWeightFromAmount
import com.example.util.formatIndianNumber
import com.example.util.formatQty
import com.example.util.formatRupees
import com.example.util.initialsOf
import com.example.util.isValidUpiId
import com.example.util.sanitizeIndianPhone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KiranaMathAndFormatTest {

    @Test
    fun indianCurrencyFormatting_isAccurate() {
        assertEquals("₹0", formatRupees(0.0))
        assertEquals("₹0", formatRupees(0.001))
        assertEquals("₹99", formatRupees(99.0))
        assertEquals("₹1,000", formatRupees(1000.0))
        assertEquals("₹12,345", formatRupees(12345.0))
        assertEquals("₹12,345.50", formatRupees(12345.5))
        assertEquals("₹1,23,456", formatRupees(123456.0))
        assertEquals("₹1,23,456.78", formatRupees(123456.78))
        assertEquals("₹12,34,56,789.90", formatRupees(123456789.9))
        assertEquals("-₹500.25", formatRupees(-500.25))
        assertEquals("₹45.00", formatRupees(45.0, forceDecimals = true))
        assertEquals("1,00,000", formatIndianNumber(100000.0, false))
    }

    @Test
    fun weightAndQuantityFormatting_isAccurate() {
        assertEquals("250 g", formatQty(0.25, ProductUnit.KG))
        assertEquals("500 g", formatQty(0.5, ProductUnit.KG))
        assertEquals("750 g", formatQty(0.75, ProductUnit.KG))
        assertEquals("1 kg", formatQty(1.0, ProductUnit.KG))
        assertEquals("1.25 kg", formatQty(1.25, ProductUnit.KG))
        assertEquals("2 kg", formatQty(2.0, ProductUnit.KG))
        assertEquals("3 pc", formatQty(3.0, ProductUnit.PACK))
    }

    @Test
    fun reverseBillingWeightCalculation_isAccurate() {
        // ₹50 worth of sugar at ₹44/kg -> 1.136 kg
        assertEquals(1.136, computeWeightFromAmount(50.0, 44.0), 0.0001)
        // ₹25 worth of dal at ₹100/kg -> 0.25 kg (250g)
        assertEquals(0.25, computeWeightFromAmount(25.0, 100.0), 0.0001)
        // Guard zero division
        assertEquals(0.0, computeWeightFromAmount(50.0, 0.0), 0.0001)
        assertEquals(0.0, computeWeightFromAmount(0.0, 44.0), 0.0001)
    }

    @Test
    fun cartSubtotalDiscountAndTotal_areAccurate() {
        val sugar = Product(id = "1", name = "Sugar", unit = "KG", sellingPrice = 44.0)
        val atta = Product(id = "2", name = "Atta 5kg", unit = "PACK", sellingPrice = 245.5)
        val dal = Product(id = "3", name = "Toor Dal", unit = "KG", sellingPrice = 148.0)

        val cart = BillingCartState(
            lines = listOf(
                CartLine(sugar, 1.5),   // 66.00
                CartLine(atta, 2.0),    // 491.00
                CartLine(dal, 0.25)     // 37.00
            ),
            discountAmount = 14.0
        )
        assertEquals(594.0, cart.subtotal, 0.001)
        assertEquals(14.0, cart.effectiveDiscount, 0.001)
        assertEquals(580.0, cart.totalAmount, 0.001)

        // Discount cannot exceed subtotal
        val overDiscount = cart.copy(discountAmount = 999.0)
        assertEquals(594.0, overDiscount.effectiveDiscount, 0.001)
        assertEquals(0.0, overDiscount.totalAmount, 0.001)
    }

    @Test
    fun barcodeNormalization_matchesEanAndUpcVariants() {
        assertTrue(barcodesMatch("8901725121211", "08901725121211"))
        assertTrue(barcodesMatch("  8901058851298 ", "8901058851298"))
        assertTrue(barcodesMatch("SKU-AbC", "sku-abc"))
        assertFalse(barcodesMatch("8901725121211", "8901725121212"))
        assertFalse(barcodesMatch("", "8901725121211"))
    }

    @Test
    fun upiValidationAndPhoneSanitization_work() {
        assertTrue(isValidUpiId("sharma.kirana@okaxis"))
        assertTrue(isValidUpiId("9876543210@ybl"))
        assertTrue(isValidUpiId("store-1@paytm"))
        assertTrue(isValidUpiId("shop@ok2sbi"))
        assertFalse(isValidUpiId("not-a-upi"))
        assertFalse(isValidUpiId("@upi"))
        assertFalse(isValidUpiId("shop@"))

        assertEquals("9876543210", sanitizeIndianPhone("+91 98765-43210"))
        assertEquals("9876543210", sanitizeIndianPhone("919876543210"))
        assertEquals("RJ", initialsOf("Ramesh Joshi"))
        assertEquals("SU", initialsOf("Suresh"))
        assertEquals("?", initialsOf("   "))
    }

    @Test
    fun adminEmailAuthorization_enforcesVerifiedOwner() {
        assertTrue(com.example.data.model.isAdminEmail("satya.dcee@gmail.com", true))
        assertTrue(com.example.data.model.isAdminEmail("SATYA.DCEE@gmail.com ", true))
        assertFalse(com.example.data.model.isAdminEmail("satya.dcee@gmail.com", false))
        assertFalse(com.example.data.model.isAdminEmail("other@gmail.com", true))
        assertFalse(com.example.data.model.isAdminEmail(null, true))
        assertFalse(com.example.data.model.isAdminEmail("", true))
    }
}
