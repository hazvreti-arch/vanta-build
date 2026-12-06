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
import android.os.SystemClock
import android.util.Log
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
    private val progressLock = Any()
    private val streamProgress = mutableMapOf<String, Float>()
    private var lastProgress = 0f
    private var lastStoredProgress = 0f
    private var lastProgressPublishAt = 0L
    private var lastNotificationAt = 0L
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
        synchronized(progressLock) {
            streamProgress.clear()
            lastProgress = item.progress.coerceIn(0f, 94f)
            lastStoredProgress = item.progress.coerceIn(0f, 99.8f)
            lastProgressPublishAt = 0L
            lastNotificationAt = 0L
        }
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
                val audioFuture = startStreamDownload(
                    item = item,
                    folder = folder,
                    filePrefix = audioPrefix,
                    format = "bestaudio/best",
                    streamKey = "audio",
                    progressWeight = 0.94f
                )
                val audioFile = awaitStream(audioFuture, folder, audioPrefix)
                updateTask(item, 96f, "ses akışı indirildi", 0)
                audioFile
            } else {
                val videoPrefix = "${prefix}_V_"
                val audioPrefix = "${prefix}_A_"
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
                    streamKey = "video",
                    progressWeight = 0.76f
                )
                val audioFuture = startStreamDownload(
                    item = item,
                    folder = folder,
                    filePrefix = audioPrefix,
                    format = "bestaudio/best",
                    streamKey = "audio",
                    progressWeight = 0.18f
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

                updateTask(item, 95f, "video ve ses indirildi", 0)
                updateTask(item, 96f, "video ve ses cihazda birleştiriliyor", 0)
                mergeMedia(folder, prefix, readyVideo, readyAudio)
            }

            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(finalFile.extension.lowercase())
                ?: if (item.mode == "audio") "audio/*" else "video/*"

            updateTask(item, 98f, "dosya Downloads klasörüne kaydediliyor", 0)
            val savedUri = publishToDownloads(finalFile, mime, item)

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
            Log.e("VANTA_DOWNLOAD", "Download failed for task ${item.id}", cause)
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
        streamKey: String,
        progressWeight: Float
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
                    reportStreamProgress(
                        item = item,
                        streamKey = streamKey,
                        value = value,
                        progressWeight = progressWeight,
                        detail = line.take(150),
                        etaSeconds = etaInSeconds
                    )
                }
            }
        )
    }

    private fun reportStreamProgress(
        item: DownloadItem,
        streamKey: String,
        value: Float,
        progressWeight: Float,
        detail: String,
        etaSeconds: Long
    ) {
        val publish = synchronized(progressLock) {
            val clean = value.coerceIn(0f, 100f)
            val previous = streamProgress[streamKey] ?: 0f
            streamProgress[streamKey] = maxOf(previous, clean)

            val estimated = if (item.mode == "audio") {
                (streamProgress[streamKey] ?: 0f) * progressWeight
            } else {
                (streamProgress["video"] ?: 0f) * 0.76f +
                    (streamProgress["audio"] ?: 0f) * 0.18f
            }
            val monotonic = maxOf(lastProgress, estimated).coerceIn(0f, 94f)
            lastProgress = monotonic

            val now = SystemClock.elapsedRealtime()
            val shouldPublish = now - lastProgressPublishAt >= 400L ||
                monotonic - lastStoredProgress >= 0.8f ||
                clean >= 99.9f

            if (!shouldPublish) {
                null
            } else {
                lastProgressPublishAt = now
                lastStoredProgress = maxOf(lastStoredProgress, monotonic)
                val notify = now - lastNotificationAt >= 1200L
                if (notify) lastNotificationAt = now
                Pair(monotonic, notify)
            }
        }

        if (publish != null) {
            val progress = publish.first
            updateTask(item, progress, detail, etaSeconds)
            if (publish.second) {
                updateNotification("indiriliyor · %${progress.toInt()}", progress.toInt())
            }
        }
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
                "-map 0:v:0 -map 1:a:0 -c copy \"${mp4.absolutePath}\""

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
        synchronized(progressLock) {
            val current = DownloadStore.items.value.firstOrNull { it.id == item.id } ?: item
            val safeProgress = maxOf(current.progress, progress).coerceIn(0f, 99.8f)
            lastProgress = maxOf(lastProgress, safeProgress)
            lastStoredProgress = maxOf(lastStoredProgress, safeProgress)
            activeProgress = safeProgress.toInt()
            DownloadStore.upsert(
                this,
                current.copy(
                    status = "running",
                    progress = safeProgress,
                    etaSeconds = eta.coerceAtLeast(0),
                    detail = detail
                )
            )
        }
    }

    private fun publishToDownloads(source: File, mimeType: String, item: DownloadItem): Uri {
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
            val totalBytes = source.length()
            if (totalBytes <= 0L) {
                throw IllegalStateException("oluşturulan medya dosyası boş.")
            }

            val buffer = ByteArray(256 * 1024)
            var copiedBytes = 0L
            var lastCopyUpdate = SystemClock.elapsedRealtime()
            java.io.BufferedOutputStream(output, buffer.size).use { buffered ->
                source.inputStream().buffered(buffer.size).use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        buffered.write(buffer, 0, read)
                        copiedBytes += read

                        val now = SystemClock.elapsedRealtime()
                        if (now - lastCopyUpdate >= 500L || copiedBytes >= totalBytes) {
                            val fraction = (copiedBytes.toDouble() / totalBytes.toDouble())
                                .coerceIn(0.0, 1.0)
                            val copyProgress = (98f + fraction.toFloat() * 1.8f)
                                .coerceAtMost(99.8f)
                            val copyPercent = (fraction * 100.0).toInt()
                            updateTask(item, copyProgress, "kaydediliyor · %${copyPercent}", 0)
                            if (now - lastNotificationAt >= 1200L) {
                                lastNotificationAt = now
                                updateNotification("dosya kaydediliyor · %${copyPercent}", copyProgress.toInt())
                            }
                            lastCopyUpdate = now
                        }
                    }
                    buffered.flush()
                }
            }
            if (copiedBytes != totalBytes) {
                throw IllegalStateException("dosya kaydı eksik kaldı ($copiedBytes/$totalBytes bayt).")
            }

            val publish = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            val rows = contentResolver.update(uri, publish, null, null)
            if (rows <= 0) {
                throw IllegalStateException("kaydedilen medya Downloads klasöründe yayımlanamadı.")
            }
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
