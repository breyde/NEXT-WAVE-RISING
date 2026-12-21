package com.breyde.home

import android.os.Bundle
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.Geocoder
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val Ink = Color(0xFFF1F7FF)
private val Muted = Color(0xFFA8B5C9)
private val Accent = Color(0xFF48E7E8)
private val Canvas = Color(0xFF080F20)
private val NeonViolet = Color(0xFFB65CFF)
private val Panel = Color(0xCC17243A)
private val CardDark = Color(0xD91B2940)

private val tabs = listOf("Home", "Luces", "Calefacción", "Coche", "Termo 🚿", "Configuración")
private val types = listOf(
    "Dispositivo genérico", "Bombilla", "Luz RGB", "Tira LED", "Plafón", "Foco", "Interruptor",
    "Regulador de luz", "Enchufe inteligente", "Relé", "Interruptor doble", "Medidor de consumo",
    "Termostato", "Calefacción", "Radiador", "Aire acondicionado", "Ventilador", "Suelo radiante",
    "Cargador de coche eléctrico", "Cerradura inteligente", "Persiana", "Cortina", "Garaje",
    "Cámara", "Alarma", "Sirena", "Sensor de movimiento", "Sensor de apertura", "Detector de humo",
    "Detector de gas", "Detector de fugas de agua", "Válvula de agua", "Bomba de agua", "Riego",
    "Sensor de temperatura", "Sensor de humedad", "Sensor de luminosidad", "Sensor de presencia",
    "Purificador de aire", "Humidificador", "Deshumidificador", "Robot aspirador", "Televisión",
    "Altavoz", "Mando infrarrojo", "Botón inteligente", "Panel de control"
)
private val iconNames = listOf("Automático", "💡 Luz", "🔌 Enchufe", "🌡️ Termostato", "🚘 Coche", "🌀 Ventilador", "🔒 Cerradura", "🪟 Persiana", "📷 Cámara", "🚨 Alarma", "💧 Agua", "🌱 Sensor", "📺 TV", "🔊 Altavoz", "⚡ Energía", "🏠 Casa")

data class WeatherSnapshot(val temperature: Double, val feelsLike: Double, val humidity: Int, val wind: Double, val precipitation: Double, val code: Int, val place: String)

data class Device(
    val id: String, val name: String, val room: String, val online: Boolean,
    val account: String, val status: JSONArray,
    val customName: String = "", val tab: String = "",
    val type: String = "Dispositivo genérico", val icon: String = "Automático",
    val controlStyle: String = "Estándar", val controlSize: Int = 100
) {
    val title: String get() = customName.ifBlank { name }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HomeApp() }
    }
}

