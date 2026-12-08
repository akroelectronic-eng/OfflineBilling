package com.example.billing

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CartLine(val name: String, val price: Double, val baseUnit: String, val qtyText: String = "1", val qtyUnit: String = if (baseUnit == "KG") "g" else "L") {
    val qty: Double get() = qtyText.toDoubleOrNull() ?: 0.0
    val amount: Double get() = qty * (if (baseUnit == "KG" && qtyUnit == "g") 0.001 else 1.0) * price
    fun copy(qtyText: String = this.qtyText, qtyUnit: String = this.qtyUnit) = CartLine(name, price, baseUnit, qtyText, qtyUnit)
}

class BillingViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDb.get(app).dao()
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val adapter = app.getSystemService(BluetoothManager::class.java)?.adapter
    private val printer = adapter?.let { BtPrinter(it) }

    val items = dao.items().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bills = dao.bills().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cart = mutableStateListOf<CartLine>()
    val total: Double get() = cart.sumOf { it.amount }

    var message by mutableStateOf<String?>(null)
    var shopName by mutableStateOf(prefs.getString("shop", "My Shop") ?: "My Shop")
    var printerAddress by mutableStateOf(prefs.getString("printer_addr", null))
    var printerName by mutableStateOf(prefs.getString("printer_name", null))

    // ---- Items ----
    fun saveItem(i: Item) = viewModelScope.launch { dao.saveItem(i) }
    fun deleteItem(i: Item) = viewModelScope.launch { dao.deleteItem(i) }

    // ---- Cart ----
    fun addToCart(item: Item) {
        val idx = cart.indexOfFirst { it.name == item.name && it.price == item.price && it.baseUnit == item.unit }
        if (idx >= 0) {
            val q = cart[idx].qty + 1
            cart[idx] = cart[idx].copy(if (q % 1.0 == 0.0) q.toLong().toString() else q.toString())
        } else cart.add(CartLine(item.name, item.price, item.unit))
    }
    fun setQty(index: Int, text: String) { cart[index] = cart[index].copy(qtyText = text) }
    fun setQtyUnit(index: Int, unit: String) { cart[index] = cart[index].copy(qtyUnit = unit) }
    fun removeLine(index: Int) { cart.removeAt(index) }

    fun checkout() = viewModelScope.launch {
        val lines = cart.filter { it.qty > 0 }
        if (lines.isEmpty()) { message = "Bill is empty"; return@launch }
        val bill = Bill(time = System.currentTimeMillis(), total = lines.sumOf { it.amount })
        val id = dao.insertBill(bill)
        val billLines = lines.map { BillLine(billId = id, name = it.name, qty = it.qty, price = it.price, unit = it.qtyUnit) }
        dao.insertLines(billLines)
        cart.clear()
        doPrint(bill.copy(id = id), billLines)
    }

    fun reprint(bill: Bill) = viewModelScope.launch { doPrint(bill, dao.lines(bill.id)) }

    // ---- Printer ----
    private suspend fun doPrint(bill: Bill, lines: List<BillLine>) {
        val addr = printerAddress ?: run { message = "Select a printer in Settings"; return }
        val bt = printer ?: run { message = "Bluetooth is not available on this phone"; return }
        try {
            bt.print(addr, Receipt.build(shopName, bill, lines))
            message = "Print successful"
        } catch (e: Exception) {
            message = "Print failed: ${e.message}"
        }
    }

    fun testPrint() = viewModelScope.launch {
        val b = Bill(id = 0, time = System.currentTimeMillis(), total = 150.0)
        doPrint(b, listOf(BillLine(billId = 0, name = "Test item", qty = 2.0, price = 75.0, unit = "L")))
    }

    @SuppressLint("MissingPermission")
    fun pairedDevices(): List<Pair<String, String>> = try {
        adapter?.bondedDevices?.map { (it.name ?: it.address) to it.address } ?: emptyList()
    } catch (e: SecurityException) { emptyList() }

    fun selectPrinter(name: String, address: String) {
        printerName = name; printerAddress = address
        prefs.edit().putString("printer_name", name).putString("printer_addr", address).apply()
    }

    fun updateShopName(s: String) {
        shopName = s
        prefs.edit().putString("shop", s).apply()
    }
}
