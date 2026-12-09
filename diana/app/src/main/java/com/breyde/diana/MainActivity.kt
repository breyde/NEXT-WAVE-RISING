package com.breyde.diana

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    var page by remember { mutableStateOf("Inicio") }
    var mode by remember { mutableStateOf("Suma de puntos") }
    var targetName by remember { mutableStateOf("Diana clásica") }
    var zoneCount by remember { mutableStateOf("10") }
    var points by remember { mutableStateOf("10,9,8,7,6,5,4,3,2,1") }
    var entry by remember { mutableStateOf("") }
    var total by remember { mutableIntStateOf(0) }
    var groups by remember { mutableIntStateOf(0) }
    var names by remember { mutableStateOf(listOf("Diana clásica")) }
    Scaffold(containerColor = Canvas, topBar = {
        Row(Modifier.fillMaxWidth().background(Navy).padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("◉", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            Column { Text("DIANA", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold); Text("Puntuación de juegos", color = Color(0xFFCAD5E4), fontSize = 12.sp) }
        }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text(page, color = Navy, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Sencilla, clara y lista para tu partida.", color = Color.Gray, fontSize = 14.sp)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NavTile("Partida", page == "Inicio") { page = "Inicio" }
                    NavTile("Configurar", page == "Dianas") { page = "Dianas" }
                }
            }
            if (page == "Dianas") {
                item { CardBlock {
                    Text("Mis configuraciones", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    OutlinedTextField(targetName, { targetName = it }, label = { Text("Nombre de la configuración") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(zoneCount, { zoneCount = it.filter(Char::isDigit).take(2) }, label = { Text("Número de zonas") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(points, { points = it }, label = { Text("Valores por zona (separados por comas)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    Button(onClick = { if (targetName.isNotBlank() && targetName !in names) names = names + targetName }, modifier = Modifier.fillMaxWidth()) { Text("Guardar configuración") }
                    names.forEach { Text("• $it", color = Navy) }
                } }
            } else {
                item { CardBlock {
                    Text("Configuración activa", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(targetName, color = Blue, fontWeight = FontWeight.SemiBold)
                    Text("Modalidad", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = mode == "Suma de puntos", onClick = { mode = "Suma de puntos" }, label = { Text("Suma") })
                        FilterChip(selected = mode == "Agrupación recreativa", onClick = { mode = "Agrupación recreativa" }, label = { Text("Agrupación") })
                    }
                    Text(if (mode == "Suma de puntos") "Introduce los valores obtenidos en la actividad. DIANA calcula el total." else "Registra grupos de elementos o fichas del juego. Esta modalidad organiza grupos manuales; no analiza impactos ni precisión de disparo.", color = Color.Gray, fontSize = 13.sp)
                    OutlinedTextField(entry, { entry = it }, label = { Text(if (mode == "Suma de puntos") "Puntos obtenidos" else "Elementos de este grupo") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Button(onClick = { val n = entry.toIntOrNull(); if (mode == "Suma de puntos" && n != null) total += n else if (mode != "Suma de puntos" && n != null && n > 0) groups++; entry = "" }, modifier = Modifier.fillMaxWidth()) { Text(if (mode == "Suma de puntos") "Añadir puntuación" else "Añadir grupo") }
                } }
                item { CardBlock {
                    Text("Resultado de la sesión", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    if (mode == "Suma de puntos") { Text("$total", color = Blue, fontSize = 38.sp, fontWeight = FontWeight.Bold); Text("Puntos acumulados", color = Color.Gray) }
                    else { Text("$groups", color = Blue, fontSize = 38.sp, fontWeight = FontWeight.Bold); Text("Grupos registrados", color = Color.Gray) }
                    OutlinedButton(onClick = { total = 0; groups = 0 }, modifier = Modifier.fillMaxWidth()) { Text("Nueva sesión / borrar resultado") }
                } }
                item { Text("La fotografía puede conservarse como referencia visual en una futura versión. El cálculo de esta primera base es manual.", color = Color.Gray, fontSize = 12.sp) }
            }
            item { Spacer(Modifier.height(20.dp)); Text("DIANA 1.0 · Funciona sin conexión", color = Color.Gray, fontSize = 12.sp) }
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
