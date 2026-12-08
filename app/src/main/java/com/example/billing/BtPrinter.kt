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

// ESC/POS receipt formatted for a standard 58 mm printer (Font A, 32 columns).
object Receipt {
    private const val W = 32
    private val INIT = byteArrayOf(0x1B, 0x40)
    private val CENTER = byteArrayOf(0x1B, 0x61, 1)
    private val LEFT = byteArrayOf(0x1B, 0x61, 0)
    private val BOLD_ON = byteArrayOf(0x1B, 0x45, 1)
    private val BOLD_OFF = byteArrayOf(0x1B, 0x45, 0)
    private val FEED_CUT = byteArrayOf(0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x00)
    private fun money(v: Double) = "%.2f".format(Locale.US, v)
    private fun qty(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
    private fun twoCol(l: String, r: String): String {
        val gap = (W - l.length - r.length).coerceAtLeast(1)
        return l.take((W - r.length - gap).coerceAtLeast(1)) + " ".repeat(gap) + r + "\n"
    }
    fun previewText(bill: Bill, lines: List<BillLine>): String = buildString {
        appendLine(bill.shopName.uppercase(Locale.getDefault()))
        if (bill.shopAddress.isNotBlank()) appendLine(bill.shopAddress)
        if (bill.shopPhone.isNotBlank()) appendLine("Tel: ${bill.shopPhone}")
        appendLine("--------------------------------")
        appendLine("Bill #${bill.id.takeIf { it > 0 } ?: "NEW"}")
        appendLine(SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(bill.time)))
        appendLine("Cashier: ${bill.cashierName}")
        appendLine("Cashier ID: ${bill.cashierId}")
        appendLine("--------------------------------")
        lines.forEach { line ->
            appendLine(line.name)
            val factor = if (line.unit == "g") 0.001 else 1.0
            val unitLabel = when (line.unit) { "g" -> "g"; "KG" -> "KG"; "L" -> "Liter"; "PCS" -> "PCS"; else -> line.unit }
            appendLine(twoCol("${qty(line.qty)} $unitLabel @ ${money(line.price)}/${line.unit.let { if (it == "g") "KG" else it }}", money(line.qty * factor * line.price)).trimEnd())
        }
        appendLine("--------------------------------")
        appendLine(twoCol("TOTAL", money(bill.total)).trimEnd())
        appendLine("Thank you!")
        append("Welcome again!")
    }
    fun build(bill: Bill, lines: List<BillLine>): ByteArray {
        val out = ByteArrayOutputStream()
        fun text(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        out.write(INIT); out.write(CENTER); out.write(BOLD_ON)
        text(bill.shopName.take(W) + "\n"); out.write(BOLD_OFF)
        if (bill.shopAddress.isNotBlank()) text(bill.shopAddress.take(W) + "\n")
        if (bill.shopPhone.isNotBlank()) text(("Tel: " + bill.shopPhone).take(W) + "\n")
        text("-".repeat(W) + "\n")
        text("Bill #${bill.id}\n")
        text(SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(bill.time)) + "\n")
        text("Cashier: ${bill.cashierName.take(20)}\n")
        text("Cashier ID: ${bill.cashierId.take(20)}\n")
        out.write(LEFT); text("-".repeat(W) + "\n")
        lines.forEach { line ->
            text(line.name.take(W) + "\n")
            val factor = if (line.unit == "g") 0.001 else 1.0
            val unitLabel = when (line.unit) { "L" -> "L"; "PCS" -> "pcs"; else -> line.unit }
            text(twoCol("${qty(line.qty)} $unitLabel @ ${money(line.price)}/${if (line.unit == "g") "KG" else line.unit}", money(line.qty * factor * line.price)))
        }
        text("-".repeat(W) + "\n")
        out.write(BOLD_ON); text(twoCol("TOTAL", money(bill.total))); out.write(BOLD_OFF)
        out.write(CENTER); text("\nThank you!\nWelcome again!\n")
        out.write(FEED_CUT)
        return out.toByteArray()
    }
}
