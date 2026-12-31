package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BusinessSettingsEntity
import com.example.data.local.PaymentMethod
import com.example.data.local.SalesInvoiceItemEntity
import com.example.data.local.SalesInvoiceWithItems
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.GoldWaveBottomRibbon
import com.example.ui.components.OrnamentalTitlePlaque
import com.example.ui.components.SamaTopBar
import com.example.ui.theme.*
import com.example.util.PersianDate
import kotlin.math.abs

@Composable
fun InvoiceDetailScreen(
    invoiceWithItems: SalesInvoiceWithItems?,
    settings: BusinessSettingsEntity,
    isExporting: Boolean,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onExportPdf: (SalesInvoiceWithItems) -> Unit,
    onPrintPdf: (SalesInvoiceWithItems) -> Unit,
    onExportImage: (SalesInvoiceWithItems) -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (invoiceWithItems == null) {
        Scaffold(topBar = { SamaTopBar(title = "جزئیات فاکتور", onBack = onBack) }) { p ->
            Box(Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                Text("فاکتور مورد نظر یافت نشد.", color = SamaMuted)
            }
        }
        return
    }

    val inv = invoiceWithItems.invoice

    Scaffold(
        topBar = {
            SamaTopBar(
                title = "فاکتور ${PersianDate.toPersianDigits(inv.invoiceNumber)}",
                subtitle = PersianDate.toPersianDigits(inv.jalaliDate),
                onBack = onBack,
                actions = {
                    IconButton(onClick = { onEdit(inv.id) }, modifier = Modifier.testTag("edit_invoice_btn")) {
                        Icon(Icons.Default.Edit, contentDescription = "ویرایش فاکتور", tint = SamaGoldBright)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("delete_invoice_btn")) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف فاکتور", tint = SamaGoldLight)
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
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Export / Print / Share Action Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InvoiceActionTileButton(
                        label = "خروجی PDF",
                        icon = Icons.Default.PictureAsPdf,
                        containerColor = SamaBurgundy,
                        contentColor = SamaGoldBright,
                        borderColor = SamaGold,
                        enabled = !isExporting,
                        onClick = { onExportPdf(invoiceWithItems) },
                        modifier = Modifier.weight(1f).testTag("export_pdf_btn")
                    )
                    InvoiceActionTileButton(
                        label = "چاپ فاکتور",
                        icon = Icons.Default.Print,
                        containerColor = SamaGoldContainer,
                        contentColor = SamaBurgundyDeep,
                        borderColor = SamaGoldBorder,
                        enabled = !isExporting,
                        onClick = { onPrintPdf(invoiceWithItems) },
                        modifier = Modifier.weight(1f).testTag("print_invoice_btn")
                    )
                    InvoiceActionTileButton(
                        label = "تصویر PNG",
                        icon = Icons.Default.Image,
                        containerColor = SamaCreamLight,
                        contentColor = SamaBurgundy,
                        borderColor = SamaGoldBorder,
                        enabled = !isExporting,
                        onClick = { onExportImage(invoiceWithItems) },
                        modifier = Modifier.weight(1f).testTag("export_image_btn")
                    )
                }
                if (isExporting) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = SamaBurgundy,
                        trackColor = SamaGoldContainer
                    )
                }
            }

            // LUXURY REFERENCE-STYLE OFFICIAL INVOICE SHEET
            item {
                ReferenceInvoiceSheet(
                    invoiceWithItems = invoiceWithItems,
                    settings = settings
                )
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = "حذف فاکتور فروش",
            message = "آیا از حذف فاکتور ${PersianDate.toPersianDigits(inv.invoiceNumber)} مطمئن هستید؟ مانده حساب مشتری و موجودی انبار به‌صورت خودکار اصلاح می‌شود.",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete(inv.id)
            }
        )
    }
}

