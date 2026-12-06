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
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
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
        try {
            YtDlp.init(applicationContext)

            val finalFile = if (item.mode == "audio") {
                val audioPrefix = "${prefix}_A_"
                downloadStream(
                    item = item,
                    folder = folder,
                    filePrefix = audioPrefix,
                    format = "bestaudio",
                    progressStart = 0f,
                    progressSpan = 94f
                )
            } else {
                val videoPrefix = "${prefix}_V_"
                val audioPrefix = "${prefix}_A_"
                val videoFormat = if (item.quality == "best") {
                    "bestvideo"
                } else {
                    "bestvideo[height<=${item.quality}]/bestvideo"
                }

                val videoFile = downloadStream(
                    item = item,
                    folder = folder,
                    filePrefix = videoPrefix,
                    format = videoFormat,
                    progressStart = 0f,
                    progressSpan = 78f
                )
                val audioFile = downloadStream(
                    item = item,
                    folder = folder,
                    filePrefix = audioPrefix,
                    format = "bestaudio",
                    progressStart = 78f,
                    progressSpan = 17f
                )

                updateTask(item, 96f, "video ve ses cihazda birleştiriliyor", 0)
                mergeMedia(folder, prefix, videoFile, audioFile)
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

    private fun downloadStream(
        item: DownloadItem,
        folder: File,
        filePrefix: String,
        format: String,
        progressStart: Float,
        progressSpan: Float
    ): File {
        val template = File(folder, "${filePrefix}%(title).120B.%(ext)s").absolutePath
        val request = YtDlpRequest(item.url)
            .setOutputTemplate(template)
            .addOption("--no-playlist")
            .addOption("--restrict-filenames")
            .addOption("-f", format)

        val response = YtDlp.executeAsync(
            request,
            object : DownloadProgressCallback {
                override fun onProgressUpdate(
                    progress: Float,
                    etaInSeconds: Long,
                    line: String
                ) {
                    val mapped = (progressStart + (progress.coerceIn(0f, 100f) / 100f) * progressSpan)
                        .coerceIn(0f, 99f)
                    activeProgress = mapped.toInt()
                    updateTask(item, mapped, line.take(160), etaInSeconds)
                    updateNotification("İndiriliyor · %${mapped.toInt()}", mapped.toInt())
                }
            }
        ).get()

        if (!response.isSuccess) {
            throw IllegalStateException(
                response.errorOutput.ifBlank {
                    "Kaynak indirmeyi tamamlayamadı (kod ${response.exitCode})."
                }
            )
        }

        return folder.listFiles()
            ?.filter {
                it.isFile && it.name.startsWith(filePrefix) && !it.name.endsWith(".part")
            }
            ?.maxByOrNull { it.lastModified() }
            ?: throw IllegalStateException("İndirilen medya akışı bulunamadı.")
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

        // Some source codecs do not fit in MP4. Matroska preserves them without re-encoding.
        val mkv = File(folder, "${prefix}_merged.mkv")
        val mkvCommand =
            "-y -i \"${video.absolutePath}\" -i \"${audio.absolutePath}\" " +
            "-map 0:v:0 -map 1:a:0 -c copy -f matroska \"${mkv.absolutePath}\""
        val mkvSession = FFmpegKit.execute(mkvCommand)
        if (ReturnCode.isSuccess(mkvSession.returnCode) && mkv.exists() && mkv.length() > 0L) {
            return mkv
        }

        throw IllegalStateException(
            "Video ve ses birleştirilemedi: " +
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
