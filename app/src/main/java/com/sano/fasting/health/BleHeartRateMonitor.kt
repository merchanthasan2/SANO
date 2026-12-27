package com.sano.fasting.health

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Parsed Bluetooth SIG Heart Rate Measurement (`0x2A37`) notification payload. */
data class BleHeartRatePacket(
    val bpm: Int,
    val sensorContact: Boolean?,
    val rrIntervalsMs: List<Int>,
    val hrvRmssdMs: Int?,
)

/** Pure-JVM decoder for Bluetooth SIG Heart Rate Measurement (`0x2A37`) packets. */
object BleHeartRateParser {
    fun parseMeasurement(bytes: ByteArray): BleHeartRatePacket? {
        if (bytes.size < 2) return null
        val flags = bytes[0].toInt() and 0xFF
        var offset = 1

        val isUint16 = (flags and 0x01) != 0
        val bpm = if (isUint16) {
            if (bytes.size < offset + 2) return null
            val v = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
            offset += 2
            v
        } else {
            val v = bytes[offset].toInt() and 0xFF
            offset += 1
            v
        }
        if (bpm !in 25..240) return null

        val sensorContact: Boolean? = if ((flags and 0x04) != 0) {
            (flags and 0x02) != 0
        } else {
            null
        }

        if ((flags and 0x08) != 0) {
            // Skip 2-byte Energy Expended field when present.
            offset += 2
        }

        val rrIntervalsMs = if ((flags and 0x10) != 0) {
            buildList {
                while (offset + 1 < bytes.size) {
                    val rawTicks = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
                    offset += 2
                    val ms = (rawTicks * 1000.0 / 1024.0).roundToInt()
                    if (ms in 250..2500) add(ms)
                }
            }
        } else {
            emptyList()
        }

        val hrvRmssdMs = computeRmssd(rrIntervalsMs)
        return BleHeartRatePacket(
            bpm = bpm,
            sensorContact = sensorContact,
            rrIntervalsMs = rrIntervalsMs,
            hrvRmssdMs = hrvRmssdMs,
        )
    }

    internal fun computeRmssd(rrIntervalsMs: List<Int>): Int? {
        if (rrIntervalsMs.size < 2) return null
        var sumSq = 0.0
        for (i in 1 until rrIntervalsMs.size) {
            val diff = (rrIntervalsMs[i] - rrIntervalsMs[i - 1]).toDouble()
            sumSq += diff * diff
        }
        return sqrt(sumSq / (rrIntervalsMs.size - 1)).roundToInt()
    }
}

data class BleDiscoveredDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val hasHrService: Boolean,
)

enum class BleConnectionStatus { IDLE, SCANNING, CONNECTING, STREAMING, ERROR }

data class BleMonitorState(
    val bluetoothSupported: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val status: BleConnectionStatus = BleConnectionStatus.IDLE,
    val devices: List<BleDiscoveredDevice> = emptyList(),
    val connectedName: String? = null,
    val connectedAddress: String? = null,
    val liveBpm: Int? = null,
    val minBpm: Int? = null,
    val avgBpm: Int? = null,
    val sampleCount: Int = 0,
    val hrvRmssdMs: Int? = null,
    val sensorContact: Boolean? = null,
    /** When [liveBpm] or the latest value in [avgBpm] was measured. */
    val lastSampleAt: Long? = null,
    val batteryPct: Int? = null,
    val errorMessage: String? = null,
) {
    /** Adds one valid reading; [bpmSum] is the total of all readings in the session including this one. */
    internal fun withReading(packet: BleHeartRatePacket, bpmSum: Long, hrvMs: Int?, at: Long): BleMonitorState {
        val count = sampleCount + 1
        return copy(
            status = BleConnectionStatus.STREAMING,
            liveBpm = packet.bpm,
            minBpm = minBpm?.let { minOf(it, packet.bpm) } ?: packet.bpm,
            avgBpm = (bpmSum.toDouble() / count).roundToInt(),
            sampleCount = count,
            hrvRmssdMs = hrvMs ?: hrvRmssdMs,
            sensorContact = packet.sensorContact ?: sensorContact,
            lastSampleAt = at,
            errorMessage = null,
        )
    }

    /** The band is off the skin or silent: stop showing the last value as if it were current. */
    internal fun withoutSignal(contact: Boolean? = sensorContact): BleMonitorState = copy(liveBpm = null, sensorContact = contact)
}

/**
 * Direct Android Bluetooth Low Energy monitor for standard Heart Rate Service (`0x180D`) wearables
 * (WHOOP HR broadcast, Polar, Garmin, Wahoo, Coros, Suunto, Galaxy Watch, Amazfit, etc.).
 */