private fun encryptedPrefs(context: android.content.Context): android.content.SharedPreferences {
    val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
    return EncryptedSharedPreferences.create(
        context, "breyde_home_secure", masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("breyde_home_settings", 0) }
    val securePrefs = remember { encryptedPrefs(context) }
    var apiKey by remember { mutableStateOf(securePrefs.getString("api_key", "") ?: "") }
    var devices by remember { mutableStateOf(listOf<Device>()) }
    var loading by remember { mutableStateOf(false) }
    var commandInFlight by remember { mutableStateOf(setOf<String>()) }
    var error by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("Home") }
    var showSettings by remember { mutableStateOf(apiKey.isBlank()) }
    var editing by remember { mutableStateOf<Device?>(null) }
    var inspecting by remember { mutableStateOf<Device?>(null) }
    var gridColumns by remember { mutableIntStateOf(prefs.getInt("grid_columns", 2).coerceIn(1, 3)) }
    var configTab by remember { mutableStateOf("Home") }
    var tabLayouts by remember { mutableStateOf(JSONObject(prefs.getString("tab_layouts", "{}") ?: "{}")) }
    fun columnsFor(tab: String) = tabLayouts.optJSONObject(tab)?.optInt("columns", 2)?.coerceIn(1, 3) ?: 2
    fun saveColumns(tab: String, value: Int) {
        val next = JSONObject(tabLayouts.toString())
        val item = JSONObject(next.optJSONObject(tab)?.toString() ?: "{}").put("columns", value.coerceIn(1, 3))
        next.put(tab, item); tabLayouts = next
        prefs.edit().putString("tab_layouts", next.toString()).apply()
        if (selectedTab == tab) gridColumns = value.coerceIn(1, 3)
    }
    var arranging by remember { mutableStateOf(false) }
    var showAddInfo by remember { mutableStateOf(false) }
    var showAlerts by remember { mutableStateOf(false) }
    var orderJson by remember { mutableStateOf(JSONObject(prefs.getString("device_orders", "{}") ?: "{}")) }
    val scope = rememberCoroutineScope()
    var weather by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var weatherLoading by remember { mutableStateOf(false) }
    var weatherError by remember { mutableStateOf("") }
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    fun loadWeatherAt(location: Location) {
        weatherLoading = true
        weatherError = ""
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val endpoint = "https://api.open-meteo.com/v1/forecast?latitude=" + location.latitude +
                        "&longitude=" + location.longitude +
                        "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m&timezone=auto"
                    val connection = URL(endpoint).openConnection() as HttpURLConnection
                    connection.connectTimeout = 15000
                    connection.readTimeout = 20000
                    try {
                        val responseCode = connection.responseCode
                        val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
                        val raw = stream.bufferedReader().use { it.readText() }
                        if (responseCode !in 200..299) throw IllegalStateException("Open-Meteo HTTP $responseCode: $raw")
                        val root = JSONObject(raw)
                        val current = root.optJSONObject("current") ?: throw IllegalStateException("La respuesta meteorológica no contiene datos actuales")
                        val temperature = current.optDouble("temperature_2m", Double.NaN)
                        if (!temperature.isFinite()) throw IllegalStateException("Temperatura no disponible")
                        val place = try {
                            @Suppress("DEPRECATION")
                            val address = Geocoder(context, Locale.getDefault()).getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
                            listOfNotNull(address?.locality, address?.subAdminArea, address?.adminArea).distinct().take(2).joinToString(", ").ifBlank {
                                "%.4f, %.4f".format(Locale.US, location.latitude, location.longitude)
                            }
                        } catch (_: Exception) {
                            "%.4f, %.4f".format(Locale.US, location.latitude, location.longitude)
                        }
                        WeatherSnapshot(temperature, current.optDouble("apparent_temperature", temperature),
                            current.optInt("relative_humidity_2m"), current.optDouble("wind_speed_10m"),
                            current.optDouble("precipitation"), current.optInt("weather_code"), place)
                    } finally { connection.disconnect() }
                }
                weather = result
            } catch (e: Exception) {
                weatherError = "No se pudo cargar el tiempo: ${e.message ?: "error de red"}"
            }
            weatherLoading = false
        }
    }

    fun requestWeatherLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            weatherLoading = false
            weatherError = "Falta el permiso de ubicación. Pulsa usar mi ubicación y acepta el permiso."
            return
        }
        weatherLoading = true
        weatherError = ""
        try {
            val token = CancellationTokenSource()
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, token.token)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        loadWeatherAt(location)
                    } else {
                        fusedLocationClient.lastLocation
                            .addOnSuccessListener { last ->
                                val fresh = last != null && System.currentTimeMillis() - last.time < 15 * 60 * 1000
                                if (fresh && last != null) loadWeatherAt(last)
                                else { weatherLoading = false; weatherError = "El móvil no ha entregado una ubicación reciente. Activa ubicación y Wi‑Fi y vuelve a actualizar." }
                            }
                            .addOnFailureListener { ex -> weatherLoading = false; weatherError = "Error al leer la última ubicación: ${ex.message}" }
                    }
                }
                .addOnFailureListener { ex ->
                    weatherLoading = false
                    weatherError = "No se pudo obtener la ubicación del móvil: ${ex.message}"
                }
        } catch (e: SecurityException) {
            weatherLoading = false
            weatherError = "Android ha bloqueado el permiso de ubicación. Revísalo en Ajustes de la aplicación."
        } catch (e: Exception) {
            weatherLoading = false
            weatherError = "Error de ubicación: ${e.message}"
        }
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) requestWeatherLocation()
        else weatherError = "Permiso de ubicación denegado. Puedes activarlo en los ajustes del móvil."
    }
    fun updateWeather() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) requestWeatherLocation()
        else locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    fun orderedFor(tab: String, source: List<Device>): List<Device> {
        val ids = orderJson.optJSONArray(tab) ?: return source
        val rank = (0 until ids.length()).associate { ids.optString(it) to it }
        return source.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
    }

    fun moveDevice(tab: String, fromId: String, toId: String) {
        val base = if (tab == "Home") devices else devices.filter { it.tab == tab }
        val current = orderedFor(tab, base).toMutableList()
        val from = current.indexOfFirst { it.id == fromId }
        val to = current.indexOfFirst { it.id == toId }
        if (from < 0 || to < 0 || from == to) return
        val moved = current.removeAt(from)
        current.add(to.coerceIn(0, current.size), moved)
        val next = JSONObject(orderJson.toString()).put(tab, JSONArray().apply { current.forEach { put(it.id) } })
        orderJson = next
        prefs.edit().putString("device_orders", next.toString()).apply()
    }

    // Migrate an older plaintext key once, then remove the plaintext copy.
    LaunchedEffect(Unit) {
        if (apiKey.isBlank()) {
            val oldKey = context.getSharedPreferences("breyde_home", 0).getString("api_key", "") ?: ""
            if (oldKey.isNotBlank()) {
                securePrefs.edit().putString("api_key", oldKey).apply()
                context.getSharedPreferences("breyde_home", 0).edit().remove("api_key").apply()
                apiKey = oldKey
            }
        }
    }

    fun saveDevice(updated: Device) {
        val all = JSONObject(prefs.getString("device_settings", "{}") ?: "{}")
        all.put(updated.id, JSONObject().put("name", updated.customName).put("tab", updated.tab).put("type", updated.type).put("icon", updated.icon).put("controlStyle", updated.controlStyle).put("controlSize", updated.controlSize))
        prefs.edit().putString("device_settings", all.toString()).apply()
        devices = devices.map { if (it.id == updated.id) updated else it }
    }

    fun refresh() {
        if (apiKey.isBlank()) { showSettings = true; return }
        loading = true
        error = ""
        val previousStatus = devices.associate { it.id to it.status }
        scope.launch {
            try {
                val fetched = withContext(Dispatchers.IO) {
                    val c = URL("https://breyde-home-api-gbc8.onrender.com/api/devices").openConnection() as HttpURLConnection
                    c.requestMethod = "GET"
                    c.connectTimeout = 15000
                    c.readTimeout = 20000
                    c.setRequestProperty("x-api-key", apiKey)
                    val code = c.responseCode
                    val raw = (if (code in 200..299) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
                    if (code !in 200..299) throw Exception(JSONObject(raw).optString("detail", JSONObject(raw).optString("error", "Error de conexión")))
                    val arr = JSONObject(raw).optJSONArray("devices") ?: JSONArray()
                    val settings = JSONObject(prefs.getString("device_settings", "{}") ?: "{}")
                    val listed = (0 until arr.length()).mapNotNull { i ->
                        val d = arr.optJSONObject(i) ?: return@mapNotNull null
                        val id = d.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val saved = settings.optJSONObject(id) ?: JSONObject()
                        val onlineValue = d.opt("online") ?: d.opt("is_online")
                        val online = when (onlineValue) {
                            is Boolean -> onlineValue
                            is Number -> onlineValue.toInt() != 0
                            is String -> onlineValue.equals("true", true) || onlineValue == "1"
                            else -> false
                        }
                        Device(
                            id, d.optString("name", "Dispositivo"), d.optString("room").takeUnless { it.equals("null", true) } ?: "", online,
                            d.optString("account"), d.optJSONArray("status")?.takeIf { it.length() > 0 } ?: previousStatus[id] ?: JSONArray(),
                            saved.optString("name"), saved.optString("tab", "").takeUnless { it == "Otros" } ?: "",
                            saved.optString("type", "Dispositivo genérico"), saved.optString("icon", "Automático"),
                            saved.optString("controlStyle", "Estándar"), saved.optInt("controlSize", 100)
                        )
                    }
                    listed
                }
                // Show the complete device list immediately. Live Home telemetry is fetched
                // separately so a slow controller can never block readers for every other device.
                devices = fetched
                fetched.forEach { device ->
                    scope.launch {
                        val liveStatus = try {
                            withContext(Dispatchers.IO) {
                                val connection = URL("https://breyde-home-api-gbc8.onrender.com/api/devices/${device.id}/status").openConnection() as HttpURLConnection
                                connection.requestMethod = "GET"
                                connection.connectTimeout = 4000
                                connection.readTimeout = 5000
                                connection.setRequestProperty("x-api-key", apiKey)
                                try {
                                    val responseCode = connection.responseCode
                                    val responseText = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                                        .bufferedReader().use { it.readText() }
                                    if (responseCode !in 200..299) null
                                    else JSONObject(responseText).optJSONArray("status")
                                } finally {
                                    connection.disconnect()
                                }
                            }
                        } catch (_: Exception) { null }
                        if (liveStatus != null) {
                            devices = devices.map { current ->
                                if (current.id == device.id && (current.status.toString() != liveStatus.toString() || !current.online)) current.copy(online = true, status = liveStatus) else current
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                error = e.message ?: "No se pudo conectar"
            }
            loading = false
        }
    }

    fun toggle(d: Device, code: String, value: Boolean) {
        if (d.id in commandInFlight || apiKey.isBlank()) return
        commandInFlight = commandInFlight + d.id
        error = ""

        fun updateLocalSwitch(deviceId: String, switchCode: String, switchValue: Boolean) {
            devices = devices.map { current ->
                if (current.id != deviceId) current else {
                    val updatedStatus = JSONArray()
                    for (i in 0 until current.status.length()) {
                        val item = current.status.optJSONObject(i)
                        if (item != null) {
                            val copy = JSONObject(item.toString())
                            if (copy.optString("code") == switchCode) copy.put("value", switchValue)
                            updatedStatus.put(copy)
                        } else updatedStatus.put(current.status.opt(i))
                    }
                    current.copy(status = updatedStatus)
                }
            }
        }

        val previousValue = (0 until d.status.length())
            .mapNotNull { d.status.optJSONObject(it) }
            .firstOrNull { it.optString("code") == code }
            ?.opt("value")
        updateLocalSwitch(d.id, code, value)

        scope.launch {
            var commandAccepted = false
            var commandError: String? = null
            try {
                withTimeout(35000) {
                    withContext(Dispatchers.IO) {
                        val c = URL("https://breyde-home-api-gbc8.onrender.com/api/devices/${d.id}/commands").openConnection() as HttpURLConnection
                        c.requestMethod = "POST"
                        c.doOutput = true
                        c.connectTimeout = 10000
                        c.readTimeout = 30000
                        c.setRequestProperty("Content-Type", "application/json")
                        c.setRequestProperty("x-api-key", apiKey)
                        try {
                            c.outputStream.use {
                                it.write(JSONObject().put("commands", JSONArray().put(JSONObject().put("code", code).put("value", value))).toString().toByteArray())
                            }
                            val responseCode = c.responseCode
                            val stream = if (responseCode in 200..299) c.inputStream else c.errorStream
                            val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                            if (responseCode !in 200..299) {
                                val detail = try {
                                    val body = JSONObject(responseText)
                                    body.optString("detail").ifBlank { body.optString("error") }.ifBlank { body.optString("message") }
                                } catch (_: Exception) { responseText }
                                throw Exception(detail.ifBlank { "Tuya rechazó la orden (HTTP $responseCode)" })
                            }
                            if (responseText.isNotBlank()) {
                                try {
                                    val body = JSONObject(responseText)
                                    if (body.optBoolean("success", true).not()) {
                                        throw Exception(body.optString("detail").ifBlank { body.optString("error") }.ifBlank { "Tuya rechazó la orden" })
                                    }
                                } catch (e: org.json.JSONException) {
                                    // A successful HTTP response may contain a plain-text acknowledgement.
                                }
                            }
                        } finally {
                            c.disconnect()
                        }
                    }
                }
                commandAccepted = true
            } catch (e: Exception) {
                commandError = e.message ?: "No se pudo enviar la orden"
            }

            // Query only this device after the command; do not reload the entire home.
            delay(1200)
            val actualStatus = try {
                withContext(Dispatchers.IO) {
                    val c = URL("https://breyde-home-api-gbc8.onrender.com/api/devices/${d.id}/status").openConnection() as HttpURLConnection
                    c.requestMethod = "GET"
                    c.connectTimeout = 7000
                    c.readTimeout = 9000
                    c.setRequestProperty("x-api-key", apiKey)
                    try {
                        val responseCode = c.responseCode
                        val stream = if (responseCode in 200..299) c.inputStream else c.errorStream
                        val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                        if (responseCode !in 200..299) null
                        else JSONObject(responseText).optJSONArray("status")
                    } finally {
                        c.disconnect()
                    }
                }
            } catch (_: Exception) { null }

            if (actualStatus != null) {
                devices = devices.map { current ->
                    if (current.id == d.id) current.copy(online = true, status = actualStatus) else current
                }
            } else if (!commandAccepted && previousValue != null) {
                updateLocalSwitch(d.id, code, previousValue == true)
            }
            if (!commandAccepted) {
                error = "No se pudo cambiar ${d.title}: ${commandError ?: "sin confirmación de Tuya"}"
            }
            commandInFlight = commandInFlight - d.id
        }
    }

    LaunchedEffect(apiKey) {
        if (apiKey.isNotBlank() && devices.isEmpty()) refresh()
    }

    // Refresh each device's live telemetry in the background without rebuilding the
    // device list or interrupting the selected tab. A 5-second cadence keeps readings fresh.
    val latestDevices by rememberUpdatedState(devices)
    LaunchedEffect(apiKey) {
        if (apiKey.isBlank()) return@LaunchedEffect
        while (true) {
            delay(5000)
            val snapshot = latestDevices
            snapshot.forEach { device ->
                launch {
                    val liveStatus = try {
                        withContext(Dispatchers.IO) {
                            val connection = URL("https://breyde-home-api-gbc8.onrender.com/api/devices/${device.id}/status").openConnection() as HttpURLConnection
                            connection.requestMethod = "GET"
                            connection.connectTimeout = 4000
                            connection.readTimeout = 5000
                            connection.setRequestProperty("x-api-key", apiKey)
                            try {
                                val responseCode = connection.responseCode
                                if (responseCode !in 200..299) null
                                else JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).optJSONArray("status")
                            } finally {
                                connection.disconnect()
                            }
                        }
                    } catch (_: Exception) { null }
                    if (liveStatus != null) {
                        devices = devices.map { current ->
                            if (current.id == device.id) current.copy(online = true, status = liveStatus) else current
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) { updateWeather() }

    val visibleRaw = when (selectedTab) {
        "Home" -> devices.filter { it.tab == "Home" }
        "Luces" -> devices.filter { it.tab == "Luces" }
        "Calefacción" -> devices.filter { it.tab == "Calefacción" }
        "Coche" -> devices.filter { it.tab == "Coche" }
        "Termo 🚿" -> devices.filter { it.tab == "Termo 🚿" }
        else -> emptyList()
    }
    val visible = orderedFor(selectedTab, visibleRaw)

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Canvas, surface = CardDark, onBackground = Ink, onSurface = Ink)) {
        Scaffold(
            containerColor = Canvas,
            bottomBar = {
                NavigationBar(containerColor = Color(0xE817243A), tonalElevation = 12.dp) {
                    val icons = listOf(Icons.Default.Home, Icons.Default.Lightbulb, Icons.Default.Thermostat, Icons.Default.DirectionsCar, Icons.Default.WaterDrop, Icons.Default.Settings)
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab; gridColumns = columnsFor(tab); arranging = false },
                            icon = { Icon(icons[index], contentDescription = tab) },
                            label = { Text(tab, fontSize = 9.sp, maxLines = 1) }
                        )
                    }
                }
            }
        ) { pad ->
            Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF0A1428), Color(0xFF11152B), Color(0xFF080F20)))).padding(pad).padding(horizontal = 18.dp).then(if (selectedTab == "Home") Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
                NeonTabHeader(
                    tab = selectedTab,
                    loading = loading,
                    onEdit = { if (visible.isNotEmpty()) arranging = !arranging },
                    onAdd = { showAddInfo = true },
                    onConfigure = {
                        configTab = if (selectedTab == "Configuración") configTab else selectedTab
                        selectedTab = "Configuración"
                        arranging = false
                    },
                    onRefresh = { if (selectedTab == "Home") { updateWeather(); refresh() } else refresh() },
                    onAlerts = { showAlerts = true }
                )

                if (selectedTab == "Home") {
                    Spacer(Modifier.height(8.dp))
                    Text("El tiempo ahora", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Condiciones meteorológicas en tu ubicación actual", fontSize = 12.sp, color = Muted)
                    Spacer(Modifier.height(14.dp))
                } else if (selectedTab != "Configuración") {
                    Text(
                        when (selectedTab) {
                            "Luces" -> "Iluminación de tu hogar"
                            "Calefacción" -> "Clima y temperatura"
                            "Coche" -> "Carga y dispositivos del vehículo"
                            "Termo 🚿" -> "Termo y agua caliente"
                            else -> ""
                        }, fontSize = 13.sp, color = Muted
                    )
                }

                if (error.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(color = Color(0xFFFFEEEE), shape = RoundedCornerShape(14.dp)) {
                        Text(error, color = Color(0xFFB42318), modifier = Modifier.padding(12.dp), fontSize = 13.sp)
                    }
                }

                if (selectedTab == "Home") {
                    WeatherPanel(weather = weather, loading = weatherLoading, error = weatherError,
                        onRefresh = { updateWeather() }, modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp))
                    if (visible.isNotEmpty()) {
                        ReorderableDeviceGrid(
                            devices = visible,
                            columns = gridColumns,
                            arranging = arranging,
                            homeScroll = true,
                            onStartArrange = { arranging = true },
                            onMove = { from, to -> moveDevice(selectedTab, from, to) },
                            onEdit = { d -> if (!arranging) editing = d },
                            onInspect = { d -> if (!arranging) inspecting = d },
                            onToggle = { d, code, value -> if (!arranging) toggle(d, code, value) }
                        )
                    } else if (devices.isNotEmpty()) {
                        Text("Puedes añadir dispositivos a Home desde Configuración.", color = Muted, fontSize = 11.sp,
                            modifier = Modifier.padding(top = 10.dp))
                    }
                } else if (selectedTab == "Coche") {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(top = 8.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                        item { CarHeroPanel(devices = visible) }
                        if (visible.isEmpty()) item { EmptyCategory("Coche") }
                        items(visible, key = { it.id }) { d ->
                            WallboxCard(d, onEdit = { editing = d }, onInspect = { inspecting = d }, onToggle = { code, value -> toggle(d, code, value) })
                        }
                    }
                } else if (selectedTab == "Configuración") {
                    // One scroll container owns the complete settings screen, including
                    // connection/session controls and the full native device list.
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            SettingsPanel(
                                count = devices.size,
                                configTab = configTab,
                                onConfigTabChange = { configTab = it },
                                columns = columnsFor(configTab),
                                onColumnsChange = { saveColumns(configTab, it) },
                                onArrange = {
                                    selectedTab = configTab
                                    gridColumns = columnsFor(configTab)
                                    arranging = true
                                },
                                onRefresh = { refresh() },
                                onLogin = { showSettings = true },
                                onLogout = {
                                    securePrefs.edit().remove("api_key").apply()
                                    apiKey = ""
                                    devices = emptyList()
                                    selectedTab = "Home"
                                    showSettings = true
                                }
                            )
                        }
                        item {
                            Text("Todos los dispositivos", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.padding(top = 8.dp))
                            Text("Aquí siempre aparecen en formato estándar para poder configurarlos.", fontSize = 11.sp, color = Muted)
                        }
                        if (devices.isEmpty()) {
                            item {
                                Text(
                                    if (loading) "Cargando dispositivos…" else "No hay dispositivos cargados. Pulsa «Actualizar dispositivos».",
                                    fontSize = 13.sp, color = Muted, modifier = Modifier.padding(vertical = 18.dp)
                                )
                            }
                        } else {
                            items(devices, key = { it.id }) { d ->
                                DeviceCard(d, onEdit = { editing = d }, onInspect = { inspecting = d }, onToggle = { code, value -> toggle(d, code, value) }, forceStandard = true)
                            }
                        }
                    }
                } else if (devices.isEmpty() && !loading) {
                    Spacer(Modifier.height(26.dp))
                    EmptyPanel(onConnect = { refresh() })
                } else if (visible.isEmpty() && !loading) {
                    Spacer(Modifier.height(24.dp))
                    EmptyCategory(selectedTab)
                } else {
                    if (arranging) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { arranging = false }) {
                                Text("FINALIZAR", color = Accent, fontWeight = FontWeight.Bold)
                            }                        }
                    }
                    if (visible.isNotEmpty()) {
                        ReorderableDeviceGrid(
                            devices = visible,
                            columns = gridColumns,
                            arranging = arranging,
                            onStartArrange = { arranging = true },
                            onMove = { from, to -> moveDevice(selectedTab, from, to) },
                            onEdit = { d -> if (!arranging) editing = d },
                            onInspect = { d -> if (!arranging) inspecting = d },
                            onToggle = { d, code, value -> if (!arranging) toggle(d, code, value) }
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        var keyText by remember(apiKey) { mutableStateOf(apiKey) }
        AlertDialog(
            onDismissRequest = { if (apiKey.isNotBlank()) showSettings = false },
            title = { Text(if (apiKey.isBlank()) "Conectar BREYDE HOME" else "Sesión y conexión") },
            text = {
                Column {
                    Text(
                        if (apiKey.isBlank()) "Introduce la clave API una vez. Se guardará cifrada en este móvil." else "La sesión está guardada en este móvil. Puedes actualizar la clave si fuera necesario.",
                        fontSize = 13.sp, color = Muted
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(keyText, { keyText = it }, label = { Text("Clave API") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    apiKey = keyText.trim()
                    securePrefs.edit().putString("api_key", apiKey).apply()
                    showSettings = false
                    refresh()
                }) { Text("Guardar y conectar") }
            },
            dismissButton = {
                if (apiKey.isNotBlank()) TextButton(onClick = { showSettings = false }) { Text("Cerrar") }
            }
        )
    }

    if (showAddInfo) {
        AlertDialog(
            onDismissRequest = { showAddInfo = false },
            title = { Text("Añadir dispositivo") },
            text = { Text("Los dispositivos se incorporan primero desde Tuya. Cuando lo hayas añadido o vinculado allí, pulsa «Actualizar» para cargarlo en BREYDE HOME y asignarlo a esta pestaña.", color = Muted) },
            confirmButton = {
                TextButton(onClick = { showAddInfo = false; refresh() }) { Text("ACTUALIZAR") }
            },
            dismissButton = { TextButton(onClick = { showAddInfo = false }) { Text("Cerrar") } }
        )
    }

    if (showAlerts) {
        val tabDevices = if (selectedTab == "Home") devices else devices.filter { it.tab == selectedTab }
        val offline = tabDevices.filter { !it.online }
        AlertDialog(
            onDismissRequest = { showAlerts = false },
            title = { Text("Avisos · $selectedTab") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (offline.isEmpty()) {
                        Text("No hay dispositivos desconectados en esta pestaña.", color = Muted)
                    } else {
                        Text("Dispositivos sin conexión:", color = Muted)
                        offline.forEach { Text("• ${it.title}", color = Color(0xFFFF777F), fontWeight = FontWeight.SemiBold) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAlerts = false; refresh() }) { Text("ACTUALIZAR") } },
            dismissButton = { TextButton(onClick = { showAlerts = false }) { Text("Cerrar") } }
        )
    }

    inspecting?.let { current ->
        DeviceDetailsDialog(current, onDismiss = { inspecting = null })
    }

    editing?.let { current ->
        DeviceEditor(current, onDismiss = { editing = null }, onSave = {
            saveDevice(it)
            editing = null
        })
    }
}

@Composable
private fun WeatherPanel(weather: WeatherSnapshot?, loading: Boolean, error: String, onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    val description = when (weather?.code) {
        0 -> "Despejado"
        1, 2 -> "Poco nuboso"
        3 -> "Nublado"
        45, 48 -> "Niebla"
        51, 53, 55, 56, 57 -> "Llovizna"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Lluvia"
        71, 73, 75, 77, 85, 86 -> "Nieve"
        in 95..99 -> "Tormenta"
        else -> "Tiempo actual"
    }
    val symbol = when (weather?.code) {
        0, 1 -> "☀️"
        2, 3 -> "🌤️"
        45, 48 -> "🌫️"
        51, 53, 55, 56, 57 -> "🌦️"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
        71, 73, 75, 77, 85, 86 -> "❄️"
        in 95..99 -> "⛈️"
        else -> "🌡️"
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(color = Panel, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("UBICACIÓN ACTUAL", fontSize = 10.sp, color = Accent, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(weather?.place ?: "Esperando ubicación del móvil", fontSize = 13.sp, color = Muted)
                    }
                    IconButton(onClick = onRefresh, enabled = !loading) { Icon(Icons.Default.Refresh, "Actualizar tiempo", tint = Accent) }
                }
                when {
                    loading -> {
                        Spacer(Modifier.height(18.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Accent)
                            Spacer(Modifier.width(12.dp))
                            Text("Obteniendo ubicación y tiempo…", color = Muted, fontSize = 13.sp)
                        }
                    }
                    weather != null -> {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(symbol, fontSize = 54.sp)
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text(String.format(java.util.Locale.getDefault(), "%.0f°", weather.temperature), fontSize = 48.sp, color = Ink, fontWeight = FontWeight.Light)
                                Text(description, color = Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("Sensación térmica %.0f°".format(weather.feelsLike), color = Muted, fontSize = 11.sp)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        HorizontalDivider(color = Color(0xFF52627A).copy(alpha = .55f))
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            WeatherMetric("HUMEDAD", "${weather.humidity}%", "💧")
                            WeatherMetric("VIENTO", "%.0f km/h".format(weather.wind), "🌬️")
                            WeatherMetric("LLUVIA", "%.1f mm".format(weather.precipitation), "🌧️")
                        }
                    }
                    else -> {
                        Spacer(Modifier.height(14.dp))
                        Text(error.ifBlank { "Pulsa actualizar para consultar el tiempo de tu ubicación." }, color = Muted, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onRefresh, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263D5A), contentColor = Accent)) {
                            Icon(Icons.Default.MyLocation, null)
                            Spacer(Modifier.width(8.dp))
                            Text("USAR MI UBICACIÓN")
                        }
                    }
                }
            }
        }
        Text("Datos meteorológicos actuales · Open-Meteo", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun WeatherMetric(label: String, value: String, icon: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, fontSize = 19.sp)
        Text(value, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Muted, fontSize = 9.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsPanel(
    count: Int, configTab: String, onConfigTabChange: (String) -> Unit,
    columns: Int, onColumnsChange: (Int) -> Unit, onArrange: () -> Unit,
    onRefresh: () -> Unit, onLogin: () -> Unit, onLogout: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("CONFIGURAR PESTAÑA", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Accent, letterSpacing = 1.5.sp)
                Text("Cada pestaña conserva sus propios ajustes.", fontSize = 12.sp, color = Muted)
                Spacer(Modifier.height(12.dp))
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(value = configTab, onValueChange = {}, readOnly = true,
                        label = { Text("Pestaña que quieres configurar") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Ink, unfocusedTextColor = Ink, focusedBorderColor = Accent, unfocusedBorderColor = Muted, focusedLabelColor = Accent, unfocusedLabelColor = Muted))
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        listOf("Home", "Luces", "Calefacción", "Coche", "Termo 🚿").forEach { tab ->
                            DropdownMenuItem(text = { Text(tab) }, onClick = { onConfigTabChange(tab); expanded = false })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Columnas de la cuadrícula", fontWeight = FontWeight.Bold, color = Ink)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..3).forEach { n ->
                        FilterChip(selected = columns == n, onClick = { onColumnsChange(n) }, label = { Text("$n") })
                    }
                }
                Text("Las filas se ajustan automáticamente a la altura real de las tarjetas.", fontSize = 11.sp, color = Muted)
                Spacer(Modifier.height(8.dp))
                Button(onClick = onArrange, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263D5A), contentColor = Accent)) {
                    Icon(Icons.Default.DragIndicator, null); Spacer(Modifier.width(8.dp)); Text("MOVER Y ORDENAR EN $configTab")
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("CONEXIÓN TUYA", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text("$count dispositivos detectados", fontSize = 13.sp, color = Muted)
                Spacer(Modifier.height(14.dp))
                Button(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Sync, null); Spacer(Modifier.width(8.dp)); Text("Actualizar dispositivos") }
                OutlinedButton(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("Cambiar clave API") }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("SESIÓN", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text("La sesión permanece guardada y cifrada en este móvil.", fontSize = 13.sp, color = Muted)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF727A))) {
                    Icon(Icons.Default.Logout, null); Spacer(Modifier.width(8.dp)); Text("Cerrar sesión")
                }
            }
        }
    }
}


