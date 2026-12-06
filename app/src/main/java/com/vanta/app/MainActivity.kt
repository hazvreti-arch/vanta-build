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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.UUID

private val VantaBg = Color(0xFF090A10)
private val VantaPanel = Color(0xFF12141D)
private val VantaPanel2 = Color(0xFF191C28)
private val VantaStroke = Color(0xFF292C3A)
private val VantaPurple = Color(0xFF9A83F7)
private val VantaLavender = Color(0xFFC0B2FF)
private val VantaText = Color(0xFFF2F0F8)
private val VantaMuted = Color(0xFF9697A8)
private val VantaGreen = Color(0xFF78DDB5)
private val VantaRed = Color(0xFFFF7D88)

private enum class VantaTab(val label: String) {
    HOME("ana sayfa"),
    DOWNLOADS("indirmeler"),
    SETTINGS("ayarlar")
}

class MainActivity : ComponentActivity() {
    private var sharedUrl by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedUrl = extractSharedUrl(intent)

        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 6202)
        }

        window.statusBarColor = android.graphics.Color.rgb(9, 10, 16)
        window.navigationBarColor = android.graphics.Color.rgb(9, 10, 16)

        setContent {
            VantaTheme {
                VantaApp(sharedUrl = sharedUrl)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumePendingDownloads()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedUrl = extractSharedUrl(intent)
    }

    private fun resumePendingDownloads() {
        if (VantaDownloadService.serviceActive || !DownloadStore.hasPendingWork()) return

        DownloadStore.requeueInterrupted(this)
        val resume = Intent(this, VantaDownloadService::class.java).apply {
            action = VantaDownloadService.ACTION_RESUME
        }
        runCatching {
            ContextCompat.startForegroundService(this, resume)
        }
    }

    private fun extractSharedUrl(intent: Intent?): String {
        if (intent == null) return ""
        val sharedText = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            else -> intent.dataString.orEmpty()
        }
        return Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
            .find(sharedText)?.value?.trimEnd('.', ',', ')', ']') ?: ""
    }
}

@Composable
private fun VantaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = VantaPurple,
            onPrimary = Color(0xFF100D1B),
            background = VantaBg,
            onBackground = VantaText,
            surface = VantaPanel,
            onSurface = VantaText,
            secondary = VantaGreen,
            error = VantaRed
        ),
        content = content
    )
}

@Composable
private fun VantaApp(sharedUrl: String) {
    val context = LocalContext.current
    val items by DownloadStore.items.collectAsState()
    var url by rememberSaveable { mutableStateOf(sharedUrl) }
    var quality by rememberSaveable { mutableStateOf("best") }
    var mode by rememberSaveable { mutableStateOf("video") }
    var tab by rememberSaveable { mutableStateOf(VantaTab.HOME) }

    LaunchedEffect(sharedUrl) {
        if (sharedUrl.isNotBlank()) url = sharedUrl
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VantaBg)
    ) {
        AmbientBackdrop(Modifier.fillMaxSize())

        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.weight(1f),
                label = "vanta-tabs",
                transitionSpec = {
                    (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 18 }) togetherWith
                        (fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 28 })
                }
            ) { page ->
                when (page) {
                    VantaTab.HOME -> HomeScreen(
                        url = url,
                        onUrlChange = { url = it },
                        mode = mode,
                        onModeChange = { mode = it },
                        quality = quality,
                        onQualityChange = { quality = it },
                        items = items,
                        onPaste = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = clipboard.primaryClip
                            val pasted = if (clip != null && clip.itemCount > 0) {
                                clip.getItemAt(0).coerceToText(context).toString()
                            } else ""
                            if (pasted.isNotBlank()) url = pasted
                            else Toast.makeText(context, "panoda bağlantı yok", Toast.LENGTH_SHORT).show()
                        },
                        onEnqueue = {
                            enqueueDownload(context, url, mode, quality) { url = "" }
                        },
                        onOpenDownloads = { tab = VantaTab.DOWNLOADS }
                    )
                    VantaTab.DOWNLOADS -> DownloadsScreen(
                        items = items,
                        onClear = { DownloadStore.clearFinished(context) },
                        onOpen = { openDownloadedFile(context, it) },
                        onShare = { shareDownloadedFile(context, it) },
                        onRetry = { retryDownload(context, it) }
                    )
                    VantaTab.SETTINGS -> SettingsScreen(items = items)
                }
            }

            VantaNavigationBar(
                selected = tab,
                onSelect = { tab = it }
            )
        }
    }
}

