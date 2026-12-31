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
    val netWorth = summary.totalLiquidBalance + summary.totalCustomerReceivables +
        summary.inventoryValue - summary.totalSupplierPayables

    val debtors = remember(partyBalances) {
        partyBalances.filter { it.customerReceivable > 0L }.sortedByDescending { it.customerReceivable }
    }
    val creditors = remember(partyBalances) {
        partyBalances.filter { it.supplierPayable > 0L }.sortedByDescending { it.supplierPayable }
    }

    Scaffold(
        topBar = {
            SamaTopBar(
                title = "گزارشات مالی",
                subtitle = PersianDate.todayPersianLong(),
                onBack = onBack,
                actions = {
                    IconButton(onClick = onExportPdf, enabled = !isExporting, modifier = Modifier.testTag("report_pdf_btn")) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "خروجی PDF گزارش", tint = SamaGoldBright)
                    }
                    IconButton(onClick = onPrintPdf, enabled = !isExporting, modifier = Modifier.testTag("report_print_btn")) {
                        Icon(Icons.Default.Print, contentDescription = "چاپ گزارش", tint = SamaGoldLight)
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
            // Overall Financial Position Hero Card (Burgundy Damask + Metallic Gold)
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
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                "خالص وضعیت مالی کسب‌وکار",
                                style = MaterialTheme.typography.labelLarge,
                                color = SamaGoldLight
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                PersianDate.formatToman(netWorth),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = SamaGoldBright
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "صندوق + بانک + مطالبات مشتریان + ارزش انبار − بدهی به تأمین‌کنندگان",
                                style = MaterialTheme.typography.labelSmall,
                                color = SamaCreamLight.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Comparison Chart: Sales vs Purchases & Collections vs Payments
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
                        Text("نمودار مقایسه جریان مالی", style = MaterialTheme.typography.titleMedium, color = SamaBurgundyDeep, fontWeight = FontWeight.Bold)
                        val maxVal = listOf(
                            summary.totalSales,
                            summary.totalPurchases,
                            summary.totalCollections,
                            summary.totalPayments,
                            1L
                        ).max()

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

            // Detailed Metric Cards (4x2)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetricTile("فروش ماه جاری", summary.monthSales, Icons.Default.CalendarMonth, SamaBurgundy, SamaGoldContainer, Modifier.weight(1f))
                        ReportMetricTile("سود ناخالص تقریبی", summary.grossProfit, Icons.AutoMirrored.Filled.TrendingUp, if (summary.grossProfit >= 0) SamaSuccessGreen else SamaRedAccent, SamaGoldContainer, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetricTile("مطالبات مشتریان", summary.totalCustomerReceivables, Icons.Default.ArrowDownward, SamaSuccessGreen, SamaSuccessContainer, Modifier.weight(1f))
                        ReportMetricTile("بدهی تأمین‌کنندگان", summary.totalSupplierPayables, Icons.Default.ArrowUpward, SamaRedAccent, SamaRedContainer, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetricTile("موجودی صندوق (نقد)", summary.cashBalance, Icons.Default.Savings, if (summary.cashBalance >= 0) SamaInk else SamaRedAccent, SamaGoldContainer, Modifier.weight(1f))
                        ReportMetricTile("حساب‌های بانکی", summary.bankBalance, Icons.Default.AccountBalance, if (summary.bankBalance >= 0) SamaInk else SamaRedAccent, SamaGoldContainer, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetricTile("جمع نقدینگی", summary.totalLiquidBalance, Icons.Default.AccountBalanceWallet, SamaBurgundyDeep, SamaCreamAlt, Modifier.weight(1f))
                        ReportMetricTile("ارزش موجودی انبار", summary.inventoryValue, Icons.Default.Inventory2, SamaGoldDark, SamaCreamAlt, Modifier.weight(1f))
                    }
                }
            }

            // Customer Receivables Breakdown
            item {
                Text("مشتریان بدهکار (${PersianDate.toPersianDigits(debtors.size.toString())})", style = MaterialTheme.typography.titleMedium, color = SamaInk)
            }
            if (debtors.isEmpty()) {
                item {
                    Text("همه مشتریان تسویه هستند.", style = MaterialTheme.typography.bodySmall, color = SamaMuted)
                }
            } else {
                items(debtors, key = { "d_${it.party.id}" }) { s ->
                    PartyReportRow(s.party.name, s.party.shopName, s.customerReceivable, SamaLimeForest)
                }
            }

            // Supplier Payables Breakdown
            item {
                Spacer(Modifier.height(4.dp))
                Text("بدهی به تأمین‌کنندگان (${PersianDate.toPersianDigits(creditors.size.toString())})", style = MaterialTheme.typography.titleMedium, color = SamaInk)
            }
            if (creditors.isEmpty()) {
                item {
                    Text("بدهی باز به تأمین‌کننده‌ای وجود ندارد.", style = MaterialTheme.typography.bodySmall, color = SamaMuted)
                }
            } else {
                items(creditors, key = { "c_${it.party.id}" }) { s ->
                    PartyReportRow(s.party.name, s.party.shopName, s.supplierPayable, SamaRed)
                }
            }
        }
    }
}

@Composable
private fun ComparisonBar(label: String, value: Long, maxValue: Long, color: Color) {
    val ratio = (value.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = SamaInk, fontWeight = FontWeight.Medium)
            Text(PersianDate.formatToman(value), style = MaterialTheme.typography.labelMedium, color = SamaInk, fontWeight = FontWeight.Bold)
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
private fun PartyReportRow(name: String, shop: String, amount: Long, color: Color) {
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
