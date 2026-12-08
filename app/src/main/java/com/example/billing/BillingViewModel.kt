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

class CartLine(val name: String, val price: Double, val baseUnit: String, val qtyText: String = "1", val qtyUnit: String = when (baseUnit) { "KG" -> "g"; "Liter" -> "L"; else -> "PCS" }) {
    val qty: Double get() = qtyText.toDoubleOrNull() ?: 0.0
    val amount: Double get() = qty * (if (baseUnit == "KG" && qtyUnit == "g") 0.001 else 1.0) * price
    fun copy(qtyText: String = this.qtyText, qtyUnit: String = this.qtyUnit) = CartLine(name, price, baseUnit, qtyText, qtyUnit)
}

data class ReceiptDraft(val bill: Bill, val lines: List<BillLine>, val alreadySaved: Boolean)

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
    var previewDraft by mutableStateOf<ReceiptDraft?>(null)
        private set
    var shopName by mutableStateOf(prefs.getString("shop", "My Shop") ?: "My Shop")
        private set
    var shopAddress by mutableStateOf(prefs.getString("shop_address", "") ?: "")
        private set
    var shopPhone by mutableStateOf(prefs.getString("shop_phone", "") ?: "")
        private set
    var cashierName by mutableStateOf(prefs.getString("cashier_name", "") ?: "")
        private set
    var cashierId by mutableStateOf(prefs.getString("cashier_id", "") ?: "")
        private set
    var printerAddress by mutableStateOf(prefs.getString("printer_addr", null))
    var printerName by mutableStateOf(prefs.getString("printer_name", null))

    fun saveItem(i: Item) = viewModelScope.launch { dao.saveItem(i) }
    fun deleteItem(i: Item) = viewModelScope.launch { dao.deleteItem(i) }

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

    private fun currentBill(total: Double) = Bill(
        time = System.currentTimeMillis(), total = total,
        cashierName = cashierName, cashierId = cashierId,
        shopName = shopName, shopAddress = shopAddress, shopPhone = shopPhone
    )

    fun prepareCheckoutPreview() {
        val valid = cart.filter { it.qty > 0 }
        if (valid.isEmpty()) { message = "Bill is empty"; return }
        if (shopName.isBlank()) { message = "Please enter the shop name in Settings"; return }
        if (cashierName.isBlank() || cashierId.isBlank()) { message = "Please enter cashier name and cashier ID in Settings"; return }
        val bill = currentBill(valid.sumOf { it.amount })
        val lines = valid.map { BillLine(billId = 0, name = it.name, qty = it.qty, price = it.price, unit = it.qtyUnit) }
        previewDraft = ReceiptDraft(bill, lines, false)
    }

    fun prepareReprintPreview(bill: Bill) = viewModelScope.launch {
        previewDraft = ReceiptDraft(bill, dao.lines(bill.id), true)
    }

    fun dismissPreview() { previewDraft = null }

    fun confirmPreviewAndPrint() = viewModelScope.launch {
        val draft = previewDraft ?: return@launch
        previewDraft = null
        val savedBill: Bill
        val savedLines: List<BillLine>
        if (draft.alreadySaved) {
            savedBill = draft.bill
            savedLines = draft.lines
        } else {
            val id = dao.insertBill(draft.bill)
            savedBill = draft.bill.copy(id = id)
            savedLines = draft.lines.map { it.copy(billId = id) }
            dao.insertLines(savedLines)
            cart.clear()
        }
        doPrint(savedBill, savedLines)
    }

    private suspend fun doPrint(bill: Bill, lines: List<BillLine>) {
        val addr = printerAddress ?: run { message = "Select a printer in Settings"; return }
        val bt = printer ?: run { message = "Bluetooth is not available on this phone"; return }
        try {
            bt.print(addr, Receipt.buildImage(bill, lines))
            message = "Print successful"
        } catch (e: Exception) { message = "Print failed: ${e.message}" }
    }

    fun testPrint() = viewModelScope.launch {
        val b = currentBill(150.0)
        doPrint(b, listOf(BillLine(billId = 0, name = "Test item", qty = 2.0, price = 75.0, unit = "L")))
    }

    fun updateShopDetails(name: String, address: String, phone: String, cashier: String, id: String) {
        shopName = name; shopAddress = address; shopPhone = phone; cashierName = cashier; cashierId = id
        prefs.edit().putString("shop", name).putString("shop_address", address).putString("shop_phone", phone)
            .putString("cashier_name", cashier).putString("cashier_id", id).apply()
        message = "Shop and cashier details saved"
    }

    @SuppressLint("MissingPermission")
    fun pairedDevices(): List<Pair<String, String>> = try {
        adapter?.bondedDevices?.map { (it.name ?: it.address) to it.address } ?: emptyList()
    } catch (e: SecurityException) { emptyList() }

    fun selectPrinter(name: String, address: String) {
        printerName = name; printerAddress = address
        prefs.edit().putString("printer_name", name).putString("printer_addr", address).apply()
        message = "Printer selected: $name"
    }
}
