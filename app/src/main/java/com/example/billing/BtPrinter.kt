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
            delay(800) // printer ekata print wenna welawa
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }
}

// 58mm printer = characters 32k (Font A)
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
        val space = (W - l.length - r.length).coerceAtLeast(1)
        return l.take(W - r.length - 1) + " ".repeat(space) + r + "\n"
    }

    fun build(shop: String, bill: Bill, lines: List<BillLine>): ByteArray {
        val o = ByteArrayOutputStream()
        fun t(s: String) = o.write(s.toByteArray())
        o.write(INIT)
        o.write(CENTER); o.write(BOLD_ON); t("$shop\n"); o.write(BOLD_OFF)
        t("Bill #${bill.id}\n")
        t(SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(bill.time)) + "\n")
        o.write(LEFT)
        t("-".repeat(W) + "\n")
        for (l in lines) {
            t("${l.name}\n")
            val factor = if (l.unit == "g") 0.001 else 1.0
            val unitLabel = if (l.unit == "L") "Liter" else l.unit
            t(twoCol("  ${qty(l.qty)} $unitLabel x ${money(l.price)}", money(l.qty * factor * l.price)))
        }
        t("-".repeat(W) + "\n")
        o.write(BOLD_ON); t(twoCol("TOTAL", money(bill.total))); o.write(BOLD_OFF)
        o.write(CENTER)
        t("\nThank you! Come again\n")
        o.write(FEED_CUT)
        return o.toByteArray()
    }
}
