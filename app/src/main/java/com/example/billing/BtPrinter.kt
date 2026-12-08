package com.example.billing

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.*

class BtPrinter(private val adapter: BluetoothAdapter) {
    private val spp: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    @SuppressLint("MissingPermission")
    suspend fun print(address: String, data: ByteArray) = withContext(Dispatchers.IO) {
        val device = adapter.getRemoteDevice(address)
        val socket = device.createRfcommSocketToServiceRecord(spp)
        try {
            adapter.cancelDiscovery()
            socket.connect()
            socket.outputStream.write(data)
            socket.outputStream.flush()
            delay(900)
        } finally { try { socket.close() } catch (_: Exception) {} }
    }
}

// Receipt is rendered once as a bitmap. The exact same bitmap is used by the
// on-screen preview and the 58 mm ESC/POS image printer. Android's system font
// fallback is used for Sinhala glyph shaping and rendering.
object Receipt {
    private const val WIDTH = 384 // 58 mm printer raster width (printable area)
    private const val MARGIN = 12
    private const val CONTENT = WIDTH - MARGIN * 2

    private data class DrawLine(
        val text: String,
        val size: Float = 17f,
        val bold: Boolean = false,
        val align: android.graphics.Paint.Align = android.graphics.Paint.Align.LEFT,
        val gapAfter: Int = 5,
        val indent: Int = MARGIN,
        val rightText: String? = null,
        val rightSize: Float = size,
        val rightBold: Boolean = bold
    )

    private fun money(v: Double) = "%.2f".format(Locale.US, v)
    private fun qty(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

    fun renderBitmap(bill: Bill, lines: List<BillLine>): android.graphics.Bitmap {
        val base = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            textSize = 17f
            // Android font fallback includes Sinhala on supported Android versions.
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        }

        fun textPaint(size: Float, bold: Boolean) = android.graphics.Paint(base).apply {
            textSize = size
            typeface = android.graphics.Typeface.create(
                "sans-serif",
                if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
            )
        }

        fun wrapped(
            text: String,
            size: Float,
            bold: Boolean,
            align: android.graphics.Paint.Align = android.graphics.Paint.Align.LEFT,
            gap: Int = 5,
            indent: Int = MARGIN,
            maxWidth: Float = (WIDTH - MARGIN - indent).toFloat()
        ): List<DrawLine> {
            val paint = textPaint(size, bold)
            val out = mutableListOf<DrawLine>()
            var current = ""
            text.split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (current.isNotEmpty() && paint.measureText(candidate) > maxWidth) {
                    out += DrawLine(current, size, bold, gapAfter = 1, indent = indent)
                    current = word
                } else current = candidate
            }
            if (current.isNotEmpty()) out += DrawLine(current, size, bold, align, gap, indent)
            if (out.isEmpty()) out += DrawLine("", size, bold, align, gap, indent)
            return out
        }

        val rows = mutableListOf<DrawLine>()

        // Shop identity: centered and bold at the top of the receipt.
        rows += wrapped(bill.shopName, 25f, true, android.graphics.Paint.Align.CENTER, 4)
        if (bill.shopAddress.isNotBlank()) {
            rows += wrapped(bill.shopAddress, 16f, true, android.graphics.Paint.Align.CENTER, 2)
        }
        if (bill.shopPhone.isNotBlank()) {
            rows += wrapped("Tel: ${bill.shopPhone}", 16f, true, android.graphics.Paint.Align.CENTER, 7)
        }
        rows += DrawLine("-".repeat(32), 14f, false, gapAfter = 6)

        // Bill and cashier details remain left aligned and visible on the receipt.
        rows += DrawLine("Bill #${bill.id.takeIf { it > 0 } ?: "NEW"}", 16f, false, gapAfter = 2)
        rows += DrawLine(
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(java.util.Date(bill.time)),
            15f, false, gapAfter = 2
        )
        rows += wrapped("Cashier: ${bill.cashierName}", 16f, false, gap = 2)
        rows += wrapped("Cashier ID: ${bill.cashierId}", 16f, false, gap = 6)
        rows += DrawLine("-".repeat(32), 14f, false, gapAfter = 7)

