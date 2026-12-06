package com.vanta.app

import android.content.Context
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
    private val lock = Any()
    private val mutableItems = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items = mutableItems.asStateFlow()

    fun load(context: Context) = synchronized(lock) {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, "[]") ?: "[]"

        val restored = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val obj = array.optJSONObject(index) ?: return@mapNotNull null
                val savedStatus = obj.optString("status", "interrupted")
                DownloadItem(
                    id = obj.optString("id"),
                    url = obj.optString("url"),
                    title = obj.optString("title", "Medya"),
                    mode = obj.optString("mode", "video"),
                    quality = obj.optString("quality", "best"),
                    status = if (savedStatus == "running" || savedStatus == "queued") {
                        "interrupted"
                    } else savedStatus,
                    progress = obj.optDouble("progress", 0.0).toFloat(),
                    etaSeconds = obj.optLong("etaSeconds", 0L),
                    detail = obj.optString("detail"),
                    error = obj.optString("error"),
                    fileUri = obj.optString("fileUri"),
                    fileName = obj.optString("fileName"),
                    mimeType = obj.optString("mimeType"),
                    sizeBytes = obj.optLong("sizeBytes", 0L),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())

        mutableItems.value = restored
        persist(context, restored)
    }

    fun upsert(context: Context, item: DownloadItem) = synchronized(lock) {
        val updated = (listOf(item) + mutableItems.value.filterNot { it.id == item.id })
            .sortedByDescending { it.createdAt }
            .take(60)
        mutableItems.value = updated
        persist(context, updated)
    }

    fun clearFinished(context: Context) = synchronized(lock) {
        val updated = mutableItems.value.filter {
            it.status == "queued" || it.status == "running"
        }
        mutableItems.value = updated
        persist(context, updated)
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