@Composable
private fun AmbientBackdrop(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "ambient")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(7200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient-pulse"
    )

    Canvas(modifier = modifier) {
        val radius = size.minDimension * 0.66f * pulse
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2D9275FF), Color(0x0B9275FF), Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.08f),
                radius = radius
            ),
            radius = radius,
            center = Offset(size.width * 0.92f, size.height * 0.08f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x182D79A9), Color.Transparent),
                center = Offset(size.width * 0.02f, size.height * 0.70f),
                radius = radius * 0.72f
            ),
            radius = radius * 0.72f,
            center = Offset(size.width * 0.02f, size.height * 0.70f)
        )
    }
}

@Composable
private fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    mode: String,
    onModeChange: (String) -> Unit,
    quality: String,
    onQualityChange: (String) -> Unit,
    items: List<DownloadItem>,
    onPaste: () -> Unit,
    onEnqueue: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val activeCount = items.count { it.status == "queued" || it.status == "running" }
    val completedCount = items.count { it.status == "done" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 19.dp, vertical = 17.dp),
        verticalArrangement = Arrangement.spacedBy(21.dp)
    ) {
        VantaHeader()

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(
                "KİŞİSEL MEDYA MERKEZİ",
                color = VantaPurple,
                fontSize = 10.sp,
                letterSpacing = 2.6.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "medyan,\nkontrol sende.",
                color = VantaText,
                fontSize = 37.sp,
                lineHeight = 41.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.3).sp
            )
            Text(
                "bağlantıyı ekle. kaliteyi seç. gerisini VANTA halletsin.",
                color = VantaMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(18.dp, RoundedCornerShape(25.dp), ambientColor = Color(0x229A83F7)),
            shape = RoundedCornerShape(25.dp),
            colors = CardDefaults.cardColors(containerColor = VantaPanel)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF191827), VantaPanel, Color(0xFF111922))
                        )
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color(0xFF29243C)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Link, null, tint = VantaLavender, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("yeni indirme", color = VantaText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("doğrudan cihazında işlenir", color = VantaMuted, fontSize = 10.sp)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x1F78DDB5))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("LOCAL", color = VantaGreen, fontSize = 9.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = url,
                    onValueChange = onUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("medya bağlantısını yapıştır", color = VantaMuted, fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        Icon(
                            Icons.Default.ContentPaste,
                            contentDescription = "panodan yapıştır",
                            tint = VantaLavender,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(19.dp)
                                .clickable(onClick = onPaste)
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VantaPurple,
                        unfocusedBorderColor = VantaStroke,
                        focusedTextColor = VantaText,
                        unfocusedTextColor = VantaText,
                        cursorColor = VantaLavender,
                        focusedContainerColor = Color(0xFF0D0F17),
                        unfocusedContainerColor = Color(0xFF0D0F17)
                    )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFF0D0F17))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ModeChip(
                        text = "video",
                        selected = mode == "video",
                        icon = Icons.Default.VideoLibrary,
                        modifier = Modifier.weight(1f)
                    ) { onModeChange("video") }
                    ModeChip(
                        text = "ses",
                        selected = mode == "audio",
                        icon = Icons.Default.MusicNote,
                        modifier = Modifier.weight(1f)
                    ) { onModeChange("audio") }
                }

                if (mode == "video") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("GÖRÜNTÜ KALİTESİ", color = VantaMuted, fontSize = 9.sp, letterSpacing = 1.5.sp)
                            Text(
                                if (quality == "best") "kaynağın sunduğu en iyi" else "${quality}p ve altı",
                                color = VantaText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        QualityMenu(quality = quality, onQualityChange = onQualityChange)
                    }
                } else {
                    Text(
                        "ses modu · kaynakta bulunan en iyi ses akışı",
                        color = VantaMuted,
                        fontSize = 11.sp
                    )
                }

                Button(
                    onClick = onEnqueue,
                    enabled = url.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(53.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VantaPurple,
                        contentColor = Color(0xFF100D1B),
                        disabledContainerColor = Color(0xFF3A354C),
                        disabledContentColor = Color(0xFFA6A0B5)
                    )
                ) {
                    Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(9.dp))
                    Text("İNDİRME KUYRUĞUNA EKLE", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            StatTile(
                title = "aktif görev",
                value = activeCount.toString(),
                accent = VantaPurple,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                title = "tamamlandı",
                value = completedCount.toString(),
                accent = VantaGreen,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("son hareketler", color = VantaText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("yerel indirme geçmişin", color = VantaMuted, fontSize = 10.sp)
            }
            TextButton(onClick = onOpenDownloads) {
                Text("tümünü gör", color = VantaLavender, fontSize = 11.sp)
            }
        }

        if (items.isEmpty()) {
            EmptyState(
                title = "henüz bir şey indirmedin",
                subtitle = "ilk bağlantını eklediğinde geçmişin burada görünecek"
            )
        } else {
            items.take(2).forEach { item ->
                DownloadCard(
                    item = item,
                    onOpen = {},
                    onShare = {},
                    onRetry = {},
                    compact = true
                )
            }
        }

        Text(
            "VANTA 3.0  ·  DOSYALARIN CİHAZINDA KALIR",
            color = Color(0xFF656779),
            fontSize = 9.sp,
            letterSpacing = 1.4.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        )
    }
}

