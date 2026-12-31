package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.FinancialSummary
import com.example.data.repository.PartyBalanceSummary
import com.example.ui.components.BurgundyDamaskBackground
import com.example.ui.components.OrnamentalTitlePlaque
import com.example.ui.components.SamaTopBar
import com.example.ui.theme.*
import com.example.util.PersianDate

@Composable
fun ReportsScreen(
    summary: FinancialSummary,
    partyBalances: List<PartyBalanceSummary>,
    isExporting: Boolean,
    onBack: () -> Unit,
    onExportPdf: () -> Unit,
    onPrintPdf: () -> Unit
) {
    val netWorth = summary.totalLiquidBalance +
        summary.totalCustomerReceivables -
        summary.totalCustomerCredits +
        summary.inventoryValue -
        summary.totalSupplierPayables

    val debtors = remember(partyBalances) {
        partyBalances
            .filter { it.customerReceivable > 0L }
            .sortedByDescending { it.customerReceivable }
    }
    val customerCredits = remember(partyBalances) {
        partyBalances
            .filter { it.customerReceivable < 0L }
            .sortedBy { it.customerReceivable }
    }
    val suppliers = remember(partyBalances) {
        partyBalances
            .filter { it.supplierPayable > 0L }
            .sortedByDescending { it.supplierPayable }
    }

    Scaffold(
        topBar = {
            SamaTopBar(
                title = "گزارشات مالی",
                subtitle = PersianDate.todayPersianLong(),
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onExportPdf,
                        enabled = !isExporting,
                        modifier = Modifier.testTag("report_pdf_btn")
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = "خروجی PDF گزارش",
                            tint = SamaGoldBright
                        )
                    }
                    IconButton(
                        onClick = onPrintPdf,
                        enabled = !isExporting,
                        modifier = Modifier.testTag("report_print_btn")
                    ) {
                        Icon(
                            Icons.Default.Print,
                            contentDescription = "چاپ گزارش",
                            tint = SamaGoldLight
                        )
                    }
                }
            )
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
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SamaBurgundy,
                    border = BorderStroke(1.5.dp, SamaGoldBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        BurgundyDamaskBackground(modifier = Modifier.matchParentSize())
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                "خالص وضعیت مالی کسب‌وکار",
                                style = MaterialTheme.typography.labelLarge,
                                color = SamaGoldLight
                            )
                            Text(
                                PersianDate.formatToman(netWorth),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = SamaGoldBright
                            )
                            Text(
                                "صندوق و بانک + مطالبات − اعتبار مشتریان + انبار − بدهی تأمین‌کنندگان",
                                style = MaterialTheme.typography.labelSmall,
                                color = SamaCreamLight.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            item {
                OrnamentalTitlePlaque(title = "فروش در بازه‌های زمانی", height = 36.dp)
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PeriodMetricTile(
                            title = "فروش امروز",
                            amount = summary.todaySales,
                            count = summary.todayInvoiceCount,
                            icon = Icons.Default.Today,
                            modifier = Modifier.weight(1f)
                        )
                        PeriodMetricTile(
                            title = "فروش این هفته",
                            amount = summary.weekSales,
                            count = summary.weekInvoiceCount,
                            icon = Icons.Default.DateRange,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PeriodMetricTile(
                            title = "فروش این ماه",
                            amount = summary.monthSales,
                            count = summary.monthInvoiceCount,
                            icon = Icons.Default.CalendarMonth,
                            modifier = Modifier.weight(1f)
                        )
                        PeriodMetricTile(
                            title = "فروش امسال",
                            amount = summary.yearSales,
                            count = summary.yearInvoiceCount,
                            icon = Icons.Default.CalendarToday,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        "مبنای فروش، تاریخ صدور فاکتور است. هفته از شنبه محاسبه می‌شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SamaMuted
                    )
                }
            }

            item {
                OrnamentalTitlePlaque(title = "مقایسه جریان مالی", height = 36.dp)
            }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SamaCreamLight,
                    border = BorderStroke(1.2.dp, SamaGoldBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val maxVal = listOf(
                            summary.totalSales,
                            summary.totalPurchases,
                            summary.totalCollections,
                            summary.totalPayments,
                            1L
                        ).maxOrNull() ?: 1L

                        ComparisonBar("کل فروش", summary.totalSales, maxVal, SamaBurgundy)
                        ComparisonBar("کل خرید", summary.totalPurchases, maxVal, SamaGoldDark)
                        ComparisonBar("کل دریافتی‌ها", summary.totalCollections, maxVal, SamaSuccessGreen)
                        ComparisonBar("کل پرداختی‌ها", summary.totalPayments, maxVal, SamaRedAccent)
                    }
                }
            }

            item {
                OrnamentalTitlePlaque(title = "شاخص‌های مالی", height = 36.dp)
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetricTile(
                            "سود ناخالص تقریبی",
                            summary.grossProfit,
                            Icons.AutoMirrored.Filled.TrendingUp,
                            if (summary.grossProfit >= 0) SamaSuccessGreen else SamaRedAccent,
                            SamaGoldContainer,
                            Modifier.weight(1f)
                        )
                        ReportMetricTile(
                            "کل فروش ثبت‌شده",
                            summary.totalSales,
                            Icons.Default.PointOfSale,
                            SamaBurgundy,
                            SamaGoldContainer,
                            Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetricTile(
                            "مطالبات مشتریان",
                            summary.totalCustomerReceivables,
                            Icons.Default.ArrowDownward,
                            SamaSuccessGreen,
                            SamaSuccessContainer,
                            Modifier.weight(1f)
                        )
                        ReportMetricTile(
                            "اعتبار مشتریان",
                            summary.totalCustomerCredits,
                            Icons.Default.AccountBalanceWallet,
                            SamaGoldDark,
                            SamaGoldContainer,
                            Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetricTile(
                            "بدهی تأمین‌کنندگان",
                            summary.totalSupplierPayables,
                            Icons.Default.ArrowUpward,
                            SamaRedAccent,
                            SamaRedContainer,
                            Modifier.weight(1f)
                        )
                        ReportMetricTile(
                            "ارزش موجودی انبار",
                            summary.inventoryValue,
                            Icons.Default.Inventory2,
                            SamaGoldDark,
                            SamaCreamAlt,
                            Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetricTile(
                            "موجودی صندوق",
                            summary.cashBalance,
                            Icons.Default.Savings,
                            if (summary.cashBalance >= 0) SamaInk else SamaRedAccent,
                            SamaGoldContainer,
                            Modifier.weight(1f)
                        )
                        ReportMetricTile(
                            "موجودی بانک",
                            summary.bankBalance,
                            Icons.Default.AccountBalance,
                            if (summary.bankBalance >= 0) SamaInk else SamaRedAccent,
                            SamaGoldContainer,
                            Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetricTile(
                            "جمع نقدینگی",
                            summary.totalLiquidBalance,
                            Icons.Default.AccountBalanceWallet,
                            SamaBurgundyDeep,
                            SamaCreamAlt,
                            Modifier.weight(1f)
                        )
                        ReportMetricTile(
                            "تعداد فاکتورهای امروز",
                            summary.todayInvoiceCount.toLong(),
                            Icons.Default.ReceiptLong,
                            SamaBurgundy,
                            SamaCreamAlt,
                            Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                OrnamentalTitlePlaque(
                    title = "مشتریان بدهکار (${PersianDate.toPersianDigits(debtors.size.toString())})",
                    height = 36.dp
                )
            }
            if (debtors.isEmpty()) {
                item {
                    EmptyReportMessage("همه مشتریان تسویه هستند.")
                }
            } else {
                items(debtors, key = { "debtor_${it.party.id}" }) { balance ->
                    PartyReportRow(
                        name = balance.party.name,
                        shop = balance.party.shopName,
                        amount = balance.customerReceivable,
                        color = SamaLimeForest,
                        caption = "مانده بدهی"
                    )
                }
            }

            item {
                OrnamentalTitlePlaque(
                    title = "مشتریان دارای اعتبار (${PersianDate.toPersianDigits(customerCredits.size.toString())})",
                    height = 36.dp
                )
            }
            if (customerCredits.isEmpty()) {
                item {
                    EmptyReportMessage("اعتبار ثبت‌شده‌ای برای مشتریان وجود ندارد.")
                }
            } else {
                items(customerCredits, key = { "credit_${it.party.id}" }) { balance ->
                    PartyReportRow(
                        name = balance.party.name,
                        shop = balance.party.shopName,
                        amount = -balance.customerReceivable,
                        color = SamaGoldDark,
                        caption = "اعتبار مشتری"
                    )
                }
            }

            item {
                OrnamentalTitlePlaque(
                    title = "بدهی به تأمین‌کنندگان (${PersianDate.toPersianDigits(suppliers.size.toString())})",
                    height = 36.dp
                )
            }
            if (suppliers.isEmpty()) {
                item {
                    EmptyReportMessage("بدهی باز به تأمین‌کننده‌ای وجود ندارد.")
                }
            } else {
                items(suppliers, key = { "supplier_${it.party.id}" }) { balance ->
                    PartyReportRow(
                        name = balance.party.name,
                        shop = balance.party.shopName,
                        amount = balance.supplierPayable,
                        color = SamaRed,
                        caption = "مانده پرداخت"
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SamaCreamAlt,
                    border = BorderStroke(1.dp, SamaGoldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "وضعیت انبار",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SamaBurgundyDeep
                        )
                        Text(
                            "کالای دارای موجودی منفی: ${PersianDate.toPersianDigits(summary.negativeStockCount.toString())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (summary.negativeStockCount > 0) SamaRedAccent else SamaInk
                        )
                        Text(
                            "کالای نزدیک به حداقل موجودی: ${PersianDate.toPersianDigits(summary.lowStockCount.toString())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (summary.lowStockCount > 0) SamaGoldDark else SamaInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodMetricTile(
    title: String,
    amount: Long,
    count: Int,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = SamaWhite,
        border = BorderStroke(1.dp, SamaOutlineSoft),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, contentDescription = null, tint = SamaBurgundy, modifier = Modifier.size(18.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = SamaMuted,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                PersianDate.formatNumber(amount),
                style = MaterialTheme.typography.titleMedium,
                color = SamaBurgundyDeep,
                fontWeight = FontWeight.Bold
            )
            Text(
                "تومان  |  ${PersianDate.toPersianDigits(count.toString())} فاکتور",
                style = MaterialTheme.typography.labelSmall,
                color = SamaMuted
            )
        }
    }
}

@Composable
private fun ComparisonBar(label: String, value: Long, maxValue: Long, color: Color) {
    val ratio = (value.toDouble() / maxValue.coerceAtLeast(1L).toDouble())
        .toFloat()
        .coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = SamaInk,
                fontWeight = FontWeight.Medium
            )
            Text(
                PersianDate.formatToman(value),
                style = MaterialTheme.typography.labelMedium,
                color = SamaInk,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SamaBackground)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun ReportMetricTile(
    title: String,
    amount: Long,
    icon: ImageVector,
    color: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = SamaWhite,
        border = BorderStroke(1.dp, SamaOutlineSoft)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.labelSmall, color = SamaMuted)
            Text(
                PersianDate.formatNumber(amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text("تومان", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
        }
    }
}

@Composable
private fun PartyReportRow(
    name: String,
    shop: String,
    amount: Long,
    color: Color,
    caption: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SamaWhite,
        border = BorderStroke(1.dp, SamaOutlineSoft)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = SamaInk)
                if (shop.isNotBlank()) {
                    Text(shop, style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                }
                Text(caption, style = MaterialTheme.typography.labelSmall, color = SamaMuted)
            }
            Text(
                PersianDate.formatToman(amount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}

@Composable
private fun EmptyReportMessage(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = SamaCreamAlt
    ) {
        Text(
            message,
            modifier = Modifier.padding(14.dp),
            style = MaterialTheme.typography.bodySmall,
            color = SamaMuted
        )
    }
}
