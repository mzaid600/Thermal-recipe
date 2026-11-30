package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SavedPrinterInfo
import com.example.printer.BluetoothPrinterDevice
import com.example.printer.PrinterConnectionState
import com.example.ui.theme.JetBrainsMono

@Composable
fun PrinterManagerScreen(
    isBluetoothAvailable: Boolean,
    isBluetoothEnabled: Boolean,
    hasPermissions: Boolean,
    requiredPermissions: Array<String>,
    pairedDevices: List<BluetoothPrinterDevice>,
    discoveredDevices: List<BluetoothPrinterDevice>,
    isScanning: Boolean,
    connectionState: PrinterConnectionState,
    lastSavedPrinter: SavedPrinterInfo?,
    onPermissionsResult: () -> Unit,
    onRefreshDevices: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (BluetoothPrinterDevice) -> Unit,
    onReconnectLast: () -> Unit,
    onDisconnect: () -> Unit,
    onTestPrint: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onPermissionsResult()
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshDevices()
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                when (connectionState) {
                    is PrinterConnectionState.Connected -> {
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
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BluetoothConnected,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier
                                                .padding(10.dp)
                                                .size(24.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pencetak Disambung (SPP Tempatan)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = connectionState.device.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = connectionState.device.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMono,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onDisconnect,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("disconnect_printer_button")
                                    ) {
                                        Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Putuskan")
                                    }
                                    Button(
                                        onClick = onTestPrint,
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(48.dp)
                                            .testTag("test_print_button")
                                    ) {
                                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Ujian Cetak")
                                    }
                                }
                            }
                        }
                    }

                    is PrinterConnectionState.Connecting -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                Column {
                                    Text(
                                        text = "Menyambung ke ${connectionState.device.name}...",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Membuka saluran Bluetooth RFCOMM tempatan",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    is PrinterConnectionState.Error -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Gagal Menyambung Pencetak",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = connectionState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                if (connectionState.device != null) {
                                    Button(
                                        onClick = { onConnectDevice(connectionState.device) },
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Text("Cuba Sambung Semula")
                                    }
                                }
                            }
                        }
                    }

                    PrinterConnectionState.Disconnected -> {
                        if (lastSavedPrinter != null && isBluetoothEnabled && hasPermissions) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pencetak Terakhir Digunakan",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = lastSavedPrinter.name,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = lastSavedPrinter.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMono,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = onReconnectLast,
                                        modifier = Modifier
                                            .height(44.dp)
                                            .testTag("reconnect_last_printer_button")
                                    ) {
                                        Text("Sambung Pantas")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isBluetoothAvailable) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.BluetoothDisabled, contentDescription = null)
                            Text(
                                text = "Peranti ini tidak mempunyai modul Bluetooth. Anda masih boleh mereka bentuk resit dan menyimpan transaksi secara luar talian.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else if (!hasPermissions && requiredPermissions.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Security, contentDescription = null)
                                Text(
                                    text = "Kebenaran Bluetooth Diperlukan",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = "Benarkan aplikasi mengimbas dan menyambungkan pencetak termal Bluetooth tempatan tanpa akses lokasi atau internet.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = { permissionLauncher.launch(requiredPermissions) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("grant_bluetooth_permission_button")
                            ) {
                                Text("Beri Kebenaran Bluetooth")
                            }
                        }
                    }
                }
            } else if (!isBluetoothEnabled) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.BluetoothDisabled, contentDescription = null)
                                Text(
                                    text = "Bluetooth Belum Diaktifkan",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = "Hidupkan Bluetooth untuk mengesan dan mencetak terus ke pencetak termal.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = {
                                    enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("enable_bluetooth_button")
                            ) {
                                Text("Aktifkan Bluetooth")
                            }
                        }
                    }
                }
            }

            if (isBluetoothAvailable && hasPermissions && isBluetoothEnabled) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { if (isScanning) onStopScan() else onStartScan() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scan_bluetooth_button")
                        ) {
                            Icon(
                                imageVector = if (isScanning) Icons.Rounded.BluetoothSearching else Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isScanning) "Henti Imbasan" else "Imbas Pencetak Berdekatan")
                        }

                        FilledTonalButton(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SettingsBluetooth,
                                contentDescription = "Tetapan Bluetooth Android",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (isScanning) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "Sedang mengimbas peranti Bluetooth termal di sekitar...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (discoveredDevices.isNotEmpty()) {
                    item {
                        Text(
                            text = "Peranti Ditemui (${discoveredDevices.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(discoveredDevices, key = { "scan_${it.address}" }) { device ->
                        BluetoothDeviceCard(
                            device = device,
                            isConnected = (connectionState as? PrinterConnectionState.Connected)?.device?.address == device.address,
                            onConnect = { onConnectDevice(device) }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Peranti Dipasangkan (${pairedDevices.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        IconButton(
                            onClick = onRefreshDevices,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Muat semula senarai peranti")
                        }
                    }
                }

                if (pairedDevices.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Tiada peranti yang dipasangkan",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Tekan \"Imbas Pencetak Berdekatan\" atau pasangkan pencetak dahulu dalam Tetapan Bluetooth (PIN lazim: 0000 atau 1234).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(pairedDevices, key = { "paired_${it.address}" }) { device ->
                        BluetoothDeviceCard(
                            device = device,
                            isConnected = (connectionState as? PrinterConnectionState.Connected)?.device?.address == device.address,
                            onConnect = { onConnectDevice(device) }
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Panduan Sambungan Luar Talian (SPP/ESC-POS)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "• Sambungan terus daripada telefon ke pencetak termal melalui Bluetooth Classic RFCOMM (tanpa Wi-Fi atau data internet).\n• Menyokong pencetak 58mm & 80mm (Xprinter, Rongta, Eppos, Sunmi, Epson TM, Goojprt, ZJ).\n• Jika gagal menyambung, pastikan pencetak dihidupkan, tidak disambung ke telefon lain, dan kertas resit terpasang.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothDeviceCard(
    device: BluetoothPrinterDevice,
    isConnected: Boolean,
    onConnect: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (device.isLikelyPrinter) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Icon(
                        imageVector = if (device.isLikelyPrinter) Icons.Rounded.Print else Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = if (device.isLikelyPrinter) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .padding(10.dp)
                            .size(20.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (device.isLikelyPrinter) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Pencetak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append(device.address)
                            if (device.rssi != null) append(" · ${device.rssi} dBm")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isConnected) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Disambung",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onConnect,
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("Sambung")
                }
            }
        }
    }
}