class BleHeartRateMonitor(context: Context) {
    companion object {
        val HEART_RATE_SERVICE: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        val HEART_RATE_MEASUREMENT: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        val BATTERY_SERVICE: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
        val BATTERY_LEVEL: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        private const val SCAN_TIMEOUT_MS = 15_000L
        private const val MAX_RR_WINDOW = 30

        /** Bands report about once a second; after this long without a reading the last one is out of date. */
        private const val SIGNAL_TIMEOUT_MS = 10_000L
        private val HR_SERVICE_PARCEL_UUID = ParcelUuid(HEART_RATE_SERVICE)
        private val KNOWN_WEARABLE_NAMES = listOf(
            "whoop",
            "polar",
            "garmin",
            "wahoo",
            "coros",
            "suunto",
            "galaxy",
            "samsung",
            "gear",
            "amazfit",
            "zepp",
            "fitbit",
            "mi",
            "hrm",
        )
    }

    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(BleMonitorState())
    val state: StateFlow<BleMonitorState> = _state.asStateFlow()

    private val lock = Any()
    private val discoveredDevices = LinkedHashMap<String, BleDiscoveredDevice>()
    private val rrWindow = ArrayDeque<Int>()
    private var activeScanner: BluetoothLeScanner? = null
    private var scanTimeoutJob: Job? = null
    private var signalTimeoutJob: Job? = null
    private var activeGatt: BluetoothGatt? = null
    private var bpmSum: Long = 0L
    private var intentionalDisconnect = false

    init {
        refreshCapabilities()
    }