@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ColumnScope.ReorderableDeviceGrid(
    devices: List<Device>,
    columns: Int,
    arranging: Boolean,
    homeScroll: Boolean = false,
    onStartArrange: () -> Unit,
    onMove: (String, String) -> Unit,
    onEdit: (Device) -> Unit,
    onInspect: (Device) -> Unit,
    onToggle: (Device, String, Boolean) -> Unit
) {
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    var gridCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val arrangingNow by rememberUpdatedState(arranging)
    val latestDevices by rememberUpdatedState(devices)

    val safeColumns = columns.coerceIn(1, 3)
    val rowCount = ((devices.size + safeColumns - 1) / safeColumns).coerceAtLeast(1)
    val rowHeight = when (safeColumns) { 1 -> 370; 2 -> 245; else -> 205 }
    val gridModifier = if (homeScroll) {
        Modifier.fillMaxWidth().height((rowCount * rowHeight).dp).onGloballyPositioned { gridCoordinates = it }
    } else {
        Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { gridCoordinates = it }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(safeColumns),
        state = gridState,
        modifier = gridModifier,
        contentPadding = PaddingValues(top = 12.dp, bottom = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(devices, key = { it.id }) { d ->
            var itemCoordinates by remember(d.id) { mutableStateOf<LayoutCoordinates?>(null) }
            val wobbleTransition = rememberInfiniteTransition(label = "device-wobble")
            val wobbleAngle by wobbleTransition.animateFloat(
                initialValue = -1.1f,
                targetValue = 1.1f,
                animationSpec = infiniteRepeatable(tween(190, easing = LinearEasing), RepeatMode.Reverse),
                label = "wobble-angle"
            )
            val isDragged = draggedId == d.id
            Box(
                Modifier.animateItemPlacement(tween(durationMillis = 230, easing = FastOutSlowInEasing))
                    .onGloballyPositioned { itemCoordinates = it }
                    .graphicsLayer {
                        translationX = if (isDragged) dragOffset.x else 0f
                        translationY = if (isDragged) dragOffset.y else 0f
                        shadowElevation = if (isDragged) 34f else if (arranging) 12f else 0f
                        scaleX = if (isDragged) 1.045f else 1f
                        scaleY = if (isDragged) 1.045f else 1f
                        rotationZ = if (isDragged) 0f else if (arranging) wobbleAngle else 0f
                    }
                    .zIndex(if (isDragged) 10f else 0f)
                    .pointerInput(d.id, arranging) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (!arrangingNow) {
                                val holdCancelled = withTimeoutOrNull(5000L) {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: return@withTimeoutOrNull true
                                        if (!change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                            return@withTimeoutOrNull true
                                        }
                                    }
                                    true
                                }
                                if (holdCancelled != null) return@awaitEachGesture
                                onStartArrange()
                            }

                            draggedId = d.id
                            dragOffset = androidx.compose.ui.geometry.Offset.Zero
                            var lastTargetId: String? = d.id
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) break
                                val delta = change.position - down.position
                                dragOffset = delta
                                val grid = gridCoordinates
                                val item = itemCoordinates
                                if (grid != null && item != null) {
                                    val point = grid.localPositionOf(item, change.position)
                                    val target = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                        point.x >= info.offset.x && point.x <= info.offset.x + info.size.width &&
                                            point.y >= info.offset.y && point.y <= info.offset.y + info.size.height
                                    }
                                    val targetId = target?.key?.toString()
                                    if (targetId != null && targetId != lastTargetId && latestDevices.any { it.id == targetId }) {
                                        onMove(d.id, targetId)
                                        lastTargetId = targetId
                                    }
                                }
                                change.consume()
                            }
                            draggedId = null
                            dragOffset = androidx.compose.ui.geometry.Offset.Zero
                        }
                    }
            ) {
                DeviceCard(d, onEdit = { if (!arrangingNow) onEdit(d) }, onInspect = { if (!arrangingNow) onInspect(d) }, onToggle = { code, value -> if (!arrangingNow) onToggle(d, code, value) })
                if (arranging) {
                    Surface(
                        color = if (isDragged) Accent.copy(alpha = 0.13f) else Accent.copy(alpha = 0.035f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.matchParentSize().border(
                            width = if (isDragged) 2.dp else 1.dp,
                            color = if (isDragged) Accent.copy(alpha = 0.9f) else Accent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(18.dp)
                        )
                    ) {}
                }
            }
        }
    }
}

