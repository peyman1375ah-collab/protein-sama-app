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
import com.example.data.repository.PartyBalanceSummary
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PersianDate

@Composable
fun PaymentsScreen(
    payments: List<PaymentEntity>,
    partyBalances: List<PartyBalanceSummary>,
    onBack: () -> Unit,
    onSavePayment: (
        partyId: Long,
        type: PaymentType,
        method: PaymentMethod,
        amount: Long,
        jalaliDate: String,
        epochMillis: Long,
        description: String
    ) -> Unit,
    onDeletePayment: (Long) -> Unit
) {
    var activeTab by remember { mutableStateOf(PaymentType.RECEIVE_FROM_CUSTOMER) }
    var searchQuery by remember { mutableStateOf("") }
    var showDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<PaymentEntity?>(null) }

    val partyMap = remember(partyBalances) { partyBalances.associateBy { it.party.id } }
    val filtered = remember(payments, activeTab, searchQuery, partyMap) {
        val q = searchQuery.trim().lowercase()
        payments.filter { p ->
            val name = partyMap[p.partyId]?.party?.name.orEmpty().lowercase()
            p.type == activeTab && (q.isEmpty() ||
                name.contains(q) ||
                p.referenceNumber.lowercase().contains(q) ||
                p.description.lowercase().contains(q))
        }
    }
    val totalInTab = remember(filtered) { filtered.sumOf { it.amount } }
    val isReceive = activeTab == PaymentType.RECEIVE_FROM_CUSTOMER

    Scaffold(
        topBar = {
            SamaTopBar(
                title = "دریافت و پرداخت",
                subtitle = "ثبت دریافت از مشتری و پرداخت به تأمین‌کننده",
                onBack = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showDialog = true },
                containerColor = if (isReceive) SamaBurgundy else SamaGoldDark,
                contentColor = SamaGoldBright,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("fab_new_payment")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isReceive) "ثبت دریافت" else "ثبت پرداخت", fontWeight = FontWeight.Bold)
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SamaCreamAlt)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentType.entries.forEach { t ->
                        val selected = activeTab == t
                        val bg = if (selected) SamaBurgundy else androidx.compose.ui.graphics.Color.Transparent
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .clickable { activeTab = t }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                t.titleFa,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) SamaGoldBright else SamaMuted
                            )
                        }
                    }
                }
                SearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "جستجوی نام شخص، شماره سند یا توضیحات..."
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isReceive) SamaLimeSurface else SamaRedContainer)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        if (isReceive) "مجموع دریافتی‌ها" else "مجموع پرداختی‌ها",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isReceive) SamaLimeForest else SamaRed
                    )
                    Text(
                        PersianDate.formatToman(totalInTab),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isReceive) SamaLimeForest else SamaRed
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "سندی در این بخش ثبت نشده",
                    subtitle = "برای ثبت ${activeTab.titleFa} روی دکمه پایین ضربه بزنید.",
                    actionLabel = if (isReceive) "ثبت دریافت از مشتری" else "ثبت پرداخت به تأمین‌کننده",
                    onAction = { showDialog = true }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { pay ->
                        val party = partyMap[pay.partyId]?.party
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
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
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isReceive) SamaLimeContainer else SamaRedContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isReceive) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                            contentDescription = null,
                                            tint = if (isReceive) SamaLimeForest else SamaRed
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            party?.name ?: "شخص",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SamaInk
                                        )
                                        Text(
                                            "${PersianDate.toPersianDigits(pay.referenceNumber)} • ${pay.method.titleFa} • ${PersianDate.toPersianDigits(pay.jalaliDate)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SamaMuted
                                        )
                                        if (pay.description.isNotBlank()) {
                                            Text(
                                                pay.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SamaMuted
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        PersianDate.formatToman(pay.amount),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isReceive) SamaLimeForest else SamaRed
                                    )
                                    IconButton(onClick = { deleteTarget = pay }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف سند", tint = SamaMuted)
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
        val eligibleParties = remember(partyBalances, activeTab) {
            partyBalances.filter {
                if (activeTab == PaymentType.RECEIVE_FROM_CUSTOMER) {
                    it.party.type == PartyType.CUSTOMER || it.party.type == PartyType.BOTH
                } else {
                    it.party.type == PartyType.SUPPLIER || it.party.type == PartyType.BOTH
                }
            }
        }
        PaymentFormDialog(
            type = activeTab,
            parties = eligibleParties,
            onDismiss = { showDialog = false },
            onConfirm = { pId, method, amount, date, millis, desc ->
                onSavePayment(pId, activeTab, method, amount, date, millis, desc)
                showDialog = false
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف سند ${target.type.titleFa}",
            message = "آیا از حذف سند ${PersianDate.toPersianDigits(target.referenceNumber)} به مبلغ ${PersianDate.formatToman(target.amount)} مطمئن هستید؟",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                onDeletePayment(target.id)
                deleteTarget = null
            }
        )
    }
}

