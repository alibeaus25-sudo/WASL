package com.wasl.app

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private val serviceId: UUID = UUID.fromString("8f2d6f70-9a6b-4d11-8f20-5741534c0001")
    private val serviceName = "WASL_OFFLINE_CHAT"
    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
    }

    private var bluetoothSocket: BluetoothSocket? = null
    private var bluetoothServer: BluetoothServerSocket? = null
    private var tcpSocket: Socket? = null
    private var tcpServer: ServerSocket? = null
    private var writer: OutputStreamWriter? = null

    var status by mutableStateOf("جاهز. اختر طريقة اتصال.")
        private set
    var pairedDevices by mutableStateOf<List<BluetoothDevice>>(emptyList())
        private set
    var ipAddress by mutableStateOf("")
    var messageText by mutableStateOf("")
    val messages = mutableStateListOf<String>()

    private fun setStatus(value: String) = runOnUiThread { status = value }
    private fun addMessage(value: String) = runOnUiThread { messages.add(value) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                WaslHome(
                    activity = this,
                    status = status,
                    devices = pairedDevices,
                    messages = messages,
                    ipAddress = ipAddress,
                    onIpChange = { ipAddress = it },
                    messageText = messageText,
                    onMessageChange = { messageText = it },
                    onRefreshDevices = { requestBluetoothAccess { refreshPairedDevices() } },
                    onListenBluetooth = { requestBluetoothAccess { listenBluetooth() } },
                    onConnectBluetooth = { device -> requestBluetoothAccess { connectBluetooth(device) } },
                    onListenWifi = { listenWifi() },
                    onConnectWifi = { connectWifi() },
                    onSend = { sendMessage() }
                )
            }
        }
    }

    private fun requestBluetoothAccess(action: () -> Unit) {
        val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
        } else emptyArray()
        val missing = required.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) action()
        else requestPermissions(missing.toTypedArray(), 701)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 701 && grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            refreshPairedDevices()
        } else if (requestCode == 701) {
            setStatus("يلزم السماح بصلاحية الأجهزة القريبة لاستخدام Bluetooth.")
        }
    }

    private fun refreshPairedDevices() {
        try {
            val adapter = bluetoothAdapter
            if (adapter == null) {
                setStatus("هذا الهاتف لا يدعم Bluetooth.")
                return
            }
            if (!adapter.isEnabled) {
                setStatus("فعّل Bluetooth من إعدادات الهاتف أولاً.")
                return
            }
            pairedDevices = adapter.bondedDevices?.toList()?.sortedBy { it.name ?: it.address } ?: emptyList()
            setStatus("الأجهزة المقترنة: ${pairedDevices.size}. يجب إقران الهاتفين من إعدادات Android أولاً.")
        } catch (e: SecurityException) {
            setStatus("لم تُمنح صلاحية Bluetooth.")
        }
    }

    private fun listenBluetooth() {
        val adapter = bluetoothAdapter ?: return setStatus("Bluetooth غير متاح.")
        try {
            if (!adapter.isEnabled) return setStatus("فعّل Bluetooth من إعدادات الهاتف.")
            closeConnections()
            thread(name = "wasl-bt-server") {
                try {
                    val server = adapter.listenUsingRfcommWithServiceRecord(serviceName, serviceId)
                    bluetoothServer = server
                    setStatus("WASL ينتظر اتصال Bluetooth. افتح التطبيق على الهاتف الآخر واختر هذا الهاتف من الأجهزة المقترنة.")
                    val socket = server.accept()
                    bluetoothServer?.close()
                    bluetoothServer = null
                    bluetoothSocket = socket
                    startReader(socket.inputStream, socket.outputStream)
                    setStatus("متصل عبر Bluetooth مع ${socket.remoteDevice.name ?: "جهاز"}")
                } catch (e: Exception) {
                    setStatus("تعذر استقبال Bluetooth: ${e.message ?: "تحقق من الاقتران والصلاحيات"}")
                }
            }
        } catch (e: SecurityException) {
            setStatus("لم تُمنح صلاحية Bluetooth.")
        }
    }

    private fun connectBluetooth(device: BluetoothDevice) {
        val adapter = bluetoothAdapter ?: return setStatus("Bluetooth غير متاح.")
        thread(name = "wasl-bt-client") {
            try {
                closeConnections()
                setStatus("جارٍ الاتصال بـ ${device.name ?: device.address}…")
                adapter.cancelDiscovery()
                val socket = device.createRfcommSocketToServiceRecord(serviceId)
                socket.connect()
                bluetoothSocket = socket
                startReader(socket.inputStream, socket.outputStream)
                setStatus("متصل عبر Bluetooth مع ${device.name ?: "جهاز"}")
            } catch (e: Exception) {
                setStatus("فشل اتصال Bluetooth: ${e.message ?: "تأكد أن الهاتف الآخر ينتظر الاتصال"}")
            }
        }
    }

    private fun listenWifi() {
        thread(name = "wasl-wifi-server") {
            try {
                closeConnections()
                val server = ServerSocket(8988)
                tcpServer = server
                setStatus("WASL ينتظر اتصال Wi-Fi المحلي على المنفذ 8988. يجب أن يكون الهاتفان على نفس شبكة Wi-Fi.")
                val socket = server.accept()
                tcpSocket = socket
                tcpServer?.close()
                tcpServer = null
                startReader(socket.getInputStream(), socket.getOutputStream())
                setStatus("متصل عبر Wi-Fi المحلي مع ${socket.inetAddress.hostAddress}")
            } catch (e: Exception) {
                setStatus("تعذر استقبال Wi-Fi: ${e.message ?: "تحقق من الشبكة"}")
            }
        }
    }

    private fun connectWifi() {
        val host = ipAddress.trim()
        if (host.isBlank()) return setStatus("أدخل عنوان IP للهاتف الذي ينتظر الاتصال.")
        thread(name = "wasl-wifi-client") {
            try {
                closeConnections()
                setStatus("جارٍ الاتصال بعنوان $host…")
                val socket = Socket(host, 8988)
                tcpSocket = socket
                startReader(socket.getInputStream(), socket.getOutputStream())
                setStatus("متصل عبر Wi-Fi المحلي مع $host")
            } catch (e: Exception) {
                setStatus("فشل اتصال Wi-Fi: ${e.message ?: "تحقق من عنوان IP والشبكة"}")
            }
        }
    }

    @Synchronized
    private fun startReader(input: java.io.InputStream, output: java.io.OutputStream) {
        writer = OutputStreamWriter(output, Charsets.UTF_8)
        thread(name = "wasl-message-reader") {
            try {
                val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
                while (true) {
                    val line = reader.readLine() ?: break
                    addMessage("الطرف الآخر: $line")
                }
            } catch (_: Exception) {
                // Connection closure is reflected in the status below.
            } finally {
                setStatus("انقطع الاتصال. يمكنك بدء اتصال جديد.")
            }
        }
    }

    @Synchronized
    private fun sendMessage() {
        val text = messageText.trim()
        if (text.isEmpty()) return
        val currentWriter = writer
        if (currentWriter == null) {
            setStatus("اتصل بهاتف آخر قبل إرسال الرسائل.")
            return
        }
        thread(name = "wasl-message-send") {
            try {
                synchronized(this) {
                    currentWriter.write(text.replace("\n", " "))
                    currentWriter.write("\n")
                    currentWriter.flush()
                }
                addMessage("أنت: $text")
                runOnUiThread { messageText = "" }
            } catch (e: Exception) {
                setStatus("تعذر إرسال الرسالة: ${e.message ?: "انقطع الاتصال"}")
            }
        }
    }

    @Synchronized
    private fun closeConnections() {
        try { writer?.close() } catch (_: Exception) {}
        writer = null
        try { bluetoothSocket?.close() } catch (_: Exception) {}
        bluetoothSocket = null
        try { bluetoothServer?.close() } catch (_: Exception) {}
        bluetoothServer = null
        try { tcpSocket?.close() } catch (_: Exception) {}
        tcpSocket = null
        try { tcpServer?.close() } catch (_: Exception) {}
        tcpServer = null
    }

    override fun onDestroy() {
        closeConnections()
        super.onDestroy()
    }
}

