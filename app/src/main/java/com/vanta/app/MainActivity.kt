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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import java.util.UUID

/* ───────────────────────────── Design tokens ───────────────────────────── */

private object Vanta {
    val Bg = Color(0xFF08090E)
    val Surface = Color(0xFF11131B)
    val SurfaceHigh = Color(0xFF191C28)
    val SurfaceInset = Color(0xFF0C0E15)
    val Line = Color(0xFF282C3C)
    val LineSoft = Color(0xFF1C1F2B)

    val Accent = Color(0xFF9A83F7)
    val AccentSoft = Color(0xFFC0B2FF)
    val AccentDeep = Color(0xFF6D5BC2)
    val AccentTint = Color(0xFF241F3A)

    val Text = Color(0xFFF2F0F8)
    val Muted = Color(0xFF9395A8)

    val Green = Color(0xFF78DDB5)
    val Red = Color(0xFFFF7D88)
    val Amber = Color(0xFFFFC078)

    val OnAccent = Color(0xFF100D1B)
}

private val ScreenPad = 20.dp
private val MaxContentWidth = 640.dp
private val NavBarHeight = 64.dp

private val QualityOptions = listOf(
    "best" to "en iyi",
    "2160" to "2160p",
    "1440" to "1440p",
    "1080" to "1080p",
    "720" to "720p",
    "480" to "480p",
    "360" to "360p"
)

private enum class VantaTab(val label: String, val icon: ImageVector) {
    HOME("ana sayfa", Icons.Rounded.Home),
    DOWNLOADS("indirmeler", Icons.Rounded.Download),
    SETTINGS("ayarlar", Icons.Rounded.Settings)
}

private enum class DownloadFilter(val label: String) {
    ALL("tümü"),
    ACTIVE("aktif"),
    DONE("biten"),
    ISSUES("sorunlu");

    fun matches(status: String): Boolean = when (this) {
        ALL -> true
        ACTIVE -> status == "queued" || status == "running"
        DONE -> status == "done"
        ISSUES -> status == "error" || status == "interrupted"
    }
}

private data class StatusStyle(val color: Color, val label: String, val icon: ImageVector)

private data class HomeSummary(
    val activeCount: Int,
    val completedCount: Int,
    val totalBytes: Long,
    val spotlight: DownloadItem?,
    val recent: List<DownloadItem>
)

private fun statusStyle(status: String): StatusStyle = when (status) {
    "done" -> StatusStyle(Vanta.Green, "tamamlandı", Icons.Rounded.CheckCircle)
    "error" -> StatusStyle(Vanta.Red, "hata", Icons.Rounded.ErrorOutline)
    "interrupted" -> StatusStyle(Vanta.Amber, "devam edecek", Icons.Rounded.Pause)
    "queued" -> StatusStyle(Vanta.Accent, "kuyrukta", Icons.Rounded.Schedule)
    "running" -> StatusStyle(Vanta.Accent, "indiriliyor", Icons.Rounded.Download)
    else -> StatusStyle(Vanta.Muted, status, Icons.Rounded.Download)
}

/* ───────────────────────────── Activity ───────────────────────────── */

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

        // Edge-to-edge: system bars are transparent, insets are handled in Compose.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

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
    val selectionColors = remember {
        TextSelectionColors(
            handleColor = Vanta.Accent,
            backgroundColor = Vanta.Accent.copy(alpha = 0.32f)
        )
    }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Vanta.Accent,
            onPrimary = Vanta.OnAccent,
            background = Vanta.Bg,
            onBackground = Vanta.Text,
            surface = Vanta.Surface,
            onSurface = Vanta.Text,
            secondary = Vanta.Green,
            error = Vanta.Red
        )
    ) {
        CompositionLocalProvider(
            LocalTextSelectionColors provides selectionColors,
            content = content
        )
    }
}

/* ───────────────────────────── App shell ───────────────────────────── */