@Composable
private fun PaymentFormDialog(
    type: PaymentType,
    parties: List<PartyBalanceSummary>,
    onDismiss: () -> Unit,
    onConfirm: (Long, PaymentMethod, Long, String, Long, String) -> Unit
) {
    val isReceive = type == PaymentType.RECEIVE_FROM_CUSTOMER
    var selectedSummary by remember { mutableStateOf(parties.firstOrNull()) }
    var method by remember { mutableStateOf(PaymentMethod.CARD_TO_CARD) }
    var amountText by remember { mutableStateOf("") }
    var jalaliDate by remember { mutableStateOf(PersianDate.todayString()) }
    var epochMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var description by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    val amount = PersianDate.parseLongSmart(amountText)
    val currentBalance = selectedSummary?.let {
        if (isReceive) it.customerReceivable else it.supplierPayable
    } ?: 0L

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = SamaWhite) {
            LazyColumn(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(type.titleFa, style = MaterialTheme.typography.titleLarge, color = SamaInk)
                }
                item {
                    Box {
                        OutlinedTextField(
                            value = selectedSummary?.party?.name ?: "انتخاب شخص",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(if (isReceive) "مشتری" else "تأمین‌کننده") },
                            trailingIcon = {
                                IconButton(onClick = { expanded = true }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "انتخاب")
                                }
                            },
                            supportingText = {
                                Text(
                                    "مانده حساب فعلی: ${PersianDate.formatToman(currentBalance)}",
                                    color = if (currentBalance > 0) SamaRed else SamaLimeForest
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().clickable { expanded = true }
                        )
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            parties.forEach { s ->
                                val bal = if (isReceive) s.customerReceivable else s.supplierPayable
                                DropdownMenuItem(
                                    text = { Text("${s.party.name} (مانده: ${PersianDate.formatNumber(bal)})") },
                                    onClick = {
                                        selectedSummary = s
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                item {
                    Text("روش پرداخت:", style = MaterialTheme.typography.labelLarge, color = SamaMuted)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentMethod.entries) { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.titleFa, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (isReceive) SamaLimeContainer else SamaRedContainer,
                                    selectedLabelColor = if (isReceive) SamaLimeForest else SamaRed
                                )
                            )
                        }
                    }
                }
                item {
                    NumericTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = "مبلغ",
                        suffix = "تومان",
                        supportingText = if (amount > 0) PersianDate.formatToman(amount) else null
                    )
                }
                if (currentBalance > 0) {
                    item {
                        AssistChip(
                            onClick = { amountText = currentBalance.toString() },
                            label = { Text("تسویه کامل مانده (${PersianDate.formatToman(currentBalance)})") }
                        )
                    }
                }
                item {
                    JalaliDateSelectorRow(jalaliDate = jalaliDate, onDateSelected = { d, m -> jalaliDate = d; epochMillis = m })
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("بابت / توضیحات (اختیاری)") },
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
                                val p = selectedSummary?.party ?: return@Button
                                onConfirm(p.id, method, amount, jalaliDate, epochMillis, description)
                            },
                            enabled = selectedSummary != null && amount > 0L,
                            colors = ButtonDefaults.buttonColors(containerColor = if (isReceive) SamaLimeForest else SamaRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ثبت سند")
                        }
                    }
                }
            }
        }
    }
}
