package com.breyde.stems

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    private var selectedWav by mutableStateOf<String?>(null)
    private var status by mutableStateOf("Selecciona un archivo WAV para empezar")
    private var busy by mutableStateOf(false)
    private var outputs by mutableStateOf<List<String>>(emptyList())

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            selectedWav = uri.toString()
            status = "WAV seleccionado. Motor Demucs listo para inicializar."
            outputs = emptyList()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFFF9D32),
                background = Color(0xFF101114),
                surface = Color(0xFF1B1D22)
            )) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF101114)) {
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("BREYDE STEMS", style = MaterialTheme.typography.headlineMedium, color = Color(0xFFFF9D32))
                        Text("Separación local con Demucs v4 · 6 pistas", color = Color.LightGray)
                        Button(onClick = { picker.launch(arrayOf("audio/wav", "audio/x-wav", "application/octet-stream")) }) {
                            Text("Abrir WAV")
                        }
                        Text(selectedWav?.substringAfterLast('/') ?: "Ningún archivo seleccionado", color = Color.White)
                        Button(
                            onClick = { initializeEngine() },
                            enabled = !busy && selectedWav != null,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Preparar motor de separación") }
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(status, color = Color(0xFFDDDDDD))
                        Divider(color = Color.DarkGray)
                        Text("Pistas", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(outputs) { name ->
                                Text(name, color = Color(0xFFFFC078), modifier = Modifier
                                    .fillMaxWidth().background(Color(0xFF202329)).padding(12.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun initializeEngine() {
        busy = true
        status = "Copiando modelo Demucs v4.1.0…"
        lifecycleScope.launch {
            try {
                val model = withContext(Dispatchers.IO) {
                    val target = File(filesDir, "5c90dfd2.safetensors")
                    if (!target.exists() || target.length() < 50_000_000L) {
                        assets.open("5c90dfd2.safetensors").use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                    target
                }
                status = "Cargando modelo en memoria…"
                withContext(Dispatchers.IO) { NativeEngine.loadModel(model.absolutePath) }
                status = "Motor Demucs cargado. Próximo paso: decodificar el WAV y ejecutar la separación."
            } catch (e: Exception) {
                status = "No se pudo cargar el motor: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }
}
