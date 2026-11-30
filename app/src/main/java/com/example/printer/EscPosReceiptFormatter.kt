package com.example.printer

import com.example.data.local.ReceiptTemplateEntity
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Menjana teks resit terjajar mengikut lebar kertas termal (58mm = 32 aksara, 80mm = 48 aksara)
 * dan menghasilkan arahan binari ESC/POS untuk pencetak termal Bluetooth luar talian.
 */
object EscPosReceiptFormatter {

    // Arahan piawai ESC/POS
    private val CMD_INIT = byteArrayOf(0x1B, 0x40) // ESC @
    private val CMD_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00) // ESC a 0
    private val CMD_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01) // ESC a 1
    private val CMD_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01) // ESC E 1
    private val CMD_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00) // ESC E 0
    private val CMD_TEXT_NORMAL = byteArrayOf(0x1D, 0x21, 0x00) // GS ! 0
    private val CMD_TEXT_DOUBLE_HEIGHT = byteArrayOf(0x1D, 0x21, 0x01) // GS ! 1
    private val CMD_TEXT_DOUBLE_SIZE = byteArrayOf(0x1D, 0x21, 0x11) // GS ! 17
    private val CMD_CUT_PAPER = byteArrayOf(0x1D, 0x56, 0x42, 0x00) // GS V 66 0
    private val CMD_OPEN_DRAWER = byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte()) // ESC p 0 25 250

    private val PRINTER_CHARSET: Charset = Charsets.ISO_8859_1

    fun dividerChar(style: String): Char = when (style) {
        ReceiptTemplateEntity.DIVIDER_EQUALS -> '='
        ReceiptTemplateEntity.DIVIDER_STAR -> '*'
        ReceiptTemplateEntity.DIVIDER_DOT -> '.'
        else -> '-'
    }

    fun formatPlainText(
        template: ReceiptTemplateEntity,
        payload: ReceiptPayload
    ): String {
        val width = template.charsPerLine
        val divider = dividerChar(template.dividerStyle).toString().repeat(width)
        val sb = StringBuilder()

        // 1. HEADER
        if (template.headerTitle.isNotBlank()) {
            template.headerTitle.lines().forEach { line ->
                wrapLine(line.trim(), width).forEach { wrapped ->
                    sb.appendLine(alignText(wrapped, width, template.headerAlignment))
                }
            }
        }
        if (template.headerSubtitle.isNotBlank()) {
            template.headerSubtitle.lines().forEach { line ->
                if (line.isNotBlank()) {
                    wrapLine(line.trim(), width).forEach { wrapped ->
                        sb.appendLine(alignText(wrapped, width, template.headerAlignment))
                    }
                }
            }
        }
        sb.appendLine(divider)

        // 2. MAKLUMAT RESIT (No. Resit, Tarikh, Juruwang, Pelanggan)
        if (template.showReceiptNumber) {
            sb.appendLine(twoColumnLine("No. Resit", payload.receiptNumber, width))
        }
        if (template.showDateTime) {
            val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                .format(Date(payload.timestamp))
            sb.appendLine(twoColumnLine("Tarikh", dateStr, width))
        }
        if (template.showCashierName && template.cashierName.isNotBlank()) {
            sb.appendLine(twoColumnLine("Juruwang", template.cashierName, width))
        }
        if (payload.customerName.isNotBlank()) {
            sb.appendLine(twoColumnLine("Pelanggan", payload.customerName, width))
        }
        if (template.showReceiptNumber || template.showDateTime ||
            (template.showCashierName && template.cashierName.isNotBlank()) ||
            payload.customerName.isNotBlank()
        ) {
            sb.appendLine(divider)
        }

        // 3. SENARAI ITEM BELIAN
        payload.items.forEach { item ->
            val totalStr = CurrencyFormatter.formatCompact(item.lineTotal, template.currencySymbol)
            if (template.showItemUnitPrice) {
                wrapLine(item.name, width).forEach { sb.appendLine(it) }
                val qtyPrice = "  ${item.quantity} x ${CurrencyFormatter.formatCompact(item.unitPrice, template.currencySymbol)}"
                sb.appendLine(twoColumnLine(qtyPrice, totalStr, width))
            } else {
                val left = "${item.quantity}x ${item.name}"
                sb.appendLine(twoColumnLine(left, totalStr, width))
            }
        }
        sb.appendLine(divider)

        // 4. JUMLAH HARGA
        sb.appendLine(
            twoColumnLine(
                "Subjumlah",
                CurrencyFormatter.format(payload.subtotal, template.currencySymbol),
                width
            )
        )
        if (payload.discountAmount > 0.0) {
            sb.appendLine(
                twoColumnLine(
                    "Diskaun",
                    "-${CurrencyFormatter.format(payload.discountAmount, template.currencySymbol)}",
                    width
                )
            )
        }
        if (template.showTaxLine && (payload.taxAmount > 0.0 || template.taxPercent > 0.0)) {
            val taxLabel = "Cukai (${formatPercent(template.taxPercent)}%)"
            sb.appendLine(
                twoColumnLine(
                    taxLabel,
                    CurrencyFormatter.format(payload.taxAmount, template.currencySymbol),
                    width
                )
            )
        }
        sb.appendLine(divider)
        sb.appendLine(
            twoColumnLine(
                "JUMLAH",
                CurrencyFormatter.format(payload.totalAmount, template.currencySymbol),
                width
            )
        )

        // 5. BUTIRAN BAYARAN
        if (template.showPaymentDetail) {
            sb.appendLine(twoColumnLine("Kaedah", payload.paymentMethod, width))
            sb.appendLine(
                twoColumnLine(
                    "Bayar",
                    CurrencyFormatter.format(payload.amountPaid, template.currencySymbol),
                    width
                )
            )
            sb.appendLine(
                twoColumnLine(
                    "Baki",
                    CurrencyFormatter.format(payload.changeAmount, template.currencySymbol),
                    width
                )
            )
        }

        if (payload.notes.isNotBlank()) {
            sb.appendLine(divider)
            wrapLine("Catatan: ${payload.notes}", width).forEach { sb.appendLine(it) }
        }

        // 6. FOOTER MESEJ TERIMA KASIH
        if (template.footerMessage.isNotBlank()) {
            sb.appendLine(divider)
            template.footerMessage.lines().forEach { line ->
                if (line.isBlank()) {
                    sb.appendLine()
                } else {
                    wrapLine(line.trim(), width).forEach { wrapped ->
                        sb.appendLine(alignText(wrapped, width, template.footerAlignment))
                    }
                }
            }
        }

        return sb.toString().trimEnd()
    }

    fun buildEscPosBytes(
        template: ReceiptTemplateEntity,
        payload: ReceiptPayload
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val copies = template.copies.coerceIn(1, 3)

        repeat(copies) { copyIndex ->
            out.write(CMD_INIT)

            val width = template.charsPerLine
            val divider = dividerChar(template.dividerStyle).toString().repeat(width)

            // 1. HEADER
            out.write(if (template.headerAlignment == ReceiptTemplateEntity.ALIGN_CENTER) CMD_ALIGN_CENTER else CMD_ALIGN_LEFT)
            if (template.headerTitle.isNotBlank()) {
                out.write(CMD_BOLD_ON)
                if (template.headerDoubleSize) {
                    out.write(CMD_TEXT_DOUBLE_SIZE)
                }
                val titleWidth = if (template.headerDoubleSize) (width / 2).coerceAtLeast(16) else width
                template.headerTitle.lines().forEach { line ->
                    wrapLine(line.trim(), titleWidth).forEach { wrapped ->
                        out.writeLine(wrapped)
                    }
                }
                out.write(CMD_TEXT_NORMAL)
                out.write(CMD_BOLD_OFF)
            }

            if (template.headerSubtitle.isNotBlank()) {
                template.headerSubtitle.lines().forEach { line ->
                    if (line.isNotBlank()) {
                        wrapLine(line.trim(), width).forEach { wrapped ->
                            out.writeLine(wrapped)
                        }
                    }
                }
            }

            out.write(CMD_ALIGN_LEFT)
            out.writeLine(divider)

            // 2. MAKLUMAT RESIT
            if (template.showReceiptNumber) {
                out.writeLine(twoColumnLine("No. Resit", payload.receiptNumber, width))
            }
            if (template.showDateTime) {
                val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    .format(Date(payload.timestamp))
                out.writeLine(twoColumnLine("Tarikh", dateStr, width))
            }
            if (template.showCashierName && template.cashierName.isNotBlank()) {
                out.writeLine(twoColumnLine("Juruwang", template.cashierName, width))
            }
            if (payload.customerName.isNotBlank()) {
                out.writeLine(twoColumnLine("Pelanggan", payload.customerName, width))
            }
            if (template.showReceiptNumber || template.showDateTime ||
                (template.showCashierName && template.cashierName.isNotBlank()) ||
                payload.customerName.isNotBlank()
            ) {
                out.writeLine(divider)
            }

            // 3. ITEM BELIAN
            payload.items.forEach { item ->
                val totalStr = CurrencyFormatter.formatCompact(item.lineTotal, template.currencySymbol)
                if (template.showItemUnitPrice) {
                    wrapLine(item.name, width).forEach { out.writeLine(it) }
                    val qtyPrice = "  ${item.quantity} x ${CurrencyFormatter.formatCompact(item.unitPrice, template.currencySymbol)}"
                    out.writeLine(twoColumnLine(qtyPrice, totalStr, width))
                } else {
                    out.writeLine(twoColumnLine("${item.quantity}x ${item.name}", totalStr, width))
                }
            }
            out.writeLine(divider)

            // 4. JUMLAH
            out.writeLine(
                twoColumnLine(
                    "Subjumlah",
                    CurrencyFormatter.format(payload.subtotal, template.currencySymbol),
                    width
                )
            )
            if (payload.discountAmount > 0.0) {
                out.writeLine(
                    twoColumnLine(
                        "Diskaun",
                        "-${CurrencyFormatter.format(payload.discountAmount, template.currencySymbol)}",
                        width
                    )
                )
            }
            if (template.showTaxLine && (payload.taxAmount > 0.0 || template.taxPercent > 0.0)) {
                val taxLabel = "Cukai (${formatPercent(template.taxPercent)}%)"
                out.writeLine(
                    twoColumnLine(
                        taxLabel,
                        CurrencyFormatter.format(payload.taxAmount, template.currencySymbol),
                        width
                    )
                )
            }
            out.writeLine(divider)

            out.write(CMD_BOLD_ON)
            if (template.totalBoldLarge) {
                out.write(CMD_TEXT_DOUBLE_HEIGHT)
            }
            out.writeLine(
                twoColumnLine(
                    "JUMLAH",
                    CurrencyFormatter.format(payload.totalAmount, template.currencySymbol),
                    width
                )
            )
            out.write(CMD_TEXT_NORMAL)
            out.write(CMD_BOLD_OFF)

            // 5. BUTIRAN BAYARAN
            if (template.showPaymentDetail) {
                out.writeLine(twoColumnLine("Kaedah", payload.paymentMethod, width))
                out.writeLine(
                    twoColumnLine(
                        "Bayar",
                        CurrencyFormatter.format(payload.amountPaid, template.currencySymbol),
                        width
                    )
                )
                out.writeLine(
                    twoColumnLine(
                        "Baki",
                        CurrencyFormatter.format(payload.changeAmount, template.currencySymbol),
                        width
                    )
                )
            }

            if (payload.notes.isNotBlank()) {
                out.writeLine(divider)
                wrapLine("Catatan: ${payload.notes}", width).forEach { out.writeLine(it) }
            }

            // 6. FOOTER
            if (template.footerMessage.isNotBlank()) {
                out.writeLine(divider)
                out.write(if (template.footerAlignment == ReceiptTemplateEntity.ALIGN_CENTER) CMD_ALIGN_CENTER else CMD_ALIGN_LEFT)
                template.footerMessage.lines().forEach { line ->
                    if (line.isBlank()) {
                        out.writeLine("")
                    } else {
                        wrapLine(line.trim(), width).forEach { wrapped ->
                            out.writeLine(wrapped)
                        }
                    }
                }
                out.write(CMD_ALIGN_LEFT)
            }

            if (copies > 1 && copyIndex == 0) {
                out.write(CMD_ALIGN_CENTER)
                out.writeLine("-- SALINAN ${copyIndex + 1} --")
                out.write(CMD_ALIGN_LEFT)
            }

            val feedCount = template.feedLinesAfterPrint.coerceIn(1, 8)
            out.write(byteArrayOf(0x1B, 0x64, feedCount.toByte())) // ESC d n

            if (template.autoCutPaper) {
                out.write(CMD_CUT_PAPER)
            }
            if (template.openCashDrawer && copyIndex == 0) {
                out.write(CMD_OPEN_DRAWER)
            }
        }

        return out.toByteArray()
    }

    fun buildSamplePayload(template: ReceiptTemplateEntity): ReceiptPayload {
        val sampleItems = listOf(
            ReceiptLineItem("Kopi Ais Kaw", 2, 4.50),
            ReceiptLineItem("Roti Bakar Kaya", 1, 4.00)
        )
        val subtotal = sampleItems.sumOf { it.lineTotal }
        val tax = if (template.showTaxLine) subtotal * (template.taxPercent / 100.0) else 0.0
        val total = subtotal + tax
        val paid = if (template.currencySymbol.equals("RM", ignoreCase = true)) 20.0 else total
        return ReceiptPayload(
            receiptNumber = "RES-261130-001",
            timestamp = System.currentTimeMillis(),
            customerName = "",
            paymentMethod = "Tunai",
            items = sampleItems,
            subtotal = subtotal,
            discountAmount = 0.0,
            taxAmount = tax,
            totalAmount = total,
            amountPaid = paid,
            changeAmount = (paid - total).coerceAtLeast(0.0)
        )
    }

    fun buildTestPrintBytes(template: ReceiptTemplateEntity, printerName: String): ByteArray {
        val samplePayload = buildSamplePayload(template).copy(
            receiptNumber = "UJI-CETAK-001",
            notes = "Ujian sambungan Bluetooth: $printerName"
        )
        return buildEscPosBytes(template, samplePayload)
    }

    internal fun twoColumnLine(left: String, right: String, width: Int): String {
        val cleanLeft = left.replace("\n", " ").trimEnd()
        val cleanRight = right.replace("\n", " ").trim()
        val minGap = 1
        val maxLeftLen = (width - cleanRight.length - minGap).coerceAtLeast(1)
        val truncatedLeft = if (cleanLeft.length > maxLeftLen) {
            cleanLeft.take(maxLeftLen)
        } else {
            cleanLeft
        }
        val spaces = (width - truncatedLeft.length - cleanRight.length).coerceAtLeast(1)
        return truncatedLeft + " ".repeat(spaces) + cleanRight
    }

    internal fun alignText(text: String, width: Int, alignment: String): String {
        val trimmed = text.take(width)
        return if (alignment == ReceiptTemplateEntity.ALIGN_CENTER) {
            val leftPad = ((width - trimmed.length) / 2).coerceAtLeast(0)
            " ".repeat(leftPad) + trimmed
        } else {
            trimmed
        }
    }

    internal fun wrapLine(text: String, maxWidth: Int): List<String> {
        if (text.length <= maxWidth) return listOf(text)
        val words = text.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (word.length > maxWidth) {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    current = StringBuilder()
                }
                var idx = 0
                while (idx < word.length) {
                    val end = (idx + maxWidth).coerceAtMost(word.length)
                    lines.add(word.substring(idx, end))
                    idx = end
                }
            } else if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= maxWidth) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    private fun formatPercent(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
    }

    private fun ByteArrayOutputStream.writeLine(text: String) {
        val sanitized = text
            .replace('\u2013', '-')
            .replace('\u2014', '-')
            .replace('\u2018', '\'')
            .replace('\u2019', '\'')
            .replace('\u201C', '"')
            .replace('\u201D', '"')
        write(sanitized.toByteArray(PRINTER_CHARSET))
        write('\n'.code)
    }
}
