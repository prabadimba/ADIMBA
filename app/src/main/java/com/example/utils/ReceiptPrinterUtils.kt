package com.example.utils

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.data.model.InvoicePaperSize
import com.example.data.model.PaymentMethod
import com.example.data.model.StoreProfileEntity
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionWithItems
import com.example.data.model.UserRole
import java.io.FileOutputStream

fun printInvoiceReceipt(
    context: Context,
    txWithItems: TransactionWithItems,
    storeProfile: StoreProfileEntity,
    paperSize: InvoicePaperSize,
) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val tx = txWithItems.transaction
    val jobName = "ADIMBA_Nota_${tx.receiptNumber}"

    // PostScript points (1/72 inch): A6 = 298x420, A5 = 420x595
    val (pageW, pageH, mediaSize) = when (paperSize) {
        InvoicePaperSize.A6 -> Triple(
            298,
            420,
            PrintAttributes.MediaSize.ISO_A6,
        )
        InvoicePaperSize.A5 -> Triple(
            420,
            595,
            PrintAttributes.MediaSize.ISO_A5,
        )
    }

    val attributes = PrintAttributes.Builder()
        .setMediaSize(mediaSize)
        .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
        .build()

    printManager.print(
        jobName,
        object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                val doc = PdfDocument()
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
                    val page = doc.startPage(pageInfo)
                    drawReceiptOnCanvas(page.canvas, pageW.toFloat(), pageH.toFloat(), txWithItems, storeProfile)
                    doc.finishPage(page)

                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                } finally {
                    doc.close()
                }
            }
        },
        attributes,
    )
}