@Composable
private fun NeonTabHeader(
    tab: String,
    loading: Boolean,
    onEdit: () -> Unit,
    onAdd: () -> Unit,
    onConfigure: () -> Unit,
    onRefresh: () -> Unit,
    onAlerts: () -> Unit
) {
    val subtitle = when (tab) {
        "Home" -> "Control de tu hogar"
        "Luces" -> "Iluminación de tu hogar"
        "Calefacción" -> "Clima y temperatura"
        "Coche" -> "Carga y dispositivos del vehículo"
        else -> "Diseño y preferencias"
    }
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(25.dp),
        shadowElevation = 18.dp,
        modifier = Modifier.fillMaxWidth().padding(top = 13.dp, bottom = 13.dp)
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xD9233855), Color(0xD9162038), Color(0xD92A2448))),
                RoundedCornerShape(25.dp)
            )
            .border(1.5.dp, Color(0xFF657D9D), RoundedCornerShape(25.dp))
    ) {
        Column(Modifier.padding(horizontal = 17.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("BREYDE  ／／", modifier = Modifier.weight(1f), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Accent, letterSpacing = 2.sp)
                Text("v${BuildConfig.VERSION_NAME}", fontSize = 9.sp, color = Color(0xFF9AB3CF), fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 7.dp))
                NeonHeaderAction(Icons.Default.Edit, Color(0xFFFFC45B), "Ordenar", onEdit)
                Spacer(Modifier.width(5.dp))
                NeonHeaderAction(Icons.Default.Add, Color(0xFF65DFFF), "Añadir", onAdd)
                Spacer(Modifier.width(7.dp))
                NeonHeaderAction(Icons.Default.Tune, Color(0xFFD18BFF), "Configurar", onConfigure)
                Spacer(Modifier.width(7.dp))
                NeonHeaderAction(if (loading) Icons.Default.Sync else Icons.Default.Refresh, Color(0xFF62E8F0), "Actualizar", onRefresh)
                Spacer(Modifier.width(7.dp))
                NeonHeaderAction(Icons.Default.Notifications, Color(0xFF9CAFC9), "Avisos", onAlerts)
            }
            Spacer(Modifier.height(10.dp))
            Text(tab, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
            Text(subtitle, fontSize = 13.sp, color = Color(0xFF70E8F0))
        }
    }
}

