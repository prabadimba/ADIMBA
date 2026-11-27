package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.local.entity.PaymentMethods
import com.example.data.local.entity.StoreProfileEntity
import com.example.data.local.entity.TransactionItemEntity
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionWithItems
import com.example.data.local.entity.UserRole
import java.io.FileOutputStream

enum class InvoicePaperSize(
    val label: String,
    val subtitle: String,
    val mediaSize: PrintAttributes.MediaSize
) {
    A6("A6", "105 × 148 mm", PrintAttributes.MediaSize.ISO_A6),
    A5("A5", "148 × 210 mm", PrintAttributes.MediaSize.ISO_A5)
}

object InvoicePrintHelper {

    fun printInvoice(
        context: Context,
        transactionWithItems: TransactionWithItems,
        storeProfile: StoreProfileEntity,
        paperSize: InvoicePaperSize
    ): Boolean {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return false

        val jobName = "ADIMBA_Nota_${transactionWithItems.transaction.receiptNumber}_${paperSize.label}"
        val attributes = PrintAttributes.Builder()
            .setMediaSize(paperSize.mediaSize)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()

        val adapter = InvoicePrintDocumentAdapter(
            context = context,
            transactionWithItems = transactionWithItems,
            storeProfile = storeProfile,
            requestedPaperSize = paperSize
        )
        printManager.print(jobName, adapter, attributes)
        return true
    }
}

