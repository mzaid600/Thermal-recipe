package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.QuickItemEntity
import com.example.data.local.ReceiptTemplateEntity
import com.example.printer.CurrencyFormatter
import com.example.printer.EscPosReceiptFormatter
import com.example.printer.PrinterConnectionState
import com.example.printer.ReceiptPayload
import com.example.ui.CartItem
import com.example.ui.PosCartState
import com.example.ui.components.ThermalReceiptPreviewCard
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosCounterScreen(
    cartState: PosCartState,
    quickItems: List<QuickItemEntity>,
    activeTemplate: ReceiptTemplateEntity,
    connectionState: PrinterConnectionState,
    onAddQuickItem: (QuickItemEntity) -> Unit,
    onAddManualItem: (String, Int, Double) -> Unit,
    onCreateCatalogItem: (String, Double, String) -> Unit,
    onDeleteCatalogItem: (QuickItemEntity) -> Unit,
    onIncrementItem: (String) -> Unit,
    onDecrementItem: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearCart: () -> Unit,
    onUpdateDiscount: (Double) -> Unit,
    onUpdateCustomerName: (String) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onUpdatePaymentMethod: (String) -> Unit,
    onUpdateAmountPaid: (String) -> Unit,
    onBuildPayload: (ReceiptTemplateEntity) -> ReceiptPayload,
    onCompleteTransaction: (Boolean) -> Unit,
    onGoToPrinter: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var itemNameInput by remember { mutableStateOf("") }
    var itemPriceInput by remember { mutableStateOf("") }
    var itemQtyInput by remember { mutableIntStateOf(1) }

    var showExtraDetails by remember { mutableStateOf(false) }
    var discountInput by remember { mutableStateOf("") }
    var showCheckoutSheet by remember { mutableStateOf(false) }
    var showManageCatalogDialog by remember { mutableStateOf(false) }

    val subtotal = remember(cartState.items) { cartState.items.sumOf { it.lineTotal } }
    val discount = cartState.discountAmount.coerceIn(0.0, subtotal)
    val taxable = (subtotal - discount).coerceAtLeast(0.0)
    val tax = if (activeTemplate.showTaxLine && activeTemplate.taxPercent > 0.0) {
        taxable * (activeTemplate.taxPercent / 100.0)
    } else 0.0
    val grandTotal = taxable + tax
    val currency = activeTemplate.currencySymbol

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Kad Input Item Manual
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddShoppingCart,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Masukkan Item / Amaun",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                if (cartState.items.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            onClearCart()
                                            discountInput = ""
                                        },
                                        modifier = Modifier.testTag("clear_cart_button")
                                    ) {
                                        Text("Kosongkan")
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = itemNameInput,
                                onValueChange = { itemNameInput = it },
                                label = { Text("Nama item atau butiran bayaran") },
                                placeholder = { Text("Contoh: Nasi Lemak / Servis Baiki") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manual_item_name_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = itemPriceInput,
                                    onValueChange = { raw ->
                                        itemPriceInput = sanitizeDecimalInput(raw)
                                    },
                                    label = { Text("Harga ($currency)") },
                                    placeholder = { Text("0.00") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("manual_item_price_input")
                                )

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                    ) {
                                        IconButton(
                                            onClick = { if (itemQtyInput > 1) itemQtyInput-- },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Remove,
                                                contentDescription = "Kurangkan kuantiti"
                                            )
                                        }
                                        Text(
                                            text = "$itemQtyInput",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = JetBrainsMono,
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        )
                                        IconButton(
                                            onClick = { itemQtyInput++ },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Tambahkan kuantiti"
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val price = itemPriceInput.toDoubleOrNull() ?: 0.0
                                    if (price <= 0.0 && itemNameInput.isBlank()) {
                                        onShowMessage("Sila masukkan nama item atau harga.")
                                    } else {
                                        onAddManualItem(itemNameInput, itemQtyInput, price)
                                        itemNameInput = ""
                                        itemPriceInput = ""
                                        itemQtyInput = 1
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("add_manual_item_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Tambah ke Senarai Belian")
                            }
                        }
                    }
                }

                // 2. Produk Pantas (Ketik 1x untuk tambah)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Produk Pantas",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { showManageCatalogDialog = true },
                                modifier = Modifier.testTag("manage_quick_catalog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Urus Produk")
                            }
                        }

                        if (quickItems.isEmpty()) {
                            Text(
                                text = "Tiada produk disimpan. Ketik \"Urus Produk\" untuk menambah pintasan item.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(quickItems, key = { it.id }) { qItem ->
                                    QuickCatalogChip(
                                        item = qItem,
                                        currency = currency,
                                        onClick = { onAddQuickItem(qItem) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Senarai Belian Semasa
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Senarai Belian (${cartState.items.sumOf { it.quantity }} item)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(
                            onClick = { showExtraDetails = !showExtraDetails },
                            modifier = Modifier.testTag("toggle_extra_details_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (showExtraDetails) "Tutup Pilihan" else "Diskaun & Catatan")
                        }
                    }
                }

                item {
                    AnimatedVisibility(visible = showExtraDetails) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = discountInput,
                                    onValueChange = { raw ->
                                        val clean = sanitizeDecimalInput(raw)
                                        discountInput = clean
                                        onUpdateDiscount(clean.toDoubleOrNull() ?: 0.0)
                                    },
                                    label = { Text("Diskaun ($currency)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = cartState.customerName,
                                    onValueChange = onUpdateCustomerName,
                                    label = { Text("Nama Pelanggan (Pilihan)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = cartState.notes,
                                    onValueChange = onUpdateNotes,
                                    label = { Text("Catatan Resit (Pilihan)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (cartState.items.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ShoppingBag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Troli masih kosong",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Ketik produk pantas di atas atau masukkan item secara manual untuk mula mencetak resit.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(cartState.items, key = { it.uid }) { cartItem ->
                        CartItemRow(
                            item = cartItem,
                            currency = currency,
                            onIncrement = { onIncrementItem(cartItem.uid) },
                            onDecrement = { onDecrementItem(cartItem.uid) },
                            onRemove = { onRemoveItem(cartItem.uid) }
                        )
                    }
                }
            }

            // 4. Bar Bawah Jumlah & Bayar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (discount > 0.0 || tax > 0.0) {
                                    "Jumlah Bil (Sub: ${CurrencyFormatter.format(subtotal, currency)})"
                                } else {
                                    "Jumlah Bil"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyFormatter.format(grandTotal, currency),
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = JetBrainsMono,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Button(
                            onClick = {
                                if (cartState.items.isEmpty()) {
                                    onShowMessage("Sila tambah item belian terlebih dahulu.")
                                } else {
                                    onUpdateAmountPaid(formatEditableAmount(grandTotal, currency))
                                    showCheckoutSheet = true
                                }
                            },
                            enabled = cartState.items.isNotEmpty(),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("checkout_print_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Bayar & Cetak")
                        }
                    }
                }
            }
        }
    }

    if (showCheckoutSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val previewPayload = onBuildPayload(activeTemplate)
        val previewText = EscPosReceiptFormatter.formatPlainText(activeTemplate, previewPayload)
        val enteredPaid = cartState.amountPaidInput.toDoubleOrNull() ?: 0.0
        val isCashShort = cartState.paymentMethod == "Tunai" && enteredPaid + 0.001 < previewPayload.totalAmount
        val cashShortAmount = (previewPayload.totalAmount - enteredPaid).coerceAtLeast(0.0)

        ModalBottomSheet(
            onDismissRequest = { showCheckoutSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Pembayaran & Pratonton Resit",
                    style = MaterialTheme.typography.titleLarge
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Tunai", "QR", "Kad", "Pindahan").forEach { method ->
                        FilterChip(
                            selected = cartState.paymentMethod == method,
                            onClick = {
                                onUpdatePaymentMethod(method)
                                if (method != "Tunai") {
                                    onUpdateAmountPaid(formatEditableAmount(grandTotal, currency))
                                }
                            },
                            label = { Text(method) },
                            modifier = Modifier.testTag("payment_method_${method.lowercase()}")
                        )
                    }
                }

                if (cartState.paymentMethod == "Tunai") {
                    OutlinedTextField(
                        value = cartState.amountPaidInput,
                        onValueChange = { raw ->
                            onUpdateAmountPaid(sanitizeDecimalInput(raw))
                        },
                        label = { Text("Jumlah Diterima ($currency)") },
                        singleLine = true,
                        isError = isCashShort,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        leadingIcon = {
                            Icon(Icons.Rounded.Payments, contentDescription = null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("amount_paid_input")
                    )

                    val quickCashValues = if (currency.equals("Rp", ignoreCase = true)) {
                        listOf(
                            "Tepat" to grandTotal,
                            "20rb" to 20000.0,
                            "50rb" to 50000.0,
                            "100rb" to 100000.0
                        )
                    } else {
                        listOf(
                            "Tepat" to grandTotal,
                            "$currency 10" to 10.0,
                            "$currency 50" to 50.0,
                            "$currency 100" to 100.0
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickCashValues.forEach { (label, value) ->
                            FilledTonalButton(
                                onClick = {
                                    onUpdateAmountPaid(formatEditableAmount(value, currency))
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCashShort) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Jumlah: ${CurrencyFormatter.format(previewPayload.totalAmount, currency)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMono,
                                color = if (isCashShort) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                            Text(
                                text = if (isCashShort) {
                                    "Bayaran kurang: ${CurrencyFormatter.format(cashShortAmount, currency)}"
                                } else {
                                    "Baki: ${CurrencyFormatter.format(previewPayload.changeAmount, currency)}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = JetBrainsMono,
                                color = if (isCashShort) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        }
                        if (isCashShort) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Bayaran tidak mencukupi",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                ThermalReceiptPreviewCard(
                    receiptText = previewText,
                    paperWidthMm = activeTemplate.paperWidthMm,
                    headerLabel = "Resit (${activeTemplate.templateName})",
                    onCopyClick = {
                        copyTextToClipboard(context, previewText)
                        onShowMessage("Teks resit disalin ke papan keratan.")
                    },
                    onShareClick = {
                        shareReceiptText(context, previewText)
                    }
                )

                if (connectionState !is PrinterConnectionState.Connected) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showCheckoutSheet = false
                                onGoToPrinter()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Pencetak Bluetooth belum disambung. Ketik di sini untuk menyambung pencetak, atau pilih Simpan Sahaja.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onCompleteTransaction(false)
                            discountInput = ""
                            showCheckoutSheet = false
                        },
                        enabled = !isCashShort,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_offline_only_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan Sahaja")
                    }

                    Button(
                        onClick = {
                            onCompleteTransaction(true)
                            discountInput = ""
                            showCheckoutSheet = false
                        },
                        enabled = !isCashShort,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("print_and_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Cetak & Simpan")
                    }
                }
            }
        }
    }

    if (showManageCatalogDialog) {
        var newName by remember { mutableStateOf("") }
        var newPrice by remember { mutableStateOf("") }
        var newCategory by remember { mutableStateOf("Umum") }

        AlertDialog(
            onDismissRequest = { showManageCatalogDialog = false },
            title = { Text("Urus Produk Pantas") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Nama Produk Baharu") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newPrice,
                            onValueChange = { raw -> newPrice = sanitizeDecimalInput(raw) },
                            label = { Text("Harga ($currency)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newCategory,
                            onValueChange = { newCategory = it },
                            label = { Text("Kategori") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            val price = newPrice.toDoubleOrNull() ?: 0.0
                            if (newName.isNotBlank()) {
                                onCreateCatalogItem(newName, price, newCategory)
                                newName = ""
                                newPrice = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Produk")
                    }

                    if (quickItems.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Senarai Produk Tersimpan (${quickItems.size})",
                            style = MaterialTheme.typography.labelLarge
                        )
                        quickItems.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "${item.category} · ${CurrencyFormatter.format(item.price, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMono,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteCatalogItem(item) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Padam produk",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showManageCatalogDialog = false }) {
                    Text("Selesai")
                }
            }
        )
    }
}

@Composable
private fun QuickCatalogChip(
    item: QuickItemEntity,
    currency: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.category,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = CurrencyFormatter.format(item.price, currency),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CartItemRow(
    item: CartItem,
    currency: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${CurrencyFormatter.format(item.unitPrice, currency)} x ${item.quantity} = ${CurrencyFormatter.format(item.lineTotal, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onDecrement,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Kurangkan item",
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "${item.quantity}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                FilledTonalIconButton(
                    onClick = onIncrement,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambahkan item",
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Padam daripada troli",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

internal fun sanitizeDecimalInput(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot) {
            hasDot = true
            sb.append(ch)
        }
    }
    return sb.toString()
}

private fun formatEditableAmount(amount: Double, currency: String): String {
    val isZeroDecimal = currency.equals("Rp", ignoreCase = true) || currency.equals("IDR", ignoreCase = true)
    return if (isZeroDecimal || amount % 1.0 == 0.0) {
        amount.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", amount)
    }
}

fun copyTextToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Resit Termal", text))
}

fun shareReceiptText(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Kongsi Teks Resit"))
}