@Composable
private fun VantaHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(VantaLavender, VantaPurple, Color(0xFF6D5BC2))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("V", color = Color(0xFF100D1B), fontSize = 24.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("VANTA", color = VantaText, fontWeight = FontWeight.Black, fontSize = 18.sp, letterSpacing = 3.sp)
                Text("MEDIA STUDIO", color = VantaMuted, fontSize = 8.sp, letterSpacing = 1.8.sp)
            }
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(0x1F78DDB5))
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(6.dp).background(VantaGreen, CircleShape))
            Spacer(Modifier.width(7.dp))
            Text("CIHAZ İÇİ", color = VantaGreen, fontSize = 9.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ModeChip(
    text: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val background by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) Color(0xFF28223B) else Color.Transparent,
        animationSpec = tween(220),
        label = "mode-bg"
    )
    val foreground by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) VantaLavender else VantaMuted,
        animationSpec = tween(220),
        label = "mode-fg"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = foreground, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(7.dp))
        Text(text, color = foreground, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(11.dp))
                .background(VantaPanel2)
                .clickable { expanded = true }
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Tune, null, tint = VantaLavender, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(7.dp))
            Text(options.firstOrNull { it.first == quality }?.second ?: "en iyi", color = VantaText, fontSize = 11.sp)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = VantaPanel2
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option.second,
                            color = if (option.first == quality) VantaLavender else VantaText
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
private fun StatTile(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = VantaPanel)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = VantaMuted, fontSize = 10.sp)
                Text(value, color = VantaText, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Box(
                Modifier
                    .size(29.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(8.dp).background(accent, CircleShape))
            }
        }
    }
}

