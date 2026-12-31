package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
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
import com.example.data.local.*
import com.example.data.repository.LedgerEntry
import com.example.data.repository.LedgerKind
import com.example.data.repository.PartyBalanceSummary
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PersianDate

private enum class PartyFilter(val title: String) {
    CUSTOMERS("مشتریان"),
    SUPPLIERS("تأمین‌کنندگان"),
    ALL("همه")
}

@Composable
fun PartiesScreen(
    partyBalances: List<PartyBalanceSummary>,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onSaveParty: (PartyEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(PartyFilter.CUSTOMERS) }
    var showDialog by remember { mutableStateOf(false) }

    val filtered = remember(partyBalances, query, filter) {
        val q = query.trim().lowercase()
        partyBalances.filter { s ->
            val p = s.party
            val matchesFilter = when (filter) {
                PartyFilter.CUSTOMERS -> p.type == PartyType.CUSTOMER || p.type == PartyType.BOTH
                PartyFilter.SUPPLIERS -> p.type == PartyType.SUPPLIER || p.type == PartyType.BOTH
                PartyFilter.ALL -> true
            }
            val matchesQuery = q.isEmpty() || p.name.lowercase().contains(q) ||
                p.shopName.lowercase().contains(q) || p.phone.contains(q) || p.address.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        topBar = {
            SamaTopBar(
                title = "افراد (مشتریان و تأمین‌کنندگان)",
                subtitle = "${PersianDate.toPersianDigits(partyBalances.size.toString())} حساب ثبت‌شده",
                onBack = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showDialog = true },
                containerColor = SamaBurgundy,
                contentColor = SamaGoldBright,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("fab_new_party")
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("افزودن شخص", fontWeight = FontWeight.Bold)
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
                    placeholder = "جستجوی نام، فروشگاه، تلفن یا آدرس..."
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PartyFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.title, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SamaRedContainer,
                                selectedLabelColor = SamaRed
                            )
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Groups,
                    title = "شخصی یافت نشد",
                    subtitle = "مشتریان یا تأمین‌کنندگان خود را اضافه کنید.",
                    actionLabel = "افزودن شخص جدید",
                    onAction = { showDialog = true }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.party.id }) { summary ->
                        val p = summary.party
                        val isSupplierOnly = p.type == PartyType.SUPPLIER
                        val mainBalance = if (isSupplierOnly) summary.supplierPayable else summary.customerReceivable
                        val badgeLabel = if (isSupplierOnly) {
                            if (mainBalance > 0) "بدهکار ما" else "تسویه"
                        } else {
                            if (mainBalance > 0) "بدهکار به ما" else if (mainBalance < 0) "بستانکار" else "تسویه"
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDetail(p.id) },
                            shape = RoundedCornerShape(18.dp),
                            color = SamaWhite,
                            border = BorderStroke(1.dp, SamaOutlineSoft)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(if (isSupplierOnly) SamaLimeContainer else SamaRedContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isSupplierOnly) Icons.Default.LocalShipping else Icons.Default.Storefront,
                                            contentDescription = null,
                                            tint = if (isSupplierOnly) SamaLimeForest else SamaRed
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            p.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SamaInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            listOfNotNull(
                                                p.shopName.takeIf { it.isNotBlank() },
                                                p.phone.takeIf { it.isNotBlank() }
                                            ).joinToString(" • ").ifBlank { p.type.titleFa },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SamaMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        PersianDate.formatToman(kotlin.math.abs(mainBalance)),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (mainBalance > 0) SamaRed else SamaLimeForest
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    StatusPill(
                                        text = badgeLabel,
                                        containerColor = if (mainBalance > 0) SamaRedContainer else SamaLimeContainer,
                                        contentColor = if (mainBalance > 0) SamaRed else SamaLimeForest
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        PartyFormDialog(
            editing = null,
            defaultType = if (filter == PartyFilter.SUPPLIERS) PartyType.SUPPLIER else PartyType.CUSTOMER,
            onDismiss = { showDialog = false },
            onConfirm = {
                onSaveParty(it)
                showDialog = false
            }
        )
    }
}

@Composable
fun PartyDetailScreen(
    summary: PartyBalanceSummary?,
    invoices: List<SalesInvoiceWithItems>,
    purchases: List<PurchaseEntity>,
    payments: List<PaymentEntity>,
    products: List<ProductEntity>,
    onBack: () -> Unit,
    onUpdateParty: (PartyEntity) -> Unit,
    onDeleteParty: (PartyEntity) -> Unit,
    onOpenInvoice: (Long) -> Unit
) {
    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    if (summary == null) {
        Scaffold(topBar = { SamaTopBar(title = "حساب شخص", onBack = onBack) }) { p ->
            Box(Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                Text("شخص مورد نظر یافت نشد.", color = SamaMuted)
            }
        }
        return
    }

    val party = summary.party
    val productMap = remember(products) { products.associateBy { it.id } }

    val ledger = remember(party, invoices, purchases, payments, productMap) {
        val entries = mutableListOf<LedgerEntry>()
        if (party.openingBalance != 0L) {
            entries.add(
                LedgerEntry(
                    id = "opening_${party.id}",
                    date = "ابتدای دوره",
                    epochMillis = 0L,
                    title = "مانده اولیه حساب",
                    subtitle = if (party.type == PartyType.SUPPLIER) "بدهی اولیه به تأمین‌کننده" else "طلب اولیه از مشتری",
                    deltaAmount = party.openingBalance,
                    kind = LedgerKind.OPENING
                )
            )
        }
        invoices.filter { it.invoice.customerId == party.id }.forEach { invW ->
            val inv = invW.invoice
            entries.add(
                LedgerEntry(
                    id = "inv_${inv.id}",
                    date = inv.jalaliDate,
                    epochMillis = inv.epochMillis,
                    title = "فاکتور فروش ${PersianDate.toPersianDigits(inv.invoiceNumber)}",
                    subtitle = "پرداختی پای فاکتور: ${PersianDate.formatToman(inv.amountPaid)}",
                    deltaAmount = inv.invoiceTotal - inv.amountPaid,
                    kind = LedgerKind.SALES_INVOICE
                )
            )
        }
        purchases.filter { it.supplierId == party.id }.forEach { purch ->
            val prodName = productMap[purch.productId]?.name ?: "کالا"
            entries.add(
                LedgerEntry(
                    id = "pur_${purch.id}",
                    date = purch.jalaliDate,
                    epochMillis = purch.epochMillis,
                    title = "خرید ${PersianDate.toPersianDigits(purch.purchaseNumber)} — $prodName",
                    subtitle = "${PersianDate.formatKgWithUnit(purch.quantityKg)} • پرداختی: ${PersianDate.formatToman(purch.amountPaid)}",
                    deltaAmount = purch.totalCost - purch.amountPaid,
                    kind = LedgerKind.PURCHASE
                )
            )
        }
        payments.filter { it.partyId == party.id }.forEach { pay ->
            entries.add(
                LedgerEntry(
                    id = "pay_${pay.id}",
                    date = pay.jalaliDate,
                    epochMillis = pay.epochMillis,
                    title = "${pay.type.titleFa} (${pay.method.titleFa})",
                    subtitle = pay.description.ifBlank { PersianDate.toPersianDigits(pay.referenceNumber) },
                    deltaAmount = -pay.amount,
                    kind = if (pay.type == PaymentType.RECEIVE_FROM_CUSTOMER) LedgerKind.PAYMENT_RECEIVED else LedgerKind.PAYMENT_PAID
                )
            )
        }
        entries.sortedByDescending { it.epochMillis }
    }

    Scaffold(
        topBar = {
            SamaTopBar(
                title = party.name,
                subtitle = party.shopName.ifBlank { party.type.titleFa },
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showEdit = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "ویرایش شخص", tint = SamaInk)
                    }
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف شخص", tint = SamaRed)
                    }
                }
            )
        },
        containerColor = SamaBackground
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SamaWhite,
                    border = BorderStroke(1.dp, SamaOutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            text = party.type.titleFa,
                            containerColor = SamaLimeContainer,
                            contentColor = SamaLimeForest
                        )
                        if (party.phone.isNotBlank()) {
                            Text("تلفن: ${PersianDate.toPersianDigits(party.phone)}", style = MaterialTheme.typography.bodyMedium, color = SamaInk)
                        }
                        if (party.address.isNotBlank()) {
                            Text("آدرس: ${party.address}", style = MaterialTheme.typography.bodyMedium, color = SamaMuted)
                        }
                        if (party.notes.isNotBlank()) {
                            Text("یادداشت: ${party.notes}", style = MaterialTheme.typography.bodySmall, color = SamaMuted)
                        }
                        HorizontalDivider(color = SamaOutlineSoft)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (party.type != PartyType.SUPPLIER) {
                                Column {
                                    Text("مانده طلب از مشتری", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                                    Text(
                                        PersianDate.formatToman(summary.customerReceivable),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (summary.customerReceivable > 0) SamaRed else SamaLimeForest
                                    )
                                }
                            }
                            if (party.type != PartyType.CUSTOMER) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("بدهی ما به تأمین‌کننده", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                                    Text(
                                        PersianDate.formatToman(summary.supplierPayable),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (summary.supplierPayable > 0) SamaRed else SamaLimeForest
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("گردش حساب و تاریخچه تراکنش‌ها", style = MaterialTheme.typography.titleMedium, color = SamaInk)
            }

            if (ledger.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = "تراکنشی ثبت نشده",
                        subtitle = "هنوز فاکتور، خرید یا دریافت/پرداختی برای این شخص ثبت نشده است."
                    )
                }
            } else {
                items(ledger, key = { it.id }) { entry ->
                    val isIncrease = entry.deltaAmount > 0
                    val invoiceId = if (entry.kind == LedgerKind.SALES_INVOICE) entry.id.removePrefix("inv_").toLongOrNull() else null
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (invoiceId != null) Modifier.clickable { onOpenInvoice(invoiceId) } else Modifier),
                        shape = RoundedCornerShape(16.dp),
                        color = SamaWhite,
                        border = BorderStroke(1.dp, SamaOutlineSoft)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleSmall, color = SamaInk)
                                Text(
                                    "${PersianDate.toPersianDigits(entry.date)} • ${entry.subtitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SamaMuted
                                )
                            }
                            Text(
                                (if (isIncrease) "+" else "-") + " " + PersianDate.formatNumber(kotlin.math.abs(entry.deltaAmount)),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isIncrease) SamaRed else SamaLimeForest
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEdit) {
        PartyFormDialog(
            editing = party,
            defaultType = party.type,
            onDismiss = { showEdit = false },
            onConfirm = {
                onUpdateParty(it)
                showEdit = false
            }
        )
    }

    if (showDelete) {
        ConfirmDeleteDialog(
            title = "حذف حساب شخص",
            message = "آیا از حذف «${party.name}» مطمئن هستید؟ (فقط افراد بدون تراکنش قابل حذف هستند)",
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                onDeleteParty(party)
            }
        )
    }
}

