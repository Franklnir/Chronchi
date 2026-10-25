package com.irsyadlabs.espbridge.utils

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.util.Log
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.IOException

class EspUsbSerialHelper(private val context: Context) : SerialInputOutputManager.Listener {

    private val usbManager: UsbManager? = try {
        context.getSystemService(Context.USB_SERVICE) as? UsbManager
    } catch (e: Exception) {
        null
    }

    private var serialPort: UsbSerialPort? = null
    private var ioManager: SerialInputOutputManager? = null

    private val _serialDataFlow = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val serialDataFlow = _serialDataFlow.asSharedFlow()

    private val ACTION_USB_PERMISSION = "com.irsyadlabs.espbridge.USB_PERMISSION"
    
    var onPermissionGranted: ((Boolean) -> Unit)? = null
    private var isReceiverRegistered = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (ACTION_USB_PERMISSION == intent.action) {
                synchronized(this) {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    Log.d("EspUsbSerialHelper", "Permission broadcast received. Granted: $granted")
                    onPermissionGranted?.invoke(granted)
                }
            }
        }
    }

    init {
        try {
            val filter = IntentFilter(ACTION_USB_PERMISSION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(usbReceiver, filter)
            }
            isReceiverRegistered = true
        } catch (e: Exception) {
            Log.e("EspUsbSerialHelper", "Failed to register USB permission receiver", e)
        }
    }

    fun getSafeDeviceName(device: UsbDevice): String {
        return try {
            if (usbManager?.hasPermission(device) == true) {
                val name = device.productName
                if (!name.isNullOrBlank()) name else "USB Serial (${device.vendorId}:${device.productId})"
            } else {
                "ESP32 USB Device (${device.vendorId}:${device.productId})"
            }
        } catch (e: Exception) {
            "ESP32 Serial Device"
        }
    }

    fun getAvailableDevices(): List<UsbDevice> {
        val manager = usbManager ?: return emptyList()
        return try {
            val availableDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(manager)
            availableDrivers.map { it.device }
        } catch (e: Exception) {
            Log.e("EspUsbSerialHelper", "Error scanning USB drivers", e)
            emptyList()
        }
    }

    fun hasPermission(device: UsbDevice): Boolean {
        return try {
            usbManager?.hasPermission(device) == true
        } catch (e: Exception) {
            false
        }
    }

    fun connect(device: UsbDevice, baudRate: Int): Boolean {
        val manager = usbManager ?: return false
        val devName = getSafeDeviceName(device)
        return try {
            val driver = UsbSerialProber.getDefaultProber().probeDevice(device) ?: return false
            val port = driver.ports.firstOrNull() ?: return false

            if (!manager.hasPermission(device)) {
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val intent = Intent(ACTION_USB_PERMISSION).apply {
                    setPackage(context.packageName)
                }
                val permissionIntent = PendingIntent.getBroadcast(
                    context, 0, intent, flags
                )
                manager.requestPermission(device, permissionIntent)
                _serialDataFlow.tryEmit("[SYSTEM] Meminta izin akses USB untuk $devName...\n")
                return false
            }

            val connection = manager.openDevice(device) ?: return false
            port.open(connection)
            port.setParameters(baudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            port.dtr = true
            port.rts = true

            serialPort = port
            ioManager = SerialInputOutputManager(port, this)
            ioManager?.start()
            Log.i("EspUsbSerialHelper", "Connected to $devName at $baudRate bps")
            _serialDataFlow.tryEmit("[SYSTEM] Berhasil terhubung ke $devName ($baudRate bps)\n")
            true
        } catch (e: Exception) {
            Log.e("EspUsbSerialHelper", "Connection failed", e)
            _serialDataFlow.tryEmit("[ERROR] Gagal terhubung ke $devName: ${e.message}\n")
            false
        }
    }

    fun disconnect() {
        try {
            ioManager?.stop()
        } catch (e: Exception) {}
        ioManager = null
        try {
            serialPort?.close()
        } catch (e: Exception) {}
        serialPort = null
    }

    fun cleanup() {
        disconnect()
        if (isReceiverRegistered) {
            try {
                context.unregisterReceiver(usbReceiver)
                isReceiverRegistered = false
            } catch (e: Exception) {}
        }
    }

    override fun onNewData(data: ByteArray?) {
        data?.let {
            val text = String(it, Charsets.UTF_8)
            _serialDataFlow.tryEmit(text)
        }
    }

    override fun onRunError(e: Exception?) {
        Log.e("EspUsbSerialHelper", "Runner error", e)
        _serialDataFlow.tryEmit("[ERROR] Koneksi serial terputus.\n")
        disconnect()
    }
}