private fun drawReceiptOnCanvas(
    canvas: Canvas,
    width: Float,
    height: Float,
    txWithItems: TransactionWithItems,
    profile: StoreProfileEntity,
) {
    val tx = txWithItems.transaction
    val scale = width / 298f
    val margin = 14f * scale
    val contentW = width - margin * 2f

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 11.5f * scale
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 7.5f * scale
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        textSize = 7f * scale
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 7f * scale
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    }
    val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 7.5f * scale
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val linePaint = Paint().apply {
        color = Color.BLACK
        strokeWidth = 0.8f * scale
        style = Paint.Style.STROKE
    }
    val thinLinePaint = Paint().apply {
        color = Color.LTGRAY
        strokeWidth = 0.5f * scale
        style = Paint.Style.STROKE
    }
    val headerFillPaint = Paint().apply {
        color = Color.rgb(232, 238, 245)
        style = Paint.Style.FILL
    }

    var y = margin + 10f * scale

    // Store Header + NOTA badge
    val notaBoxW = 36f * scale
    val notaBoxH = 14f * scale
    val notaRect = Rect(
        (width - margin - notaBoxW).toInt(),
        (y - 10f * scale).toInt(),
        (width - margin).toInt(),
        (y - 10f * scale + notaBoxH).toInt(),
    )
    canvas.drawRect(notaRect, headerFillPaint)
    canvas.drawRect(notaRect, linePaint)
    val notaLabelW = boldPaint.measureText("NOTA")
    canvas.drawText("NOTA", notaRect.centerX() - notaLabelW / 2f, notaRect.centerY() + 2.5f * scale, boldPaint)

    canvas.drawText(profile.storeName.uppercase(), margin, y, titlePaint)
    y += 10f * scale
    if (profile.storeAddress.isNotBlank()) {
        canvas.drawText(profile.storeAddress, margin, y, bodyPaint)
        y += 9f * scale
    }
    val cashier = tx.cashierName.ifBlank {
        profile.activeUserName.ifBlank { UserRole.fromName(profile.activeRole).label }
    }
    val telpCashier = if (profile.storePhone.isNotBlank()) {
        "Telp: ${profile.storePhone} | Kasir: $cashier"
    } else {
        "Kasir: $cashier"
    }
    canvas.drawText(telpCashier, margin, y, bodyPaint)
    y += 6f * scale

    canvas.drawLine(margin, y, width - margin, y, linePaint)
    y += 11f * scale

    // Metadata
    canvas.drawText("No: ${tx.receiptNumber}", margin, y, monoBoldPaint)
    val dateStr = formatDateTime(tx.createdAt)
    canvas.drawText(dateStr, width - margin - bodyPaint.measureText(dateStr), y, bodyPaint)
    y += 10f * scale

    canvas.drawText("Pelanggan: ${tx.customerName}", margin, y, boldPaint)
    val payStr = PaymentMethod.displayLabelFor(tx.paymentMethod)
    canvas.drawText(payStr, width - margin - boldPaint.measureText(payStr), y, boldPaint)
    y += 8f * scale

    // 4-column table
    val colItemEnd = margin + contentW * 0.48f
    val colQtyEnd = margin + contentW * 0.59f
    val colPriceEnd = margin + contentW * 0.78f
    val tableTop = y
    val rowH = 14f * scale

    canvas.drawRect(margin, tableTop, width - margin, tableTop + rowH, headerFillPaint)
    canvas.drawText("Nama Barang", margin + 3f * scale, tableTop + 10f * scale, boldPaint)
    canvas.drawText("Qty", colItemEnd + 4f * scale, tableTop + 10f * scale, boldPaint)
    val hPrice = "Harga"
    canvas.drawText(hPrice, colPriceEnd - 3f * scale - boldPaint.measureText(hPrice), tableTop + 10f * scale, boldPaint)
    val hTot = "Total"
    canvas.drawText(hTot, width - margin - 3f * scale - boldPaint.measureText(hTot), tableTop + 10f * scale, boldPaint)

    y = tableTop + rowH
    for (item in txWithItems.items) {
        canvas.drawLine(margin, y, width - margin, y, thinLinePaint)
        val label = "${item.productName} (${item.unitName})"
        val clipped = if (label.length > 26) label.take(24) + "…" else label
        canvas.drawText(clipped, margin + 3f * scale, y + 10f * scale, bodyPaint)

        val qtyText = item.quantity.toString()
        val qtyCenter = (colItemEnd + colQtyEnd) / 2f
        canvas.drawText(qtyText, qtyCenter - monoPaint.measureText(qtyText) / 2f, y + 10f * scale, monoPaint)

        val pText = formatCompactNumber(item.unitPrice)
        canvas.drawText(pText, colPriceEnd - 3f * scale - monoPaint.measureText(pText), y + 10f * scale, monoPaint)

        val tText = formatCompactNumber(item.lineTotal)
        canvas.drawText(tText, width - margin - 3f * scale - monoBoldPaint.measureText(tText), y + 10f * scale, monoBoldPaint)
        y += rowH
    }
    canvas.drawRect(margin, tableTop, width - margin, y, linePaint)
    canvas.drawLine(colItemEnd, tableTop, colItemEnd, y, thinLinePaint)
    canvas.drawLine(colQtyEnd, tableTop, colQtyEnd, y, thinLinePaint)
    canvas.drawLine(colPriceEnd, tableTop, colPriceEnd, y, thinLinePaint)
    y += 12f * scale

    // Totals
    canvas.drawText("Subtotal", margin, y, bodyPaint)
    val subStr = formatRupiah(tx.subtotal)
    canvas.drawText(subStr, width - margin - monoPaint.measureText(subStr), y, monoPaint)
    y += 10f * scale

    if (tx.discountAmount > 0) {
        canvas.drawText("Diskon", margin, y, bodyPaint)
        val discStr = "-${formatRupiah(tx.discountAmount)}"
        canvas.drawText(discStr, width - margin - monoPaint.measureText(discStr), y, monoPaint)
        y += 10f * scale
    }

    val totalBoxH = 18f * scale
    canvas.drawRect(margin, y, width - margin, y + totalBoxH, headerFillPaint)
    canvas.drawRect(margin, y, width - margin, y + totalBoxH, linePaint)
    val status = TransactionStatus.fromName(tx.status)
    val totalLabel = if (status == TransactionStatus.UNPAID) "TOTAL KASBON" else "TOTAL BAYAR"
    canvas.drawText(totalLabel, margin + 5f * scale, y + 12f * scale, boldPaint)
    val totValStr = formatRupiah(tx.totalAmount)
    canvas.drawText(totValStr, width - margin - 5f * scale - monoBoldPaint.measureText(totValStr), y + 12f * scale, monoBoldPaint)
    y += totalBoxH + 10f * scale

    if (PaymentMethod.fromName(tx.paymentMethod) == PaymentMethod.TUNAI && status == TransactionStatus.COMPLETED) {
        canvas.drawText("Diterima: ${formatRupiah(tx.amountReceived)}", margin, y, bodyPaint)
        val kStr = "Kembalian: ${formatRupiah(tx.changeAmount)}"
        canvas.drawText(kStr, width - margin - bodyPaint.measureText(kStr), y, bodyPaint)
        y += 12f * scale
    }

    // Footer
    canvas.drawLine(margin, y, width - margin, y, thinLinePaint)
    y += 10f * scale
    canvas.drawText(profile.receiptFooter, margin, y, boldPaint)
    val brandText = "ADIMBA POS"
    canvas.drawText(brandText, width - margin - bodyPaint.measureText(brandText), y, bodyPaint)

    // Diagonal Watermark if UNPAID or VOIDED
    if (status == TransactionStatus.UNPAID || status == TransactionStatus.VOIDED) {
        val wmText = if (status == TransactionStatus.UNPAID) "BELUM BAYAR / KASBON" else "DIBATALKAN"
        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(70, 220, 38, 38)
            textSize = 20f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        canvas.rotate(-26f, width / 2f, height / 2f)
        canvas.drawText(wmText, width / 2f, height / 2f, wmPaint)
        canvas.restore()
    }
}
