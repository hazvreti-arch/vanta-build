package com.vanta.app

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class DownloadItem(
    val id: String,
    val url: String,
    val title: String,
    val mode: String,
    val quality: String,
    val status: String,
    val progress: Float = 0f,
    val etaSeconds: Long = 0L,
    val detail: String = "",
    val error: String = "",
    val fileUri: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

object DownloadStore {
    private const val PREFS = "vanta_local_store"
    private const val KEY_ITEMS = "download_items"
    private const val MAX_HISTORY_ITEMS = 80
    private const val TAG = "VANTA_DownloadStore"
    private val lock = Any()
    private val mutableItems = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items = mutableItems.asStateFlow()

    fun load(context: Context) = synchronized(lock) {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, "[]") ?: "[]"

        val parsed = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val obj = array.optJSONObject(index) ?: return@mapNotNull null
                val id = obj.optString("id").takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val savedStatus = obj.optString("status", "interrupted")
                DownloadItem(
                    id = id,
                    url = obj.optString("url"),
                    title = obj.optString("title", "Medya"),
                    mode = obj.optString("mode", "video"),
                    quality = obj.optString("quality", "best"),
                    status = if (savedStatus == "running" || savedStatus == "queued") {
                        "interrupted"
                    } else savedStatus,
                    progress = obj.optDouble("progress", 0.0).toFloat().coerceIn(0f, 100f),
                    etaSeconds = obj.optLong("etaSeconds", 0L).coerceAtLeast(0L),
                    detail = obj.optString("detail"),
                    error = obj.optString("error"),
                    fileUri = obj.optString("fileUri"),
                    fileName = obj.optString("fileName"),
                    mimeType = obj.optString("mimeType"),
                    sizeBytes = obj.optLong("sizeBytes", 0L).coerceAtLeast(0L),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }

        val restored = parsed.getOrElse {
            Log.w(TAG, "Saved download history could not be parsed; keeping original data", it)
            emptyList()
        }
        val retained = trimRows(restored)
        mutableItems.value = retained
        if (parsed.isSuccess) persist(context, retained)
    }

    /**
     * Converts work that was active when Android stopped the app back into
     * queued work. The ID and output filename stay unchanged so yt-dlp can
     * continue from its existing .part file rather than starting a new task.
     */
    fun requeueInterrupted(context: Context): Boolean = synchronized(lock) {
        val hasRecoverable = mutableItems.value.any {
            (it.status == "interrupted" || it.status == "running") && it.fileUri.isBlank()
        }
        if (!hasRecoverable) return@synchronized false

        val updated = mutableItems.value.map { item ->
            if ((item.status == "interrupted" || item.status == "running") && item.fileUri.isBlank()) {
                item.copy(
                    status = "queued",
                    detail = "kaldığı yerden devam etmek için sırada",
                    error = ""
                )
            } else item
        }
        mutableItems.value = updated
        persist(context, updated)
        true
    }

    fun hasPendingWork(): Boolean = mutableItems.value.any {
        it.status == "queued" || it.status == "interrupted" || it.status == "running"
    }

    fun upsert(context: Context, item: DownloadItem) = synchronized(lock) {
        val updated = trimRows(listOf(item) + mutableItems.value.filterNot { it.id == item.id })
        mutableItems.value = updated
        persist(context, updated)
    }

    fun clearFinished(context: Context) = synchronized(lock) {
        val updated = trimRows(mutableItems.value.filter {
            it.status == "queued" || it.status == "running" || it.status == "interrupted"
        })
        mutableItems.value = updated
        persist(context, updated)
    }

    private fun trimRows(rows: List<DownloadItem>): List<DownloadItem> {
        val sorted = rows.sortedByDescending { it.createdAt }
        val active = sorted.filter {
            it.status == "queued" || it.status == "running" || it.status == "interrupted"
        }
        val historyLimit = (MAX_HISTORY_ITEMS - active.size).coerceAtLeast(0)
        val history = sorted.filterNot {
            it.status == "queued" || it.status == "running" || it.status == "interrupted"
        }.take(historyLimit)
        return (active + history).sortedByDescending { it.createdAt }
    }

    private fun persist(context: Context, rows: List<DownloadItem>) {
        val array = JSONArray()
        rows.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("url", item.url)
                put("title", item.title)
                put("mode", item.mode)
                put("quality", item.quality)
                put("status", item.status)
                put("progress", item.progress.toDouble())
                put("etaSeconds", item.etaSeconds)
                put("detail", item.detail)
                put("error", item.error)
                put("fileUri", item.fileUri)
                put("fileName", item.fileName)
                put("mimeType", item.mimeType)
                put("sizeBytes", item.sizeBytes)
                put("createdAt", item.createdAt)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, array.toString())
            .apply()
    }
}