@Composable
private fun VantaApp(sharedUrl: String) {
    val context = LocalContext.current
    val summary by DownloadStore.summary.collectAsStateWithLifecycle()
    var url by rememberSaveable { mutableStateOf(sharedUrl) }
    var quality by rememberSaveable { mutableStateOf("best") }
    var mode by rememberSaveable { mutableStateOf("video") }
    var tab by rememberSaveable { mutableStateOf(VantaTab.HOME) }
    var filter by rememberSaveable { mutableStateOf(DownloadFilter.ALL) }

    LaunchedEffect(sharedUrl) {
        if (sharedUrl.isNotBlank()) url = sharedUrl
    }

    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomSpace = if (imeVisible) 28.dp else NavBarHeight + navInset + 44.dp
    val activeCount = summary.activeCount

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Vanta.Bg)
    ) {
        AmbientBackdrop(Modifier.fillMaxSize())

        AnimatedContent(
            targetState = tab,
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .imePadding(),
            transitionSpec = {
                val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (fadeIn(tween(280, delayMillis = 60)) +
                    slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 14 * dir }) togetherWith
                    (fadeOut(tween(160)) +
                        slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 14 * dir })
            },
            label = "vanta-tabs"
        ) { page ->
            when (page) {
                VantaTab.HOME -> HomeScreen(
                    url = url,
                    onUrlChange = { url = it },
                    mode = mode,
                    onModeChange = { mode = it },
                    quality = quality,
                    onQualityChange = { quality = it },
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
                    onOpenDownloads = { tab = VantaTab.DOWNLOADS },
                    onOpen = { openDownloadedFile(context, it) },
                    onShare = { shareDownloadedFile(context, it) },
                    onRetry = { retryDownload(context, it) },
                    bottomSpace = bottomSpace
                )

                VantaTab.DOWNLOADS -> DownloadsScreen(
                    filter = filter,
                    onFilterChange = { filter = it },
                    onClear = { DownloadStore.clearFinished(context) },
                    onOpen = { openDownloadedFile(context, it) },
                    onShare = { shareDownloadedFile(context, it) },
                    onRetry = { retryDownload(context, it) },
                    onAddNew = { tab = VantaTab.HOME },
                    bottomSpace = bottomSpace
                )

                VantaTab.SETTINGS -> SettingsScreen(
                    itemCount = summary.itemCount,
                    bottomSpace = bottomSpace
                )
            }
        }

        AnimatedVisibility(
            visible = !imeVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 2 },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { it / 2 }
        ) {
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Vanta.Bg.copy(alpha = 0.94f))
                            )
                        )
                )
                VantaNavigationBar(
                    selected = tab,
                    hasActive = activeCount > 0,
                    onSelect = { tab = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = ScreenPad, end = ScreenPad, top = 32.dp, bottom = 12.dp)
                        .widthIn(max = 420.dp)
                )
            }
        }
    }
}

@Composable
private fun AmbientBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension * 0.7f
        val topRight = Offset(size.width * 0.92f, size.height * 0.06f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2D9275FF), Color(0x0B9275FF), Color.Transparent),
                center = topRight,
                radius = radius
            ),
            radius = radius,
            center = topRight
        )
        val bottomLeft = Offset(size.width * 0.02f, size.height * 0.72f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x182D79A9), Color.Transparent),
                center = bottomLeft,
                radius = radius * 0.72f
            ),
            radius = radius * 0.72f,
            center = bottomLeft
        )
    }
}

/* ───────────────────────────── Navigation ───────────────────────────── */

