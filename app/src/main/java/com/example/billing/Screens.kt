package com.example.billing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

private fun money(v: Double) = "%.2f".format(Locale.US, v)

// ---------------- Billing ----------------
@Composable
fun BillingScreen(vm: BillingViewModel) {
    var query by remember { mutableStateOf("") }
    val allItems by vm.items.collectAsState()
    val matches = if (query.isBlank()) emptyList() else allItems.filter { it.name.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize().padding(8.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Search items") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        if (matches.isNotEmpty()) {
            LazyColumn(Modifier.heightIn(max = 200.dp)) {
                items(matches, key = { it.id }) { item ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { vm.addToCart(item); query = "" }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) { Text(item.name); Text("${money(item.price)} / ${item.unit}") }
                    HorizontalDivider()
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Current bill", style = MaterialTheme.typography.titleMedium)
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(vm.cart) { i, line ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(line.name)
                        Text("Price per ${line.baseUnit}: ${money(line.price)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        OutlinedTextField(
                            value = line.qtyText, onValueChange = { vm.setQty(i, it) },
                            singleLine = true, modifier = Modifier.width(82.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            label = { Text("Qty") }
                        )
                        if (line.baseUnit == "KG") {
                            Row {
                                TextButton(onClick = { vm.setQtyUnit(i, "g") }) { Text(if (line.qtyUnit == "g") "[g]" else "g") }
                                TextButton(onClick = { vm.setQtyUnit(i, "KG") }) { Text(if (line.qtyUnit == "KG") "[KG]" else "KG") }
                            }
                        } else Text("Liter", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(money(line.amount), Modifier.width(76.dp).padding(start = 4.dp))
                    IconButton(onClick = { vm.removeLine(i) }) { Icon(Icons.Default.Delete, "Remove") }
                }
                HorizontalDivider()
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("TOTAL", fontSize = 24.sp)
            Text(money(vm.total), fontSize = 24.sp)
        }
        Button(onClick = { vm.checkout() }, modifier = Modifier.fillMaxWidth(), enabled = vm.cart.isNotEmpty()) {
            Text("Save & Print")
        }
    }
}

// ---------------- Items ----------------
@Composable
fun ItemsScreen(vm: BillingViewModel) {
    val allItems by vm.items.collectAsState()
    var editing by remember { mutableStateOf<Item?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
            items(allItems, key = { it.id }) { item ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { editing = item; showDialog = true }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) { Text(item.name); Text("${money(item.price)} / ${item.unit}") }
                HorizontalDivider()
            }
        }
        FloatingActionButton(
            onClick = { editing = null; showDialog = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Icon(Icons.Default.Add, "Add") }
    }

    if (showDialog) {
        ItemDialog(
            item = editing,
            onDismiss = { showDialog = false },
            onSave = { vm.saveItem(it); showDialog = false },
            onDelete = { vm.deleteItem(it); showDialog = false }
        )
    }
}

@Composable
private fun ItemDialog(item: Item?, onDismiss: () -> Unit, onSave: (Item) -> Unit, onDelete: (Item) -> Unit) {
    var name by remember { mutableStateOf(item?.name ?: "") }
    var price by remember { mutableStateOf(item?.price?.toString() ?: "") }
    var unit by remember { mutableStateOf(item?.unit ?: "KG") }
    var unitMenu by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Add item" else "Edit item") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Item name") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    price, { price = it }, label = { Text("Price per $unit") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Box {
                    TextButton(onClick = { unitMenu = true }) { Text("Unit: $unit  (tap to change)") }
                    DropdownMenu(expanded = unitMenu, onDismissRequest = { unitMenu = false }) {
                        listOf("KG", "Liter").forEach { choice ->
                            DropdownMenuItem(text = { Text(choice) }, onClick = { unit = choice; unitMenu = false })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = price.toDoubleOrNull()
                if (name.isNotBlank() && p != null) onSave(Item(item?.id ?: 0, name.trim(), p, unit))
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (item != null) TextButton(onClick = { onDelete(item) }) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

// ---------------- History ----------------
@Composable
fun HistoryScreen(vm: BillingViewModel) {
    val bills by vm.bills.collectAsState()
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    val startOfDay = remember(bills.size) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val today = bills.filter { it.time >= startOfDay }

    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Text(
            "Today: ${today.size} bills  |  Total: ${money(today.sumOf { it.total })}",
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp)
        )
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxSize()) {
            items(bills, key = { it.id }) { b ->
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Bill #${b.id}")
                        Text(fmt.format(Date(b.time)), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(money(b.total))
                    TextButton(onClick = { vm.reprint(b) }) { Text("Print") }
                }
                HorizontalDivider()
            }
        }
    }
}

// ---------------- Settings ----------------
@Composable
fun SettingsScreen(vm: BillingViewModel) {
    var showPicker by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = vm.shopName, onValueChange = { vm.updateShopName(it) },
            label = { Text("Shop name (receipt heading)") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Text("Printer: ${vm.printerName ?: "Not selected"}")
        Button(onClick = { showPicker = true }) { Text("Select printer") }
        OutlinedButton(onClick = { vm.testPrint() }) { Text("Test print") }
    }

    if (showPicker) {
        val devices = vm.pairedDevices()
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Paired printers") },
            text = {
                if (devices.isEmpty()) {
                    Text("No paired printer found. Pair your printer in Android Bluetooth settings first.")
                } else {
                    Column {
                        devices.forEach { (name, addr) ->
                            TextButton(onClick = { vm.selectPrinter(name, addr); showPicker = false }) { Text(name) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPicker = false }) { Text("Close") } }
        )
    }
}