@Composable
private fun NeonHeaderAction(icon: ImageVector, glow: Color, label: String, onClick: () -> Unit) {
    Surface(
        color = Color(0xFF26334B),
        shape = CircleShape,
        shadowElevation = 9.dp,
        modifier = Modifier.size(34.dp).border(1.2.dp, glow.copy(alpha = 0.9f), CircleShape).clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = glow, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun EmptyPanel(onConnect: () -> Unit) {
    Surface(color = Panel, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.HomeWork, null, tint = Accent, modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(12.dp))
            Text("Tu hogar, a tu manera", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Conecta para cargar tus dispositivos reales.", fontSize = 13.sp, color = Muted)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onConnect, shape = RoundedCornerShape(14.dp)) { Text("Conectar dispositivos") }
        }
    }
}

@Composable
private fun EmptyCategory(tab: String) {
    Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Todavía no hay dispositivos aquí", fontWeight = FontWeight.Bold, color = Ink)
            Text("Abre la configuración de un dispositivo y asígnalo a $tab.", fontSize = 12.sp, color = Muted)
        }
    }
}

@Composable
fun SummaryCard(label: String, value: String, icon: ImageVector, modifier: Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = Color.White) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFE7F7F2), modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = Accent) }
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(label, fontSize = 8.sp, color = Muted, letterSpacing = 0.6.sp)
            }
        }
    }
}


private fun carNumber(d: Device, keys: List<String>): Double? {
    for (i in 0 until d.status.length()) {
        val x=d.status.optJSONObject(i) ?: continue
        val code=x.optString("code").lowercase()
        if (keys.any { code == it || code.contains(it) }) {
            val v=x.opt("value")
            val n=if(v is Number) v.toDouble() else if(v is String) v.toDoubleOrNull() else null
            if(n!=null && n.isFinite()) return n
        }
    }
    return null
}
private fun carFlag(d: Device, keys: List<String>): Boolean {
    for(i in 0 until d.status.length()) {
        val x=d.status.optJSONObject(i) ?: continue
        if(keys.any { x.optString("code").lowercase().contains(it) }) {
            val v=x.opt("value")
            if(v is Boolean) return v
            if(v is Number) return v.toInt()!=0
            if(v is String) return v.lowercase() in listOf("true","on","charging","active","1")
        }
    }
    return false
}
@Composable
private fun CarHeroPanel(devices: List<Device>) {
    val online=devices.count { it.online }
    val charging=devices.any { carFlag(it,listOf("charging","charge_status")) }
    val power=devices.firstNotNullOfOrNull { carNumber(it,listOf("charging_power","active_power","power_kw")) }
    Surface(color=Color(0xFF101D35),shape=RoundedCornerShape(27.dp),shadowElevation=15.dp,
        modifier=Modifier.fillMaxWidth().border(1.3.dp,Accent.copy(alpha=.65f),RoundedCornerShape(27.dp))) {
        Column(Modifier.padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Column { Text(online.toString()+"/"+devices.size+" ONLINE",color=Color(0xFF67F4BC),fontSize=10.sp,fontWeight=FontWeight.Bold); Text("CONTROLADORES",color=Muted,fontSize=8.sp) }
                Column(horizontalAlignment=Alignment.End) { Text(if(charging) "CARGA ACTIVA" else "ESTADO REAL",color=Accent,fontSize=10.sp,fontWeight=FontWeight.Bold); Text(power?.let { String.format(java.util.Locale.US,"%.2f kW",it) } ?: "SIN POTENCIA",color=Ink,fontSize=10.sp) }
            }
            CarHudIllustration(Modifier.fillMaxWidth().height(220.dp))
            Text("ROMI · CARGA ELÉCTRICA",color=Ink,fontSize=17.sp,fontWeight=FontWeight.ExtraBold)
            Text("Datos en directo de tus controladores Wallbox",color=Muted,fontSize=11.sp)
        }
    }
}
@Composable
private fun CarHudIllustration(modifier: Modifier=Modifier) {
    Image(
        painter = painterResource(id = R.drawable.romi_car_reference),
        contentDescription = "ROMI sobre plataforma luminosa, diseño de referencia del panel de coche",
        modifier = modifier,
        contentScale = ContentScale.Fit
    )
}
@Composable
private fun WallboxCard(d: Device,onEdit:()->Unit,onInspect:()->Unit,onToggle:(String,Boolean)->Unit) {
    val switches=(0 until d.status.length()).mapNotNull { i -> val x=d.status.optJSONObject(i) ?: return@mapNotNull null; val code=x.optString("code"); if(code.startsWith("switch") && x.opt("value") is Boolean) Triple(code,x.optBoolean("value"),code) else null }
    val percent=carNumber(d,listOf("charge_percent","charging_percent","charge_percentage","battery_percent","soc"))
    val power=carNumber(d,listOf("charging_power","active_power","power_kw"))
    val charging=carFlag(d,listOf("charging","charge_status","charging_status"))
    val edge=if(d.online) Color(0xFF50E5D7) else Color(0xFF78859D)
    Surface(color=Color(0xE91A2940),shape=RoundedCornerShape(24.dp),shadowElevation=13.dp,modifier=Modifier.fillMaxWidth().border(1.5.dp,edge.copy(alpha=.7f),RoundedCornerShape(24.dp))) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Surface(color=Color(0xFF102C43),shape=RoundedCornerShape(15.dp),modifier=Modifier.size(64.dp).border(1.dp,edge,RoundedCornerShape(15.dp))) { Box(contentAlignment=Alignment.Center) { Icon(Icons.Default.BatteryChargingFull,null,tint=edge,modifier=Modifier.size(42.dp)) } }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.title,color=Ink,fontSize=16.sp,fontWeight=FontWeight.ExtraBold,maxLines=1)
                    Text(d.type.takeUnless { it.equals("null",true) }.orEmpty().ifBlank { "Cargador de coche eléctrico" },color=Muted,fontSize=11.sp,maxLines=1)
                    Spacer(Modifier.height(5.dp))
                    Text(if(d.online) "● ONLINE" else "● OFFLINE",color=if(d.online) Color(0xFF65F4A8) else Muted,fontSize=10.sp,fontWeight=FontWeight.Bold)
                }
                IconButton(onClick=onInspect) { Icon(Icons.Default.AddCircle,"Detalles completos",tint=Accent) }
                IconButton(onClick=onEdit) { Icon(Icons.Default.Tune,"Personalizar Wallbox",tint=Muted) }
            }
            if(percent!=null || power!=null || charging) {
                Spacer(Modifier.height(14.dp))
                if(percent!=null) {
                    Box(Modifier.fillMaxWidth().height(10.dp).background(Color(0xFF35465E),RoundedCornerShape(8.dp)).border(1.dp,Color(0xFF60758D),RoundedCornerShape(8.dp))) {
                        Box(Modifier.fillMaxWidth((percent/100.0).toFloat().coerceIn(0f,1f)).fillMaxHeight().padding(1.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF23B8F4),Color(0xFF62F69A))),RoundedCornerShape(7.dp)))
                    }
                }
                Text((if(percent!=null) percent.toInt().coerceIn(0,100).toString()+"% · " else "")+(if(charging) "CARGANDO" else "DATOS DEL CONTROLADOR")+(if(power!=null) " · "+String.format(java.util.Locale.US,"%.2f kW",power) else ""),color=Accent,fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=6.dp))
            } else Text("Sin datos de carga disponibles en este controlador",color=Muted,fontSize=11.sp,modifier=Modifier.padding(top=12.dp))
            Spacer(Modifier.height(13.dp)); HorizontalDivider(color=Color(0xFF52627A).copy(alpha=.55f))
            switches.forEach { (code,value,_) -> Row(Modifier.fillMaxWidth().padding(top=8.dp),verticalAlignment=Alignment.CenterVertically) { Text("Encendido",color=Ink,fontSize=13.sp,modifier=Modifier.weight(1f)); Switch(checked=value,onCheckedChange={onToggle(code,it)},enabled=d.online) } }
            if(switches.isEmpty()) Text("Este controlador no expone un interruptor compatible",color=Muted,fontSize=10.sp,modifier=Modifier.padding(top=9.dp))
            ElectricalReadout(d.status, Modifier.fillMaxWidth().padding(top = 5.dp))
            }
    }
}

