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
            label = { Text("Badu search karanna") },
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
                    ) { Text(item.name); Text(money(item.price)) }
                    HorizontalDivider()
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Bill eka", style = MaterialTheme.typography.titleMedium)
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(vm.cart) { i, line ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(line.name)
                        Text("@ ${money(line.price)}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = line.qtyText, onValueChange = { vm.setQty(i, it) },
                        singleLine = true, modifier = Modifier.width(80.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    Text(money(line.qty * line.price), Modifier.width(80.dp).padding(start = 8.dp))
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
                ) { Text(item.name); Text(money(item.price)) }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Badu ekathu karanna" else "Badu wenas karanna") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Nama") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    price, { price = it }, label = { Text("Price") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = price.toDoubleOrNull()
                if (name.isNotBlank() && p != null) onSave(Item(item?.id ?: 0, name.trim(), p))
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
            "Ada: bills ${today.size}  |  total ${money(today.sumOf { it.total })}",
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
            label = { Text("Kade nama (bill eke uda)") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Text("Printer: ${vm.printerName ?: "select karala na"}")
        Button(onClick = { showPicker = true }) { Text("Printer select karanna") }
        OutlinedButton(onClick = { vm.testPrint() }) { Text("Test print") }
    }

    if (showPicker) {
        val devices = vm.pairedDevices()
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Paired printers") },
            text = {
                if (devices.isEmpty()) {
                    Text("Paired printer ekak na. Phone eke Bluetooth settings wala printer eka pair karanna.")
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
