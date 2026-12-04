package com.breyde.stems

import android.net.Uri
import android.os.Bundle
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private val Ink = Color(0xFF0B0D12)
private val Panel = Color(0xFF171B24)
private val Panel2 = Color(0xFF202633)
private val Amber = Color(0xFFFFA33B)
private val Soft = Color(0xFFB7C0D0)
internal val StemNames = mapOf(
    "drums" to "Batería", "bass" to "Bajo", "other" to "Otros",
    "vocals" to "Voz", "guitar" to "Guitarra", "piano" to "Piano"
)
private val StemIcons = mapOf(
    "drums" to "🥁", "bass" to "🎸", "other" to "🎼",
    "vocals" to "🎙️", "guitar" to "🎸", "piano" to "🎹"
)

class MainActivity : ComponentActivity() {
    private var selectedWav by mutableStateOf<String?>(null)
    private var selectedFile by mutableStateOf<Uri?>(null)
    private var status by mutableStateOf("Elige un archivo WAV para empezar")
    private var busy by mutableStateOf(false)
    private var progress by mutableFloatStateOf(0f)
    private var loadProgress by mutableIntStateOf(0)
    private var stage by mutableStateOf("")
    private var outputs by mutableStateOf<List<File>>(emptyList())
    private var engineInfo by mutableStateOf("El procesamiento se realiza en este dispositivo")
    private var selectedSources by mutableStateOf(NativeEngine.SOURCES.toSet())
    private var autoMode by mutableStateOf(true)
    private var showCancelConfirm by mutableStateOf(false)

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            selectedFile = uri
            selectedWav = queryName(uri)
            outputs = emptyList()
            status = "Archivo preparado. Elige las pistas y pulsa Separar."
            progress = 0f
        }
    }

    private val zipCreator = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                busy = true
                status = "Preparando el paquete ZIP…"
                try {
                    withContext(Dispatchers.IO) {
                        contentResolver.openOutputStream(uri)?.use { stream ->
                            ZipOutputStream(BufferedOutputStream(stream)).use { zip ->
                                outputs.forEach { file ->
                                    zip.putNextEntry(ZipEntry(file.name))
                                    FileInputStream(file).use { it.copyTo(zip) }
                                    zip.closeEntry()
                                }
                            }
                        } ?: error("No se pudo crear el archivo ZIP")
                    }
                    status = "Exportación terminada correctamente"
                } catch (e: Exception) {
                    status = "Error al exportar: ${e.message ?: "desconocido"}"
                } finally { busy = false }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val state = getSharedPreferences(StemProcessingService.PREFS, MODE_PRIVATE)
            while (isActive) {
                busy = state.getBoolean("busy", false)
                progress = state.getInt("progress", 0) / 100f
                loadProgress = state.getInt("load_progress", 0)
                if (busy) {
                    selectedWav = state.getString("song", selectedWav)
                    val savedUri = state.getString("uri", null)
                    if (savedUri != null && selectedFile == null) selectedFile = Uri.parse(savedUri)
                }
                stage = state.getString("stage", "") ?: ""
                status = state.getString("status", status) ?: status
                val paths = state.getString("outputs", "") ?: ""
                val saved = paths.split(10.toChar()).filter { it.isNotBlank() }.map { File(it) }.filter { it.exists() }
                if (saved.isNotEmpty()) outputs = saved
                delay(500)
            }
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Amber, onPrimary = Color(0xFF241303),
                background = Ink, surface = Panel, onSurface = Color.White,
                surfaceVariant = Panel2, onSurfaceVariant = Soft
            )) {
                Surface(Modifier.fillMaxSize(), color = Ink) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(48.dp).background(Amber, RoundedCornerShape(15.dp)),
                                contentAlignment = Alignment.Center
                            ) { Text("B", color = Ink, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineMedium) }
                            Column(Modifier.weight(1f)) {
                                Text("BREYDE STEMS", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                Text("SEPARADOR DE AUDIO · 0.4.0", style = MaterialTheme.typography.labelSmall, color = Soft)
                            }
                            Surface(color = Color(0xFF183B31), shape = RoundedCornerShape(30.dp)) {
                                Text("LOCAL", Modifier.padding(horizontal = 11.dp, vertical = 6.dp), color = Color(0xFF82E0B2), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Separa tu música", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Extrae voz e instrumentos directamente en tu TCL. El audio no se sube a internet.", color = Soft, style = MaterialTheme.typography.bodyMedium)
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("01", color = Amber, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(10.dp))
                                    Text("ARCHIVO DE AUDIO", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                }
                                Surface(color = Panel2, shape = RoundedCornerShape(14.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("♫", color = Amber, style = MaterialTheme.typography.headlineMedium)
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(selectedWav ?: "Ningún archivo seleccionado", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                            Text(if (selectedFile == null) "Formato WAV · PCM o Float" else "Listo para procesar", color = Soft, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { picker.launch(arrayOf("audio/wav", "audio/x-wav", "audio/vnd.wave", "application/octet-stream")) },
                                    enabled = !busy, modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp)
                                ) { Text(if (selectedFile == null) "Seleccionar archivo WAV" else "Cambiar archivo") }
                                OutlinedButton(onClick = { requestBatteryExemption() }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Permitir trabajo sin optimización de batería")
                                }
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("02", color = Amber, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(10.dp))
                                    Text("ELIGE QUÉ SEPARAR", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { selectedSources = NativeEngine.SOURCES.toSet() }, enabled = !busy) {
                                        Text("Todas", color = Amber)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("AUTO · Detectar pistas presentes", color = Color.White, fontWeight = FontWeight.SemiBold)
                                        Text("Analiza la mezcla y conserva solo las fuentes detectadas por el modelo", color = Soft, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Switch(checked = autoMode, onCheckedChange = { autoMode = it }, enabled = !busy)
                                }
                                if (!autoMode) {
                                Text("Modo manual · selecciona las fuentes que quieres separar.", color = Soft, style = MaterialTheme.typography.bodySmall)
                                NativeEngine.SOURCES.chunked(2).forEach { pair ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                        pair.forEach { source ->
                                            val checked = source in selectedSources
                                            Surface(
                                                modifier = Modifier.weight(1f),
                                                onClick = { if (!busy) selectedSources = if (checked) selectedSources - source else selectedSources + source },
                                                color = if (checked) Color(0xFF3A2A19) else Panel2,
                                                shape = RoundedCornerShape(12.dp),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, if (checked) Amber.copy(alpha = 0.7f) else Color.Transparent)
                                            ) {
                                                Row(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Checkbox(checked, onCheckedChange = { value ->
                                                        selectedSources = if (value) selectedSources + source else selectedSources - source
                                                    }, enabled = !busy, colors = CheckboxDefaults.colors(checkedColor = Amber, checkmarkColor = Ink))
                                                    Spacer(Modifier.width(3.dp))
                                                    Column {
                                                        Text(StemIcons[source] ?: "♫", style = MaterialTheme.typography.titleMedium)
                                                        Text(StemNames[source] ?: source, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                                }
                                Button(
                                    onClick = { separateAudio() },
                                    enabled = !busy && selectedFile != null && selectedSources.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(if (busy) "Procesando audio…" else if (autoMode) "Analizar y separar automáticamente" else "Separar pistas", fontWeight = FontWeight.Bold)
                                }
                                if (busy) {
                                    LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = Amber, trackColor = Panel2)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(stage.ifBlank { "Preparando motor…" }, Modifier.weight(1f), color = Soft, style = MaterialTheme.typography.bodySmall)
                                        Text("${(progress * 100).toInt()}%", color = Amber, fontWeight = FontWeight.Bold)
                                    }
                                    if (stage.contains("Cargando WAV", ignoreCase = true)) {
                                        Text("Carga del archivo: $loadProgress%", color = Amber, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        LinearProgressIndicator(progress = { loadProgress / 100f }, modifier = Modifier.fillMaxWidth(), color = Amber, trackColor = Panel2)
                                    }
                                    OutlinedButton(onClick = { showCancelConfirm = true }, modifier = Modifier.fillMaxWidth()) { Text("Cancelar proceso") }
                                    if (showCancelConfirm) AlertDialog(
                                        onDismissRequest = { showCancelConfirm = false },
                                        title = { Text("¿Cancelar separación?") },
                                        text = { Text("El proceso se detendrá y no se conservarán las pistas incompletas.") },
                                        confirmButton = { TextButton(onClick = {
                                            showCancelConfirm = false
                                            startService(Intent(this@MainActivity, StemProcessingService::class.java).setAction(StemProcessingService.ACTION_CANCEL))
                                        }) { Text("Sí, cancelar") } },
                                        dismissButton = { TextButton(onClick = { showCancelConfirm = false }) { Text("Seguir procesando") } }
                                    )
                                }
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("03", color = Amber, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(10.dp))
                                    Text("RESULTADOS", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                    Spacer(Modifier.weight(1f))
                                    Text("${outputs.count { it.nameWithoutExtension != "original" }} stems + guía", color = Soft, style = MaterialTheme.typography.labelSmall)
                                }
                                if (outputs.isEmpty()) {
                                    Text("Cuando termine la separación, tus pistas aparecerán aquí.", color = Soft, style = MaterialTheme.typography.bodySmall)
                                } else {
                                    outputs.forEach { file ->
                                        Row(
                                            Modifier.fillMaxWidth().background(Panel2, RoundedCornerShape(11.dp)).padding(11.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("♫", color = Amber, style = MaterialTheme.typography.titleLarge)
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(if (file.nameWithoutExtension == "original") "Original · Guía" else (StemNames[file.nameWithoutExtension] ?: file.nameWithoutExtension), color = Color.White, fontWeight = FontWeight.SemiBold)
                                                Text("${formatBytes(file.length())} · WAV", color = Soft, style = MaterialTheme.typography.labelSmall)
                                            }
                                            Text("✓", color = Color(0xFF82E0B2), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    StemMixer(outputs)
                                    Button(
                                        onClick = { zipCreator.launch("BREYDE-STEMS-${System.currentTimeMillis()}.zip") },
                                        enabled = !busy, modifier = Modifier.fillMaxWidth().height(50.dp),
                                        shape = RoundedCornerShape(14.dp)
                                    ) { Text("Exportar pistas en ZIP", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121923)), shape = RoundedCornerShape(15.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("ESTADO", color = Amber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(status, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                Text(engineInfo, color = Soft, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text("Motor Demucs HTDemucs 6-stems · Procesamiento local", Modifier.fillMaxWidth(), color = Color(0xFF687386), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    private fun formatBytes(bytes: Long): String =
        if (bytes >= 1024L * 1024L) String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        else String.format("%.0f KB", bytes / 1024.0)

    private fun queryName(uri: Uri): String {
        return contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "audio.wav"
    }

    private fun separateAudio() {
        val uri = selectedFile ?: return
        val sources = if (autoMode) NativeEngine.SOURCES.toSet() else selectedSources.toSet()
        if (sources.isEmpty()) { status = "Selecciona al menos una pista"; return }
        outputs = emptyList(); progress = 0f; stage = "Iniciando…"
        status = "Preparando separación en segundo plano"
        val intent = Intent(this, StemProcessingService::class.java)
            .setAction(StemProcessingService.ACTION_START)
            .putExtra(StemProcessingService.EXTRA_URI, uri)
            .putStringArrayListExtra(StemProcessingService.EXTRA_SOURCES, ArrayList(sources))
            .putExtra(StemProcessingService.EXTRA_AUTO, autoMode)
            .putExtra(StemProcessingService.EXTRA_NAME, selectedWav ?: "audio.wav")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
    }

    private fun requestBatteryExemption() {
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:$packageName"))) }
                catch (_: Exception) { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            } else status = "BREYDE STEMS ya está excluida de la optimización de batería"
        }
    }
}

internal object WavPcm {
    data class Info(val sampleRate: Int, val channels: Int)

    fun decodeToFloat32(input: File, output: File, onProgress: (Float) -> Unit = {}): Info {
        RandomAccessFile(input, "r").use { raf ->
            require(readFourCC(raf) == "RIFF") { "El archivo no es WAV/RIFF" }
            raf.readIntLE()
            require(readFourCC(raf) == "WAVE") { "Formato WAV no válido" }
            var format = 0
            var channels = 0
            var sampleRate = 0
            var bits = 0
            var blockAlign = 0
            var dataOffset = -1L
            var dataSize = 0L
            while (raf.filePointer + 8 <= raf.length()) {
                val id = readFourCC(raf)
                val size = raf.readUIntLE()
                val start = raf.filePointer
                when (id) {
                    "fmt " -> {
                        format = raf.readUnsignedShortLE()
                        channels = raf.readUnsignedShortLE()
                        sampleRate = raf.readIntLE()
                        raf.readIntLE()
                        blockAlign = raf.readUnsignedShortLE()
                        bits = raf.readUnsignedShortLE()
                        if (size >= 18) {
                            val consumed = raf.filePointer - start
                            if (size > consumed) raf.seek(start + size)
                        }
                    }
                    "data" -> { dataOffset = start; dataSize = size }
                }
                if (dataOffset >= 0 && format != 0) break
                raf.seek(start + size + (size and 1L))
            }
            require(format == 1 || format == 3) { "Solo se admite WAV PCM o IEEE float" }
            require(channels in 1..8 && sampleRate in 8000..192000) { "Canales o frecuencia WAV no compatibles" }
            require(bits in listOf(8, 16, 24, 32) && (format != 3 || bits == 32)) { "Profundidad WAV no compatible" }
            require(dataOffset >= 0 && blockAlign > 0) { "El WAV no contiene audio" }
            val bytesPerSample = bits / 8
            require(blockAlign >= channels * bytesPerSample) { "Cabecera WAV dañada" }
            val frames = dataSize / blockAlign
            require(frames <= Int.MAX_VALUE.toLong()) { "El WAV es demasiado largo para procesarlo en esta versión" }
            raf.seek(dataOffset)
            BufferedOutputStream(FileOutputStream(output), 1 shl 16).use { out ->
                val frame = ByteArray(blockAlign)
                val floatBytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
                var frameIndex = 0
                repeat(frames.toInt()) {
                    raf.readFully(frame)
                    frameIndex++
                    if (frameIndex % 16384 == 0) onProgress(frameIndex.toFloat() / frames.toFloat())
                    for (ch in 0 until channels) {
                        val p = ch * bytesPerSample
                        val value = when {
                            format == 3 -> ByteBuffer.wrap(frame, p, 4).order(ByteOrder.LITTLE_ENDIAN).float
                            bits == 8 -> ((frame[p].toInt() and 0xff) - 128) / 128f
                            bits == 16 -> (((frame[p].toInt() and 0xff) or (frame[p + 1].toInt() shl 8)).toShort()).toFloat() / 32768f
                            bits == 24 -> {
                                var v = (frame[p].toInt() and 0xff) or ((frame[p + 1].toInt() and 0xff) shl 8) or ((frame[p + 2].toInt() and 0xff) shl 16)
                                if ((v and 0x800000) != 0) v = v or -0x1000000
                                v.toFloat() / 8388608f
                            }
                            else -> ByteBuffer.wrap(frame, p, 4).order(ByteOrder.LITTLE_ENDIAN).int.toFloat() / 2147483648f
                        }
                        floatBytes.clear()
                        floatBytes.putFloat(if (value.isFinite()) value else 0f)
                        out.write(floatBytes.array())
                    }
                }
            }
            onProgress(1f)
            return Info(sampleRate, channels)
        }
    }

    private fun readFourCC(raf: RandomAccessFile): String {
        val b = ByteArray(4); raf.readFully(b); return String(b, Charsets.US_ASCII)
    }
    private fun RandomAccessFile.readIntLE(): Int =
        readUnsignedByte() or (readUnsignedByte() shl 8) or (readUnsignedByte() shl 16) or (readUnsignedByte() shl 24)
    private fun RandomAccessFile.readUIntLE(): Long = readIntLE().toLong() and 0xffffffffL
    private fun RandomAccessFile.readUnsignedShortLE(): Int = readUnsignedByte() or (readUnsignedByte() shl 8)
}