@Composable
fun DeviceCard(d: Device, onEdit: () -> Unit, onInspect: () -> Unit, onToggle: (String, Boolean) -> Unit, forceStandard: Boolean = false) {
    val switches = (0 until d.status.length()).mapNotNull { i ->
        val s = d.status.optJSONObject(i) ?: return@mapNotNull null
        val code = s.optString("code")
        if (code.startsWith("switch") && s.has("value") && s.opt("value") is Boolean)
            Triple(code, s.optBoolean("value"), code.replace("_", " ").uppercase()) else null
    }
    val icon = when {
        d.icon != "Automático" -> when {
            d.icon.contains("Luz") -> Icons.Default.Lightbulb
            d.icon.contains("Enchufe") || d.icon.contains("Energía") -> Icons.Default.Power
            d.icon.contains("Termostato") -> Icons.Default.Thermostat
            d.icon.contains("Coche") -> Icons.Default.DirectionsCar
            d.icon.contains("Ventilador") -> Icons.Default.Air
            d.icon.contains("Cerradura") -> Icons.Default.Lock
            d.icon.contains("Persiana") -> Icons.Default.Blinds
            d.icon.contains("Cámara") -> Icons.Default.Videocam
            d.icon.contains("Alarma") -> Icons.Default.NotificationsActive
            d.icon.contains("Agua") -> Icons.Default.WaterDrop
            d.icon.contains("Sensor") -> Icons.Default.Sensors
            d.icon.contains("TV") -> Icons.Default.Tv
            d.icon.contains("Altavoz") -> Icons.Default.Speaker
            else -> Icons.Default.Devices
        }
        d.type.contains("Bombilla") || d.type.contains("Luz") || d.type.contains("LED") -> Icons.Default.Lightbulb
        d.type.contains("Termostato") || d.type.contains("Calefacción") || d.type.contains("Radiador") -> Icons.Default.Thermostat
        d.type.contains("Cargador de coche") -> Icons.Default.DirectionsCar
        d.type.contains("Enchufe") || d.type.contains("Relé") -> Icons.Default.Power
        else -> Icons.Default.Devices
    }
    if (d.controlStyle == "Interruptor cuadrado" && !forceStandard) {
        SquareSwitchCard(d, switches.firstOrNull(), onInspect, onToggle)
    } else if (d.controlStyle == "Panel" && !forceStandard) {
        PanelControlCard(d, switches.firstOrNull(), onEdit, onInspect, onToggle)
    } else {
    Surface(color = CardDark, shape = RoundedCornerShape(19.dp), shadowElevation = 12.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = if (d.online) Color(0xFFE7F7F2) else Color(0xFFF0F2F5), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(43.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = if (d.online) Accent else Muted) }
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                    Text(listOf(d.type, d.room).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 10.sp, color = Muted)
                }
                IconButton(onClick = onInspect) { Icon(Icons.Default.AddCircle, "Detalles completos del dispositivo", tint = Accent) }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Tune, "Personalizar dispositivo", tint = Muted) }
                Surface(color = if (d.online) Color(0xFFE7F7F2) else Color(0xFFF0F2F5), shape = CircleShape) {
                    Text(if (d.online) "ONLINE" else "OFF", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = if (d.online) Accent else Muted, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                }
            }
            if (switches.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = Color(0xFFF0F2F5))
                switches.forEach { (code, value, label) ->
                    Row(Modifier.fillMaxWidth().padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (label == "SWITCH") "Encendido" else label, fontSize = 12.sp, color = Ink, modifier = Modifier.weight(1f))
                        Switch(checked = value, onCheckedChange = { onToggle(code, it) }, enabled = d.online)
                    }
                }
            }
            ElectricalReadout(d.status)
        }
    }
    }
}

