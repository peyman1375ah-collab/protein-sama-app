package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.BusinessSettingsEntity
import com.example.data.local.PaymentMethod
import com.example.data.local.SalesInvoiceItemEntity
import com.example.data.local.SalesInvoiceWithItems
import com.example.data.repository.FinancialSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Generates luxury print-ready Persian RTL A4 invoices and financial reports.
 */
object InvoicePdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 24f
    private const val OFFICIAL_SLOGAN = "پروتئین سما، انتخاب مطمئن شما"

    private val COLOR_BURGUNDY = Color.parseColor("#830B14")
    private val COLOR_BURGUNDY_DEEP = Color.parseColor("#52040A")
    private val COLOR_BURGUNDY_BRIGHT = Color.parseColor("#A91922")
    private val COLOR_RED_ACCENT = Color.parseColor("#C42029")
    private val COLOR_GOLD = Color.parseColor("#C5932E")
    private val COLOR_GOLD_LIGHT = Color.parseColor("#F4D884")
    private val COLOR_GOLD_DARK = Color.parseColor("#9B6E18")
    private val COLOR_GOLD_BORDER = Color.parseColor("#CFA243")
    private val COLOR_GOLD_SOFT = Color.parseColor("#F7EBD0")
    private val COLOR_CREAM = Color.parseColor("#FDF8EB")
    private val COLOR_CREAM_LIGHT = Color.parseColor("#FFFCF3")
    private val COLOR_CREAM_ALT = Color.parseColor("#F6EBD2")
    private val COLOR_INK = Color.parseColor("#2C1611")
    private val COLOR_MUTED = Color.parseColor("#6E5348")
    private val COLOR_GREEN = Color.parseColor("#1F6A3A")
    private val COLOR_GREEN_SOFT = Color.parseColor("#E8F2E4")
    private val COLOR_RED_SOFT = Color.parseColor("#F6E2DC")

    private fun loadPersianTypeface(context: Context, bold: Boolean = false): Typeface {
        val base = ResourcesCompat.getFont(context, R.font.vazirmatn) ?: Typeface.DEFAULT
        return if (bold) Typeface.create(base, Typeface.BOLD) else Typeface.create(base, Typeface.NORMAL)
    }

    private fun makeTextPaint(
        context: Context,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.RIGHT
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = loadPersianTypeface(context, bold)
        textSize = sizeSp
        this.color = color
        textAlign = align
    }

    private fun drawRtlText(
        canvas: Canvas,
        text: String,
        xRight: Float,
        yTop: Float,
        width: Float,
        paint: TextPaint,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        maxLines: Int = 3
    ): Float {
        if (text.isEmpty()) return 0f
        val layoutPaint = TextPaint(paint).apply { textAlign = Paint.Align.LEFT }
        val builder = StaticLayout.Builder.obtain(
            text, 0, text.length, layoutPaint, width.toInt().coerceAtLeast(10)
        )
            .setAlignment(alignment)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(maxLines)
            .setLineSpacing(1.5f, 1.12f)
            .build()

        canvas.save()
        canvas.translate(xRight - width, yTop)
        builder.draw(canvas)
        canvas.restore()
        return builder.height.toFloat()
    }

    private fun drawCenteredText(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        paint: TextPaint
    ) {
        val p = TextPaint(paint).apply { textAlign = Paint.Align.CENTER }
        val fm = p.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, cx, baseline, p)
    }

    private fun loadBitmapSafe(context: Context, resId: Int): Bitmap? = try {
        BitmapFactory.decodeResource(context.resources, resId)
    } catch (_: Exception) {
        null
    }

    suspend fun generateInvoicePdf(
        context: Context,
        invoiceWithItems: SalesInvoiceWithItems,
        settings: BusinessSettingsEntity
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeNum = invoiceWithItems.invoice.invoiceNumber.replace(
            Regex("[^A-Za-z0-9_-]"), "_"
        )
        val file = File(dir, "Factor_$safeNum.pdf")
        val doc = PdfDocument()
        val items = invoiceWithItems.items

        // Keep enough room for totals, stamp and signature on the final page.
        val itemsPerFirstPage = 5
        val itemsPerNextPage = 7
        val chunks = mutableListOf<List<SalesInvoiceItemEntity>>()

        if (items.size <= itemsPerFirstPage) {
            chunks.add(items)
        } else {
            chunks.add(items.take(itemsPerFirstPage))
            items.drop(itemsPerFirstPage).chunked(itemsPerNextPage).forEach {
                chunks.add(it)
            }
        }

        val totalPages = chunks.size
        var runningIndex = 1

        chunks.forEachIndexed { pageIndex, pageItems ->
            val pageInfo = PdfDocument.PageInfo.Builder(
                PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1
            ).create()
            val page = doc.startPage(pageInfo)
            val isLastPage = pageIndex == totalPages - 1

            drawLuxuryInvoiceCanvas(
                context = context,
                canvas = page.canvas,
                invoiceWithItems = invoiceWithItems,
                settings = settings,
                pageItems = pageItems,
                startIndex = runningIndex,
                pageNumber = pageIndex + 1,
                totalPages = totalPages,
                showHeaderDetails = pageIndex == 0,
                showTotalsAndSignatures = isLastPage
            )

            runningIndex += pageItems.size
            doc.finishPage(page)
        }

        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    suspend fun generateInvoiceImage(
        context: Context,
        invoiceWithItems: SalesInvoiceWithItems,
        settings: BusinessSettingsEntity
    ): File = withContext(Dispatchers.IO) {
        val scale = 2.2f
        val extraHeight = (invoiceWithItems.items.size - 5).coerceAtLeast(0) * 30
        val logicalHeight = PAGE_HEIGHT + extraHeight

        val bitmap = Bitmap.createBitmap(
            (PAGE_WIDTH * scale).toInt(),
            (logicalHeight * scale).toInt(),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)

        drawLuxuryInvoiceCanvas(
            context = context,
            canvas = canvas,
            invoiceWithItems = invoiceWithItems,
            settings = settings,
            pageItems = invoiceWithItems.items,
            startIndex = 1,
            pageNumber = 1,
            totalPages = 1,
            showHeaderDetails = true,
            showTotalsAndSignatures = true,
            canvasHeight = logicalHeight.toFloat()
        )

        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeNum = invoiceWithItems.invoice.invoiceNumber.replace(
            Regex("[^A-Za-z0-9_-]"), "_"
        )
        val file = File(dir, "Factor_$safeNum.png")

        FileOutputStream(file).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 96, it)
        }
        bitmap.recycle()
        file
    }

    private fun drawGoldWaveHeader(canvas: Canvas, width: Float, bottomY: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val goldPath = Path().apply {
            moveTo(0f, bottomY - 22f)
            cubicTo(width * 0.22f, bottomY + 12f, width * 0.48f, bottomY - 26f, width, bottomY - 8f)
            lineTo(width, bottomY + 12f)
            lineTo(0f, bottomY + 12f)
            close()
        }
        p.shader = LinearGradient(
            0f, bottomY, width, bottomY,
            intArrayOf(COLOR_GOLD_DARK, COLOR_GOLD_LIGHT, COLOR_GOLD, COLOR_GOLD_LIGHT, COLOR_GOLD_DARK),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(goldPath, p)
        p.shader = null

        val creamPath = Path().apply {
            moveTo(0f, bottomY - 12f)
            cubicTo(width * 0.22f, bottomY + 18f, width * 0.50f, bottomY - 18f, width, bottomY - 1f)
            lineTo(width, bottomY + 16f)
            lineTo(0f, bottomY + 16f)
            close()
        }
        p.color = COLOR_CREAM
        canvas.drawPath(creamPath, p)
    }

    private fun drawGoldWaveFooter(canvas: Canvas, width: Float, height: Float, footerH: Float) {
        val topY = height - footerH
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        val goldArch = Path().apply {
            moveTo(0f, height)
            lineTo(0f, topY - 4f)
            cubicTo(width * 0.28f, topY - 26f, width * 0.72f, topY - 28f, width, topY - 10f)
            lineTo(width, height)
            close()
        }
        p.shader = LinearGradient(
            0f, topY, width, topY,
            intArrayOf(COLOR_GOLD_DARK, COLOR_GOLD_LIGHT, COLOR_GOLD, COLOR_GOLD_LIGHT, COLOR_GOLD_DARK),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(goldArch, p)
        p.shader = null

        val burgArch = Path().apply {
            moveTo(0f, height)
            lineTo(0f, topY + 6f)
            cubicTo(width * 0.30f, topY - 16f, width * 0.72f, topY - 18f, width, topY + 1f)
            lineTo(width, height)
            close()
        }
        p.shader = LinearGradient(
            0f, topY, 0f, height,
            COLOR_BURGUNDY, COLOR_BURGUNDY_DEEP, Shader.TileMode.CLAMP
        )
        canvas.drawPath(burgArch, p)
        p.shader = null
    }

    private fun drawOrnamentalPlaque(
        context: Context,
        canvas: Canvas,
        left: Float,
        right: Float,
        cy: Float,
        title: String
    ) {
        val plaqueW = 196f
        val plaqueH = 38f
        val cx = (left + right) / 2f
        val pl = cx - plaqueW / 2f
        val pr = cx + plaqueW / 2f
        val pt = cy - plaqueH / 2f
        val pb = cy + plaqueH / 2f
        val tip = 14f

        val goldLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GOLD
            strokeWidth = 2.2f
        }
        canvas.drawLine(left, cy, pl - 4f, cy, goldLinePaint)
        canvas.drawLine(pr + 4f, cy, right, cy, goldLinePaint)

        val path = Path().apply {
            moveTo(pl + tip, pt)
            lineTo(pr - tip, pt)
            quadTo(pr - tip + 4f, pt + plaqueH * 0.28f, pr, cy)
            quadTo(pr - tip + 4f, pb - plaqueH * 0.28f, pr - tip, pb)
            lineTo(pl + tip, pb)
            quadTo(pl + tip - 4f, pb - plaqueH * 0.28f, pl, cy)
            quadTo(pl + tip - 4f, pt + plaqueH * 0.28f, pl + tip, pt)
            close()
        }

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, pt, 0f, pb,
                intArrayOf(COLOR_BURGUNDY_BRIGHT, COLOR_BURGUNDY, COLOR_BURGUNDY_DEEP),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, fill)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            shader = LinearGradient(
                pl, cy, pr, cy,
                intArrayOf(COLOR_GOLD_DARK, COLOR_GOLD_LIGHT, COLOR_GOLD, COLOR_GOLD_LIGHT, COLOR_GOLD_DARK),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, border)

        val tp = makeTextPaint(context, 16.5f, COLOR_CREAM_LIGHT, bold = true)
        drawCenteredText(canvas, title, cx, cy, tp)
    }

    private fun drawLuxuryInvoiceCanvas(
        context: Context,
        canvas: Canvas,
        invoiceWithItems: SalesInvoiceWithItems,
        settings: BusinessSettingsEntity,
        pageItems: List<SalesInvoiceItemEntity>,
        startIndex: Int,
        pageNumber: Int,
        totalPages: Int,
        showHeaderDetails: Boolean,
        showTotalsAndSignatures: Boolean,
        canvasHeight: Float = PAGE_HEIGHT.toFloat()
    ) {
        val inv = invoiceWithItems.invoice
        val pageW = PAGE_WIDTH.toFloat()
        val left = MARGIN
        val right = pageW - MARGIN
        val contentW = right - left

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = COLOR_GOLD_BORDER
        }

        canvas.drawColor(COLOR_CREAM)

        // Header
        val headerH = 160f
        val useExactHeader = settings.businessName.contains("سما")
        val headerBmp = loadBitmapSafe(
            context,
            if (useExactHeader) R.drawable.img_sama_header_full else R.drawable.img_sama_meat_photo
        )

        fill.color = COLOR_BURGUNDY_DEEP
        canvas.drawRect(0f, 0f, pageW, headerH, fill)

        if (headerBmp != null) {
            val dest = RectF(0f, 0f, pageW, headerH)
            if (useExactHeader) {
                canvas.drawBitmap(headerBmp, null, dest, null)
            } else {
                val photoDest = RectF(pageW * 0.36f, 0f, pageW, headerH)
                canvas.drawBitmap(headerBmp, null, photoDest, null)

                fill.shader = LinearGradient(
                    0f, 0f, pageW * 0.62f, 0f,
                    intArrayOf(COLOR_BURGUNDY_DEEP, COLOR_BURGUNDY, Color.TRANSPARENT),
                    floatArrayOf(0f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, pageW * 0.65f, headerH, fill)
                fill.shader = null

                val brandP = makeTextPaint(context, 24f, COLOR_GOLD_LIGHT, bold = true)
                val subP = makeTextPaint(context, 10f, COLOR_CREAM_LIGHT)
                drawCenteredText(canvas, settings.businessName, pageW * 0.25f, 66f, brandP)
                drawCenteredText(canvas, "پخش پروتئین و گوشت و مرغ", pageW * 0.25f, 96f, subP)
            }
            headerBmp.recycle()
        }

        drawGoldWaveHeader(canvas, pageW, headerH)

        var y = headerH + 22f
        drawOrnamentalPlaque(context, canvas, left, right, y, "فاکتور فروش")
        y += 28f

        // Buyer and invoice details
        if (showHeaderDetails) {
            val gap = 12f
            val rightBoxW = contentW * 0.41f
            val leftBoxW = contentW - rightBoxW - gap
            val rLeft = right - rightBoxW
            val lRight = left + leftBoxW
            val pillH = 26f
            val pillGap = 7f

            fun drawMetaCard(
                xL: Float,
                xR: Float,
                top: Float,
                h: Float,
                label: String,
                value: String
            ) {
                val rect = RectF(xL, top, xR, top + h)
                fill.color = COLOR_CREAM_LIGHT
                canvas.drawRoundRect(rect, 8f, 8f, fill)
                canvas.drawRoundRect(rect, 8f, 8f, goldStroke)

                val valP = makeTextPaint(context, 9.2f, COLOR_INK, bold = true)
                val text = if (label.isNotEmpty()) "$label  $value" else value
                drawRtlText(
                    canvas, text, xR - 10f, top + 6.5f,
                    (xR - xL) - 20f, valP, maxLines = 1
                )
            }

            drawMetaCard(
                rLeft, right, y, pillH,
                "شماره فاکتور:",
                PersianDate.toPersianDigits(inv.invoiceNumber)
            )
            drawMetaCard(
                rLeft, right, y + pillH + pillGap, pillH,
                "تاریخ:",
                PersianDate.toPersianDigits(inv.jalaliDate)
            )

            val buyerLine = buildString {
                append(inv.customerNameSnapshot)
                if (inv.shopNameSnapshot.isNotBlank()) append("، ${inv.shopNameSnapshot}")
            }

            val contactLine = buildString {
                if (inv.phoneSnapshot.isNotBlank()) {
                    append("تلفن: ${PersianDate.toPersianDigits(inv.phoneSnapshot)}")
                }
                if (inv.addressSnapshot.isNotBlank()) {
                    if (isNotEmpty()) append("  |  ")
                    append(inv.addressSnapshot)
                }
            }.ifBlank { "—" }

            drawMetaCard(left, lRight, y, pillH, "خریدار:", buyerLine)
            drawMetaCard(left, lRight, y + pillH + pillGap, pillH, "", contactLine)
            y += pillH * 2 + pillGap + 14f
        }

        // Items table
        val colIdxW = 36f
        val colQtyW = 74f
        val colPriceW = 104f
        val colTotalW = 112f
        val colNameW = contentW - (colIdxW + colQtyW + colPriceW + colTotalW)

        val xIdxR = right
        val xNameR = xIdxR - colIdxW
        val xQtyR = xNameR - colNameW
        val xPriceR = xQtyR - colQtyW
        val xTotalR = xPriceR - colPriceW

        val tableTop = y
        val thH = 30f
        fill.color = COLOR_BURGUNDY
        canvas.drawRoundRect(RectF(left, y, right, y + thH), 7f, 7f, fill)
        canvas.drawRect(RectF(left, y + 14f, right, y + thH), fill)

        val thP = makeTextPaint(context, 9f, COLOR_CREAM_LIGHT, bold = true)
        drawCenteredText(canvas, "ردیف", xIdxR - colIdxW / 2f, y + thH / 2f, thP)
        drawCenteredText(canvas, "شرح کالا", xNameR - colNameW / 2f, y + thH / 2f, thP)
        drawCenteredText(canvas, "وزن (کیلوگرم)", xQtyR - colQtyW / 2f, y + thH / 2f, thP)
        drawCenteredText(canvas, "قیمت هر کیلو (تومان)", xPriceR - colPriceW / 2f, y + thH / 2f, thP)
        drawCenteredText(canvas, "مبلغ (تومان)", xTotalR - colTotalW / 2f, y + thH / 2f, thP)

        canvas.drawLine(xNameR, y, xNameR, y + thH, goldStroke)
        canvas.drawLine(xQtyR, y, xQtyR, y + thH, goldStroke)
        canvas.drawLine(xPriceR, y, xPriceR, y + thH, goldStroke)
        canvas.drawLine(xTotalR, y, xTotalR, y + thH, goldStroke)
        y += thH

        val displayRows = if (pageNumber == 1) maxOf(5, pageItems.size) else pageItems.size
        val rowH = 30f
        val cellP = makeTextPaint(context, 9.2f, COLOR_INK)
        val cellBoldP = makeTextPaint(context, 9.4f, COLOR_BURGUNDY_DEEP, bold = true)

        for (idx in 0 until displayRows) {
            val item = pageItems.getOrNull(idx)
            fill.color = if (idx % 2 == 0) COLOR_CREAM_LIGHT else COLOR_CREAM_ALT
            canvas.drawRect(RectF(left, y, right, y + rowH), fill)
            canvas.drawLine(left, y + rowH, right, y + rowH, goldStroke)

            val cy = y + rowH / 2f
            drawCenteredText(
                canvas,
                PersianDate.toPersianDigits((startIndex + idx).toString()),
                xIdxR - colIdxW / 2f,
                cy,
                cellBoldP
            )

            if (item != null) {
                drawRtlText(
                    canvas, item.productNameSnapshot,
                    xNameR - 8f, y + 8f, colNameW - 14f,
                    cellBoldP, maxLines = 1
                )
                drawCenteredText(
                    canvas, PersianDate.formatKgInvoice(item.quantityKg),
                    xQtyR - colQtyW / 2f, cy, cellP
                )
                drawCenteredText(
                    canvas, PersianDate.formatNumber(item.unitPrice),
                    xPriceR - colPriceW / 2f, cy, cellP
                )
                drawCenteredText(
                    canvas, PersianDate.formatNumber(item.lineTotal),
                    xTotalR - colTotalW / 2f, cy, cellBoldP
                )
            }

            canvas.drawLine(xNameR, y, xNameR, y + rowH, goldStroke)
            canvas.drawLine(xQtyR, y, xQtyR, y + rowH, goldStroke)
            canvas.drawLine(xPriceR, y, xPriceR, y + rowH, goldStroke)
            canvas.drawLine(xTotalR, y, xTotalR, y + rowH, goldStroke)
            y += rowH
        }

        canvas.drawRoundRect(RectF(left, tableTop, right, y), 7f, 7f, goldStroke)
        y += 18f

        // Payment and financial summary
        if (showTotalsAndSignatures) {
            val payW = 164f
            val payLeft = right - payW
            val sumW = contentW - payW - 22f
            val sumLeft = left
            val sumRight = left + sumW

            val isUnpaid = inv.amountPaid <= 0L
            val isCash = !isUnpaid && inv.paymentMethod == PaymentMethod.CASH
            val isCard = !isUnpaid && inv.paymentMethod != PaymentMethod.CASH

            val payBoxH = 116f
            val payRect = RectF(payLeft, y, right, y + payBoxH)
            fill.color = COLOR_CREAM_LIGHT
            canvas.drawRoundRect(payRect, 8f, 8f, fill)
            canvas.drawRoundRect(payRect, 8f, 8f, goldStroke)

            fill.color = COLOR_BURGUNDY
            canvas.drawRoundRect(RectF(payLeft, y, right, y + 26f), 8f, 8f, fill)
            canvas.drawRect(RectF(payLeft, y + 14f, right, y + 26f), fill)

            val phP = makeTextPaint(context, 10f, COLOR_CREAM_LIGHT, bold = true)
            drawCenteredText(canvas, "نحوه پرداخت", (payLeft + right) / 2f, y + 13f, phP)

            fun drawPayOption(label: String, checked: Boolean, optY: Float) {
                val boxSize = 13f
                val bx = payLeft + 14f
                val by = optY - boxSize / 2f
                val cbRect = RectF(bx, by, bx + boxSize, by + boxSize)

                if (checked) {
                    fill.color = COLOR_BURGUNDY
                    canvas.drawRoundRect(cbRect, 3f, 3f, fill)

                    val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_GOLD_LIGHT
                        strokeWidth = 2f
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                    }
                    canvas.drawLine(bx + 3f, optY, bx + 5.5f, optY + 3f, tick)
                    canvas.drawLine(bx + 5.5f, optY + 3f, bx + 10.5f, optY - 3.5f, tick)
                } else {
                    fill.color = COLOR_CREAM_LIGHT
                    canvas.drawRoundRect(cbRect, 3f, 3f, fill)
                }

                val cbStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.2f
                    color = COLOR_BURGUNDY
                }
                canvas.drawRoundRect(cbRect, 3f, 3f, cbStroke)

                val optP = makeTextPaint(
                    context, 9.6f,
                    if (checked) COLOR_BURGUNDY_DEEP else COLOR_INK,
                    bold = checked
                )
                drawRtlText(canvas, label, right - 14f, optY - 8f, payW - 44f, optP, maxLines = 1)
            }

            drawPayOption("نقدی", isCash, y + 46f)
            drawPayOption("کارت‌به‌کارت", isCard, y + 72f)
            drawPayOption("پرداخت نشده", isUnpaid, y + 98f)

            val midLineX = sumRight + 11f
            canvas.drawLine(midLineX, y + 4f, midLineX, y + payBoxH - 4f, goldStroke)

            data class SumRow(
                val label: String,
                val value: String,
                val burgundy: Boolean,
                val valColor: Int? = null
            )

            val sumRows = buildList {
                add(SumRow("جمع کل", PersianDate.formatNumber(inv.subtotal), true))
                add(
                    SumRow(
                        "تخفیف",
                        if (inv.discount > 0L) PersianDate.formatNumber(inv.discount) else "—",
                        false
                    )
                )

                if (inv.extraCost > 0L) {
                    add(SumRow("هزینه اضافی", PersianDate.formatNumber(inv.extraCost), true))
                }

                when {
                    inv.previousBalance > 0L -> {
                        add(
                            SumRow(
                                "بدهی قبلی",
                                PersianDate.formatNumber(inv.previousBalance),
                                false,
                                COLOR_BURGUNDY
                            )
                        )
                    }
                    inv.previousBalance < 0L -> {
                        add(
                            SumRow(
                                "اعتبار قبلی مشتری",
                                PersianDate.formatNumber(abs(inv.previousBalance)),
                                false,
                                COLOR_GREEN
                            )
                        )
                    }
                }

                add(
                    SumRow(
                        "مبلغ پرداخت‌شده",
                        if (inv.amountPaid > 0L) PersianDate.formatNumber(inv.amountPaid) else "—",
                        true
                    )
                )

                val debtLbl = when {
                    inv.remainingDebt > 0L -> "مانده حساب"
                    inv.remainingDebt == 0L -> "تسویه شده"
                    else -> "بستانکاری"
                }

                add(
                    SumRow(
                        debtLbl,
                        if (inv.remainingDebt == 0L) {
                            "۰"
                        } else {
                            PersianDate.formatNumber(abs(inv.remainingDebt))
                        },
                        false,
                        if (inv.remainingDebt > 0L) COLOR_RED_ACCENT else COLOR_GREEN
                    )
                )
            }

            val sRowH = (payBoxH / sumRows.size.toFloat()).coerceAtLeast(22f)
            var sy = y
            val midCol = sumLeft + sumW * 0.48f

            sumRows.forEach { row ->
                fill.color = if (row.burgundy) COLOR_BURGUNDY else COLOR_CREAM_ALT
                canvas.drawRect(RectF(sumLeft, sy, sumRight, sy + sRowH), fill)
                canvas.drawLine(sumLeft, sy + sRowH, sumRight, sy + sRowH, goldStroke)

                val lCol = if (row.burgundy) COLOR_CREAM_LIGHT else COLOR_BURGUNDY_DEEP
                val vCol = row.valColor ?: if (row.burgundy) COLOR_CREAM_LIGHT else COLOR_BURGUNDY_DEEP
                val lp = makeTextPaint(context, 9.8f, lCol, bold = true)
                val vp = makeTextPaint(context, 11f, vCol, bold = true)

                drawCenteredText(canvas, row.label, (midCol + sumRight) / 2f, sy + sRowH / 2f, lp)
                drawCenteredText(canvas, row.value, (sumLeft + midCol) / 2f, sy + sRowH / 2f, vp)
                sy += sRowH
            }

            canvas.drawLine(midCol, y, midCol, sy, goldStroke)
            canvas.drawRoundRect(RectF(sumLeft, y, sumRight, sy), 8f, 8f, goldStroke)

            y = maxOf(sy, y + payBoxH) + 12f

            // Amount in Persian words, including customer credit
            val wordsH = 26f
            val wordsRect = RectF(left, y, right, y + wordsH)
            fill.color = COLOR_GOLD_SOFT
            canvas.drawRoundRect(wordsRect, 7f, 7f, fill)
            canvas.drawRoundRect(wordsRect, 7f, 7f, goldStroke)

            val wp = makeTextPaint(context, 8.8f, COLOR_BURGUNDY_DEEP, bold = true)
            val wordsLabel = if (inv.finalPayable < 0L) {
                "اعتبار مشتری به حروف:"
            } else {
                "مبلغ قابل پرداخت به حروف:"
            }
            val wordsAmount = if (inv.finalPayable == Long.MIN_VALUE) {
                Long.MAX_VALUE
            } else {
                abs(inv.finalPayable)
            }
            val wordsValue = PersianDate.numberToPersianWords(wordsAmount)

            drawRtlText(
                canvas,
                "$wordsLabel $wordsValue",
                right - 10f,
                y + 6.5f,
                contentW - 20f,
                wp,
                maxLines = 1
            )
            y += wordsH + 14f

            if (inv.notes.isNotBlank()) {
                val np = makeTextPaint(context, 8.4f, COLOR_MUTED)
                y += drawRtlText(
                    canvas,
                    "یادداشت: ${inv.notes}",
                    right - 6f,
                    y,
                    contentW - 12f,
                    np,
                    maxLines = 2
                ) + 8f
            }

            // Stamp and signature
            val footerH = 44f
            val footerTop = canvasHeight - footerH
            val stampAreaY = y + 4f

            val stampBmp = loadBitmapSafe(context, R.drawable.img_sama_stamp)
            if (stampBmp != null) {
                val targetW = 188f
                val aspect = stampBmp.height.toFloat() / stampBmp.width.toFloat()
                val targetH = targetW * aspect

                canvas.save()
                canvas.rotate(
                    -4f,
                    left + targetW / 2f + 6f,
                    stampAreaY + targetH / 2f
                )
                canvas.drawBitmap(
                    stampBmp,
                    null,
                    RectF(
                        left + 6f,
                        stampAreaY,
                        left + 6f + targetW,
                        stampAreaY + targetH
                    ),
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                )
                canvas.restore()
                stampBmp.recycle()
            }

            val thanksP = makeTextPaint(context, 18.5f, COLOR_BURGUNDY, bold = true)
            drawCenteredText(
                canvas,
                "با سپاس از اعتماد شما",
                right - 125f,
                stampAreaY + 32f,
                thanksP
            )

            val flourish = Path().apply {
                moveTo(right - 22f, stampAreaY + 46f)
                quadTo(right - 130f, stampAreaY + 40f, right - 240f, stampAreaY + 62f)
            }
            val flourishPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.6f
                color = COLOR_BURGUNDY
            }
            canvas.drawPath(flourish, flourishPaint)

            val sigLblP = makeTextPaint(context, 8.8f, COLOR_MUTED, bold = true)
            drawCenteredText(
                canvas,
                "مهر و امضای فروشنده",
                right - 125f,
                stampAreaY + 72f,
                sigLblP
            )
        }

        // Footer
        val footerH = 42f
        drawGoldWaveFooter(canvas, pageW, canvasHeight, footerH)

        val fTextY = canvasHeight - 20f
        val sloganF = makeTextPaint(context, 9.2f, COLOR_GOLD_LIGHT, bold = true)
        val contactF = makeTextPaint(context, 8.6f, COLOR_CREAM_LIGHT)

        drawCenteredText(canvas, OFFICIAL_SLOGAN, right - 74f, fTextY, sloganF)
        drawCenteredText(canvas, "|", right - 148f, fTextY, sloganF)
        drawCenteredText(canvas, settings.address, pageW / 2f + 16f, fTextY, contactF)
        drawCenteredText(canvas, "|", left + 128f, fTextY, sloganF)
        drawCenteredText(
            canvas,
            PersianDate.toPersianDigits(settings.phone),
            left + 74f,
            fTextY,
            sloganF
        )

        if (totalPages > 1) {
            val pgP = makeTextPaint(context, 7.6f, COLOR_GOLD_LIGHT)
            drawCenteredText(
                canvas,
                "صفحه ${PersianDate.toPersianDigits(pageNumber.toString())} از ${PersianDate.toPersianDigits(totalPages.toString())}",
                pageW / 2f,
                canvasHeight - 6f,
                pgP
            )
        }
    }

    suspend fun generateFinancialReportPdf(
        context: Context,
        summary: FinancialSummary,
        settings: BusinessSettingsEntity
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(
            dir,
            "Gozaresh_Mali_${PersianDate.todayString().replace('/', '-')}.pdf"
        )

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val left = MARGIN
        val right = PAGE_WIDTH - MARGIN
        val contentW = right - left

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = COLOR_GOLD_BORDER
        }

        canvas.drawColor(COLOR_CREAM)

        val headerH = 88f
        fill.shader = LinearGradient(
            0f,
            0f,
            PAGE_WIDTH.toFloat(),
            headerH,
            COLOR_BURGUNDY_BRIGHT,
            COLOR_BURGUNDY_DEEP,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerH, fill)
        fill.shader = null
        drawGoldWaveHeader(canvas, PAGE_WIDTH.toFloat(), headerH)

        val hTitle = makeTextPaint(context, 17f, COLOR_GOLD_LIGHT, bold = true)
        val hSub = makeTextPaint(context, 9.2f, COLOR_CREAM_LIGHT)

        drawRtlText(
            canvas,
            "گزارش جامع مالی - ${settings.businessName}",
            right - 8f,
            18f,
            contentW - 16f,
            hTitle,
            maxLines = 1
        )
        drawRtlText(
            canvas,
            "تاریخ تهیه گزارش: ${PersianDate.todayPersianLong()}",
            right - 8f,
            48f,
            contentW - 16f,
            hSub,
            maxLines = 1
        )

        var y = headerH + 22f
        drawOrnamentalPlaque(context, canvas, left, right, y, "خلاصه مالی")
        y += 30f

        val rows = listOf(
            Triple(
                "فروش امروز (${PersianDate.toPersianDigits(summary.todayInvoiceCount.toString())} فاکتور)",
                PersianDate.formatToman(summary.todaySales),
                COLOR_CREAM_LIGHT
            ),
            Triple(
                "فروش ماه جاری (${PersianDate.toPersianDigits(summary.monthInvoiceCount.toString())} فاکتور)",
                PersianDate.formatToman(summary.monthSales),
                COLOR_CREAM_ALT
            ),
            Triple("کل فروش ثبت‌شده", PersianDate.formatToman(summary.totalSales), COLOR_CREAM_LIGHT),
            Triple("کل خرید از تأمین‌کنندگان", PersianDate.formatToman(summary.totalPurchases), COLOR_CREAM_ALT),
            Triple("سود ناخالص تقریبی (فروش - بهای تمام‌شده)", PersianDate.formatToman(summary.grossProfit), COLOR_GREEN_SOFT),
            Triple("مطالبات از مشتریان", PersianDate.formatToman(summary.totalCustomerReceivables), COLOR_GREEN_SOFT),
            Triple("بدهی به تأمین‌کنندگان", PersianDate.formatToman(summary.totalSupplierPayables), COLOR_RED_SOFT),
            Triple("موجودی صندوق (نقدی)", PersianDate.formatToman(summary.cashBalance), COLOR_CREAM_LIGHT),
            Triple("موجودی حساب‌های بانکی", PersianDate.formatToman(summary.bankBalance), COLOR_CREAM_ALT),
            Triple("ارزش ریالی موجودی انبار", PersianDate.formatToman(summary.inventoryValue), COLOR_GOLD_SOFT)
        )

        val rowH = 38f
        rows.forEach { (title, amount, bg) ->
            val rect = RectF(left, y, right, y + rowH)
            fill.color = bg
            canvas.drawRoundRect(rect, 9f, 9f, fill)
            canvas.drawRoundRect(rect, 9f, 9f, goldStroke)

            val lp = makeTextPaint(context, 9.8f, COLOR_INK, bold = true)
            val vp = makeTextPaint(context, 10.5f, COLOR_BURGUNDY_DEEP, bold = true)

            drawRtlText(
                canvas,
                title,
                right - 14f,
                y + 11f,
                contentW * 0.56f,
                lp,
                maxLines = 1
            )
            drawRtlText(
                canvas,
                amount,
                left + 14f + contentW * 0.40f,
                y + 11f,
                contentW * 0.40f,
                vp,
                alignment = Layout.Alignment.ALIGN_OPPOSITE,
                maxLines = 1
            )
            y += rowH + 9f
        }

        val netWorth = summary.totalLiquidBalance +
            summary.totalCustomerReceivables +
            summary.inventoryValue -
            summary.totalSupplierPayables

        val netRect = RectF(left, y + 8f, right, y + 66f)
        fill.color = COLOR_BURGUNDY
        canvas.drawRoundRect(netRect, 12f, 12f, fill)
        canvas.drawRoundRect(netRect, 12f, 12f, goldStroke)

        val nlP = makeTextPaint(context, 10.5f, COLOR_CREAM_LIGHT, bold = true)
        val nvP = makeTextPaint(context, 13f, COLOR_GOLD_LIGHT, bold = true)

        drawRtlText(
            canvas,
            "خالص وضعیت مالی (صندوق + بانک + مطالبات + انبار - بدهی)",
            right - 16f,
            y + 24f,
            contentW * 0.64f,
            nlP,
            maxLines = 1
        )
        drawRtlText(
            canvas,
            PersianDate.formatToman(netWorth),
            left + 16f + contentW * 0.32f,
            y + 22f,
            contentW * 0.32f,
            nvP,
            alignment = Layout.Alignment.ALIGN_OPPOSITE,
            maxLines = 1
        )

        drawGoldWaveFooter(canvas, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), 40f)
        val footP = makeTextPaint(context, 9f, COLOR_GOLD_LIGHT, bold = true)
        drawCenteredText(
            canvas,
            "$OFFICIAL_SLOGAN  |  ${PersianDate.toPersianDigits(settings.phone)}",
            PAGE_WIDTH / 2f,
            PAGE_HEIGHT - 18f,
            footP
        )

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        context.startActivity(chooser)
    }

    fun printPdfFile(
        context: Context,
        file: File,
        jobName: String
    ) {
        val printManager = context.getSystemService(
            Context.PRINT_SERVICE
        ) as PrintManager

        val adapter = object : PrintDocumentAdapter() {

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }

                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()

                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("مقصد چاپ در دسترس نیست.")
                    return
                }

                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }

        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()

        printManager.print(jobName, adapter, attrs)
    }
}
