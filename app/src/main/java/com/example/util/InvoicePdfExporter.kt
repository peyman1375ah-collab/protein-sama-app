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
import kotlin.math.max

/**
 * صادرکننده فاکتور و گزارش مالی پروتئین سما
 * طراحی فارسی راست‌به‌چپ، زرشکی و طلایی، مطابق قالب مرجع با مهر آبی.
 *
 * نکته: محاسبات مالی از مقادیر ثبت‌شده در فاکتور استفاده می‌کنند
 * و در این کلاس هیچ محاسبه حسابداری یا ثبت داده‌ای انجام نمی‌شود.
 */
object InvoicePdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 25f
    private const val SLOGAN = "پروتئین سما، انتخاب مطمئن شما"

    private val burgundy = Color.rgb(105, 8, 22)
    private val burgundy2 = Color.rgb(139, 15, 31)
    private val burgundyDark = Color.rgb(55, 5, 15)
    private val gold = Color.rgb(194, 145, 48)
    private val goldLight = Color.rgb(244, 218, 157)
    private val cream = Color.rgb(253, 248, 236)
    private val cream2 = Color.rgb(247, 237, 216)
    private val ink = Color.rgb(47, 31, 26)
    private val muted = Color.rgb(112, 91, 79)
    private val green = Color.rgb(31, 111, 65)
    private val blueStamp = Color.rgb(22, 75, 150)

    private fun typeface(context: Context, bold: Boolean = false): Typeface {
        val base = ResourcesCompat.getFont(context, R.font.vazirmatn) ?: Typeface.DEFAULT
        return Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun textPaint(
        context: Context,
        size: Float,
        color: Int = ink,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.RIGHT
    ) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = typeface(context, bold)
        textSize = size
        this.color = color
        textAlign = align
    }

    private fun rtl(
        canvas: Canvas,
        text: String,
        right: Float,
        top: Float,
        width: Float,
        paint: TextPaint,
        maxLines: Int = 2,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        if (text.isBlank()) return 0f
        val p = TextPaint(paint).apply { textAlign = Paint.Align.LEFT }
        val layout = StaticLayout.Builder.obtain(
            text, 0, text.length, p, width.toInt().coerceAtLeast(10)
        ).setAlignment(alignment)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(maxLines)
            .setLineSpacing(1f, 1.08f)
            .build()
        canvas.save()
        canvas.translate(right - width, top)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun centered(canvas: Canvas, value: String, x: Float, cy: Float, paint: TextPaint) {
        val p = TextPaint(paint).apply { textAlign = Paint.Align.CENTER }
        val fm = p.fontMetrics
        canvas.drawText(value, x, cy - (fm.ascent + fm.descent) / 2f, p)
    }

    private fun rounded(
        canvas: Canvas,
        rect: RectF,
        fillColor: Int,
        strokeColor: Int = gold,
        radius: Float = 9f
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
        }
        canvas.drawRoundRect(rect, radius, radius, fill)
        canvas.drawRoundRect(rect, radius, radius, stroke)
    }

    private fun bitmap(context: Context, id: Int): Bitmap? =
        try {
            BitmapFactory.decodeResource(context.resources, id)
        } catch (_: Exception) {
            null
        }

    private fun drawHeader(context: Context, canvas: Canvas, width: Float, compact: Boolean = false) {
        val h = if (compact) 112f else 158f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, width, h,
            intArrayOf(burgundy2, burgundy, burgundyDark),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, h, p)
        p.shader = null

        // تصویر بنر مرجع: گوشت، مرغ کامل و ماهی در سمت راست و فضای عنوان در سمت چپ
        val photo = bitmap(context, R.drawable.img_sama_header_full)
            ?: bitmap(context, R.drawable.img_sama_meat_photo)
        if (photo != null) {
            val dst = RectF(width * 0.48f, 7f, width - 7f, h - 10f)
            val srcRatio = photo.width.toFloat() / photo.height.toFloat()
            val dstRatio = dst.width() / dst.height()
            val src = if (srcRatio > dstRatio) {
                val w = (photo.height * dstRatio).toInt().coerceAtLeast(1)
                val l = (photo.width - w) / 2
                Rect(l, 0, l + w, photo.height)
            } else {
                val hh = (photo.width / dstRatio).toInt().coerceAtLeast(1)
                val t = (photo.height - hh) / 2
                Rect(0, t, photo.width, t + hh)
            }
            canvas.drawBitmap(
                photo, src, dst,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            photo.recycle()

            // محو تدریجی لبه تصویر برای اتصال طبیعی به زمینه زرشکی
            p.shader = LinearGradient(
                0f, 0f, width * .66f, 0f,
                intArrayOf(burgundyDark, burgundy, Color.TRANSPARENT),
                floatArrayOf(0f, .72f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width * .68f, h, p)
            p.shader = null
        }

        centered(
            canvas, "پروتئین سما", width * .245f,
            if (compact) 32f else 43f,
            textPaint(context, if (compact) 21f else 25f, goldLight, true, Paint.Align.CENTER)
        )
        centered(
            canvas, "پخش پروتئین تازه و منجمد", width * .245f,
            if (compact) 59f else 76f,
            textPaint(context, 10.5f, Color.WHITE, true, Paint.Align.CENTER)
        )
        centered(
            canvas, "گوشت قرمز  •  مرغ کامل پاک‌شده  •  ماهی قزل‌آلا",
            width * .245f, if (compact) 82f else 105f,
            textPaint(context, 7.8f, goldLight, false, Paint.Align.CENTER)
        )

        val wave = Path().apply {
            moveTo(0f, h - 9f)
            cubicTo(width * .25f, h + 15f, width * .65f, h - 19f, width, h - 4f)
            lineTo(width, h + 4f)
            lineTo(0f, h + 4f)
            close()
        }
        p.shader = LinearGradient(
            0f, h, width, h,
            intArrayOf(gold, goldLight, gold),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(wave, p)
        p.shader = null
    }

    private fun drawTitlePlaque(context: Context, canvas: Canvas, y: Float) {
        val cx = PAGE_WIDTH / 2f
        val r = RectF(cx - 105f, y - 17f, cx + 105f, y + 17f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, r.top, 0f, r.bottom,
                intArrayOf(burgundy2, burgundyDark),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(r, 10f, 10f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.8f
        p.color = gold
        canvas.drawRoundRect(r, 10f, 10f, p)
        centered(
            canvas, "فاکتور فروش", cx, y,
            textPaint(context, 16f, cream, true, Paint.Align.CENTER)
        )
    }

    private fun drawStamp(
        context: Context,
        canvas: Canvas,
        rect: RectF
    ) {
        val stamp = bitmap(context, R.drawable.img_sama_stamp) ?: return
        var blueBitmap: Bitmap? = null
        try {
            // رنگ مهر یکدست آبی می‌شود و زمینه سفید/روشن تصویر شفاف می‌گردد.
            // بنابراین کادر سفید دور مهر روی زمینه کرم فاکتور باقی نمی‌ماند.
            val width = stamp.width
            val height = stamp.height
            val pixels = IntArray(width * height)
            stamp.getPixels(pixels, 0, width, 0, 0, width, height)

            for (i in pixels.indices) {
                val pixel = pixels[i]
                val originalAlpha = Color.alpha(pixel)
                val luminance = (
                    Color.red(pixel) * 0.299f +
                    Color.green(pixel) * 0.587f +
                    Color.blue(pixel) * 0.114f
                )
                // پیکسل‌های سفید حذف می‌شوند و جزئیات تیره‌تر مهر آبی پررنگ‌تری می‌گیرند.
                val inkStrength = ((255f - luminance) / 190f).coerceIn(0f, 1f)
                val alpha = (originalAlpha * inkStrength).toInt().coerceIn(0, 255)
                pixels[i] = Color.argb(
                    alpha,
                    Color.red(blueStamp),
                    Color.green(blueStamp),
                    Color.blue(blueStamp)
                )
            }

            blueBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            blueBitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            canvas.drawBitmap(
                blueBitmap,
                null,
                rect,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
        } finally {
            blueBitmap?.recycle()
            stamp.recycle()
        }
    }

    private fun drawInvoicePage(
        context: Context,
        canvas: Canvas,
        data: SalesInvoiceWithItems,
        settings: BusinessSettingsEntity,
        rows: List<SalesInvoiceItemEntity>,
        firstIndex: Int,
        pageNumber: Int,
        pageCount: Int,
        includeMeta: Boolean,
        includeTotals: Boolean,
        canvasHeight: Float = PAGE_HEIGHT.toFloat()
    ) {
        val inv = data.invoice
        val left = MARGIN
        val right = PAGE_WIDTH - MARGIN
        val width = right - left
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            style = Paint.Style.STROKE
            strokeWidth = .8f
        }

        canvas.drawColor(cream)
        drawHeader(context, canvas, PAGE_WIDTH.toFloat())
        var y = 178f
        drawTitlePlaque(context, canvas, y)
        y += 27f

        if (includeMeta) {
            val gap = 9f
            val half = (width - gap) / 2f

            fun meta(x: Float, top: Float, w: Float, label: String, value: String, valueColor: Int = ink) {
                val rect = RectF(x, top, x + w, top + 31f)
                rounded(canvas, rect, Color.rgb(255, 251, 241))
                val content = if (label.isBlank()) value else "$label  $value"
                rtl(
                    canvas, content, x + w - 10f, top + 8f, w - 20f,
                    textPaint(context, 8.5f, valueColor, true), 1
                )
            }

            // همان چینش دو ستونه قالب مرجع
            meta(
                left + half + gap, y, half, "شماره فاکتور:",
                PersianDate.toPersianDigits(inv.invoiceNumber), burgundy
            )
            meta(
                left + half + gap, y + 36f, half, "تاریخ:",
                PersianDate.toPersianDigits(inv.jalaliDate), burgundy
            )
            val buyer = buildString {
                append(inv.customerNameSnapshot)
                if (inv.shopNameSnapshot.isNotBlank()) append("، ${inv.shopNameSnapshot}")
            }
            meta(left, y, half, "خریدار:", buyer)
            val contact = buildString {
                if (inv.phoneSnapshot.isNotBlank()) {
                    append("تلفن: ${PersianDate.toPersianDigits(inv.phoneSnapshot)}")
                }
                if (inv.addressSnapshot.isNotBlank()) {
                    if (isNotEmpty()) append("، ")
                    append(inv.addressSnapshot)
                }
            }.ifBlank { "نشانی و تلفن ثبت نشده" }
            meta(left, y + 36f, half, "", contact)
            y += 78f
        }

        // جدول پنج‌ستونه، راست‌چین مطابق نمونه
        val idxW = 34f
        val qtyW = 76f
        val priceW = 105f
        val totalW = 105f
        val nameW = width - idxW - qtyW - priceW - totalW
        val x0 = right
        val x1 = x0 - idxW
        val x2 = x1 - nameW
        val x3 = x2 - qtyW
        val x4 = x3 - priceW
        val headH = 34f

        fill.color = burgundy
        canvas.drawRoundRect(RectF(left, y, right, y + headH), 7f, 7f, fill)
        canvas.drawRect(left, y + 15f, right, y + headH, fill)
        val headPaint = textPaint(context, 8.1f, Color.WHITE, true, Paint.Align.CENTER)
        centered(canvas, "ردیف", (x0 + x1) / 2, y + headH / 2, headPaint)
        centered(canvas, "شرح کالا", (x1 + x2) / 2, y + headH / 2, headPaint)
        centered(canvas, "وزن (کیلو)", (x2 + x3) / 2, y + headH / 2, headPaint)
        centered(canvas, "قیمت هر کیلو", (x3 + x4) / 2, y + headH / 2, headPaint)
        centered(canvas, "مبلغ (تومان)", (x4 + left) / 2, y + headH / 2, headPaint)
        y += headH

        val rowH = 31f
        val shownRows = if (includeTotals) max(5, rows.size) else rows.size
        for (i in 0 until shownRows) {
            val item = rows.getOrNull(i)
            fill.color = if (i % 2 == 0) Color.WHITE else cream2
            canvas.drawRect(left, y, right, y + rowH, fill)
            canvas.drawLine(left, y + rowH, right, y + rowH, line)
            val cy = y + rowH / 2
            val normal = textPaint(context, 8.8f, ink, false, Paint.Align.CENTER)
            centered(
                canvas, PersianDate.toPersianDigits((firstIndex + i).toString()),
                (x0 + x1) / 2, cy,
                textPaint(context, 9f, burgundy, true, Paint.Align.CENTER)
            )
            if (item != null) {
                rtl(
                    canvas, item.productNameSnapshot, x1 - 7f, y + 8f, nameW - 13f,
                    textPaint(context, 9f, burgundyDark, true), 1
                )
                centered(canvas, PersianDate.formatKgInvoice(item.quantityKg), (x2 + x3) / 2, cy, normal)
                centered(canvas, PersianDate.formatNumber(item.unitPrice), (x3 + x4) / 2, cy, normal)
                centered(
                    canvas, PersianDate.formatNumber(item.lineTotal), (x4 + left) / 2, cy,
                    textPaint(context, 8.8f, burgundyDark, true, Paint.Align.CENTER)
                )
            }
            listOf(x1, x2, x3, x4).forEach { canvas.drawLine(it, y, it, y + rowH, line) }
            y += rowH
        }
        canvas.drawRoundRect(
            RectF(left, y - shownRows * rowH - headH, right, y), 7f, 7f, line
        )
        y += 13f

        if (includeTotals) {
            // بخش جمع‌بندی چپ و کادر مهر راست، مطابق نمونه تصویری
            val gap = 12f
            val stampW = 205f
            val summaryW = width - stampW - gap
            val summaryRight = left + summaryW
            val stampLeft = summaryRight + gap

            val summaryRows = mutableListOf<Triple<String, String, Int>>()
            summaryRows += Triple("جمع کل", PersianDate.formatNumber(inv.subtotal), burgundy)
            summaryRows += Triple(
                "تخفیف",
                if (inv.discount > 0) PersianDate.formatNumber(inv.discount) else "۰",
                ink
            )
            summaryRows += Triple(
                "هزینه اضافی",
                if (inv.extraCost > 0) PersianDate.formatNumber(inv.extraCost) else "۰",
                ink
            )
            summaryRows += Triple(
                if (inv.previousBalance < 0) "اعتبار قبلی" else "بدهی قبلی",
                PersianDate.formatNumber(abs(inv.previousBalance)),
                if (inv.previousBalance < 0) green else burgundy
            )
            summaryRows += Triple(
                "مبلغ پرداخت‌شده",
                if (inv.amountPaid > 0) PersianDate.formatNumber(inv.amountPaid) else "۰",
                burgundy
            )
            val balanceLabel = when {
                inv.remainingDebt > 0 -> "مانده بدهی"
                inv.remainingDebt < 0 -> "اعتبار مشتری"
                else -> "مانده حساب"
            }
            summaryRows += Triple(
                balanceLabel,
                PersianDate.formatNumber(abs(inv.remainingDebt)),
                if (inv.remainingDebt > 0) burgundy2 else green
            )

            val rowH2 = 23f
            val summaryH = rowH2 * summaryRows.size
            rounded(canvas, RectF(left, y, summaryRight, y + summaryH), Color.WHITE)
            summaryRows.forEachIndexed { index, row ->
                val yy = y + index * rowH2
                fill.color = if (index % 2 == 0) {
                    if (index == 0) burgundy else cream2
                } else {
                    Color.WHITE
                }
                canvas.drawRect(left + 1f, yy + 1f, summaryRight - 1f, yy + rowH2, fill)
                val labelColor = if (index == 0) Color.WHITE else ink
                val valueColor = if (index == 0) goldLight else row.third
                rtl(
                    canvas, "${row.first}:",
                    summaryRight - 9f, yy + 6f, summaryW * .53f,
                    textPaint(context, 8f, labelColor, true), 1
                )
                rtl(
                    canvas, row.second,
                    left + summaryW * .47f, yy + 6f, summaryW * .43f,
                    textPaint(context, 8f, valueColor, true), 1,
                    Layout.Alignment.ALIGN_OPPOSITE
                )
            }

            // کادر مستقل مهر و امضا
            val stampBoxH = max(150f, summaryH)
            rounded(canvas, RectF(stampLeft, y, right, y + stampBoxH), Color.WHITE)
            fill.color = burgundy
            canvas.drawRoundRect(
                RectF(stampLeft + 1f, y + 1f, right - 1f, y + 27f),
                8f, 8f, fill
            )
            canvas.drawRect(stampLeft + 1f, y + 16f, right - 1f, y + 27f, fill)
            centered(
                canvas, "مهر و امضا", (stampLeft + right) / 2f, y + 14f,
                textPaint(context, 9.5f, Color.WHITE, true, Paint.Align.CENTER)
            )
            val stampRect = RectF(
                stampLeft + 8f, y + 31f, right - 8f, y + stampBoxH - 5f
            )
            drawStamp(context, canvas, stampRect)

            y += stampBoxH + 10f

            val amount = abs(inv.finalPayable)
            val amountLabel = if (inv.finalPayable < 0) {
                "مبلغ اعتبار مشتری به حروف:"
            } else {
                "مبلغ قابل پرداخت به حروف:"
            }
            rounded(canvas, RectF(left, y, right, y + 27f), Color.rgb(247, 235, 208))
            rtl(
                canvas, "$amountLabel ${PersianDate.numberToPersianWords(amount)}",
                right - 9f, y + 7f, width - 18f,
                textPaint(context, 8.1f, burgundyDark, true), 1
            )
            y += 35f

            val paymentLabel = when {
                inv.amountPaid <= 0 -> "وضعیت پرداخت: پرداخت نشده"
                inv.remainingDebt > 0 -> "وضعیت پرداخت: پرداخت بخشی از فاکتور"
                inv.remainingDebt < 0 -> "وضعیت پرداخت: تسویه و دارای اعتبار"
                else -> "وضعیت پرداخت: تسویه‌شده"
            }
            rtl(
                canvas, paymentLabel, right - 5f, y, width - 10f,
                textPaint(context, 7.8f, muted, true), 1
            )
            y += 16f

            if (inv.notes.isNotBlank()) {
                rtl(
                    canvas, "توضیحات: ${inv.notes}", right - 5f, y, width - 10f,
                    textPaint(context, 7.8f, muted), 2
                )
            }
        }

        val footerTop = canvasHeight - 39f
        val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, footerTop, PAGE_WIDTH.toFloat(), canvasHeight,
                intArrayOf(burgundy2, burgundyDark),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, footerTop, PAGE_WIDTH.toFloat(), canvasHeight, fp)
        centered(
            canvas, SLOGAN, PAGE_WIDTH / 2f, footerTop + 15f,
            textPaint(context, 8.8f, goldLight, true, Paint.Align.CENTER)
        )
        val contact = listOf(settings.phone, settings.address)
            .filter { it.isNotBlank() }.joinToString("  |  ")
        centered(
            canvas, PersianDate.toPersianDigits(contact),
            PAGE_WIDTH / 2f, footerTop + 29f,
            textPaint(context, 7f, Color.WHITE, false, Paint.Align.CENTER)
        )
        if (pageCount > 1) {
            centered(
                canvas,
                "صفحه ${PersianDate.toPersianDigits(pageNumber.toString())} از ${PersianDate.toPersianDigits(pageCount.toString())}",
                PAGE_WIDTH - 55f, footerTop - 8f,
                textPaint(context, 7f, muted, false, Paint.Align.CENTER)
            )
        }
    }

    suspend fun generateInvoicePdf(
        context: Context,
        invoiceWithItems: SalesInvoiceWithItems,
        settings: BusinessSettingsEntity
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safe = invoiceWithItems.invoice.invoiceNumber
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "Factor_$safe.pdf")
        val doc = PdfDocument()
        try {
            val items = invoiceWithItems.items
            val chunks = if (items.size <= 5) {
                listOf(items)
            } else {
                val result = mutableListOf<List<SalesInvoiceItemEntity>>()
                var remaining = items
                // صفحه آخر حداکثر پنج قلم دارد تا جمع‌بندی و مهر در همان صفحه جا شوند.
                while (remaining.size > 5) {
                    val takeCount = minOf(15, remaining.size - 5)
                    result += remaining.take(takeCount)
                    remaining = remaining.drop(takeCount)
                }
                result += remaining
                result
            }
            var start = 1
            chunks.forEachIndexed { index, chunk ->
                val page = doc.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create()
                )
                drawInvoicePage(
                    context, page.canvas, invoiceWithItems, settings, chunk, start,
                    index + 1, chunks.size, index == 0, index == chunks.lastIndex
                )
                start += chunk.size
                doc.finishPage(page)
            }
            FileOutputStream(file).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        file
    }

    suspend fun generateInvoiceImage(
        context: Context,
        invoiceWithItems: SalesInvoiceWithItems,
        settings: BusinessSettingsEntity
    ): File = withContext(Dispatchers.IO) {
        val extra = (invoiceWithItems.items.size - 5).coerceAtLeast(0) * 31
        val height = PAGE_HEIGHT + extra
        val scale = 2f
        val image = Bitmap.createBitmap(
            (PAGE_WIDTH * scale).toInt(),
            (height * scale).toInt(),
            Bitmap.Config.ARGB_8888
        )
        try {
            val canvas = Canvas(image)
            canvas.scale(scale, scale)
            drawInvoicePage(
                context, canvas, invoiceWithItems, settings, invoiceWithItems.items,
                1, 1, 1, true, true, height.toFloat()
            )
            val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val safe = invoiceWithItems.invoice.invoiceNumber
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(dir, "Factor_$safe.png")
            FileOutputStream(file).use {
                image.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            file
        } finally {
            image.recycle()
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
        try {
            val page = doc.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            )
            val canvas = page.canvas
            canvas.drawColor(cream)
            drawHeader(context, canvas, PAGE_WIDTH.toFloat(), true)
            centered(
                canvas, "گزارش جامع مالی", PAGE_WIDTH / 2f, 132f,
                textPaint(context, 15f, burgundy, true, Paint.Align.CENTER)
            )
            centered(
                canvas, "تاریخ تهیه: ${PersianDate.todayPersianLong()}",
                PAGE_WIDTH / 2f, 153f,
                textPaint(context, 8.5f, muted, false, Paint.Align.CENTER)
            )
            val rows = listOf(
                "فروش امروز" to PersianDate.formatToman(summary.todaySales),
                "تعداد فاکتورهای امروز" to PersianDate.toPersianDigits(summary.todayInvoiceCount.toString()),
                "فروش ماه جاری" to PersianDate.formatToman(summary.monthSales),
                "تعداد فاکتورهای ماه" to PersianDate.toPersianDigits(summary.monthInvoiceCount.toString()),
                "کل فروش ثبت‌شده" to PersianDate.formatToman(summary.totalSales),
                "کل خرید از تأمین‌کنندگان" to PersianDate.formatToman(summary.totalPurchases),
                "سود ناخالص تقریبی" to PersianDate.formatToman(summary.grossProfit),
                "مطالبات از مشتریان" to PersianDate.formatToman(summary.totalCustomerReceivables),
                "بدهی به تأمین‌کنندگان" to PersianDate.formatToman(summary.totalSupplierPayables),
                "موجودی صندوق" to PersianDate.formatToman(summary.cashBalance),
                "موجودی حساب‌های بانکی" to PersianDate.formatToman(summary.bankBalance),
                "ارزش موجودی انبار" to PersianDate.formatToman(summary.inventoryValue)
            )
            var y = 174f
            rows.forEachIndexed { i, pair ->
                val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 36f)
                rounded(canvas, rect, if (i % 2 == 0) Color.WHITE else cream2)
                rtl(
                    canvas, pair.first, PAGE_WIDTH - MARGIN - 12f, y + 11f, 245f,
                    textPaint(context, 9f, ink, true), 1
                )
                rtl(
                    canvas, pair.second, MARGIN + 250f, y + 11f, 245f,
                    textPaint(context, 9f, burgundy, true), 1,
                    Layout.Alignment.ALIGN_OPPOSITE
                )
                y += 42f
            }
            val net = summary.totalLiquidBalance + summary.totalCustomerReceivables +
                summary.inventoryValue - summary.totalSupplierPayables
            val netRect = RectF(MARGIN, y + 4f, PAGE_WIDTH - MARGIN, y + 62f)
            rounded(canvas, netRect, burgundy)
            centered(
                canvas, "خالص وضعیت مالی", PAGE_WIDTH / 2f, y + 22f,
                textPaint(context, 10f, Color.WHITE, true, Paint.Align.CENTER)
            )
            centered(
                canvas, PersianDate.formatToman(net), PAGE_WIDTH / 2f, y + 44f,
                textPaint(context, 14f, goldLight, true, Paint.Align.CENTER)
            )
            val footerY = PAGE_HEIGHT - 34f
            canvas.drawRect(
                0f, footerY, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = burgundyDark }
            )
            centered(
                canvas, "$SLOGAN  |  ${PersianDate.toPersianDigits(settings.phone)}",
                PAGE_WIDTH / 2f, footerY + 18f,
                textPaint(context, 8.5f, goldLight, true, Paint.Align.CENTER)
            )
            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, chooserTitle)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
        val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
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
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
        manager.print(jobName, adapter, attributes)
    }
}
