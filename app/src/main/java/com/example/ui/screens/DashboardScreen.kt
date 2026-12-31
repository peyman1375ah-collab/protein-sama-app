package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BusinessSettingsEntity
import com.example.data.local.SalesInvoiceWithItems
import com.example.data.repository.FinancialSummary
import com.example.ui.AppDestination
import com.example.ui.components.BurgundyDamaskBackground
import com.example.ui.components.GoldWaveBottomRibbon
import com.example.ui.components.OrnamentalTitlePlaque
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import com.example.util.PersianDate

private data class LuxuryModuleTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val isPrimaryBurgundy: Boolean,
    val destination: AppDestination,
    val testTag: String
)

@Composable
fun DashboardScreen(
    summary: FinancialSummary,
    settings: BusinessSettingsEntity,
    recentInvoices: List<SalesInvoiceWithItems>,
    onNavigate: (AppDestination) -> Unit,
    onOpenSettings: () -> Unit,
    onQuickNewInvoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modules = remember {
        listOf(
            LuxuryModuleTile(
                title = "فاکتور فروش",
                subtitle = "صدور، جستجو، چاپ و PDF",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                isPrimaryBurgundy = true,
                destination = AppDestination.Invoices,
                testTag = "module_invoices"
            ),
            LuxuryModuleTile(
                title = "ثبت خرید",
                subtitle = "خرید از تأمین‌کنندگان",
                icon = Icons.Default.LocalShipping,
                isPrimaryBurgundy = false,
                destination = AppDestination.Purchases,
                testTag = "module_purchases"
            ),
            LuxuryModuleTile(
                title = "دریافت و پرداخت",
                subtitle = "تسویه مشتری و تأمین‌کننده",
                icon = Icons.Default.AccountBalanceWallet,
                isPrimaryBurgundy = false,
                destination = AppDestination.Payments,
                testTag = "module_payments"
            ),
            LuxuryModuleTile(
                title = "افراد",
                subtitle = "مشتریان و تأمین‌کنندگان",
                icon = Icons.Default.Groups,
                isPrimaryBurgundy = true,
                destination = AppDestination.Parties,
                testTag = "module_parties"
            ),
            LuxuryModuleTile(
                title = "انبار",
                subtitle = "موجودی کالا و قیمت خرید",
                icon = Icons.Default.Inventory2,
                isPrimaryBurgundy = false,
                destination = AppDestination.Inventory,
                testTag = "module_inventory"
            ),
            LuxuryModuleTile(
                title = "گزارشات مالی",
                subtitle = "خلاصه سود، بدهی و صندوق",
                icon = Icons.Default.Assessment,
                isPrimaryBurgundy = true,
                destination = AppDestination.Reports,
                testTag = "module_reports"
            )
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(SamaCream),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Luxury Full-Bleed Reference Brand Header
        item {
            LuxuryBrandHeader(
                settings = settings,
                todaySales = summary.todaySales,
                todayInvoiceCount = summary.todayInvoiceCount,
                onOpenSettings = onOpenSettings,
                onQuickNewInvoice = onQuickNewInvoice
            )
        }

        // 2. Negative stock advisory strip (gold/crimson bordered)
        if (summary.negativeStockCount > 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onNavigate(AppDestination.Inventory) },
                    shape = RoundedCornerShape(14.dp),
                    color = SamaAmberSoft,
                    border = BorderStroke(1.2.dp, SamaGoldBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.WarningAmber,
                            contentDescription = "هشدار انبار",
                            tint = SamaAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${PersianDate.toPersianDigits(summary.negativeStockCount.toString())} کالا دارای موجودی منفی موقت است. برای بررسی ضربه بزنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SamaInk,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 3. Ornamental Section Plaque for Six Accounting Modules
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                OrnamentalTitlePlaque(title = "منوی اصلی حسابداری", height = 38.dp)
            }
        }

        // 4. Six Luxury Modules (2 columns x 3 rows)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                modules.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { module ->
                            LuxuryModuleCard(
                                module = module,
                                onClick = { onNavigate(module.destination) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 5. Financial KPI Summary Grid (3x2)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "خلاصه وضعیت مالی",
                        style = MaterialTheme.typography.titleMedium,
                        color = SamaBurgundyDeep,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        text = "آفلاین و ایمن",
                        containerColor = SamaGoldContainer,
                        contentColor = SamaGoldDark
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LuxuryKpiCard(
                        title = "فروش ماه جاری",
                        amount = summary.monthSales,
                        subtitle = "${PersianDate.toPersianDigits(summary.monthInvoiceCount.toString())} فاکتور",
                        icon = Icons.Default.CalendarMonth,
                        valueColor = SamaBurgundy,
                        modifier = Modifier.weight(1f)
                    )
                    LuxuryKpiCard(
                        title = "سود ناخالص",
                        amount = summary.grossProfit,
                        subtitle = "خرید و فروش",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        valueColor = if (summary.grossProfit >= 0) SamaSuccessGreen else SamaRedAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LuxuryKpiCard(
                        title = "مطالبات مشتریان",
                        amount = summary.totalCustomerReceivables,
                        subtitle = "طلب قابل دریافت",
                        icon = Icons.Default.ArrowDownward,
                        valueColor = SamaSuccessGreen,
                        modifier = Modifier.weight(1f)
                    )
                    LuxuryKpiCard(
                        title = "بدهی تأمین‌کنندگان",
                        amount = summary.totalSupplierPayables,
                        subtitle = "قابل پرداخت",
                        icon = Icons.Default.ArrowUpward,
                        valueColor = SamaRedAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LuxuryKpiCard(
                        title = "موجودی صندوق (نقد)",
                        amount = summary.cashBalance,
                        subtitle = "وجه نقد",
                        icon = Icons.Default.Savings,
                        valueColor = if (summary.cashBalance >= 0) SamaInk else SamaRedAccent,
                        modifier = Modifier.weight(1f)
                    )
                    LuxuryKpiCard(
                        title = "حساب‌های بانکی",
                        amount = summary.bankBalance,
                        subtitle = "کارت و حواله",
                        icon = Icons.Default.AccountBalance,
                        valueColor = if (summary.bankBalance >= 0) SamaInk else SamaRedAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 6. Recent Sales Invoices Preview
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "آخرین فاکتورهای فروش",
                    style = MaterialTheme.typography.titleMedium,
                    color = SamaBurgundyDeep,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { onNavigate(AppDestination.Invoices) }) {
                    Text("مشاهده همه", color = SamaBurgundy, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (recentInvoices.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = SamaCreamLight,
                    border = BorderStroke(1.dp, SamaGoldBorder)
                ) {
                    Text(
                        "هنوز فاکتور فروشی ثبت نشده است.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SamaMuted,
                        modifier = Modifier.padding(20.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(recentInvoices.take(4), key = { it.invoice.id }) { item ->
                val inv = item.invoice
                val isSettled = inv.remainingDebt <= 0L
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onNavigate(AppDestination.InvoiceDetail(inv.id)) },
                    shape = RoundedCornerShape(16.dp),
                    color = SamaCreamLight,
                    border = BorderStroke(1.dp, SamaGoldBorder.copy(alpha = 0.75f)),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSettled) SamaSuccessContainer else SamaBurgundy),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = if (isSettled) SamaSuccessGreen else SamaGoldBright,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    inv.customerNameSnapshot,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SamaInk,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${PersianDate.toPersianDigits(inv.invoiceNumber)} • ${PersianDate.toPersianDigits(inv.jalaliDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SamaMuted
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                PersianDate.formatToman(inv.invoiceTotal),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = SamaBurgundyDeep
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(
                                text = if (isSettled) "تسویه شده" else "مانده: ${PersianDate.formatNumber(inv.remainingDebt)}",
                                containerColor = if (isSettled) SamaSuccessContainer else SamaRedContainer,
                                contentColor = if (isSettled) SamaSuccessGreen else SamaRedAccent
                            )
                        }
                    }
                }
            }
        }

        // 7. Elegant Reference Brand Footer Strip
        item {
            Spacer(Modifier.height(4.dp))
            LuxuryBrandFooterBar(settings = settings)
        }
    }
}

@Composable
private fun LuxuryBrandHeader(
    settings: BusinessSettingsEntity,
    todaySales: Long,
    todayInvoiceCount: Int,
    onOpenSettings: () -> Unit,
    onQuickNewInvoice: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Exact visual banner from reference invoice (LTR image layout preserved so text & meat stay crisp!)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(174.dp)
                    .background(SamaBurgundyDeep)
            ) {
                Image(
                    painter = painterResource(
                        if (settings.businessName.trim() == "پروتئین سما" || settings.businessName.contains("سما")) {
                            R.drawable.img_sama_header_full
                        } else {
                            R.drawable.img_sama_meat_photo
                        }
                    ),
                    contentDescription = "پخش پروتئین سما — گوشت و مرغ تازه",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // If business name was customized away from Sama, render rich burgundy gradient + dynamic gold title
                if (!(settings.businessName.trim() == "پروتئین سما" || settings.businessName.contains("سما"))) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to SamaBurgundyDeep,
                                    0.48f to SamaBurgundy.copy(alpha = 0.92f),
                                    0.72f to Color.Transparent
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 18.dp, bottom = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = settings.businessName,
                            color = SamaGoldBright,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = settings.slogan,
                            color = SamaCreamLight,
                            fontSize = 11.sp
                        )
                    }
                }

                // Floating settings button (top-right in visual space)
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(SamaBurgundyDeep.copy(alpha = 0.65f))
                        .testTag("settings_button")
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "تنظیمات کسب‌وکار",
                        tint = SamaGoldBright
                    )
                }

                // Sweeping metallic gold wave bottom edge
                GoldWaveBottomRibbon(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    height = 24.dp,
                    flipForFooter = false
                )
            }
        }

        // Today's sales luxury summary bar nestled directly under the golden curve
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .shadow(4.dp, RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = SamaCreamLight,
            border = BorderStroke(1.5.dp, SamaGoldBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(SamaCreamAlt.copy(alpha = 0.65f), SamaCreamLight, SamaCreamAlt.copy(alpha = 0.45f))
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "فروش امروز • ${PersianDate.todayPersianLong()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SamaMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = PersianDate.formatToman(todaySales),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SamaBurgundy
                    )
                    Text(
                        text = "${PersianDate.toPersianDigits(todayInvoiceCount.toString())} فاکتور ثبت‌شده",
                        style = MaterialTheme.typography.labelSmall,
                        color = SamaGoldDark,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = onQuickNewInvoice,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SamaBurgundy,
                        contentColor = SamaGoldBright
                    ),
                    border = BorderStroke(1.2.dp, SamaGoldLight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                    modifier = Modifier.testTag("hero_new_invoice_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("فاکتور جدید", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LuxuryModuleCard(
    module: LuxuryModuleTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .shadow(3.dp, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(module.testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (module.isPrimaryBurgundy) SamaBurgundy else SamaCreamLight,
        border = BorderStroke(
            width = if (module.isPrimaryBurgundy) 1.5.dp else 1.3.dp,
            color = SamaGoldBorder
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (module.isPrimaryBurgundy) {
                BurgundyDamaskBackground(modifier = Modifier.matchParentSize())
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 15.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            if (module.isPrimaryBurgundy) {
                                SamaGoldBright.copy(alpha = 0.16f)
                            } else {
                                SamaGoldContainer
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = module.icon,
                        contentDescription = module.title,
                        tint = if (module.isPrimaryBurgundy) SamaGoldBright else SamaBurgundy,
                        modifier = Modifier.size(25.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = module.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (module.isPrimaryBurgundy) SamaCreamLight else SamaBurgundyDeep,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = module.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (module.isPrimaryBurgundy) SamaGoldLight else SamaMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LuxuryKpiCard(
    title: String,
    amount: Long,
    subtitle: String,
    icon: ImageVector,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.shadow(2.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = SamaCreamLight,
        border = BorderStroke(1.dp, SamaGoldBorder.copy(alpha = 0.85f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = SamaMuted,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SamaGoldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = SamaBurgundy, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = PersianDate.formatNumber(amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "تومان • $subtitle",
                style = MaterialTheme.typography.labelSmall,
                color = SamaMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LuxuryBrandFooterBar(settings: BusinessSettingsEntity) {
    Column(modifier = Modifier.fillMaxWidth()) {
        GoldWaveBottomRibbon(height = 20.dp, flipForFooter = true)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(SamaBurgundyDeep)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "کیفیت برتر، سلامت بیشتر",
                    style = MaterialTheme.typography.labelLarge,
                    color = SamaGoldBright,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = SamaGoldLight, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = PersianDate.toPersianDigits(settings.phone),
                            style = MaterialTheme.typography.labelSmall,
                            color = SamaCreamLight
                        )
                    }
                    Text("|", color = SamaGold.copy(alpha = 0.7f), fontSize = 11.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = SamaGoldLight, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = settings.address,
                            style = MaterialTheme.typography.labelSmall,
                            color = SamaCreamLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
