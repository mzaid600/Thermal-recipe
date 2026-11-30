package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.data.local.ReceiptTemplateEntity
import com.example.printer.CurrencyFormatter
import com.example.printer.EscPosReceiptFormatter
import com.example.printer.PrinterConnectionState
import com.example.printer.ReceiptLineItem
import com.example.printer.ReceiptPayload
import com.example.ui.components.ThermalReceiptPreviewCard
import com.example.ui.theme.JetBrainsMono
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDesignerScreen(
    draftTemplate: ReceiptTemplateEntity,
    templates: List<ReceiptTemplateEntity>,
    designerItems: List<ReceiptLineItem>,
    designerDiscount: Double,
    designerPaymentMethod: String,
    designerAmountPaid: Double,
    designerPayload: ReceiptPayload,
    hasCartItems: Boolean,
    connectionState: PrinterConnectionState,
    isExpandedWidth: Boolean,
    onUpdateTemplate: ((ReceiptTemplateEntity) -> ReceiptTemplateEntity) -> Unit,
    onSaveTemplate: () -> Unit,
    onSaveAsNewTemplate: (String) -> Unit,
    onSelectTemplate: (ReceiptTemplateEntity) -> Unit,
    onDeleteTemplate: (ReceiptTemplateEntity) -> Unit,
    onAddDesignerItem: (String, Int, Double) -> Unit,
    onRemoveDesignerItem: (Int) -> Unit,
    onUpdateDesignerDiscount: (Double) -> Unit,
    onUpdateDesignerPayment: (String, Double) -> Unit,
    onLoadCartIntoDesigner: () -> Unit,
    onResetDesignerSamples: () -> Unit,
    onPrintPreview: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) }
    var showSaveNewDialog by remember { mutableStateOf(false) }

    val formattedPreview = remember(draftTemplate, designerPayload) {
        EscPosReceiptFormatter.formatPlainText(draftTemplate, designerPayload)
    }

    val editorContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Templat Susun Atur Resit",
                        style = MaterialTheme.typography.titleSmall
                    )
                    TextButton(
                        onClick = { showSaveNewDialog = true },
                        modifier = Modifier.testTag("save_new_preset_button")
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Templat Baharu")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(templates, key = { it.id }) { tpl ->
                        FilterChip(
                            selected = tpl.id == draftTemplate.id,
                            onClick = { onSelectTemplate(tpl) },
                            label = { Text("${tpl.templateName} (${tpl.paperWidthMm}mm)") },
                            trailingIcon = if (templates.size > 1 && tpl.id == draftTemplate.id) {
                                {
                                    IconButton(
                                        onClick = { onDeleteTemplate(tpl) },
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Padam templat",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            } else null
                        )
                    }
                }
            }

            val tabs = listOf("Header", "Item & Jumlah", "Footer", "Cetak")
            PrimaryTabRow(selectedTabIndex = selectedSection) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedSection == index,
                        onClick = { selectedSection = index },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("designer_tab_$index")
                    )
                }
            }

            when (selectedSection) {
                0 -> HeaderDesignerSection(
                    template = draftTemplate,
                    onUpdateTemplate = onUpdateTemplate
                )
                1 -> ItemsAndTotalsDesignerSection(
                    template = draftTemplate,
                    items = designerItems,
                    discount = designerDiscount,
                    paymentMethod = designerPaymentMethod,
                    amountPaid = designerAmountPaid,
                    designerPayload = designerPayload,
                    hasCartItems = hasCartItems,
                    onUpdateTemplate = onUpdateTemplate,
                    onAddItem = onAddDesignerItem,
                    onRemoveItem = onRemoveDesignerItem,
                    onUpdateDiscount = onUpdateDesignerDiscount,
                    onUpdatePayment = onUpdateDesignerPayment,
                    onLoadCartIntoDesigner = onLoadCartIntoDesigner,
                    onResetDesignerSamples = onResetDesignerSamples
                )
                2 -> FooterDesignerSection(
                    template = draftTemplate,
                    onUpdateTemplate = onUpdateTemplate
                )
                3 -> HardwarePrinterSection(
                    template = draftTemplate,
                    onUpdateTemplate = onUpdateTemplate
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSaveTemplate,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_template_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Rekaan")
                }

                Button(
                    onClick = onPrintPreview,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_print_design_button")
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (connectionState is PrinterConnectionState.Connected) "Cetak Ujian"
                        else "Cetak (Luar Talian)"
                    )
                }
            }
        }
    }

    val previewContent: @Composable () -> Unit = {
        ThermalReceiptPreviewCard(
            receiptText = formattedPreview,
            paperWidthMm = draftTemplate.paperWidthMm,
            headerLabel = "Format Teks Pencetak Termal",
            onCopyClick = {
                copyTextToClipboard(context, formattedPreview)
                onShowMessage("Teks susun atur resit disalin ke papan keratan.")
            },
            onShareClick = {
                shareReceiptText(context, formattedPreview)
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (isExpandedWidth) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1100.dp)
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.15f)
                        .verticalScroll(rememberScrollState())
                ) {
                    editorContent()
                }
                Column(
                    modifier = Modifier
                        .weight(0.85f)
                        .verticalScroll(rememberScrollState())
                ) {
                    previewContent()
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                previewContent()
                HorizontalDivider()
                editorContent()
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showSaveNewDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveNewDialog = false },
            title = { Text("Simpan Sebagai Templat Baharu") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Nama Templat (cth: Resit Kafe 58mm)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (presetName.isNotBlank()) {
                            onSaveAsNewTemplate(presetName)
                            showSaveNewDialog = false
                        }
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveNewDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun HeaderDesignerSection(
    template: ReceiptTemplateEntity,
    onUpdateTemplate: ((ReceiptTemplateEntity) -> ReceiptTemplateEntity) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "Saiz Kertas Termal", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = template.paperWidthMm == 58,
                    onClick = { onUpdateTemplate { it.copy(paperWidthMm = 58) } },
                    label = { Text("58mm (32 Aksara)") },
                    modifier = Modifier.testTag("paper_58mm_chip")
                )
                FilterChip(
                    selected = template.paperWidthMm >= 80,
                    onClick = { onUpdateTemplate { it.copy(paperWidthMm = 80) } },
                    label = { Text("80mm (48 Aksara)") },
                    modifier = Modifier.testTag("paper_80mm_chip")
                )
            }

            OutlinedTextField(
                value = template.headerTitle,
                onValueChange = { value -> onUpdateTemplate { it.copy(headerTitle = value) } },
                label = { Text("Teks Header Utama (Nama Kedai / Perniagaan)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("header_title_input")
            )

            OutlinedTextField(
                value = template.headerSubtitle,
                onValueChange = { value -> onUpdateTemplate { it.copy(headerSubtitle = value) } },
                label = { Text("Sub-Header (Alamat, Telefon, Media Sosial)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("header_subtitle_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Penjajaran Header", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = template.headerAlignment == ReceiptTemplateEntity.ALIGN_CENTER,
                        onClick = {
                            onUpdateTemplate { it.copy(headerAlignment = ReceiptTemplateEntity.ALIGN_CENTER) }
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.FormatAlignCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Tengah") }
                    )
                    FilterChip(
                        selected = template.headerAlignment == ReceiptTemplateEntity.ALIGN_LEFT,
                        onClick = {
                            onUpdateTemplate { it.copy(headerAlignment = ReceiptTemplateEntity.ALIGN_LEFT) }
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.FormatAlignLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Kiri") }
                    )
                }
            }

            DesignerToggleRow(
                label = "Tajuk Header Besar & Tebal (ESC/POS)",
                checked = template.headerDoubleSize,
                onCheckedChange = { checked -> onUpdateTemplate { it.copy(headerDoubleSize = checked) } }
            )
            DesignerToggleRow(
                label = "Papar Nombor Resit",
                checked = template.showReceiptNumber,
                onCheckedChange = { checked -> onUpdateTemplate { it.copy(showReceiptNumber = checked) } }
            )
            DesignerToggleRow(
                label = "Papar Tarikh & Masa",
                checked = template.showDateTime,
                onCheckedChange = { checked -> onUpdateTemplate { it.copy(showDateTime = checked) } }
            )
            DesignerToggleRow(
                label = "Papar Nama Juruwang",
                checked = template.showCashierName,
                onCheckedChange = { checked -> onUpdateTemplate { it.copy(showCashierName = checked) } }
            )
            if (template.showCashierName) {
                OutlinedTextField(
                    value = template.cashierName,
                    onValueChange = { value -> onUpdateTemplate { it.copy(cashierName = value) } },
                    label = { Text("Nama Juruwang") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ItemsAndTotalsDesignerSection(
    template: ReceiptTemplateEntity,
    items: List<ReceiptLineItem>,
    discount: Double,
    paymentMethod: String,
    amountPaid: Double,
    designerPayload: ReceiptPayload,
    hasCartItems: Boolean,
    onUpdateTemplate: ((ReceiptTemplateEntity) -> ReceiptTemplateEntity) -> Unit,
    onAddItem: (String, Int, Double) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onUpdateDiscount: (Double) -> Unit,
    onUpdatePayment: (String, Double) -> Unit,
    onLoadCartIntoDesigner: () -> Unit,
    onResetDesignerSamples: () -> Unit
) {
    var newItemName by remember { mutableStateOf("") }
    var newItemQty by remember { mutableStateOf("1") }
    var newItemPrice by remember { mutableStateOf("") }
    var taxPercentInput by remember(template.id) {
        mutableStateOf(
            if (template.taxPercent == 0.0) ""
            else if (template.taxPercent % 1.0 == 0.0) template.taxPercent.toInt().toString()
            else template.taxPercent.toString()
        )
    }
    var discStr by remember(template.id) {
        mutableStateOf(
            if (discount == 0.0) ""
            else if (discount % 1.0 == 0.0) discount.toLong().toString()
            else discount.toString()
        )
    }
    var paidStr by remember(template.id) {
        mutableStateOf(
            if (amountPaid == 0.0) ""
            else if (amountPaid % 1.0 == 0.0) amountPaid.toLong().toString()
            else amountPaid.toString()
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Format Baris & Mata Wang", style = MaterialTheme.typography.titleSmall)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("RM", "SGD", "Rp", "$").forEach { sym ->
                        FilterChip(
                            selected = template.currencySymbol == sym,
                            onClick = { onUpdateTemplate { it.copy(currencySymbol = sym) } },
                            label = { Text(sym) }
                        )
                    }
                }

                Text("Gaya Garis Pemisah", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ReceiptTemplateEntity.DIVIDER_DASH to "---",
                        ReceiptTemplateEntity.DIVIDER_EQUALS to "===",
                        ReceiptTemplateEntity.DIVIDER_STAR to "***",
                        ReceiptTemplateEntity.DIVIDER_DOT to "..."
                    ).forEach { (styleKey, label) ->
                        FilterChip(
                            selected = template.dividerStyle == styleKey,
                            onClick = { onUpdateTemplate { it.copy(dividerStyle = styleKey) } },
                            label = { Text(label, fontFamily = JetBrainsMono) }
                        )
                    }
                }

                DesignerToggleRow(
                    label = "Perincian Kuantiti x Harga pada Baris Baharu",
                    checked = template.showItemUnitPrice,
                    onCheckedChange = { v -> onUpdateTemplate { it.copy(showItemUnitPrice = v) } }
                )
                DesignerToggleRow(
                    label = "Jumlah Harga Cetak Tebal & Besar",
                    checked = template.totalBoldLarge,
                    onCheckedChange = { v -> onUpdateTemplate { it.copy(totalBoldLarge = v) } }
                )
                DesignerToggleRow(
                    label = "Papar Butiran Bayar & Baki",
                    checked = template.showPaymentDetail,
                    onCheckedChange = { v -> onUpdateTemplate { it.copy(showPaymentDetail = v) } }
                )
                DesignerToggleRow(
                    label = "Aktifkan Baris Cukai / SST",
                    checked = template.showTaxLine,
                    onCheckedChange = { v -> onUpdateTemplate { it.copy(showTaxLine = v) } }
                )

                if (template.showTaxLine) {
                    OutlinedTextField(
                        value = taxPercentInput,
                        onValueChange = { raw ->
                            val clean = sanitizeDecimalInput(raw)
                            taxPercentInput = clean
                            onUpdateTemplate { it.copy(taxPercent = clean.toDoubleOrNull() ?: 0.0) }
                        },
                        label = { Text("Peratusan Cukai (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Senarai Item Belian & Jumlah Harga",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Tambah atau ubah item belian di bawah untuk melihat hasil format terus pada kertas termal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasCartItems) {
                        FilledTonalButton(
                            onClick = onLoadCartIntoDesigner,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Muat dari Kaunter", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onResetDesignerSamples()
                            discStr = ""
                            paidStr = "20"
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Set Contoh", maxLines = 1)
                    }
                }

                OutlinedTextField(
                    value = newItemName,
                    onValueChange = { newItemName = it },
                    label = { Text("Nama Item Belian") },
                    placeholder = { Text("Contoh: Beras 5kg") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("designer_item_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newItemQty,
                        onValueChange = { raw -> newItemQty = raw.filter { it.isDigit() } },
                        label = { Text("Kuantiti") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.35f)
                    )
                    OutlinedTextField(
                        value = newItemPrice,
                        onValueChange = { raw -> newItemPrice = sanitizeDecimalInput(raw) },
                        label = { Text("Harga (${template.currencySymbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(0.65f)
                            .testTag("designer_item_price_input")
                    )
                }

                Button(
                    onClick = {
                        val qty = newItemQty.toIntOrNull() ?: 1
                        val price = newItemPrice.toDoubleOrNull() ?: 0.0
                        if (newItemName.isNotBlank()) {
                            onAddItem(newItemName, qty, price)
                            newItemName = ""
                            newItemQty = "1"
                            newItemPrice = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("designer_add_item_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah Item ke Susun Atur Resit")
                }

                items.forEachIndexed { idx, item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${item.quantity} x ${CurrencyFormatter.format(item.unitPrice, template.currencySymbol)} = ${CurrencyFormatter.format(item.lineTotal, template.currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMono,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onRemoveItem(idx) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Padam item contoh",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = discStr,
                        onValueChange = { raw ->
                            val clean = sanitizeDecimalInput(raw)
                            discStr = clean
                            onUpdateDiscount(clean.toDoubleOrNull() ?: 0.0)
                        },
                        label = { Text("Diskaun") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidStr,
                        onValueChange = { raw ->
                            val clean = sanitizeDecimalInput(raw)
                            paidStr = clean
                            onUpdatePayment(paymentMethod, clean.toDoubleOrNull() ?: 0.0)
                        },
                        label = { Text("Bayar") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Jumlah Pratonton",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = CurrencyFormatter.format(designerPayload.totalAmount, template.currencySymbol),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FooterDesignerSection(
    template: ReceiptTemplateEntity,
    onUpdateTemplate: ((ReceiptTemplateEntity) -> ReceiptTemplateEntity) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Footer & Mesej Terima Kasih",
                style = MaterialTheme.typography.titleSmall
            )

            OutlinedTextField(
                value = template.footerMessage,
                onValueChange = { msg -> onUpdateTemplate { it.copy(footerMessage = msg) } },
                label = { Text("Teks Mesej Terima Kasih (Footer)") },
                placeholder = { Text("Terima kasih kerana berbelanja!\nSila simpan resit sebagai bukti bayaran.") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("footer_message_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Penjajaran Footer", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = template.footerAlignment == ReceiptTemplateEntity.ALIGN_CENTER,
                        onClick = {
                            onUpdateTemplate { it.copy(footerAlignment = ReceiptTemplateEntity.ALIGN_CENTER) }
                        },
                        label = { Text("Tengah") }
                    )
                    FilterChip(
                        selected = template.footerAlignment == ReceiptTemplateEntity.ALIGN_LEFT,
                        onClick = {
                            onUpdateTemplate { it.copy(footerAlignment = ReceiptTemplateEntity.ALIGN_LEFT) }
                        },
                        label = { Text("Kiri") }
                    )
                }
            }

            Text(
                text = "Templat Mesej Pantas:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val quickFooters = listOf(
                    "Terima kasih kerana berbelanja!\nSemoga hari anda ceria.",
                    "Terima kasih!\nBarang yang dibeli tidak boleh ditukar.",
                    "Bayaran Selesai.\nPertanyaan & Aduan: 012-345 6789"
                )
                items(quickFooters) { preset ->
                    FilterChip(
                        selected = template.footerMessage == preset,
                        onClick = { onUpdateTemplate { it.copy(footerMessage = preset) } },
                        label = {
                            Text(
                                text = preset.lines().first(),
                                maxLines = 1
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HardwarePrinterSection(
    template: ReceiptTemplateEntity,
    onUpdateTemplate: ((ReceiptTemplateEntity) -> ReceiptTemplateEntity) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Arahan ESC/POS Pencetak Termal", style = MaterialTheme.typography.titleSmall)

            DesignerToggleRow(
                label = "Potong Kertas Automatik (Auto-Cut 80mm)",
                checked = template.autoCutPaper,
                onCheckedChange = { v -> onUpdateTemplate { it.copy(autoCutPaper = v) } }
            )
            DesignerToggleRow(
                label = "Buka Laci Tunai Automatik (Cash Drawer)",
                checked = template.openCashDrawer,
                onCheckedChange = { v -> onUpdateTemplate { it.copy(openCashDrawer = v) } }
            )

            Column {
                Text(
                    text = "Ruang Kertas Bawah: ${template.feedLinesAfterPrint} baris",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = template.feedLinesAfterPrint.toFloat(),
                    onValueChange = { v ->
                        onUpdateTemplate { it.copy(feedLinesAfterPrint = v.roundToInt().coerceIn(1, 8)) }
                    },
                    valueRange = 1f..8f,
                    steps = 6
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bilangan Salinan Cetak", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2).forEach { count ->
                        FilterChip(
                            selected = template.copies == count,
                            onClick = { onUpdateTemplate { it.copy(copies = count) } },
                            label = { Text("$count Salinan") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesignerToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