private class InvoicePrintDocumentAdapter(
    private val context: Context,
    private val transactionWithItems: TransactionWithItems,
    private val storeProfile: StoreProfileEntity,
    private val requestedPaperSize: InvoicePaperSize
) : PrintDocumentAdapter() {

    private var printAttributes: PrintAttributes = PrintAttributes.Builder()
        .setMediaSize(requestedPaperSize.mediaSize)
        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
        .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
        .build()

    private var paginatedItems: List<List<TransactionItemEntity>> = emptyList()

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }

        val resolvedMediaSize = newAttributes.mediaSize ?: requestedPaperSize.mediaSize
        printAttributes = PrintAttributes.Builder()
            .setMediaSize(resolvedMediaSize)
            .setMinMargins(newAttributes.minMargins ?: PrintAttributes.Margins.NO_MARGINS)
            .setResolution(
                newAttributes.resolution ?: PrintAttributes.Resolution("pdf", "pdf", 300, 300)
            )
            .setColorMode(newAttributes.colorMode)
            .build()

        val probeDoc = PrintedPdfDocument(context, printAttributes)
        val pageWidth = probeDoc.pageWidth.toFloat()
        val pageHeight = probeDoc.pageHeight.toFloat()
        probeDoc.close()

        paginatedItems = paginateItems(pageWidth, pageHeight)

        val info = PrintDocumentInfo.Builder(
            "Nota_${transactionWithItems.transaction.receiptNumber}_${requestedPaperSize.label}.pdf"
        )
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(paginatedItems.size.coerceAtLeast(1))
            .build()

        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        val pdfDocument = PrintedPdfDocument(context, printAttributes)
        try {
            val totalPages = paginatedItems.size.coerceAtLeast(1)
            for (pageIndex in 0 until totalPages) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    pdfDocument.close()
                    return
                }
                if (isPageInRange(pageIndex, pages)) {
                    val page = pdfDocument.startPage(pageIndex)
                    drawInvoicePage(
                        canvas = page.canvas,
                        pageWidth = page.info.pageWidth.toFloat(),
                        pageHeight = page.info.pageHeight.toFloat(),
                        pageIndex = pageIndex,
                        totalPages = totalPages,
                        itemsOnPage = paginatedItems.getOrElse(pageIndex) { emptyList() }
                    )
                    pdfDocument.finishPage(page)
                }
            }

            FileOutputStream(destination.fileDescriptor).use { out ->
                pdfDocument.writeTo(out)
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(e.message)
        } finally {
            pdfDocument.close()
        }
    }

    private fun isPageInRange(pageIndex: Int, ranges: Array<out PageRange>): Boolean {
        for (range in ranges) {
            if (pageIndex >= range.start && pageIndex <= range.end) {
                return true
            }
        }
        return false
    }

    private fun paginateItems(pageWidth: Float, pageHeight: Float): List<List<TransactionItemEntity>> {
        val items = transactionWithItems.items
        if (items.isEmpty()) return listOf(emptyList())

        val baseMetrics = InvoiceLayoutMetrics.forPage(pageWidth, pageHeight)
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = baseMetrics.tableBodySize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val pages = mutableListOf<List<TransactionItemEntity>>()
        var currentPageItems = mutableListOf<TransactionItemEntity>()

        for ((idx, item) in items.withIndex()) {
            val candidateItems = currentPageItems + item
            val candidateMetrics = InvoiceLayoutMetrics.forPage(pageWidth, pageHeight, candidateItems)
            val isLastOverall = idx == items.lastIndex
            val bottomLimit = if (isLastOverall) {
                pageHeight - candidateMetrics.margin - candidateMetrics.summaryBlockHeight - candidateMetrics.footerBlockHeight
            } else {
                pageHeight - candidateMetrics.margin - candidateMetrics.footerBlockHeight
            }

            val totalRowsHeight = candidateItems.sumOf { candidate ->
                measureItemRowHeight(candidate, candidateMetrics, namePaint).toDouble()
            }.toFloat()
            val candidateEndY = candidateMetrics.firstPageTableTopY + totalRowsHeight

            if (candidateEndY > bottomLimit && currentPageItems.isNotEmpty()) {
                pages.add(currentPageItems)
                currentPageItems = mutableListOf(item)
            } else {
                currentPageItems.add(item)
            }
        }

        val finalMetrics = InvoiceLayoutMetrics.forPage(pageWidth, pageHeight, currentPageItems)
        val finalBottomLimit = pageHeight - finalMetrics.margin - finalMetrics.summaryBlockHeight - finalMetrics.footerBlockHeight
        val finalRowsHeight = currentPageItems.sumOf { rowItem ->
            measureItemRowHeight(rowItem, finalMetrics, namePaint).toDouble()
        }.toFloat()
        val finalEndY = finalMetrics.firstPageTableTopY + finalRowsHeight
        if (finalEndY > finalBottomLimit && currentPageItems.isNotEmpty()) {
            val overflowCheck = finalEndY - finalBottomLimit
            if (overflowCheck > 12f) {
                pages.add(currentPageItems)
                pages.add(emptyList())
                return pages
            }
        }

        pages.add(currentPageItems)
        return pages
    }

    private fun buildNameStaticLayout(
        title: String,
        namePaint: TextPaint,
        widthPx: Int
    ): StaticLayout {
        return StaticLayout.Builder.obtain(
            title,
            0,
            title.length,
            namePaint,
            widthPx.coerceAtLeast(40)
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .setLineSpacing(2f, 1.08f)
            .build()
    }

    private fun measureItemRowHeight(
        item: TransactionItemEntity,
        metrics: InvoiceLayoutMetrics,
        namePaint: TextPaint
    ): Float {
        val displayTitle = "${item.productName} (${item.unitName})"
        val layout = buildNameStaticLayout(
            title = displayTitle,
            namePaint = namePaint,
            widthPx = metrics.colNameWidth.toInt()
        )
        return (layout.height + metrics.rowVerticalPadding * 2f).coerceAtLeast(metrics.minRowHeight)
    }

    private fun drawInvoicePage(
        canvas: Canvas,
        pageWidth: Float,
        pageHeight: Float,
        pageIndex: Int,
        totalPages: Int,
        itemsOnPage: List<TransactionItemEntity>
    ) {
        canvas.drawColor(Color.WHITE)
        val m = InvoiceLayoutMetrics.forPage(pageWidth, pageHeight, itemsOnPage)
        val tx = transactionWithItems.transaction
        val isLastPage = pageIndex == totalPages - 1
        val isUnpaidKasbon = tx.status == TransactionStatus.UNPAID

        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val regularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = m.borderWidth
            style = Paint.Style.STROKE
        }
        val thinLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            strokeWidth = 0.75f
            style = Paint.Style.STROKE
        }
        val headerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(232, 236, 242)
            style = Paint.Style.FILL
        }

        var y = m.margin

        // 1. Header Store Identity + NOTA Badge
        boldPaint.textSize = m.storeNameSize
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(storeProfile.storeName.uppercase(), m.margin, y + m.storeNameSize, boldPaint)

        boldPaint.textSize = m.invoiceBadgeSize
        boldPaint.textAlign = Paint.Align.RIGHT
        val badgeText = if (totalPages > 1) "NOTA (${pageIndex + 1}/$totalPages)" else "NOTA"
        canvas.drawText(badgeText, pageWidth - m.margin, y + m.storeNameSize, boldPaint)
        y += m.storeNameSize + 4f

        regularPaint.textSize = m.metaTextSize
        regularPaint.textAlign = Paint.Align.LEFT
        if (storeProfile.storeAddress.isNotBlank()) {
            canvas.drawText(storeProfile.storeAddress, m.margin, y + m.metaTextSize, regularPaint)
            y += m.metaTextSize + 3f
        }
        val resolvedCashierName = tx.cashierName.ifBlank {
            storeProfile.activeUserName.ifBlank { UserRole.fromStorageKey(storeProfile.activeRole).label }
        }
        boldPaint.textSize = m.metaTextSize
        if (storeProfile.storePhone.isNotBlank()) {
            boldPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("Telp: ${storeProfile.storePhone}", m.margin, y + m.metaTextSize, boldPaint)
        }
        boldPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Kasir: $resolvedCashierName", pageWidth - m.margin, y + m.metaTextSize, boldPaint)
        y += m.metaTextSize + 4f

        y += 4f
        canvas.drawLine(m.margin, y, pageWidth - m.margin, y, linePaint)
        y += 8f

        // 2. Metadata Block shown on EVERY page (Hal 1, 2, 3, 4, ...)
        val leftX = m.margin
        val rightX = pageWidth - m.margin
        val labelColOffset = m.metaLabelOffset

        boldPaint.textSize = m.metaTextSize
        regularPaint.textSize = m.metaTextSize

        // Row 1: No. Nota & Tanggal/Waktu
        regularPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("No. Nota", leftX, y + m.metaTextSize, regularPaint)
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(": ${tx.receiptNumber}", leftX + labelColOffset, y + m.metaTextSize, boldPaint)

        boldPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(CurrencyFormatter.formatDateTime(tx.createdAt), rightX, y + m.metaTextSize, boldPaint)
        y += m.metaTextSize + 5f

        // Row 2: Pelanggan & Metode Bayar
        regularPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("Pelanggan", leftX, y + m.metaTextSize, regularPaint)
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(": ${tx.customerName}", leftX + labelColOffset, y + m.metaTextSize, boldPaint)

        boldPaint.textAlign = Paint.Align.RIGHT
        val methodLabel = PaymentMethods.displayLabel(tx.paymentMethod)
        canvas.drawText(methodLabel, rightX, y + m.metaTextSize, boldPaint)
        y += m.metaTextSize + 10f

        // 3. Columnar Table Header (Nama Barang | Qty | Harga | Total)
        if (itemsOnPage.isNotEmpty()) {
            val tableLeft = m.margin
            val tableRight = pageWidth - m.margin
            val tableHeaderRect = RectF(tableLeft, y, tableRight, y + m.tableHeaderHeight)
            canvas.drawRect(tableHeaderRect, headerFillPaint)
            canvas.drawRect(tableHeaderRect, linePaint)

            val headerBaseline = y + (m.tableHeaderHeight + m.tableHeaderTextSize) / 2f - 2f
            boldPaint.textSize = m.tableHeaderTextSize

            boldPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("Nama Barang", m.colNameX, headerBaseline, boldPaint)

            boldPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("Qty", m.colQtyCenterX, headerBaseline, boldPaint)
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("Harga", m.colPriceRightX, headerBaseline, boldPaint)
            canvas.drawText("Total", m.colTotalRightX, headerBaseline, boldPaint)

            canvas.drawLine(m.sep1X, y, m.sep1X, y + m.tableHeaderHeight, thinLinePaint)
            canvas.drawLine(m.sep2X, y, m.sep2X, y + m.tableHeaderHeight, thinLinePaint)
            canvas.drawLine(m.sep3X, y, m.sep3X, y + m.tableHeaderHeight, thinLinePaint)

            y += m.tableHeaderHeight

            val nameTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = m.tableBodySize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }

            for (item in itemsOnPage) {
                val displayTitle = "${item.productName} (${item.unitName})"
                val layout = buildNameStaticLayout(
                    title = displayTitle,
                    namePaint = nameTextPaint,
                    widthPx = m.colNameWidth.toInt()
                )

                val rowHeight = (layout.height + m.rowVerticalPadding * 2f).coerceAtLeast(m.minRowHeight)

                canvas.save()
                canvas.translate(m.colNameX, y + m.rowVerticalPadding)
                layout.draw(canvas)
                canvas.restore()

                val numBaseline = y + m.rowVerticalPadding + m.tableBodySize

                boldPaint.textSize = m.tableBodySize
                boldPaint.textAlign = Paint.Align.CENTER
                canvas.drawText("${item.quantity}", m.colQtyCenterX, numBaseline, boldPaint)

                boldPaint.textSize = m.tableBodySize
                boldPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(
                    CurrencyFormatter.formatCompactNumber(item.unitPrice),
                    m.colPriceRightX,
                    numBaseline,
                    boldPaint
                )

                boldPaint.textSize = m.tableBodySize
                boldPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(
                    CurrencyFormatter.formatCompactNumber(item.lineTotal),
                    m.colTotalRightX,
                    numBaseline,
                    boldPaint
                )

                canvas.drawLine(tableLeft, y, tableLeft, y + rowHeight, thinLinePaint)
                canvas.drawLine(m.sep1X, y, m.sep1X, y + rowHeight, thinLinePaint)
                canvas.drawLine(m.sep2X, y, m.sep2X, y + rowHeight, thinLinePaint)
                canvas.drawLine(m.sep3X, y, m.sep3X, y + rowHeight, thinLinePaint)
                canvas.drawLine(tableRight, y, tableRight, y + rowHeight, thinLinePaint)
                canvas.drawLine(tableLeft, y + rowHeight, tableRight, y + rowHeight, thinLinePaint)

                y += rowHeight
            }
        }

        // 4. Totals Box on Last Page
        if (isLastPage) {
            y += 10f
            val boxLeft = m.margin
            val boxRight = pageWidth - m.margin
            val labelX = boxLeft + 8f
            val valueX = boxRight - 8f

            boldPaint.textSize = m.summaryLineSize
            boldPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("Subtotal", labelX, y + m.summaryLineSize, boldPaint)
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(CurrencyFormatter.formatRupiah(tx.subtotal), valueX, y + m.summaryLineSize, boldPaint)
            y += m.summaryLineSize + 6f

            if (tx.discountAmount > 0L) {
                boldPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("Diskon", labelX, y + m.summaryLineSize, boldPaint)
                boldPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("-${CurrencyFormatter.formatRupiah(tx.discountAmount)}", valueX, y + m.summaryLineSize, boldPaint)
                y += m.summaryLineSize + 6f
            }

            val totalBoxHeight = m.totalHeroSize + 14f
            val totalRect = RectF(boxLeft, y, boxRight, y + totalBoxHeight)
            canvas.drawRect(totalRect, headerFillPaint)
            canvas.drawRect(totalRect, linePaint)

            val totalBaseline = y + (totalBoxHeight + m.totalHeroSize) / 2f - 2f
            boldPaint.textSize = m.totalHeroSize
            boldPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(
                if (tx.status == TransactionStatus.UNPAID) "TOTAL KASBON" else "TOTAL BAYAR",
                labelX,
                totalBaseline,
                boldPaint
            )
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(CurrencyFormatter.formatRupiah(tx.totalAmount), valueX, totalBaseline, boldPaint)
        }

        // 5. Footer at bottom of page
        val footerY = pageHeight - m.margin - 4f
        canvas.drawLine(m.margin, footerY - m.metaTextSize - 6f, pageWidth - m.margin, footerY - m.metaTextSize - 6f, thinLinePaint)
        boldPaint.textSize = m.metaTextSize
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(storeProfile.receiptFooter, m.margin, footerY, boldPaint)

        regularPaint.textSize = m.footerPageInfoSize
        regularPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Hal. ${pageIndex + 1}/$totalPages • ADIMBA POS", pageWidth - m.margin, footerY, regularPaint)

        // 6. Red Watermark across every page when transaction is Kasbon / Belum Bayar
        if (isUnpaidKasbon) {
            drawUnpaidKasbonWatermark(canvas, pageWidth, pageHeight)
        }
    }

    private fun drawUnpaidKasbonWatermark(
        canvas: Canvas,
        pageWidth: Float,
        pageHeight: Float
    ) {
        val isCompactA6 = pageWidth < 360f
        val watermarkTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 211, 47, 47)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (isCompactA6) 30f else 44f
            textAlign = Paint.Align.CENTER
        }
        val subWatermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(56, 211, 47, 47)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (isCompactA6) 18f else 26f
            textAlign = Paint.Align.CENTER
        }
        val boxStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(52, 211, 47, 47)
            style = Paint.Style.STROKE
            strokeWidth = if (isCompactA6) 2.5f else 3.5f
        }

        val cx = pageWidth / 2f
        val cy = pageHeight / 2f
        val boxW = pageWidth * 0.72f
        val boxH = if (isCompactA6) 72f else 102f

        canvas.save()
        canvas.rotate(-28f, cx, cy)
        val rect = RectF(cx - boxW / 2f, cy - boxH / 2f, cx + boxW / 2f, cy + boxH / 2f)
        canvas.drawRoundRect(rect, 12f, 12f, boxStrokePaint)
        canvas.drawText("BELUM BAYAR", cx, cy + (if (isCompactA6) 2f else 4f), watermarkTextPaint)
        canvas.drawText("KASBON", cx, cy + (if (isCompactA6) 24f else 34f), subWatermarkPaint)
        canvas.restore()
    }
}

