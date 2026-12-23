package com.jaylizapp.demoniwifi

import android.content.Context
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.WifiNetworkSuggestion
import android.net.wifi.WifiConfiguration
import android.net.ConnectivityManager
import android.net.NetworkRequest
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

data class WifiNetwork(
    val ssid: String,
    val bssid: String,
    val signalLevel: Int,
    val capabilities: String,
    val frequency: Int
) {
    val channel: Int
        get() = when {
            frequency in 2412..2472 -> (frequency - 2412) / 5 + 1
            frequency == 2484 -> 14
            frequency in 5170..5825 -> (frequency - 5170) / 5 + 34
            else -> 0
        }
}

@Suppress("DEPRECATION")
class WifiHelper(context: Context) {
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    fun getScanResults(): List<WifiNetwork> {
        return try {
            wifiManager.scanResults.map {
                WifiNetwork(
                    ssid = it.SSID,
                    bssid = it.BSSID,
                    signalLevel = it.level,
                    capabilities = it.capabilities,
                    frequency = it.frequency
                )
            }.sortedByDescending { it.signalLevel }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    @Suppress("DEPRECATION")
    fun startScan() {
        try {
            wifiManager.startScan()
        } catch (t: Throwable) {
            Log.e("WifiHelper", "Error al iniciar escaneo: ${t.message}")
        }
    }

    suspend fun pingGateway(context: Context): String = withContext(Dispatchers.IO) {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val lp = cm.getLinkProperties(cm.activeNetwork)
            val gateway = lp?.routes?.find { it.isDefaultRoute }?.gateway?.hostAddress ?: "192.168.1.1"
            val process = Runtime.getRuntime().exec("ping -c 3 $gateway")
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            var line: String?
            val sb = StringBuilder()
            while (reader.readLine().also { line = it } != null) {
                sb.append(line).append("\n")
            }
            process.waitFor()
            sb.toString().ifEmpty { "Ping completado a $gateway sin respuesta detallada." }
        } catch (e: Throwable) {
            "Error al realizar ping con el Abismo: ${e.message}"
        }
    }

    suspend fun getWifiPasswordRoot(targetSsid: String, onLog: (String) -> Unit = {}): String = withContext(Dispatchers.IO) {
        try {
            onLog("🔍 Extracción Root para '$targetSsid'...")
            val process = Runtime.getRuntime().exec("su")
            val os = process.outputStream
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            
            val paths = arrayOf(
                "/data/misc/wifi/WifiConfigStore.xml",
                "/data/misc/apexdata/com.android.wifi/WifiConfigStore.xml",
                "/data/misc/wifi/wpa_supplicant.conf"
            )
            
            var foundPassword = ""
            
            for (path in paths) {
                val command = "cat $path | grep -A 20 '\"$targetSsid\"' | grep -E 'PreSharedKey|psk=' | cut -d'>' -f2 | cut -d'<' -f1 | cut -d'=' -f2 | tr -d '\"'\n"
                os.write(command.toByteArray())
                os.flush()
                
                val output = reader.readLine()
                if (!output.isNullOrBlank() && !output.contains("No such file")) {
                    foundPassword = output.trim()
                    break
                }
            }
            
            try {
                os.write("exit\n".toByteArray())
                os.flush()
                process.destroy()
            } catch (e: Exception) {
                // Ignore exit cleanup exception
            }
            
            if (foundPassword.isNotEmpty()) {
                onLog("🔑 Extracción Root exitosa para '$targetSsid'")
            } else {
                onLog("⚠️ No se encontró clave almacenada para '$targetSsid' en almacén Root.")
            }
            
            foundPassword
        } catch (t: Throwable) {
            onLog("ℹ️ Dispositivo sin acceso Root o binario 'su' no disponible.")
            ""
        }
    }

    fun connectToWifi(ssid: String, password: String, context: Context, onLog: (String) -> Unit = {}) {
        try {
            Log.d("WifiHelper", "Intentando conectar a $ssid")
            onLog("⚡ Iniciando secuencia en '$ssid'...")
            
            val isOpen = password.isEmpty()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val suggestionBuilder = WifiNetworkSuggestion.Builder()
                    .setSsid(ssid)
                
                val specifierBuilder = WifiNetworkSpecifier.Builder()
                    .setSsid(ssid)

                if (!isOpen) {
                    if (password.length in 8..63) {
                        suggestionBuilder.setWpa2Passphrase(password)
                        specifierBuilder.setWpa2Passphrase(password)
                        onLog("🔑 Clave inyectada correctamente.")
                    } else {
                        onLog("⚠️ La clave para '$ssid' debe tener entre 8 y 63 caracteres (ingresada: ${password.length} chars).")
                        Toast.makeText(context, "La clave para $ssid debe tener al menos 8 caracteres", Toast.LENGTH_SHORT).show()
                        return
                    }
                } else {
                    onLog("🌐 Intentando conexión como red abierta.")
                }

                val status = wifiManager.addNetworkSuggestions(listOf(suggestionBuilder.build()))
                onLog("📡 Sugerencia de red enviada. Estado: $status")

                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .setNetworkSpecifier(specifierBuilder.build())
                    .build()

                val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                connectivityManager.requestNetwork(request, object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: android.net.Network) {
                        super.onAvailable(network)
                        try {
                            connectivityManager.bindProcessToNetwork(network)
                            onLog("✅ Proceso vinculado a la red '$ssid'")
                        } catch (e: Exception) {
                            onLog("⚠️ Error al vincular proceso: ${e.message}")
                        }
                    }

                    override fun onUnavailable() {
                        super.onUnavailable()
                        onLog("❌ Solicitud de red '$ssid' no disponible o cancelada.")
                    }
                })
                
                Toast.makeText(context, "Lanzando diálogo de sistema para $ssid...", Toast.LENGTH_SHORT).show()
            } else {
                val wifiConfig = WifiConfiguration().apply {
                    SSID = "\"$ssid\""
                    if (isOpen) {
                        allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                    } else {
                        if (password.length in 8..63) {
                            preSharedKey = "\"$password\""
                        } else {
                            onLog("⚠️ La clave debe tener al menos 8 caracteres.")
                            return
                        }
                    }
                }
                val netId = wifiManager.addNetwork(wifiConfig)
                wifiManager.disconnect()
                wifiManager.enableNetwork(netId, true)
                wifiManager.reconnect()
                onLog("📡 Petición de conexión enviada (netId=$netId)")
                Toast.makeText(context, "Conectando al estilo clásico...", Toast.LENGTH_SHORT).show()
            }
        } catch (t: Throwable) {
            onLog("❌ Error en conexión a '$ssid': ${t.localizedMessage ?: t.message}")
            Log.e("WifiHelper", "Error en connectToWifi", t)
        }
    }
}
