package kr.ohnggni.kradio

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.delay
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.border
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.offset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

// ---------------- 메인 화면 ----------------

@Composable
fun MainScreen(
    channels: List<Channel>,
    downIds: Set<String>,   // 서버 점검에서 문제 있는 채널 (회색 + 점검 중, 재생은 가능)
    favorites: List<String>,
    tab: Int,               // 전체 채널 보기: ChannelTab.LIST / GRID
    onTab: (Int) -> Unit,
    epg: EpgData?,
    now: Long,
    currentId: String?,
    isOn: Boolean,
    status: String,
    song: String?,          // 인터넷 방송이 보내 준 지금 곡 제목 (있으면 재생기에 프로그램 대신 표시)
    songArt: String?,       // 선곡 정보의 앨범아트 주소 (있으면 재생기 로고 자리에 표시)
    cover: String?,         // 지금 프로그램의 표지 주소 (곡이 없을 때 재생기 로고 자리에 표시)
    host: String?,          // 지금 프로그램의 진행자 (대형 재생기)
    recent: List<String>,   // 방금 나온 곡 "HH:mm\t곡명\t가수" (대형 재생기)
    songSpan: Pair<Long, Long>?,   // 지금 곡 시작·끝 (대형 재생기 진행 막대)
    enabled: Boolean,
    onChannelClick: (Channel) -> Unit,
    openBigOnPlay: Boolean,   // 채널을 누르면 큰 재생기도 열기 (설정)
    bigOpen: Boolean,         // 큰 재생기 열림 (MainActivity가 저장·복원)
    onBigChange: (Boolean) -> Unit,
    onPlayStop: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    warning: String?,
    updateNotice: String?,
    onUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onOpenSettings: () -> Unit,
    sleepAt: Long?,
    onOpenSleep: () -> Unit,
    appVolume: Int,
    volumeSync: Boolean,
    sysVol: Int,
    sysMax: Int,
    onAppVolume: (Int) -> Unit,
    onSysVolume: (Int) -> Unit,
    onToggleSync: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    carMode: Boolean,
    hasSchedules: Boolean,
    onOpenSchedules: () -> Unit,
    onOpenBrowse: () -> Unit,   // 인터넷 방송 찾기
    onOpenManage: () -> Unit,   // 채널 관리
    extra: Channel? = null,     // 미리 듣는 인터넷 방송 (채널 목록엔 없지만 재생기에 표시)
) {
    val current = channels.firstOrNull { it.id == currentId } ?: extra?.takeIf { it.id == currentId }
    // 대형 재생기: 하단 재생기의 빈 곳(로고·글자)을 누르면 열림
    val big = bigOpen
    if (big && current != null) {
        BigPlayer(
            ch = current,
            program = epg?.display(current.epg, now),
            song = song,
            songArt = songArt,
            cover = cover,
            host = host,
            recent = recent,
            songSpan = songSpan,
            isOn = isOn,
            status = status,
            enabled = enabled,
            now = now,
            sleepAt = sleepAt,
            onPlayStop = onPlayStop,
            onPrev = onPrev,
            onNext = onNext,
            appVolume = appVolume,
            volumeSync = volumeSync,
            sysVol = sysVol,
            sysMax = sysMax,
            onAppVolume = onAppVolume,
            onSysVolume = onSysVolume,
            onToggleMute = onToggleMute,
            carMode = carMode,
            onClose = { onBigChange(false) },
        )
    }
    // 라이트 모드: 거의 흰 바탕 위에서 흰 로고가 떠 보여서 한 단계 진한 바탕(surfaceContainer)을 깔아 로고가 카드처럼 보이게.
    // 다크 모드는 지금 바탕 그대로
    val cs = MaterialTheme.colorScheme
    val pageColor = if (cs.background.luminance() > 0.5f) cs.surfaceContainer else cs.background
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageColor,
        topBar = {
            Column {
                TopBanner(
                    now = now,
                    onSettings = onOpenSettings,
                    isOn = isOn,
                    sleepAt = sleepAt,
                    hasSchedules = hasSchedules,
                    onOpenSleep = onOpenSleep,
                    onOpenSchedules = onOpenSchedules,
                )
                warning?.let { WarningCard(it, onOpenSettings) }
                updateNotice?.let { UpdateCard(it, onUpdate, onDismissUpdate) }
            }
        },
        bottomBar = {
            PlayerBar(
                ch = current,
                program = epg?.display(current?.epg, now),
                song = song,
                songArt = songArt,
                cover = cover,
                isOn = isOn,
                status = status,
                enabled = enabled,
                onPlayStop = onPlayStop,
                onPrev = onPrev,
                onNext = onNext,
                now = now,
                sleepAt = sleepAt,
                appVolume = appVolume,
                volumeSync = volumeSync,
                sysVol = sysVol,
                sysMax = sysMax,
                onAppVolume = onAppVolume,
                onSysVolume = onSysVolume,
                onToggleSync = onToggleSync,
                onToggleMute = onToggleMute,
                carMode = carMode,
                onOpenBig = { if (current != null) onBigChange(true) },
            )
        }
    ) { inner ->
        val grid = tab == ChannelTab.GRID
        // 즐겨찾기(최대 3개)를 맨 앞에 고정하고 나머지는 채널 관리 순서. 화면 표시만 바꾸고 이전·다음 채널 순서는 그대로
        val shown = channels.filter { it.id in favorites } + channels.filter { it.id !in favorites }
        val ctx = LocalContext.current
        var tileSize by remember { mutableIntStateOf(TileSize.get(ctx)) }   // 타일 크기 단계 (크기 버튼)
        BoxWithConstraints(Modifier.fillMaxSize().padding(inner)) {
            // 타일: 고른 크기로 들어가는 만큼, 단 작은 크기는 한 줄 최소 4개 (크게 고르면 3·2개까지)
            val usable = maxWidth - TILE_EDGE * 2
            val cols = maxOf(TileSize.minColumns(tileSize), ((usable + TILE_GAP) / (tileSize.dp + TILE_GAP)).toInt())
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (grid) cols else 1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = if (grid) TILE_EDGE else 0.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                val full: (LazyGridItemSpanScope) -> GridItemSpan = { GridItemSpan(it.maxLineSpan) }
                // "전체 채널" + 목록/타일 전환
                item(key = "@head", span = full) {
                    SectionHead("전체 채널", rememberVectorPainter(IconRadio), null, grid) {
                        IconButton(onClick = onOpenManage, modifier = Modifier.size(40.dp)) {
                            Icon(IconManageChannels, contentDescription = "채널 관리", tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = onOpenBrowse, modifier = Modifier.size(40.dp)) {
                            Icon(IconAddChannel, contentDescription = "인터넷 방송 추가", tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp))
                        }
                        if (grid) TileSizeButton(tileSize) { tileSize = it; TileSize.set(ctx, it) }
                        ViewToggle(grid) { onTab(if (grid) ChannelTab.LIST else ChannelTab.GRID) }
                    }
                }
                items(shown, key = { it.id }) { ch ->
                    if (grid) {
                        ChannelTile(
                            ch = ch,
                            program = epg?.display(ch.epg, now),
                            song = if (ch.id == currentId) song else null,
                            selected = ch.id == currentId,
                            down = ch.id in downIds,
                            favorite = ch.id in favorites,
                            enabled = enabled,
                            onClick = { onChannelClick(ch); if (openBigOnPlay) onBigChange(true) },
                            modifier = Modifier.padding(vertical = TILE_VGAP / 2),
                        )
                    } else {
                        ChannelRow(
                            ch = ch,
                            program = epg?.display(ch.epg, now),
                            song = if (ch.id == currentId) song else null,
                            selected = ch.id == currentId,
                            down = ch.id in downIds,
                            favorite = ch.id in favorites,
                            enabled = enabled,
                            onClick = { onChannelClick(ch); if (openBigOnPlay) onBigChange(true) },
                        )
                    }
                }
            }
        }
    }
}