        // Product name on the left, line amount on the same row at the right.
        // Unit calculation sits below, slightly indented from the item name.
        lines.forEachIndexed { index, line ->
            val factor = if (line.unit == "g") 0.001 else 1.0
            val lineAmount = "Rs. ${money(line.qty * factor * line.price)}"
            val amountPaint = textPaint(16f, true)
            val nameWidth = (CONTENT - amountPaint.measureText(lineAmount) - 12f).coerceAtLeast(130f)
            val nameRows = wrapped(
                "${index + 1}. ${line.name}", 19f, true,
                gap = 1, indent = MARGIN, maxWidth = nameWidth
            )
            if (nameRows.isNotEmpty()) {
                val first = nameRows.first()
                rows += first.copy(rightText = lineAmount, rightSize = 16f, rightBold = true)
                rows += nameRows.drop(1)
            }

            val unitLabel = when (line.unit) {
                "g" -> "g"
                "KG" -> "KG"
                "L" -> "Liter"
                "PCS" -> "PCS"
                else -> line.unit
            }
            val calculation = "${qty(line.qty)} $unitLabel x Rs.${money(line.price)}/${if (line.unit == "g") "KG" else line.unit}"
            rows += wrapped(calculation, 14f, false, gap = 7, indent = 46)
        }

        rows += DrawLine("-".repeat(32), 14f, false, gapAfter = 8)
        // TOTAL label and amount are deliberately on ONE shared row.
        rows += DrawLine(
            "TOTAL", 20f, true,
            gapAfter = 10,
            indent = MARGIN,
            rightText = "Rs. ${money(bill.total)}",
            rightSize = 23f,
            rightBold = true
        )
        rows += DrawLine("-".repeat(32), 14f, false, gapAfter = 9)
        rows += wrapped("Thank you!", 19f, true, android.graphics.Paint.Align.CENTER, 2)
        rows += wrapped("Welcome again!", 19f, true, android.graphics.Paint.Align.CENTER, 10)

        var height = 18
        rows.forEach { row -> height += (row.size * 1.42f).toInt() + row.gapAfter }
        height += 14

        val bitmap = android.graphics.Bitmap.createBitmap(WIDTH, height, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        var y = 12f
        rows.forEach { row ->
            val paint = textPaint(row.size, row.bold).apply { textAlign = row.align }
            y += row.size
            val x = when (row.align) {
                android.graphics.Paint.Align.CENTER -> WIDTH / 2f
                android.graphics.Paint.Align.RIGHT -> (WIDTH - MARGIN).toFloat()
                else -> row.indent.toFloat()
            }
            canvas.drawText(row.text, x, y, paint)

            row.rightText?.let { right ->
                val rightPaint = textPaint(row.rightSize, row.rightBold).apply {
                    textAlign = android.graphics.Paint.Align.RIGHT
                }
                canvas.drawText(right, (WIDTH - MARGIN).toFloat(), y, rightPaint)
            }
            y += row.gapAfter
        }
        return bitmap
    }

    fun buildImage(bill: Bill, lines: List<BillLine>): ByteArray {
        val bitmap = renderBitmap(bill, lines)
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40)) // initialize
        out.write(byteArrayOf(0x1B, 0x61, 0x00)) // left align raster
        val widthBytes = (bitmap.width + 7) / 8
        var top = 0
        while (top < bitmap.height) {
            val bandHeight = minOf(128, bitmap.height - top)
            out.write(byteArrayOf(0x1D, 0x76, 0x30, 0x00,
                (widthBytes and 0xFF).toByte(), ((widthBytes shr 8) and 0xFF).toByte(),
                (bandHeight and 0xFF).toByte(), ((bandHeight shr 8) and 0xFF).toByte()))
            for (y in top until top + bandHeight) {
                for (xb in 0 until widthBytes) {
                    var value = 0
                    for (bit in 0..7) {
                        val x = xb * 8 + bit
                        if (x < bitmap.width) {
                            val pixel = bitmap.getPixel(x, y)
                            val luminance = (android.graphics.Color.red(pixel) * 299 + android.graphics.Color.green(pixel) * 587 + android.graphics.Color.blue(pixel) * 114) / 1000
                            if (luminance < 180) value = value or (1 shl (7 - bit))
                        }
                    }
                    out.write(value)
                }
            }
            top += bandHeight
        }
        out.write(byteArrayOf(0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x00))
        bitmap.recycle()
        return out.toByteArray()
    }
}