@Composable
private fun ReferenceInvoiceSheet(
    invoiceWithItems: SalesInvoiceWithItems,
    settings: BusinessSettingsEntity
) {
    val inv = invoiceWithItems.invoice
    val items = invoiceWithItems.items
    // Always display at least 5 rows in the template (auto-expands beyond 5)
    val rowCount = maxOf(5, items.size)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = SamaCream,
        border = BorderStroke(1.5.dp, SamaGoldBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Luxury Crimson Damask Header + Real Beef & Chicken Photo + Sweeping Gold Ribbon
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(SamaBurgundyDeep)
                ) {
                    Image(
                        painter = painterResource(
                            if (settings.businessName.contains("سما")) {
                                R.drawable.img_sama_header_full
                            } else {
                                R.drawable.img_sama_meat_photo
                            }
                        ),
                        contentDescription = "سربرگ پروتئین سما",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (!settings.businessName.contains("سما")) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0f to SamaBurgundyDeep,
                                        0.5f to SamaBurgundy.copy(alpha = 0.9f),
                                        0.76f to Color.Transparent
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 14.dp, bottom = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                settings.businessName,
                                color = SamaGoldBright,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "پخش پروتئین و گوشت و مرغ",
                                color = SamaCreamLight,
                                fontSize = 10.sp
                            )
                        }
                    }
                    GoldWaveBottomRibbon(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        height = 20.dp,
                        flipForFooter = false
                    )
                }
            }

            // 2. Center Ornamental Plaque: «فاکتور فروش»
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OrnamentalTitlePlaque(title = "فاکتور فروش", height = 38.dp)

                // 3. Two-Column Buyer & Invoice Meta Cards (RTL: Right=Invoice meta, Left=Buyer info)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Right card: Invoice number & Jalali date
                    Column(
                        modifier = Modifier.weight(0.95f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InvoiceMetaPill(
                            icon = Icons.Default.Receipt,
                            label = "شماره فاکتور:",
                            value = PersianDate.toPersianDigits(inv.invoiceNumber)
                        )
                        InvoiceMetaPill(
                            icon = Icons.Default.CalendarMonth,
                            label = "تاریخ:",
                            value = PersianDate.toPersianDigits(inv.jalaliDate)
                        )
                    }

                    // Left card: Buyer name/shop & phone/address
                    Column(
                        modifier = Modifier.weight(1.25f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val buyerDisplay = buildString {
                            append(inv.customerNameSnapshot)
                            if (inv.shopNameSnapshot.isNotBlank()) {
                                append("، ")
                                append(inv.shopNameSnapshot)
                            }
                        }
                        InvoiceMetaPill(
                            icon = Icons.Default.Person,
                            label = null,
                            value = buyerDisplay
                        )
                        val contactDisplay = buildString {
                            if (inv.phoneSnapshot.isNotBlank()) {
                                append(PersianDate.toPersianDigits(inv.phoneSnapshot))
                            }
                            if (inv.addressSnapshot.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(inv.addressSnapshot)
                            }
                        }.ifBlank { "ثبت نشده" }
                        InvoiceMetaPill(
                            icon = Icons.Default.Phone,
                            label = null,
                            value = contactDisplay,
                            maxLines = 2
                        )
                    }
                }

                // 4. Reference-Styled Gold-Bordered Items Table (min 5 rows)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.2.dp, SamaGoldBorder, RoundedCornerShape(8.dp))
                ) {
                    // Burgundy Header Row (RTL order: ردیف | شرح کالا | وزن | قیمت هر کیلو | مبلغ)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SamaBurgundy)
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TableHeaderCell("ردیف", Modifier.weight(0.50f))
                        GoldVertDivider()
                        TableHeaderCell("شرح کالا", Modifier.weight(1.65f))
                        GoldVertDivider()
                        TableHeaderCell("وزن\n(کیلو)", Modifier.weight(0.75f))
                        GoldVertDivider()
                        TableHeaderCell("قیمت هر کیلو\n(تومان)", Modifier.weight(1.05f))
                        GoldVertDivider()
                        TableHeaderCell("مبلغ\n(تومان)", Modifier.weight(1.10f))
                    }

                    // Table Body Rows (minimum 5 alternating cream rows)
                    for (i in 0 until rowCount) {
                        val line: SalesInvoiceItemEntity? = items.getOrNull(i)
                        val rowBg = if (i % 2 == 0) SamaCreamLight else SamaCreamAlt
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .heightIn(min = 34.dp)
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TableBodyCell(
                                text = PersianDate.toPersianDigits((i + 1).toString()),
                                modifier = Modifier.weight(0.50f),
                                bold = true
                            )
                            GoldVertDivider()
                            TableBodyCell(
                                text = line?.productNameSnapshot ?: "",
                                modifier = Modifier.weight(1.65f),
                                align = TextAlign.Start,
                                bold = line != null
                            )
                            GoldVertDivider()
                            TableBodyCell(
                                text = line?.let { PersianDate.formatKgInvoice(it.quantityKg) } ?: "",
                                modifier = Modifier.weight(0.75f)
                            )
                            GoldVertDivider()
                            TableBodyCell(
                                text = line?.let { PersianDate.formatNumber(it.unitPrice) } ?: "",
                                modifier = Modifier.weight(1.05f)
                            )
                            GoldVertDivider()
                            TableBodyCell(
                                text = line?.let { PersianDate.formatNumber(it.lineTotal) } ?: "",
                                modifier = Modifier.weight(1.10f),
                                bold = true,
                                color = SamaBurgundyDeep
                            )
                        }
                        if (i < rowCount - 1) {
                            HorizontalDivider(thickness = 0.7.dp, color = SamaGoldBorder.copy(alpha = 0.65f))
                        }
                    }
                }

                // 5. Financial Summary + Payment Method Side-by-Side (exact reference layout)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Right in RTL: Payment Method Box («نحوه پرداخت»)
                    val isUnpaid = inv.amountPaid <= 0L
                    val isCash = !isUnpaid && inv.paymentMethod == PaymentMethod.CASH
                    val isCard = !isUnpaid && inv.paymentMethod != PaymentMethod.CASH

                    Column(
                        modifier = Modifier
                            .weight(0.88f)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.2.dp, SamaGoldBorder, RoundedCornerShape(8.dp))
                            .background(SamaCreamLight)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SamaBurgundy)
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "نحوه پرداخت",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = SamaCreamLight
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            PaymentMethodCheckRow(
                                label = "نقدی",
                                icon = Icons.Default.Payments,
                                checked = isCash
                            )
                            PaymentMethodCheckRow(
                                label = "کارت‌به‌کارت",
                                icon = Icons.Default.CreditCard,
                                checked = isCard
                            )
                            PaymentMethodCheckRow(
                                label = "پرداخت نشده",
                                icon = Icons.Default.Schedule,
                                checked = isUnpaid
                            )
                        }
                    }

                    // Gold vertical separator line
                    Box(
                        modifier = Modifier
                            .width(1.2.dp)
                            .height(126.dp)
                            .background(SamaGoldBorder.copy(alpha = 0.7f))
                    )

                    // Left in RTL: Alternating Burgundy / Cream Financial Summary Table
                    Column(
                        modifier = Modifier
                            .weight(1.32f)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.2.dp, SamaGoldBorder, RoundedCornerShape(8.dp))
                    ) {
                        SummaryBandRow(
                            label = "جمع کل",
                            value = PersianDate.formatNumber(inv.subtotal),
                            isBurgundy = true
                        )
                        SummaryBandRow(
                            label = "تخفیف",
                            value = if (inv.discount > 0L) PersianDate.formatNumber(inv.discount) else "—",
                            isBurgundy = false
                        )
                        if (inv.extraCost > 0L) {
                            SummaryBandRow(
                                label = "هزینه اضافی",
                                value = PersianDate.formatNumber(inv.extraCost),
                                isBurgundy = true
                            )
                        }
                        if (inv.previousBalance > 0L) {
                            SummaryBandRow(
                                label = "بدهی قبلی",
                                value = PersianDate.formatNumber(inv.previousBalance),
                                isBurgundy = false,
                                valueColor = SamaBurgundy
                            )
                        }
                        SummaryBandRow(
                            label = "مبلغ پرداخت‌شده",
                            value = if (inv.amountPaid > 0L) PersianDate.formatNumber(inv.amountPaid) else "—",
                            isBurgundy = true
                        )
                        val debtLabel = when {
                            inv.remainingDebt > 0L -> "مانده حساب"
                            inv.remainingDebt == 0L -> "تسویه شده"
                            else -> "بستانکاری"
                        }
                        SummaryBandRow(
                            label = debtLabel,
                            value = if (inv.remainingDebt == 0L) "۰" else PersianDate.formatNumber(abs(inv.remainingDebt)),
                            isBurgundy = false,
                            valueColor = if (inv.remainingDebt > 0L) SamaRedAccent else SamaSuccessGreen,
                            isLast = true
                        )
                    }
                }

                // Amount in Persian words
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SamaGoldContainer.copy(alpha = 0.65f),
                    border = BorderStroke(0.8.dp, SamaGoldBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "به حروف: ${PersianDate.numberToPersianWords(inv.finalPayable)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SamaBurgundyDeep,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (inv.notes.isNotBlank()) {
                    Text(
                        "یادداشت: ${inv.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SamaMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                // 6. Signature & Official Transparent Blue Oval Stamp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Right side: Thank you calligraphy & signature flourish
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "با سپاس از اعتماد شما",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic
                            ),
                            color = SamaBurgundy
                        )
                        Spacer(Modifier.height(4.dp))
                        Canvas(modifier = Modifier.width(150.dp).height(14.dp)) {
                            val p = Path().apply {
                                moveTo(size.width, 2f)
                                quadraticTo(size.width * 0.48f, -2f, 0f, size.height)
                            }
                            drawPath(
                                p,
                                brush = Brush.horizontalGradient(
                                    listOf(SamaBurgundy.copy(alpha = 0.25f), SamaBurgundy, SamaRedAccent)
                                ),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.4.dp.toPx())
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "امضای فروشنده",
                            style = MaterialTheme.typography.labelSmall,
                            color = SamaMuted
                        )
                    }

                    // Left side: Official Blue Oval Stamp with Cow, Chicken, Laurel Wreaths
                    Image(
                        painter = painterResource(R.drawable.img_sama_stamp),
                        contentDescription = "مهر رسمی پخش پروتئین سما",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .width(146.dp)
                            .height(78.dp)
                            .rotate(-4f)
                    )
                }
            }

            // 7. Luxury Footer Bar: Gold wave arch + Crimson damask bar + Contact + Slogan
            Spacer(Modifier.height(4.dp))
            LuxuryBrandFooterBar(settings = settings)
        }
    }
}

