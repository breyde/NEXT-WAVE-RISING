package com.breyde.stems

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun StemMixer(files: List<File>) {
    val tracks = remember(files) { files.filter { it.exists() && it.length() > 44 } }
    val selected = remember(tracks) { mutableStateMapOf<String, Boolean>().apply {
        tracks.forEach { put(it.absolutePath, true) }
    } }
    val players = remember(tracks) { mutableStateMapOf<String, MediaPlayer>() }
    val scope = rememberCoroutineScope()
    var prepared by remember(tracks) { mutableStateOf(false) }
    var loading by remember(tracks) { mutableStateOf(false) }
    var playing by remember(tracks) { mutableStateOf(false) }
    var error by remember(tracks) { mutableStateOf<String?>(null) }
    var soloPath by remember(tracks) { mutableStateOf<String?>(null) }
    var position by remember(tracks) { mutableFloatStateOf(0f) }
    var duration by remember(tracks) { mutableFloatStateOf(0f) }

    fun applyVolumes() {
        players.forEach { (path, player) ->
            val audible = selected[path] == true && (soloPath == null || soloPath == path)
            try { player.setVolume(if (audible) 1f else 0f, if (audible) 1f else 0f) } catch (_: Exception) {}
        }
    }

    fun releasePlayers() {
        players.values.toList().forEach { player ->
            try { if (player.isPlaying) player.stop() } catch (_: Exception) {}
            try { player.reset(); player.release() } catch (_: Exception) {}
        }
        players.clear()
    }

    DisposableEffect(tracks) {
        onDispose { releasePlayers() }
    }

    LaunchedEffect(playing, prepared) {
        while (playing && prepared && isActive) {
            val first = players.values.firstOrNull()
            if (first != null) {
                try {
                    position = first.currentPosition.toFloat()
                    if (!first.isPlaying && position >= duration - 300f) {
                        playing = false
                        position = duration
                    }
                } catch (_: Exception) {}
            }
            delay(250)
        }
    }

    fun startPlayback() {
        if (tracks.isEmpty()) return
        if (!prepared && !loading) {
            loading = true
            error = null
            scope.launch {
                try {
                    val ready = withContext(Dispatchers.IO) {
                        tracks.map { file ->
                            val player = MediaPlayer()
                            player.setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                            )
                            player.setDataSource(file.absolutePath)
                            player.prepare()
                            file.absolutePath to player
                        }
                    }
                    ready.forEach { (path, player) -> players[path] = player }
                    duration = (players.values.maxOfOrNull { it.duration } ?: 0).toFloat()
                    prepared = true
                    applyVolumes()
                    players.values.forEach { it.start() }
                    playing = true
                } catch (e: Exception) {
                    releasePlayers()
                    error = "No se pudo preparar la escucha: ${e.message ?: "formato WAV no compatible"}"
                } finally {
                    loading = false
                }
            }
        } else if (prepared) {
            if (playing) {
                players.values.forEach { try { it.pause() } catch (_: Exception) {} }
                playing = false
            } else {
                applyVolumes()
                players.values.forEach { player ->
                    try {
                        if (player.currentPosition >= player.duration - 100) player.seekTo(0)
                        player.start()
                    } catch (_: Exception) {}
                }
                playing = true
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().background(Color(0xFF101722), RoundedCornerShape(15.dp)).padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("MEZCLADOR · ESCUCHA", color = Color(0xFFFFA33B), fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${tracks.size} pistas", color = Color(0xFFB7C0D0), style = MaterialTheme.typography.labelSmall)
        }
        Text("Marca las pistas que quieres escuchar juntas. Usa SOLO para aislar una.", color = Color(0xFFB7C0D0), style = MaterialTheme.typography.bodySmall)
        tracks.forEach { file ->
            val path = file.absolutePath
            val isOriginal = file.nameWithoutExtension == "original"
            val label = if (isOriginal) "Original · Guía" else (StemNames[file.nameWithoutExtension] ?: file.nameWithoutExtension)
            Row(
                Modifier.fillMaxWidth().background(Color(0xFF202633), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = selected[path] == true,
                    onCheckedChange = { checked ->
                        selected[path] = checked
                        if (!checked && soloPath == path) soloPath = null
                        applyVolumes()
                    },
                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFFFFA33B), checkmarkColor = Color(0xFF0B0D12))
                )
                Column(Modifier.weight(1f)) {
                    Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Text(if (isOriginal) "Mezcla completa de referencia" else "Pista independiente", color = Color(0xFF9BA7BA), style = MaterialTheme.typography.labelSmall)
                }
                TextButton(
                    onClick = {
                        selected[path] = true
                        soloPath = if (soloPath == path) null else path
                        applyVolumes()
                    }
                ) { Text(if (soloPath == path) "VOLVER" else "SOLO", color = Color(0xFFFFA33B), fontWeight = FontWeight.Bold) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                tracks.forEach { selected[it.absolutePath] = true }
                soloPath = null
                applyVolumes()
            }) { Text("Todas", color = Color(0xFFFFA33B)) }
            TextButton(onClick = {
                tracks.forEach { selected[it.absolutePath] = false }
                soloPath = null
                applyVolumes()
            }) { Text("Silenciar", color = Color(0xFFFFA33B)) }
        }
        Slider(
            value = position.coerceIn(0f, duration.coerceAtLeast(1f)),
            onValueChange = { position = it },
            onValueChangeFinished = {
                if (prepared) players.values.forEach { try { it.seekTo(position.toInt()) } catch (_: Exception) {} }
            },
            valueRange = 0f..duration.coerceAtLeast(1f),
            enabled = prepared
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(timeLabel(position.toLong()), color = Color(0xFFB7C0D0), style = MaterialTheme.typography.labelSmall)
            Text(timeLabel(duration.toLong()), color = Color(0xFFB7C0D0), style = MaterialTheme.typography.labelSmall)
        }
        Button(
            onClick = { startPlayback() },
            enabled = !loading && tracks.isNotEmpty() && selected.values.any { it },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(when {
                loading -> "Preparando audio…"
                playing -> "Pausar"
                prepared -> "Continuar"
                else -> "▶  Escuchar selección"
            }, fontWeight = FontWeight.Bold)
        }
        if (error != null) Text(error!!, color = Color(0xFFFF8B80), style = MaterialTheme.typography.bodySmall)
    }
}

private fun timeLabel(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
