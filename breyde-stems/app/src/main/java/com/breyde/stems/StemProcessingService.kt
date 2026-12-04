package com.breyde.stems

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile

class StemProcessingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private var running = false
    private var wakeLock: PowerManager.WakeLock? = null
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            prefs.edit().putBoolean("cancel", true).putString("status", "Cancelando…").apply()
            NativeEngine.cancel()
            return START_NOT_STICKY
        }
        if ((intent?.action == ACTION_START || intent == null) && !running) {
            val restored = intent == null
            val uri = if (restored) Uri.parse(prefs.getString("uri", "") ?: "") else intent?.getParcelableExtra<Uri>(EXTRA_URI)
            if (uri == null || uri.toString().isBlank()) return START_NOT_STICKY
            val sources = if (restored) prefs.getString("sources", "").orEmpty().split(",").filter { it.isNotBlank() }.toSet()
                          else intent?.getStringArrayListExtra(EXTRA_SOURCES)?.toSet().orEmpty()
            val autoMode = if (restored) prefs.getBoolean("auto_mode", false) else intent?.getBooleanExtra(EXTRA_AUTO, false) ?: false
            if (sources.isEmpty()) return START_NOT_STICKY
            if (!restored) prefs.edit().putString("uri", uri.toString()).putString("sources", sources.joinToString(",")).putBoolean("auto_mode", autoMode).apply()
            running = true
            prefs.edit().putBoolean("busy", true).putBoolean("cancel", false).putInt("progress", 0).putInt("load_progress", 0)
                .putString("song", if (restored) prefs.getString("song", "WAV") ?: "WAV" else intent?.getStringExtra(EXTRA_NAME) ?: "WAV")
                .putString("stage", "Iniciando…").putString("status", "Procesando en segundo plano")
                .putString("outputs", "").apply()
            startForegroundNow()
            scope.launch { runJob(uri, sources, autoMode) }
        }
        return START_STICKY
    }

    private fun startForegroundNow() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, "BREYDE STEMS", NotificationManager.IMPORTANCE_LOW))
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BREYDE:STEMS").apply {
            setReferenceCounted(false)
            acquire(6 * 60 * 60 * 1000L)
        }
        val n = notification("Preparando…", 0)
        if (Build.VERSION.SDK_INT >= 29) {
            val type = if (Build.VERSION.SDK_INT >= 35) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING else ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            startForeground(ID, n, type)
        } else startForeground(ID, n)
    }

    private fun notification(stage: String, p: Int) = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(android.R.drawable.stat_sys_headset)
        .setContentTitle("BREYDE STEMS · " + (prefs.getString("song", "Audio") ?: "Audio"))
        .setContentText(stage + " · " + p + "%").setProgress(100, p.coerceIn(0,100), false)
        .setOngoing(true).setOnlyAlertOnce(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)).build()

    private fun progress(stage: String, f: Float) {
        val p = (f.coerceIn(0f,1f) * 100).toInt()
        prefs.edit().putString("stage", stage).putInt("progress", p).apply()
        getSystemService(NotificationManager::class.java).notify(ID, notification(stage, p))
    }

    private suspend fun runJob(uri: Uri, sources: Set<String>, autoMode: Boolean) {
        try {
            val source = File(cacheDir, "source_input.wav")
            val total = contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(source).use { output ->
                    val b = ByteArray(256 * 1024); var count = 0L
                    while (true) {
                        checkCancel()
                        val n = input.read(b); if (n < 0) break
                        output.write(b, 0, n); count += n
                        if (total > 0) {
                            val loadPct = (count.toFloat() / total * 100f).toInt().coerceIn(0, 100)
                            prefs.edit().putInt("load_progress", loadPct).apply()
                            progress("Cargando WAV", count.toFloat() / total * .10f)
                        }
                    }
                }
            } ?: error("No se pudo leer el WAV")
            progress("WAV cargado · convirtiendo", .10f)
            val raw = File(cacheDir, "decoded_audio.f32")
            val info = WavPcm.decodeToFloat32(source, raw) { f -> progress("Convirtiendo WAV", .10f + f * .12f) }
            checkCancel()
            val model = File(filesDir, "5c90dfd2.safetensors")
            if (!model.exists() || model.length() < 50_000_000L) {
                assets.open("5c90dfd2.safetensors").use { input -> FileOutputStream(model).use { input.copyTo(it) } }
            }
            progress("Cargando modelo Demucs", .24f)
            NativeEngine.loadModel(model.absolutePath)
            val prepared = File(cacheDir, "prepared_audio.f32")
            NativeEngine.prepareInput(raw.absolutePath, info.sampleRate, info.channels, prepared.absolutePath) { f, _ ->
                progress("Preparando audio", .24f + f * .16f); !cancelled()
            }
            checkCancel()
            val dir = File(filesDir, "stems_" + System.currentTimeMillis()).apply { mkdirs() }
            NativeEngine.separate(prepared.absolutePath, dir.absolutePath, selected=sources, threads=1, computeThreads=0, gpu=true) { f, label ->
                progress(label, .40f + f * .60f); !cancelled()
            }
            checkCancel()
            val generated = NativeEngine.SOURCES.filter { it in sources }.map { File(dir, "$it.wav") }.filter { it.exists() && it.length() > 44 }
            check(generated.isNotEmpty()) { "El motor no ha generado pistas" }
            val stems = if (autoMode) {
                val levels = generated.associateWith { estimateWavRms(it) }
                val strongest = levels.values.maxOrNull() ?: 0.0
                val threshold = maxOf(0.0005, strongest * 0.015)
                generated.filter { (levels[it] ?: 0.0) >= threshold }.ifEmpty {
                    listOf(levels.maxByOrNull { it.value }!!.key)
                }
            } else {
                check(generated.size == sources.size) { "Faltan pistas generadas" }
                generated
            }
            val guide = File(dir, "original.wav")
            source.copyTo(guide, overwrite = true)
            val resultFiles = listOf(guide) + stems
            prefs.edit().putString("outputs", resultFiles.joinToString("\n") { it.absolutePath })
                .putBoolean("busy", false).putInt("progress", 100).putString("stage", "Completado")
                .putString("status", if (autoMode) "Análisis terminado · ${stems.size} fuentes detectadas" else "Separación completada").apply()
            getSystemService(NotificationManager::class.java).notify(ID, notification("Separación completada", 100))
        } catch (e: Exception) {
            prefs.edit().putBoolean("busy", false).putString("status", if (cancelled()) "Proceso cancelado" else "Error: " + (e.message ?: "desconocido"))
                .putString("stage", "Finalizado").apply()
            getSystemService(NotificationManager::class.java).cancel(ID)
        } finally {
            running = false
            try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) {}
            wakeLock = null
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        }
    }


    private fun estimateWavRms(file: File): Double {
        return try {
            RandomAccessFile(file, "r").use { raf ->
                if (raf.length() <= 44L) return 0.0
                raf.seek(44L)
                val bytes = ByteArray(8192)
                var sum = 0.0
                var count = 0L
                while (true) {
                    val n = raf.read(bytes)
                    if (n <= 1) break
                    var i = 0
                    while (i + 1 < n) {
                        val sample = ((bytes[i].toInt() and 0xff) or (bytes[i + 1].toInt() shl 8)).toShort().toDouble() / 32768.0
                        sum += sample * sample
                        count++
                        i += 2
                    }
                }
                if (count == 0L) 0.0 else kotlin.math.sqrt(sum / count)
            }
        } catch (_: Exception) { 0.0 }
    }

    private fun cancelled() = prefs.getBoolean("cancel", false)
    private fun checkCancel() { if (cancelled()) throw CancellationException("Cancelado") }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    companion object {
        const val ACTION_START = "com.breyde.stems.START"
        const val ACTION_CANCEL = "com.breyde.stems.CANCEL"
        const val EXTRA_URI = "uri"
        const val EXTRA_SOURCES = "sources"
        const val EXTRA_NAME = "name"
        const val EXTRA_AUTO = "auto_mode"
        const val PREFS = "stem_job_state"
        private const val CHANNEL = "breyde_stems_processing"
        private const val ID = 7301
    }
}