private val TILE_GAP = 8.dp     // 타일 사이
private val TILE_EDGE = 12.dp   // 화면 양옆 여백 (타일형)
private val TILE_VGAP = 10.dp   // 타일 줄 사이
private val CONTENT_X = 16.dp   // 제목 아이콘·로고가 시작하는 위치 (목록/타일 공통)
private val FavStar = Color(0xFFFFB300)

/** 구역 제목 줄: 아이콘 + 제목 (+ 오른쪽 버튼). tint = null이면 제목과 같은 색 */
@Composable
private fun SectionHead(
    text: String,
    icon: Painter,
    tint: Color?,
    grid: Boolean,
    end: @Composable () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(start = CONTENT_X - (if (grid) TILE_EDGE else 0.dp), end = if (grid) 0.dp else TILE_EDGE, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        end()
    }
}

private val dateFmt = SimpleDateFormat("M월 d일 (E) HH:mm", Locale.KOREA)

@Composable
private fun WarningCard(text: String, onSettings: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onSettings) { Text("설정") }
        }
    }
}
@Composable
private fun UpdateCard(text: String, onUpdate: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("나중에") }
            TextButton(onClick = onUpdate) { Text("받기") }
        }
    }
}
@Composable
private fun TopBanner(
    now: Long,
    onSettings: () -> Unit,
    isOn: Boolean,
    sleepAt: Long?,
    hasSchedules: Boolean,
    onOpenSleep: () -> Unit,
    onOpenSchedules: () -> Unit,
) {
        val cs = MaterialTheme.colorScheme
        Box(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(
                    Brush.horizontalGradient(listOf(cs.primaryContainer, cs.secondaryContainer))
                )
                .padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // 로고 글자: 아주 굵게, K·Radio (가운데 점은 흐리게) + 소리 막대 (재생 중일 때만 움직임)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        buildAnnotatedString {
                            append("K")
                            withStyle(SpanStyle(color = cs.onPrimaryContainer.copy(alpha = 0.45f))) {
                                append("\u2009·\u2009")
                            }
                            append("Radio")
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = LogoFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            lineHeight = 28.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        color = cs.onPrimaryContainer,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                    SoundBars(isOn, cs.primary)
                }
                Text(
                    dateFmt.format(Date(now)),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onPrimaryContainer.copy(alpha = 0.75f)
                )
            }
            // 버튼인 걸 알아보기 쉽게: 바탕 있는 둥근 칸 + 아이콘 아래 이름
            // 폭 고정(48dp × 3): 글자 크기와 상관없이 배너 오른쪽 절반 안에 머물게
            BannerButton(IconSleep, "꺼짐", "꺼짐 예약", active = sleepAt != null, enabled = isOn, onClick = onOpenSleep)
            Spacer(Modifier.width(4.dp))
            BannerButton(IconAlarm, "켜짐", "켜짐 예약", active = hasSchedules, onClick = onOpenSchedules)
            Spacer(Modifier.width(4.dp))
            BannerButton(IconSettings, "설정", "설정", onClick = onSettings)
        }
    }
}

