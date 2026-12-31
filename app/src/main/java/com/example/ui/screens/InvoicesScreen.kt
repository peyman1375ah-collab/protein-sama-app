package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SalesInvoiceWithItems
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SamaTopBar
import com.example.ui.components.SearchField
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import com.example.util.PersianDate

private enum class InvoiceFilter(val title: String) {
    ALL("همه فاکتورها"),
    DEBT("دارای مانده"),
    SETTLED("تسویه شده")
}

@Composable
fun InvoicesScreen(
    invoices: List<SalesInvoiceWithItems>,
    onBack: () -> Unit,
    onCreateInvoice: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onExportPdf: (SalesInvoiceWithItems) -> Unit,
    onPrintPdf: (SalesInvoiceWithItems) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(InvoiceFilter.ALL) }

    val filtered = remember(invoices, query, filter) {
        val q = query.trim().lowercase()
        val engQ = PersianDate.toEnglishDigits(q)
        invoices.filter { invWith ->
            val inv = invWith.invoice
            val matchesFilter = when (filter) {
                InvoiceFilter.ALL -> true
                InvoiceFilter.DEBT -> inv.remainingDebt > 0L
                InvoiceFilter.SETTLED -> inv.remainingDebt <= 0L
            }
            val matchesQuery = q.isEmpty() ||
                inv.invoiceNumber.lowercase().contains(q) ||
                inv.invoiceNumber.lowercase().contains(engQ) ||
                inv.customerNameSnapshot.lowercase().contains(q) ||
                inv.shopNameSnapshot.lowercase().contains(q) ||
                inv.phoneSnapshot.contains(q) ||
                inv.jalaliDate.contains(engQ) ||
                invWith.items.any { it.productNameSnapshot.lowercase().contains(q) }
            matchesFilter && matchesQuery
        }
    }

    val totalFilteredSales = remember(filtered) { filtered.sumOf { it.invoice.invoiceTotal } }
    val totalFilteredDebt = remember(filtered) { filtered.sumOf { it.invoice.remainingDebt.coerceAtLeast(0L) } }

    Scaffold(
        topBar = {
            SamaTopBar(
                title = "فاکتورهای فروش",
                subtitle = "${PersianDate.toPersianDigits(invoices.size.toString())} فاکتور ثبت‌شده",
                onBack = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateInvoice,
                containerColor = SamaBurgundy,
                contentColor = SamaGoldBright,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("fab_new_invoice")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("صدور فاکتور جدید", fontWeight = FontWeight.Bold)
            }
        },
        containerColor = SamaCream
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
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
                    placeholder = "جستجوی شماره فاکتور، نام مشتری، فروشگاه یا کالا..."
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InvoiceFilter.entries.forEach { f ->
                        val selected = filter == f
                        FilterChip(
                            selected = selected,
                            onClick = { filter = f },
                            label = { Text(f.title, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SamaRedContainer,
                                selectedLabelColor = SamaRed
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SamaOutline,
                                selectedBorderColor = SamaRed.copy(alpha = 0.4f)
                            )
                        )
                    }
                }

                // Summary Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SamaLimeSurface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "جمع فروش: ${PersianDate.formatToman(totalFilteredSales)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SamaLimeForest,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "مانده: ${PersianDate.formatToman(totalFilteredDebt)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SamaRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "فاکتوری یافت نشد",
                    subtitle = "برای صدور اولین فاکتور فروش روی دکمه زیر بزنید.",
                    actionLabel = "صدور فاکتور فروش",
                    onAction = onCreateInvoice
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.invoice.id }) { item ->
                        InvoiceListCard(
                            invoiceWithItems = item,
                            onClick = { onOpenDetail(item.invoice.id) },
                            onExportPdf = { onExportPdf(item) },
                            onPrint = { onPrintPdf(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceListCard(
    invoiceWithItems: SalesInvoiceWithItems,
    onClick: () -> Unit,
    onExportPdf: () -> Unit,
    onPrint: () -> Unit
) {
    val inv = invoiceWithItems.invoice
    val isSettled = inv.remainingDebt <= 0L
    val totalKg = remember(invoiceWithItems.items) { invoiceWithItems.items.sumOf { it.quantityKg } }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("invoice_card_${inv.id}"),
        shape = RoundedCornerShape(18.dp),
        color = SamaWhite,
        border = BorderStroke(1.dp, SamaOutlineSoft),
        tonalElevation = 1.dp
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
                            PersianDate.toPersianDigits(inv.invoiceNumber),
                            style = MaterialTheme.typography.titleSmall,
                            color = SamaRed,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            text = if (isSettled) "تسویه شده" else "بدهکار",
                            containerColor = if (isSettled) SamaLimeContainer else SamaRedContainer,
                            contentColor = if (isSettled) SamaLimeForest else SamaRed
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        inv.customerNameSnapshot + if (inv.shopNameSnapshot.isNotBlank()) " — ${inv.shopNameSnapshot}" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = SamaInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${PersianDate.toPersianDigits(inv.jalaliDate)} • ${PersianDate.toPersianDigits(invoiceWithItems.items.size.toString())} قلم • ${PersianDate.formatKgWithUnit(totalKg)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SamaMuted
                    )
                }
                Row {
                    IconButton(onClick = onExportPdf) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "خروجی PDF", tint = SamaRed)
                    }
                    IconButton(onClick = onPrint) {
                        Icon(Icons.Default.Print, contentDescription = "چاپ فاکتور", tint = SamaLimeForest)
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = SamaOutlineSoft)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("مبلغ فاکتور", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                    Text(PersianDate.formatToman(inv.invoiceTotal), style = MaterialTheme.typography.titleSmall, color = SamaInk)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("قابل پرداخت", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                    Text(PersianDate.formatToman(inv.finalPayable), style = MaterialTheme.typography.titleSmall, color = SamaLimeForest)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("مانده بدهی", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                    Text(
                        PersianDate.formatToman(inv.remainingDebt.coerceAtLeast(0L)),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSettled) SamaLimeForest else SamaRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