@Composable
private fun SquareSwitchCard(d: Device, switch: Triple<String, Boolean, String>?, onInspect: () -> Unit, onToggle: (String, Boolean) -> Unit) {
    val isOn = switch?.second == true
    val scale = d.controlSize.coerceIn(20, 100) / 100f
    val glow = if (isOn) Color(0xFF42F6A2) else Color(0xFFFF6268)
    val titleColor = if (isOn) Color(0xFF70FFC0) else Color(0xFFFF858A)
    val cardShape = RoundedCornerShape(25.dp)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            color = Color(0xFF202D43),
            shape = cardShape,
            shadowElevation = 28.dp,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(scale).aspectRatio(1f)
                .border(2.dp, Color(0xFF8193A9).copy(alpha = 0.72f), cardShape)
                .clickable(enabled = d.online && switch != null) {
                    switch?.let { onToggle(it.first, !it.second) }
                }
        ) {
            Box {
                Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(Color(0xFF34445A), Color(0xFF1B2940), Color(0xFF111C30)),
                            start = androidx.compose.ui.geometry.Offset(0f, 0f),
                            end = androidx.compose.ui.geometry.Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                        )
                    )
                )
                Box(
                    Modifier.fillMaxSize().padding(5.dp)
                        .border(1.dp, Color(0xFFB8C7D8).copy(alpha = 0.16f), RoundedCornerShape(21.dp))
                )
                Box(Modifier.fillMaxSize().background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(glow.copy(alpha = 0.13f), Color.Transparent, Color.Transparent),
                        radius = 520f
                    )
                ))
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val step = 18.dp.toPx()
                    var x = 0f
                    while (x < size.width) {
                        drawLine(Color(0xFFA9C0D8).copy(alpha = 0.075f), androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(Color(0xFFA9C0D8).copy(alpha = 0.075f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1f)
                        y += step
                    }
                    drawLine(glow.copy(alpha = 0.22f), androidx.compose.ui.geometry.Offset(size.width * 0.28f, 1f), androidx.compose.ui.geometry.Offset(size.width * 0.72f, 1f), 3.dp.toPx())
                    drawLine(glow.copy(alpha = 0.16f), androidx.compose.ui.geometry.Offset(size.width * 0.28f, size.height - 1f), androidx.compose.ui.geometry.Offset(size.width * 0.72f, size.height - 1f), 2.dp.toPx())
                }

                Column(Modifier.fillMaxSize().padding(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            d.title.uppercase(),
                            modifier = Modifier.weight(1f),
                            fontSize = (15 * scale.coerceAtLeast(0.7f)).sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = titleColor,
                            maxLines = 1
                        )
                        IconButton(onClick = onInspect, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.AddCircle, "Detalles completos", tint = Accent, modifier = Modifier.size(23.dp)) }
                        // Glass LED with a raised metallic bezel and a luminous core.
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF46566C),
                            shadowElevation = 10.dp,
                            modifier = Modifier.size(31.dp).border(1.5.dp, Color(0xFF9EADBF).copy(alpha = 0.7f), CircleShape)
                        ) {
                            Box(Modifier.padding(3.dp).background(glow.copy(alpha = 0.24f), CircleShape)
                                .border(1.dp, glow.copy(alpha = 0.8f), CircleShape).padding(3.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.radialGradient(
                                        listOf(if (d.online) glow else Muted, glow.copy(alpha = 0.72f), Color(0xFF29364A))
                                    ), CircleShape
                                ))
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        // Broad halo behind the physical push button.
                        Surface(
                            shape = CircleShape,
                            color = glow.copy(alpha = 0.12f),
                            shadowElevation = 26.dp,
                            modifier = Modifier.size((151 * scale.coerceAtLeast(0.62f)).dp)
                                .border(1.dp, glow.copy(alpha = 0.18f), CircleShape)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF53647A),
                                    shadowElevation = 14.dp,
                                    modifier = Modifier.size((130 * scale.coerceAtLeast(0.62f)).dp)
                                        .border(2.dp, Color(0xFFA8B7C8).copy(alpha = 0.52f), CircleShape)
                                        .padding(6.dp)
                                ) {
                                    Box(
                                        Modifier.fillMaxSize().background(
                                            androidx.compose.ui.graphics.Brush.radialGradient(
                                                listOf(Color(0xFF65758A), Color(0xFF2A3A51), Color(0xFF17243A))
                                            ), CircleShape
                                        ).border(2.dp, glow.copy(alpha = 0.95f), CircleShape)
                                            .padding(5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(0xFF26364C),
                                            shadowElevation = 12.dp,
                                            modifier = Modifier.fillMaxSize()
                                                .border(2.dp, glow.copy(alpha = 0.65f), CircleShape)
                                        ) {
                                            Box(
                                                Modifier.fillMaxSize().background(
                                                    androidx.compose.ui.graphics.Brush.radialGradient(
                                                        listOf(Color(0xFF4A5A70), Color(0xFF202E44), Color(0xFF121D30))
                                                    ), CircleShape
                                                ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.PowerSettingsNew,
                                                    contentDescription = if (isOn) "Apagar" else "Encender",
                                                    tint = glow,
                                                    modifier = Modifier.size((58 * scale.coerceAtLeast(0.65f)).dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (switch == null || !d.online) {
                        Text(if (switch == null) "SIN INTERRUPTOR" else "SIN CONEXIÓN", color = Muted, fontSize = 8.sp)
                    }
                }
            }
        }
        ElectricalReadout(d.status, Modifier.fillMaxWidth(scale).padding(top = 4.dp))
    }
}

@Composable
private fun PanelControlCard(d: Device, switch: Triple<String, Boolean, String>?, onEdit: () -> Unit, onInspect: () -> Unit, onToggle: (String, Boolean) -> Unit) {
    val on = switch?.second == true
    val scale = d.controlSize.coerceIn(20, 100) / 100f
    val green = Color(0xFF31E69A)
    val shape = RoundedCornerShape(26.dp)
    val data = remember(d.status.toString()) {
        (0 until d.status.length()).mapNotNull { i ->
            val item = d.status.optJSONObject(i) ?: return@mapNotNull null
            val v = when (val raw = item.opt("value")) { is Number -> raw.toDouble(); is String -> raw.toDoubleOrNull(); else -> null } ?: return@mapNotNull null
            item.optString("code").lowercase(Locale.ROOT) to v
        }.toMap()
    }
    fun v(vararg keys: String): Double? = keys.firstNotNullOfOrNull { data[it] }
    // Tuya meter DPs: cur_* values are scaled; generic values are already in SI units.
    val powerKw = v("cur_power")?.div(10000.0) ?: v("active_power", "power")?.div(1000.0)
    val power = powerKw?.let { String.format(Locale.US, "%.3f kW", it) } ?: "—"
    val voltage = (v("cur_voltage")?.div(10.0) ?: v("voltage", "voltage_a", "voltage_phase_a"))?.let { String.format(Locale.US, "%.1f V", it) } ?: "—"
    val current = (v("cur_current")?.div(1000.0) ?: v("current", "electric_current", "current_a"))?.let { String.format(Locale.US, "%.2f A", it) } ?: "—"
    val leakage = (v("leakage_current", "cur_leakage", "residual_current")?.let { if (data.containsKey("cur_leakage")) it / 1000.0 else it })?.let { String.format(Locale.US, "%.3f A", it) } ?: "—"
    val total = (v("total_forward_energy_kwh", "forward_energy_kwh") ?: v("total_forward_energy", "add_ele", "forward_energy")?.div(100.0))?.let { String.format(Locale.US, "%,.2f", it) } ?: "—"
    val balance = (v("balance_energy_kwh", "balance_energy")?.let { if (data.containsKey("balance_energy")) it / 100.0 else it })?.let { String.format(Locale.US, "%,.2f kWh", it) } ?: "—"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(color=Color(0xFF142B3D), shape=shape, shadowElevation=22.dp,
            modifier=Modifier.fillMaxWidth(scale).aspectRatio(1f).border(1.dp, Color(0xFF8BD7F0).copy(alpha=.48f), shape)) {
            Box {
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF34566B), Color(0xFF1C3A50), Color(0xFF0B1C2C)))))
                Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Surface(color=Color(0xFFDAE5EA), shape=RoundedCornerShape(8.dp), modifier=Modifier.size(27.dp)) {
                            Box(contentAlignment=Alignment.Center) { Icon(Icons.Default.Speed, null, tint=Color(0xFF24445A), modifier=Modifier.size(19.dp)) }
                        }
                        Spacer(Modifier.width(7.dp))
                        Text(d.title.uppercase(), color=Color.White, fontSize=10.sp, fontWeight=FontWeight.ExtraBold, maxLines=1, modifier=Modifier.weight(1f))
                        Surface(color=if(on) green.copy(alpha=.2f) else Color(0xFF526170), shape=CircleShape,
                            modifier=Modifier.clickable(enabled=d.online && switch!=null) { switch?.let { onToggle(it.first,!it.second) } }) {
                            Row(Modifier.padding(horizontal=7.dp, vertical=4.dp), verticalAlignment=Alignment.CenterVertically) {
                                Box(Modifier.size(6.dp).background(if(on) green else Muted, CircleShape))
                                Spacer(Modifier.width(4.dp)); Text(if(on) "ON" else "OFF", color=Color.White, fontSize=8.sp, fontWeight=FontWeight.Bold)
                            }
                        }
                        IconButton(onClick=onInspect, modifier=Modifier.size(27.dp)) { Icon(Icons.Default.AddCircle, "Detalles completos", tint=Accent, modifier=Modifier.size(16.dp)) }
                        IconButton(onClick=onEdit, modifier=Modifier.size(27.dp)) { Icon(Icons.Default.Edit, "Editar", tint=Color.White, modifier=Modifier.size(14.dp)) }
                    }
                    Column(Modifier.fillMaxWidth().background(Color(0x332D526A), RoundedCornerShape(11.dp)).padding(horizontal=9.dp, vertical=5.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Icon(Icons.Default.Bolt, null, tint=Color(0xFFFFC64D), modifier=Modifier.size(19.dp))
                            Spacer(Modifier.width(5.dp)); Text(total, color=Color.White, fontSize=19.sp, fontWeight=FontWeight.ExtraBold, maxLines=1)
                            Spacer(Modifier.width(4.dp)); Text("kWh", color=Color(0xFFDAE7EF), fontSize=9.sp)
                        }
                        Text("Total forward energy (kWh)", color=Color(0xFFB6C8D4), fontSize=7.sp)
                        Text(balance, color=Color.White, fontSize=11.sp, fontWeight=FontWeight.Bold)
                        Text("Balance of energy (kWh)", color=Color(0xFFB6C8D4), fontSize=7.sp)
                    }
                    Row(Modifier.weight(1f), horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            PanelMetric(Icons.Default.Bolt, "Active Power", power, Modifier.weight(1f))
                            PanelMetric(Icons.Default.Bolt, "Current", current, Modifier.weight(1f))
                        }
                        Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            PanelMetric(Icons.Default.Waves, "Voltage", voltage, Modifier.weight(1f))
                            PanelMetric(Icons.Default.Shield, "Leakage Current", leakage, Modifier.weight(1f))
                        }
                    }
                    Row(Modifier.fillMaxWidth().background(Color(0x332D526A), RoundedCornerShape(8.dp)).padding(7.dp), verticalAlignment=Alignment.CenterVertically) {
                        Text(
                            if (d.status.length() > 0) "Lecturas actuales del dispositivo" else "Esperando lecturas reales del contador",
                            color=Color(0xFFB6C8D4), fontSize=8.sp, maxLines=1
                        )
                    }
                    HorizontalDivider(color=Color(0x558BA8BA), thickness=.7.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceEvenly, verticalAlignment=Alignment.CenterVertically) {
                        PanelAction(Icons.Default.PowerSettingsNew, "Power: " + if(on) "ON" else "OFF", switch!=null && d.online) { switch?.let { onToggle(it.first,!it.second) } }
                        PanelAction(Icons.Default.Paid, "Expense", false) {}
                        PanelAction(Icons.Default.Schedule, "Schedule", false) {}
                        PanelAction(Icons.Default.Settings, "Settings", true, onEdit)
                    }
                    Text("Click to view operation record  ›", color=Color(0xFFB6C8D4), fontSize=7.sp, modifier=Modifier.fillMaxWidth(), textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        ElectricalReadout(d.status, Modifier.fillMaxWidth(scale).padding(top=4.dp))
    }
}

@Composable
private fun PanelMetric(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color=Color(0x443F6C84), shape=RoundedCornerShape(9.dp), modifier=modifier.border(.7.dp, Color(0x668CB7C9), RoundedCornerShape(9.dp))) {
        Column(Modifier.fillMaxSize().padding(horizontal=7.dp, vertical=4.dp), verticalArrangement=Arrangement.Center) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Icon(icon, null, tint=Color(0xFFCFDDE5), modifier=Modifier.size(10.dp))
                Spacer(Modifier.width(4.dp)); Text(label, color=Color(0xFFB6C8D4), fontSize=7.sp, maxLines=1)
            }
            Text(value, color=Color.White, fontSize=11.sp, fontWeight=FontWeight.Bold, maxLines=1)
        }
    }
}

@Composable
private fun PanelAction(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Column(horizontalAlignment=Alignment.CenterHorizontally, modifier=Modifier.clickable(enabled=enabled, onClick=onClick).padding(horizontal=2.dp, vertical=1.dp)) {
        Icon(icon, null, tint=if(enabled) Color(0xFFD8E8F0) else Color(0xFF8196A5), modifier=Modifier.size(13.dp))
        Text(label, color=if(enabled) Color(0xFFE7F0F5) else Color(0xFF8196A5), fontSize=6.sp, maxLines=1)
    }
}

