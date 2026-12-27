package kr.ohnggni.kradio

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.isSystemInDarkTheme
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.ohnggni.kradio.ui.theme.KRadioTheme
import android.content.SharedPreferences
import android.widget.Toast
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.mutableIntStateOf
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.glance.appwidget.updateAll

private enum class Screen { MAIN, SETTINGS, MANAGE, GUIDE, SCHEDULE, NOTES, BROWSE }
/**
 * 이 프로세스에서 화면을 한 번이라도 만들었는지. 프로세스가 정리되면 false로 돌아감.
 * 폴드·회전(같은 프로세스)과, 오래 안 써서 정리된 뒤 화면 상태만 복원된 경우를 구분하는 데 씀
 */
@Volatile private var activityCreatedInProcess = false
// 마지막으로 화면이 내려갈 때 화면 구성 변경(폴드·회전) 때문이었는지. 그냥 나갈 때는 false
@Volatile private var stoppedForConfigChange = false
private const val CONFIG_RECHECK_MS = 15 * 60_000L  // 앱이 앞으로 나올 때 이만큼 지났으면 설정 다시 확인
class MainActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller by mutableStateOf<MediaController?>(null)

    private var base by mutableStateOf<List<Channel>>(emptyList())   // 기본 채널 (출처에서 받은 것)
    private var prefs by mutableStateOf(ChannelPrefsData())          // 사용자 채널 설정
    private val allChannels: List<Channel> get() = ChannelPrefs.applyOrder(base, prefs)
    private val channels: List<Channel> get() = ChannelPrefs.visible(base, prefs)

    private var epg by mutableStateOf<EpgData?>(null)
    private var now by mutableLongStateOf(System.currentTimeMillis())
    private var currentId by mutableStateOf<String?>(null)
    private var previewStation by mutableStateOf<WebStation?>(null)   // 인터넷 방송 찾기에서 미리 듣는 방송
    private var serviceNotice: String? = null   // 서비스가 보낸 지금 채널 안내 문구
    private var previewErrors = 0   // 미리 듣기 연결 실패 횟수 (2번이면 포기)
    private var isOn by mutableStateOf(false)
    private var status by mutableStateOf("채널 목록 불러오는 중...")
    private var song by mutableStateOf<String?>(null)   // 인터넷 방송이 보내 준 지금 곡 제목
    private var songArt by mutableStateOf<String?>(null) // 선곡 정보의 앨범아트 주소 (있을 때만)
    private var cover by mutableStateOf<String?>(null)   // 지금 프로그램의 표지 주소 (있을 때만)
    private var host by mutableStateOf<String?>(null)    // 지금 프로그램의 진행자 (표지 데이터 기준)
    private var songSpan by mutableStateOf<Pair<Long, Long>?>(null)   // 지금 곡 시작·끝 (선곡 정보)
    private var recent by mutableStateOf<List<String>>(emptyList())  // 방금 나온 곡 "HH:mm\t곡명\t가수"

    private var screen by mutableStateOf(Screen.MAIN)
    private var browseFrom = Screen.MAIN   // 인터넷 방송 찾기에서 뒤로 가면 돌아갈 화면
    private var manageFrom = Screen.SETTINGS   // 채널 관리에서 뒤로 가면 돌아갈 화면 (메인 버튼으로 오면 메인)
    private var warning by mutableStateOf<String?>(null)
    private var reloading by mutableStateOf(false)
    private var customConfig by mutableStateOf<String?>(null)
    private var customEpg by mutableStateOf<String?>(null)

    private var appVersionName = ""
    private var appVersionCode = 0L
    private var newVersion by mutableStateOf<String?>(null)    // 설치된 것보다 새 버전 이름
    private var updateNotice by mutableStateOf<String?>(null)  // 메인 화면 안내 카드

    private var startupMode by mutableStateOf(StartupSettings.MODE_NONE)
    private var startupChannel by mutableStateOf<String?>(null)
    private var pendingAutoStart = false   // 앱이 앞으로 나올 때 true
    private var recreated = false          // 폴드·회전으로 화면만 다시 만들어진 경우
    private var sleepAt by mutableStateOf<Long?>(null)
    private var showSleep by mutableStateOf(false)

    private var appVolume by mutableIntStateOf(100)
    private var textScale by mutableIntStateOf(TextScale.FOLLOW)   // 앱 안 글자 크기
    private var openBigOnPlay by mutableStateOf(true)   // 채널을 누르면 큰 재생기 열기
    private var bigOpen by mutableStateOf(false)   // 큰 재생기 열림 (폰에 저장 → 나갔다 와도 그대로)
    private var themeMode by mutableIntStateOf(ThemeMode.FOLLOW)   // 폰 설정 따름 / 밝게 / 어둡게 / 일몰~일출 / 시간 지정
    private var themeRev by mutableIntStateOf(0)                     // 테마 시간 설정이 바뀔 때마다 +1
    private var downIds by mutableStateOf<Set<String>>(emptySet())  // 서버 점검에서 문제 있는 채널
    private var channelTab by mutableIntStateOf(ChannelTab.LIST)     // 메인 화면 채널 탭

    private var volumeSync by mutableStateOf(false)

    private var configLoadedAt = 0L   // 채널 설정을 마지막으로 받은 시각

    private var schedules by mutableStateOf<List<PlaySchedule>>(emptyList())

    private var pendingShortcutChannel: String? = null   // 바로가기로 열렸을 때 재생할 채널

    // 켜짐 예약 실패 알림용 권한 (안드로이드 13 이상)
    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // 안드로이드 오토 연결 중이면 음량 줄을 앱 음량으로
    private var carMode by mutableStateOf(false)

    private var sysVol by mutableIntStateOf(0)
    private var sysMax by mutableIntStateOf(15)
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }

    // 폰 볼륨 버튼 등으로 시스템 음량이 바뀌면 슬라이더도 따라 움직이게
    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = readSystemVolume()
    }
    private val sleepPrefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == SleepTimer.KEY) sleepAt = SleepTimer.get(this)
        if (key == AppVolume.KEY) appVolume = AppVolume.get(this)   // 위젯에서 바꾼 앱 음량 반영
        if (key == TextScale.KEY) textScale = TextScale.get(this)
        if (key == OpenBigOnPlay.KEY) openBigOnPlay = OpenBigOnPlay.get(this)
        if (key == ThemeMode.KEY || key == ThemeMode.KEY_FROM || key == ThemeMode.KEY_TO) {
            themeMode = ThemeMode.get(this)
            themeRev++
        }
        if (key == CarLink.KEY) carMode = CarLink.isConnected(this)   // 재생 서비스가 저장한 오토 연결 상태
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        packageManager.getPackageInfo(packageName, 0).let {
            appVersionName = it.versionName.orEmpty()
            appVersionCode = PackageInfoCompat.getLongVersionCode(it)
        }
        RadioDirectory.userAgent = "KRadio/$appVersionName"
        RelaySettings.init(this)

        // 보고 있는 중에 폴드 접기/펴기·회전으로 화면만 다시 만들어질 때는 자동 재생하지 않음
        // - 프로세스가 새로 시작됐으면(오래 안 써서 정리됨) 새로 켠 것으로 봄 (1.10.1)
        // - 앱을 나가 있는 동안 폴드 상태 등이 바뀌어 돌아올 때 다시 만들어진 것도 새로 켠 것으로 봄 (1.11.1)
        recreated = savedInstanceState != null && activityCreatedInProcess && stoppedForConfigChange
        if (savedInstanceState != null) {
            DiagLog.write(this, "화면 다시 만듦: 같은 프로세스=$activityCreatedInProcess, 보던 중 구성 변경=$stoppedForConfigChange → ${if (recreated) "자동 재생 안 함" else "새로 켠 것으로 봄"}")
        }
        activityCreatedInProcess = true
        handleOpenBig(intent)   // 알림·위젯으로 처음 켠 경우 (onStart가 저장값을 다시 읽음)
        handleShortcut(intent)
        startupMode = StartupSettings.mode(this)
        startupChannel = StartupSettings.fixedChannel(this)
        appVolume = AppVolume.get(this)
        volumeSync = AppVolume.isSync(this)
        schedules = PlaySchedules.read(this)
        ScheduleAlarms.rescheduleAll(this)

        customConfig = SourceSettings.customConfigUrl(this)
        customEpg = SourceSettings.customEpgUrl(this)

        downIds = StreamStatus.cached(this)
        channelTab = ChannelTab.get(this)
        lifecycleScope.launch {
            prefs = ChannelPrefs.read(this@MainActivity)
            try {
                base = ChannelRepository.load(this@MainActivity)
                status = ""
            } catch (e: Exception) {
                status = "채널 정보를 불러올 수 없어요"
            }
            configLoadedAt = System.currentTimeMillis()
            updateWarning()
            updateUpdateInfo()
            Shortcuts.update(this@MainActivity, channels, prefs.favorites)
            tryPlayShortcut()
            tryAutoStart()

            // 화면이 보이는 동안 매 분 정각마다 편성 정보 갱신
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // 재생 서비스 등이 새 편성표를 받으면 바로 화면에 반영 (메모리에서 읽으므로 다시 받지 않음)
                launch {
                    EpgRepository.downloadedAt.collect { at ->
                        if (at <= 0L) return@collect
                        runCatching {
                            EpgRepository.load(this@MainActivity, SourceSettings.epgUrl(this@MainActivity))
                        }.getOrNull()?.let { epg = it }
                        now = System.currentTimeMillis()
                    }
                }
                var tick = 0
                while (true) {
                    // 방송 점검 결과: 앞으로 나올 때 바로, 보고 있는 동안 5분마다
                    if (tick++ % 5 == 0) launch { downIds = StreamStatus.refresh(this@MainActivity) }
                    runCatching {
                        EpgRepository.load(this@MainActivity, SourceSettings.epgUrl(this@MainActivity))
                    }.getOrNull()?.let { epg = it }
                    now = System.currentTimeMillis()
                    sleepAt = SleepTimer.get(this@MainActivity)
                    updateWarning()
                    delay(60_000L - now % 60_000L)
                }
            }
        }

        textScale = TextScale.get(this)
        openBigOnPlay = OpenBigOnPlay.get(this)
        bigOpen = BigPlayerState.get(this)
        themeMode = ThemeMode.get(this)
        ThemeAlarm.schedule(this)   // 위젯 밝기 전환 알람이 빠졌어도 앱을 열면 다시 걸림
        setContent {
            val sysDark = isSystemInDarkTheme()
            // 매분 갱신되는 now로 일몰~일출·시간 지정 전환 반영
            val dark = remember(themeMode, themeRev, now, sysDark) {
                ThemeMode.appDark(this@MainActivity, sysDark, now)
            }
            // 앱이 열려 있을 때 밝기가 바뀌면 위젯도 바로 맞춤 (알람을 기다리지 않음)
            LaunchedEffect(dark) { runCatching { WidgetUpdater.push(this@MainActivity) } }
            val themeFrom = remember(themeRev) { ThemeMode.darkFrom(this@MainActivity) }
            val themeTo = remember(themeRev) { ThemeMode.darkTo(this@MainActivity) }
            KRadioTheme(darkTheme = dark) {
            AppTextScale(textScale) {
                BackHandler(enabled = screen != Screen.MAIN) {
                    screen = when (screen) {
                        Screen.SETTINGS -> Screen.MAIN
                        Screen.SCHEDULE -> Screen.MAIN
                        Screen.BROWSE -> browseFrom
                        Screen.MANAGE -> manageFrom
                        else -> Screen.SETTINGS
                    }
                }

                when (screen) {
                    Screen.MAIN -> {
                        MainScreen(
                            channels = channels,
                            downIds = downIds,
                            favorites = prefs.favorites,
                            tab = channelTab,
                            onTab = { channelTab = it; ChannelTab.set(this, it) },
                            epg = epg,
                            now = now,
                            currentId = currentId,
                            isOn = isOn,
                            status = status,
                            song = song,
                            songArt = songArt,
                            cover = cover,
                            host = host,
                            recent = recent,
                            songSpan = songSpan,
                            enabled = controller != null,
                            onChannelClick = { playChannel(it) },
                            openBigOnPlay = openBigOnPlay,
                            bigOpen = bigOpen,
                            onBigChange = { setBig(it) },
                            onPlayStop = { playStop() },
                            onPrev = { controller?.seekToPrevious() },
                            onNext = { controller?.seekToNext() },
                            warning = warning,
                            updateNotice = updateNotice,
                            onUpdate = { openUpdate() },
                            onDismissUpdate = { dismissUpdate() },
                            onOpenSettings = { screen = Screen.SETTINGS },
                            sleepAt = sleepAt,
                            onOpenSleep = { showSleep = true },
                            appVolume = appVolume,
                            volumeSync = volumeSync,
                            sysVol = sysVol,
                            sysMax = sysMax,
                            onAppVolume = { changeAppVolume(it) },
                            onSysVolume = { setSysVolume(it) },
                            onToggleSync = { on ->
                                AppVolume.setSync(this, on)
                                volumeSync = on
                                // 시스템 모드로 바꾸면 안 보이는 앱 증폭이 남지 않게 100%로
                                if (on) {
                                    AppVolume.set(this, 100)
                                    appVolume = 100
                                }
                                readSystemVolume()
                            },
                            onToggleMute = { toggleMute() },
                            carMode = carMode,
                            hasSchedules = schedules.any { it.enabled },
                            onOpenSchedules = { screen = Screen.SCHEDULE },
                            onOpenBrowse = { browseFrom = Screen.MAIN; screen = Screen.BROWSE },
                            onOpenManage = { manageFrom = Screen.MAIN; screen = Screen.MANAGE },
                            extra = previewChannel(),
                        )
                        if (showSleep) {
                            SleepTimerDialog(
                                sleepAt = sleepAt,
                                programs = channels.firstOrNull { it.id == currentId }
                                    ?.let { ch -> epg?.upcoming(ch.epg, System.currentTimeMillis() + 60_000L) }
                                    ?: emptyList(),
                                onSetAt = { setSleep(it) },
                                onCancelTimer = { setSleep(null) },
                                onDismiss = { showSleep = false },
                            )
                        }
                    }

                    Screen.SETTINGS -> SettingsScreen(
                        customConfig = customConfig,
                        customEpg = customEpg,
                        configError = ChannelRepository.lastError,
                        epgError = EpgRepository.lastError,
                        reloading = reloading,
                        onBack = { screen = Screen.MAIN },
                        onOpenManage = { manageFrom = Screen.SETTINGS; screen = Screen.MANAGE },
                        onOpenGuide = { screen = Screen.GUIDE },
                        onSaveConfig = { url ->
                            SourceSettings.setCustomConfigUrl(this, url)
                            customConfig = SourceSettings.customConfigUrl(this)
                            reloadSources()
                        },
                        onSaveEpg = { url ->
                            SourceSettings.setCustomEpgUrl(this, url)
                            customEpg = SourceSettings.customEpgUrl(this)
                            reloadSources()
                        },
                        onReload = { reloadSources() },
                        appVersion = appVersionName,
                        newVersion = newVersion,
                        onOpenUpdate = { openUpdate() },
                        onOpenNotes = { screen = Screen.NOTES },
                        channels = channels,
                        startupMode = startupMode,
                        startupChannel = startupChannel,
                        textScale = textScale,
                        onSaveTextScale = { TextScale.set(this, it) },
                        openBigOnPlay = openBigOnPlay,
                        onSetOpenBigOnPlay = { OpenBigOnPlay.set(this, it) },
                        themeMode = themeMode,
                        themeFrom = themeFrom,
                        themeTo = themeTo,
                        onSaveThemeMode = { mode, from, to ->
                            ThemeMode.save(this, mode, from, to)
                            ThemeAlarm.schedule(this)
                            lifecycleScope.launch { WidgetUpdater.push(this@MainActivity) }   // 위젯 색도 바로 반영
                        },
                        onSaveStartup = { mode, id ->
                            StartupSettings.save(this, mode, id)
                            startupMode = mode
                            startupChannel = id
                        },
                    )

                    Screen.MANAGE -> ChannelManageScreen(
                        all = allChannels,
                        defaults = base.associateBy { it.id },
                        hidden = prefs.hidden,
                        overrides = prefs.overrides,
                        favorites = prefs.favorites,
                        onToggleFavorite = { toggleFavorite(it) },
                        onBack = { screen = manageFrom },
                        onReorder = { ids -> updatePrefs(prefs.copy(order = ids)) },
                        onToggleVisible = { id, visible ->
                            updatePrefs(
                                prefs.copy(hidden = if (visible) prefs.hidden - id else prefs.hidden + id)
                            )
                        },
                        onAdd = { name, url, logo -> addCustom(name, url, logo.ifBlank { null }) },
                        onOpenBrowse = { browseFrom = Screen.MANAGE; screen = Screen.BROWSE },
                        onEdit = { id, name, url, logo -> editChannel(id, name, url, logo) },
                        onResetChannel = { id -> updatePrefs(prefs.copy(overrides = prefs.overrides - id)) },
                        onDelete = { id -> deleteCustom(id) },
                        onResetAll = { resetAll() },
                    )
                    Screen.BROWSE -> BrowseScreen(
                        addedUrls = prefs.custom.mapNotNull { it.url }.toSet(),
                        onAdd = { st ->
                            addCustom(st.name, st.url, st.logo, st.sub.takeIf { RelaySettings.isRelay(st.url) })
                            Toast.makeText(this, "'${st.name}' 추가했어요", Toast.LENGTH_SHORT).show()
                        },
                        onAddManual = { name, url, logo ->
                            addCustom(name, url, logo.ifBlank { null })
                            Toast.makeText(this, "'$name' 추가했어요", Toast.LENGTH_SHORT).show()
                        },
                        onPreview = { togglePreview(it) },
                        preview = previewStation?.takeIf { currentId == previewId(it) },
                        previewOn = isOn,
                        previewStatus = status,
                        onPreviewStop = { previewStation?.let { togglePreview(it) } },
                        onBack = { screen = browseFrom },
                    )
                    Screen.GUIDE -> GuideScreen(onBack = { screen = Screen.SETTINGS })
                    Screen.NOTES -> ReleaseNotesScreen(
                        appVersion = appVersionName,
                        onBack = { screen = Screen.SETTINGS },
                    )
                    Screen.SCHEDULE -> ScheduleScreen(
                        schedules = schedules,
                        channels = channels,
                        epg = epg,
                        onBack = { screen = Screen.MAIN },
                        onSave = { saveSchedule(it) },
                        onDelete = { deleteSchedule(it) },
                    )
                }
            }   // AppTextScale
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // 폴드·회전으로 다시 만들어진 경우만 빼고, 앱이 앞으로 나올 때마다 자동 재생 여부 판단
        pendingAutoStart = !recreated
        recreated = false
        sleepAt = SleepTimer.get(this)
        schedules = PlaySchedules.read(this)
        getSharedPreferences(ChannelPrefs.PREFS, MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(sleepPrefListener)
        readSystemVolume()
        appVolume = AppVolume.get(this)
        contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, volumeObserver)
        carMode = CarLink.isConnected(this)
        // 설정을 받은 지 오래됐으면 다시 확인 (새 버전 알림, 방송 주소 변경 반영)
        if (configLoadedAt > 0 && System.currentTimeMillis() - configLoadedAt > CONFIG_RECHECK_MS) {
            lifecycleScope.launch {
                runCatching { ChannelRepository.load(this@MainActivity) }.onSuccess { base = it }
                configLoadedAt = System.currentTimeMillis()
                updateWarning()
                updateUpdateInfo()
            }
        }
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            val c = future.get()
            controller = c
            isOn = c.playWhenReady
            currentId = c.currentMediaItem?.mediaId
            song = c.mediaMetadata.extras?.getString(SONG_EXTRA)
            songArt = c.mediaMetadata.extras?.getString(SONG_ART_EXTRA)
            cover = c.mediaMetadata.extras?.getString(COVER_EXTRA)
            host = c.mediaMetadata.extras?.getString(HOST_EXTRA)
            recent = c.mediaMetadata.extras?.getStringArrayList(RECENT_EXTRA) ?: emptyList()
            songSpan = spanOf(c.mediaMetadata.extras)
            c.addListener(object : Player.Listener {
                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                    song = mediaMetadata.extras?.getString(SONG_EXTRA)
                    songArt = mediaMetadata.extras?.getString(SONG_ART_EXTRA)
                    cover = mediaMetadata.extras?.getString(COVER_EXTRA)
                    host = mediaMetadata.extras?.getString(HOST_EXTRA)
                    recent = mediaMetadata.extras?.getStringArrayList(RECENT_EXTRA) ?: emptyList()
                    songSpan = spanOf(mediaMetadata.extras)
                    // 서비스가 붙인 안내(연결 안 됨·인터넷 없음·소리 없음): 상태 줄에 표시, 풀리면 지움
                    val n = mediaMetadata.extras?.getString(NOTICE_EXTRA)
                    serviceNotice = n
                    if (n != null) status = n
                    else if (status in setOf(SILENT_TEXT, UNREACHABLE_TEXT, RELAY_TEXT, OFFLINE_TEXT)) status = ""
                }
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    isOn = playWhenReady
                    sleepAt = SleepTimer.get(this@MainActivity)
                }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    currentId = mediaItem?.mediaId
                }
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) status = ""
                }
                override fun onPlayerError(error: PlaybackException) {
                    // 미리 듣기는 계속 재연결하지 않고 두 번 실패하면 멈춤 (꺼진 방송이 많아서)
                    if (currentId?.startsWith(PREVIEW_PREFIX) == true && ++previewErrors >= 2) {
                        controller?.run { pause(); stop() }
                        status = "지금 안 나오는 방송이에요"
                        return
                    }
                    status = serviceNotice ?: "연결 끊김 · 재연결 중..."   // 안내가 떠 있으면 덮어쓰지 않음
                }
            })
            tryPlayShortcut()
            tryAutoStart()
        }, MoreExecutors.directExecutor())
    }

    override fun onStop() {
        stoppedForConfigChange = isChangingConfigurations
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        getSharedPreferences(ChannelPrefs.PREFS, MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(sleepPrefListener)
        contentResolver.unregisterContentObserver(volumeObserver)
        super.onStop()
    }

    // ---------------- 데이터 출처 ----------------

    private fun reloadSources() {
        lifecycleScope.launch {
            reloading = true
            downIds = StreamStatus.refresh(this@MainActivity)
            runCatching { ChannelRepository.load(this@MainActivity) }
                .onSuccess {
                    base = it
                    if (status.startsWith("채널 정보")) status = ""
                }
            // 예상 못 한 오류가 나도 앱이 종료되지 않고 기존 편성표 유지
            runCatching {
                EpgRepository.load(this@MainActivity, SourceSettings.epgUrl(this@MainActivity), force = true)
            }.getOrNull()?.let { epg = it }
            now = System.currentTimeMillis()
            updateWarning()
            updateUpdateInfo()
            reloading = false
        }
    }

    /** 원격 접속 실패 시 메인 화면에 띄울 안내 문구 */
    private fun updateWarning() {
        val cfgErr = ChannelRepository.lastError != null
        val epgErr = EpgRepository.lastError != null
        if (!cfgErr && !epgErr) {
            warning = null
            return
        }
        val what = listOfNotNull(
            if (cfgErr) "채널 정보" else null,
            if (epgErr) "편성표" else null
        ).joinToString("·")
        val failedDefault =
            (cfgErr && customConfig == null) || (epgErr && customEpg == null && customConfig == null)
        warning = if (failedDefault) {
            "$what 기본 서버에 연결할 수 없어요. 저장된 정보로 표시 중이에요. 계속 안 되면 설정에서 다른 데이터 주소를 지정해 보세요."
        } else {
            "$what 서버(직접 지정한 주소)에 연결할 수 없어요. 설정에서 주소를 확인해 주세요."
        }
    }
    // ---------------- 업데이트 ----------------

    /** 설정 파일의 최신 버전과 비교해서 안내 여부 결정 */
    private fun updateUpdateInfo() {
        val latest = ChannelRepository.latestVersionCode
        newVersion = if (latest != null && latest > appVersionCode) {
            ChannelRepository.latestVersionName ?: "새 버전"
        } else null
        val dismissed = getSharedPreferences(ChannelPrefs.PREFS, MODE_PRIVATE)
            .getLong("dismissed_update", 0L)
        updateNotice = if (newVersion != null && latest != dismissed) {
            "새 버전 ${newVersion}이 나왔어요"
        } else null
    }

    private fun openUpdate() {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SourceSettings.updateUrl())))
        }
    }

    /** '나중에': 이 버전에 대해서는 다시 안내하지 않음 (더 새 버전이 나오면 다시 표시) */
    private fun dismissUpdate() {
        ChannelRepository.latestVersionCode?.let {
            getSharedPreferences(ChannelPrefs.PREFS, MODE_PRIVATE)
                .edit().putLong("dismissed_update", it).apply()
        }
        updateNotice = null
    }
    // ---------------- 채널 설정 ----------------

    /** 저장하면 서비스가 감지해서 재생 목록에 바로 반영 */
    private fun updatePrefs(newPrefs: ChannelPrefsData) {
        prefs = newPrefs
        ChannelPrefs.write(this, newPrefs)
        Shortcuts.update(this, channels, newPrefs.favorites)   // 즐겨찾기·이름·로고·숨김 반영
        lifecycleScope.launch { runCatching { WidgetUpdater.push(this@MainActivity) } }
    }

    private fun addCustom(name: String, url: String, logo: String?, sub: String? = null) {
        val ch = Channel(
            id = ChannelPrefs.newCustomId(),
            name = name,
            group = sub ?: ChannelPrefs.CUSTOM_GROUP,
            type = "direct",
            url = url,
            logo = logo,
            sub = sub,
            epg = url.takeIf { RelaySettings.isRelay(it) },
        )
        updatePrefs(
            prefs.copy(
                custom = prefs.custom + ch,
                order = allChannels.map { it.id } + ch.id
            )
        )
    }

    private fun deleteCustom(id: String) {
        updatePrefs(
            prefs.copy(
                custom = prefs.custom.filterNot { it.id == id },
                order = prefs.order - id,
                hidden = prefs.hidden - id,
                favorites = prefs.favorites - id
            )
        )
    }
    private fun toggleFavorite(id: String) {
        val favs = prefs.favorites
        when {
            id in favs -> updatePrefs(prefs.copy(favorites = favs - id))
            favs.size >= ChannelPrefs.MAX_FAVORITES -> Toast.makeText(
                this, "즐겨찾기는 ${ChannelPrefs.MAX_FAVORITES}개까지 지정할 수 있어요", Toast.LENGTH_SHORT
            ).show()
            else -> updatePrefs(prefs.copy(favorites = favs + id))
        }
    }

    // ---------------- 바로가기 ----------------

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenBig(intent)
        handleShortcut(intent)
        tryPlayShortcut()
    }

    /** 알림·제어센터·위젯에서 열었으면 메인 화면 + 큰 재생기 */
    private fun handleOpenBig(i: Intent?) {
        if (i?.getBooleanExtra(EXTRA_OPEN_BIG, false) == true) {
            i.removeExtra(EXTRA_OPEN_BIG)   // 화면 회전 등으로 다시 처리되지 않게
            screen = Screen.MAIN
            setBig(true)
        }
    }

    private fun setBig(v: Boolean) {
        bigOpen = v
        BigPlayerState.set(this, v)
    }

    private fun handleShortcut(i: Intent?) {
        if (i?.action == Shortcuts.ACTION_PLAY) {
            pendingShortcutChannel = i.getStringExtra(Shortcuts.EXTRA_CHANNEL)
            i.action = null   // 화면 회전 등으로 다시 처리되지 않게
        }
    }

    private fun tryPlayShortcut() {
        val id = pendingShortcutChannel ?: return
        if (controller == null || channels.isEmpty()) return
        pendingShortcutChannel = null
        channels.firstOrNull { it.id == id }?.let { playChannel(it) }
            ?: Toast.makeText(this, "채널을 찾을 수 없어요", Toast.LENGTH_SHORT).show()
    }

    /** 내 채널은 직접 수정, 기본 채널은 바뀐 항목만 따로 저장 */
    private fun editChannel(id: String, name: String, url: String, logo: String) {
        val custom = prefs.custom.firstOrNull { it.id == id }
        if (custom != null) {
            val updated = custom.copy(name = name, url = url, logo = logo.ifBlank { null })
            updatePrefs(prefs.copy(custom = prefs.custom.map { if (it.id == id) updated else it }))
            return
        }
        val def = base.firstOrNull { it.id == id } ?: return
        val o = ChannelOverride(
            name = name.takeIf { it.isNotBlank() && it != def.name },
            url = url.takeIf { it.isNotBlank() && it != def.url },
            logo = logo.takeIf { it.isNotBlank() && it != def.logo },
        )
        updatePrefs(
            prefs.copy(overrides = if (o.isEmpty()) prefs.overrides - id else prefs.overrides + (id to o))
        )
    }

    /** 순서·숨김·수정 초기화 + 출처에서 다시 받기 (내 채널은 유지) */
    private fun resetAll() {
        lifecycleScope.launch {
            runCatching { ChannelRepository.load(this@MainActivity) }.onSuccess { base = it }
            updatePrefs(prefs.copy(order = emptyList(), hidden = emptySet(), overrides = emptyMap()))
        }
    }

    // ---------------- 재생 ----------------
    private fun readSystemVolume() {
        sysMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        sysVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    }
    private fun changeAppVolume(v: Int) {
        AppVolume.set(this, v)
        appVolume = v
        // 처음으로 100%를 넘기면 증폭 한계를 한 번만 안내
        val sp = getSharedPreferences(ChannelPrefs.PREFS, MODE_PRIVATE)
        if (v > 100 && !sp.getBoolean("boost_tip_shown", false)) {
            sp.edit().putBoolean("boost_tip_shown", true).apply()
            Toast.makeText(
                this,
                "100%를 넘으면 증폭돼요. 원래 소리가 큰 방송은 조금만 커져요.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun setSysVolume(v: Int) {
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) }
        sysVol = v
    }

    /** 스피커 아이콘: 음소거 ↔ 직전 음량으로 복원 */
    private fun toggleMute() {
        val sp = getSharedPreferences(ChannelPrefs.PREFS, MODE_PRIVATE)
        if (volumeSync && !carMode) {
            if (sysVol > 0) {
                sp.edit().putInt("sys_before_mute", sysVol).apply()
                setSysVolume(0)
            } else {
                val restore = sp.getInt("sys_before_mute", 0).takeIf { it > 0 }
                    ?: (sysMax / 2).coerceAtLeast(1)
                setSysVolume(restore)
            }
        } else {
            if (appVolume > 0) {
                sp.edit().putInt("app_before_mute", appVolume).apply()
                changeAppVolume(0)
            } else {
                changeAppVolume(sp.getInt("app_before_mute", 100).takeIf { it > 0 } ?: 100)
            }
        }
    }
    // ---------------- 켜짐 예약 ----------------

    private fun saveSchedule(s: PlaySchedule) {
        val isNew = schedules.none { it.id == s.id }
        schedules = schedules.filterNot { it.id == s.id } + s
        PlaySchedules.write(this, schedules)
        ScheduleAlarms.rescheduleAll(this)   // 시스템에 정시 실행 등록
        // 실패 알림용 권한은 새 예약을 추가할 때만 물어봄 (스위치·수정·되돌리기 때는 안 물음)
        if (isNew && Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun deleteSchedule(id: String) {
        ScheduleAlarms.cancel(this, id)
        schedules = schedules.filterNot { it.id == id }
        PlaySchedules.write(this, schedules)
    }
    /** 꺼짐 예약 설정/해제. 이미 지났거나 1분 안에 오는 시각은 받지 않음 */
    private fun setSleep(at: Long?) {
        if (at != null && at < System.currentTimeMillis() + 60_000L) {
            Toast.makeText(this, "이미 지났거나 곧 끝나는 시각이에요", Toast.LENGTH_SHORT).show()
            return   // 예약 창은 열어둔 채로 다시 고를 수 있게
        }
        SleepTimer.set(this, at)
        sleepAt = at
        showSleep = false
    }
    /** 앱이 앞으로 나왔을 때 설정에 따라 자동 재생 */
    private fun tryAutoStart() {
        // 바로가기로 연 경우엔 시작 시 재생 설정보다 바로가기 채널이 우선
        if (pendingShortcutChannel != null) {
            if (pendingAutoStart) DiagLog.write(this, "자동 재생 건너뜀: 바로가기로 열림")
            pendingAutoStart = false
            return
        }
        if (!pendingAutoStart) return
        val c = controller ?: return
        if (channels.isEmpty()) return
        pendingAutoStart = false
        if (c.playWhenReady) {   // 재생 중이면 그대로
            DiagLog.write(this, "자동 재생 건너뜀: 이미 재생 중")
            return
        }

        // 재생 서비스가 새로 시작됐거나(목록 없음) 정지한 지 오래됐을 때만 '새로 켠 것'으로 봄
        val stoppedAt = getSharedPreferences(ChannelPrefs.PREFS, MODE_PRIVATE).getLong("stopped_at", 0L)
        val fresh = c.mediaItemCount == 0
        val longIdle = System.currentTimeMillis() - stoppedAt > StartupSettings.AUTO_START_IDLE_MS
        val why = "서비스 새로 시작=$fresh, 정지 시각=${DiagLog.time(stoppedAt)}"
        if (!fresh && !longIdle) {
            DiagLog.write(this, "자동 재생 건너뜀: 정지 후 10분 안 지남 ($why)")
            return
        }
        val id = StartupSettings.launchChannelId(this, channels)
        if (id == null) {
            DiagLog.write(this, "자동 재생 건너뜀: 시작 시 재생 설정 꺼짐 ($why)")
            return
        }
        DiagLog.write(this, "자동 재생: $id ($why)")
        channels.firstOrNull { it.id == id }?.let { playChannel(it) }
    }

    private fun playChannel(ch: Channel) {
        val c = controller ?: return
        status = "${ch.name} 연결 중..."
        currentId = ch.id
        c.setMediaItem(MediaItem.Builder().setMediaId(ch.id).build())
        c.prepare()
        c.play()
    }

    // ---------------- 인터넷 방송 미리 듣기 ----------------

    private fun previewId(st: WebStation) = PREVIEW_PREFIX + Integer.toHexString(st.url.hashCode())

    /** 미리 듣는 방송을 하단 재생기에 보여줄 임시 채널 (채널 목록엔 안 들어감) */
    private fun previewChannel(): Channel? = previewStation?.let {
        Channel(id = previewId(it), name = it.name, group = "미리 듣기", type = "direct", url = it.url, logo = it.logo,
            sub = it.sub.takeIf { _ -> RelaySettings.isRelay(it.url) },
            epg = it.url.takeIf { u -> RelaySettings.isRelay(u) })
    }

    /** 같은 방송을 듣는 중이면 정지, 아니면 그 방송만 재생 */
    private fun togglePreview(st: WebStation) {
        val c = controller ?: return
        val id = previewId(st)
        if (currentId == id && c.playWhenReady) {
            c.pause()
            c.stop()
            return
        }
        previewStation = st
        previewErrors = 0
        status = "${st.name} 연결 중..."
        currentId = id
        val extras = Bundle().apply {
            putString(PREVIEW_NAME, st.name)
            st.logo?.let { putString(PREVIEW_LOGO, it) }
        }
        c.setMediaItem(
            MediaItem.Builder()
                .setMediaId(id)
                .setRequestMetadata(
                    MediaItem.RequestMetadata.Builder()
                        .setMediaUri(android.net.Uri.parse(st.url))
                        .setExtras(extras)
                        .build()
                )
                .build()
        )
        c.prepare()
        c.play()
    }

    /** 재생 중이면 정지, 멈춰 있으면 재생 (처음이면 마지막 채널부터) */
    private fun playStop() {
        val c = controller ?: return
        when {
            c.playWhenReady -> {
                c.pause()
                c.stop()
            }
            c.mediaItemCount > 0 -> {
                c.prepare()
                c.play()
            }
            else -> {
                val targetId = StartupSettings.resumeChannelId(this, channels)
                (channels.firstOrNull { it.id == targetId } ?: channels.firstOrNull())
                    ?.let { playChannel(it) }
            }
        }
    }
}

/** 항목 extras의 곡 시작·끝 시각 (없으면 null) */
private fun spanOf(b: android.os.Bundle?): Pair<Long, Long>? {
    val s = b?.getLong(SONG_START_EXTRA, 0L) ?: 0L
    val e = b?.getLong(SONG_END_EXTRA, 0L) ?: 0L
    return if (s > 0 && e > s) s to e else null
}
