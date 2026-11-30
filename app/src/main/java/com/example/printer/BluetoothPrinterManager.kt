package com.example.printer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.local.ReceiptTemplateEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

/**
 * Modul sambungan Bluetooth Classic (RFCOMM / SPP) luar talian untuk mengesan,
 * menyambung, dan mencetak data ESC/POS ke pencetak termal tanpa akses internet.
 */
class BluetoothPrinterManager(private val context: Context) {

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        private val PRINTER_NAME_KEYWORDS = listOf(
            "PRINTER", "THERMAL", "POS", "RPP", "MPT", "MTP", "XP-", "XPRINTER",
            "GP-", "ZJ-", "PT-", "TM-", "EPSON", "BIXOLON", "SUNMI", "EPPOS",
            "IWARE", "VSC", "PANDA", "KASSEN", "CODESOFT", "BLUE", "BT-"
        )
    }

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _isBluetoothAvailable = MutableStateFlow(bluetoothAdapter != null)
    val isBluetoothAvailable: StateFlow<Boolean> = _isBluetoothAvailable.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(bluetoothAdapter?.isEnabled == true)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val _hasPermissions = MutableStateFlow(checkBluetoothPermissions())
    val hasPermissions: StateFlow<Boolean> = _hasPermissions.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<BluetoothPrinterDevice>>(emptyList())
    val pairedDevices: StateFlow<List<BluetoothPrinterDevice>> = _pairedDevices.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<BluetoothPrinterDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<BluetoothPrinterDevice>> = _discoveredDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _connectionState =
        MutableStateFlow<PrinterConnectionState>(PrinterConnectionState.Disconnected)
    val connectionState: StateFlow<PrinterConnectionState> = _connectionState.asStateFlow()

    private var activeSocket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private var receiverRegistered = false

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(
                        BluetoothAdapter.EXTRA_STATE,
                        BluetoothAdapter.ERROR
                    )
                    val enabled = state == BluetoothAdapter.STATE_ON
                    _isBluetoothEnabled.value = enabled
                    if (!enabled) {
                        _isScanning.value = false
                        closeSocketQuietly()
                        _connectionState.value = PrinterConnectionState.Disconnected
                        _pairedDevices.value = emptyList()
                    } else {
                        refreshPairedDevices()
                    }
                }

                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(
                                BluetoothDevice.EXTRA_DEVICE,
                                BluetoothDevice::class.java
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }

                    val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                        .takeIf { it != Short.MIN_VALUE }?.toInt()

                    if (device != null && hasConnectPermission()) {
                        val mapped = mapBluetoothDevice(
                            device,
                            isPaired = device.bondState == BluetoothDevice.BOND_BONDED,
                            rssi = rssi
                        )
                        val current = _discoveredDevices.value.toMutableList()
                        val existingIdx = current.indexOfFirst { it.address == mapped.address }
                        if (existingIdx >= 0) {
                            current[existingIdx] = mapped
                        } else {
                            current.add(mapped)
                        }
                        _discoveredDevices.value = current.sortedByDescending { it.isLikelyPrinter }
                    }
                }

                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                }
            }
        }
    }

    init {
        registerReceiverIfNeeded()
        refreshStatus()
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }
    }

    fun checkBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_CONNECT) &&
                hasPermission(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            hasPermission(Manifest.permission.BLUETOOTH)
        }
    }

    private fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            true
        }
    }

    private fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            true
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun refreshStatus() {
        val adapter = bluetoothAdapter
        _isBluetoothAvailable.value = adapter != null
        _isBluetoothEnabled.value = adapter?.isEnabled == true
        _hasPermissions.value = checkBluetoothPermissions()
        refreshPairedDevices()
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled || !hasConnectPermission()) {
            _pairedDevices.value = emptyList()
            return
        }
        val bonded = adapter.bondedDevices.orEmpty()
            .map { mapBluetoothDevice(it, isPaired = true) }
            .sortedWith(
                compareByDescending<BluetoothPrinterDevice> { it.isLikelyPrinter }
                    .thenBy { it.name.lowercase() }
            )
        _pairedDevices.value = bonded
    }

    @SuppressLint("MissingPermission")
    fun startScan(): Result<Unit> {
        refreshStatus()
        val adapter = bluetoothAdapter
            ?: return Result.failure(IllegalStateException("Peranti ini tidak menyokong Bluetooth."))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth belum diaktifkan."))
        }
        if (!hasScanPermission() || !hasConnectPermission()) {
            return Result.failure(SecurityException("Kebenaran Bluetooth belum diberikan."))
        }

        registerReceiverIfNeeded()
        _discoveredDevices.value = emptyList()
        if (adapter.isDiscovering) {
            adapter.cancelDiscovery()
        }
        val started = adapter.startDiscovery()
        _isScanning.value = started
        return if (started) {
            Result.success(Unit)
        } else {
            Result.failure(IOException("Gagal memulakan imbasan Bluetooth tempatan."))
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val adapter = bluetoothAdapter ?: return
        if (hasScanPermission() && adapter.isDiscovering) {
            adapter.cancelDiscovery()
        }
        _isScanning.value = false
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(device: BluetoothPrinterDevice): Result<BluetoothPrinterDevice> =
        withContext(Dispatchers.IO) {
            val adapter = bluetoothAdapter
                ?: return@withContext Result.failure(
                    IllegalStateException("Penyesuai Bluetooth tidak tersedia.")
                )
            if (!adapter.isEnabled) {
                return@withContext Result.failure(
                    IllegalStateException("Sila aktifkan Bluetooth terlebih dahulu.")
                )
            }
            if (!hasConnectPermission()) {
                return@withContext Result.failure(
                    SecurityException("Kebenaran BLUETOOTH_CONNECT diperlukan.")
                )
            }

            _connectionState.value = PrinterConnectionState.Connecting(device)
            stopScan()
            closeSocketQuietly()

            try {
                val remoteDevice = adapter.getRemoteDevice(device.address)
                val socket = openRfcommSocket(remoteDevice)
                socket.connect()
                activeSocket = socket
                outputStream = socket.outputStream
                refreshPairedDevices()
                val connectedDevice = device.copy(isPaired = remoteDevice.bondState == BluetoothDevice.BOND_BONDED)
                _connectionState.value = PrinterConnectionState.Connected(connectedDevice)
                Result.success(connectedDevice)
            } catch (e: Exception) {
                closeSocketQuietly()
                val msg = "Gagal menyambung ke ${device.name}: ${e.localizedMessage ?: "Pastikan pencetak dalam mod aktif"}"
                _connectionState.value = PrinterConnectionState.Error(msg, device)
                Result.failure(IOException(msg, e))
            }
        }

    suspend fun connectByAddress(address: String, fallbackName: String = "Pencetak Termal"): Result<BluetoothPrinterDevice> {
        val known = (_pairedDevices.value + _discoveredDevices.value)
            .firstOrNull { it.address == address }
            ?: BluetoothPrinterDevice(
                name = fallbackName,
                address = address,
                isPaired = true,
                isLikelyPrinter = true
            )
        return connect(known)
    }

    suspend fun printBytes(bytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        val stream = outputStream
        val socket = activeSocket
        if (stream == null || socket == null || !socket.isConnected) {
            return@withContext Result.failure(
                IllegalStateException("Pencetak termal belum disambungkan.")
            )
        }

        return@withContext try {
            val chunkSize = 512
            var offset = 0
            while (offset < bytes.size) {
                val len = minOf(chunkSize, bytes.size - offset)
                stream.write(bytes, offset, len)
                stream.flush()
                offset += len
                if (offset < bytes.size) {
                    delay(15)
                }
            }
            Result.success(Unit)
        } catch (e: IOException) {
            val currentDevice = (_connectionState.value as? PrinterConnectionState.Connected)?.device
            closeSocketQuietly()
            val errorMsg = "Sambungan terputus semasa mencetak: ${e.localizedMessage ?: "Semak kertas & kuasa pencetak"}"
            _connectionState.value = PrinterConnectionState.Error(errorMsg, currentDevice)
            Result.failure(IOException(errorMsg, e))
        }
    }

    suspend fun printTestReceipt(template: ReceiptTemplateEntity): Result<Unit> {
        val connectedDevice = (_connectionState.value as? PrinterConnectionState.Connected)?.device
            ?: return Result.failure(IllegalStateException("Sila sambungkan pencetak terlebih dahulu."))
        val bytes = EscPosReceiptFormatter.buildTestPrintBytes(template, connectedDevice.name)
        return printBytes(bytes)
    }

    fun disconnect() {
        closeSocketQuietly()
        _connectionState.value = PrinterConnectionState.Disconnected
    }

    fun release() {
        stopScan()
        closeSocketQuietly()
        if (receiverRegistered) {
            try {
                context.unregisterReceiver(bluetoothReceiver)
            } catch (_: IllegalArgumentException) {
            }
            receiverRegistered = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun openRfcommSocket(device: BluetoothDevice): BluetoothSocket {
        try {
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            return socket
        } catch (_: Exception) {
        }
        return try {
            device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
        } catch (_: Exception) {
            val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            method.invoke(device, 1) as BluetoothSocket
        }
    }

    @SuppressLint("MissingPermission")
    private fun mapBluetoothDevice(
        device: BluetoothDevice,
        isPaired: Boolean,
        rssi: Int? = null
    ): BluetoothPrinterDevice {
        val rawName = device.name?.takeIf { it.isNotBlank() } ?: "Peranti Bluetooth"
        val majorClass = device.bluetoothClass?.majorDeviceClass
        val isPrinterClass = majorClass == BluetoothClass.Device.Major.IMAGING ||
            majorClass == BluetoothClass.Device.Major.PERIPHERAL
        val upperName = rawName.uppercase()
        val matchesKeyword = PRINTER_NAME_KEYWORDS.any { upperName.contains(it) }
        return BluetoothPrinterDevice(
            name = rawName,
            address = device.address,
            isPaired = isPaired,
            isLikelyPrinter = isPrinterClass || matchesKeyword,
            rssi = rssi
        )
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(bluetoothReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(bluetoothReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun closeSocketQuietly() {
        try {
            outputStream?.close()
        } catch (_: Exception) {
        }
        try {
            activeSocket?.close()
        } catch (_: Exception) {
        }
        outputStream = null
        activeSocket = null
    }
}
