package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.OfflinePosRepository
import com.example.data.local.PrinterPreferences
import com.example.data.local.QuickItemEntity
import com.example.data.local.ReceiptTemplateEntity
import com.example.data.local.SavedPrinterInfo
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.local.TransactionWithItems
import com.example.printer.BluetoothPrinterDevice
import com.example.printer.BluetoothPrinterManager
import com.example.printer.EscPosReceiptFormatter
import com.example.printer.PrinterConnectionState
import com.example.printer.ReceiptLineItem
import com.example.printer.ReceiptPayload
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CartItem(
    val uid: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: Int,
    val unitPrice: Double
) {
    val lineTotal: Double get() = quantity * unitPrice
}

data class PosCartState(
    val items: List<CartItem> = emptyList(),
    val discountAmount: Double = 0.0,
    val customerName: String = "",
    val notes: String = "",
    val paymentMethod: String = "Tunai",
    val amountPaidInput: String = "",
    val isProcessing: Boolean = false
)

class MainPosViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val printerPrefs = PrinterPreferences(application)
    private val repository = OfflinePosRepository(database.posDao(), printerPrefs)
    val printerManager = BluetoothPrinterManager(application)

    private val _events = Channel<String>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val transactions: StateFlow<List<TransactionWithItems>> = repository.transactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quickItems: StateFlow<List<QuickItemEntity>> = repository.quickItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: StateFlow<List<ReceiptTemplateEntity>> = repository.templates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTemplate: StateFlow<ReceiptTemplateEntity> = repository.activeTemplate
        .combine(MutableStateFlow(Unit)) { tpl, _ ->
            tpl ?: ReceiptTemplateEntity(templateName = "Resit Kedai 58mm", isActive = true)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ReceiptTemplateEntity(templateName = "Resit Kedai 58mm", isActive = true)
        )

    val todayCount: StateFlow<Int> = repository.observeTodayCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todayRevenue: StateFlow<Double> = repository.observeTodayRevenue()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val lastSavedPrinter: StateFlow<SavedPrinterInfo?> = repository.lastSavedPrinter
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isBluetoothAvailable = printerManager.isBluetoothAvailable
    val isBluetoothEnabled = printerManager.isBluetoothEnabled
    val hasBluetoothPermissions = printerManager.hasPermissions
    val pairedDevices = printerManager.pairedDevices
    val discoveredDevices = printerManager.discoveredDevices
    val isScanning = printerManager.isScanning
    val connectionState = printerManager.connectionState

    private val _cartState = MutableStateFlow(PosCartState())
    val cartState: StateFlow<PosCartState> = _cartState.asStateFlow()

    private val _draftTemplate = MutableStateFlow(
        ReceiptTemplateEntity(templateName = "Resit Kedai 58mm", isActive = true)
    )
    val draftTemplate: StateFlow<ReceiptTemplateEntity> = _draftTemplate.asStateFlow()

    private val _designerItems = MutableStateFlow(
        listOf(
            ReceiptLineItem("Kopi Ais Kaw", 2, 4.50),
            ReceiptLineItem("Roti Bakar Kaya", 1, 4.00)
        )
    )
    val designerItems: StateFlow<List<ReceiptLineItem>> = _designerItems.asStateFlow()

    private val _designerDiscount = MutableStateFlow(0.0)
    val designerDiscount: StateFlow<Double> = _designerDiscount.asStateFlow()

    private val _designerPaymentMethod = MutableStateFlow("Tunai")
    val designerPaymentMethod: StateFlow<String> = _designerPaymentMethod.asStateFlow()

    private val _designerAmountPaid = MutableStateFlow(20.0)
    val designerAmountPaid: StateFlow<Double> = _designerAmountPaid.asStateFlow()

    private var hasInitializedDraftFromDb = false

    init {
        viewModelScope.launch {
            repository.activeTemplate.collect { tpl ->
                if (tpl != null && (!hasInitializedDraftFromDb || _draftTemplate.value.id == 0L)) {
                    _draftTemplate.value = tpl
                    hasInitializedDraftFromDb = true
                }
            }
        }
    }

    fun addQuickItemToCart(item: QuickItemEntity) {
        _cartState.update { state ->
            val existing = state.items.indexOfFirst {
                it.name.equals(item.name, ignoreCase = true) && it.unitPrice == item.price
            }
            val updated = if (existing >= 0) {
                state.items.mapIndexed { idx, cartItem ->
                    if (idx == existing) cartItem.copy(quantity = cartItem.quantity + 1) else cartItem
                }
            } else {
                state.items + CartItem(name = item.name, quantity = 1, unitPrice = item.price)
            }
            state.copy(items = updated)
        }
    }

    fun addManualItemToCart(name: String, quantity: Int, unitPrice: Double) {
        val cleanName = name.trim().ifEmpty { "Item Bayaran" }
        val cleanQty = quantity.coerceAtLeast(1)
        val cleanPrice = unitPrice.coerceAtLeast(0.0)
        _cartState.update { state ->
            state.copy(
                items = state.items + CartItem(
                    name = cleanName,
                    quantity = cleanQty,
                    unitPrice = cleanPrice
                )
            )
        }
    }

    fun incrementCartItem(uid: String) {
        _cartState.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.uid == uid) it.copy(quantity = it.quantity + 1) else it
                }
            )
        }
    }

    fun decrementCartItem(uid: String) {
        _cartState.update { state ->
            state.copy(
                items = state.items.mapNotNull {
                    if (it.uid == uid) {
                        if (it.quantity > 1) it.copy(quantity = it.quantity - 1) else null
                    } else it
                }
            )
        }
    }

    fun removeCartItem(uid: String) {
        _cartState.update { state ->
            state.copy(items = state.items.filterNot { it.uid == uid })
        }
    }

    fun clearCart() {
        _cartState.value = PosCartState()
    }

    fun updateDiscount(discount: Double) {
        _cartState.update { it.copy(discountAmount = discount.coerceAtLeast(0.0)) }
    }

    fun updateCustomerName(name: String) {
        _cartState.update { it.copy(customerName = name) }
    }

    fun updateNotes(notes: String) {
        _cartState.update { it.copy(notes = notes) }
    }

    fun updatePaymentMethod(method: String) {
        _cartState.update { it.copy(paymentMethod = method) }
    }

    fun updateAmountPaidInput(value: String) {
        _cartState.update { it.copy(amountPaidInput = value) }
    }

    fun buildCartPayload(template: ReceiptTemplateEntity): ReceiptPayload {
        val state = _cartState.value
        val items = state.items.map { ReceiptLineItem(it.name, it.quantity, it.unitPrice) }
        val subtotal = items.sumOf { it.lineTotal }
        val discount = state.discountAmount.coerceIn(0.0, subtotal)
        val taxable = (subtotal - discount).coerceAtLeast(0.0)
        val tax = if (template.showTaxLine && template.taxPercent > 0.0) {
            taxable * (template.taxPercent / 100.0)
        } else 0.0
        val total = taxable + tax
        val paid = state.amountPaidInput.toDoubleOrNull() ?: total
        val change = (paid - total).coerceAtLeast(0.0)
        return ReceiptPayload(
            receiptNumber = generateReceiptNumber(),
            timestamp = System.currentTimeMillis(),
            customerName = state.customerName.trim(),
            paymentMethod = state.paymentMethod,
            items = items,
            subtotal = subtotal,
            discountAmount = discount,
            taxAmount = tax,
            totalAmount = total,
            amountPaid = paid,
            changeAmount = change,
            notes = state.notes.trim()
        )
    }

    fun completeTransaction(shouldPrint: Boolean, onCompleted: (TransactionWithItems?) -> Unit = {}) {
        val state = _cartState.value
        if (state.items.isEmpty()) {
            sendMessage("Sila tambah sekurang-kurangnya 1 item bayaran.")
            return
        }
        viewModelScope.launch {
            _cartState.update { it.copy(isProcessing = true) }
            val template = repository.getActiveTemplate()
            val payload = buildCartPayload(template)
            val renderedText = EscPosReceiptFormatter.formatPlainText(template, payload)

            val connectedDevice = (connectionState.value as? PrinterConnectionState.Connected)?.device
            var printStatus = TransactionEntity.PRINT_STATUS_PENDING
            var usedPrinterName: String? = null

            if (shouldPrint) {
                if (connectedDevice != null) {
                    val escPosBytes = EscPosReceiptFormatter.buildEscPosBytes(template, payload)
                    val printResult = printerManager.printBytes(escPosBytes)
                    if (printResult.isSuccess) {
                        printStatus = TransactionEntity.PRINT_STATUS_PRINTED
                        usedPrinterName = connectedDevice.name
                        sendMessage("Resit berjaya dicetak ke ${connectedDevice.name}")
                    } else {
                        printStatus = TransactionEntity.PRINT_STATUS_FAILED
                        usedPrinterName = connectedDevice.name
                        sendMessage(
                            printResult.exceptionOrNull()?.message
                                ?: "Gagal mencetak. Transaksi tetap disimpan secara luar talian."
                        )
                    }
                } else {
                    sendMessage("Pencetak belum disambung. Transaksi disimpan secara luar talian.")
                }
            } else {
                sendMessage("Transaksi disimpan ke rekod luar talian.")
            }

            val txEntity = TransactionEntity(
                receiptNumber = payload.receiptNumber,
                timestamp = payload.timestamp,
                customerName = payload.customerName,
                paymentMethod = payload.paymentMethod,
                subtotal = payload.subtotal,
                discountAmount = payload.discountAmount,
                taxAmount = payload.taxAmount,
                totalAmount = payload.totalAmount,
                amountPaid = payload.amountPaid,
                changeAmount = payload.changeAmount,
                notes = payload.notes,
                printStatus = printStatus,
                printerName = usedPrinterName,
                renderedReceiptText = renderedText,
                paperWidthMm = template.paperWidthMm
            )
            val txItems = payload.items.map {
                TransactionItemEntity(
                    transactionId = 0L,
                    itemName = it.name,
                    quantity = it.quantity,
                    unitPrice = it.unitPrice,
                    lineTotal = it.lineTotal
                )
            }
            val savedId = repository.saveTransaction(txEntity, txItems)
            val savedTx = repository.getTransaction(savedId)
            _cartState.value = PosCartState()
            onCompleted(savedTx)
        }
    }

    fun updateDraftTemplate(transform: (ReceiptTemplateEntity) -> ReceiptTemplateEntity) {
        _draftTemplate.update(transform)
    }

    fun selectTemplatePreset(template: ReceiptTemplateEntity) {
        viewModelScope.launch {
            repository.activateTemplate(template.id)
            _draftTemplate.value = template.copy(isActive = true)
            sendMessage("Reka bentuk \"${template.templateName}\" diaktifkan.")
        }
    }

    fun saveDraftTemplate() {
        viewModelScope.launch {
            val current = _draftTemplate.value.copy(isActive = true)
            val savedId = repository.saveTemplate(current)
            _draftTemplate.value = current.copy(id = savedId)
            sendMessage("Reka bentuk resit berjaya disimpan.")
        }
    }

    fun saveAsNewTemplate(newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val newTemplate = _draftTemplate.value.copy(
                id = 0L,
                templateName = cleanName,
                isActive = true
            )
            val savedId = repository.saveTemplate(newTemplate)
            _draftTemplate.value = newTemplate.copy(id = savedId)
            sendMessage("Templat \"$cleanName\" disimpan & diaktifkan.")
        }
    }

    fun deleteTemplate(template: ReceiptTemplateEntity) {
        viewModelScope.launch {
            if (templates.value.size <= 1) {
                sendMessage("Sekurang-kurangnya 1 templat resit diperlukan.")
                return@launch
            }
            repository.deleteTemplate(template.id)
            if (template.isActive) {
                val remaining = templates.value.firstOrNull { it.id != template.id }
                if (remaining != null) {
                    repository.activateTemplate(remaining.id)
                    _draftTemplate.value = remaining.copy(isActive = true)
                }
            }
            sendMessage("Templat \"${template.templateName}\" dipadamkan.")
        }
    }

    fun addDesignerItem(name: String, qty: Int, price: Double) {
        val cleanName = name.trim().ifEmpty { "Item Belian" }
        _designerItems.update {
            it + ReceiptLineItem(cleanName, qty.coerceAtLeast(1), price.coerceAtLeast(0.0))
        }
    }

    fun removeDesignerItem(index: Int) {
        _designerItems.update { list ->
            list.filterIndexed { idx, _ -> idx != index }
        }
    }

    fun updateDesignerDiscount(amount: Double) {
        _designerDiscount.value = amount.coerceAtLeast(0.0)
    }

    fun updateDesignerPayment(method: String, paid: Double) {
        _designerPaymentMethod.value = method
        _designerAmountPaid.value = paid.coerceAtLeast(0.0)
    }

    fun loadCartIntoDesigner() {
        val cart = _cartState.value
        if (cart.items.isEmpty()) {
            sendMessage("Troli kaunter masih kosong.")
            return
        }
        _designerItems.value = cart.items.map {
            ReceiptLineItem(it.name, it.quantity, it.unitPrice)
        }
        _designerDiscount.value = cart.discountAmount
        _designerPaymentMethod.value = cart.paymentMethod
        val subtotal = cart.items.sumOf { it.lineTotal }
        _designerAmountPaid.value = cart.amountPaidInput.toDoubleOrNull() ?: subtotal
        sendMessage("Item dari Kaunter dimuatkan ke Reka Resit.")
    }

    fun resetDesignerSampleItems() {
        _designerItems.value = listOf(
            ReceiptLineItem("Kopi Ais Kaw", 2, 4.50),
            ReceiptLineItem("Roti Bakar Kaya", 1, 4.00)
        )
        _designerDiscount.value = 0.0
        _designerPaymentMethod.value = "Tunai"
        _designerAmountPaid.value = 20.0
        sendMessage("Senarai item contoh ditetapkan semula.")
    }

    fun buildDesignerPayload(): ReceiptPayload {
        val tpl = _draftTemplate.value
        val items = _designerItems.value
        val subtotal = items.sumOf { it.lineTotal }
        val discount = _designerDiscount.value.coerceIn(0.0, subtotal)
        val taxable = (subtotal - discount).coerceAtLeast(0.0)
        val tax = if (tpl.showTaxLine && tpl.taxPercent > 0.0) {
            taxable * (tpl.taxPercent / 100.0)
        } else 0.0
        val total = taxable + tax
        val paid = _designerAmountPaid.value.coerceAtLeast(total)
        return ReceiptPayload(
            receiptNumber = "RES-CONTOH-001",
            timestamp = System.currentTimeMillis(),
            customerName = "",
            paymentMethod = _designerPaymentMethod.value,
            items = items,
            subtotal = subtotal,
            discountAmount = discount,
            taxAmount = tax,
            totalAmount = total,
            amountPaid = paid,
            changeAmount = (paid - total).coerceAtLeast(0.0)
        )
    }

    fun printDesignerPreview() {
        viewModelScope.launch {
            val tpl = _draftTemplate.value
            val payload = buildDesignerPayload()
            val bytes = EscPosReceiptFormatter.buildEscPosBytes(tpl, payload)
            val result = printerManager.printBytes(bytes)
            if (result.isSuccess) {
                sendMessage("Susun atur resit berjaya dicetak ke pencetak termal!")
            } else {
                sendMessage(result.exceptionOrNull()?.message ?: "Pencetak belum disambung.")
            }
        }
    }

    fun reprintTransaction(txWithItems: TransactionWithItems) {
        viewModelScope.launch {
            val connectedDevice = (connectionState.value as? PrinterConnectionState.Connected)?.device
            if (connectedDevice == null) {
                sendMessage("Sila sambungkan pencetak Bluetooth dahulu di tab Pencetak.")
                return@launch
            }
            val template = repository.getActiveTemplate()
            val payload = ReceiptPayload(
                receiptNumber = txWithItems.transaction.receiptNumber,
                timestamp = txWithItems.transaction.timestamp,
                customerName = txWithItems.transaction.customerName,
                paymentMethod = txWithItems.transaction.paymentMethod,
                items = txWithItems.items.map {
                    ReceiptLineItem(it.itemName, it.quantity, it.unitPrice)
                },
                subtotal = txWithItems.transaction.subtotal,
                discountAmount = txWithItems.transaction.discountAmount,
                taxAmount = txWithItems.transaction.taxAmount,
                totalAmount = txWithItems.transaction.totalAmount,
                amountPaid = txWithItems.transaction.amountPaid,
                changeAmount = txWithItems.transaction.changeAmount,
                notes = txWithItems.transaction.notes
            )
            val bytes = EscPosReceiptFormatter.buildEscPosBytes(template, payload)
            val result = printerManager.printBytes(bytes)
            if (result.isSuccess) {
                repository.updatePrintStatus(
                    txWithItems.transaction.id,
                    TransactionEntity.PRINT_STATUS_PRINTED,
                    connectedDevice.name
                )
                sendMessage("Cetak semula berjaya ke ${connectedDevice.name}")
            } else {
                repository.updatePrintStatus(
                    txWithItems.transaction.id,
                    TransactionEntity.PRINT_STATUS_FAILED,
                    connectedDevice.name
                )
                sendMessage(result.exceptionOrNull()?.message ?: "Gagal mencetak semula.")
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            sendMessage("Rekod transaksi telah dipadam.")
        }
    }

    fun addQuickItem(name: String, price: Double, category: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addQuickItem(
                QuickItemEntity(
                    name = name.trim(),
                    price = price.coerceAtLeast(0.0),
                    category = category.trim().ifEmpty { "Umum" }
                )
            )
            sendMessage("Produk \"$name\" ditambah.")
        }
    }

    fun deleteQuickItem(item: QuickItemEntity) {
        viewModelScope.launch {
            repository.deleteQuickItem(item)
            sendMessage("Produk \"${item.name}\" dipadam.")
        }
    }

    fun refreshBluetooth() {
        printerManager.refreshStatus()
    }

    fun startBluetoothScan() {
        val result = printerManager.startScan()
        if (result.isFailure) {
            sendMessage(result.exceptionOrNull()?.message ?: "Tidak dapat mengimbas peranti.")
        }
    }

    fun stopBluetoothScan() {
        printerManager.stopScan()
    }

    fun connectPrinter(device: BluetoothPrinterDevice) {
        viewModelScope.launch {
            val result = printerManager.connect(device)
            if (result.isSuccess) {
                repository.saveLastPrinter(device.name, device.address)
                sendMessage("Berjaya disambungkan ke ${device.name}")
            } else {
                sendMessage(result.exceptionOrNull()?.message ?: "Gagal menyambung ke pencetak.")
            }
        }
    }

    fun reconnectLastPrinter() {
        val last = lastSavedPrinter.value ?: return
        viewModelScope.launch {
            val result = printerManager.connectByAddress(last.address, last.name)
            if (result.isSuccess) {
                sendMessage("Disambungkan semula ke ${last.name}")
            } else {
                sendMessage(result.exceptionOrNull()?.message ?: "Pencetak tidak memberi tindak balas.")
            }
        }
    }

    fun disconnectPrinter() {
        printerManager.disconnect()
        sendMessage("Sambungan pencetak diputuskan.")
    }

    fun printTestReceipt() {
        viewModelScope.launch {
            val tpl = _draftTemplate.value
            val result = printerManager.printTestReceipt(tpl)
            if (result.isSuccess) {
                sendMessage("Ujian cetak berjaya dihantar ke pencetak!")
            } else {
                sendMessage(result.exceptionOrNull()?.message ?: "Gagal menghantar ujian cetak.")
            }
        }
    }

    private fun generateReceiptNumber(): String {
        val stamp = SimpleDateFormat("yyMMdd-HHmmss", Locale.getDefault()).format(Date())
        return "RES-$stamp"
    }

    private fun sendMessage(msg: String) {
        viewModelScope.launch {
            _events.send(msg)
        }
    }

    override fun onCleared() {
        super.onCleared()
        printerManager.release()
    }
}