@Composable
private fun VantaNavigationBar(
    selected: VantaTab,
    hasActive: Boolean,
    onSelect: (VantaTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 22.dp,
                shape = shape,
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(shape)
            .background(Vanta.Surface.copy(alpha = 0.97f))
            .border(1.dp, Vanta.Line, shape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VantaTab.values().forEach { tab ->
            val isSelected = tab == selected
            val weight by animateFloatAsState(
                targetValue = if (isSelected) 1.9f else 1f,
                animationSpec = tween(300, easing = FastOutSlowInEasing),
                label = "nav-weight"
            )
            NavItem(
                tab = tab,
                selected = isSelected,
                showBadge = tab == VantaTab.DOWNLOADS && hasActive,
                modifier = Modifier.weight(weight),
                onClick = { onSelect(tab) }
            )
        }
    }
}

@Composable
private fun NavItem(
    tab: VantaTab,
    selected: Boolean,
    showBadge: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val background by animateColorAsState(
        targetValue = if (selected) Vanta.AccentTint else Color.Transparent,
        animationSpec = tween(240),
        label = "nav-bg"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) Vanta.AccentSoft else Vanta.Muted,
        animationSpec = tween(240),
        label = "nav-tint"
    )
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(background)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
            if (showBadge) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-2).dp)
                        .size(10.dp)
                        .background(Vanta.Surface, CircleShape)
                        .padding(2.dp)
                        .background(Vanta.Accent, CircleShape)
                )
            }
        }
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(200)) + expandHorizontally(tween(260)),
            exit = fadeOut(tween(100)) + shrinkHorizontally(tween(200))
        ) {
            Text(
                text = tab.label,
                color = tint,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/* ───────────────────────────── Shared layout pieces ───────────────────────────── */

@Composable
private fun ScreenScaffold(
    bottomSpace: Dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(start = ScreenPad, end = ScreenPad, top = top + 12.dp, bottom = bottomSpace),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            content = content
        )
    }
}

@Composable
private fun VantaMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Vanta.AccentSoft, Vanta.Accent, Vanta.AccentDeep),
                start = Offset.Zero,
                end = Offset(w, w)
            ),
            cornerRadius = CornerRadius(w * 0.32f, w * 0.32f)
        )
        val path = Path().apply {
            moveTo(w * 0.27f, w * 0.31f)
            lineTo(w * 0.50f, w * 0.70f)
            lineTo(w * 0.73f, w * 0.31f)
        }
        drawPath(
            path = path,
            color = Vanta.OnAccent,
            style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun VantaTopBar() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VantaMark(Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "VANTA",
                color = Vanta.Text,
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                letterSpacing = 3.sp
            )
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Vanta.Green.copy(alpha = 0.12f))
                .border(1.dp, Vanta.Green.copy(alpha = 0.22f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(Vanta.Green, CircleShape)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                "cihaz içi",
                color = Vanta.Green,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String, titleSize: Int = 32) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            color = Vanta.Text,
            fontSize = titleSize.sp,
            lineHeight = (titleSize + 4).sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1).sp
        )
        Text(
            subtitle,
            color = Vanta.Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Vanta.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Vanta.Muted, fontSize = 13.sp)
        }
        if (actionLabel != null && onAction != null) {
            Text(
                actionLabel,
                color = Vanta.AccentSoft,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun ActionButton(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    val shape = RoundedCornerShape(15.dp)
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(if (filled) Vanta.AccentTint else Color.Transparent)
            .border(1.dp, if (filled) Vanta.Accent.copy(alpha = 0.4f) else Vanta.Line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (filled) Vanta.AccentSoft else Vanta.Text,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            color = if (filled) Vanta.AccentSoft else Vanta.Text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Vanta.Surface)
            .border(1.dp, Vanta.LineSoft, shape)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Vanta.Accent.copy(alpha = 0.28f), Vanta.Accent.copy(alpha = 0.05f))
                    )
                )
                .border(1.dp, Vanta.Accent.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Vanta.AccentSoft, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            title,
            color = Vanta.Text,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            subtitle,
            color = Vanta.Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            ActionButton(actionLabel, Icons.Rounded.Download, onAction, filled = true)
        }
    }
}

/* ───────────────────────────── Home ───────────────────────────── */

