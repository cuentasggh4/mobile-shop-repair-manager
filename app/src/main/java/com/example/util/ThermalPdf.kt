package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.example.R
import com.example.data.entity.JobCardEntity
import com.example.data.entity.ShopProfileEntity
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.oned.Code128Writer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Narrow-paper ticket (58 / 80 mm thermal printers) and adhesive label (50 x 30 mm) with QR code. */
object ThermalPdf {

    enum class Kind(val widthPt: Int) {
        TICKET_58(164),
        TICKET_80(227),
        LABEL(142)
    }

    private const val LABEL_HEIGHT_PT = 85

    fun qrMatrix(text: String): BitMatrix? = try {
        QRCodeWriter().encode(
            text, BarcodeFormat.QR_CODE, 0, 0,
            mapOf<EncodeHintType, Any>(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
        )
    } catch (_: Exception) {
        null
    }

    private fun barcodeMatrix(text: String): BitMatrix? = try {
        Code128Writer().encode(text, BarcodeFormat.CODE_128, 0, 0)
    } catch (_: Exception) {
        null
    }

    private fun drawMatrix(canvas: Canvas, m: BitMatrix, left: Float, top: Float, w: Float, h: Float) {
        val paint = Paint().apply { color = Color.BLACK; style = Paint.Style.FILL }
        val cw = w / m.width
        val ch = h / m.height
        for (y in 0 until m.height) {
            for (x in 0 until m.width) {
                if (m.get(x, y)) {
                    canvas.drawRect(left + x * cw, top + y * ch, left + (x + 1) * cw + 0.3f, top + (y + 1) * ch + 0.3f, paint)
                }
            }
        }
    }

    fun generate(context: Context, job: JobCardEntity, profile: ShopProfileEntity, kind: Kind): File {
        val dir = File(context.cacheDir, "receipts").also { it.mkdirs() }
        val safe = job.jobNumber.replace("[^A-Za-z0-9_-]".toRegex(), "_")
        val out = File(dir, "${if (kind == Kind.LABEL) "Label" else "Ticket"}_${safe}_${kind.widthPt}.pdf")
        val lc = LanguageManager.wrap(context)
        val doc = PdfDocument()
        if (kind == Kind.LABEL) drawLabel(doc, lc, job) else drawTicket(doc, lc, job, profile, kind)
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
        return out
    }

    private class Block(val text: String, val size: Float, val bold: Boolean, val center: Boolean)

    private fun paintFor(b: Block) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = b.size
        typeface = Typeface.create(Typeface.MONOSPACE, if (b.bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun layoutFor(b: Block, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(b.text, 0, b.text.length, paintFor(b), width)
            .setAlignment(if (b.center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .build()

    private fun drawTicket(doc: PdfDocument, lc: Context, job: JobCardEntity, profile: ShopProfileEntity, kind: Kind) {
        val width = kind.widthPt
        val margin = 8
        val inner = width - margin * 2
        val cur = profile.currencySymbol.ifBlank { "$" }
        val money = { v: Double -> "$cur${String.format(Locale.US, "%.2f", v)}" }
        val total = if (job.finalCost > 0.0) job.finalCost else job.estimatedCost
        val date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(job.createdAt))
        val sep = "-".repeat(if (kind == Kind.TICKET_58) 30 else 40)
        val warranty = if (job.warrantyDays >= 0) job.warrantyDays else profile.warrantyDays

        val blocks = mutableListOf<Block>()
        blocks += Block(profile.shopName, 11f, true, true)
        if (profile.tagline.isNotBlank()) blocks += Block(profile.tagline, 7f, false, true)
        val phone = profile.contactPhone.ifBlank { profile.whatsappNumber }
        if (phone.isNotBlank()) blocks += Block(phone, 7f, false, true)
        blocks += Block(sep, 7f, false, true)
        blocks += Block(lc.getString(R.string.v2_tk_order, job.jobNumber), 10f, true, true)
        blocks += Block(date, 7f, false, true)
        blocks += Block(sep, 7f, false, true)
        blocks += Block(lc.getString(R.string.v2_tk_customer, job.customerName), 8f, false, false)
        if (job.customerPhone.isNotBlank()) blocks += Block(lc.getString(R.string.v2_tk_phone, job.customerPhone), 8f, false, false)
        blocks += Block(lc.getString(R.string.v2_tk_device, "${job.deviceBrand} ${job.deviceModel}".trim()), 8f, false, false)
        if (job.imeiOrSerial.isNotBlank()) blocks += Block(lc.getString(R.string.v2_tk_imei, job.imeiOrSerial), 8f, false, false)
        blocks += Block(lc.getString(R.string.v2_tk_issue, job.issueDescription), 8f, false, false)
        blocks += Block(sep, 7f, false, true)
        blocks += Block(lc.getString(R.string.v2_tk_total, money(total)), 8f, true, false)
        if (job.discount > 0.0) blocks += Block(lc.getString(R.string.v2_tk_discount, money(job.discount)), 8f, false, false)
        blocks += Block(lc.getString(R.string.v2_tk_advance, money(job.advancePaid)), 8f, false, false)
        blocks += Block(lc.getString(R.string.v2_tk_balance, money(job.balanceDue)), 9f, true, false)
        blocks += Block(sep, 7f, false, true)
        blocks += Block(lc.getString(R.string.v2_tk_warranty, warranty), 7f, false, true)
        blocks += Block(lc.getString(R.string.v2_tk_thanks), 8f, true, true)

        val layouts = blocks.map { layoutFor(it, inner) }
        val qr = qrMatrix(job.jobNumber)
        val bar = barcodeMatrix(job.jobNumber)
        val qrSize = (inner * 0.62f).coerceAtMost(110f)
        val barHeight = 28f
        var height = margin * 2f + layouts.sumOf { it.height.toDouble() }.toFloat() + blocks.size * 2f
        if (qr != null) height += qrSize + 8f
        if (bar != null) height += barHeight + 8f

        val page = doc.startPage(PdfDocument.PageInfo.Builder(width, height.toInt() + 1, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        var y = margin.toFloat()
        layouts.forEach { l ->
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            l.draw(canvas)
            canvas.restore()
            y += l.height + 2f
        }
        if (qr != null) {
            y += 4f
            drawMatrix(canvas, qr, (width - qrSize) / 2f, y, qrSize, qrSize)
            y += qrSize + 4f
        }
        if (bar != null) {
            y += 4f
            drawMatrix(canvas, bar, margin.toFloat(), y, inner.toFloat(), barHeight)
        }
        doc.finishPage(page)
    }

    private fun drawLabel(doc: PdfDocument, lc: Context, job: JobCardEntity) {
        val width = Kind.LABEL.widthPt
        val height = LABEL_HEIGHT_PT
        val pad = 5f
        val page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        val qrSize = height - pad * 2
        val qr = qrMatrix(job.jobNumber)
        var textLeft = pad
        if (qr != null) {
            drawMatrix(canvas, qr, pad, pad, qrSize, qrSize)
            textLeft = pad + qrSize + 5f
        }
        val textWidth = (width - textLeft - pad).toInt().coerceAtLeast(20)
        val date = SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(Date(job.createdAt))
        val lines = listOf(
            Block(job.jobNumber, 9f, true, false),
            Block(job.customerName, 7f, false, false),
            Block("${job.deviceBrand} ${job.deviceModel}".trim(), 7f, false, false),
            Block(if (job.imeiOrSerial.isNotBlank()) job.imeiOrSerial else date, 6f, false, false)
        )
        var y = pad
        lines.forEach { b ->
            val l = StaticLayout.Builder.obtain(b.text, 0, b.text.length, paintFor(b), textWidth)
                .setMaxLines(if (b.bold) 1 else 2)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            canvas.save()
            canvas.translate(textLeft, y)
            l.draw(canvas)
            canvas.restore()
            y += l.height + 1f
        }
        doc.finishPage(page)
    }
}