@Composable
private fun PartyFormDialog(
    editing: PartyEntity?,
    defaultType: PartyType,
    onDismiss: () -> Unit,
    onConfirm: (PartyEntity) -> Unit
) {
    var name by remember { mutableStateOf(editing?.name ?: "") }
    var shopName by remember { mutableStateOf(editing?.shopName ?: "") }
    var phone by remember { mutableStateOf(editing?.phone ?: "") }
    var address by remember { mutableStateOf(editing?.address ?: "") }
    var type by remember { mutableStateOf(editing?.type ?: defaultType) }
    var openingText by remember { mutableStateOf(editing?.openingBalance?.takeIf { it != 0L }?.toString() ?: "") }
    var notes by remember { mutableStateOf(editing?.notes ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = SamaWhite) {
            LazyColumn(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(if (editing == null) "ثبت شخص جدید" else "ویرایش اطلاعات شخص", style = MaterialTheme.typography.titleLarge, color = SamaInk)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PartyType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t.titleFa, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SamaRedContainer,
                                    selectedLabelColor = SamaRed
                                )
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام و نام خانوادگی (الزامی)") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("نام فروشگاه / رستوران") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("شماره تلفن") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("آدرس") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                }
                item {
                    NumericTextField(value = openingText, onValueChange = { openingText = it }, label = "مانده اولیه حساب", suffix = "تومان")
                }
                item {
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("یادداشت") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Text("انصراف", color = SamaMuted)
                        }
                        Button(
                            onClick = {
                                onConfirm(
                                    PartyEntity(
                                        id = editing?.id ?: 0L,
                                        name = name.trim(),
                                        shopName = shopName.trim(),
                                        phone = phone.trim(),
                                        address = address.trim(),
                                        type = type,
                                        openingBalance = PersianDate.parseLongSmart(openingText),
                                        notes = notes.trim(),
                                        createdAt = editing?.createdAt ?: System.currentTimeMillis()
                                    )
                                )
                            },
                            enabled = name.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = SamaRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ذخیره")
                        }
                    }
                }
            }
        }
    }
}
