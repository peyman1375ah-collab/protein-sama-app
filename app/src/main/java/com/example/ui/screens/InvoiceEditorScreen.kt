package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.BusinessSettingsEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PartyType
import com.example.data.local.PaymentMethod
import com.example.data.local.SalesInvoiceWithItems
import com.example.data.repository.DraftInvoiceItem
import com.example.data.repository.InventoryRow
import com.example.data.repository.PartyBalanceSummary
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PersianDate
import kotlin.math.roundToLong

@Composable
fun InvoiceEditorScreen(
    editingInvoice: SalesInvoiceWithItems?,
    settings: BusinessSettingsEntity,
    partyBalances: List<PartyBalanceSummary>,
    inventoryRows: List<InventoryRow>,
    isSaving: Boolean,
    loadPreviousBalance: suspend (Long, Long?) -> Long,
    onBack: () -> Unit,
    onSave: (
        customerId: Long,
        jalaliDate: String,
        epochMillis: Long,
        items: List<DraftInvoiceItem>,
        discount: Long,
        extraCost: Long,
        amountPaid: Long,
        paymentMethod: PaymentMethod,
        notes: String
    ) -> Unit
) {
    val customers = remember(partyBalances) {
        partyBalances.filter { it.party.type == PartyType.CUSTOMER || it.party.type == PartyType.BOTH }
    }

    var selectedCustomer by remember {
        mutableStateOf<PartyEntity?>(
            editingInvoice?.let { inv -> customers.find { it.party.id == inv.invoice.customerId }?.party }
        )
    }
    var jalaliDate by remember {
        mutableStateOf(editingInvoice?.invoice?.jalaliDate ?: PersianDate.todayString())
    }
    var epochMillis by remember {
        mutableLongStateOf(editingInvoice?.invoice?.epochMillis ?: System.currentTimeMillis())
    }
    var items by remember {
        mutableStateOf(
            editingInvoice?.items?.map {
                DraftInvoiceItem(it.productId, it.productNameSnapshot, it.quantityKg, it.unitPrice)
            } ?: emptyList()
        )
    }
    var discountText by remember {
        mutableStateOf(editingInvoice?.invoice?.discount?.takeIf { it > 0 }?.toString() ?: "")
    }
    var extraCostText by remember {
        mutableStateOf(editingInvoice?.invoice?.extraCost?.takeIf { it > 0 }?.toString() ?: "")
    }
    var amountPaidText by remember {
        mutableStateOf(editingInvoice?.invoice?.amountPaid?.takeIf { it > 0 }?.toString() ?: "")
    }
    var paymentMethod by remember {
        mutableStateOf(editingInvoice?.invoice?.paymentMethod ?: PaymentMethod.CASH)
    }
    var notes by remember { mutableStateOf(editingInvoice?.invoice?.notes ?: "") }
    var previousBalance by remember { mutableLongStateOf(editingInvoice?.invoice?.previousBalance ?: 0L) }

    var showCustomerPicker by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }
    var editingItemIndex by remember { mutableStateOf<Int?>(null) }
    var showNegativeStockConfirm by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedCustomer?.id) {
        val custId = selectedCustomer?.id
        if (custId != null) {
            previousBalance = loadPreviousBalance(custId, editingInvoice?.invoice?.id)
        } else {
            previousBalance = 0L
        }
    }

    val subtotal = remember(items) { items.sumOf { it.lineTotal } }
    val discount = remember(discountText) { PersianDate.parseLongSmart(discountText) }
    val safeDiscount = discount.coerceIn(0L, subtotal)
    val extraCost = remember(extraCostText) { PersianDate.parseLongSmart(extraCostText).coerceAtLeast(0L) }
    val invoiceTotal = subtotal - safeDiscount + extraCost
    val finalPayable = invoiceTotal + previousBalance
    val amountPaid = remember(amountPaidText) { PersianDate.parseLongSmart(amountPaidText) }
    val remainingDebt = finalPayable - amountPaid

    // Check if any selected item drives stock negative — requires explicit user confirmation before saving!
    val negativeWarnings = remember(items, inventoryRows, editingInvoice) {
        items.groupBy { it.productId }.mapNotNull { (pid, draftList) ->
            val row = inventoryRows.find { it.product.id == pid } ?: return@mapNotNull null
            val existingSoldInThisInvoice = editingInvoice?.items
                ?.filter { it.productId == pid }?.sumOf { it.quantityKg } ?: 0.0
            val newQty = draftList.sumOf { it.safeQuantityKg }
            val projected = ((row.currentStockKg + existingSoldInThisInvoice - newQty) * 100.0).roundToLong() / 100.0
            if (projected < -0.0001) {
                "${row.product.name}: ${PersianDate.formatKg(projected)} کیلوگرم"
            } else null
        }
    }

    val invoiceNumberPreview = editingInvoice?.invoice?.invoiceNumber
        ?: "${settings.invoicePrefix}-${settings.nextInvoiceSeq}"

    val triggerSave = {
        val cust = selectedCustomer
        if (cust != null && items.isNotEmpty()) {
            onSave(
                cust.id, jalaliDate, epochMillis,
                items, safeDiscount, extraCost, amountPaid, paymentMethod, notes
            )
        }
    }

    Scaffold(
        topBar = {
            SamaTopBar(
                title = if (editingInvoice == null) "صدور فاکتور فروش جدید" else "ویرایش فاکتور فروش",
                subtitle = "شماره فاکتور: ${PersianDate.toPersianDigits(invoiceNumberPreview)}",
                onBack = onBack
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)) {
                HorizontalDivider(thickness = 1.2.dp, color = SamaGoldBorder)
                Surface(
                    color = SamaCreamLight,
                    shadowElevation = 6.dp
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("مانده نهایی فاکتور", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                                Text(
                                    PersianDate.formatToman(remainingDebt),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (remainingDebt <= 0L) SamaSuccessGreen else SamaRedAccent
                                )
                            }
                            Button(
                                onClick = {
                                    val cust = selectedCustomer
                                    when {
                                        cust == null -> validationError = "لطفاً مشتری را انتخاب کنید."
                                        items.isEmpty() -> validationError = "حداقل یک کالا به فاکتور اضافه کنید."
                                        negativeWarnings.isNotEmpty() -> {
                                            validationError = null
                                            showNegativeStockConfirm = true
                                        }
                                        else -> {
                                            validationError = null
                                            triggerSave()
                                        }
                                    }
                                },
                                enabled = !isSaving,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SamaBurgundy,
                                    contentColor = SamaGoldBright
                                ),
                                border = BorderStroke(1.dp, SamaGold),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                modifier = Modifier.testTag("save_invoice_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSaving) "در حال ذخیره..." else "ذخیره فاکتور", fontWeight = FontWeight.Bold)
                            }
                        }
                        validationError?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(it, style = MaterialTheme.typography.labelSmall, color = SamaRedAccent)
                        }
                    }
                }
            }
        },
        containerColor = SamaBackground
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Customer Selector
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCustomerPicker = true }
                        .testTag("select_customer_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = SamaWhite,
                    border = BorderStroke(1.dp, if (selectedCustomer == null) SamaRed.copy(alpha = 0.45f) else SamaOutline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SamaRedContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = SamaRed)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    selectedCustomer?.name ?: "انتخاب مشتری (الزامی)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selectedCustomer == null) SamaRed else SamaInk
                                )
                                if (selectedCustomer != null) {
                                    Text(
                                        listOfNotNull(
                                            selectedCustomer!!.shopName.takeIf { it.isNotBlank() },
                                            selectedCustomer!!.phone.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ").ifBlank { "بدون جزئیات بیشتر" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SamaMuted
                                    )
                                } else {
                                    Text(
                                        "برای انتخاب از لیست مشتریان ضربه بزنید",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SamaMuted
                                    )
                                }
                            }
                        }
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = SamaMuted)
                    }
                }
            }

            // Previous Balance Pill when customer selected
            if (selectedCustomer != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (previousBalance > 0) SamaRedContainer else SamaLimeContainer)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "مانده حساب قبلی مشتری",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (previousBalance > 0) SamaOnRedContainer else SamaOnLimeContainer
                        )
                        Text(
                            PersianDate.formatToman(previousBalance),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (previousBalance > 0) SamaRed else SamaLimeForest
                        )
                    }
                }
            }

            // Date Selector
            item {
                JalaliDateSelectorRow(
                    jalaliDate = jalaliDate,
                    onDateSelected = { d, m ->
                        jalaliDate = d
                        epochMillis = m
                    }
                )
            }

            // Line Items Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "اقلام فاکتور (${PersianDate.toPersianDigits(items.size.toString())})",
                        style = MaterialTheme.typography.titleMedium,
                        color = SamaInk
                    )
                    FilledTonalButton(
                        onClick = {
                            editingItemIndex = null
                            showProductPicker = true
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = SamaLimeContainer,
                            contentColor = SamaLimeForest
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_invoice_item_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("افزودن کالا", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Negative stock non-blocking warning
            if (negativeWarnings.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SamaAmberSoft,
                        border = BorderStroke(1.dp, SamaAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = SamaAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    "هشدار موجودی منفی موقت (مانع ثبت نیست)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SamaInk,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "موجودی پس از ثبت: ${negativeWarnings.joinToString("، ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SamaInk
                                )
                            }
                        }
                    }
                }
            }

            if (items.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingItemIndex = null
                                showProductPicker = true
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = SamaWhite,
                        border = BorderStroke(1.dp, SamaOutlineSoft)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = null, tint = SamaMuted, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.height(6.dp))
                            Text("هنوز کالایی اضافه نشده است", style = MaterialTheme.typography.bodyMedium, color = SamaMuted)
                        }
                    }
                }
            } else {
                itemsIndexed(items) { index, item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SamaWhite,
                        border = BorderStroke(1.dp, SamaOutlineSoft)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${PersianDate.toPersianDigits((index + 1).toString())}. ${item.productName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SamaInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "${PersianDate.formatKg(item.quantityKg)} کیلو × ${PersianDate.formatNumber(item.unitPrice)} تومان",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SamaMuted
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    PersianDate.formatToman(item.lineTotal),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SamaLimeForest,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row {
                                IconButton(onClick = {
                                    editingItemIndex = index
                                    showProductPicker = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "ویرایش ردیف", tint = SamaMuted)
                                }
                                IconButton(onClick = {
                                    items = items.toMutableList().apply { removeAt(index) }
                                }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "حذف ردیف", tint = SamaRed)
                                }
                            }
                        }
                    }
                }
            }

            // Discount & Payment Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = SamaWhite,
                    border = BorderStroke(1.dp, SamaOutlineSoft)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("محاسبات مالی و تسویه", style = MaterialTheme.typography.titleMedium, color = SamaInk)

                        NumericTextField(
                            value = discountText,
                            onValueChange = { discountText = it },
                            label = "تخفیف فاکتور",
                            suffix = "تومان",
                            supportingText = if (safeDiscount > 0) PersianDate.formatToman(safeDiscount) else null
                        )

                        NumericTextField(
                            value = extraCostText,
                            onValueChange = { extraCostText = it },
                            label = "هزینه اضافی (حمل، بسته‌بندی و ...)",
                            suffix = "تومان",
                            supportingText = if (extraCost > 0) PersianDate.formatToman(extraCost) else null
                        )

                        NumericTextField(
                            value = amountPaidText,
                            onValueChange = { amountPaidText = it },
                            label = "مبلغ پرداخت‌شده پای فاکتور",
                            suffix = "تومان",
                            supportingText = if (amountPaid > 0) PersianDate.formatToman(amountPaid) else null
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                AssistChip(
                                    onClick = { amountPaidText = invoiceTotal.coerceAtLeast(0L).toString() },
                                    label = { Text("فروش نقدی (تسویه فاکتور)") }
                                )
                            }
                            item {
                                AssistChip(
                                    onClick = { amountPaidText = finalPayable.coerceAtLeast(0L).toString() },
                                    label = { Text("تسویه کل بدهی") }
                                )
                            }
                            item {
                                AssistChip(
                                    onClick = { amountPaidText = "0" },
                                    label = { Text("فروش نسیه (صفر)") }
                                )
                            }
                        }

                        if (amountPaid > 0L) {
                            Text("روش دریافت وجه:", style = MaterialTheme.typography.labelMedium, color = SamaMuted)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(PaymentMethod.entries) { m ->
                                    FilterChip(
                                        selected = paymentMethod == m,
                                        onClick = { paymentMethod = m },
                                        label = { Text(m.titleFa, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SamaLimeContainer,
                                            selectedLabelColor = SamaLimeForest
                                        )
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = SamaOutlineSoft)

                        SummaryLine("جمع اقلام", PersianDate.formatToman(subtotal))
                        if (safeDiscount > 0) {
                            SummaryLine("تخفیف", "- ${PersianDate.formatToman(safeDiscount)}", SamaRed)
                        }
                        if (extraCost > 0) {
                            SummaryLine("هزینه اضافی", "+ ${PersianDate.formatToman(extraCost)}", SamaInk)
                        }
                        SummaryLine("مبلغ خالص فاکتور", PersianDate.formatToman(invoiceTotal), SamaInk, bold = true)
                        SummaryLine("مانده حساب قبلی", PersianDate.formatToman(previousBalance), if (previousBalance > 0) SamaRed else SamaMuted)
                        SummaryLine("مبلغ کل قابل پرداخت", PersianDate.formatToman(finalPayable), SamaLimeForest, bold = true)
                        SummaryLine("پرداخت شده", PersianDate.formatToman(amountPaid), SamaLimeForest)
                        HorizontalDivider(color = SamaOutlineSoft)
                        SummaryLine(
                            label = if (remainingDebt <= 0L) "تسویه / بستانکاری" else "مانده بدهی جدید",
                            value = PersianDate.formatToman(kotlin.math.abs(remainingDebt)),
                            valueColor = if (remainingDebt <= 0L) SamaLimeForest else SamaRed,
                            bold = true
                        )
                    }
                }
            }

            // Notes
            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("توضیحات فاکتور (اختیاری)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SamaRed,
                        unfocusedBorderColor = SamaOutline,
                        focusedContainerColor = SamaWhite,
                        unfocusedContainerColor = SamaWhite
                    )
                )
            }
        }
    }

    if (showNegativeStockConfirm) {
        AlertDialog(
            onDismissRequest = { showNegativeStockConfirm = false },
            icon = { Icon(Icons.Default.WarningAmber, contentDescription = null, tint = SamaAmber) },
            title = { Text("هشدار موجودی منفی انبار", style = MaterialTheme.typography.titleMedium, color = SamaInk) },
            text = {
                Text(
                    "ثبت این فاکتور باعث منفی شدن موجودی اقلام زیر می‌شود:\n\n" +
                        negativeWarnings.joinToString("\n") +
                        "\n\nآیا ثبت فاکتور با موجودی منفی موقت را تأیید می‌کنید؟",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SamaInk
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNegativeStockConfirm = false
                        triggerSave()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamaRed),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("تأیید و ثبت")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNegativeStockConfirm = false }) {
                    Text("انصراف و اصلاح", color = SamaMuted)
                }
            },
            containerColor = SamaWhite,
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showCustomerPicker) {
        CustomerPickerDialog(
            customers = customers,
            onDismiss = { showCustomerPicker = false },
            onSelect = {
                selectedCustomer = it
                showCustomerPicker = false
            }
        )
    }

    if (showProductPicker) {
        InvoiceItemDialog(
            inventoryRows = inventoryRows,
            existingItem = editingItemIndex?.let { items.getOrNull(it) },
            onDismiss = { showProductPicker = false },
            onConfirm = { newItem ->
                val idx = editingItemIndex
                items = if (idx != null && idx in items.indices) {
                    items.toMutableList().apply { set(idx, newItem) }
                } else {
                    items + newItem
                }
                showProductPicker = false
            }
        )
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = SamaInk,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (bold) SamaInk else SamaMuted,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@Composable
fun CustomerPickerDialog(
    customers: List<PartyBalanceSummary>,
    onDismiss: () -> Unit,
    onSelect: (PartyEntity) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(customers, search) {
        val q = search.trim().lowercase()
        customers.filter {
            q.isEmpty() || it.party.name.lowercase().contains(q) ||
                it.party.shopName.lowercase().contains(q) ||
                it.party.phone.contains(q)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SamaWhite,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("انتخاب مشتری", style = MaterialTheme.typography.titleLarge, color = SamaInk)
                Spacer(Modifier.height(10.dp))
                SearchField(query = search, onQueryChange = { search = it }, placeholder = "نام مشتری یا فروشگاه...")
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.party.id }) { summary ->
                        val p = summary.party
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(p) },
                            shape = RoundedCornerShape(14.dp),
                            color = SamaBackground,
                            border = BorderStroke(1.dp, SamaOutlineSoft)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall, color = SamaInk)
                                    if (p.shopName.isNotBlank()) {
                                        Text(p.shopName, style = MaterialTheme.typography.bodySmall, color = SamaMuted)
                                    }
                                }
                                StatusPill(
                                    text = "مانده: ${PersianDate.formatNumber(summary.customerReceivable)}",
                                    containerColor = if (summary.customerReceivable > 0) SamaRedContainer else SamaLimeContainer,
                                    contentColor = if (summary.customerReceivable > 0) SamaRed else SamaLimeForest
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceItemDialog(
    inventoryRows: List<InventoryRow>,
    existingItem: DraftInvoiceItem?,
    onDismiss: () -> Unit,
    onConfirm: (DraftInvoiceItem) -> Unit
) {
    var selectedRow by remember {
        mutableStateOf(
            existingItem?.let { ex -> inventoryRows.find { it.product.id == ex.productId } }
                ?: inventoryRows.firstOrNull()
        )
    }
    var qtyText by remember { mutableStateOf(existingItem?.let { PersianDate.toEnglishDigits(it.quantityKg.toString()) } ?: "") }
    var priceText by remember {
        mutableStateOf(
            existingItem?.unitPrice?.toString()
                ?: selectedRow?.product?.salePrice?.toString().orEmpty()
        )
    }
    var dropdownExpanded by remember { mutableStateOf(false) }

    val qty = PersianDate.parseDoubleSmart(qtyText)
    val price = PersianDate.parseLongSmart(priceText)
    val lineTotal = (qty * price).roundToLong()

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = SamaWhite) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (existingItem == null) "افزودن کالا به فاکتور" else "ویرایش ردیف کالا",
                    style = MaterialTheme.typography.titleLarge,
                    color = SamaInk
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedRow?.product?.name ?: "انتخاب کالا",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("محصول") },
                        trailingIcon = {
                            IconButton(onClick = { dropdownExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "انتخاب")
                            }
                        },
                        supportingText = selectedRow?.let {
                            {
                                Text(
                                    "موجودی فعلی: ${PersianDate.formatKgWithUnit(it.currentStockKg)}",
                                    color = if (it.isNegative) SamaRed else SamaLimeForest
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { dropdownExpanded = true }
                    )
                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.75f)
                    ) {
                        inventoryRows.forEach { row ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(row.product.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "موجودی: ${PersianDate.formatKg(row.currentStockKg)} کیلو • قیمت: ${PersianDate.formatNumber(row.product.salePrice)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (row.isNegative) SamaRed else SamaMuted
                                        )
                                    }
                                },
                                onClick = {
                                    selectedRow = row
                                    priceText = row.product.salePrice.toString()
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                NumericTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = "وزن / مقدار",
                    suffix = "کیلوگرم",
                    isDecimal = true
                )

                NumericTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = "قیمت هر کیلوگرم",
                    suffix = "تومان"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SamaLimeSurface)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("مبلغ ردیف:", style = MaterialTheme.typography.labelLarge, color = SamaLimeForest)
                    Text(
                        PersianDate.formatToman(lineTotal),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SamaLimeForest
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Text("انصراف", color = SamaMuted)
                    }
                    Button(
                        onClick = {
                            val prod = selectedRow?.product ?: return@Button
                            if (qty > 0.0 && price > 0L) {
                                onConfirm(DraftInvoiceItem(prod.id, prod.name, qty, price))
                            }
                        },
                        enabled = selectedRow != null && qty > 0.0 && price > 0L,
                        colors = ButtonDefaults.buttonColors(containerColor = SamaRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("تأیید")
                    }
                }
            }
        }
    }
}