@Composable
private fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    mode: String,
    onModeChange: (String) -> Unit,
    quality: String,
    onQualityChange: (String) -> Unit,
    onPaste: () -> Unit,
    onEnqueue: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpen: (DownloadItem) -> Unit,
    onShare: (DownloadItem) -> Unit,
    onRetry: (DownloadItem) -> Unit,
    bottomSpace: Dp
) {
    val items by DownloadStore.items.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    val homeSummary = remember(items) {
        val spotlight = items.firstOrNull { it.status == "running" }
        HomeSummary(
            activeCount = items.count { it.status == "queued" || it.status == "running" },
            completedCount = items.count { it.status == "done" },
            totalBytes = items.asSequence()
                .filter { it.status == "done" }
                .sumOf { it.sizeBytes },
            spotlight = spotlight,
            recent = items.filterNot { it.id == spotlight?.id }.take(3)
        )
    }
    val activeCount = homeSummary.activeCount
    val completedCount = homeSummary.completedCount
    val totalBytes = homeSummary.totalBytes
    val spotlight = homeSummary.spotlight
    val recent = homeSummary.recent

    val submit: () -> Unit = {
        if (url.isNotBlank()) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            focusManager.clearFocus()
            onEnqueue()
        }
    }

    ScreenScaffold(bottomSpace) {
        VantaTopBar()

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "medyan,\nkontrol sende.",
                color = Vanta.Text,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.4).sp
            )
            Text(
                "bağlantıyı ekle, kaliteyi seç, gerisini VANTA halletsin.",
                color = Vanta.Muted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }

        DownloadComposer(
            url = url,
            onUrlChange = onUrlChange,
            mode = mode,
            onModeChange = onModeChange,
            quality = quality,
            onQualityChange = onQualityChange,
            onPaste = onPaste,
            onSubmit = submit
        )

        StatsStrip(
            active = activeCount,
            completed = completedCount,
            totalBytes = totalBytes
        )

        AnimatedVisibility(
            visible = spotlight != null,
            enter = fadeIn(tween(240)) + expandVertically(tween(280)),
            exit = fadeOut(tween(160)) + shrinkVertically(tween(220))
        ) {
            if (spotlight != null) ActiveSpotlight(spotlight)
        }

        if (items.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionHeader("son hareketler", "yerel indirme geçmişin")
                EmptyState(
                    icon = Icons.Rounded.Download,
                    title = "henüz bir şey indirmedin",
                    subtitle = "ilk bağlantını eklediğinde geçmişin burada görünecek"
                )
            }
        } else if (recent.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "son hareketler",
                    subtitle = "yerel indirme geçmişin",
                    actionLabel = "tümünü gör",
                    onAction = onOpenDownloads
                )
                recent.forEach { entry ->
                    DownloadCard(
                        item = entry,
                        onOpen = { onOpen(entry) },
                        onShare = { onShare(entry) },
                        onRetry = { onRetry(entry) },
                        compact = true
                    )
                }
            }
        }

        Text(
            "VANTA 3.8.2 · dosyaların cihazında kalır",
            color = Vanta.Muted.copy(alpha = 0.7f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        )
    }
}

