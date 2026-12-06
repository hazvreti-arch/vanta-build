package com.vanta.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import java.io.File
import java.util.UUID
import java.util.concurrent.ExecutionException

class VantaDownloadService : Service() {
    companion object {
        const val ACTION_ENQUEUE = "com.vanta.app.ENQUEUE"
        const val EXTRA_ID = "download_id"
        const val EXTRA_URL = "download_url"
        const val EXTRA_MODE = "download_mode"
        const val EXTRA_QUALITY = "download_quality"

        private const val CHANNEL_ID = "vanta_downloads"
        private const val NOTIFICATION_ID = 6201
    }

    private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val stateLock = Any()
    @Volatile private var workerRunning = false
    @Volatile private var activeProgress = 0

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_ENQUEUE) return START_NOT_STICKY

        val id = intent.getStringExtra(EXTRA_ID) ?: UUID.randomUUID().toString()
        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val mode = intent.getStringExtra(EXTRA_MODE) ?: "video"
        val quality = intent.getStringExtra(EXTRA_QUALITY) ?: "best"

        if (url.isBlank()) {
            stopSelfResult(startId)
            return START_NOT_STICKY
        }

        val alreadyQueued = DownloadStore.items.value.any {
            it.id == id && (it.status == "queued" || it.status == "running")
        }
        if (!alreadyQueued) {
            val host = runCatching { Uri.parse(url).host }.getOrNull() ?: "Medya"
            DownloadStore.upsert(
                this,
                DownloadItem(
                    id = id,
                    url = url,
                    title = host,
                    mode = mode,
                    quality = quality,
                    status = "queued"
                )
            )
        }

        synchronized(stateLock) {
            if (!workerRunning) {
                workerRunning = true
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification("İndirme kuyruğu hazırlanıyor", 0)
                )
                executor.execute { processQueue(startId) }
            } else {
                updateNotification("Yeni görev sıraya eklendi", activeProgress)
            }
        }
        return START_NOT_STICKY
    }

    private fun processQueue(startId: Int) {
        while (true) {
            val next = DownloadStore.items.value
                .filter { it.status == "queued" }
                .minByOrNull { it.createdAt }

            if (next == null) {
                synchronized(stateLock) { workerRunning = false }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelfResult(startId)
                return
            }
            runDownload(next)
        }
    }

    private fun runDownload(item: DownloadItem) {
        activeProgress = 0
        DownloadStore.upsert(
            this,
            item.copy(
                status = "running",
                detail = "telefon üzerinde indirme motoru başlatılıyor",
                error = ""
            )
        )
        updateNotification("Kaynak hazırlanıyor", 0)

        val folder = File(
            getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir,
            "vanta-temp"
        )
        if (!folder.exists() && !folder.mkdirs()) {
            fail(item, "Geçici indirme klasörü oluşturulamadı.")
            return
        }

        val prefix = "VANTA_${item.id.take(8)}"
        val template = File(folder, "${prefix}_%(title).120B.%(ext)s").absolutePath

        try {
            YtDlp.init(applicationContext)

            // This selects a single file containing its own audio/video streams.
            // It avoids a server and does not depend on an FFmpeg executable.
            val format = when {
                item.mode == "audio" -> "bestaudio"
                item.quality == "best" -> "best"
                else -> "best[height<=${item.quality}]/best"
            }

            val request = YtDlpRequest(item.url)
                .setOutputTemplate(template)
                .addOption("--no-playlist")
                .addOption("--restrict-filenames")
                .addOption("-f", format)

            val future = YtDlp.executeAsync(
                request,
                object : DownloadProgressCallback {
                    override fun onProgressUpdate(
                        progress: Float,
                        etaInSeconds: Long,
                        line: String
                    ) {
                        val safeProgress = progress.coerceIn(0f, 100f)
                        activeProgress = safeProgress.toInt()
                        val current = DownloadStore.items.value.firstOrNull { it.id == item.id }
                        if (current != null) {
                            DownloadStore.upsert(
                                this@VantaDownloadService,
                                current.copy(
                                    status = "running",
                                    progress = safeProgress,
                                    etaSeconds = etaInSeconds.coerceAtLeast(0),
                                    detail = line.take(160)
                                )
                            )
                        }
                        updateNotification(
                            "İndiriliyor · %${safeProgress.toInt()}",
                            safeProgress.toInt()
                        )
                    }
                }
            )

            val response = future.get()
            if (!response.isSuccess) {
                throw IllegalStateException(
                    response.errorOutput.ifBlank {
                        "Kaynak indirmeyi tamamlayamadı (kod ${response.exitCode})."
                    }
                )
            }

            val file = folder.listFiles()
                ?.filter {
                    it.isFile && it.name.startsWith(prefix) && !it.name.endsWith(".part")
                }
                ?.maxByOrNull { it.lastModified() }
                ?: throw IllegalStateException("İndirme bitti ancak çıktı dosyası bulunamadı.")

            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(file.extension.lowercase())
                ?: if (item.mode == "audio") "audio/*" else "video/*"

            val savedUri = publishToDownloads(file, mime)
            DownloadStore.upsert(
                this,
                item.copy(
                    status = "done",
                    progress = 100f,
                    etaSeconds = 0,
                    detail = "Downloads/VANTA klasörüne kaydedildi",
                    fileUri = savedUri.toString(),
                    fileName = file.name,
                    mimeType = mime,
                    sizeBytes = file.length(),
                    error = ""
                )
            )
            file.delete()
            activeProgress = 100
            updateNotification("İndirme tamamlandı", 100)
        } catch (e: Exception) {
            val cause = if (e is ExecutionException) e.cause ?: e else e
            fail(
                item,
                cause.message?.lineSequence()?.firstOrNull()?.take(220)
                    ?: "İndirme başarısız oldu. Bağlantıyı ve kaynağı kontrol et."
            )
            folder.listFiles()
                ?.filter { it.isFile && it.name.startsWith(prefix) }
                ?.forEach { it.delete() }
        }
    }

    private fun publishToDownloads(source: File, mimeType: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, source.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/VANTA"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Telefonun Downloads klasörüne kayıt açılamadı.")

        try {
            val output = contentResolver.openOutputStream(uri, "w")
                ?: throw IllegalStateException("Dosya yazma akışı açılamadı.")
            output.use { stream ->
                source.inputStream().use { input -> input.copyTo(stream) }
            }
            val publish = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            contentResolver.update(uri, publish, null, null)
            return uri
        } catch (e: Exception) {
            contentResolver.delete(uri, null, null)
            throw e
        }
    }

    private fun fail(item: DownloadItem, message: String) {
        DownloadStore.upsert(
            this,
            item.copy(
                status = "error",
                progress = 0f,
                etaSeconds = 0,
                detail = "İndirme tamamlanamadı",
                error = message
            )
        )
        updateNotification("İndirme hatası", 0)
    }

    private fun buildNotification(text: String, progress: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("VANTA")
            .setContentText(text)
            .setContentIntent(pending)
            .setOnlyAlertOnce(true)
            .setOngoing(progress in 0..99)
            .setProgress(100, progress.coerceIn(0, 100), progress == 0)
            .build()
    }

    private fun updateNotification(text: String, progress: Int) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text, progress))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VANTA indirmeleri",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Yerel medya indirmelerinin durumunu gösterir"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
