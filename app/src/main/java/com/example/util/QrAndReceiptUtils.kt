package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.Bill
import com.example.data.model.BillStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.ShopProfile
import com.example.data.model.UdharCustomer
import com.example.data.model.UdharEntry
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

fun generateUpiQrBitmap(content: String, sizePx: Int = 560): Bitmap? {
    if (content.isBlank()) return null
    return try {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) 0xFF1A1916.toInt() else Color.WHITE
            }
        }
        Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    } catch (_: Exception) {
        null
    }
}

fun buildBillShareText(shop: ShopProfile, bill: Bill): String {
    val sb = StringBuilder()
    if (bill.parsedStatus() == BillStatus.VOIDED) {
        sb.appendLine("*** VOIDED BILL ***")
    }
    sb.appendLine("*${shop.shopName.ifBlank { "KiranaBill Store" }}*")
    if (shop.address.isNotBlank()) sb.appendLine(shop.address)
    if (shop.phone.isNotBlank()) sb.appendLine("Ph: ${shop.phone}")
    if (shop.gstNumber.isNotBlank()) sb.appendLine("GSTIN: ${shop.gstNumber}")
    sb.appendLine("------------------------")
    sb.appendLine("Bill No: ${bill.billNumber}")
    sb.appendLine("Date: ${formatDisplayDateTime(bill.createdAt)}")
    if (bill.customerName.isNotBlank()) sb.appendLine("Customer: ${bill.customerName}")
    sb.appendLine("------------------------")
    bill.items.forEach { item ->
        val unit = item.parsedUnit()
        sb.appendLine(item.name)
        sb.appendLine("  ${formatQty(item.quantity, unit)} x ${formatRupees(item.unitPrice)} = ${formatRupees(item.lineTotal)}")
    }
    sb.appendLine("------------------------")
    if (bill.discount > 0.0) {
        sb.appendLine("Subtotal: ${formatRupees(bill.subtotal)}")
        sb.appendLine("Discount: -${formatRupees(bill.discount)}")
    }
    sb.appendLine("*TOTAL: ${formatRupees(bill.totalAmount)}*")
    sb.appendLine("Payment: ${bill.parsedPaymentMethod().label}")
    if (bill.parsedPaymentMethod() == PaymentMethod.CASH && bill.cashTendered > bill.totalAmount) {
        sb.appendLine("Cash Received: ${formatRupees(bill.cashTendered)}")
        sb.appendLine("Change Returned: ${formatRupees(bill.cashTendered - bill.totalAmount)}")
    }
    if (shop.upiId.isNotBlank() && bill.parsedPaymentMethod() == PaymentMethod.UDHAR) {
        sb.appendLine("Pay via UPI: ${shop.upiId}")
    }
    if (bill.note.isNotBlank()) {
        sb.appendLine("Note: ${bill.note}")
    }
    sb.appendLine("------------------------")
    sb.appendLine(shop.receiptFooter.ifBlank { "Thank you for shopping! Visit again." })
    return sb.toString()
}

fun buildUdharReminderText(shop: ShopProfile, customer: UdharCustomer): String {
    val sb = StringBuilder()
    sb.appendLine("Namaste ${customer.name} ji,")
    sb.appendLine("Friendly reminder from *${shop.shopName.ifBlank { "our store" }}*.")
    sb.appendLine("Your pending Udhar balance is *${formatRupees(customer.totalDue)}*.")
    if (shop.upiId.isNotBlank()) {
        sb.appendLine("You can pay via UPI: ${shop.upiId}")
    }
    if (shop.phone.isNotBlank()) {
        sb.appendLine("Call: ${shop.phone}")
    }
    sb.appendLine("Thank you!")
    return sb.toString()
}

fun shareTextOnWhatsApp(context: Context, phone10Digits: String, message: String) {
    val cleanPhone = sanitizeIndianPhone(phone10Digits)
    try {
        if (cleanPhone.length == 10) {
            val encoded = URLEncoder.encode(message, "UTF-8")
            val uri = Uri.parse("https://api.whatsapp.com/send?phone=91$cleanPhone&text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return
            }
        }
    } catch (_: Exception) {
        // Fallback to standard share chooser below
    }
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share via WhatsApp / Apps").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })
}

