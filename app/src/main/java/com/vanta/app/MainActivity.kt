package com.vanta.app

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.UUID

private val Ink = Color(0xFF08090E)
private val Panel = Color(0xFF12141D)
private val PanelSoft = Color(0xFF191B27)
private val Accent = Color(0xFF9D83FF)
private val Muted = Color(0xFF9698A9)
private val Good = Color(0xFF6DDEAE)
private val Danger = Color(0xFFFF777F)

class MainActivity : ComponentActivity() {
    private var sharedUrl by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedUrl = extractSharedUrl(intent)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 6202)
        }

        window.statusBarColor = android.graphics.Color.rgb(8, 9, 14)
        window.navigationBarColor = android.graphics.Color.rgb(8, 9, 14)

        setContent {
            VantaTheme {
                VantaHome(sharedUrl = sharedUrl)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedUrl = extractSharedUrl(intent)
    }

    private fun extractSharedUrl(intent: Intent?): String {
        if (intent == null) return ""
        val sharedText = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            else -> intent.dataString.orEmpty()
        }
        return Regex("""https?://\\S+""", RegexOption.IGNORE_CASE)
            .find(sharedText)?.value?.trimEnd('.', ',', ')', ']') ?: ""
    }
}

@Composable
private fun VantaTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Accent,
        onPrimary = Color(0xFF100D1B),
        background = Ink,
        onBackground = Color(0xFFF4F3FA),
        surface = Panel,
        onSurface = Color(0xFFF4F3FA),
        secondary = Good,
        error = Danger
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun VantaHome(sharedUrl: String) {
    val context = LocalContext.current
    val items by DownloadStore.items.collectAsState()
    var url by rememberSaveable { mutableStateOf(sharedUrl) }
    var quality by rememberSaveable { mutableStateOf("best") }
    var mode by rememberSaveable { mutableStateOf("video") }

    LaunchedEffect(sharedUrl) {
        if (sharedUrl.isNotBlank()) url = sharedUrl
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(35.dp)
                            .background(Accent, RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("V", color = Ink, fontWeight = FontWeight.Black, fontSize = 22.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "VANTA",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 23.sp,
                        letterSpacing = 4.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(7.dp).background(Good, CircleShape))
                    Text(
                        "LOCAL ENGINE",
                        color = Muted,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    "MEDIA DOWNLOADER",
                    color = Accent,
                    fontSize = 10.sp,
                    letterSpacing = 3.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "medyanı özgürleştir.",
                    color = Color.White,
                    fontSize = 34.sp,
                    lineHeight = 39.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "bağlantıyı ekle, kaliteyi seç, telefonuna kaydet.",
                    color = Muted,
                    fontSize = 13.sp
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Panel)
            ) {
                Column(
                    modifier = Modifier.padding(17.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Link, null, tint = Accent, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "YENİ İNDİRME",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                    }

                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("video bağlantısını yapıştır", color = Muted) },
                        singleLine = true,
                        shape = RoundedCornerShape(13.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = Color(0xFF303342),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Accent
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ModeButton(
                            title = "video",
                            selected = mode == "video",
                            modifier = Modifier.weight(1f)
                        ) { mode = "video" }
                        Spacer(Modifier.width(9.dp))
                        ModeButton(
                            title = "ses",
                            selected = mode == "audio",
                            modifier = Modifier.weight(1f)
                        ) { mode = "audio" }
                    }

                    if (mode == "video") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("KALİTE", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                                Text(
                                    if (quality == "best") "en iyi mevcut" else quality + "p ve altı",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            QualityMenu(quality = quality, onQualityChange = { quality = it })
                        }
                    } else {
                        Text(
                            "ses kalitesi kaynakta bulunan en iyi akış",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }

                    Button(
                        onClick = {
                            val clean = url.trim()
                            val parsed = runCatching { Uri.parse(clean) }.getOrNull()
                            if (parsed == null ||
                                parsed.scheme !in listOf("http", "https") ||
                                parsed.host.isNullOrBlank()
                            ) {
                                Toast.makeText(context, "geçerli bir bağlantı gir", Toast.LENGTH_SHORT).show()
                            } else {
                                val id = UUID.randomUUID().toString()
                                val item = DownloadItem(
                                    id = id,
                                    url = clean,
                                    title = parsed.host ?: "Medya",
                                    mode = mode,
                                    quality = quality,
                                    status = "queued"
                                )
                                DownloadStore.upsert(context, item)
                                val serviceIntent = Intent(context, VantaDownloadService::class.java).apply {
                                    action = VantaDownloadService.ACTION_ENQUEUE
                                    putExtra(VantaDownloadService.EXTRA_ID, id)
                                    putExtra(VantaDownloadService.EXTRA_URL, clean)
                                    putExtra(VantaDownloadService.EXTRA_MODE, mode)
                                    putExtra(VantaDownloadService.EXTRA_QUALITY, quality)
                                }
                                try {
                                    ContextCompat.startForegroundService(context, serviceIntent)
                                    url = ""
                                    Toast.makeText(context, "görev yerel kuyruğa eklendi", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    DownloadStore.upsert(
                                        context,
                                        item.copy(status = "error", error = "İndirme servisi başlatılamadı: " + e.message)
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        enabled = url.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent,
                            contentColor = Ink,
                            disabledContainerColor = Color(0xFF4B4564),
                            disabledContentColor = Color(0xFFBDB7CE)
                        )
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(9.dp))
                        Text("SIRAYA EKLE", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    }

                    TextButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = clipboard.primaryClip
                            val text = if (clip != null && clip.itemCount > 0) {
                                clip.getItemAt(0).coerceToText(context).toString()
                            } else ""
                            if (text.isNotBlank()) {
                                url = text
                            } else {
                                Toast.makeText(context, "panoda bağlantı bulunamadı", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(
                            Icons.Default.ContentPaste,
                            null,
                            modifier = Modifier.size(15.dp),
                            tint = Accent
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("panodan yapıştır", color = Accent, fontSize = 12.sp)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, null, tint = Accent, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("kuyruk ve geçmiş", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                TextButton(onClick = { DownloadStore.clearFinished(context) }) {
                    Text("temizle", color = Muted, fontSize = 11.sp)
                }
            }

            if (items.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(17.dp),
                    colors = CardDefaults.cardColors(containerColor = Panel)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Icon(Icons.Default.Download, null, tint = Muted, modifier = Modifier.size(27.dp))
                        Text("henüz indirme yok", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("eklediğin bağlantılar burada görünecek", color = Muted, fontSize = 12.sp)
                    }
                }
            } else {
                items.take(20).forEach { item ->
                    DownloadCard(
                        item = item,
                        onOpen = {
                            if (item.fileUri.isNotBlank()) {
                                runCatching {
                                    val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(
                                            Uri.parse(item.fileUri),
                                            item.mimeType.ifBlank { "*/*" }
                                        )
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(openIntent)
                                }.onFailure {
                                    Toast.makeText(context, "dosya açılamadı", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onShare = {
                            if (item.fileUri.isNotBlank()) {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = item.mimeType.ifBlank { "*/*" }
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(item.fileUri))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "VANTA ile paylaş"))
                            }
                        },
                        onRetry = {
                            val retryId = UUID.randomUUID().toString()
                            val retry = item.copy(
                                id = retryId,
                                status = "queued",
                                progress = 0f,
                                etaSeconds = 0,
                                detail = "",
                                error = "",
                                fileUri = "",
                                fileName = "",
                                sizeBytes = 0L,
                                createdAt = System.currentTimeMillis()
                            )
                            DownloadStore.upsert(context, retry)
                            val retryIntent = Intent(context, VantaDownloadService::class.java).apply {
                                action = VantaDownloadService.ACTION_ENQUEUE
                                putExtra(VantaDownloadService.EXTRA_ID, retry.id)
                                putExtra(VantaDownloadService.EXTRA_URL, retry.url)
                                putExtra(VantaDownloadService.EXTRA_MODE, retry.mode)
                                putExtra(VantaDownloadService.EXTRA_QUALITY, retry.quality)
                            }
                            runCatching {
                                ContextCompat.startForegroundService(context, retryIntent)
                            }.onFailure {
                                DownloadStore.upsert(
                                    context,
                                    retry.copy(status = "error", error = "Servis başlatılamadı.")
                                )
                            }
                        }
                    )
                }
            }

            Text(
                "indirmeler cihazında işlenir · render bağlantısı yok",
                color = Muted,
                fontSize = 10.sp,
                letterSpacing = .4.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun ModeButton(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(11.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) PanelSoft else Color(0xFF0D0F16),
            contentColor = if (selected) Accent else Muted
        )
    ) {
        Text(title, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun QualityMenu(quality: String, onQualityChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        "best" to "en iyi",
        "2160" to "2160p",
        "1440" to "1440p",
        "1080" to "1080p",
        "720" to "720p",
        "480" to "480p",
        "360" to "360p"
    )
    Box {
        Button(
            onClick = { expanded = true },
            shape = RoundedCornerShape(11.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PanelSoft,
                contentColor = Color.White
            )
        ) {
            Text(options.firstOrNull { it.first == quality }?.second ?: "en iyi")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = PanelSoft
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option.second,
                            color = if (option.first == quality) Accent else Color.White
                        )
                    },
                    onClick = {
                        onQualityChange(option.first)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DownloadCard(
    item: DownloadItem,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit
) {
    val statusColor = when (item.status) {
        "done" -> Good
        "error", "interrupted" -> Danger
        else -> Accent
    }
    val statusText = when (item.status) {
        "queued" -> "kuyrukta"
        "running" -> "indiriliyor"
        "done" -> "tamamlandı"
        "error" -> "hata"
        "interrupted" -> "kesildi"
        else -> item.status
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (item.status == "done") Icons.Default.CheckCircle
                    else if (item.status == "error" || item.status == "interrupted") Icons.Default.ErrorOutline
                    else Icons.Default.Download,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    item.fileName.ifBlank { item.title },
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Text(statusText, color = statusColor, fontSize = 10.sp)
            }

            if (item.status == "running" || item.status == "queued") {
                LinearProgressIndicator(
                    progress = { (item.progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    color = Accent,
                    trackColor = PanelSoft
                )
                Text(
                    if (item.status == "queued") "sıradaki görev"
                    else "${item.progress.toInt()}% · " +
                        if (item.etaSeconds > 0) "yaklaşık ${item.etaSeconds} sn" else "işleniyor",
                    color = Muted,
                    fontSize = 11.sp
                )
            }

            if (item.error.isNotBlank()) {
                Text(item.error, color = Danger, fontSize = 11.sp)
            }

            if (item.status == "done") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onOpen) {
                        Icon(Icons.Default.OpenInNew, null, tint = Accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("aç", color = Accent)
                    }
                    TextButton(onClick = onShare) {
                        Icon(Icons.Default.Share, null, tint = Muted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("paylaş", color = Muted)
                    }
                }
            } else if (item.status == "error" || item.status == "interrupted") {
                TextButton(onClick = onRetry) {
                    Text("yeniden dene", color = Accent)
                }
            } else if (item.detail.isNotBlank()) {
                Text(
                    item.detail,
                    color = Muted,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