@Composable
private fun DownloadComposer(
    url: String,
    onUrlChange: (String) -> Unit,
    mode: String,
    onModeChange: (String) -> Unit,
    quality: String,
    onQualityChange: (String) -> Unit,
    onPaste: () -> Unit,
    onSubmit: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    val host = remember(url) { validHost(url) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 24.dp,
                shape = shape,
                ambientColor = Vanta.Accent.copy(alpha = 0.25f),
                spotColor = Vanta.Accent.copy(alpha = 0.25f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1B1A2B), Vanta.Surface, Color(0xFF111A22))
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(Vanta.Accent.copy(alpha = 0.5f), Vanta.Line, Vanta.Line)
                ),
                shape
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("yeni indirme", color = Vanta.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("doğrudan cihazında işlenir", color = Vanta.Muted, fontSize = 13.sp)
        }

        Column {
            UrlField(
                value = url,
                onValueChange = onUrlChange,
                onPaste = onPaste,
                onSubmit = onSubmit
            )
            AnimatedVisibility(
                visible = url.isNotBlank(),
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (host != null) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (host != null) Vanta.Green else Vanta.Amber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (host != null) "$host bağlantısı hazır" else "http veya https ile başlayan bir bağlantı gir",
                        color = if (host != null) Vanta.Green else Vanta.Amber,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        ModeSwitch(mode = mode, onModeChange = onModeChange)

        Column(modifier = Modifier.animateContentSize(tween(260))) {
            if (mode == "video") {
                QualitySelector(quality = quality, onQualityChange = onQualityChange)
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Vanta.AccentSoft,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "ses modu · kaynakta bulunan en iyi ses akışı",
                        color = Vanta.Muted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        PrimaryButton(
            text = "indirme kuyruğuna ekle",
            icon = Icons.Rounded.Download,
            enabled = url.isNotBlank(),
            onClick = onSubmit
        )
    }
}

@Composable
private fun UrlField(
    value: String,
    onValueChange: (String) -> Unit,
    onPaste: () -> Unit,
    onSubmit: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) Vanta.Accent else Vanta.Line,
        animationSpec = tween(200),
        label = "url-border"
    )
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(Vanta.SurfaceInset)
            .border(1.dp, borderColor, shape)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Link,
            contentDescription = null,
            tint = if (focused) Vanta.AccentSoft else Vanta.Muted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    "medya bağlantısını yapıştır",
                    color = Vanta.Muted,
                    fontSize = 15.sp,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Vanta.Text, fontSize = 15.sp),
                cursorBrush = SolidColor(Vanta.AccentSoft),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        AnimatedContent(
            targetState = value.isNotEmpty(),
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
            label = "url-trailing"
        ) { hasText ->
            if (hasText) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onValueChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "temizle",
                        tint = Vanta.Muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Vanta.AccentTint)
                        .clickable(role = Role.Button, onClick = onPaste)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = Vanta.AccentSoft,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "yapıştır",
                        color = Vanta.AccentSoft,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSwitch(mode: String, onModeChange: (String) -> Unit) {
    val trackShape = RoundedCornerShape(18.dp)
    val thumbShape = RoundedCornerShape(14.dp)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(Vanta.SurfaceInset)
            .border(1.dp, Vanta.LineSoft, trackShape)
            .padding(4.dp)
    ) {
        val segment = maxWidth / 2
        val thumbOffset by animateDpAsState(
            targetValue = if (mode == "audio") segment else 0.dp,
            animationSpec = tween(280, easing = FastOutSlowInEasing),
            label = "mode-thumb"
        )
        Box(
            Modifier
                .offset(x = thumbOffset)
                .width(segment)
                .height(44.dp)
                .clip(thumbShape)
                .background(Vanta.AccentTint)
                .border(1.dp, Vanta.Accent.copy(alpha = 0.4f), thumbShape)
        )
        Row(Modifier.fillMaxWidth()) {
            ModeOption(
                text = "video",
                icon = Icons.Rounded.VideoLibrary,
                selected = mode == "video",
                modifier = Modifier.weight(1f)
            ) { onModeChange("video") }
            ModeOption(
                text = "ses",
                icon = Icons.Rounded.MusicNote,
                selected = mode == "audio",
                modifier = Modifier.weight(1f)
            ) { onModeChange("audio") }
        }
    }
}

@Composable
private fun ModeOption(
    text: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val foreground by animateColorAsState(
        targetValue = if (selected) Vanta.AccentSoft else Vanta.Muted,
        animationSpec = tween(220),
        label = "mode-fg"
    )
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = foreground, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun QualitySelector(quality: String, onQualityChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("görüntü kalitesi", color = Vanta.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (quality == "best") "max 1080p · h.264 öncelikli" else "${quality}p ve altı · h.264 öncelikli",
                color = Vanta.Muted,
                fontSize = 13.sp
            )
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QualityOptions.forEach { (key, label) ->
                QualityChip(label = label, selected = key == quality) { onQualityChange(key) }
            }
        }
    }
}