/** 로고 글자 전용 폰트 (Poppins ExtraBold, OFL) — 폰마다 글꼴이 달라도 로고는 똑같이 */
private val LogoFont = FontFamily(Font(R.font.poppins_extrabold, FontWeight.ExtraBold))
/** 로고 옆 소리 막대 4개: 재생 중이면 출렁이고, 멈추면 낮게 정지 */
@Composable
private fun SoundBars(playing: Boolean, color: Color) {
    val peaks = listOf(0.45f, 0.9f, 0.65f, 1f)
    val levels: List<Float> = if (playing) {
        val t = rememberInfiniteTransition(label = "bars")
        listOf(520, 380, 450, 600).mapIndexed { i, ms ->
            t.animateFloat(
                initialValue = 0.25f,
                targetValue = peaks[i],
                animationSpec = infiniteRepeatable(tween(ms, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "bar$i"
            ).value
        }
    } else {
        List(4) { 0.22f }
    }
    Canvas(Modifier.size(width = 18.dp, height = 16.dp)) {
        val w = 3.dp.toPx()
        val gap = (size.width - w * 4) / 3
        levels.forEachIndexed { i, l ->
            val h = size.height * l
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (w + gap), size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 2)
            )
        }
    }
}
/** 상단 배너 버튼: 반투명 바탕의 둥근 칸에 아이콘과 이름. active면 강조색, 비활성은 흐리게 */
@Composable
private fun BannerButton(
    icon: ImageVector,
    label: String,
    desc: String,   // 음성 안내용 전체 이름
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val tint = when {
        !enabled -> cs.onPrimaryContainer.copy(alpha = 0.38f)
        active -> cs.primary
        else -> cs.onPrimaryContainer
    }
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(cs.surface.copy(alpha = if (enabled) 0.7f else 0.35f))
            .clickable(enabled = enabled, onClick = onClick)
            .width(48.dp)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(22.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
/** 타일 크기: 버튼을 누르면 아래에 작게~크게 단계 막대 (OG리더 서재와 같은 방식) */
@Composable
private fun TileSizeButton(size: Int, onChange: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(40.dp)) {
            Icon(IconTileSize, contentDescription = "타일 크기", tint = cs.primary, modifier = Modifier.size(22.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Column(Modifier.width(260.dp).padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("타일 크기", style = MaterialTheme.typography.labelLarge)
                val steps = TileSize.STEPS
                Slider(
                    value = steps.indexOf(size).coerceAtLeast(0).toFloat(),
                    onValueChange = { onChange(steps[it.roundToInt().coerceIn(0, steps.size - 1)]) },
                    valueRange = 0f..(steps.size - 1).toFloat(),
                    steps = steps.size - 2,
                )
                Row {
                    Text("작게", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text("크게", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

/** 목록 ↔ 타일 전환: 바꿀 모양의 아이콘 + 이름 */
@Composable
private fun ViewToggle(grid: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(if (grid) R.drawable.ic_tab_list else R.drawable.ic_tab_grid),
            contentDescription = null,
            tint = cs.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            if (grid) "목록으로" else "타일로",
            style = MaterialTheme.typography.labelLarge,
            color = cs.primary
        )
    }
}

/** 타일 한 칸: 로고 + 채널명 + 지금 방송 */
@Composable
private fun ChannelTile(
    ch: Channel,
    program: Program?,
    song: String?,   // 재생 중인 인터넷 방송의 곡 제목 (있으면 프로그램 대신)
    selected: Boolean,
    down: Boolean,
    favorite: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) cs.secondaryContainer else Color.Transparent)
            .border(2.dp, if (selected) cs.primary else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(4.dp)
            .alpha(if (down) 0.45f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FavLogo(ch, favorite, selected, 14.dp, Modifier.fillMaxWidth().aspectRatio(1f))
        Spacer(Modifier.height(4.dp))
        Text(
            ch.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            if (down) "점검 중" else song?.let { "♪ $it" } ?: program?.label() ?: " ",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            modifier = songMarquee(song != null && !down),
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChannelRow(
    ch: Channel,
    program: Program?,
    song: String?,   // 재생 중인 인터넷 방송의 곡 제목 (있으면 프로그램 대신, 방송 시간은 숨김)
    selected: Boolean,
    down: Boolean,
    favorite: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val dim = if (down) 0.45f else 1f
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 선택된 채널: 왼쪽 세로 강조 막대
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
        )
        Row(
            Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FavLogo(ch, favorite, selected, 13.dp, Modifier.size(48.dp).alpha(dim))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).alpha(dim)) {
                Text(
                    ch.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (down) "방송 연결 문제를 확인하고 있어요" else song?.let { "♪ $it" } ?: program?.label() ?: ch.sub ?: "편성 정보 없음",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = songMarquee(song != null && !down),
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (down) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        "점검 중",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else if (program != null && song == null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    program.timeRange(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PlayerBar(
    ch: Channel?,
    program: Program?,
    song: String?,
    songArt: String?,
    cover: String?,
    isOn: Boolean,
    status: String,
    enabled: Boolean,
    onPlayStop: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    now: Long,
    sleepAt: Long?,
    appVolume: Int,
    volumeSync: Boolean,
    sysVol: Int,
    sysMax: Int,
    onAppVolume: (Int) -> Unit,
    onSysVolume: (Int) -> Unit,
    onToggleSync: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    carMode: Boolean,   // 안드로이드 오토 연결 중: 폰 음량은 차 소리와 무관 → 앱 음량만
    onOpenBig: () -> Unit,
) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        color = container,
        contentColor = onContainer,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {

            // ---------- 1줄: 음량 ----------
            val sysMode = volumeSync && !carMode
            val muted = if (sysMode) sysVol == 0 else appVolume == 0
            val label = if (sysMode) {
                "${if (sysMax > 0) sysVol * 100 / sysMax else 0}%"
            } else "${appVolume}%"

            Row(
                Modifier
                    .fillMaxWidth()
                    .systemGestureExclusion()   // 이 줄에서는 좌우 뒤로 가기 제스처보다 앱 터치 우선
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleMute, modifier = Modifier.size(40.dp)) {
                    Icon(
                        if (muted) IconVolumeOff else IconVolume,
                        contentDescription = if (muted) "음소거 해제" else "음소거",
                        modifier = Modifier.size(22.dp),
                        tint = onContainer.copy(alpha = 0.8f)
                    )
                }
                Spacer(Modifier.width(4.dp))
                if (sysMode) {
                    VolumeSlider(
                        value = sysVol.toFloat(),
                        onValueChange = { onSysVolume(it.roundToInt()) },
                        valueRange = 0f..sysMax.coerceAtLeast(1).toFloat(),
                        steps = (sysMax - 1).coerceAtLeast(0),
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    VolumeSlider(
                        value = appVolume.toFloat(),
                        onValueChange = { onAppVolume((it / 5).roundToInt() * 5) },  // 5% 단위
                        valueRange = AppVolume.MIN.toFloat()..AppVolume.MAX.toFloat(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(44.dp)
                )
                if (carMode) {
                    // 오토 연결 중: 음량은 차량에서, 여기선 앱 음량(증폭)만
                    Text(
                        "차량",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                } else {
                    Checkbox(checked = volumeSync, onCheckedChange = onToggleSync)
                    Text("시스템", style = MaterialTheme.typography.labelSmall)
                }
            }

            // ---------- 2줄: 로고 + 채널명·방송·상태 3줄 + 재생 버튼 ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "큰 재생기 열기", onClick = onOpenBig)   // 버튼 말고 빈 곳을 누르면 대형 재생기
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 그림 우선순위: 앨범아트(곡 재생 중) > 프로그램 표지 > 채널 로고
                ChannelLogo(songArt ?: cover ?: ch?.logo, ch?.name ?: "K", Modifier.size(56.dp), fallback = ch?.logo)
                Spacer(Modifier.width(12.dp))

                // 3줄: 채널명 / 방송 정보 / 재생 상태 (채널명이 폭을 다 쓰도록 상태는 따로 한 줄)
                Column(
                    Modifier.weight(1f).heightIn(min = 56.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        ch?.name ?: "채널을 선택하세요",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = status.ifEmpty { song?.let { "♪ $it" } ?: program?.label() ?: ch?.sub ?: "" }
                    Text(
                        sub.ifEmpty { " " },
                        style = MaterialTheme.typography.bodySmall,
                        color = onContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        modifier = songMarquee(status.isEmpty() && song != null),
                        overflow = TextOverflow.Ellipsis
                    )
                    val stateLabel = when {
                        ch == null -> "대기 중"
                        isOn -> "재생 중"
                        else -> "정지됨"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isOn) {
                            // 재생 중 표시: 작은 초록 점 (글자 기호 ●는 글꼴마다 크게 나와서 직접 그림)
                            Box(Modifier.size(7.dp).background(PlayingGreen, CircleShape))
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            listOfNotNull(stateLabel, sleepAt?.let { sleepRemainLabel(it, now) })
                                .joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOn) MaterialTheme.colorScheme.primary else onContainer.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onPrev,
                    enabled = enabled && ch != null,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(IconPrev, contentDescription = "이전 채널", modifier = Modifier.size(30.dp))
                }
                FilledIconButton(
                    onClick = onPlayStop,
                    enabled = enabled,
                    modifier = Modifier.size(52.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        if (isOn) IconStop else IconPlay,
                        contentDescription = if (isOn) "정지" else "재생",
                        modifier = Modifier.size(30.dp)
                    )
                }
                IconButton(
                    onClick = onNext,
                    enabled = enabled && ch != null,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(IconNext, contentDescription = "다음 채널", modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}
/**
 * 대형 재생기. 원칙: 표지·정보 칸·재생 버튼·음량은 모두 표지와 같은 폭의 한 기둥에 놓고,
 * 정보 칸은 높이 고정(곡이 있으면 곡, 없으면 방송 정보) → 곡 유무로 배치가 바뀌지 않음.
 * 세로 화면: 위아래로 쌓고 가운데 정렬. 가로로 넓은 화면: 왼쪽 표지, 오른쪽 기둥(표지와 같은 폭).
 * 방금 나온 곡은 위 오른쪽 버튼 → 창. 닫기: ⌄, 뒤로 가기, 표지를 아래로 쓸어내리기
 */
@Composable
private fun BigPlayer(
    ch: Channel,
    program: Program?,
    song: String?,
    songArt: String?,
    cover: String?,
    host: String?,
    recent: List<String>,
    songSpan: Pair<Long, Long>?,
    isOn: Boolean,
    status: String,
    enabled: Boolean,
    now: Long,
    sleepAt: Long?,
    onPlayStop: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    appVolume: Int,
    volumeSync: Boolean,
    sysVol: Int,
    sysMax: Int,
    onAppVolume: (Int) -> Unit,
    onSysVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    carMode: Boolean,
    onClose: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val cs = MaterialTheme.colorScheme
        val density = LocalDensity.current
        var drag by remember { mutableFloatStateOf(0f) }
        var hDrag by remember { mutableFloatStateOf(0f) }   // 표지 가로 끌기 (왼쪽 = 다음, 오른쪽 = 이전 채널)
        var showRecent by remember { mutableStateOf(false) }
        // 진행 막대·남은 시간용 시계 (화면이 열려 있을 때만 1초마다)
        val clock by produceState(System.currentTimeMillis()) {
            while (true) { delay(1_000L); value = System.currentTimeMillis() }
        }
        val hm = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.KOREA) }
        val swipeClose = Modifier.pointerInput(Unit) {
            detectVerticalDragGestures(
                onDragStart = { drag = 0f },
                onDragEnd = { if (drag > with(density) { 120.dp.toPx() }) onClose() },
            ) { _, dy -> drag += dy }
        }
        val swipeChannel = Modifier.pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectHorizontalDragGestures(
                onDragStart = { hDrag = 0f },
                onDragCancel = { hDrag = 0f },
                onDragEnd = {
                    val limit = with(density) { 80.dp.toPx() }
                    when {
                        hDrag < -limit -> onNext()
                        hDrag > limit -> onPrev()
                    }
                    hDrag = 0f
                },
            ) { _, dx -> hDrag += dx }
        }

        if (showRecent) {
            RecentDialog(recent) { showRecent = false }
        }

        Surface(Modifier.fillMaxSize(), color = cs.surface) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = BIG_BOTTOM_GAP)
            ) {
                // ---------- 위: 닫기 / 시각·상태 / 방금 나온 곡 ----------
                Row(Modifier.fillMaxWidth().height(BIG_HEADER_H).then(swipeClose), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) {
                        Icon(IconChevronDown, contentDescription = "큰 재생기 닫기", modifier = Modifier.size(28.dp))
                    }
                    val extra = listOfNotNull(
                        hm.format(java.util.Date(clock)),
                        status.ifEmpty { if (!isOn) "정지됨" else null },
                        sleepAt?.let { sleepRemainLabel(it, now) }
                    ).joinToString(" · ")
                    Text(extra, style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f))
                    // 방금 나온 곡이 없으면 자리만 (가운데 정렬 유지)
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        if (recent.isNotEmpty()) {
                            IconButton(onClick = { showRecent = true }) {
                                Icon(IconHistory, contentDescription = "방금 나온 곡", modifier = Modifier.size(26.dp))
                            }
                        }
                    }
                }

                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val wide = maxWidth > maxHeight * 1.15f
                    // 표지 아래(또는 옆)에 오는 기둥: 정보 칸 + 재생 버튼 + 음량
                    val stack = BIG_INFO_H + BIG_INFO_GAP + BIG_CONTROLS_H + BIG_VOL_GAP + BIG_VOLUME_H
                    val side = if (wide) minOf(maxHeight, (maxWidth - BIG_GAP * 2) / 2)
                               else minOf(maxWidth, maxHeight - BIG_GAP - stack).coerceAtLeast(120.dp)
                    val coverBox: @Composable () -> Unit = {
                        BigCover(ch, program, host, cover, clock, overlay = song != null,
                            modifier = Modifier.size(side)
                                .graphicsLayer { translationX = hDrag * 0.4f }   // 끄는 방향으로 살짝 따라옴
                                .then(swipeClose).then(swipeChannel))
                    }
                    // 음량 막대가 표지 폭 전체를 쓰게: 스피커 아이콘·%는 기둥 바깥 여백으로 (자리가 없으면 안쪽)
                    val volExtra = (if (wide) minOf(BIG_VOL_SIDE, BIG_GAP, (maxWidth - side * 2 - BIG_GAP * 2) / 2)
                                    else minOf(BIG_VOL_SIDE, (maxWidth - side) / 2)).coerceAtLeast(0.dp)
                    val column: @Composable () -> Unit = {
                        Column(Modifier.width(side), horizontalAlignment = Alignment.CenterHorizontally) {
                            BigInfo(ch, program, host, song, songArt, cover, songSpan, isOn, clock)
                            Spacer(Modifier.height(BIG_INFO_GAP))
                            BigControls(isOn, enabled, onPrev, onPlayStop, onNext)
                            Spacer(Modifier.height(BIG_VOL_GAP))
                            BigVolume(appVolume, volumeSync, sysVol, sysMax, onAppVolume, onSysVolume, onToggleMute, carMode,
                                modifier = Modifier.requiredWidth(side + volExtra * 2))
                        }
                    }
                    if (wide) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            coverBox()
                            Spacer(Modifier.width(BIG_GAP * 2))
                            column()
                        }
                    } else {
                        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            coverBox()
                            Spacer(Modifier.height(BIG_GAP))
                            column()
                        }
                    }
                }
            }
        }
    }
}

// 큰 재생기 크기 (모든 화면·곡 유무에서 같은 배치가 되도록 고정)
private val BIG_HEADER_H = 56.dp
private val BIG_INFO_H = 104.dp
private val BIG_CONTROLS_H = 88.dp
private val BIG_VOLUME_H = 48.dp
private val BIG_GAP = 16.dp
private val BIG_INFO_GAP = 8.dp      // 정보 칸 ↔ 재생 버튼
private val BIG_VOL_GAP = 16.dp      // 재생 버튼 ↔ 음량
private val BIG_VOL_SIDE = 44.dp     // 음량 줄의 스피커 아이콘·% 자리 (기둥 바깥으로 내보내는 폭)
private val BIG_BOTTOM_GAP = 28.dp   // 음량 아래 여백 (화면 끝에 붙지 않게)

/** 표지 아래 정보 칸: 곡이 있으면 곡·진행 막대, 없으면 방송 정보 (높이 고정) */
@Composable
private fun BigInfo(
    ch: Channel, program: Program?, host: String?, song: String?, songArt: String?, cover: String?,
    songSpan: Pair<Long, Long>?, isOn: Boolean, clock: Long,
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().height(BIG_INFO_H), verticalArrangement = Arrangement.Center) {
        if (song != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ChannelLogo(songArt ?: cover ?: ch.logo, ch.name, Modifier.size(52.dp), fallback = ch.logo)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(song, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = songMarquee(true))
                    Text("지금 나오는 곡", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                }
                Spacer(Modifier.width(8.dp))
                SoundBars(isOn, cs.primary)
            }
            songSpan?.let { (s, e) ->
                val f = ((clock - s).toFloat() / (e - s)).coerceIn(0f, 1f)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).background(cs.surfaceVariant, RoundedCornerShape(2.dp))) {
                    Box(Modifier.fillMaxWidth(f).height(4.dp).background(cs.primary, RoundedCornerShape(2.dp)))
                }
                Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
                    Text(mmss(clock - s), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text(mmss(e - s), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    program?.title ?: ch.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                SoundBars(isOn, cs.primary)
            }
            val info = programInfo(program, host, clock).ifEmpty { ch.sub.orEmpty() }
            if (info.isNotEmpty()) {
                Text(info, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** "22:00–23:00 · N분 남음 · 진행자" (진행자가 길면 뒤에서 잘림) */
private fun programInfo(program: Program?, host: String?, clock: Long): String {
    val time = program?.let {
        val f = java.text.SimpleDateFormat("HH:mm", java.util.Locale.KOREA)
        val left = ((it.stop - clock) / 60_000L).coerceAtLeast(0)
        "${f.format(java.util.Date(it.start))}–${f.format(java.util.Date(it.stop))}" +
            if (left in 1..59) " · ${left}분 남음" else ""
    }
    return listOfNotNull(time, host).joinToString(" · ")
}

@Composable
private fun BigControls(isOn: Boolean, enabled: Boolean, onPrev: () -> Unit, onPlayStop: () -> Unit, onNext: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(BIG_CONTROLS_H), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        // 표지가 커서 위가 무거워 보이지 않게 이전·다음은 연한 원 바탕, 재생 버튼은 크게
        val sideColors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = cs.secondaryContainer, contentColor = cs.onSecondaryContainer)
        FilledTonalIconButton(onClick = onPrev, enabled = enabled, modifier = Modifier.size(64.dp), colors = sideColors) {
            Icon(IconPrev, contentDescription = "이전 채널", modifier = Modifier.size(32.dp))
        }
        FilledIconButton(
            onClick = onPlayStop,
            enabled = enabled,
            modifier = Modifier.size(88.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
        ) {
            Icon(if (isOn) IconStop else IconPlay, contentDescription = if (isOn) "정지" else "재생",
                modifier = Modifier.size(44.dp))
        }
        FilledTonalIconButton(onClick = onNext, enabled = enabled, modifier = Modifier.size(64.dp), colors = sideColors) {
            Icon(IconNext, contentDescription = "다음 채널", modifier = Modifier.size(32.dp))
        }
    }
}

/** 음량 (하단 재생기와 같은 규칙: 시스템/앱 음량, 오토 연결 중엔 앱 음량) */
@Composable
private fun BigVolume(
    appVolume: Int, volumeSync: Boolean, sysVol: Int, sysMax: Int,
    onAppVolume: (Int) -> Unit, onSysVolume: (Int) -> Unit, onToggleMute: () -> Unit, carMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val sysMode = volumeSync && !carMode
    val muted = if (sysMode) sysVol == 0 else appVolume == 0
    Row(modifier.height(BIG_VOLUME_H).systemGestureExclusion(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onToggleMute, modifier = Modifier.size(44.dp)) {
            Icon(if (muted) IconVolumeOff else IconVolume,
                contentDescription = if (muted) "음소거 해제" else "음소거", modifier = Modifier.size(26.dp))
        }
        if (sysMode) {
            VolumeSlider(
                value = sysVol.toFloat(),
                onValueChange = { onSysVolume(it.roundToInt()) },
                valueRange = 0f..sysMax.coerceAtLeast(1).toFloat(),
                steps = (sysMax - 1).coerceAtLeast(0),
                modifier = Modifier.weight(1f),
                heavy = true,
            )
        } else {
            VolumeSlider(
                value = appVolume.toFloat(),
                onValueChange = { onAppVolume((it / 5).roundToInt() * 5) },
                valueRange = AppVolume.MIN.toFloat()..AppVolume.MAX.toFloat(),
                modifier = Modifier.weight(1f),
                heavy = true,
            )
        }
        Text(
            if (sysMode) "${if (sysMax > 0) sysVol * 100 / sysMax else 0}%" else "${appVolume}%",
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.End,
            modifier = Modifier.width(44.dp)
        )
    }
}

/** 방금 나온 곡 창 */
@Composable
private fun RecentDialog(recent: List<String>, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } },
        title = { Text("방금 나온 곡") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                recent.forEach { line ->
                    val p = line.split('\t')
                    val title = p.getOrNull(1).orEmpty()
                    val artist = p.getOrNull(2).orEmpty()
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.getOrNull(0).orEmpty(), style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant, modifier = Modifier.width(48.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (artist.isNotEmpty()) {
                                Text(artist, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    )
}

/** "m:ss" (음수는 0) */
private fun mmss(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/**
 * 큰 재생기 정사각 표지: 표지 사진 > 채널 로고(큰 로고는 꽉 채움, 작은 로고는 가운데 흰 카드) > 채널명 글자 배너.
 * 왼쪽 위에 채널 배지, 왼쪽 아래에 프로그램명·진행자·시간·남은 시간
 */
@Composable
private fun BigCover(
    ch: Channel, program: Program?, host: String?, cover: String?, clock: Long,
    overlay: Boolean,   // 표지 위 프로그램 정보 (곡이 있을 때만. 없으면 아래 정보 칸에 표시)
    modifier: Modifier,
) {
    val context = LocalContext.current
    val coverBmp by produceState(cover?.let { LogoCache.peek(it) }, cover) {
        value = cover?.let { LogoCache.get(context, it) }
    }
    val logoBmp by produceState(ch.logo?.let { LogoCache.peek(it) }, ch.logo) {
        value = ch.logo?.let { LogoCache.get(context, it) }
    }
    val tint = bannerColor(ch.name)
    // 표지 위 프로그램 글자는 편성 정보가 있을 때만 (없으면 채널명이 배너와 겹쳐 두 번 나옴)
    val showOverlay = overlay && program != null
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(tint)
    ) {
        val c = coverBmp
        val l = logoBmp
        when {
            c != null -> Image(c, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            // 내장 로고(512px)처럼 충분히 크면 표지 칸 전체를 채워 표지 사진처럼
            l != null && l.width >= 256 && l.isSquarish() -> Image(l, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            // 가로·세로로 긴 그림(인터넷 방송 그림 등): 통째로 가로를 채우고, 남는 칸엔 같은 그림을 흐리게 깔아줌
            // (흐림은 안드로이드 12+에서만, 그 아래는 어둡게 덮은 그림만)
            l != null && l.width >= 256 -> Box(Modifier.fillMaxSize()) {
                Image(l, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(28.dp))
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
                Image(l, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            }
            // 작은 로고(인터넷에서 받은 것 등)는 늘리면 흐려져서 가운데 흰 카드에 원래 비율로
            l != null -> Box(
                Modifier.fillMaxSize().padding(bottom = if (showOverlay) 64.dp else 0.dp),   // 아래 글자와 겹치지 않게
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.fillMaxWidth(0.45f).aspectRatio(1f)
                        .background(Color.White, RoundedCornerShape(20.dp)).padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(l, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
            }
            else -> NameBanner(ch.name, top = showOverlay)
        }
        // 글자가 사진 위에서도 읽히게 아래쪽을 어둡게
        if (showOverlay) Box(
            Modifier.fillMaxWidth().fillMaxHeight(0.45f).align(Alignment.BottomStart)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
        )
        // 왼쪽 위 채널 배지
        Row(
            Modifier.align(Alignment.TopStart).padding(10.dp)
                .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))
                .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                if (l != null) Image(l, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(18.dp))
                else Text(ch.name.take(1), color = tint, fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
            Spacer(Modifier.width(6.dp))
            Text(ch.name, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
        // 왼쪽 아래 프로그램 정보 (곡이 있을 때만)
        if (showOverlay) Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(
                program?.title ?: ch.name,
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val info = programInfo(program, host, clock)
            if (info.isNotEmpty()) {
                Text(info, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * 로고가 없을 때: 채널명으로 만든 굵은 글자 배너 (영문은 배너 로고 글꼴, 한글은 시스템 굵은 글꼴).
 * 실제 글자 폭을 재서 가장 긴 단어가 폭에, 전체 줄이 높이에 들어가는 가장 큰 크기로
 */
@Composable
private fun NameBanner(name: String, top: Boolean = false) {   // top: 아래에 프로그램 글자가 올 때 위쪽 칸에만
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.ifEmpty { listOf("K") }
    val latin = name.all { it.code < 128 }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
      val bottomGap = if (top) maxHeight * 0.42f else 22.dp   // 위쪽에 둘 땐 아래 42%를 비움 (프로그램 글자 자리)
      BoxWithConstraints(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 56.dp, bottom = bottomGap)) {
        // 글꼴 여백·자간 오차로 오른쪽 끝이 잘리지 않게 폭을 5% 덜 씀
        val wPx = with(density) { maxWidth.toPx() } * 0.95f
        val hPx = with(density) { maxHeight.toPx() }
        fun style(sp: Float) = TextStyle(
            fontSize = sp.sp, lineHeight = (sp * 1.08f).sp,
            fontFamily = if (latin) LogoFont else null, fontWeight = FontWeight.Black,
            letterSpacing = (-0.02f * sp).sp,
        )
        // 맞는 크기 찾기 (이분 탐색, sp 단위)
        val fitSp = remember(name, wPx, hPx) {
            var lo = 12f; var hi = 160f
            repeat(14) {
                val mid = (lo + hi) / 2
                val st = style(mid)
                val widest = words.maxOf { measurer.measure(it, st, maxLines = 1, softWrap = false).size.width }
                val total = words.size * with(density) { (mid * 1.08f).sp.toPx() }
                if (widest <= wPx && total <= hPx) lo = mid else hi = mid
            }
            lo
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = if (top) Arrangement.Top else Arrangement.Bottom) {
            words.forEach { w ->
                Text(w, color = Color.White, style = style(fitSp), maxLines = 1, softWrap = false)
            }
        }
      }
    }
}

/** 채널명마다 고정된 진한 배경색 (이름 해시로 고름) */
internal fun bannerColor(name: String): Color {
    val palette = listOf(
        0xFF534AB7, 0xFF0F6E56, 0xFF993C1D, 0xFF993556, 0xFF185FA5, 0xFF3B6D11, 0xFF854F0B, 0xFF5F5E5A
    )
    return Color(palette[Math.floorMod(name.hashCode(), palette.size)])
}

/** 재생기 음량 슬라이더: 손잡이를 동그랗게 키우고 터치 영역을 넓힘 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VolumeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    heavy: Boolean = false,   // 큰 재생기: 막대·손잡이를 굵게
) {
    val interaction = remember { MutableInteractionSource() }
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        modifier = modifier.height(if (heavy) 48.dp else 44.dp),
        interactionSource = interaction,
        thumb = {
            // 누를 때 모양이 변하지 않는 단순한 동그라미 손잡이
            Box(
                Modifier
                    .size(if (heavy) 28.dp else 22.dp)
                    .shadow(2.dp, CircleShape)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        },
        track = { state ->
            SliderDefaults.Track(sliderState = state, modifier = Modifier.height(if (heavy) 24.dp else 16.dp))
        }
    )
}
// ---------------- 프로그램 표시 도우미 ----------------

private val hm = SimpleDateFormat("HH:mm", Locale.KOREA)

private fun Program.label(): String =
    if (subTitle.isNullOrBlank()) title else "$title · $subTitle"

private fun Program.timeRange(): String =
    "${hm.format(Date(start))}–${hm.format(Date(stop))}"

// ---------------- 로고 ----------------

/** 곡 제목은 길면 옆으로 흐르게 (프로그램명 등은 기존처럼 …로 줄임) */
private fun songMarquee(on: Boolean): Modifier =
    if (on) Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1_500) else Modifier

@Composable
fun ChannelLogo(url: String?, name: String, modifier: Modifier = Modifier, fallback: String? = null) {
    val context = LocalContext.current
    var failed by remember(url, fallback) { mutableStateOf(false) }   // 받기가 끝났는데 그림이 없음
    // url(앨범아트·표지)을 못 받으면 fallback(채널 로고). 받는 동안엔 이미 받아 둔 그림을 바로 보여줌
    val bmp by produceState(
        initialValue = url?.let { LogoCache.peek(it) } ?: fallback?.let { LogoCache.peek(it) }, url, fallback
    ) {
        value = url?.let { LogoCache.get(context, it) } ?: fallback?.let { LogoCache.get(context, it) }
        failed = value == null
    }
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null && b.isSquarish()) {
            Image(
                bitmap = b,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (b != null) {
            // 가로·세로로 긴 로고(글자 로고 등)는 잘리지 않게 흰 바탕에 통째로
            Image(
                bitmap = b,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.White).padding(6.dp)
            )
        } else if (failed || (url.isNullOrBlank() && fallback.isNullOrBlank())) {
            NameTile(name)
        } else {
            Text(name.take(1), style = MaterialTheme.typography.titleMedium)   // 받는 동안
        }
    }
}

/** 로고가 없는 방송: 이름 해시 색 바탕에 이름을 크게 (아주 작은 칸은 첫 글자만) */
@Composable
private fun NameTile(name: String) {
    val clean = name.replace(Regex("\\([^)]*\\)"), " ").trim().ifEmpty { name }
    val words = clean.split(Regex("\\s+")).filter { w -> w.any { it.isLetterOrDigit() } }.take(3).ifEmpty { listOf("K") }
    val latin = clean.all { it.code < 128 }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().background(bannerColor(name)), contentAlignment = Alignment.Center) {
        if (maxWidth < 56.dp) {
            Text(name.take(1), color = Color.White, fontWeight = FontWeight.Black, fontSize = (maxWidth.value * 0.5f).sp)
        } else {
            val wPx = with(density) { maxWidth.toPx() } * 0.80f
            val hPx = with(density) { maxHeight.toPx() } * 0.72f
            fun tileStyle(sp: Float) = TextStyle(
                fontSize = sp.sp, lineHeight = (sp * 1.12f).sp,
                fontFamily = if (latin) LogoFont else null, fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            val fitSp = remember(name, wPx, hPx) {
                var lo = 9f; var hi = 36f
                repeat(12) {
                    val mid = (lo + hi) / 2
                    val st = tileStyle(mid)
                    val widest = words.maxOf { measurer.measure(it, st, maxLines = 1, softWrap = false).size.width }
                    val total = words.size * with(density) { (mid * 1.12f).sp.toPx() }
                    if (widest <= wPx && total <= hPx) lo = mid else hi = mid
                }
                lo
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                words.forEach { w -> Text(w, color = Color.White, style = tileStyle(fitSp), maxLines = 1, softWrap = false) }
            }
        }
    }
}

/** 거의 정사각인 그림인지 (꽉 채워 잘라 보여도 되는지) */
internal fun ImageBitmap.isSquarish(): Boolean = width.toFloat() / height in 0.8f..1.25f

/** 로고를 한 번 받아서 폰에 저장해두고 재사용 */
/** 로고 불러오기: 앱 내장 로고 우선, 없으면 인터넷에서 받아 폰에 저장해두고 재사용 */
object LogoCache {
    const val ASSET_PREFIX = "asset:///"

    private val memory = ConcurrentHashMap<String, ImageBitmap>()
    private const val MAX_SIDE = 512   // 표지 원본이 커도 이 크기 근처로 줄여서 읽음

    /** 이미 메모리에 있는 그림만 (네트워크·파일 안 읽음) */
    fun peek(url: String): ImageBitmap? = memory[url]

    suspend fun get(context: Context, url: String): ImageBitmap? =
        memory[url] ?: withContext(Dispatchers.IO) {
            runCatching {
                if (url.startsWith(ASSET_PREFIX)) {
                    val path = url.removePrefix(ASSET_PREFIX)
                    val bundled = runCatching {
                        context.assets.open(path).use { BitmapFactory.decodeStream(it) }
                    }.getOrNull()
                    if (bundled != null) return@runCatching bundled.asImageBitmap()
                    // 내장 로고가 없는 새 채널: 설정 파일의 logoBase 주소로 시도
                    val base = ChannelRepository.logoBase ?: return@runCatching null
                    return@runCatching download(context, base + path.substringAfterLast('/'))
                }
                download(context, url)
            }.onFailure {
                // 진단: 그림을 못 받은 이유 (주소는 앞부분만)
                android.util.Log.w("KRadio", "그림 받기 실패: ${url.take(60)} - ${it.message}")
            }.getOrNull()?.also { memory[url] = it }
        }

    private fun download(context: Context, url: String): ImageBitmap? {
        val dir = File(context.cacheDir, "logos").apply { mkdirs() }
        val file = File(dir, url.hashCode().toString())
        if (!file.exists()) {
            val tmp = File(dir, file.name + ".tmp")
            val conn = URI(RelaySettings.realUrl(url)).toURL().openConnection() as HttpURLConnection
            conn.connectTimeout = 5000
            conn.readTimeout = 10_000
            try {
                conn.inputStream.use { i -> tmp.outputStream().use { i.copyTo(it) } }
            } finally {
                conn.disconnect()
            }
            tmp.renameTo(file)
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        if (bmp == null) file.delete()   // 깨진 파일이면 다음에 다시 받게
        return bmp?.asImageBitmap()
    }
}

// ---------------- 아이콘 (라이브러리 없이 직접 정의) ----------------

internal fun svgIcon(name: String, d: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)).build()

private val IconPlay = svgIcon("play", "M8,5v14l11,-7z")
private val IconTileSize = svgIcon("tile_size", "M4,4h7v7H4V4zM13,4h7v7h-7V4zM4,13h7v7H4V13zM15,15h3v3h-3v-3zM13,13v7h7v-7h-7z")   // 타일 크기
private val IconAddChannel = svgIcon("add_channel", "M14,10H3v2h11V10zM14,6H3v2h11V6zM18,14v-4h-2v4h-4v2h4v4h2v-4h4v-2H18zM3,16h7v-2H3V16z")   // 목록 + 더하기
private val IconManageChannels = svgIcon("manage_channels", "M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z")   // 조절 막대
private val IconHistory = svgIcon("history",
    "M13,3a9,9 0,0 0,-9 9H1l3.89,3.89 0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42A8.95,8.95 0,0 0,13 21a9,9 0,0 0,0 -18zM12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08V8H12z")
private val IconChevronDown = svgIcon("chevdown", "M7.41,8.59L12,13.17l4.59,-4.58L18,10l-6,6 -6,-6z")
private val IconStop = svgIcon("stop", "M6,6h12v12H6z")
private val IconPrev = svgIcon("prev", "M6,6h2v12H6zM9.5,12l8.5,6V6z")
private val IconNext = svgIcon("next", "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z")
private val IconRadio = svgIcon(
    "radio",
    "M3.24,6.15C2.51,6.43 2,7.17 2,8v12c0,1.1 0.89,2 2,2h16c1.11,0 2,-0.9 2,-2V8c0,-1.11 -0.89,-2 -2,-2H8.3l8.26,-3.34L15.88,1 3.24,6.15zM7,20c-1.66,0 -3,-1.34 -3,-3s1.34,-3 3,-3 3,1.34 3,3 -1.34,3 -3,3zM20,12h-2v-2h-2v2H4V8h16v4z"
)
private val IconSettings = svgIcon(
    "settings",
    "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z"
)
private fun sleepRemainLabel(at: Long, now: Long): String {
    val min = ((at - now) / 60_000L).coerceAtLeast(0)
    return when {
        min < 1 -> "곧 꺼짐"
        min < 60 -> "${min}분 후 꺼짐"
        else -> "%d:%02d 후 꺼짐".format(min / 60, min % 60)
    }
}

private val IconSleep = svgIcon(
    "sleep",
    "M12.34,2.02C6.59,1.82 2,6.42 2,12c0,5.52 4.48,10 10,10c3.71,0 6.93,-2.02 8.66,-5.02C13.15,16.73 8.57,8.55 12.34,2.02z"
)
private val IconVolume = svgIcon(
    "volume",
    "M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z"
)
private val IconVolumeOff = svgIcon(
    "volume_off",
    "M16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v2.21l2.45,2.45c0.03,-0.2 0.05,-0.41 0.05,-0.63zM19,12c0,0.94 -0.2,1.82 -0.54,2.64l1.51,1.51C20.63,14.91 21,13.5 21,12c0,-4.28 -2.99,-7.86 -7,-8.77v2.06c2.89,0.86 5,3.54 5,6.71zM4.27,3L3,4.27 7.73,9H3v6h4l5,5v-6.73l4.25,4.25c-0.67,0.52 -1.42,0.93 -2.25,1.18v2.06c1.38,-0.31 2.63,-0.95 3.69,-1.81L19.73,21 21,19.73l-9,-9L4.27,3zM12,4L9.91,6.09 12,8.18V4z"
)
private val IconAlarm = svgIcon(
    "alarm",
    "M22,5.72l-4.6,-3.86 -1.29,1.53 4.6,3.86L22,5.72zM7.88,3.39L6.6,1.86 2,5.71l1.29,1.53 4.59,-3.85zM12.5,8H11v6l4.75,2.85 0.75,-1.23 -4,-2.37V8zM12,4c-4.97,0 -9,4.03 -9,9s4.02,9 9,9c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,20c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z"
)

/** 채널 로고 + 즐겨찾기면 오른쪽 아래 모서리에 걸친 별 (뒤 배경색 동그라미로 따서 배지처럼 구분) */
@Composable
private fun FavLogo(ch: Channel, favorite: Boolean, selected: Boolean, star: Dp, modifier: Modifier) {
    val edge = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    Box(modifier) {
        ChannelLogo(ch.logo, ch.name, Modifier.fillMaxSize())
        if (favorite) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 3.dp, y = 3.dp)
                    .size(star + 8.dp)
                    .background(edge, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(IconStar, contentDescription = "즐겨찾기", tint = FavStar, modifier = Modifier.size(star))
            }
        }
    }
}
/** 재생 중 표시 점 색 (밝은·어두운 화면 모두 잘 보이는 초록) */
private val PlayingGreen = Color(0xFF2EB85C)

private val IconStar = svgIcon(
    "star",
    "M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21z"
)