@Composable
private fun DownloadsScreen(
    items: List<DownloadItem>,
    onClear: () -> Unit,
    onOpen: (DownloadItem) -> Unit,
    onShare: (DownloadItem) -> Unit,
    onRetry: (DownloadItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 19.dp, vertical = 17.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        VantaHeader()
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("KÜTÜPHANE", color = VantaPurple, fontSize = 10.sp, letterSpacing = 2.5.sp, fontWeight = FontWeight.Bold)
            Text("indirmelerin.", color = VantaText, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold)
            Text("işlem durumu ve tamamlanan dosyaların burada.", color = VantaMuted, fontSize = 12.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${items.size} kayıt", color = VantaMuted, fontSize = 11.sp)
            TextButton(onClick = onClear, enabled = items.any { it.status == "done" || it.status == "error" }) {
                Text("tamamlananları temizle", color = VantaLavender, fontSize = 10.sp)
            }
        }

        if (items.isEmpty()) {
            EmptyState(
                title = "kütüphane boş",
                subtitle = "indirme yaptığında dosyaların ve durumları burada listelenir"
            )
        } else {
            items.forEach { item ->
                DownloadCard(
                    item = item,
                    onOpen = { onOpen(item) },
                    onShare = { onShare(item) },
                    onRetry = { onRetry(item) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DownloadCard(
    item: DownloadItem,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    compact: Boolean = false
) {
    val statusColor = when (item.status) {
        "done" -> VantaGreen
        "error" -> VantaRed
        "interrupted" -> Color(0xFFFFC078)
        else -> VantaPurple
    }
    val statusText = when (item.status) {
        "queued" -> "kuyrukta"
        "running" -> "indiriliyor"
        "done" -> "tamamlandı"
        "error" -> "hata"
        "interrupted" -> "devam edecek"
        else -> item.status
    }
    val animatedProgress by animateFloatAsState(
        targetValue = (item.progress / 100f).coerceIn(0f, 1f),
        animationSpec = tween(450),
        label = "download-progress"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(tween(260)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VantaPanel)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(statusColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (item.status) {
                            "done" -> Icons.Default.CheckCircle
                            "error", "interrupted" -> Icons.Default.ErrorOutline
                            else -> Icons.Default.Download
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        item.fileName.ifBlank { item.title },
                        color = VantaText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(statusText, color = statusColor, fontSize = 10.sp)
                }
                if (item.status == "running") {
                    Text("${item.progress.toInt()}%", color = VantaLavender, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (item.status == "running" || item.status == "queued") {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = VantaPurple,
                    trackColor = VantaPanel2
                )
                Text(
                    if (item.status == "queued") "sıradaki görev"
                    else item.detail.ifBlank { "cihazında işleniyor" },
                    color = VantaMuted,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (item.status == "interrupted") {
                Text(
                    "indirme kesildi · son kayıtlı aşama: ${item.detail.ifBlank { "bilinmiyor" }}",
                    color = Color(0xFFFFC078),
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }

            if (item.error.isNotBlank()) {
                Text(
                    item.error,
                    color = VantaRed,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }

            if (item.status == "done") {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActionPill("aç", onOpen, Icons.Default.OpenInNew)
                    ActionPill("paylaş", onShare, Icons.Default.Share)
                }
            } else if (item.status == "error" || item.status == "interrupted") {
                ActionPill("yeniden dene", onRetry, Icons.Default.Download)
            }

            if (!compact && item.sizeBytes > 0L) {
                Text(
                    formatBytes(item.sizeBytes) + "  ·  Downloads/VANTA",
                    color = Color(0xFF737587),
                    fontSize = 9.sp
                )
            }
        }
    }
}

@Composable
private fun ActionPill(
    title: String,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(VantaPanel2)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = VantaLavender, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(6.dp))
        Text(title, color = VantaLavender, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsScreen(items: List<DownloadItem>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 19.dp, vertical = 17.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        VantaHeader()
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("TERCİHLER", color = VantaPurple, fontSize = 10.sp, letterSpacing = 2.5.sp, fontWeight = FontWeight.Bold)
            Text("sade. hızlı. yerel.", color = VantaText, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
            Text("uygulamanın çalışma bilgileri", color = VantaMuted, fontSize = 12.sp)
        }

        SettingsTile(
            icon = Icons.Default.FolderOpen,
            title = "kayıt konumu",
            value = "Downloads / VANTA"
        )
        SettingsTile(
            icon = Icons.Default.Download,
            title = "indirme motoru",
            value = "cihaz üzerinde · arka plan kuyruğu"
        )
        SettingsTile(
            icon = Icons.Default.History,
            title = "yerel geçmiş",
            value = "${items.size} kayıt · yalnızca bu cihazda"
        )
        SettingsTile(
            icon = Icons.Default.AutoAwesome,
            title = "arayüz",
            value = "VANTA 3.1 · tek akış indirme"
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF171925))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("bilmen gereken", color = VantaText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    "indirmeler telefonunda işlenir; render sunucusu kullanılmaz. kaynak sitelerin erişim kuralları ve desteklediği formatlar değişebilir. internet bağlantısı gerekir.",
                    color = VantaMuted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VantaPanel)
            .border(1.dp, VantaStroke, RoundedCornerShape(16.dp))
            .padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = VantaLavender, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = VantaText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = VantaMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(VantaPanel)
            .border(1.dp, VantaStroke, RoundedCornerShape(18.dp))
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Color(0xFF29233D)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Download, null, tint = VantaLavender, modifier = Modifier.size(23.dp))
        }
        Text(title, color = VantaText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text(subtitle, color = VantaMuted, fontSize = 10.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun VantaNavigationBar(
    selected: VantaTab,
    onSelect: (VantaTab) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xF20F1119),
        tonalElevation = 0.dp,
        shadowElevation = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 9.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavigationItem(VantaTab.HOME, selected == VantaTab.HOME, Icons.Default.Home) { onSelect(VantaTab.HOME) }
            NavigationItem(VantaTab.DOWNLOADS, selected == VantaTab.DOWNLOADS, Icons.Default.History) { onSelect(VantaTab.DOWNLOADS) }
            NavigationItem(VantaTab.SETTINGS, selected == VantaTab.SETTINGS, Icons.Default.Settings) { onSelect(VantaTab.SETTINGS) }
        }
    }
}

@Composable
private fun NavigationItem(
    tab: VantaTab,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val tint by androidx.compose.animation.animateColorAsState(
        if (selected) VantaLavender else VantaMuted,
        tween(220),
        label = "nav-tint"
    )
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 19.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        Text(tab.label, color = tint, fontSize = 9.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

private fun enqueueDownload(
    context: Context,
    rawUrl: String,
    mode: String,
    quality: String,
    onAdded: () -> Unit
) {
    val clean = rawUrl.trim()
    val parsed = runCatching { Uri.parse(clean) }.getOrNull()
    if (
        parsed == null ||
        parsed.scheme !in listOf("http", "https") ||
        parsed.host.isNullOrBlank()
    ) {
        Toast.makeText(context, "geçerli bir bağlantı gir", Toast.LENGTH_SHORT).show()
        return
    }

    val id = UUID.randomUUID().toString()
    val item = DownloadItem(
        id = id,
        url = clean,
        title = parsed.host ?: "medya",
        mode = mode,
        quality = quality,
        status = "queued",
        detail = "kuyruğa eklendi"
    )
    DownloadStore.upsert(context, item)

    val serviceIntent = Intent(context, VantaDownloadService::class.java).apply {
        action = VantaDownloadService.ACTION_ENQUEUE
        putExtra(VantaDownloadService.EXTRA_ID, id)
        putExtra(VantaDownloadService.EXTRA_URL, clean)
        putExtra(VantaDownloadService.EXTRA_MODE, mode)
        putExtra(VantaDownloadService.EXTRA_QUALITY, quality)
    }

    runCatching {
        ContextCompat.startForegroundService(context, serviceIntent)
        onAdded()
        Toast.makeText(context, "indirme kuyruğa eklendi", Toast.LENGTH_SHORT).show()
    }.onFailure { error ->
        DownloadStore.upsert(
            context,
            item.copy(status = "error", error = error.message ?: "indirme servisi başlatılamadı")
        )
        Toast.makeText(context, "indirme başlatılamadı", Toast.LENGTH_LONG).show()
    }
}

private fun retryDownload(context: Context, item: DownloadItem) {
    // Keep the task ID so yt-dlp can reuse its .part files.
    val retry = item.copy(
        status = "queued",
        error = "",
        detail = "kaldığı yerden devam etmeye hazırlanıyor"
    )
    DownloadStore.upsert(context, retry)

    val intent = Intent(context, VantaDownloadService::class.java).apply {
        action = VantaDownloadService.ACTION_ENQUEUE
        putExtra(VantaDownloadService.EXTRA_ID, retry.id)
        putExtra(VantaDownloadService.EXTRA_URL, retry.url)
        putExtra(VantaDownloadService.EXTRA_MODE, retry.mode)
        putExtra(VantaDownloadService.EXTRA_QUALITY, retry.quality)
    }
    runCatching {
        ContextCompat.startForegroundService(context, intent)
    }.onFailure {
        DownloadStore.upsert(context, retry.copy(status = "error", error = "servis başlatılamadı"))
    }
}

private fun openDownloadedFile(context: Context, item: DownloadItem) {
    if (item.fileUri.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(item.fileUri), item.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "dosya açılamadı", Toast.LENGTH_SHORT).show()
    }
}

private fun shareDownloadedFile(context: Context, item: DownloadItem) {
    if (item.fileUri.isBlank()) return
    runCatching {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, Uri.parse(item.fileUri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "VANTA ile paylaş"))
    }.onFailure {
        Toast.makeText(context, "paylaşım açılamadı", Toast.LENGTH_SHORT).show()
    }
}

private fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format("%.2f GB", mb / 1024.0)
    } else {
        String.format("%.1f MB", mb)
    }
}
