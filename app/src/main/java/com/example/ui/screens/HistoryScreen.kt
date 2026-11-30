package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ReceiptTemplateEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionWithItems
import com.example.printer.CurrencyFormatter
import com.example.ui.components.ThermalReceiptPreviewCard
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class DateRangeFilter(val label: String) {
    ALL("Semua Tarikh"),
    TODAY("Hari Ini"),
    LAST_7_DAYS("7 Hari Lepas"),
    THIS_MONTH("Bulan Ini"),
    CUSTOM("Pilih Julat")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    transactions: List<TransactionWithItems>,
    todayCount: Int,
    todayRevenue: Double,
    activeTemplate: ReceiptTemplateEntity,
    onReprint: (TransactionWithItems) -> Unit,
    onDelete: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Semua") }
    var selectedDateFilter by remember { mutableStateOf(DateRangeFilter.ALL) }
    var customStartMillis by remember { mutableStateOf<Long?>(null) }
    var customEndMillis by remember { mutableStateOf<Long?>(null) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var selectedTx by remember { mutableStateOf<TransactionWithItems?>(null) }

    val currency = activeTemplate.currencySymbol

    val startOfToday = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val startOf7DaysAgo = remember(startOfToday) {
        startOfToday - (6L * 24L * 60L * 60L * 1000L)
    }
    val startOfMonth = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val (todayCash, todayDigital, unprintedCount) = remember(transactions, startOfToday) {
        var cash = 0.0
        var digital = 0.0
        var unprinted = 0
        transactions.forEach { item ->
            val tx = item.transaction
            if (tx.printStatus != TransactionEntity.PRINT_STATUS_PRINTED) {
                unprinted++
            }
            if (tx.timestamp >= startOfToday) {
                if (tx.paymentMethod.equals("Tunai", ignoreCase = true)) {
                    cash += tx.totalAmount
                } else {
                    digital += tx.totalAmount
                }
            }
        }
        Triple(cash, digital, unprinted)
    }

    val filteredTransactions = remember(
        transactions,
        searchQuery,
        selectedFilter,
        selectedDateFilter,
        customStartMillis,
        customEndMillis,
        startOfToday,
        startOf7DaysAgo,
        startOfMonth
    ) {
        transactions.filter { txWithItems ->
            val tx = txWithItems.transaction
            val matchesDate = when (selectedDateFilter) {
                DateRangeFilter.ALL -> true
                DateRangeFilter.TODAY -> tx.timestamp >= startOfToday
                DateRangeFilter.LAST_7_DAYS -> tx.timestamp >= startOf7DaysAgo
                DateRangeFilter.THIS_MONTH -> tx.timestamp >= startOfMonth
                DateRangeFilter.CUSTOM -> {
                    val s = customStartMillis
                    val e = customEndMillis
                    when {
                        s != null && e != null -> tx.timestamp in s..e
                        s != null -> tx.timestamp >= s
                        else -> true
                    }
                }
            }
            val matchesFilter = when (selectedFilter) {
                "Tunai" -> tx.paymentMethod.equals("Tunai", ignoreCase = true)
                "QR" -> tx.paymentMethod.equals("QR", ignoreCase = true) ||
                    tx.paymentMethod.equals("QRIS", ignoreCase = true)
                "Kad" -> tx.paymentMethod.equals("Kad", ignoreCase = true)
                "Belum Cetak" -> tx.printStatus != TransactionEntity.PRINT_STATUS_PRINTED
                else -> true
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                tx.receiptNumber.lowercase().contains(q) ||
                tx.customerName.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) ||
                txWithItems.items.any { it.itemName.lowercase().contains(q) }
            matchesDate && matchesFilter && matchesQuery
        }
    }

    val filteredRevenue = remember(filteredTransactions) {
        filteredTransactions.sumOf { it.transaction.totalAmount }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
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
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Ringkasan Hari Ini (Room Tempatan)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = CurrencyFormatter.format(todayRevenue, currency),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontFamily = JetBrainsMono,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$todayCount",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = JetBrainsMono,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Transaksi",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryMetricPill(
                                label = "Tunai",
                                value = CurrencyFormatter.format(todayCash, currency),
                                modifier = Modifier.weight(1f)
                            )
                            SummaryMetricPill(
                                label = "QR / Kad",
                                value = CurrencyFormatter.format(todayDigital, currency),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari no. resit, item, atau pelanggan...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Padam carian")
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )
            }

            // Penapis Julat Tarikh (termasuk Pilih Julat Tersuai)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DateRangeFilter.entries) { range ->
                        val isCustomActive = range == DateRangeFilter.CUSTOM &&
                            selectedDateFilter == DateRangeFilter.CUSTOM &&
                            customStartMillis != null
                        val chipLabel = if (isCustomActive) {
                            formatCustomRangeLabel(customStartMillis!!, customEndMillis ?: customStartMillis!!)
                        } else {
                            range.label
                        }
                        FilterChip(
                            selected = selectedDateFilter == range,
                            onClick = {
                                if (range == DateRangeFilter.CUSTOM) {
                                    showDateRangePicker = true
                                } else {
                                    selectedDateFilter = range
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (range == DateRangeFilter.CUSTOM) {
                                        Icons.Rounded.DateRange
                                    } else {
                                        Icons.Rounded.CalendarToday
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = { Text(chipLabel) },
                            modifier = Modifier.testTag("date_filter_${range.name.lowercase()}")
                        )
                    }
                }
            }

            // Penapis Kaedah & Status Cetak
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val filters = listOf(
                        "Semua" to "Semua",
                        "Tunai" to "Tunai",
                        "QR" to "QR",
                        "Kad" to "Kad",
                        "Belum Cetak" to if (unprintedCount > 0) "Belum Cetak ($unprintedCount)" else "Belum Cetak"
                    )
                    items(filters) { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (filteredTransactions.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filteredTransactions.size} rekod dijumpai",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Jumlah: ${CurrencyFormatter.format(filteredRevenue, currency)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (filteredTransactions.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = if (transactions.isEmpty()) {
                                    "Tiada rekod transaksi disimpan"
                                } else {
                                    "Tiada rekod sepadan dengan penapis"
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (transactions.isEmpty()) {
                                    "Semua transaksi bayaran yang dibuat di Kaunter disimpan automatik dalam Room Database telefon tanpa internet."
                                } else {
                                    "Cuba tukar kata kunci carian, kaedah bayaran, atau julat tarikh yang dipilih."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (transactions.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedFilter = "Semua"
                                        selectedDateFilter = DateRangeFilter.ALL
                                    }
                                ) {
                                    Text("Set Semula Penapis")
                                }
                            }
                        }
                    }
                }
            } else {
                items(filteredTransactions, key = { it.transaction.id }) { txWithItems ->
                    TransactionHistoryCard(
                        txWithItems = txWithItems,
                        currency = currency,
                        onClick = { selectedTx = txWithItems }
                    )
                }
            }
        }
    }

    if (showDateRangePicker) {
        val dateRangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = customStartMillis,
            initialSelectedEndDateMillis = customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val utcStart = dateRangeState.selectedStartDateMillis
                        val utcEnd = dateRangeState.selectedEndDateMillis ?: utcStart
                        if (utcStart != null) {
                            customStartMillis = utcMidnightToLocalStartOfDay(utcStart)
                            customEndMillis = utcMidnightToLocalEndOfDay(utcEnd ?: utcStart)
                            selectedDateFilter = DateRangeFilter.CUSTOM
                        }
                        showDateRangePicker = false
                    },
                    enabled = dateRangeState.selectedStartDateMillis != null
                ) {
                    Text("Guna Julat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DateRangePicker(
                state = dateRangeState,
                title = {
                    Text(
                        text = "Pilih Julat Tarikh Jualan",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                },
                modifier = Modifier.height(480.dp)
            )
        }
    }

    selectedTx?.let { currentTx ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val tx = currentTx.transaction
        ModalBottomSheet(
            onDismissRequest = { selectedTx = null },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = tx.receiptNumber,
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = JetBrainsMono
                        )
                        Text(
                            text = formatTimestamp(tx.timestamp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PrintStatusBadge(status = tx.printStatus)
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Butiran Item & Ringkasan Jualan",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (tx.customerName.isNotBlank()) {
                            DetailKeyValueRow("Pelanggan", tx.customerName)
                        }
                        DetailKeyValueRow("Kaedah Bayaran", tx.paymentMethod)
                        HorizontalDivider()

                        currentTx.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.itemName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${item.quantity} x ${CurrencyFormatter.format(item.unitPrice, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMono,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CurrencyFormatter.format(item.lineTotal, currency),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        HorizontalDivider()
                        DetailKeyValueRow("Subjumlah", CurrencyFormatter.format(tx.subtotal, currency), mono = true)
                        if (tx.discountAmount > 0.0) {
                            DetailKeyValueRow("Diskaun", "-${CurrencyFormatter.format(tx.discountAmount, currency)}", mono = true)
                        }
                        if (tx.taxAmount > 0.0) {
                            DetailKeyValueRow("Cukai", CurrencyFormatter.format(tx.taxAmount, currency), mono = true)
                        }
                        DetailKeyValueRow(
                            label = "Jumlah Keseluruhan",
                            value = CurrencyFormatter.format(tx.totalAmount, currency),
                            mono = true,
                            bold = true
                        )
                        DetailKeyValueRow("Bayar", CurrencyFormatter.format(tx.amountPaid, currency), mono = true)
                        DetailKeyValueRow("Baki", CurrencyFormatter.format(tx.changeAmount, currency), mono = true)
                    }
                }

                ThermalReceiptPreviewCard(
                    receiptText = tx.renderedReceiptText,
                    paperWidthMm = tx.paperWidthMm,
                    headerLabel = "Salinan Resit Termal",
                    onCopyClick = {
                        copyTextToClipboard(context, tx.renderedReceiptText)
                        onShowMessage("Teks resit disalin ke papan keratan.")
                    },
                    onShareClick = {
                        shareReceiptText(context, tx.renderedReceiptText)
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDelete(tx.id)
                            selectedTx = null
                        },
                        modifier = Modifier
                            .weight(0.8f)
                            .height(48.dp)
                            .testTag("delete_transaction_button")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Padam", color = MaterialTheme.colorScheme.error)
                    }

                    Button(
                        onClick = {
                            onReprint(currentTx)
                            selectedTx = null
                        },
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("reprint_transaction_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cetak Semula")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailKeyValueRow(
    label: String,
    value: String,
    mono: Boolean = false,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontFamily = if (mono) JetBrainsMono else MaterialTheme.typography.bodySmall.fontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SummaryMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun TransactionHistoryCard(
    txWithItems: TransactionWithItems,
    currency: String,
    onClick: () -> Unit
) {
    val tx = txWithItems.transaction
    val itemsSummary = remember(txWithItems.items) {
        txWithItems.items.joinToString(", ") { "${it.quantity}x ${it.itemName}" }
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = tx.receiptNumber,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMono
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = tx.paymentMethod,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (itemsSummary.isNotBlank()) {
                    Text(
                        text = itemsSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${txWithItems.items.sumOf { it.quantity }} item · ${formatTimestamp(tx.timestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = CurrencyFormatter.format(tx.totalAmount, currency),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                PrintStatusBadge(status = tx.printStatus)
            }
        }
    }
}

@Composable
private fun PrintStatusBadge(status: String) {
    val (bg, fg, icon) = when (status) {
        TransactionEntity.PRINT_STATUS_PRINTED -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Rounded.CheckCircle
        )
        TransactionEntity.PRINT_STATUS_FAILED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error,
            Icons.Rounded.ErrorOutline
        )
        else -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.Schedule
        )
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

private fun utcMidnightToLocalStartOfDay(utcMillis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMillis
    }
    return Calendar.getInstance().apply {
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun utcMidnightToLocalEndOfDay(utcMillis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMillis
    }
    return Calendar.getInstance().apply {
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 23, 59, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}

private fun formatCustomRangeLabel(startMillis: Long, endMillis: Long): String {
    val fmt = SimpleDateFormat("dd MMM", Locale.getDefault())
    val startStr = fmt.format(Date(startMillis))
    val endStr = fmt.format(Date(endMillis))
    return if (startStr == endStr) startStr else "$startStr - $endStr"
}

private fun formatTimestamp(millis: Long): String {
    return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(millis))
}
