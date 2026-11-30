package com.example

import com.example.data.local.ReceiptTemplateEntity
import com.example.printer.EscPosReceiptFormatter
import com.example.printer.ReceiptLineItem
import com.example.printer.ReceiptPayload
import org.junit.Assert.assertTrue
import org.junit.Test

class EscPosReceiptFormatterTest {

    @Test
    fun formatPlainText_respects58mmWidthAndIncludesHeaderItemsTotalFooter() {
        val template = ReceiptTemplateEntity(
            templateName = "Ujian 58mm",
            paperWidthMm = 58,
            headerTitle = "KEDAI KOPI NUSANTARA",
            headerSubtitle = "No. 5, Jalan Kenanga",
            currencySymbol = "RM",
            footerMessage = "Terima kasih kerana berkunjung!"
        )
        val payload = ReceiptPayload(
            receiptNumber = "RES-001",
            paymentMethod = "Tunai",
            items = listOf(
                ReceiptLineItem("Kopi O Panas", 2, 3.00),
                ReceiptLineItem("Pisang Goreng Keju", 1, 5.50)
            ),
            subtotal = 11.50,
            totalAmount = 11.50,
            amountPaid = 20.00,
            changeAmount = 8.50
        )

        val text = EscPosReceiptFormatter.formatPlainText(template, payload)
        val lines = text.lines()

        assertTrue(lines.all { it.length <= 32 })
        assertTrue(text.contains("KEDAI KOPI NUSANTARA"))
        assertTrue(text.contains("Kopi O Panas"))
        assertTrue(text.contains("JUMLAH"))
        assertTrue(text.contains("Terima kasih kerana berkunjung!"))
    }

    @Test
    fun buildEscPosBytes_containsInitAndCutCommands() {
        val template = ReceiptTemplateEntity(
            templateName = "Ujian 80mm",
            paperWidthMm = 80,
            autoCutPaper = true
        )
        val payload = EscPosReceiptFormatter.buildSamplePayload(template)
        val bytes = EscPosReceiptFormatter.buildEscPosBytes(template, payload)

        assertTrue(bytes.size > 20)
        assertTrue(bytes[0] == 0x1B.toByte() && bytes[1] == 0x40.toByte())
        val n = bytes.size
        assertTrue(
            bytes[n - 4] == 0x1D.toByte() &&
                bytes[n - 3] == 0x56.toByte() &&
                bytes[n - 2] == 0x42.toByte() &&
                bytes[n - 1] == 0x00.toByte()
        )
    }
}