@Composable
private fun QualityChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (selected) Vanta.AccentTint else Color.Transparent,
        animationSpec = tween(200),
        label = "chip-bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) Vanta.Accent.copy(alpha = 0.55f) else Vanta.Line,
        animationSpec = tween(200),
        label = "chip-border"
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) Vanta.AccentSoft else Vanta.Muted,
        animationSpec = tween(200),
        label = "chip-fg"
    )
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, border, CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = tween(120),
        label = "button-scale"
    )
    val content = if (enabled) Vanta.OnAccent else Color(0xFF8C8799)
    val shape = RoundedCornerShape(20.dp)
    val fill: Brush = if (enabled) {
        Brush.horizontalGradient(listOf(Vanta.AccentSoft, Vanta.Accent, Vanta.AccentDeep))
    } else {
        SolidColor(Color(0xFF2E2B3C))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(fill)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = content, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatsStrip(active: Int, completed: Int, totalBytes: Long) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Vanta.Surface)
            .border(1.dp, Vanta.LineSoft, shape)
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatCell(active.toString(), "aktif görev", Vanta.Accent, Modifier.weight(1f))
        StatDivider()
        StatCell(completed.toString(), "tamamlandı", Vanta.Green, Modifier.weight(1f))
        StatDivider()
        StatCell(
            if (totalBytes > 0L) formatBytes(totalBytes) else "0 MB",
            "toplam boyut",
            Vanta.AccentSoft,
            Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(36.dp)
            .background(Vanta.LineSoft)
    )
}

