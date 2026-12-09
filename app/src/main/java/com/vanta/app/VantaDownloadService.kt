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
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.LogCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import dev.ffmpegkit_maintained.ytdlp.YtDlpResponse
import java.io.File
import java.util.UUID
import java.util.concurrent.ExecutionException
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock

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
        private val ytDlpInitLock = Any()
        @Volatile private var ytDlpInitialized = false

        @Volatile
        var serviceActive: Boolean = false
            private set
    }

    private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val stateLock = Any()
    private val queueLock = ReentrantLock()
    private val queueChanged = queueLock.newCondition()
    private var queueVersion = 0L
    @Volatile private var workerRunning = false
    @Volatile private var activeProgress = 0
    private val progressLock = Any()
    private val streamProgress = mutableMapOf<String, Float>()
    private var lastProgress = 0f
    private var lastStoredProgress = 0f
    private var lastProgressPublishAt = 0L
    private var lastNotificationAt = 0L
    private var wakeLock: PowerManager.WakeLock? = null
    private val cooldownLock = Any()
    private val hostCooldownUntil = mutableMapOf<String, Long>()

    private data class StreamExecution(
        val future: Future<YtDlpResponse>,
        val diagnostics: MutableList<String>
    ) {
        fun diagnosticSummary(): String = synchronized(diagnostics) {
            diagnostics.takeLast(12).joinToString("\n")
        }
    }

    override fun onCreate() {
        super.onCreate()
        serviceActive = true
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService must enter foreground before any early return.
        startForeground(
            NOTIFICATION_ID,
            buildNotification("indirme kuyruğu hazırlanıyor", activeProgress)
        )

        if (intent == null || intent.action == ACTION_RESUME) {
            if (DownloadStore.requeueInterrupted(this)) signalQueueChanged()
        }

        if (intent?.action == ACTION_ENQUEUE) {
            val id = intent.getStringExtra(EXTRA_ID) ?: UUID.randomUUID().toString()
            val url = intent.getStringExtra(EXTRA_URL).orEmpty()
            val mode = intent.getStringExtra(EXTRA_MODE) ?: "video"
            val quality = intent.getStringExtra(EXTRA_QUALITY) ?: "best"

            val parsed = runCatching { Uri.parse(url) }.getOrNull()
            val validUrl = parsed != null &&
                parsed.scheme?.lowercase() in listOf("http", "https") &&
                !parsed.host.isNullOrBlank()

            if (!validUrl) {
                DownloadStore.items.value.firstOrNull { it.id == id }?.let { current ->
                    DownloadStore.upsert(
                        this,
                        current.copy(
                            status = "error",
                            detail = "geçersiz bağlantı",
                            error = "geçerli bir http veya https bağlantısı gir."
                        )
                    )
                }
            } else {
                val host = parsed?.host ?: "Medya"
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
                signalQueueChanged()
            }
        }

        val hasQueued = DownloadStore.items.value.any { it.status == "queued" }
        if (!hasQueued) {
            if (stopSelfResult(startId)) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                serviceActive = false
            }
            return START_NOT_STICKY
        }

        synchronized(stateLock) {
            if (!workerRunning) {
                workerRunning = true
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

    private fun currentQueueVersion(): Long {
        queueLock.lock()
        return try {
            queueVersion
        } finally {
            queueLock.unlock()
        }
    }

    private fun signalQueueChanged() {
        queueLock.lock()
        try {
            queueVersion += 1L
            queueChanged.signalAll()
        } finally {
            queueLock.unlock()
        }
    }

    private fun processQueue(startId: Int) {
        while (true) {
            val observedQueueVersion = currentQueueVersion()
            val queued = DownloadStore.items.value
                .filter { it.status == "queued" }
                .sortedBy { it.createdAt }
            val next = queued.firstOrNull { cooldownRemainingMs(it.url) == 0L }

            if (next == null && queued.isNotEmpty()) {
                val waitMs = queued
                    .map { cooldownRemainingMs(it.url) }
                    .filter { it > 0L }
                    .minOrNull()
                    ?.coerceAtLeast(1_000L)
                    ?: 1_000L
                val waitSeconds = ((waitMs + 999L) / 1_000L).coerceAtLeast(1L)
                updateNotification("kaynak bekleme süresi · ${waitSeconds} sn", activeProgress)
                try {
                    queueLock.lock()
                    try {
                        if (queueVersion == observedQueueVersion) {
                            queueChanged.await(waitMs.coerceAtMost(30_000L), TimeUnit.MILLISECONDS)
                        }
                    } finally {
                        queueLock.unlock()
                    }
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    synchronized(stateLock) { workerRunning = false }
                    releaseWakeLock()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    serviceActive = false
                    stopSelfResult(startId)
                    return
                }
                continue
            }

            if (next == null) {
                // Re-check inside the same lock used by onStartCommand. A new task
                // may have arrived after the first queue snapshot was read.
                val becameIdle = synchronized(stateLock) {
                    if (DownloadStore.items.value.any { it.status == "queued" }) {
                        false
                    } else {
                        workerRunning = false
                        true
                    }
                }
                if (!becameIdle) continue

                releaseWakeLock()
                // Do not remove a newer start command's notification.
                if (stopSelfResult(startId)) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    serviceActive = false
                }
                return
            }

            runDownload(next)
        }
    }

    private fun cooldownKey(url: String): String {
        if (isTikTokUrl(url)) return "tiktok.com"
        return runCatching { Uri.parse(url).host.orEmpty().lowercase() }.getOrDefault("")
    }

    private fun cooldownRemainingMs(url: String): Long {
        val key = cooldownKey(url)
        if (key.isBlank()) return 0L
        return synchronized(cooldownLock) {
            val until = hostCooldownUntil[key] ?: return@synchronized 0L
            val remaining = until - SystemClock.elapsedRealtime()
            if (remaining <= 0L) {
                hostCooldownUntil.remove(key)
                0L
            } else remaining
        }
    }

    private fun retryAfterMillis(message: String): Long? {
        val value = Regex("(?i)retry-after\\s*:\\s*([^\\r\\n]+)")
            .find(message)?.groupValues?.get(1)?.trim()
            ?: return null
        value.toLongOrNull()?.let { seconds ->
            return seconds.coerceIn(1L, 900L) * 1_000L
        }
        val absoluteTime = runCatching {
            java.time.ZonedDateTime.parse(
                value,
                java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME
            ).toInstant().toEpochMilli()
        }.getOrNull() ?: return null
        return (absoluteTime - System.currentTimeMillis()).coerceIn(1_000L, 900_000L)
    }

    private fun applyRateLimitCooldown(item: DownloadItem, message: String) {
        val lower = message.lowercase()
        val explicit429 = "http error 429" in lower ||
            "status code 429" in lower ||
            "too many requests" in lower ||
            "rate limit" in lower
        val ambiguousTikTokResponse = isTikTokUrl(item.url) &&
            "video not available, status code 0" in lower
        if (!explicit429 && !ambiguousTikTokResponse) return

        val waitMs = (retryAfterMillis(message) ?: if (explicit429) 120_000L else 45_000L)
            .coerceIn(15_000L, 900_000L)
        val key = cooldownKey(item.url)
        if (key.isBlank()) return
        synchronized(cooldownLock) {
            val until = SystemClock.elapsedRealtime() + waitMs
            hostCooldownUntil[key] = maxOf(hostCooldownUntil[key] ?: 0L, until)
        }
        Log.w("VANTA_RATE_LIMIT", "host=$key cooldownMs=$waitMs explicit429=$explicit429")
    }

    private fun runDownload(item: DownloadItem) {
        activeProgress = 0
        synchronized(progressLock) {
            streamProgress.clear()
            lastProgress = 0f
            lastStoredProgress = 0f
            lastProgressPublishAt = 0L
            lastNotificationAt = 0L
        }
        DownloadStore.upsert(
            this,
            item.copy(
                status = "running",
                progress = 0f,
                etaSeconds = 0L,
                detail = "telefon üzerinde tek akış indirme motoru başlatılıyor",
                error = ""
            )
        )
        updateNotification("kaynak hazırlanıyor", activeProgress)
        var streamExecution: StreamExecution? = null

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
            Log.i("VANTA_PIPELINE", "task=${item.id} stage=yt_dlp_init")
            ensureYtDlpInitialized()
            Log.i("VANTA_PIPELINE", "task=${item.id} stage=yt_dlp_ready")

            val filePrefix = if (item.mode == "audio") "${prefix}_S_A_" else "${prefix}_S_V_"
            val format = if (item.mode == "audio") {
                "bestaudio[ext=m4a]/bestaudio[ext=mp3]/bestaudio/best"
            } else {
                videoFormatFor(item.quality)
            }
            updateTask(
                item,
                0f,
                if (item.mode == "audio") "tek ses akışı indiriliyor" else "tek video akışı indiriliyor",
                0
            )
            Log.i("VANTA_PIPELINE", "task=${item.id} stage=single_stream_start mode=${item.mode} format=$format")

            val stream = startStreamDownload(
                item = item,
                folder = folder,
                filePrefix = filePrefix,
                format = format,
                streamKey = if (item.mode == "audio") "audio" else "video",
                progressWeight = 0.97f
            )
            streamExecution = stream
            val finalFile = awaitStream(stream, folder, filePrefix)
            updateTask(item, 97f, "tek akış indirildi, dosya kaydediliyor", 0)
            Log.i(
                "VANTA_PIPELINE",
                "task=${item.id} stage=single_stream_complete bytes=${finalFile.length()} ext=${finalFile.extension}"
            )

            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(finalFile.extension.lowercase())
                ?: if (item.mode == "audio") "audio/*" else "video/*"

            updateTask(item, 97f, "dosya Downloads klasörüne kaydediliyor", 0)
            Log.i("VANTA_PIPELINE", "task=${item.id} stage=media_store_copy_start bytes=${finalFile.length()}")
            val savedUri = publishToDownloads(finalFile, mime, item)
            Log.i("VANTA_PIPELINE", "task=${item.id} stage=media_store_copy_complete uri=$savedUri")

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
            val diagnostics = streamExecution?.diagnosticSummary().orEmpty()
            val rawMessage = listOfNotNull(
                cause.message?.takeIf { it.isNotBlank() },
                diagnostics.takeIf { it.isNotBlank() }
            ).joinToString("\n").ifBlank {
                "indirme başarısız oldu. bağlantıyı ve kaynak erişimini kontrol et."
            }
            val safeMessage = rawMessage
                .replace(Regex("https?://[^\\s]+"), "[bağlantı]")
                .take(1_600)
            applyRateLimitCooldown(current, safeMessage)
            fail(current, safeMessage)
            // Keep partial files so retrying the same task can continue them.
        }
    }

    private fun ensureYtDlpInitialized() {
        synchronized(ytDlpInitLock) {
            if (ytDlpInitialized) return
            YtDlp.init(applicationContext)
            ytDlpInitialized = true
        }
    }

    private fun isTikTokUrl(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host.orEmpty().lowercase() }.getOrDefault("")
        return host == "tiktok.com" || host.endsWith(".tiktok.com")
    }

    private fun videoFormatFor(quality: String): String {
        // "best" is intentionally capped at 1080p for smooth, broadly compatible
        // playback on phones. Explicit quality choices keep their own upper limit.
        val cap = quality.toIntOrNull()?.coerceIn(144, 4320) ?: 1080
        // Handle both landscape (height) and portrait (width) dimensions. Format sorting
        // below prefers H.264 and then the highest available video bitrate.
        return "best[height<=$cap]/best[width<=$cap]"
    }

    private fun startStreamDownload(
        item: DownloadItem,
        folder: File,
        filePrefix: String,
        format: String,
        streamKey: String,
        progressWeight: Float
    ): StreamExecution {
        val template = File(folder, "${filePrefix}%(title).120B.%(ext)s").absolutePath
        val request = YtDlpRequest(item.url)
            .setOutputTemplate(template)
            .addOption("--no-playlist")
            .addOption("--restrict-filenames")
            .addOption("-f", format)
            .addOption("--socket-timeout", "30")
            .addOption("--retries", "3")
            .addOption("--fragment-retries", "3")
            .addOption("--extractor-retries", if (isTikTokUrl(item.url)) "1" else "2")
            .addOption("--file-access-retries", "3")
            .addOption("--sleep-requests", if (isTikTokUrl(item.url)) "1.25" else "0.75")

        // yt-dlp's TikTokVMIE already resolves vm.tiktok.com and vt.tiktok.com.
        // Avoid making an extra preflight request that could trigger the rate limit.
        // Referer is a supported yt-dlp option; do not spoof a browser User-Agent.
        if (isTikTokUrl(item.url)) {
            request.addOption("--add-header", "Referer:https://www.tiktok.com/")
        }

        if (item.mode != "audio") {
            val qualityCap = item.quality.toIntOrNull()?.coerceIn(144, 4320) ?: 1080
            // "res" uses the smaller dimension, so the sort works for portrait and
            // landscape video. Prefer a phone-friendly codec, then higher bitrate.
            request.addOption("--format-sort", "res:$qualityCap,vcodec:h264,br,fps")
            request.addOption("--format-sort-force")
        }

        val diagnostics = mutableListOf<String>()
        val logCallback = object : LogCallback {
            override fun onLog(level: String, message: String) {
                val lower = message.lowercase()
                val relevant = level.equals("ERROR", true) ||
                    level.equals("WARNING", true) ||
                    "429" in lower ||
                    "too many requests" in lower ||
                    "rate limit" in lower ||
                    "status code" in lower ||
                    "extracting url" in lower ||
                    "retry" in lower ||
                    "impersonate" in lower ||
                    "curl_cffi" in lower
                if (!relevant) return
                val safeLine = message
                    .replace(Regex("https?://[^\\s]+"), "[bağlantı]")
                    .take(320)
                synchronized(diagnostics) {
                    if (diagnostics.size >= 16) diagnostics.removeAt(0)
                    diagnostics.add("$level: $safeLine")
                }
            }
        }

        val future = YtDlp.executeDebug(
            request,
            logCallback,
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
        return StreamExecution(future, diagnostics)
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

            val estimated = (streamProgress[streamKey] ?: 0f) * progressWeight
            val monotonic = maxOf(lastProgress, estimated).coerceIn(0f, 97f)
            lastProgress = monotonic

            val now = SystemClock.elapsedRealtime()
            val shouldPublish = clean >= 99.9f ||
                (now - lastProgressPublishAt >= 1_000L &&
                    monotonic - lastStoredProgress >= 0.5f)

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
        execution: StreamExecution,
        folder: File,
        filePrefix: String
    ): File {
        val response = execution.future.get()
        if (!response.isSuccess) {
            val details = response.errorOutput.ifBlank {
                execution.diagnosticSummary()
            }
            throw IllegalStateException(
                details.ifBlank {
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
            val totalBytes = source.length()
            if (totalBytes <= 0L) {
                throw IllegalStateException("oluşturulan medya dosyası boş.")
            }
            val output = contentResolver.openOutputStream(uri, "w")
                ?: throw IllegalStateException("dosya yazma akışı açılamadı.")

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
                        if (now - lastCopyUpdate >= 1_000L || copiedBytes >= totalBytes) {
                            val fraction = (copiedBytes.toDouble() / totalBytes.toDouble())
                                .coerceIn(0.0, 1.0)
                            val copyProgress = (97f + fraction.toFloat() * 2.8f)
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

    private fun friendlyError(item: DownloadItem, message: String): String {
        val lower = message.lowercase()
        return when {
            "http error 429" in lower || "status code 429" in lower ||
                "too many requests" in lower || "rate limit" in lower ->
                "kaynak site 429 istek sınırı uyguladı. varsa sunucunun Retry-After süresine uyuldu ve aynı alan adındaki kuyruk bekletildi. daha sonra yeniden dene."
            "video not available, status code 0" in lower && isTikTokUrl(item.url) ->
                "tiktok geçerli bir video yanıtı döndürmedi. bu mesaj tek başına 429 kanıtı değildir; geçici erişim sınırı, kaldırılmış video veya oturum gereksinimi olabilir. VANTA aynı kaynağa istekleri üst üste bindirmeyecek."
            "unexpected response from webpage request" in lower && isTikTokUrl(item.url) ->
                "tiktok indirme isteğine beklenmeyen yanıt verdi. biraz bekleyip tekrar dene; içerik herkese açık ve indirilebilir olmayabilir."
            "unexpected response from webpage request" in lower ->
                "kaynak site indirme isteğine beklenmeyen yanıt verdi. bağlantıyı tarayıcıda açıp daha sonra tekrar dene."
            "http error 403" in lower || "403 forbidden" in lower ->
                "kaynak site bu indirme isteğini reddetti. içerik herkese açık değilse indirilemeyebilir."
            "sign in to confirm" in lower || "login required" in lower || "authentication required" in lower ->
                "bu içerik giriş gerektiriyor veya herkese açık değil."
            "private video" in lower || "this video is private" in lower ->
                "bu video herkese açık değil."
            "requested format is not available" in lower || "no video formats found" in lower ->
                "bu bağlantıda seçilen kalite bulunamadı. daha düşük kaliteyle yeniden dene."
            "unsupported url" in lower ->
                "bu bağlantı indirme motoru tarafından desteklenmiyor."
            "timed out" in lower || "timeout" in lower ->
                "bağlantı zaman aşımına uğradı. internetini kontrol edip tekrar dene."
            "unknownhostexception" in lower || "network is unreachable" in lower ->
                "internet bağlantısı kurulamadı. ağını kontrol edip tekrar dene."
            else -> message.lineSequence().firstOrNull()?.take(180)
                ?: "indirme başarısız oldu. bağlantıyı ve kaynak erişimini kontrol et."
        }
    }

    private fun fail(item: DownloadItem, message: String) {
        DownloadStore.upsert(
            this,
            item.copy(
                status = "error",
                etaSeconds = 0,
                detail = "indirme tamamlanamadı · tekrar deneyebilirsin",
                error = friendlyError(item, message)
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

// APK CI rebuild marker.