fun launchUpiTestIntent(context: Context, upiId: String, shopName: String, amount: Double = 1.0) {
    val uriStr = buildUpiPaymentUri(upiId, shopName, amount, "KiranaBill UPI Test")
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Test ₹1 UPI Payment").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (_: Exception) {
        Toast.makeText(context, "No UPI app found on this device. Scan the QR from another phone.", Toast.LENGTH_LONG).show()
    }
}

fun shareReceiptImage(context: Context, shop: ShopProfile, bill: Bill) {
    try {
        val bitmap = renderReceiptBitmap(shop, bill)
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "receipt_${bill.billNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Receipt ${bill.billNumber} from ${shop.shopName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share or Print Receipt").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (e: Exception) {
        Toast.makeText(context, "Could not render receipt image: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun renderReceiptBitmap(shop: ShopProfile, bill: Bill): Bitmap {
    val width = 760
    val padding = 44f
    val isVoided = bill.parsedStatus() == BillStatus.VOIDED
    val showCashChange = bill.parsedPaymentMethod() == PaymentMethod.CASH && bill.cashTendered > bill.totalAmount

    // Compute exact dynamic height so footer/items never clip!
    var calcHeight = 64f
    if (isVoided) calcHeight += 36f
    calcHeight += 32f
    if (shop.address.isNotBlank()) calcHeight += 28f
    if (shop.phone.isNotBlank()) calcHeight += 26f
    if (shop.gstNumber.isNotBlank()) calcHeight += 26f
    calcHeight += 14f + 34f + 30f + 24f + 38f
    calcHeight += bill.items.size * 56f
    calcHeight += 36f
    if (bill.discount > 0.0) calcHeight += 62f
    calcHeight += 42f
    if (showCashChange) calcHeight += 56f
    if (bill.note.isNotBlank()) calcHeight += 30f
    calcHeight += 96f

    val height = calcHeight.toInt().coerceAtLeast(620)

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF0B6B4F.toInt()
        textSize = 36f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val voidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFB91C1C.toInt()
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF4A4740.toInt()
        textSize = 21f
        textAlign = Paint.Align.CENTER
    }
    val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1A1916.toInt()
        textSize = 22f
        textAlign = Paint.Align.LEFT
    }
    val leftBoldPaint = Paint(leftPaint).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1A1916.toInt()
        textSize = 22f
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.RIGHT
    }
    val rightBoldPaint = Paint(rightPaint).apply {
        textSize = 30f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFC6C1B5.toInt()
        strokeWidth = 2f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }

    var y = 64f
    if (isVoided) {
        canvas.drawText("*** VOIDED BILL ***", width / 2f, y, voidPaint)
        y += 36f
    }
    canvas.drawText(shop.shopName.ifBlank { "KiranaBill Store" }, width / 2f, y, titlePaint)
    y += 32f
    if (shop.address.isNotBlank()) {
        canvas.drawText(shop.address.take(48), width / 2f, y, subPaint)
        y += 28f
    }
    if (shop.phone.isNotBlank()) {
        canvas.drawText("Ph: ${shop.phone}", width / 2f, y, subPaint)
        y += 26f
    }
    if (shop.gstNumber.isNotBlank()) {
        canvas.drawText("GSTIN: ${shop.gstNumber}", width / 2f, y, subPaint)
        y += 26f
    }
    y += 14f
    canvas.drawLine(padding, y, width - padding, y, dashPaint)
    y += 34f
    canvas.drawText("Bill: ${bill.billNumber}", padding, y, leftBoldPaint)
    canvas.drawText(bill.parsedPaymentMethod().label, width - padding, y, rightPaint)
    y += 30f
    canvas.drawText(formatDisplayDateTime(bill.createdAt), padding, y, leftPaint)
    if (bill.customerName.isNotBlank()) {
        canvas.drawText(bill.customerName.take(20), width - padding, y, rightPaint)
    }
    y += 24f
    canvas.drawLine(padding, y, width - padding, y, dashPaint)
    y += 38f

    bill.items.forEach { item ->
        val unit = item.parsedUnit()
        canvas.drawText(item.name.take(30), padding, y, leftBoldPaint)
        canvas.drawText(formatRupees(item.lineTotal), width - padding, y, rightPaint)
        y += 24f
        canvas.drawText(
            "${formatQty(item.quantity, unit)} x ${formatRupees(item.unitPrice)}",
            padding,
            y,
            Paint(leftPaint).apply { color = 0xFF6B675E.toInt(); textSize = 19f }
        )
        y += 32f
    }

    canvas.drawLine(padding, y, width - padding, y, dashPaint)
    y += 36f
    if (bill.discount > 0.0) {
        canvas.drawText("Subtotal", padding, y, leftPaint)
        canvas.drawText(formatRupees(bill.subtotal), width - padding, y, rightPaint)
        y += 30f
        canvas.drawText("Discount", padding, y, leftPaint)
        canvas.drawText("-${formatRupees(bill.discount)}", width - padding, y, rightPaint)
        y += 32f
    }
    canvas.drawText("TOTAL", padding, y, Paint(leftBoldPaint).apply { textSize = 30f })
    canvas.drawText(formatRupees(bill.totalAmount), width - padding, y, rightBoldPaint)
    y += 36f
    if (showCashChange) {
        canvas.drawText("Cash Received", padding, y, leftPaint)
        canvas.drawText(formatRupees(bill.cashTendered), width - padding, y, rightPaint)
        y += 28f
        canvas.drawText("Change Returned", padding, y, leftPaint)
        canvas.drawText(formatRupees(bill.cashTendered - bill.totalAmount), width - padding, y, rightPaint)
        y += 28f
    }
    if (bill.note.isNotBlank()) {
        canvas.drawText("Note: ${bill.note.take(44)}", padding, y, Paint(leftPaint).apply { textSize = 19f; color = 0xFF5D5950.toInt() })
        y += 30f
    }
    y += 10f
    canvas.drawLine(padding, y, width - padding, y, dashPaint)
    y += 40f
    canvas.drawText(
        shop.receiptFooter.ifBlank { "Thank you for shopping!" }.take(52),
        width / 2f,
        y,
        subPaint
    )
    return bitmap
}