@Composable
private fun InvoiceMetaPill(
    icon: ImageVector,
    label: String?,
    value: String,
    maxLines: Int = 1
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(9.dp),
        color = SamaCreamLight,
        border = BorderStroke(1.1.dp, SamaGoldBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SamaBurgundy,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Column {
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = SamaBurgundyDeep,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                    color = SamaInk,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, modifier: Modifier) {
    Box(
        modifier = modifier.padding(horizontal = 2.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold
            ),
            color = SamaCreamLight,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TableBodyCell(
    text: String,
    modifier: Modifier,
    align: TextAlign = TextAlign.Center,
    bold: Boolean = false,
    color: Color = SamaInk
) {
    Box(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
            ),
            color = color,
            textAlign = align,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GoldVertDivider() {
    Box(
        modifier = Modifier
            .width(0.8.dp)
            .fillMaxHeight()
            .background(SamaGoldBorder.copy(alpha = 0.72f))
    )
}

@Composable
private fun PaymentMethodCheckRow(
    label: String,
    icon: ImageVector,
    checked: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SamaBurgundy,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                color = if (checked) SamaBurgundyDeep else SamaInk,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .border(1.2.dp, SamaBurgundy, RoundedCornerShape(4.dp))
                .background(if (checked) SamaBurgundy else SamaCreamLight),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "انتخاب شده",
                    tint = SamaGoldBright,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun SummaryBandRow(
    label: String,
    value: String,
    isBurgundy: Boolean,
    valueColor: Color? = null,
    isLast: Boolean = false
) {
    val bg = if (isBurgundy) SamaBurgundy else SamaCreamAlt.copy(alpha = 0.85f)
    val labelColor = if (isBurgundy) SamaCreamLight else SamaBurgundyDeep
    val finalValColor = valueColor ?: if (isBurgundy) SamaCreamLight else SamaBurgundyDeep

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bg)
                .padding(horizontal = 8.dp, vertical = 6.5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = labelColor
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = finalValColor
            )
        }
        if (!isLast) {
            HorizontalDivider(thickness = 0.7.dp, color = SamaGoldBorder)
        }
    }
}

@Composable
private fun InvoiceActionTileButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.2.dp, borderColor),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(21.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