internal data class InvoiceLayoutMetrics(
    val margin: Float,
    val borderWidth: Float,
    val storeNameSize: Float,
    val invoiceBadgeSize: Float,
    val metaTextSize: Float,
    val metaLabelOffset: Float,
    val tableHeaderHeight: Float,
    val tableHeaderTextSize: Float,
    val tableBodySize: Float,
    val rowVerticalPadding: Float,
    val minRowHeight: Float,
    val summaryLineSize: Float,
    val totalHeroSize: Float,
    val footerPageInfoSize: Float,
    val colNameX: Float,
    val colNameWidth: Float,
    val sep1X: Float,
    val colQtyCenterX: Float,
    val sep2X: Float,
    val colPriceRightX: Float,
    val sep3X: Float,
    val colTotalRightX: Float,
    val firstPageTableTopY: Float,
    val continuationTableTopY: Float,
    val summaryBlockHeight: Float,
    val footerBlockHeight: Float,
    val qtyColWidth: Float,
    val priceColWidth: Float,
    val totalColWidth: Float
) {
    companion object {
        private val boldSansTypeface: Typeface by lazy {
            Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val cachedMeasurePaint: Paint by lazy {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldSansTypeface
            }
        }

        fun forPage(
            pageWidth: Float,
            pageHeight: Float,
            itemsOnPage: List<TransactionItemEntity> = emptyList()
        ): InvoiceLayoutMetrics {
            val isCompactA6 = pageWidth < 360f
            val margin = if (isCompactA6) 14f else 22f
            val contentWidth = (pageWidth - margin * 2f).coerceAtLeast(180f)

            val storeSize = if (isCompactA6) 12f else 17f
            val badgeSize = if (isCompactA6) 10.5f else 14f
            val metaSize = if (isCompactA6) 8f else 10.5f
            val footerPageSize = if (isCompactA6) 7f else 9.5f
            val tblHeadSize = if (isCompactA6) 10f else 12.5f
            val tblBodySize = if (isCompactA6) 10f else 12.5f
            val tblHeadHeight = if (isCompactA6) 24f else 28f

            val measurePaint = cachedMeasurePaint
            measurePaint.textSize = tblHeadSize
            val qtyHeaderW = measurePaint.measureText("Qty")
            val priceHeaderW = measurePaint.measureText("Harga")
            val totalHeaderW = measurePaint.measureText("Total")

            measurePaint.textSize = tblBodySize
            var maxQtyBodyW = 0f
            var maxPriceBodyW = 0f
            var maxTotalBodyW = 0f
            for (item in itemsOnPage) {
                val qw = measurePaint.measureText(item.quantity.toString())
                if (qw > maxQtyBodyW) maxQtyBodyW = qw
                val pw = measurePaint.measureText(CurrencyFormatter.formatCompactNumber(item.unitPrice))
                if (pw > maxPriceBodyW) maxPriceBodyW = pw
                val tw = measurePaint.measureText(CurrencyFormatter.formatCompactNumber(item.lineTotal))
                if (tw > maxTotalBodyW) maxTotalBodyW = tw
            }

            val cellHorizontalPadding = if (isCompactA6) 10f else 12f
            val rawQtyW = maxOf(qtyHeaderW, maxQtyBodyW) + cellHorizontalPadding
            val rawPriceW = maxOf(priceHeaderW, maxPriceBodyW) + cellHorizontalPadding
            val rawTotalW = maxOf(totalHeaderW, maxTotalBodyW) + cellHorizontalPadding

            val minNameColW = contentWidth * 0.34f
            val maxNumericWidthSum = (contentWidth - minNameColW).coerceAtLeast(96f)
            val rawNumericSum = rawQtyW + rawPriceW + rawTotalW
            val scale = if (rawNumericSum > maxNumericWidthSum && rawNumericSum > 0f) {
                maxNumericWidthSum / rawNumericSum
            } else {
                1f
            }

            val qtyColW = rawQtyW * scale
            val priceColW = rawPriceW * scale
            val totalColW = rawTotalW * scale
            val nameColW = (contentWidth - qtyColW - priceColW - totalColW).coerceAtLeast(minNameColW)

            val sep1 = margin + nameColW
            val sep2 = sep1 + qtyColW
            val sep3 = sep2 + priceColW

            val tableStartY = margin + storeSize + (metaSize + 4f) * 4f + 38f + tblHeadHeight

            return InvoiceLayoutMetrics(
                margin = margin,
                borderWidth = 1.25f,
                storeNameSize = storeSize,
                invoiceBadgeSize = badgeSize,
                metaTextSize = metaSize,
                metaLabelOffset = if (isCompactA6) 46f else 58f,
                tableHeaderHeight = tblHeadHeight,
                tableHeaderTextSize = tblHeadSize,
                tableBodySize = tblBodySize,
                rowVerticalPadding = if (isCompactA6) 4.5f else 5.5f,
                minRowHeight = if (isCompactA6) 22f else 26f,
                summaryLineSize = if (isCompactA6) 9.5f else 12f,
                totalHeroSize = if (isCompactA6) 12f else 16f,
                footerPageInfoSize = footerPageSize,
                colNameX = margin + 4f,
                colNameWidth = (nameColW - 8f).coerceAtLeast(40f),
                sep1X = sep1,
                colQtyCenterX = (sep1 + sep2) / 2f,
                sep2X = sep2,
                colPriceRightX = sep3 - 4f,
                sep3X = sep3,
                colTotalRightX = margin + contentWidth - 4f,
                firstPageTableTopY = tableStartY,
                continuationTableTopY = tableStartY,
                summaryBlockHeight = if (isCompactA6) 76f else 92f,
                footerBlockHeight = if (isCompactA6) 24f else 28f,
                qtyColWidth = qtyColW,
                priceColWidth = priceColW,
                totalColWidth = totalColW
            )
        }
    }
}
