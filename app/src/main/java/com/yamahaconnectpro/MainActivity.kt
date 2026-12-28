package com.yamahaconnectpro

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            YamahaConnectApp()
        }
    }
}

private val YamahaRed = Color(0xFFE31837)
private val DarkBackground = Color(0xFF101114)
private val CardBackground = Color(0xFF202126)

@SuppressLint("MissingPermission")
@Composable
fun YamahaConnectApp() {

    val context = androidx.compose.ui.platform.LocalContext.current

    val bluetoothManager = remember {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    }

    val bluetoothAdapter = remember {
        bluetoothManager.adapter
    }

    val scanner = remember {
        bluetoothAdapter?.bluetoothLeScanner
    }

    val devices = remember {
        mutableStateListOf<BluetoothDevice>()
    }

    var status by remember {
        mutableStateOf("Bluetooth not connected")
    }

    var scanning by remember {
        mutableStateOf(false)
    }

    var connected by remember {
        mutableStateOf(false)
    }

    var bluetoothGatt by remember {
        mutableStateOf<BluetoothGatt?>(null)
    }

    val handler = remember {
        Handler(Looper.getMainLooper())
    }

    val scanCallback = remember {
        object : ScanCallback() {

            override fun onScanResult(
                callbackType: Int,
                result: ScanResult
            ) {
                val device = result.device

                if (devices.none { it.address == device.address }) {
                    devices.add(device)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                scanning = false
                status = "Scan failed: $errorCode"
            }
        }
    }

    val stopScan: () -> Unit = {
        try {
            scanner?.stopScan(scanCallback)
        } catch (_: SecurityException) {
        }
        scanning = false
    }

    val startScan: () -> Unit = {
        if (bluetoothAdapter == null) {
            status = "Bluetooth not supported"
        } else if (!bluetoothAdapter.isEnabled) {
            status = "Please turn ON Bluetooth"
        } else if (scanner == null) {
            status = "Bluetooth scanner unavailable"
        } else {
            devices.clear()
            status = "Scanning for Bluetooth devices..."
            scanning = true

            try {
                scanner.startScan(scanCallback)

                handler.postDelayed({
                    stopScan()
                    if (!connected) {
                        status = "Scan completed"
                    }
                }, 12000)

            } catch (e: SecurityException) {
                scanning = false
                status = "Bluetooth permission required"
            } catch (e: Exception) {
                scanning = false
                status = "Unable to start scan"
            }
        }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val granted = permissions.values.all { it }

            if (granted) {
                startScan()
            } else {
                status = "Bluetooth permission denied"
            }
        }

    val connectionCallback = remember {
        object : BluetoothGattCallback() {

            override fun onConnectionStateChange(
                gatt: BluetoothGatt,
                statusCode: Int,
                newState: Int
            ) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    connected = true
                    status = "Bluetooth Connected"

                    try {
                        gatt.discoverServices()
                    } catch (_: SecurityException) {
                    }

                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    connected = false
                    status = "Bluetooth Disconnected"
                    gatt.close()

                    if (bluetoothGatt == gatt) {
                        bluetoothGatt = null
                    }
                }
            }
        }
    }

    val connectDevice: (BluetoothDevice) -> Unit = { device ->
        try {
            stopScan()
            status = "Connecting..."

            bluetoothGatt?.close()

            bluetoothGatt = device.connectGatt(
                context,
                false,
                connectionCallback
            )

        } catch (e: SecurityException) {
            status = "Bluetooth permission required"
        } catch (e: Exception) {
            status = "Connection failed"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                scanner?.stopScan(scanCallback)
                bluetoothGatt?.close()
            } catch (_: SecurityException) {
            }
            handler.removeCallbacksAndMessages(null)
        }
    }

    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {

            Text(
                "YAMAHA",
                color = YamahaRed,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "CONNECT PRO",
                color = Color.White,
                fontSize = 29.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                "MY MOTORCYCLE",
                color = Color.LightGray,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = CardBackground
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {

                    Text(
                        "Yamaha Bike",
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        status,
                        color = if (connected) Color.Green else Color.Gray,
                        fontSize = 14.sp
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            val permissions =
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_SCAN,
                                        Manifest.permission.BLUETOOTH_CONNECT
                                    )
                                } else {
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                }

                            val missing = permissions.any {
                                ContextCompat.checkSelfPermission(
                                    context,
                                    it
                                ) != PackageManager.PERMISSION_GRANTED
                            }

                            if (missing) {
                                permissionLauncher.launch(permissions)
                            } else {
                                startScan()
                            }
                        },
                        enabled = !scanning && !connected,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = YamahaRed
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (scanning) "SCANNING..." else "SCAN BLUETOOTH"
                        )
                    }

                    if (scanning) {
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = { stopScan() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("STOP SCAN")
                        }
                    }

                    if (connected) {
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = {
                                try {
                                    bluetoothGatt?.disconnect()
                                    status = "Disconnecting..."
                                } catch (_: SecurityException) {
                                    status = "Permission required"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("DISCONNECT")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(25.dp))

            Text(
                "AVAILABLE BLUETOOTH DEVICES",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (devices.isEmpty()) {
                Text(
                    "No devices found. Tap SCAN BLUETOOTH.",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
            }

            devices.forEach { device ->

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = CardBackground
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {

                        Text(
                            device.name ?: "Unknown Bluetooth Device",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            device.address,
                            color = Color.Gray,
                            fontSize = 12.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                connectDevice(device)
                            },
                            enabled = !connected,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = YamahaRed
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("CONNECT")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(25.dp))

            Text(
                "BIKE INFORMATION",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            InfoCard("Fuel Consumption", "-- km/L")
            InfoCard("Battery Status", "--")
            InfoCard("Odometer", "-- km")

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                "Yamaha Connect Pro • Version 1.0",
                color = Color.Gray,
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
fun InfoCard(title: String, value: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        colors = CardDefaults.cardColors(
            containerColor = CardBackground
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = Color.LightGray)

            Text(
                value,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
