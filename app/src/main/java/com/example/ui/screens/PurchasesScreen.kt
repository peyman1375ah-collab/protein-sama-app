package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PersianDate
import kotlin.math.roundToLong

@Composable
fun PurchasesScreen(
    purchases: List<PurchaseEntity>,
    parties: List<PartyEntity>,
    products: List<ProductEntity>,
    onBack: () -> Unit,
    onSavePurchase: (
        editingId: Long?,
        supplierId: Long,
        productId: Long,
        jalaliDate: String,
        epochMillis: Long,
        quantityKg: Double,
        unitPrice: Long,
        amountPaid: Long,
        paymentMethod: PaymentMethod,
        notes: String
    ) -> Unit,
    onDeletePurchase: (Long) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showDialog by remember { mutableStateOf(false) }
    var editingPurchase by remember { mutableStateOf<PurchaseEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PurchaseEntity?>(null) }

    val suppliers = remember(parties) {
        parties.filter { it.type == PartyType.SUPPLIER || it.type == PartyType.BOTH }
    }
    val partyMap = remember(parties) { parties.associateBy { it.id } }
    val productMap = remember(products) { products.associateBy { it.id } }

    val filtered = remember(purchases, query, partyMap, productMap) {
        val q = query.trim().lowercase()
        purchases.filter { p ->
            val supName = partyMap[p.supplierId]?.name.orEmpty().lowercase()
            val prodName = productMap[p.productId]?.name.orEmpty().lowercase()
            q.isEmpty() || supName.contains(q) || prodName.contains(q) ||
                p.purchaseNumber.lowercase().contains(q)
        }
    }

    val totalCost = remember(filtered) { filtered.sumOf { it.totalCost } }
    val totalPayable = remember(filtered) { filtered.sumOf { it.remainingPayable.coerceAtLeast(0L) } }

    Scaffold(
        topBar = {
            SamaTopBar(
                title = "ثبت خرید",
                subtitle = "خرید کالا از تأمین‌کنندگان و افزایش خودکار انبار",
                onBack = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingPurchase = null
                    showDialog = true
                },
                containerColor = SamaBurgundy,
                contentColor = SamaGoldBright,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("fab_new_purchase")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("ثبت خرید جدید", fontWeight = FontWeight.Bold)
            }
        },
        containerColor = SamaCream
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SamaCreamLight)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "جستجوی تأمین‌کننده، کالا یا شماره خرید..."
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SamaLimeSurface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "جمع خرید: ${PersianDate.formatToman(totalCost)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SamaLimeForest,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "مانده بدهی: ${PersianDate.formatToman(totalPayable)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SamaRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.LocalShipping,
                    title = "خریدی ثبت نشده است",
                    subtitle = "با ثبت خرید، موجودی انبار به‌طور خودکار افزایش می‌یابد.",
                    actionLabel = "ثبت خرید جدید",
                    onAction = { showDialog = true }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { purch ->
                        val sup = partyMap[purch.supplierId]
                        val prod = productMap[purch.productId]
                        val settled = purch.remainingPayable <= 0L

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = SamaWhite,
                            border = BorderStroke(1.dp, SamaOutlineSoft)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                PersianDate.toPersianDigits(purch.purchaseNumber),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = SamaLimeForest,
                                                fontWeight = FontWeight.Bold
                                            )
                                            StatusPill(
                                                text = if (settled) "تسویه شده" else "بدهکار به تأمین‌کننده",
                                                containerColor = if (settled) SamaLimeContainer else SamaRedContainer,
                                                contentColor = if (settled) SamaLimeForest else SamaRed
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            prod?.name ?: "کالا",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = SamaInk
                                        )
                                        Text(
                                            "${sup?.name ?: "تأمین‌کننده"} • ${PersianDate.toPersianDigits(purch.jalaliDate)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SamaMuted
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingPurchase = purch
                                            showDialog = true
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "ویرایش خرید", tint = SamaMuted)
                                        }
                                        IconButton(onClick = { deleteTarget = purch }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف خرید", tint = SamaRed)
                                        }
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = SamaOutlineSoft)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("مقدار خرید", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                                        Text(PersianDate.formatKgWithUnit(purch.quantityKg), style = MaterialTheme.typography.titleSmall, color = SamaInk)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("مبلغ کل", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                                        Text(PersianDate.formatToman(purch.totalCost), style = MaterialTheme.typography.titleSmall, color = SamaInk)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("مانده بدهی", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                                        Text(
                                            PersianDate.formatToman(purch.remainingPayable.coerceAtLeast(0L)),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (settled) SamaLimeForest else SamaRed,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        PurchaseFormDialog(
            editing = editingPurchase,
            suppliers = suppliers,
            products = products,
            onDismiss = { showDialog = false },
            onConfirm = { supId, prodId, date, millis, qty, price, paid, method, notes ->
                onSavePurchase(editingPurchase?.id, supId, prodId, date, millis, qty, price, paid, method, notes)
                showDialog = false
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف سند خرید",
            message = "آیا از حذف سند خرید ${PersianDate.toPersianDigits(target.purchaseNumber)} مطمئن هستید؟ موجودی انبار و مانده تأمین‌کننده اصلاح می‌شود.",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                onDeletePurchase(target.id)
                deleteTarget = null
            }
        )
    }
}

@Composable
private fun PurchaseFormDialog(
    editing: PurchaseEntity?,
    suppliers: List<PartyEntity>,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, String, Long, Double, Long, Long, PaymentMethod, String) -> Unit
) {
    var selectedSupplier by remember {
        mutableStateOf(editing?.let { e -> suppliers.find { it.id == e.supplierId } } ?: suppliers.firstOrNull())
    }
    var selectedProduct by remember {
        mutableStateOf(editing?.let { e -> products.find { it.id == e.productId } } ?: products.firstOrNull())
    }
    var jalaliDate by remember { mutableStateOf(editing?.jalaliDate ?: PersianDate.todayString()) }
    var epochMillis by remember { mutableLongStateOf(editing?.epochMillis ?: System.currentTimeMillis()) }
    var qtyText by remember { mutableStateOf(editing?.quantityKg?.toString() ?: "") }
    var priceText by remember { mutableStateOf(editing?.unitPrice?.toString() ?: selectedProduct?.purchasePrice?.toString().orEmpty()) }
    var paidText by remember { mutableStateOf(editing?.amountPaid?.toString() ?: "") }
    var paymentMethod by remember { mutableStateOf(editing?.paymentMethod ?: PaymentMethod.BANK_TRANSFER) }
    var notes by remember { mutableStateOf(editing?.notes ?: "") }
    var supExpanded by remember { mutableStateOf(false) }
    var prodExpanded by remember { mutableStateOf(false) }

    val qty = PersianDate.parseDoubleSmart(qtyText)
    val price = PersianDate.parseLongSmart(priceText)
    val totalCost = (qty * price).roundToLong()
    val paid = PersianDate.parseLongSmart(paidText)
    val remaining = totalCost - paid

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = SamaWhite) {
            LazyColumn(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(if (editing == null) "ثبت خرید از تأمین‌کننده" else "ویرایش سند خرید", style = MaterialTheme.typography.titleLarge, color = SamaInk)
                }
                item {
                    Box {
                        OutlinedTextField(
                            value = selectedSupplier?.name ?: "انتخاب تأمین‌کننده",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("تأمین‌کننده") },
                            trailingIcon = {
                                IconButton(onClick = { supExpanded = true }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "انتخاب")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().clickable { supExpanded = true }
                        )
                        DropdownMenu(expanded = supExpanded, onDismissRequest = { supExpanded = false }) {
                            suppliers.forEach { sup ->
                                DropdownMenuItem(
                                    text = { Text(sup.name) },
                                    onClick = {
                                        selectedSupplier = sup
                                        supExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                item {
                    Box {
                        OutlinedTextField(
                            value = selectedProduct?.name ?: "انتخاب کالا",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("کالا") },
                            trailingIcon = {
                                IconButton(onClick = { prodExpanded = true }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "انتخاب")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().clickable { prodExpanded = true }
                        )
                        DropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                            products.forEach { prod ->
                                DropdownMenuItem(
                                    text = { Text(prod.name) },
                                    onClick = {
                                        selectedProduct = prod
                                        priceText = prod.purchasePrice.toString()
                                        prodExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                item {
                    JalaliDateSelectorRow(jalaliDate = jalaliDate, onDateSelected = { d, m -> jalaliDate = d; epochMillis = m })
                }
                item {
                    NumericTextField(value = qtyText, onValueChange = { qtyText = it }, label = "مقدار خرید", suffix = "کیلوگرم", isDecimal = true)
                }
                item {
                    NumericTextField(value = priceText, onValueChange = { priceText = it }, label = "قیمت خرید هر کیلو", suffix = "تومان")
                }
                item {
                    NumericTextField(value = paidText, onValueChange = { paidText = it }, label = "مبلغ پرداخت‌شده", suffix = "تومان")
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            AssistChip(onClick = { paidText = totalCost.toString() }, label = { Text("نقدی کامل") })
                        }
                        item {
                            AssistChip(onClick = { paidText = (totalCost / 2).toString() }, label = { Text("پرداخت نصف") })
                        }
                        item {
                            AssistChip(onClick = { paidText = "0" }, label = { Text("نسیه (بدهی)") })
                        }
                    }
                }
                if (paid > 0L) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(PaymentMethod.entries) { m ->
                                FilterChip(
                                    selected = paymentMethod == m,
                                    onClick = { paymentMethod = m },
                                    label = { Text(m.titleFa, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SamaLimeSurface)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("کل هزینه", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                            Text(PersianDate.formatToman(totalCost), style = MaterialTheme.typography.titleSmall, color = SamaInk, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("مانده بدهی", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                            Text(PersianDate.formatToman(remaining), style = MaterialTheme.typography.titleSmall, color = if (remaining <= 0) SamaLimeForest else SamaRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("توضیحات (اختیاری)") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Text("انصراف", color = SamaMuted)
                        }
                        Button(
                            onClick = {
                                val s = selectedSupplier ?: return@Button
                                val p = selectedProduct ?: return@Button
                                onConfirm(s.id, p.id, jalaliDate, epochMillis, qty, price, paid, paymentMethod, notes)
                            },
                            enabled = selectedSupplier != null && selectedProduct != null && qty > 0.0 && price > 0L,
                            colors = ButtonDefaults.buttonColors(containerColor = SamaLimeForest),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ثبت خرید")
                        }
                    }
                }
            }
        }
    }
}
