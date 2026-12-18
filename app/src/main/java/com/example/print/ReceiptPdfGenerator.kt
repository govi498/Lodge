package com.example.print

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
import android.print.pdf.PrintedPdfDocument
import androidx.core.content.FileProvider
import com.example.domain.TaxCalculator
import com.example.model.Invoice
import com.example.model.LodgeSettings
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.TaxMode
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object ReceiptPdfGenerator {

    // ISO A4 in PostScript points (1/72 inch): 210mm x 297mm = 595 x 842 pt
    const val A4_WIDTH_PT = 595
    const val A4_HEIGHT_PT = 842
    private const val SAFE_MARGIN_PT = 38f

    fun printReceipt(
        context: Context,
        invoice: Invoice,
        settings: LodgeSettings
    ): Result<Unit> {
        return try {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: return Result.failure(IllegalStateException("Print service is unavailable on this device."))
            val lodge = invoice.lodgeNameSnapshot.ifBlank { settings.lodgeName.ifBlank { "Hotel Orange" } }
            val jobName = "${lodge}_A4_${invoice.invoiceNumber}"
            val adapter = HotelOrangeA4PrintAdapter(context, invoice, settings)
            val attributes = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
            printManager.print(jobName, adapter, attributes)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareReceiptPdf(
        context: Context,
        invoice: Invoice,
        settings: LodgeSettings
    ): Result<Unit> {
        return try {
            val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val safeNum = invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(receiptsDir, "HotelOrange_A4_Bill_$safeNum.pdf")

            val pdf = PdfDocument()
            renderInvoicePages(pdf, A4_WIDTH_PT, A4_HEIGHT_PT, invoice, settings)
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val lodge = invoice.lodgeNameSnapshot.ifBlank { settings.lodgeName.ifBlank { "Hotel Orange" } }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$lodge A4 Bill ${invoice.invoiceNumber}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Please find attached your A4 tax bill ${invoice.invoiceNumber} from $lodge."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share A4 Bill PDF")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private class HotelOrangeA4PrintAdapter(
        private val context: Context,
        private val invoice: Invoice,
        private val settings: LodgeSettings
    ) : PrintDocumentAdapter() {

        private var pdfDocument: PrintedPdfDocument? = null
        private var pageCount = 1

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            pdfDocument?.close()
            val doc = PrintedPdfDocument(context, newAttributes)
            pdfDocument = doc

            if (cancellationSignal?.isCanceled == true) {
                doc.close()
                pdfDocument = null
                callback.onLayoutCancelled()
                return
            }

            val width = doc.pageWidth.takeIf { it > 0 } ?: A4_WIDTH_PT
            val height = doc.pageHeight.takeIf { it > 0 } ?: A4_HEIGHT_PT
            pageCount = countInvoicePages(width, height, invoice, settings)

            val safeNum = invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val info = PrintDocumentInfo.Builder("HotelOrange_A4_$safeNum.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pageCount)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            val doc = pdfDocument ?: PrintedPdfDocument(
                context,
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
            try {
                val width = doc.pageWidth.takeIf { it > 0 } ?: A4_WIDTH_PT
                val height = doc.pageHeight.takeIf { it > 0 } ?: A4_HEIGHT_PT
                renderInvoicePages(doc, width, height, invoice, settings)
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                FileOutputStream(destination.fileDescriptor).use { out ->
                    doc.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.localizedMessage ?: "Failed to generate A4 receipt PDF")
            } finally {
                doc.close()
                pdfDocument = null
            }
        }

        override fun onFinish() {
            pdfDocument?.close()
            pdfDocument = null
        }
    }

    private fun countInvoicePages(
        pageWidth: Int,
        pageHeight: Int,
        invoice: Invoice,
        settings: LodgeSettings
    ): Int {
        return processInvoicePages(
            pdfDocument = null,
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            invoice = invoice,
            settings = settings,
            knownTotalPages = 1
        )
    }

    private fun renderInvoicePages(
        pdfDocument: PdfDocument,
        pageWidth: Int,
        pageHeight: Int,
        invoice: Invoice,
        settings: LodgeSettings
    ) {
        val totalPages = countInvoicePages(pageWidth, pageHeight, invoice, settings)
        processInvoicePages(
            pdfDocument = pdfDocument,
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            invoice = invoice,
            settings = settings,
            knownTotalPages = totalPages
        )
    }

    private fun processInvoicePages(
        pdfDocument: PdfDocument?,
        pageWidth: Int,
        pageHeight: Int,
        invoice: Invoice,
        settings: LodgeSettings,
        knownTotalPages: Int
    ): Int {
        val margin = SAFE_MARGIN_PT
        val usableWidth = (pageWidth - margin * 2f).coerceAtLeast(240f)
        val footerTopY = pageHeight - 48f
        val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val stayDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val currency = invoice.currencySymbol.ifBlank { settings.currencySymbol.ifBlank { "₹" } }

        val brandOrange = Color.rgb(198, 70, 0)
        val espressoInk = Color.rgb(34, 21, 15)
        val mutedInk = Color.rgb(98, 77, 67)
        val creamTint = Color.rgb(255, 245, 236)
        val stripeTint = Color.rgb(250, 246, 242)
        val borderColor = Color.rgb(204, 180, 165)
        val paidGreen = Color.rgb(23, 114, 68)
        val pendingRed = Color.rgb(180, 42, 42)
        val partialAmber = Color.rgb(176, 88, 0)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brandOrange
            textSize = 22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val labelAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brandOrange
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = espressoInk
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = espressoInk
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = espressoInk
            textSize = 9.6f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = espressoInk
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 0.9f
        }
        val boxStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        val lodgeName = invoice.lodgeNameSnapshot.ifBlank { settings.lodgeName.ifBlank { "Hotel Orange" } }
        val footerNote = settings.footerNote.ifBlank { "Thank you for staying at Hotel Orange!" }

        var currentPageNum = 1
        var page: PdfDocument.Page? = pdfDocument?.startPage(
            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
        )
        var canvas: Canvas? = page?.canvas

        fun drawFooter(c: Canvas?, pageNum: Int) {
            if (c == null) return
            c.drawLine(margin, footerTopY - 8f, pageWidth - margin, footerTopY - 8f, linePaint)
            c.drawText(footerNote.take(68), margin, footerTopY + 8f, subtitlePaint)
            val rightFooter = "Authorized Signatory • $lodgeName  |  Page $pageNum of $knownTotalPages"
            val sigPaint = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText(rightFooter, pageWidth - margin, footerTopY + 8f, sigPaint)
        }

        fun drawPageTopAccent(c: Canvas?) {
            if (c == null) return
            // Drawn inside safe printable margin (28pt) so physical A4 printers never clip the bar
            fillPaint.color = brandOrange
            c.drawRoundRect(RectF(margin, 26f, pageWidth - margin, 32f), 3f, 3f, fillPaint)
        }

        fun drawTableHeader(c: Canvas?, startY: Float): Float {
            if (c != null) {
                fillPaint.color = espressoInk
                c.drawRoundRect(RectF(margin, startY, pageWidth - margin, startY + 24f), 4f, 4f, fillPaint)
                val thPaint = Paint(bodyPaint).apply {
                    color = Color.WHITE
                    textSize = 9.0f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
                c.drawText("#", margin + 8f, startY + 15.5f, thPaint)
                c.drawText("DESCRIPTION", margin + 28f, startY + 15.5f, thPaint)
                c.drawText("QTY", margin + usableWidth * 0.63f, startY + 15.5f, thRight)
                c.drawText("RATE", margin + usableWidth * 0.80f, startY + 15.5f, thRight)
                c.drawText("AMOUNT", pageWidth - margin - 8f, startY + 15.5f, thRight)
            }
            return startY + 28f
        }

        fun startContinuationPage(): Float {
            drawFooter(canvas, currentPageNum)
            if (page != null) {
                pdfDocument?.finishPage(page)
            }
            currentPageNum++
            page = pdfDocument?.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
            )
            canvas = page?.canvas
            drawPageTopAccent(canvas)
            canvas?.let { c ->
                c.drawText("$lodgeName • ${invoice.invoiceNumber} (Continued)", margin, 50f, headingPaint)
                val contRight = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
                c.drawText("Guest: ${invoice.guestName}", pageWidth - margin, 50f, contRight)
            }
            return drawTableHeader(canvas, 62f)
        }

        // Page 1 Header (safe inside printable margins)
        drawPageTopAccent(canvas)

        val headerTopY = 56f
        val leftMaxWidth = usableWidth * 0.56f
        var leftY = headerTopY
        canvas?.drawText(lodgeName, margin, leftY, titlePaint)
        leftY += 16f

        val tagline = settings.tagline.ifBlank { "Boutique Lodge & Hospitality" }
        canvas?.drawText(tagline, margin, leftY, subtitlePaint)
        leftY += 13f

        val addr = invoice.lodgeAddressSnapshot.ifBlank { settings.address }
        if (addr.isNotBlank()) {
            val addrLines = wrapText(addr, subtitlePaint, leftMaxWidth, maxLines = 3)
            addrLines.forEach { line ->
                canvas?.drawText(line, margin, leftY, subtitlePaint)
                leftY += 12f
            }
        }
        val phone = invoice.lodgePhoneSnapshot.ifBlank { settings.phone }
        val gst = invoice.lodgeTaxIdSnapshot.ifBlank { settings.taxRegistrationNumber }
        val contactLine = listOfNotNull(
            phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
            gst.takeIf { it.isNotBlank() }?.let { "GST/Tax ID: $it" }
        ).joinToString("  |  ")
        if (contactLine.isNotBlank()) {
            val contactLines = wrapText(contactLine, subtitlePaint, leftMaxWidth, maxLines = 2)
            contactLines.forEach { line ->
                canvas?.drawText(line, margin, leftY, subtitlePaint)
                leftY += 12f
            }
        }
        val mapLink = invoice.lodgeMapLinkSnapshot.ifBlank { settings.mapLink }
        if (mapLink.isNotBlank()) {
            val mapLines = wrapText("Map: $mapLink", subtitlePaint, leftMaxWidth, maxLines = 2)
            mapLines.forEach { line ->
                canvas?.drawText(line, margin, leftY, subtitlePaint)
                leftY += 12f
            }
        }

        // Right-aligned Tax Invoice Header
        var rightY = headerTopY - 4f
        val rightTitlePaint = Paint(headingPaint).apply {
            textAlign = Paint.Align.RIGHT
            textSize = 13f
        }
        canvas?.drawText("TAX INVOICE & RECEIPT", pageWidth - margin, rightY, rightTitlePaint)
        rightY += 16f

        val monoRightPaint = Paint(monoPaint).apply {
            textAlign = Paint.Align.RIGHT
            color = brandOrange
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas?.drawText(invoice.invoiceNumber, pageWidth - margin, rightY, monoRightPaint)
        rightY += 14f

        val issuedDate = if (invoice.createdAtMillis > 0L) Date(invoice.createdAtMillis) else Date()
        val issuedRightPaint = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
        canvas?.drawText("Issued: ${dateFormat.format(issuedDate)}", pageWidth - margin, rightY, issuedRightPaint)
        rightY += 12f
        canvas?.drawText("Format: A4 Standard Folio", pageWidth - margin, rightY, issuedRightPaint)
        rightY += 8f

        var y = max(leftY, rightY) + 8f
        canvas?.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 14f

        // Guest & Stay Info Card (dynamic height so wrapped names/IDs never overflow)
        val col1Width = usableWidth * 0.48f - 16f
        val col2X = margin + usableWidth * 0.52f
        val col2Width = usableWidth * 0.48f - 12f

        val guestNameLines = wrapText(invoice.guestName, headingPaint, col1Width, maxLines = 2)
        val guestContact = listOfNotNull(
            invoice.guestPhone.takeIf { it.isNotBlank() },
            invoice.guestEmail.takeIf { it.isNotBlank() }
        ).joinToString(" • ").ifBlank { "Walk-in / Direct Booking" }
        val guestContactLines = wrapText(guestContact, subtitlePaint, col1Width, maxLines = 2)
        val guestTaxLines = if (invoice.guestTaxId.isNotBlank()) {
            wrapText("Guest Tax ID: ${invoice.guestTaxId}", subtitlePaint, col1Width, maxLines = 1)
        } else {
            emptyList()
        }

        val roomLabel = buildString {
            if (invoice.roomNumber.isNotBlank()) append("Room ${invoice.roomNumber} • ")
            append(invoice.roomType.ifBlank { "Room" })
            append(" (${invoice.nights} night${if (invoice.nights == 1L) "" else "s"})")
        }
        val roomLabelLines = wrapText(roomLabel, bodyPaint, col2Width, maxLines = 2)
        val stayDates = if (invoice.checkInDateMillis > 0L && invoice.checkOutDateMillis > 0L) {
            "${stayDateFormat.format(Date(invoice.checkInDateMillis))} → ${stayDateFormat.format(Date(invoice.checkOutDateMillis))}"
        } else {
            "Method: ${PaymentMethod.fromCode(invoice.paymentMethod).displayName}"
        }
        val statusEnum = PaymentStatus.fromCode(invoice.paymentStatus)
        val statusLabel = "Status: ${statusEnum.displayName.uppercase()} (${PaymentMethod.fromCode(invoice.paymentMethod).displayName})"

        val leftContentHeight = 16f + (guestNameLines.size * 14f) + (guestContactLines.size * 12f) + (guestTaxLines.size * 12f)
        val rightContentHeight = 16f + (roomLabelLines.size * 13f) + 13f + 14f
        val boxHeight = max(leftContentHeight, rightContentHeight) + 22f

        canvas?.let { c ->
            fillPaint.color = creamTint
            val infoBoxRect = RectF(margin, y, pageWidth - margin, y + boxHeight)
            c.drawRoundRect(infoBoxRect, 8f, 8f, fillPaint)
            c.drawRoundRect(infoBoxRect, 8f, 8f, boxStrokePaint)

            var boxLeftY = y + 18f
            c.drawText("GUEST DETAILS", margin + 12f, boxLeftY, labelAccentPaint)
            boxLeftY += 15f
            guestNameLines.forEach { line ->
                c.drawText(line, margin + 12f, boxLeftY, headingPaint)
                boxLeftY += 14f
            }
            guestContactLines.forEach { line ->
                c.drawText(line, margin + 12f, boxLeftY, subtitlePaint)
                boxLeftY += 12f
            }
            guestTaxLines.forEach { line ->
                c.drawText(line, margin + 12f, boxLeftY, subtitlePaint)
                boxLeftY += 12f
            }

            var boxRightY = y + 18f
            c.drawText("STAY & PAYMENT", col2X, boxRightY, labelAccentPaint)
            boxRightY += 15f
            roomLabelLines.forEach { line ->
                c.drawText(line, col2X, boxRightY, bodyPaint)
                boxRightY += 13f
            }
            c.drawText(stayDates, col2X, boxRightY, subtitlePaint)
            boxRightY += 14f
            val statusPaint = Paint(headingPaint).apply {
                textSize = 9.5f
                color = when (statusEnum) {
                    PaymentStatus.PAID -> paidGreen
                    PaymentStatus.PARTIAL -> partialAmber
                    PaymentStatus.PENDING -> pendingRed
                }
            }
            c.drawText(statusLabel, col2X, boxRightY, statusPaint)
        }

        y += boxHeight + 16f

        // Itemized Charges Table
        y = drawTableHeader(canvas, y)
        val descMaxWidth = usableWidth * 0.50f
        val monoTableRight = Paint(monoPaint).apply { textAlign = Paint.Align.RIGHT; textSize = 9.4f }

        invoice.items.forEachIndexed { index, item ->
            val descLines = wrapText(item.description.ifBlank { "Charge" }, bodyPaint, descMaxWidth, maxLines = 2)
            val rowHeight = if (descLines.size > 1) 32f else 22f

            if (y + rowHeight > footerTopY - 24f) {
                y = startContinuationPage()
            }

            canvas?.let { c ->
                if (index % 2 == 1) {
                    fillPaint.color = stripeTint
                    c.drawRect(margin, y - 3f, pageWidth - margin, y + rowHeight - 3f, fillPaint)
                }
                c.drawText("${index + 1}", margin + 8f, y + 11f, subtitlePaint)
                descLines.forEachIndexed { lineIdx, line ->
                    c.drawText(line, margin + 28f, y + 11f + (lineIdx * 12f), bodyPaint)
                }
                val qtyStr = if (item.quantity % 1.0 == 0.0) {
                    item.quantity.toInt().toString()
                } else {
                    String.format(Locale.US, "%.1f", item.quantity)
                }
                c.drawText(qtyStr, margin + usableWidth * 0.63f, y + 11f, monoTableRight)
                c.drawText(TaxCalculator.formatCurrency(currency, item.unitPrice), margin + usableWidth * 0.80f, y + 11f, monoTableRight)
                c.drawText(TaxCalculator.formatCurrency(currency, item.total), pageWidth - margin - 8f, y + 11f, monoTableRight)
                c.drawLine(margin, y + rowHeight - 3f, pageWidth - margin, y + rowHeight - 3f, Paint(linePaint).apply { alpha = 110 })
            }
            y += rowHeight
        }

        y += 14f

        // Measure required height for totals + notes block so it never overlaps A4 footer
        val notesLines = if (invoice.notes.isNotBlank()) {
            wrapText("Notes: ${invoice.notes}", subtitlePaint, usableWidth * 0.42f, maxLines = 4)
        } else {
            emptyList()
        }
        val rightSummaryRowsCount = 2 + // Subtotal, Taxable Value
            (if (invoice.discountAmount > 0.0) 1 else 0) +
            (if (invoice.taxLines.isEmpty()) 1 else invoice.taxLines.size) +
            2 // Amount Paid, Balance Due
        val rightSummaryHeight = (rightSummaryRowsCount * 17f) + 12f + 26f + 12f
        val leftSummaryHeight = 20f + (if (invoice.taxInclusive) 14f else 0f) + (notesLines.size * 12f + 8f)
        val neededSummaryHeight = max(rightSummaryHeight, leftSummaryHeight) + 10f

        if (y + neededSummaryHeight > footerTopY - 12f) {
            drawFooter(canvas, currentPageNum)
            if (page != null) {
                pdfDocument?.finishPage(page)
            }
            currentPageNum++
            page = pdfDocument?.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create()
            )
            canvas = page?.canvas
            drawPageTopAccent(canvas)
            y = 52f
            canvas?.drawText("$lodgeName • ${invoice.invoiceNumber} — Summary", margin, y, headingPaint)
            y += 18f
        }

        val summaryLeftX = margin + usableWidth * 0.48f
        val summaryRightX = pageWidth - margin - 8f
        val valueRightPaint = Paint(monoPaint).apply { textAlign = Paint.Align.RIGHT }

        canvas?.let { c ->
            val taxModeEnum = TaxMode.fromCode(invoice.taxMode)
            var leftNoteY = y + 12f
            c.drawText("Tax Mode: ${taxModeEnum.displayName}", margin + 4f, leftNoteY, headingPaint.apply { textSize = 9.5f })
            headingPaint.textSize = 10.5f
            leftNoteY += 13f
            if (invoice.taxInclusive) {
                c.drawText("(Prices inclusive of taxes)", margin + 4f, leftNoteY, subtitlePaint)
                leftNoteY += 13f
            }
            if (notesLines.isNotEmpty()) {
                leftNoteY += 6f
                notesLines.forEach { line ->
                    c.drawText(line, margin + 4f, leftNoteY, subtitlePaint)
                    leftNoteY += 12f
                }
            }
        }

        fun drawSummaryRow(label: String, value: String, bold: Boolean = false, accent: Boolean = false) {
            canvas?.let { c ->
                val lPaint = if (bold) headingPaint else bodyPaint
                val vPaint = if (bold) Paint(monoBoldPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    if (accent) color = brandOrange
                } else valueRightPaint
                c.drawText(label, summaryLeftX, y + 12f, lPaint)
                c.drawText(value, summaryRightX, y + 12f, vPaint)
            }
            y += if (bold) 22f else 17f
        }

        drawSummaryRow("Subtotal", TaxCalculator.formatCurrency(currency, invoice.subtotal))
        if (invoice.discountAmount > 0.0) {
            drawSummaryRow(
                "Discount (${TaxCalculator.formatRate(invoice.discountPercent)}%)",
                "-${TaxCalculator.formatCurrency(currency, invoice.discountAmount)}"
            )
        }
        drawSummaryRow("Taxable Value", TaxCalculator.formatCurrency(currency, invoice.taxableAmount))

        invoice.taxLines.forEach { tax ->
            val label = if (tax.manualAmountMode) {
                "${tax.label} (Manual)"
            } else {
                "${tax.label} (${TaxCalculator.formatRate(tax.ratePercent)}%)"
            }
            drawSummaryRow(label, TaxCalculator.formatCurrency(currency, tax.amount))
        }

        if (invoice.taxLines.isEmpty()) {
            drawSummaryRow("Taxes", TaxCalculator.formatCurrency(currency, 0.0))
        }

        y += 4f
        canvas?.drawLine(summaryLeftX, y, pageWidth - margin, y, linePaint)
        y += 8f

        canvas?.let { c ->
            fillPaint.color = creamTint
            val grandBox = RectF(summaryLeftX - 8f, y - 4f, pageWidth - margin, y + 22f)
            c.drawRoundRect(grandBox, 6f, 6f, fillPaint)
            c.drawRoundRect(grandBox, 6f, 6f, boxStrokePaint)
        }
        drawSummaryRow("GRAND TOTAL", TaxCalculator.formatCurrency(currency, invoice.grandTotal), bold = true, accent = true)

        y += 6f
        val balanceDue = (invoice.grandTotal - invoice.amountPaid).coerceAtLeast(0.0)
        drawSummaryRow("Amount Paid", TaxCalculator.formatCurrency(currency, invoice.amountPaid))
        drawSummaryRow("Balance Due", TaxCalculator.formatCurrency(currency, balanceDue))

        drawFooter(canvas, currentPageNum)
        if (page != null) {
            pdfDocument?.finishPage(page)
        }
        return currentPageNum
    }

    internal fun wrapTextByCharBudget(text: String, maxCharsPerLine: Int, maxLines: Int = Int.MAX_VALUE): List<String> {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= maxCharsPerLine) return listOf(clean)

        val result = mutableListOf<String>()
        var remaining = clean
        while (remaining.isNotEmpty() && result.size < maxLines) {
            if (remaining.length <= maxCharsPerLine) {
                result.add(remaining)
                remaining = ""
                break
            }
            val slice = remaining.substring(0, maxCharsPerLine)
            val breakAt = slice.lastIndexOf(' ').takeIf { it > maxCharsPerLine / 3 } ?: maxCharsPerLine
            result.add(remaining.substring(0, breakAt).trimEnd())
            remaining = remaining.substring(breakAt).trimStart()
        }
        if (remaining.isNotEmpty() && result.isNotEmpty()) {
            val last = result.last()
            result[result.lastIndex] = if (last.length >= 2) "${last.dropLast(1)}…" else "$last…"
        }
        return result
    }

    private fun wrapText(
        text: String,
        paint: Paint,
        maxWidth: Float,
        maxLines: Int = Int.MAX_VALUE
    ): List<String> {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return emptyList()
        if (paint.measureText(clean) <= maxWidth) return listOf(clean)

        val words = clean.split(' ')
        val lines = mutableListOf<String>()
        var current = StringBuilder()

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    if (lines.size >= maxLines) {
                        return ellipsizeLastLine(lines, paint, maxWidth)
                    }
                    current = StringBuilder()
                }
                if (paint.measureText(word) <= maxWidth) {
                    current.append(word)
                } else {
                    var idx = 0
                    while (idx < word.length) {
                        var end = idx + 1
                        while (end <= word.length && paint.measureText(word.substring(idx, end)) <= maxWidth) {
                            end++
                        }
                        val cut = (end - 1).coerceAtLeast(idx + 1)
                        val chunk = word.substring(idx, cut)
                        idx = cut
                        if (idx < word.length) {
                            lines.add(chunk)
                            if (lines.size >= maxLines) {
                                return ellipsizeLastLine(lines, paint, maxWidth)
                            }
                        } else {
                            current = StringBuilder(chunk)
                        }
                    }
                }
            }
        }
        if (current.isNotEmpty()) {
            if (lines.size >= maxLines) {
                return ellipsizeLastLine(lines, paint, maxWidth)
            }
            lines.add(current.toString())
        }
        return lines
    }

    private fun ellipsizeLastLine(
        lines: MutableList<String>,
        paint: Paint,
        maxWidth: Float
    ): List<String> {
        if (lines.isEmpty()) return lines
        var last = lines.last()
        while (last.isNotEmpty() && paint.measureText("$last…") > maxWidth) {
            last = last.dropLast(1)
        }
        lines[lines.lastIndex] = "$last…"
        return lines
    }
}