@Composable
private fun ElectricalReadout(status: JSONArray, modifier: Modifier = Modifier) {
    data class Metric(val label: String, val display: String)
    val metrics = remember(status.toString()) {
        val result = mutableListOf<Metric>()
        val known = mapOf(
            // Tuya energy-meter DPs (raw values use the device-specific scales below).
            "cur_voltage" to Triple("Voltaje", "V", 10.0),
            "cur_power" to Triple("Potencia", "W", 10.0),
            "cur_current" to Triple("Amperaje", "A", 1000.0),
            // Common SI aliases returned by plugs, relays and smart breakers.
            "voltage" to Triple("Voltaje", "V", 1.0),
            "voltage_a" to Triple("Voltaje fase A", "V", 1.0),
            "voltage_b" to Triple("Voltaje fase B", "V", 1.0),
            "voltage_c" to Triple("Voltaje fase C", "V", 1.0),
            "voltage_phase_a" to Triple("Voltaje fase A", "V", 1.0),
            "voltage_phase_b" to Triple("Voltaje fase B", "V", 1.0),
            "voltage_phase_c" to Triple("Voltaje fase C", "V", 1.0),
            "active_power" to Triple("Potencia", "W", 1.0),
            "power" to Triple("Potencia", "W", 1.0),
            "power_a" to Triple("Potencia fase A", "W", 1.0),
            "power_b" to Triple("Potencia fase B", "W", 1.0),
            "power_c" to Triple("Potencia fase C", "W", 1.0),
            "power_kw" to Triple("Potencia", "W", 0.001),
            "current" to Triple("Amperaje", "A", 1.0),
            "electric_current" to Triple("Amperaje", "A", 1.0),
            "current_a" to Triple("Amperaje fase A", "A", 1.0),
            "current_b" to Triple("Amperaje fase B", "A", 1.0),
            "current_c" to Triple("Amperaje fase C", "A", 1.0),
            "frequency" to Triple("Frecuencia", "Hz", 1.0),
            "power_factor" to Triple("Factor potencia", "", 1.0),
            "total_forward_energy" to Triple("Energía total", "kWh", 100.0),
            "total_forward_energy_kwh" to Triple("Energía total", "kWh", 1.0),
            "forward_energy_kwh" to Triple("Energía", "kWh", 1.0),
            "add_ele" to Triple("Energía", "kWh", 100.0),
            "forward_energy" to Triple("Energía", "kWh", 100.0)
        )
        val labels = mapOf(
            "leakage_current" to "Fuga", "cur_leakage" to "Fuga",
            "residual_current" to "Corriente residual", "temperature" to "Temperatura",
            "switch" to "Interruptor", "overload" to "Sobrecarga",
            "power_on" to "Alimentación", "voltage_a" to "Voltaje fase A",
            "voltage_b" to "Voltaje fase B", "voltage_c" to "Voltaje fase C",
            "current_a" to "Corriente fase A", "current_b" to "Corriente fase B",
            "current_c" to "Corriente fase C", "power_a" to "Potencia fase A",
            "power_b" to "Potencia fase B", "power_c" to "Potencia fase C"
        )
        for (i in 0 until status.length()) {
            val item = status.optJSONObject(i) ?: continue
            val code = item.optString("code").lowercase(Locale.ROOT)
            val rawValue = item.opt("value")
            val raw = when (rawValue) {
                is Number -> rawValue.toDouble()
                is String -> rawValue.toDoubleOrNull()
                else -> null
            } ?: continue
            if (!raw.isFinite()) continue
            val spec = known[code]
            val display = if (spec != null) {
                val value = raw / spec.third
                val digits = if (spec.second == "A") 2 else if (spec.second == "W") 1 else 1
                "${spec.first}: ${String.format(Locale.US, "%.${digits}f", value)} ${spec.second}".trim()
            } else {
                val label = labels[code] ?: code.replace('_', ' ').replaceFirstChar { it.uppercase() }
                "$label: ${String.format(Locale.US, "%.2f", raw)}"
            }
            result.add(Metric(code, display))
        }
        result.distinctBy { it.label }
    }
    if (metrics.isEmpty()) return
    BoxWithConstraints(modifier = modifier) {
        val columns = when { maxWidth < 150.dp -> 1; maxWidth < 300.dp -> 2; else -> 3 }
        Surface(color = Color(0x99202D43), shape = RoundedCornerShape(7.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                metrics.chunked(columns).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        line.forEach { metric ->
                            Text(metric.display, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 2, softWrap = true, modifier = Modifier.weight(1f).padding(horizontal = 2.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                        repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
@Composable
private fun ElectricalValue(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 8.sp, color = Muted, fontWeight = FontWeight.Bold)
        Text(value, fontSize = 13.sp, color = Ink, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DeviceDetailsDialog(device: Device, onDismiss: () -> Unit) {
    val rows = remember(device.id, device.status.toString()) {
        (0 until device.status.length()).mapNotNull { index ->
            val item = device.status.optJSONObject(index) ?: return@mapNotNull null
            val code = item.optString("code").ifBlank { "Dato ${index + 1}" }
            val raw = item.opt("value")
            val value = when (raw) {
                null, JSONObject.NULL -> "—"
                is JSONObject, is JSONArray -> raw.toString()
                else -> raw.toString()
            }
            code to value
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(device.title, color = Ink, fontWeight = FontWeight.Bold)
                Text("FICHA DEL DISPOSITIVO", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(if (device.online) "● ONLINE" else "● OFFLINE", color = if (device.online) Color(0xFF65F4A8) else Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Tipo: ${device.type}", color = Muted, fontSize = 12.sp)
                if (device.room.isNotBlank()) Text("Habitación: ${device.room}", color = Muted, fontSize = 12.sp)
                if (device.account.isNotBlank()) Text("Cuenta: ${device.account}", color = Muted, fontSize = 12.sp)
                Text("ID: ${device.id}", color = Muted, fontSize = 10.sp)
                HorizontalDivider(color = Color(0xFF52627A))
                Text("DATOS Y ESTADOS DEVUELTOS POR TUYA (${rows.size})", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                if (rows.isEmpty()) {
                    Text("Tuya no ha devuelto lecturas para este dispositivo. Actualiza el estado cuando esté conectado.", color = Muted, fontSize = 12.sp)
                } else {
                    rows.forEach { (code, value) ->
                        Surface(color = Color(0xFF17263B), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(code.replace('_', ' '), color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                Text(value, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Text("Esta ficha muestra los datos reales que expone la API vinculada. Los ajustes internos exclusivos de la app Tuya no están disponibles mediante esta API.", color = Muted, fontSize = 10.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("CERRAR", color = Accent) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceEditor(device: Device, onDismiss: () -> Unit, onSave: (Device) -> Unit) {
    var name by remember(device.id) { mutableStateOf(device.customName) }
    var tab by remember(device.id) { mutableStateOf(device.tab) }
    var type by remember(device.id) { mutableStateOf(device.type) }
    var icon by remember(device.id) { mutableStateOf(device.icon) }
    var controlStyle by remember(device.id) { mutableStateOf(device.controlStyle) }
    var controlSize by remember(device.id) { mutableIntStateOf(device.controlSize) }
    var sizeExpanded by remember { mutableStateOf(false) }
    var styleExpanded by remember { mutableStateOf(false) }
    var tabExpanded by remember { mutableStateOf(false) }
    var typeExpanded by remember { mutableStateOf(false) }
    var iconExpanded by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personalizar dispositivo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(device.name, fontSize = 12.sp, color = Muted)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre personalizado") }, singleLine = true)
                ExposedDropdownMenuBox(expanded = tabExpanded, onExpandedChange = { tabExpanded = !tabExpanded }) {
                    OutlinedTextField(value = tab, onValueChange = {}, readOnly = true, label = { Text("Pestaña") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(tabExpanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = tabExpanded, onDismissRequest = { tabExpanded = false }) {
                        listOf("Sin asignar", "Home", "Termo 🚿", "Luces", "Calefacción", "Coche").forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = { tab = if (option == "Sin asignar") "" else option; tabExpanded = false })
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = !typeExpanded }) {
                    OutlinedTextField(value = type, onValueChange = {}, readOnly = true, label = { Text("Tipo de dispositivo") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeExpanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        types.forEach { option -> DropdownMenuItem(text = { Text(option, fontSize = 13.sp) }, onClick = { type = option; typeExpanded = false }) }
                    }
                }
                ExposedDropdownMenuBox(expanded = styleExpanded, onExpandedChange = { styleExpanded = !styleExpanded }) {
                    OutlinedTextField(value = controlStyle, onValueChange = {}, readOnly = true, label = { Text("Diseño del control") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(styleExpanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = styleExpanded, onDismissRequest = { styleExpanded = false }) {
                        listOf("Estándar", "Interruptor cuadrado", "Panel").forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { controlStyle = option; styleExpanded = false }) }
                    }
                }
                if (controlStyle == "Interruptor cuadrado" || controlStyle == "Panel") {
                    ExposedDropdownMenuBox(expanded = sizeExpanded, onExpandedChange = { sizeExpanded = !sizeExpanded }) {
                        OutlinedTextField(value = "$controlSize%", onValueChange = {}, readOnly = true,
                            label = { Text("Tamaño del interruptor") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(sizeExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = sizeExpanded, onDismissRequest = { sizeExpanded = false }) {
                            listOf(100, 80, 60, 40, 20).forEach { size ->
                                DropdownMenuItem(text = { Text("$size%") }, onClick = { controlSize = size; sizeExpanded = false })
                            }
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = iconExpanded, onExpandedChange = { iconExpanded = !iconExpanded }) {
                    OutlinedTextField(value = icon, onValueChange = {}, readOnly = true, label = { Text("Icono") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(iconExpanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = iconExpanded, onDismissRequest = { iconExpanded = false }) {
                        iconNames.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { icon = option; iconExpanded = false }) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(device.copy(customName = name.trim(), tab = tab, type = type, icon = icon, controlStyle = controlStyle, controlSize = controlSize)) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}