@Composable
private fun WaslHome(
    activity: MainActivity,
    status: String,
    devices: List<BluetoothDevice>,
    messages: List<String>,
    ipAddress: String,
    onIpChange: (String) -> Unit,
    messageText: String,
    onMessageChange: (String) -> Unit,
    onRefreshDevices: () -> Unit,
    onListenBluetooth: () -> Unit,
    onConnectBluetooth: (BluetoothDevice) -> Unit,
    onListenWifi: () -> Unit,
    onConnectWifi: () -> Unit,
    onSend: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("WASL", fontSize = 34.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
            Text("مراسلة محلية دون إنترنت", fontSize = 16.sp)
            Spacer(Modifier.height(12.dp))
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text(status, modifier = Modifier.padding(14.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onRefreshDevices, modifier = Modifier.weight(1f)) {
                    Text("تحديث الأجهزة")
                }
                OutlinedButton(onClick = onListenBluetooth, modifier = Modifier.weight(1f)) {
                    Text("استقبال Bluetooth")
                }
            }
            Text("الأجهزة المقترنة", modifier = Modifier.align(Alignment.Start).padding(top = 8.dp),
                fontWeight = FontWeight.Bold)
            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                items(devices) { device ->
                    val label = try { device.name ?: device.address } catch (_: SecurityException) { "جهاز مقترن" }
                    OutlinedButton(onClick = { onConnectBluetooth(device) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text("اتصال Bluetooth: $label")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("اتصال عبر Wi-Fi المحلي", modifier = Modifier.align(Alignment.Start),
                fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onListenWifi, modifier = Modifier.weight(1f)) {
                    Text("انتظار اتصال")
                }
                OutlinedButton(onClick = onConnectWifi, modifier = Modifier.weight(1f)) {
                    Text("اتصال بالعنوان")
                }
            }
            OutlinedTextField(
                value = ipAddress, onValueChange = onIpChange,
                label = { Text("عنوان IP للهاتف الآخر") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text("المحادثة", modifier = Modifier.align(Alignment.Start), fontWeight = FontWeight.Bold)
            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                items(messages) { line -> Text(line, modifier = Modifier.fillMaxWidth().padding(4.dp)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = messageText, onValueChange = onMessageChange,
                    label = { Text("اكتب رسالة") }, modifier = Modifier.weight(1f)
                )
                Button(onClick = onSend) { Text("إرسال") }
            }
            Text("WASL 0.2.0 • الرسائل محلية ولا تحتاج إنترنت", fontSize = 11.sp,
                modifier = Modifier.padding(top = 8.dp))
        }
    }
}