@Composable
private fun StatCell(value: String, label: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(200))) togetherWith
                    (slideOutVertically(tween(200)) { -it / 2 } + fadeOut(tween(120)))
            },
            label = "stat-value"
        ) { text ->
            Text(
                text,
                color = accent,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Text(label, color = Vanta.Muted, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 6.dp,
    content: @Composable () -> Unit = {}
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = strokeWidth.toPx()
            val arcSize = Size(size.width - sw, size.height - sw)
            val topLeft = Offset(sw / 2f, sw / 2f)
            drawArc(
                color = Vanta.SurfaceHigh,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = sw)
            )
            if (progress > 0.005f) {
                drawArc(
                    color = Vanta.Accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}

@Composable
private fun ActiveSpotlight(item: DownloadItem) {
    val progress by animateFloatAsState(
        targetValue = (item.progress / 100f).coerceIn(0f, 1f),
        animationSpec = tween(450),
        label = "spotlight-progress"
    )
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF1A1830), Vanta.Surface)))
            .border(1.dp, Vanta.Accent.copy(alpha = 0.3f), shape)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProgressRing(progress = progress, modifier = Modifier.size(68.dp)) {
            Text(
                "${item.progress.toInt()}%",
                color = Vanta.Text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("şu an indiriliyor", color = Vanta.AccentSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                item.fileName.ifBlank { item.title },
                color = Vanta.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item.detail.ifBlank { "cihazında işleniyor" },
                color = Vanta.Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/* ───────────────────────────── Downloads ───────────────────────────── */

@Composable
private fun DownloadsScreen(
    filter: DownloadFilter,
    onFilterChange: (DownloadFilter) -> Unit,
    onClear: () -> Unit,
    onOpen: (DownloadItem) -> Unit,
    onShare: (DownloadItem) -> Unit,
    onRetry: (DownloadItem) -> Unit,
    onAddNew: () -> Unit,
    bottomSpace: Dp
) {
    val downloads by DownloadStore.items.collectAsStateWithLifecycle()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val filtered = remember(downloads, filter) { downloads.filter { filter.matches(it.status) } }
    val filterCounts = remember(downloads) {
        DownloadFilter.values().associateWith { option ->
            downloads.count { option.matches(it.status) }
        }
    }
    val canClear = downloads.any { it.status == "done" }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .fillMaxHeight(),
            contentPadding = PaddingValues(
                start = ScreenPad,
                end = ScreenPad,
                top = top + 12.dp,
                bottom = bottomSpace
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    VantaTopBar()
                    ScreenHeader(
                        title = "indirmelerin.",
                        subtitle = "işlem durumu ve tamamlanan dosyaların burada."
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DownloadFilter.values().forEach { option ->
                        FilterPill(
                            label = option.label,
                            count = filterCounts[option] ?: 0,
                            selected = option == filter
                        ) { onFilterChange(option) }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${filtered.size} kayıt", color = Vanta.Muted, fontSize = 13.sp)
                    val clearAlpha by animateFloatAsState(
                        targetValue = if (canClear) 1f else 0.4f,
                        animationSpec = tween(200),
                        label = "clear-alpha"
                    )
                    Row(
                        modifier = Modifier
                            .graphicsLayer { alpha = clearAlpha }
                            .clip(CircleShape)
                            .clickable(enabled = canClear, role = Role.Button, onClick = onClear)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = Vanta.AccentSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "tamamlananları temizle",
                            color = Vanta.AccentSoft,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (downloads.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "kütüphane boş",
                        subtitle = "indirme yaptığında dosyaların ve durumları burada listelenir",
                        actionLabel = "ilk indirmeyi ekle",
                        onAction = onAddNew
                    )
                }
            } else if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.History,
                        title = "bu filtrede kayıt yok",
                        subtitle = "başka bir filtre seçerek diğer indirmelerini görebilirsin"
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    DownloadCard(
                        item = entry,
                        onOpen = { onOpen(entry) },
                        onShare = { onShare(entry) },
                        onRetry = { onRetry(entry) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (selected) Vanta.AccentTint else Color.Transparent,
        animationSpec = tween(200),
        label = "filter-bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) Vanta.Accent.copy(alpha = 0.55f) else Vanta.Line,
        animationSpec = tween(200),
        label = "filter-border"
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) Vanta.AccentSoft else Vanta.Muted,
        animationSpec = tween(200),
        label = "filter-fg"
    )
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, border, CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                count.toString(),
                color = foreground.copy(alpha = 0.8f),
                fontSize = 13.sp
            )
        }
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
    val style = statusStyle(item.status)
    val animatedProgress by animateFloatAsState(
        targetValue = (item.progress / 100f).coerceIn(0f, 1f),
        animationSpec = tween(450),
        label = "download-progress"
    )
    val shape = RoundedCornerShape(22.dp)
    val isAudio = item.mode == "audio"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Vanta.Surface)
            .border(1.dp, Vanta.LineSoft, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(style.color.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isAudio) Icons.Rounded.MusicNote else Icons.Rounded.VideoLibrary,
                    contentDescription = null,
                    tint = style.color,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    item.fileName.ifBlank { item.title },
                    color = Vanta.Text,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetaTag(if (isAudio) "ses" else "video")
                    if (!isAudio) {
                        MetaTag(if (item.quality == "best") "en iyi · 1080p" else "${item.quality}p")
                    }
                    if (!compact && item.sizeBytes > 0L) {
                        MetaTag(formatBytes(item.sizeBytes))
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            StatusPill(style)
        }

        if (item.status == "running") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientProgressBar(animatedProgress)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        item.detail.ifBlank { "cihazında işleniyor" },
                        color = Vanta.Muted,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${item.progress.toInt()}%",
                        color = Vanta.AccentSoft,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else if (item.status == "queued") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = Vanta.Accent,
                    trackColor = Vanta.SurfaceHigh
                )
                Text("sıradaki görev", color = Vanta.Muted, fontSize = 13.sp)
            }
        } else if (item.status == "interrupted") {
            InfoBanner(
                text = "indirme kesildi · son kayıtlı aşama: ${item.detail.ifBlank { "bilinmiyor" }}",
                color = Vanta.Amber,
                icon = Icons.Rounded.Pause
            )
        }

        if (item.error.isNotBlank()) {
            InfoBanner(text = item.error, color = Vanta.Red, icon = Icons.Rounded.ErrorOutline)
        }

        if (item.status == "done") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton("aç", Icons.Rounded.PlayArrow, onOpen, Modifier.weight(1f), filled = true)
                ActionButton("paylaş", Icons.Rounded.Share, onShare, Modifier.weight(1f))
            }
        } else if (item.status == "error" || item.status == "interrupted") {
            ActionButton("yeniden dene", Icons.Rounded.Refresh, onRetry, Modifier.fillMaxWidth(), filled = true)
        }

        if (!compact && item.sizeBytes > 0L) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = Vanta.Muted,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Downloads/VANTA", color = Vanta.Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun StatusPill(style: StatusStyle) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(style.color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            style.icon,
            contentDescription = null,
            tint = style.color,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            style.label,
            color = style.color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun MetaTag(text: String) {
    Text(
        text,
        color = Vanta.Muted,
        fontSize = 12.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(Vanta.SurfaceHigh)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun GradientProgressBar(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(Vanta.SurfaceHigh)
    ) {
        if (progress > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0.03f, 1f))
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Vanta.AccentDeep, Vanta.Accent, Vanta.AccentSoft)
                        )
                    )
            )
        }
    }
}

