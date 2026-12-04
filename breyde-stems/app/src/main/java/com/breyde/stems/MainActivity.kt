package com.breyde.stems

import android.content.Intent
import android.net.Uri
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
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : ComponentActivity() {
    private var selectedWav by mutableStateOf<String?>(null)
    private var status by mutableStateOf("Selecciona un WAV para separar sus instrumentos")
    private var busy by mutableStateOf(false)
    private var progress by mutableFloatStateOf(0f)
    private var outputs by mutableStateOf<List<File>>(emptyList())
    private var engineInfo by mutableStateOf("Motor sin cargar")
    private var selectedFile by mutableStateOf<Uri?>(null)

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedFile = uri
            selectedWav = queryName(uri)
            outputs = emptyList()
            status = "Archivo WAV seleccionado"
        }
    }

    private val zipCreator = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                busy = true
                status = "Creando ZIP con las pistas…"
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
                    status = "Exportación terminada"
                } catch (e: Exception) {
                    status = "Error al exportar: ${e.message ?: "desconocido"}"
                } finally { busy = false }
            }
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
                    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("BREYDE STEMS", style = MaterialTheme.typography.headlineMedium, color = Color(0xFFFF9D32))
                        Text("Separación local Demucs · 6 pistas WAV", color = Color.LightGray)
                        Button(onClick = { picker.launch(arrayOf("audio/wav", "audio/x-wav", "audio/vnd.wave", "application/octet-stream")) }) {
                            Text("Seleccionar archivo WAV")
                        }
                        Text(selectedWav ?: "Ningún archivo seleccionado", color = Color.White)
                        Button(
                            onClick = { separateAudio() },
                            enabled = !busy && selectedFile != null,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Separar instrumentos y voz") }
                        if (busy) LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Text(status, color = Color(0xFFE0E0E0))
                        Text(engineInfo, color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider(color = Color.DarkGray)
                        Text("Pistas generadas", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(outputs) { file ->
                                Text("♫  ${file.name}", color = Color(0xFFFFC078),
                                    modifier = Modifier.fillMaxWidth().background(Color(0xFF202329)).padding(12.dp))
                            }
                        }
                        Button(
                            onClick = { zipCreator.launch("BREYDE-STEMS.zip") },
                            enabled = !busy && outputs.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Exportar las 6 pistas en ZIP") }
                    }
                }
            }
        }
    }

    private fun queryName(uri: Uri): String {
        return contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "audio.wav"
    }

    private fun separateAudio() {
        val uri = selectedFile ?: return
        busy = true
        progress = 0f
        outputs = emptyList()
        status = "Preparando audio…"
        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val source = File(cacheDir, "source_input.wav")
                    contentResolver.openInputStream(uri)?.use { input ->
                        source.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("No se pudo leer el WAV")

                    val raw = File(cacheDir, "decoded_audio.f32")
                    val wavInfo = WavPcm.decodeToFloat32(source, raw)
                    val model = File(filesDir, "5c90dfd2.safetensors")
                    if (!model.exists() || model.length() < 50_000_000L) {
                        assets.open("5c90dfd2.safetensors").use { input ->
                            model.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                    NativeEngine.loadModel(model.absolutePath)
                    val prepared = File(cacheDir, "prepared_audio.f32")
                    NativeEngine.prepareInput(raw.absolutePath, wavInfo.sampleRate, wavInfo.channels, prepared.absolutePath) { fraction, _ ->
                        runOnUiThread { progress = fraction * 0.15f; status = "Adaptando audio al modelo…" }
                        true
                    }
                    val outDir = File(filesDir, "stems_${System.currentTimeMillis()}").apply { mkdirs() }
                    NativeEngine.separate(
                        prepared.absolutePath, outDir.absolutePath,
                        threads = 1, computeThreads = 0, gpu = true
                    ) { fraction, stage ->
                        runOnUiThread {
                            progress = 0.15f + fraction * 0.85f
                            status = "Separando: $stage (${(fraction * 100).toInt()}%)"
                        }
                        true
                    }
                    val stems = NativeEngine.SOURCES.map { File(outDir, "$it.wav") }.filter { it.exists() && it.length() > 44 }
                    check(stems.size == 6) { "El motor no generó las seis pistas esperadas" }
                    stems
                }
                outputs = result
                progress = 1f
                status = "Separación completada: 6 pistas WAV listas para exportar"
                engineInfo = withContext(Dispatchers.IO) { NativeEngine.computeInfo(gpu = true) }
            } catch (e: Exception) {
                status = "No se pudo separar: ${e.message ?: e.javaClass.simpleName}"
            } finally { busy = false }
        }
    }
}

private object WavPcm {
    data class Info(val sampleRate: Int, val channels: Int)

    fun decodeToFloat32(input: File, output: File): Info {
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
            raf.seek(dataOffset)
            BufferedOutputStream(FileOutputStream(output), 1 shl 16).use { out ->
                val frame = ByteArray(blockAlign)
                val floatBytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
                repeat(frames.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) {
                    raf.readFully(frame)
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
