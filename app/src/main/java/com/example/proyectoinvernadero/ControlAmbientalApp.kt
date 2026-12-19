package com.example.proyectoinvernadero

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID

@SuppressLint("MissingPermission")
// Coordina la conexión Bluetooth, los datos guardados y la navegación.
@Composable
fun ControlAmbientalApp(admin: Boolean, logout: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs = remember { context.getSharedPreferences("offline", Context.MODE_PRIVATE) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var isConnected by remember { mutableStateOf(false) }
    var connectedDeviceName by remember { mutableStateOf("Placa Arduino") }
    var showDeviceDialog by remember { mutableStateOf(false) }
    var pairedDevices by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }
    var target by remember { mutableStateOf(prefs.getString("device", null)) }
    var socket by remember { mutableStateOf<BluetoothSocket?>(null) }
    var frame by remember { mutableStateOf(Protocol.parse(prefs.getString("frame", "") ?: "")) }
    var lastSeen by remember { mutableLongStateOf(prefs.getLong("seen", 0)) }
    var fresh by remember { mutableStateOf(false) }
    val temperatura = frame?.temperature?.replace(".", ",") ?: "--"
    val humedad = frame?.humidity ?: -1
    val modoAutomatico = frame?.auto ?: true
    val estadoVentilador = frame?.fan ?: false
    val estadoBomba = frame?.pump ?: false
    val tempUmbral = frame?.tempLimit ?: 28
    val humedadUmbral = frame?.humidityLimit ?: 30
    val adapter = remember { (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter }
    val lock = remember { kotlinx.coroutines.sync.Mutex() }
    fun permitted() = Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    // Envía órdenes solo con acceso autorizado y telemetría actual.
    fun sendCommand(cmd: String) {
        if (!admin || !isConnected || !fresh) {
            Toast.makeText(context, "Control no disponible: requiere administrador y datos actuales", Toast.LENGTH_SHORT).show(); return
        }
        val current = socket ?: return
        scope.launch(Dispatchers.IO) {
            lock.lock()
            try { current.outputStream.write(Protocol.encode(cmd).toByteArray(Charsets.US_ASCII)); current.outputStream.flush() }
            catch (e: Exception) { runCatching { current.close() } }
            finally { lock.unlock() }
        }
    }
    // Reconecta con espera progresiva y guarda las tramas válidas.
    LaunchedEffect(target) {
        val address = target ?: return@LaunchedEffect
        var wait = 2000L
        while (isActive) {
            var current: BluetoothSocket? = null
            try {
                if (!permitted() || adapter?.isEnabled != true) { delay(10000); continue }
                val device = adapter?.getRemoteDevice(address) ?: break
                if (device.bondState != BluetoothDevice.BOND_BONDED) { target = null; break }
                current = device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"))
                val activeSocket = current
                socket = activeSocket
                val watchdog = launch { delay(15000); if (!isConnected) runCatching { activeSocket.close() } }
                try { withContext(Dispatchers.IO) { activeSocket.connect() } } finally { watchdog.cancel() }
                isConnected = true; connectedDeviceName = device.name ?: "Arduino"; wait = 2000
                val reader = BufferedReader(InputStreamReader(activeSocket.inputStream, Charsets.US_ASCII))
                while (isActive) {
                    val timeout = launch { delay(8000); runCatching { activeSocket.close() } }
                    val line = try { withContext(Dispatchers.IO) { reader.readLine() } } finally { timeout.cancel() }
                    if (line == null) break
                    val parsed = Protocol.parse(line)
                    if (parsed == null) { fresh = false; continue }
                    frame = parsed; fresh = true; lastSeen = System.currentTimeMillis()
                    withContext(Dispatchers.IO) { prefs.edit().putString("frame", line).putLong("seen", lastSeen).commit() }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { }
            finally { runCatching { current?.close() }; socket = null; isConnected = false; fresh = false }
            delay(wait); wait = (wait * 2).coerceAtMost(60000)
        }
    }
    DisposableEffect(Unit) { onDispose { runCatching { socket?.close() } } }
    fun connectToDevice(device: BluetoothDevice) {
        runCatching { socket?.close() }; target = device.address
        prefs.edit().putString("device", target).apply(); showDeviceDialog = false
    }
    // Consulta los dispositivos vinculados en Android.
    fun loadPairedDevices() {
        if (!permitted() || adapter?.isEnabled != true) { Toast.makeText(context, "Activa Bluetooth y concede permiso", Toast.LENGTH_SHORT).show(); return }
        pairedDevices = adapter?.bondedDevices?.toList() ?: emptyList(); showDeviceDialog = true
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) loadPairedDevices() }
    fun onBluetoothCardClick() {
        if (target != null) { target = null; prefs.edit().remove("device").apply(); runCatching { socket?.close() }; return }
        if (!permitted()) permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) else loadPairedDevices()
    }

    if (showDeviceDialog) {
        AlertDialog(
            onDismissRequest = { showDeviceDialog = false },
            containerColor = CardWhite,
            title = { Text("Seleccionar Arduino", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                if (pairedDevices.isEmpty()) {
                    Text(
                        "No hay dispositivos vinculados. Vincula tu módulo HC-05 o HC-06 desde los ajustes de Bluetooth de Android.",
                        color = TextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pairedDevices.forEach { device ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { connectToDevice(device) },
                                shape = RoundedCornerShape(12.dp),
                                color = BgLight
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(device.name ?: "Dispositivo", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                    Text(device.address, fontSize = 12.sp, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDeviceDialog = false }) {
                    Text("Cerrar", color = BlueAccent)
                }
            }
        )
    }

    Scaffold(
        containerColor = BgLight,
        topBar = { Column(Modifier.fillMaxWidth().padding(8.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Text(if (admin) "Administrador" else "Operador (lectura)", Modifier.weight(1f)); TextButton(onClick = logout) { Text("Salir") } }; Text(if (fresh) "Datos recibidos" else if (lastSeen > 0) "OFFLINE: última lectura " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(lastSeen)) else "Sin lecturas", fontSize = 12.sp) } },
        bottomBar = {
            BottomNavBar(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> InicioScreen(
                    deviceName = connectedDeviceName,
                    isConnected = isConnected,
                    temperatura = temperatura,
                    humedad = humedad,
                    ventiladorOn = estadoVentilador,
                    bombaOn = estadoBomba,
                    onBluetoothClick = { onBluetoothCardClick() }
                )
                1 -> AutomaticoScreen(
                    modoAutomatico = modoAutomatico,
                    tempUmbral = tempUmbral,
                    humedadUmbral = humedadUmbral,
                    onToggleAuto = { sendCommand(if (it) "A" else "M") },
                    onTempUmbralChange = { sendCommand("T:$it") },
                    onHumedadUmbralChange = { sendCommand("H:$it") }
                )
                2 -> ManualScreen(
                    modoAutomatico = modoAutomatico,
                    ventiladorOn = estadoVentilador,
                    bombaOn = estadoBomba,
                    onToggleVentilador = { sendCommand("V:${if (estadoVentilador) 0 else 1}") },
                    onToggleBomba = { sendCommand("B:${if (estadoBomba) 0 else 1}") }
                )
            }
        }
    }
}
