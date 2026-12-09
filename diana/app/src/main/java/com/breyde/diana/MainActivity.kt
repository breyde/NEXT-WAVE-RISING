package com.breyde.diana

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray

private val Navy = Color(0xFF14243A)
private val Blue = Color(0xFF2864D7)
private val Canvas = Color(0xFFF4F6FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Canvas)) { DianaApp() } }
    }
}

@Composable
private fun DianaApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("diana_data", 0) }
    var page by remember { mutableStateOf("Partida") }
    var mode by remember { mutableStateOf("Suma de puntos") }
    var targetName by remember { mutableStateOf("Diana clásica") }
    var zoneCount by remember { mutableStateOf("10") }
    var points by remember { mutableStateOf("10,9,8,7,6,5,4,3,2,1") }
    var entry by remember { mutableStateOf("") }
    var playerInput by remember { mutableStateOf("") }
    var activePlayer by remember { mutableStateOf("Jugador 1") }
    var total by remember { mutableIntStateOf(0) }
    var groups by remember { mutableIntStateOf(0) }
    var rounds by remember { mutableIntStateOf(0) }
    var names by remember { mutableStateOf(listOf("Diana clásica")) }
    var history by remember { mutableStateOf(listOf<String>()) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf("Prepara la partida y registra los resultados.") }

    LaunchedEffect(Unit) {
        val saved = prefs.getString("configs", null)
        if (!saved.isNullOrBlank()) runCatching {
            val arr = JSONArray(saved)
            names = (0 until arr.length()).map { arr.getString(it) }.ifEmpty { listOf("Diana clásica") }
        }
        activePlayer = prefs.getString("player", "Jugador 1") ?: "Jugador 1"
        total = prefs.getInt("total", 0)
        rounds = prefs.getInt("rounds", 0)
        groups = prefs.getInt("groups", 0)
    }
    fun persist() {
        prefs.edit().putString("player", activePlayer).putInt("total", total).putInt("rounds", rounds).putInt("groups", groups).apply()
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) { photo = bmp; status = "Fotografía de referencia capturada." }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            photo = runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
            status = if (photo != null) "Imagen cargada como referencia." else "No se pudo abrir la imagen."
        }
    }

    Scaffold(containerColor = Canvas, topBar = {
        Row(Modifier.fillMaxWidth().background(Navy).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("◉", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            Column { Text("DIANA", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold); Text("Juegos · partidas · puntuaciones", color = Color(0xFFCAD5E4), fontSize = 12.sp) }
        }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text(page, color = Navy, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Organiza la diversión y lleva las cuentas.", color = Color.Gray, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavTile("Partida", page == "Partida") { page = "Partida" }
                    NavTile("Dianas", page == "Dianas") { page = "Dianas" }
                    NavTile("Historial", page == "Historial") { page = "Historial" }
                }
            }
            if (page == "Dianas") {
                item { CardBlock {
                    Text("Nueva configuración", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    OutlinedTextField(targetName, { targetName = it }, label = { Text("Nombre de la diana") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(zoneCount, { zoneCount = it.filter(Char::isDigit).take(2) }, label = { Text("Número de zonas") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(points, { points = it }, label = { Text("Puntos por zona, separados por comas") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    Button(onClick = {
                        val count = zoneCount.toIntOrNull() ?: 0
                        val values = points.split(",").mapNotNull { it.trim().toIntOrNull() }
                        if (targetName.isNotBlank() && count in 1..30 && values.size == count) {
                            if (targetName !in names) names = names + targetName
                            prefs.edit().putString("configs", JSONArray(names).toString()).apply()
                            status = "Configuración guardada."
                        } else status = "Indica entre 1 y 30 zonas y un valor por cada zona."
                    }, modifier = Modifier.fillMaxWidth()) { Text("Guardar configuración") }
                    Text("Configuraciones guardadas", fontWeight = FontWeight.SemiBold)
                    names.forEach { name -> TextButton(onClick = { targetName = name }) { Text(name) } }
                } }
            } else if (page == "Historial") {
                item { CardBlock {
                    Text("Historial de partidas", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (history.isEmpty()) Text("Todavía no has cerrado ninguna partida.", color = Color.Gray)
                    history.forEach { Text("• " + it, color = Navy) }
                    OutlinedButton(onClick = { history = emptyList() }, modifier = Modifier.fillMaxWidth()) { Text("Vaciar historial") }
                } }
            } else {
                item { CardBlock {
                    Text("Participantes", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    OutlinedTextField(playerInput, { playerInput = it }, label = { Text("Nombre del jugador") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { if (playerInput.isNotBlank()) { activePlayer = playerInput.trim(); playerInput = ""; prefs.edit().putString("player", activePlayer).apply() } }, modifier = Modifier.fillMaxWidth()) { Text("Seleccionar jugador") }
                    Text("Jugador actual: " + activePlayer, color = Blue, fontWeight = FontWeight.SemiBold)
                } }
                item { CardBlock {
                    Text("Diana activa: " + targetName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = mode == "Suma de puntos", onClick = { mode = "Suma de puntos" }, label = { Text("Suma de puntos") })
                        FilterChip(selected = mode == "Agrupación recreativa", onClick = { mode = "Agrupación recreativa" }, label = { Text("Agrupación") })
                    }
                    Text(if (mode == "Suma de puntos") "Introduce los puntos obtenidos en cada ronda." else "Registra manualmente los grupos o conjuntos del juego.", color = Color.Gray, fontSize = 13.sp)

                    if (mode == "Suma de puntos") {
                        Text("PUNTUACIÓN RÁPIDA · TOCA PARA SUMAR", color = Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        points.split(",").mapNotNull { it.trim().toIntOrNull() }.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { score ->
                                    Button(onClick = {
                                        total += score
                                        rounds++
                                        persist()
                                        status = "+$score puntos añadidos automáticamente."
                                    }, modifier = Modifier.weight(1f)) { Text("+$score") }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    OutlinedTextField(entry, { entry = it }, label = { Text(if (mode == "Suma de puntos") "Puntos de la ronda" else "Cantidad de elementos") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        val n = entry.toIntOrNull()
                        if (n != null && n >= 0) {
                            if (mode == "Suma de puntos") { total += n; rounds++ } else if (n > 0) groups++
                            persist(); entry = ""; status = "Resultado añadido."
                        } else status = "Introduce un número válido."
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (mode == "Suma de puntos") "Añadir ronda" else "Registrar grupo") }
                } }
                item { CardBlock {
                    Text("Fotografía de la diana", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Haz una foto o elige una imagen para conservarla como referencia visual. La puntuación se registra manualmente.", color = Color.Gray, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { camera.launch(null) }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(4.dp)); Text("Cámara") }
                        OutlinedButton(onClick = { gallery.launch("image/*") }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.PhotoLibrary, null); Spacer(Modifier.width(4.dp)); Text("Galería") }
                    }
                    photo?.let { Image(bitmap = it.asImageBitmap(), contentDescription = "Foto de referencia", modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) }
                    if (photo != null) TextButton(onClick = { photo = null }) { Text("Quitar fotografía") }
                } }
                item { CardBlock {
                    Text("Marcador", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(if (mode == "Suma de puntos") total.toString() else groups.toString(), color = Blue, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    Text(if (mode == "Suma de puntos") rounds.toString() + " rondas registradas" else "grupos registrados", color = Color.Gray)
                    Text(status, color = Color.Gray, fontSize = 12.sp)
                    Button(onClick = {
                        val result = if (mode == "Suma de puntos") total.toString() + " puntos · " + rounds + " rondas" else groups.toString() + " grupos"
                        history = listOf(activePlayer + " · " + result) + history
                        total = 0; rounds = 0; groups = 0; persist()
                        status = "Partida cerrada y guardada en el historial."
                    }, modifier = Modifier.fillMaxWidth()) { Text("Cerrar partida y guardar") }
                    OutlinedButton(onClick = { total = 0; rounds = 0; groups = 0; persist(); status = "Marcador reiniciado." }, modifier = Modifier.fillMaxWidth()) { Text("Nueva partida / reiniciar") }
                } }
            }
            item { Text("DIANA 1.1 · Datos de sesión guardados localmente", color = Color.Gray, fontSize = 12.sp) }
        }
    }
}

@Composable private fun CardBlock(content: @Composable ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}
@Composable private fun NavTile(label: String, selected: Boolean, click: () -> Unit) {
    FilledTonalButton(onClick = click, colors = ButtonDefaults.filledTonalButtonColors(containerColor = if (selected) Blue else Color.White, contentColor = if (selected) Color.White else Navy)) { Text(label) }
}
