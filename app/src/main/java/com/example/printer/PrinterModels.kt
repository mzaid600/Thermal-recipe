package com.example.printer

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class BluetoothPrinterDevice(
    val name: String,
    val address: String,
    val isPaired: Boolean,
    val isLikelyPrinter: Boolean,
    val rssi: Int? = null
)

sealed interface PrinterConnectionState {
    data object Disconnected : PrinterConnectionState
    data class Connecting(val device: BluetoothPrinterDevice) : PrinterConnectionState
    data class Connected(val device: BluetoothPrinterDevice) : PrinterConnectionState
    data class Error(val message: String, val device: BluetoothPrinterDevice? = null) : PrinterConnectionState
}

data class ReceiptLineItem(
    val name: String,
    val quantity: Int,
    val unitPrice: Double
) {
    val lineTotal: Double get() = quantity * unitPrice
}

data class ReceiptPayload(
    val receiptNumber: String,
    val timestamp: Long = System.currentTimeMillis(),
    val customerName: String = "",
    val paymentMethod: String = "Tunai",
    val items: List<ReceiptLineItem>,
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double,
    val amountPaid: Double,
    val changeAmount: Double,
    val notes: String = ""
)

object CurrencyFormatter {
    fun format(amount: Double, currencySymbol: String): String {
        val symbol = currencySymbol.trim().ifEmpty { "RM" }
        val isZeroDecimalCurrency = symbol.equals("Rp", ignoreCase = true) ||
            symbol.equals("IDR", ignoreCase = true)
        return if (isZeroDecimalCurrency) {
            val symbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
                groupingSeparator = '.'
                decimalSeparator = ','
            }
            val df = DecimalFormat("#,##0", symbols)
            "$symbol ${df.format(amount)}"
        } else {
            val symbols = DecimalFormatSymbols(Locale.US).apply {
                groupingSeparator = ','
                decimalSeparator = '.'
            }
            val df = DecimalFormat("#,##0.00", symbols)
            "$symbol ${df.format(amount)}"
        }
    }

    fun formatCompact(amount: Double, currencySymbol: String): String {
        val symbol = currencySymbol.trim().ifEmpty { "RM" }
        val isZeroDecimalCurrency = symbol.equals("Rp", ignoreCase = true) ||
            symbol.equals("IDR", ignoreCase = true)
        return if (isZeroDecimalCurrency) {
            val symbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
                groupingSeparator = '.'
            }
            DecimalFormat("#,##0", symbols).format(amount)
        } else {
            val symbols = DecimalFormatSymbols(Locale.US).apply {
                groupingSeparator = ','
                decimalSeparator = '.'
            }
            DecimalFormat("#,##0.00", symbols).format(amount)
        }
    }
}
