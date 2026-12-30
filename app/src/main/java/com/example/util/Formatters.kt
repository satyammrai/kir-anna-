package com.example.util

import android.net.Uri
import com.example.data.model.ProductUnit
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * Formats numbers using authentic Indian numbering system (Lakhs/Crores):
 * e.g. 0 -> ₹0, 1000 -> ₹1,000, 123456.5 -> ₹1,23,456.50
 */
fun formatIndianNumber(value: Double, includeDecimals: Boolean): String {
    val clean = if (abs(value) < 0.005) 0.0 else abs(value)
    val roundedPaise = round(clean * 100.0).toLong()
    val wholePart = roundedPaise / 100L
    val paisePart = roundedPaise % 100L

    val digits = wholePart.toString()
    val grouped = if (digits.length <= 3) {
        digits
    } else {
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in remaining.length - 1 downTo 0) {
            sb.append(remaining[i])
            count++
            if (count % 2 == 0 && i != 0) {
                sb.append(',')
            }
        }
        sb.reverse().append(',').append(lastThree).toString()
    }

    return if (includeDecimals) {
        "$grouped.${paisePart.toString().padStart(2, '0')}"
    } else {
        grouped
    }
}

fun formatRupees(amount: Double, forceDecimals: Boolean = false): String {
    val clean = if (abs(amount) < 0.005) 0.0 else amount
    val sign = if (clean < 0) "-" else ""
    val absVal = abs(clean)
    val roundedPaise = round(absVal * 100.0).toLong()
    val isWhole = (roundedPaise % 100L) == 0L
    val formatted = formatIndianNumber(absVal, includeDecimals = forceDecimals || !isWhole)
    return "${sign}₹$formatted"
}

fun roundMoney(value: Double): Double = round(value * 100.0) / 100.0

fun roundWeight(value: Double): Double = round(value * 1000.0) / 1000.0

fun computeWeightFromAmount(amountRs: Double, pricePerKg: Double): Double {
    if (amountRs <= 0.0 || pricePerKg <= 0.0) return 0.0
    return roundWeight(amountRs / pricePerKg)
}

fun normalizeBarcode(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.length >= 8 && trimmed.all { it.isDigit() }) {
        trimmed.trimStart('0').ifEmpty { "0" }
    } else {
        trimmed.lowercase(Locale.US)
    }
}

fun barcodesMatch(a: String, b: String): Boolean {
    if (a.isBlank() || b.isBlank()) return false
    return normalizeBarcode(a) == normalizeBarcode(b)
}

fun formatQty(qty: Double, unit: ProductUnit): String {
    return when (unit) {
        ProductUnit.PACK -> {
            val count = if (abs(qty - floor(qty + 0.0001)) < 0.01) qty.toInt().toString()
            else String.format(Locale.US, "%.1f", qty)
            "$count pc"
        }
        ProductUnit.KG -> {
            if (qty < 1.0 && qty > 0.0) {
                val grams = Math.round(qty * 1000.0)
                "$grams g"
            } else if (abs(qty - Math.rint(qty)) < 0.001) {
                "${qty.toInt()} kg"
            } else {
                val trimmed = String.format(Locale.US, "%.3f", qty).trimEnd('0').trimEnd('.')
                "$trimmed kg"
            }
        }
    }
}

fun formatStockCompact(qty: Double, unit: ProductUnit): String {
    return when (unit) {
        ProductUnit.PACK -> {
            val clean = if (abs(qty - Math.rint(qty)) < 0.01) Math.round(qty).toString()
            else String.format(Locale.US, "%.1f", qty)
            "$clean left"
        }
        ProductUnit.KG -> {
            val trimmed = String.format(Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')
            "$trimmed kg"
        }
    }
}

fun todayDateKey(): String = dateKeyFor(Date())

fun dateKeyFor(date: Date): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

fun offsetDateKey(daysAgo: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
    return dateKeyFor(cal.time)
}

fun formatDisplayDateTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
}

fun formatDisplayTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
}

fun formatShortDate(dateKey: String): String {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return dateKey
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(parsed)
    } catch (_: Exception) {
        dateKey
    }
}

fun isValidUpiId(upiId: String): Boolean {
    val trimmed = upiId.trim()
    return trimmed.matches(Regex("^[a-zA-Z0-9._\\-]{2,256}@[a-zA-Z0-9]{2,64}$"))
}

fun buildUpiPaymentUri(
    upiId: String,
    payeeName: String,
    amount: Double,
    note: String
): String {
    val cleanAmount = String.format(Locale.US, "%.2f", amount.coerceAtLeast(0.0))
    return Uri.Builder()
        .scheme("upi")
        .authority("pay")
        .appendQueryParameter("pa", upiId.trim())
        .appendQueryParameter("pn", payeeName.trim().ifEmpty { "Kirana Store" })
        .appendQueryParameter("am", cleanAmount)
        .appendQueryParameter("cu", "INR")
        .appendQueryParameter("tn", note.trim().take(50))
        .build()
        .toString()
}

fun sanitizeIndianPhone(raw: String): String =
    raw.filter { it.isDigit() }.takeLast(10)

fun initialsOf(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}