    fun requiredPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasPermissions(): Boolean = requiredPermissions().all { permission ->
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshCapabilities() {
        val btAdapter = adapter
        _state.update {
            it.copy(
                bluetoothSupported = btAdapter != null,
                bluetoothEnabled = btAdapter?.isEnabled == true,
            )
        }
    }

    fun startScan() {
        refreshCapabilities()
        val btAdapter = adapter
        if (btAdapter == null) {
            _state.update {
                it.copy(status = BleConnectionStatus.ERROR, errorMessage = "Bluetooth is not supported on this device")
            }
            return
        }
        if (!btAdapter.isEnabled) {
            _state.update {
                it.copy(status = BleConnectionStatus.ERROR, errorMessage = "Turn on Bluetooth to scan for wearables")
            }
            return
        }
        if (!hasPermissions()) {
            _state.update {
                it.copy(status = BleConnectionStatus.ERROR, errorMessage = "Bluetooth permission is required")
            }
            return
        }
        val scanner = btAdapter.bluetoothLeScanner
        if (scanner == null) {
            _state.update {
                it.copy(status = BleConnectionStatus.ERROR, errorMessage = "Bluetooth is not available")
            }
            return
        }

        stopScanInternal(updateStatus = false)
        synchronized(lock) { discoveredDevices.clear() }
        _state.update {
            it.copy(
                status = BleConnectionStatus.SCANNING,
                devices = emptyList(),
                errorMessage = null,
            )
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        activeScanner = scanner
        startScannerCompat(scanner, settings)

        scanTimeoutJob = scope.launch {
            delay(SCAN_TIMEOUT_MS)
            stopScan()
        }
    }

    fun stopScan() {
        stopScanInternal(updateStatus = true)
    }

    fun connect(address: String) {
        refreshCapabilities()
        val btAdapter = adapter ?: run {
            _state.update { it.copy(status = BleConnectionStatus.ERROR, errorMessage = "Bluetooth unavailable") }
            return
        }
        if (!btAdapter.isEnabled) {
            _state.update { it.copy(status = BleConnectionStatus.ERROR, errorMessage = "Turn on Bluetooth first") }
            return
        }
        if (!hasPermissions()) {
            _state.update {
                it.copy(status = BleConnectionStatus.ERROR, errorMessage = "Bluetooth permission is required")
            }
            return
        }

        stopScanInternal(updateStatus = false)
        closeGattInternal()
        resetSessionStats()
        intentionalDisconnect = false

        val device = runCatching { btAdapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            _state.update {
                it.copy(status = BleConnectionStatus.ERROR, errorMessage = "Invalid Bluetooth device address")
            }
            return
        }

        val knownName = synchronized(lock) { discoveredDevices[address]?.name } ?: readDeviceNameCompat(device) ?: address
        _state.update {
            it.copy(
                status = BleConnectionStatus.CONNECTING,
                connectedName = knownName,
                connectedAddress = address,
                liveBpm = null,
                minBpm = null,
                avgBpm = null,
                sampleCount = 0,
                hrvRmssdMs = null,
                sensorContact = null,
                lastSampleAt = null,
                batteryPct = null,
                errorMessage = null,
            )
        }

        connectGattCompat(device)
    }

    fun disconnect() {
        intentionalDisconnect = true
        closeGattInternal()
        resetSessionStats()
        _state.update {
            it.copy(
                status = BleConnectionStatus.IDLE,
                connectedName = null,
                connectedAddress = null,
                liveBpm = null,
                minBpm = null,
                avgBpm = null,
                sampleCount = 0,
                hrvRmssdMs = null,
                sensorContact = null,
                lastSampleAt = null,
                batteryPct = null,
                errorMessage = null,
            )
        }
    }

    fun close() {
        stopScanInternal(updateStatus = false)
        disconnect()
        scope.cancel()
    }

    private fun stopScanInternal(updateStatus: Boolean) {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        val scanner = activeScanner
        activeScanner = null
        if (scanner != null && hasPermissions()) {
            stopScannerCompat(scanner)
        }
        if (updateStatus) {
            _state.update { cur ->
                if (cur.status == BleConnectionStatus.SCANNING) {
                    val nextStatus = if (cur.connectedAddress != null && cur.liveBpm != null) {
                        BleConnectionStatus.STREAMING
                    } else {
                        BleConnectionStatus.IDLE
                    }
                    cur.copy(status = nextStatus)
                } else {
                    cur
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startScannerCompat(scanner: BluetoothLeScanner, settings: ScanSettings) {
        if (!hasPermissions()) return
        runCatching { scanner.startScan(null, settings, scanCallback) }.onFailure { err ->
            activeScanner = null
            _state.update {
                it.copy(
                    status = BleConnectionStatus.ERROR,
                    errorMessage = err.message ?: "Could not look for bands",
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopScannerCompat(scanner: BluetoothLeScanner) {
        if (!hasPermissions()) return
        runCatching { scanner.stopScan(scanCallback) }
    }

    @SuppressLint("MissingPermission")
    private fun connectGattCompat(device: BluetoothDevice) {
        if (!hasPermissions()) return
        val gatt = runCatching {
            device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }.getOrNull()
        if (gatt == null) {
            _state.update {
                it.copy(
                    status = BleConnectionStatus.ERROR,
                    connectedName = null,
                    connectedAddress = null,
                    errorMessage = "Could not connect to device",
                )
            }
        } else {
            activeGatt = gatt
        }
    }

    @SuppressLint("MissingPermission")
    private fun readDeviceNameCompat(device: BluetoothDevice): String? {
        if (!hasPermissions()) return null
        return runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    @SuppressLint("MissingPermission")
    private fun closeGattInternal() {
        val gatt = activeGatt
        activeGatt = null
        if (gatt != null) {
            if (hasPermissions()) {
                runCatching { gatt.disconnect() }
            }
            runCatching { gatt.close() }
        }
    }

    private fun resetSessionStats() {
        synchronized(lock) {
            signalTimeoutJob?.cancel()
            signalTimeoutJob = null
            bpmSum = 0L
            rrWindow.clear()
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handleScanResult(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach(::handleScanResult)
        }

        override fun onScanFailed(errorCode: Int) {
            activeScanner = null
            scanTimeoutJob?.cancel()
            scanTimeoutJob = null
            _state.update {
                it.copy(
                    status = BleConnectionStatus.ERROR,
                    errorMessage = "Could not look for bands. Turn Bluetooth off and on, then try again. (code $errorCode)",
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult) {
        val device = result.device ?: return
        val address = device.address ?: return
        val serviceUuids = result.scanRecord?.serviceUuids.orEmpty()
        val hasHrService = serviceUuids.any { it == HR_SERVICE_PARCEL_UUID }
        val rawName = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
            ?: if (hasPermissions()) runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } else null

        val lowerName = rawName?.lowercase().orEmpty()
        val matchesWearableName = lowerName.isNotEmpty() && KNOWN_WEARABLE_NAMES.any { it in lowerName }
        if (!hasHrService && !matchesWearableName) return

        val sorted = synchronized(lock) {
            val prev = discoveredDevices[address]
            val displayName = rawName ?: prev?.name ?: address
            val entry = BleDiscoveredDevice(
                address = address,
                name = displayName,
                rssi = result.rssi,
                hasHrService = hasHrService || prev?.hasHrService == true,
            )
            discoveredDevices[address] = entry
            discoveredDevices.values.sortedWith(
                compareByDescending<BleDiscoveredDevice> { it.hasHrService }.thenByDescending { it.rssi },
            )
        }
        _state.update { it.copy(devices = sorted) }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (gatt != activeGatt) return
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                if (hasPermissions()) {
                    val started = runCatching { gatt.discoverServices() }.getOrDefault(false)
                    if (!started) {
                        closeGattInternal()
                        _state.update {
                            it.copy(
                                status = BleConnectionStatus.ERROR,
                                errorMessage = "Could not read from the band",
                            )
                        }
                    }
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                closeGattInternal()
                val wasIntentional = intentionalDisconnect
                intentionalDisconnect = false
                if (wasIntentional || status == BluetoothGatt.GATT_SUCCESS) {
                    _state.update {
                        it.copy(
                            status = BleConnectionStatus.IDLE,
                            connectedName = null,
                            connectedAddress = null,
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            status = BleConnectionStatus.ERROR,
                            errorMessage = "The band disconnected",
                        )
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (gatt != activeGatt) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                closeGattInternal()
                _state.update {
                    it.copy(
                        status = BleConnectionStatus.ERROR,
                        errorMessage = "Could not read from the band",
                    )
                }
                return
            }

            val hrChar = gatt.getService(HEART_RATE_SERVICE)?.getCharacteristic(HEART_RATE_MEASUREMENT)
            if (hrChar == null) {
                closeGattInternal()
                _state.update {
                    it.copy(
                        status = BleConnectionStatus.ERROR,
                        errorMessage = "This device doesn't share its heart rate",
                    )
                }
                return
            }

            if (!hasPermissions()) return
            gatt.setCharacteristicNotification(hrChar, true)
            val cccd = hrChar.getDescriptor(CCCD)
            if (cccd != null) {
                writeCccdCompat(gatt, cccd)
            } else {
                _state.update { it.copy(status = BleConnectionStatus.STREAMING, errorMessage = null) }
                readBatteryLevelIfPresent(gatt)
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (gatt != activeGatt) return
            if (descriptor.uuid == CCCD) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    _state.update { it.copy(status = BleConnectionStatus.STREAMING, errorMessage = null) }
                    readBatteryLevelIfPresent(gatt)
                } else {
                    _state.update {
                        it.copy(
                            status = BleConnectionStatus.ERROR,
                            errorMessage = "Could not subscribe to heart rate notifications ($status)",
                        )
                    }
                }
            }
        }

        @Suppress("OVERRIDE_DEPRECATION")
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (gatt != activeGatt) return
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                handleCharacteristicPayload(characteristic.uuid, characteristic.value)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (gatt != activeGatt) return
            handleCharacteristicPayload(characteristic.uuid, value)
        }

        @Suppress("OVERRIDE_DEPRECATION")
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (gatt != activeGatt || status != BluetoothGatt.GATT_SUCCESS) return
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                handleCharacteristicPayload(characteristic.uuid, characteristic.value)
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            if (gatt != activeGatt || status != BluetoothGatt.GATT_SUCCESS) return
            handleCharacteristicPayload(characteristic.uuid, value)
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeCccdCompat(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor) {
        if (!hasPermissions()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
    }

    @SuppressLint("MissingPermission")
    private fun readBatteryLevelIfPresent(gatt: BluetoothGatt) {
        if (!hasPermissions()) return
        val batteryChar = gatt.getService(BATTERY_SERVICE)?.getCharacteristic(BATTERY_LEVEL) ?: return
        runCatching { gatt.readCharacteristic(batteryChar) }
    }

    private fun handleCharacteristicPayload(uuid: UUID, bytes: ByteArray?) {
        if (bytes == null || bytes.isEmpty()) return
        when (uuid) {
            HEART_RATE_MEASUREMENT -> {
                val packet = BleHeartRateParser.parseMeasurement(bytes)
                // Bands keep sending while off the wrist: flagged as no contact, or with an impossible rate such as 0.
                if (packet == null || packet.sensorContact == false) {
                    loseSignal(contact = if (packet?.sensorContact == false) false else _state.value.sensorContact)
                    return
                }
                val (hrvMs, sumSnapshot) = synchronized(lock) {
                    packet.rrIntervalsMs.forEach { rr ->
                        if (rrWindow.size >= MAX_RR_WINDOW) rrWindow.removeFirst()
                        rrWindow.addLast(rr)
                    }
                    val hrv = BleHeartRateParser.computeRmssd(rrWindow.toList()) ?: packet.hrvRmssdMs
                    bpmSum += packet.bpm
                    signalTimeoutJob?.cancel()
                    signalTimeoutJob = scope.launch {
                        delay(SIGNAL_TIMEOUT_MS)
                        loseSignal()
                    }
                    hrv to bpmSum
                }
                val at = System.currentTimeMillis()
                _state.update { it.withReading(packet, sumSnapshot, hrvMs, at) }
            }
            BATTERY_LEVEL -> {
                val pct = (bytes[0].toInt() and 0xFF).coerceIn(0, 100)
                _state.update { it.copy(batteryPct = pct) }
            }
        }
    }

    private fun loseSignal(contact: Boolean? = _state.value.sensorContact) {
        // Beats on either side of a gap are not consecutive, so they can't be compared for HRV.
        synchronized(lock) { rrWindow.clear() }
        _state.update { it.withoutSignal(contact) }
    }
}