@Composable
private fun InfoBanner(text: String, color: Color, icon: ImageVector) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.1f))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(16.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, color = color, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/* ───────────────────────────── Settings ───────────────────────────── */

@Composable
private fun SettingsScreen(itemCount: Int, bottomSpace: Dp) {
    ScreenScaffold(bottomSpace) {
        VantaTopBar()
        ScreenHeader(
            title = "sade. hızlı. yerel.",
            subtitle = "uygulamanın çalışma bilgileri",
            titleSize = 30
        )

        SettingsGroup("depolama") {
            SettingsRow(
                icon = Icons.Rounded.FolderOpen,
                tint = Vanta.Accent,
                title = "kayıt konumu",
                value = "Downloads / VANTA",
                showDivider = true
            )
            SettingsRow(
                icon = Icons.Rounded.History,
                tint = Vanta.Green,
                title = "yerel geçmiş",
                value = "$itemCount kayıt · yalnızca bu cihazda",
                showDivider = false
            )
        }

        SettingsGroup("uygulama") {
            SettingsRow(
                icon = Icons.Rounded.Download,
                tint = Vanta.Amber,
                title = "indirme motoru",
                value = "cihaz üzerinde · arka plan kuyruğu",
                showDivider = true
            )
            SettingsRow(
                icon = Icons.Rounded.AutoAwesome,
                tint = Vanta.AccentSoft,
                title = "arayüz",
                value = "VANTA 3.8.2 · tek akış indirme",
                showDivider = false
            )
        }

        val shape = RoundedCornerShape(24.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.linearGradient(listOf(Color(0xFF1A1830), Color(0xFF111A22))))
                .border(1.dp, Vanta.Line, shape)
                .padding(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Vanta.Green.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Lock, null, tint = Vanta.Green, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("bilmen gereken", color = Vanta.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "indirmeler telefonunda işlenir; render sunucusu kullanılmaz. kaynak sitelerin erişim kuralları ve desteklediği formatlar değişebilir. internet bağlantısı gerekir.",
                    color = Vanta.Muted,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            color = Vanta.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Vanta.Surface)
                .border(1.dp, Vanta.LineSoft, shape),
            content = content
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    value: String,
    showDivider: Boolean
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Vanta.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(value, color = Vanta.Muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        if (showDivider) {
            Box(
                Modifier
                    .padding(start = 72.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Vanta.LineSoft)
            )
        }
    }
}

/* ───────────────────────────── Download actions (logic unchanged) ───────────────────────────── */

private fun validHost(raw: String): String? {
    val parsed = runCatching { Uri.parse(raw.trim()) }.getOrNull() ?: return null
    if (parsed.scheme?.lowercase() !in listOf("http", "https")) return null
    return parsed.host?.takeIf { it.isNotBlank() }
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
        parsed.scheme?.lowercase() !in listOf("http", "https") ||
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
