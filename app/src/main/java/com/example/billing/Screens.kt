package com.example.billing

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

private val Navy = Color(0xFF142B52)
private val Blue = Color(0xFF2364AA)
private val Cyan = Color(0xFF4BA3C7)
private val Pale = Color(0xFFF2F6FC)
private val Ink = Color(0xFF1D2B3A)
private fun money(v: Double) = "%.2f".format(Locale.US, v)

@Composable
private fun ScreenBackground(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Pale).padding(12.dp), content = content)
}

@Composable
private fun Header(title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Navy)
    ) {
        Column(Modifier.background(Brush.horizontalGradient(listOf(Navy, Blue, Cyan))).padding(18.dp)) {
            Text(title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color.White.copy(alpha = 0.82f), fontSize = 12.sp)
        }
    }
}

@Composable
fun BillingScreen(vm: BillingViewModel) {
    var query by remember { mutableStateOf("") }
    val allItems by vm.items.collectAsState()
    val matches = if (query.isBlank()) emptyList() else allItems.filter { it.name.contains(query, ignoreCase = true) }

    ScreenBackground {
        Header("New Sale", "Search products, add quantities and preview the receipt")
        OutlinedTextField(
            value = query, onValueChange = { query = it }, label = { Text("Search products") },
            singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            leadingIcon = { Icon(Icons.Default.Store, null) }
        )
        if (matches.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().padding(top = 6.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                LazyColumn(Modifier.heightIn(max = 190.dp)) {
                    items(matches, key = { it.id }) { item ->
                        Row(Modifier.fillMaxWidth().clickable { vm.addToCart(item); query = "" }.padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, color = Ink, fontWeight = FontWeight.SemiBold)
                                Text("${money(item.price)} / ${item.unit}", color = Blue, style = MaterialTheme.typography.bodySmall)
                            }
                            Text("+ ADD", color = Blue, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(color = Pale)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("CURRENT BILL", color = Navy, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("${vm.cart.size} items", color = Color.Gray, style = MaterialTheme.typography.labelMedium)
        }
        Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            if (vm.cart.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Your bill is empty\nSearch and add products above", color = Color.Gray, lineHeight = 22.sp)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
                    itemsIndexed(vm.cart) { i, line ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(line.name, color = Ink, fontWeight = FontWeight.SemiBold)
                                    Text("${money(line.price)} / ${line.baseUnit}", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                                }
                                Text(money(line.amount), color = Navy, fontWeight = FontWeight.Bold)
                                IconButton(onClick = { vm.removeLine(i) }) { Icon(Icons.Default.Delete, "Remove", tint = Color(0xFFB94B55)) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = line.qtyText, onValueChange = { vm.setQty(i, it) }, label = { Text("Quantity") },
                                    singleLine = true, modifier = Modifier.width(116.dp), shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                )
                                Spacer(Modifier.width(8.dp))
                                when (line.baseUnit) {
                                    "KG" -> Row {
                                        FilterChip(selected = line.qtyUnit == "g", onClick = { vm.setQtyUnit(i, "g") }, label = { Text("Grams") })
                                        Spacer(Modifier.width(5.dp))
                                        FilterChip(selected = line.qtyUnit == "KG", onClick = { vm.setQtyUnit(i, "KG") }, label = { Text("KG") })
                                    }
                                    "Liter" -> Text("Liter", color = Blue, fontWeight = FontWeight.Medium)
                                    else -> Text("Pieces (PCS)", color = Blue, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        HorizontalDivider(color = Pale)
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("GRAND TOTAL", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("Rs. ${money(vm.total)}", color = Navy, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { vm.prepareCheckoutPreview() }, enabled = vm.cart.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue), shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Default.ReceiptLong, null)
                    Spacer(Modifier.width(7.dp))
                    Text("Preview Bill", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    val draft = vm.previewDraft
    if (draft != null) {
        val receiptBitmap = remember(draft) { Receipt.renderBitmap(draft.bill, draft.lines) }
        AlertDialog(
            onDismissRequest = { vm.dismissPreview() },
            title = { Text("Receipt Preview", color = Navy, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Text("58 mm image preview - Sinhala supported", color = Blue, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().heightIn(max = 460.dp).background(Color.White, RoundedCornerShape(8.dp)).verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                        Image(bitmap = receiptBitmap.asImageBitmap(), contentDescription = "58 mm receipt preview", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                    }
                }
            },
            confirmButton = { Button(onClick = { vm.confirmPreviewAndPrint() }, colors = ButtonDefaults.buttonColors(containerColor = Blue)) { Text("Confirm & Print") } },
            dismissButton = { TextButton(onClick = { vm.dismissPreview() }) { Text("Back to Edit") } }
        )
    }
}

@Composable
fun ItemsScreen(vm: BillingViewModel) {
    val allItems by vm.items.collectAsState()
    var editing by remember { mutableStateOf<Item?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    ScreenBackground {
        Header("Products", "Manage your shop products and selling prices")
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${allItems.size} products", color = Navy, fontWeight = FontWeight.Bold)
            Button(onClick = { editing = null; showDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("Add product")
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(allItems, key = { it.id }) { item ->
                Card(Modifier.fillMaxWidth().clickable { editing = item; showDialog = true }, colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(15.dp)) {
                    Row(Modifier.fillMaxWidth().padding(15.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, color = Ink, fontWeight = FontWeight.SemiBold)
                            Text("Unit: ${item.unit}", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        }
                        Text("Rs. ${money(item.price)}", color = Blue, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    if (showDialog) ItemDialog(item = editing, onDismiss = { showDialog = false }, onSave = { vm.saveItem(it); showDialog = false }, onDelete = { vm.deleteItem(it); showDialog = false })
}

@Composable
private fun ItemDialog(item: Item?, onDismiss: () -> Unit, onSave: (Item) -> Unit, onDelete: (Item) -> Unit) {
    var name by remember { mutableStateOf(item?.name ?: "") }
    var price by remember { mutableStateOf(item?.price?.toString() ?: "") }
    var unit by remember { mutableStateOf(item?.unit ?: "KG") }
    var unitMenu by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Add product" else "Edit product", color = Navy) },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Product name") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(price, { price = it }, label = { Text("Selling price per ${if (unit == "PCS") "piece" else unit}") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Box {
                    TextButton(onClick = { unitMenu = true }) { Text("Unit: ${if (unit == "PCS") "Piece (PCS)" else unit}  (change)") }
                    DropdownMenu(expanded = unitMenu, onDismissRequest = { unitMenu = false }) {
                        listOf("KG", "Liter", "PCS").forEach { choice -> DropdownMenuItem(text = { Text(choice) }, onClick = { unit = choice; unitMenu = false }) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { val p = price.toDoubleOrNull(); if (name.isNotBlank() && p != null && p >= 0) onSave(Item(item?.id ?: 0, name.trim(), p, unit)) }) { Text("Save") } },
        dismissButton = { Row { if (item != null) TextButton(onClick = { onDelete(item) }) { Text("Delete") }; TextButton(onClick = onDismiss) { Text("Cancel") } } }
    )
}

@Composable
fun HistoryScreen(vm: BillingViewModel) {
    val bills by vm.bills.collectAsState()
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    val startOfDay = remember(bills.size) { Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis }
    val today = bills.filter { it.time >= startOfDay }
    ScreenBackground {
        Header("Sales History", "Review completed bills and preview before reprinting")
        Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
            Text("Today: ${today.size} bills     Total: Rs. ${money(today.sumOf { it.total })}", Modifier.padding(16.dp), color = Navy, fontWeight = FontWeight.Bold)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(bills, key = { it.id }) { b ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Bill #${b.id}", color = Navy, fontWeight = FontWeight.Bold)
                            Text(fmt.format(Date(b.time)), color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                            Text("Cashier: ${b.cashierName} (${b.cashierId})", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Rs. ${money(b.total)}", color = Blue, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { vm.prepareReprintPreview(b) }) { Text("Preview / Print") }
                        }
                    }
                }
            }
        }
    }
    val draft = vm.previewDraft
    if (draft != null) {
        val receiptBitmap = remember(draft) { Receipt.renderBitmap(draft.bill, draft.lines) }
        AlertDialog(
            onDismissRequest = { vm.dismissPreview() }, title = { Text("Receipt Preview", color = Navy) },
            text = { Column(Modifier.fillMaxWidth()) {
                Text("58 mm image preview - Sinhala supported", color = Blue)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().heightIn(max = 460.dp).background(Color.White, RoundedCornerShape(8.dp)).verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                    Image(bitmap = receiptBitmap.asImageBitmap(), contentDescription = "58 mm receipt preview", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                }
            } },
            confirmButton = { Button(onClick = { vm.confirmPreviewAndPrint() }, colors = ButtonDefaults.buttonColors(containerColor = Blue)) { Text("Confirm & Print") } },
            dismissButton = { TextButton(onClick = { vm.dismissPreview() }) { Text("Close") } }
        )
    }
}

@Composable
fun SettingsScreen(vm: BillingViewModel) {
    var showPicker by remember { mutableStateOf(false) }
    var shop by remember(vm.shopName) { mutableStateOf(vm.shopName) }
    var address by remember(vm.shopAddress) { mutableStateOf(vm.shopAddress) }
    var phone by remember(vm.shopPhone) { mutableStateOf(vm.shopPhone) }
    var cashier by remember(vm.cashierName) { mutableStateOf(vm.cashierName) }
    var cashierCode by remember(vm.cashierId) { mutableStateOf(vm.cashierId) }

    ScreenBackground {
        Header("Shop Settings", "Set the details printed at the top and bottom of every receipt")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("SHOP DETAILS", color = Blue, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        OutlinedTextField(shop, { shop = it }, label = { Text("Shop / Boutique name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(address, { address = it }, label = { Text("Shop address") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                        OutlinedTextField(phone, { phone = it }, label = { Text("Telephone number") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("CASHIER DETAILS", color = Blue, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        OutlinedTextField(cashier, { cashier = it }, label = { Text("Cashier name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(cashierCode, { cashierCode = it }, label = { Text("Cashier ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item {
                Button(onClick = { vm.updateShopDetails(shop.trim(), address.trim(), phone.trim(), cashier.trim(), cashierCode.trim()) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Blue), shape = RoundedCornerShape(14.dp)) { Text("Save Shop & Cashier Details") }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("58 mm BLUETOOTH POS PRINTER", color = Blue, fontWeight = FontWeight.Bold)
                        Text("Selected: ${vm.printerName ?: "Not selected"}", color = Ink)
                        Button(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Navy)) { Text("Select paired printer") }
                        OutlinedButton(onClick = { vm.testPrint() }, modifier = Modifier.fillMaxWidth()) { Text("Print test receipt") }
                    }
                }
            }
        }
    }
    if (showPicker) {
        val devices = vm.pairedDevices()
        AlertDialog(onDismissRequest = { showPicker = false }, title = { Text("Paired Bluetooth printers") },
            text = { if (devices.isEmpty()) Text("No paired printer found. Pair your 58 mm printer in Android Bluetooth settings first.") else Column { devices.forEach { (name, addr) -> TextButton(onClick = { vm.selectPrinter(name, addr); showPicker = false }) { Text("$name  ($addr)") } } } },
            confirmButton = { TextButton(onClick = { showPicker = false }) { Text("Close") } }
        )
    }
}
