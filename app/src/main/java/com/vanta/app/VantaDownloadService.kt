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
import android.os.PowerManager
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import dev.ffmpegkit_maintained.ytdlp.YtDlpResponse
import java.io.File
import java.util.UUID
import java.util.concurrent.ExecutionException
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicInteger

class VantaDownloadService : Service() {
    companion object {
        const val ACTION_ENQUEUE = "com.vanta.app.ENQUEUE"
        const val ACTION_RESUME = "com.vanta.app.RESUME"
        const val EXTRA_ID = "download_id"
        const val EXTRA_URL = "download_url"
        const val EXTRA_MODE = "download_mode"
        const val EXTRA_QUALITY = "download_quality"

        private const val CHANNEL_ID = "vanta_downloads"
        private const val NOTIFICATION_ID = 6201

        @Volatile
        var serviceActive: Boolean = false
            private set
    }

    private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val stateLock = Any()
    @Volatile private var workerRunning = false
    @Volatile private var activeProgress = 0
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        serviceActive = true
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_RESUME) {
            DownloadStore.requeueInterrupted(this)
        }

        if (intent?.action == ACTION_ENQUEUE) {
            val id = intent.getStringExtra(EXTRA_ID) ?: UUID.randomUUID().toString()
            val url = intent.getStringExtra(EXTRA_URL).orEmpty()
            val mode = intent.getStringExtra(EXTRA_MODE) ?: "video"
            val quality = intent.getStringExtra(EXTRA_QUALITY) ?: "best"

            if (url.isBlank()) {
                stopSelfResult(startId)
                return START_NOT_STICKY
            }

            val host = runCatching { Uri.parse(url).host }.getOrNull() ?: "Medya"
            val current = DownloadStore.items.value.firstOrNull { it.id == id }
            val queued = (current ?: DownloadItem(
                id = id,
                url = url,
                title = host,
                mode = mode,
                quality = quality,
                status = "queued"
            )).copy(
                url = url,
                mode = mode,
                quality = quality,
                status = "queued",
                error = "",
                detail = "sırada"
            )
            DownloadStore.upsert(this, queued)
        }

        val hasQueued = DownloadStore.items.value.any { it.status == "queued" }
        if (!hasQueued) {
            stopSelfResult(startId)
            return START_NOT_STICKY
        }

        synchronized(stateLock) {
            if (!workerRunning) {
                workerRunning = true
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification("indirme kuyruğu hazırlanıyor", activeProgress)
                )
                acquireWakeLock()
                executor.execute { processQueue(startId) }
            } else {
                updateNotification("yeni görev sıraya eklendi", activeProgress)
            }
        }

        return START_STICKY
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val power = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = power.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "VANTA:DownloadQueue"
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun processQueue(startId: Int) {
        while (true) {
            val next = DownloadStore.items.value
                .filter { it.status == "queued" }
                .minByOrNull { it.createdAt }

            if (next == null) {
                synchronized(stateLock) { workerRunning = false }
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                serviceActive = false
                stopSelfResult(startId)
                return
            }

            runDownload(next)
        }
    }

    private fun runDownload(item: DownloadItem) {
        activeProgress = item.progress.toInt().coerceIn(0, 98)
        DownloadStore.upsert(
            this,
            item.copy(
                status = "running",
                detail = if (item.progress > 0f) {
                    "kaldığı yerden devam ediliyor"
                } else {
                    "telefon üzerinde indirme motoru başlatılıyor"
                },
                error = ""
            )
        )
        updateNotification("kaynak hazırlanıyor", activeProgress)

        val folder = File(
            getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir,
            "vanta-temp"
        )
        if (!folder.exists() && !folder.mkdirs()) {
            fail(item, "geçici indirme klasörü oluşturulamadı.")
            return
        }

        val prefix = "VANTA_${item.id.take(8)}"
        try {
            YtDlp.init(applicationContext)

            val finalFile = if (item.mode == "audio") {
                val audioPrefix = "${prefix}_A_"
                val audioProgress = AtomicInteger(0)
                val audioFuture = startStreamDownload(
                    item = item,
                    folder = folder,
                    filePrefix = audioPrefix,
                    format = "bestaudio/best",
                    progress = audioProgress,
                    progressWeight = 0.94f,
                    progressOffset = 0f,
                    companionProgress = null
                )
                awaitStream(audioFuture, folder, audioPrefix)
            } else {
                val videoPrefix = "${prefix}_V_"
                val audioPrefix = "${prefix}_A_"
                val videoProgress = AtomicInteger(0)
                val audioProgress = AtomicInteger(0)

                val videoFormat = if (item.quality == "best") {
                    "bestvideo/best"
                } else {
                    "bestvideo[height<=${item.quality}]/best[height<=${item.quality}]"
                }

                val videoFuture = startStreamDownload(
                    item = item,
                    folder = folder,
                    filePrefix = videoPrefix,
                    format = videoFormat,
                    progress = videoProgress,
                    progressWeight = 0.76f,
                    progressOffset = 0f,
                    companionProgress = audioProgress
                )
                val audioFuture = startStreamDownload(
                    item = item,
                    folder = folder,
                    filePrefix = audioPrefix,
                    format = "bestaudio/best",
                    progress = audioProgress,
                    progressWeight = 0.18f,
                    progressOffset = 76f,
                    companionProgress = videoProgress
                )

                var videoFile: File? = null
                var audioFile: File? = null
                var streamError: Exception? = null

                try {
                    videoFile = awaitStream(videoFuture, folder, videoPrefix)
                } catch (e: Exception) {
                    streamError = e
                }
                try {
                    audioFile = awaitStream(audioFuture, folder, audioPrefix)
                } catch (e: Exception) {
                    if (streamError == null) streamError = e
                }

                if (streamError != null) throw streamError
                val readyVideo = videoFile
                    ?: throw IllegalStateException("video akışı bulunamadı.")
                val readyAudio = audioFile
                    ?: throw IllegalStateException("ses akışı bulunamadı.")

                updateTask(item, 96f, "video ve ses cihazda birleştiriliyor", 0)
                mergeMedia(folder, prefix, readyVideo, readyAudio)
            }

            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(finalFile.extension.lowercase())
                ?: if (item.mode == "audio") "audio/*" else "video/*"

            updateTask(item, 98f, "dosya Downloads klasörüne kaydediliyor", 0)
            val savedUri = publishToDownloads(finalFile, mime)

            DownloadStore.upsert(
                this,
                item.copy(
                    status = "done",
                    progress = 100f,
                    etaSeconds = 0,
                    detail = "Downloads/VANTA klasörüne kaydedildi",
                    fileUri = savedUri.toString(),
                    fileName = finalFile.name,
                    mimeType = mime,
                    sizeBytes = finalFile.length(),
                    error = ""
                )
            )

            folder.listFiles()
                ?.filter { it.isFile && it.name.startsWith(prefix) }
                ?.forEach { it.delete() }

            activeProgress = 100
            updateNotification("indirme tamamlandı", 100)
        } catch (e: Exception) {
            val cause = if (e is ExecutionException) e.cause ?: e else e
            val current = DownloadStore.items.value.firstOrNull { it.id == item.id } ?: item
            fail(
                current,
                cause.message?.lineSequence()?.firstOrNull()?.take(240)
                    ?: "indirme başarısız oldu. bağlantıyı ve kaynak erişimini kontrol et."
            )
            // Keep partial files so retrying the same task can continue them.
        }
    }

    private fun startStreamDownload(
        item: DownloadItem,
        folder: File,
        filePrefix: String,
        format: String,
        progress: AtomicInteger,
        progressWeight: Float,
        progressOffset: Float,
        companionProgress: AtomicInteger?
    ): Future<YtDlpResponse> {
        val template = File(folder, "${filePrefix}%(title).120B.%(ext)s").absolutePath
        val request = YtDlpRequest(item.url)
            .setOutputTemplate(template)
            .addOption("--no-playlist")
            .addOption("--restrict-filenames")
            .addOption("-f", format)

        return YtDlp.executeAsync(
            request,
            object : DownloadProgressCallback {
                override fun onProgressUpdate(
                    value: Float,
                    etaInSeconds: Long,
                    line: String
                ) {
                    progress.set(value.toInt().coerceIn(0, 100))
                    val blended = if (companionProgress == null) {
                        (progress.get() * progressWeight).coerceIn(0f, 95f)
                    } else {
                        val other = companionProgress.get().coerceIn(0, 100)
                        if (progressOffset == 0f) {
                            (progress.get() * 0.76f + other * 0.18f).coerceIn(0f, 95f)
                        } else {
                            (other * 0.76f + progress.get() * 0.18f).coerceIn(0f, 95f)
                        }
                    }

                    activeProgress = blended.toInt()
                    updateTask(item, blended, line.take(150), etaInSeconds)
                    updateNotification(
                        "indiriliyor · %${blended.toInt()}",
                        blended.toInt()
                    )
                }
            }
        )
    }

    private fun awaitStream(
        future: Future<YtDlpResponse>,
        folder: File,
        filePrefix: String
    ): File {
        val response = future.get()
        if (!response.isSuccess) {
            throw IllegalStateException(
                response.errorOutput.ifBlank {
                    "kaynak indirmeyi tamamlayamadı (kod ${response.exitCode})."
                }
            )
        }

        return folder.listFiles()
            ?.filter {
                it.isFile &&
                    it.name.startsWith(filePrefix) &&
                    !it.name.endsWith(".part")
            }
            ?.maxByOrNull { it.lastModified() }
            ?: throw IllegalStateException("indirilen medya akışı bulunamadı.")
    }

    private fun mergeMedia(
        folder: File,
        prefix: String,
        video: File,
        audio: File
    ): File {
        val mp4 = File(folder, "${prefix}_merged.mp4")
        val mp4Command =
            "-y -i \"${video.absolutePath}\" -i \"${audio.absolutePath}\" " +
                "-map 0:v:0 -map 1:a:0 -c copy -movflags +faststart \"${mp4.absolutePath}\""

        val mp4Session = FFmpegKit.execute(mp4Command)
        if (ReturnCode.isSuccess(mp4Session.returnCode) && mp4.exists() && mp4.length() > 0L) {
            return mp4
        }
        mp4.delete()

        val mkv = File(folder, "${prefix}_merged.mkv")
        val mkvCommand =
            "-y -i \"${video.absolutePath}\" -i \"${audio.absolutePath}\" " +
                "-map 0:v:0 -map 1:a:0 -c copy -f matroska \"${mkv.absolutePath}\""
        val mkvSession = FFmpegKit.execute(mkvCommand)
        if (ReturnCode.isSuccess(mkvSession.returnCode) && mkv.exists() && mkv.length() > 0L) {
            return mkv
        }

        throw IllegalStateException(
            "video ve ses birleştirilemedi: " +
                (mkvSession.output?.takeLast(220) ?: mkvSession.failStackTrace ?: "FFmpeg hatası")
        )
    }

    private fun updateTask(item: DownloadItem, progress: Float, detail: String, eta: Long) {
        val current = DownloadStore.items.value.firstOrNull { it.id == item.id } ?: item
        DownloadStore.upsert(
            this,
            current.copy(
                status = "running",
                progress = progress.coerceIn(0f, 99f),
                etaSeconds = eta.coerceAtLeast(0),
                detail = detail
            )
        )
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
            ?: throw IllegalStateException("telefonun Downloads klasörüne kayıt açılamadı.")

        try {
            val output = contentResolver.openOutputStream(uri, "w")
                ?: throw IllegalStateException("dosya yazma akışı açılamadı.")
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
                etaSeconds = 0,
                detail = "indirme tamamlanamadı · tekrar deneyebilirsin",
                error = message
            )
        )
        updateNotification("indirme hatası", activeProgress)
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
                description = "yerel medya indirmelerinin durumunu gösterir"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseWakeLock()
        executor.shutdown()
        serviceActive = false
        super.onDestroy()
    }
}