fun exportBillsCsv(context: Context, bills: List<Bill>) {
    try {
        val sb = StringBuilder()
        sb.appendLine("BillNumber,Date,Status,PaymentMethod,CustomerName,CustomerPhone,Subtotal,Discount,TotalAmount,CashTendered,ItemCount,Note")
        bills.forEach { bill ->
            sb.append(csvEscape(bill.billNumber)).append(',')
            sb.append(csvEscape(bill.dateKey)).append(',')
            sb.append(csvEscape(bill.status)).append(',')
            sb.append(csvEscape(bill.paymentMethod)).append(',')
            sb.append(csvEscape(bill.customerName)).append(',')
            sb.append(csvEscape(bill.customerPhone)).append(',')
            sb.append(bill.subtotal).append(',')
            sb.append(bill.discount).append(',')
            sb.append(bill.totalAmount).append(',')
            sb.append(bill.cashTendered).append(',')
            sb.append(bill.items.size).append(',')
            sb.append(csvEscape(bill.note)).appendLine()
        }
        shareCacheFile(context, "backups", "kiranabill_sales_${todayDateKey()}.csv", "text/csv", sb.toString())
    } catch (e: Exception) {
        Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

fun exportFullBackupJson(
    context: Context,
    shop: ShopProfile,
    products: List<Product>,
    bills: List<Bill>,
    customers: List<UdharCustomer>,
    entries: List<UdharEntry>
) {
    try {
        val root = JSONObject().apply {
            put("app", "KiranaBill")
            put("exportedOn", todayDateKey())
            put("shop", JSONObject().apply {
                put("shopName", shop.shopName)
                put("phone", shop.phone)
                put("address", shop.address)
                put("gstNumber", shop.gstNumber)
                put("upiId", shop.upiId)
                put("upiVerified", shop.upiVerified)
                put("billPrefix", shop.billPrefix)
                put("nextBillSeq", shop.nextBillSeq)
                put("receiptFooter", shop.receiptFooter)
            })
            put("products", JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("name", p.name)
                        put("barcode", p.barcode)
                        put("category", p.category)
                        put("unit", p.unit)
                        put("sellingPrice", p.sellingPrice)
                        put("stockQty", p.stockQty)
                        put("lowStockAt", p.lowStockAt)
                        put("favorite", p.favorite)
                    })
                }
            })
            put("bills", JSONArray().apply {
                bills.forEach { b ->
                    put(JSONObject().apply {
                        put("billNumber", b.billNumber)
                        put("dateKey", b.dateKey)
                        put("status", b.status)
                        put("paymentMethod", b.paymentMethod)
                        put("subtotal", b.subtotal)
                        put("discount", b.discount)
                        put("totalAmount", b.totalAmount)
                        put("cashTendered", b.cashTendered)
                        put("customerName", b.customerName)
                        put("customerPhone", b.customerPhone)
                        put("note", b.note)
                        put("items", JSONArray().apply {
                            b.items.forEach { item ->
                                put(JSONObject().apply {
                                    put("name", item.name)
                                    put("unit", item.unit)
                                    put("unitPrice", item.unitPrice)
                                    put("quantity", item.quantity)
                                    put("lineTotal", item.lineTotal)
                                })
                            }
                        })
                    })
                }
            })
            put("udharCustomers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("phone", c.phone)
                        put("totalDue", c.totalDue)
                    })
                }
            })
            put("udharEntries", JSONArray().apply {
                entries.forEach { e ->
                    put(JSONObject().apply {
                        put("customerName", e.customerName)
                        put("customerPhone", e.customerPhone)
                        put("entryType", e.entryType)
                        put("paymentMode", e.paymentMode)
                        put("amount", e.amount)
                        put("billNumber", e.billNumber)
                        put("dateKey", e.dateKey)
                        put("note", e.note)
                    })
                }
            })
        }
        shareCacheFile(context, "backups", "kiranabill_backup_${todayDateKey()}.json", "application/json", root.toString(2))
    } catch (e: Exception) {
        Toast.makeText(context, "Backup failed: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

fun exportAdminUsersCsv(context: Context, users: List<com.example.data.model.UserAccount>) {
    try {
        val sb = StringBuilder()
        sb.appendLine("DisplayName,Email,ShopName,UID,AppVersion,BillCount,TotalSales,ProductCount,UdharCustomers,LastActiveDate")
        users.forEach { u ->
            sb.append(csvEscape(u.displayName)).append(',')
            sb.append(csvEscape(u.email)).append(',')
            sb.append(csvEscape(u.shopName)).append(',')
            sb.append(csvEscape(u.userId.ifBlank { u.id })).append(',')
            sb.append(csvEscape(u.appVersion)).append(',')
            sb.append(u.billCount).append(',')
            sb.append(u.totalSales).append(',')
            sb.append(u.productCount).append(',')
            sb.append(u.udharCustomerCount).append(',')
            sb.append(csvEscape(u.lastActiveDateKey)).appendLine()
        }
        shareCacheFile(context, "backups", "kiranabill_users_${todayDateKey()}.csv", "text/csv", sb.toString())
    } catch (e: Exception) {
        Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun shareCacheFile(
    context: Context,
    folder: String,
    fileName: String,
    mimeType: String,
    content: String
) {
    val dir = File(context.cacheDir, folder).apply { mkdirs() }
    val file = File(dir, fileName)
    file.writeText(content)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Save or Share $fileName").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })
}

private fun csvEscape(value: String): String {
    val safePrefix = if (value.startsWith("=") || value.startsWith("+") || value.startsWith("-") || value.startsWith("@")) {
        "'$value"
    } else {
        value
    }
    val cleaned = safePrefix.replace("\"", "\"\"")
    return "\"$cleaned\""
}
