package kr.ohnggni.kradio

import android.content.Context
import org.json.JSONObject

/** 데이터 출처 설정 (기본값은 화면에 주소를 노출하지 않음) */
object SourceSettings {
    /** 기본 채널 설정(암호문) 주소: 빌드할 때 비공개 secrets.properties에서 들어옴 */
    internal val DEFAULT_CONFIG_URL: String get() = BuildConfig.CONFIG_URL
    /** 1.10.1 이하의 기본 주소. 업데이트 직후 오프라인이면 그때 저장해 둔 설정으로 시작하려고 남겨 둠 */
    internal const val LEGACY_CONFIG_URL =
        "https://raw.githubusercontent.com/ohnggni/k_radio_android/config/channels.json"
    internal const val DEFAULT_EPG_URL =
        "https://raw.githubusercontent.com/ohnggni/k_radio_android/epg/xmltv.xml"

    internal const val DEFAULT_UPDATE_URL =
        "https://drive.google.com/drive/folders/1U7HPF74C_B9WWrs1177V78zh0L0NzzrR?usp=sharing"
    const val KEY_CONFIG = "source_config_url"
    const val KEY_EPG = "source_epg_url"

    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)

    /** 직접 지정한 주소 (null = 기본값 사용) */
    fun customConfigUrl(c: Context): String? = sp(c).getString(KEY_CONFIG, null)
    fun customEpgUrl(c: Context): String? = sp(c).getString(KEY_EPG, null)

    fun setCustomConfigUrl(c: Context, url: String?) = set(c, KEY_CONFIG, url)
    fun setCustomEpgUrl(c: Context, url: String?) = set(c, KEY_EPG, url)

    private fun set(c: Context, key: String, url: String?) {
        sp(c).edit().apply {
            if (url.isNullOrBlank()) remove(key) else putString(key, url.trim())
        }.apply()
    }

    /** 실제로 쓸 채널 설정 주소 */
    fun configUrl(c: Context): String = customConfigUrl(c) ?: DEFAULT_CONFIG_URL

    /** 실제로 쓸 EPG 주소: 직접 지정 → 채널 설정 파일의 epgUrl → 기본값 */
    fun epgUrl(c: Context): String =
        customEpgUrl(c) ?: ChannelRepository.epgUrl ?: DEFAULT_EPG_URL

    /** 업데이트 다운로드 주소: 설정 파일의 updateUrl → 기본 드라이브 폴더 */
    fun updateUrl(): String = ChannelRepository.updateUrl ?: DEFAULT_UPDATE_URL
}


/** 시작 시 재생 설정 (앱을 새로 켤 때 + 블루투스 재생 버튼) */
object StartupSettings {
    const val MODE_NONE = "none"
    const val MODE_LAST = "last"
    const val MODE_FIXED = "fixed"

    /** 정지 후 이 시간이 지나 앱을 다시 열면 새로 켠 것으로 보고 자동 재생 */
    const val AUTO_START_IDLE_MS = 10 * 60 * 1000L

    private const val KEY_MODE = "startup_mode"
    private const val KEY_CHANNEL = "startup_channel"

    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)

    fun mode(c: Context): String = sp(c).getString(KEY_MODE, MODE_NONE) ?: MODE_NONE
    fun fixedChannel(c: Context): String? = sp(c).getString(KEY_CHANNEL, null)

    fun save(c: Context, mode: String, channelId: String?) {
        sp(c).edit().apply {
            putString(KEY_MODE, mode)
            if (channelId == null) remove(KEY_CHANNEL) else putString(KEY_CHANNEL, channelId)
        }.apply()
    }

    private fun lastVisible(c: Context, visible: List<Channel>): String? =
        sp(c).getString("last_channel", null)?.takeIf { id -> visible.any { it.id == id } }
            ?: visible.firstOrNull()?.id

    /** 지정 채널이 숨김·삭제됐으면 null */
    private fun fixedVisible(c: Context, visible: List<Channel>): String? =
        fixedChannel(c)?.takeIf { id -> visible.any { it.id == id } }

    /** 앱을 새로 켤 때 재생할 채널 (null = 재생 안 함) */
    fun launchChannelId(c: Context, visible: List<Channel>): String? = when (mode(c)) {
        MODE_LAST -> lastVisible(c, visible)
        MODE_FIXED -> fixedVisible(c, visible) ?: lastVisible(c, visible)
        else -> null
    }

    /** 블루투스 재생 버튼(이어 듣기): 지정 채널이면 그 채널, 아니면 마지막 채널 */
    fun resumeChannelId(c: Context, visible: List<Channel>): String? =
        (if (mode(c) == MODE_FIXED) fixedVisible(c, visible) else null) ?: lastVisible(c, visible)
}

/** 취침 타이머: 재생을 멈출 시각 (없으면 꺼짐) */
object SleepTimer {
    const val KEY = "sleep_at"
    const val FADE_MS = 10_000L   // 멈추기 전 소리를 서서히 줄이는 시간

    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)

    fun get(c: Context): Long? = sp(c).getLong(KEY, 0L).takeIf { it > 0 }

    fun set(c: Context, at: Long?) {
        sp(c).edit().apply {
            if (at == null) remove(KEY) else putLong(KEY, at)
        }.apply()
    }
}

/** 케이라디오 전용 음량 (%). 0 = 무음, 100 초과는 증폭 */
object AppVolume {
    const val KEY = "app_volume"
    const val KEY_SYNC = "volume_sync"
    const val MIN = 0
    const val MAX = 300

    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)

    fun get(c: Context): Int = sp(c).getInt(KEY, 100).coerceIn(MIN, MAX)

    fun set(c: Context, pct: Int) {
        sp(c).edit().putInt(KEY, pct.coerceIn(MIN, MAX)).apply()
    }

    /** true = 재생기 슬라이더가 시스템 미디어 음량을 조절 */
    fun isSync(c: Context): Boolean = sp(c).getBoolean(KEY_SYNC, false)

    fun setSync(c: Context, on: Boolean) {
        sp(c).edit().putBoolean(KEY_SYNC, on).apply()
    }
}

/** 예약·위젯 등 백그라운드에서 켜는 중 표시 (서비스가 재생 시작을 확인하면 지움) */
object ScheduledStart {
    const val KEY = "sched_pending"

    /** volume = -1이면 폰 음량을 건드리지 않음, fade = 서서히 커지기 */
    data class Pending(
        val channelName: String,
        val autoOff: Int,
        val volume: Int,
        val fade: Boolean,
        val at: Long,
    )

    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)

    fun set(c: Context, channelName: String, autoOff: Int, volume: Int, fade: Boolean) {
        val o = JSONObject()
            .put("name", channelName)
            .put("autoOff", autoOff)
            .put("volume", volume)
            .put("fade", fade)
            .put("at", System.currentTimeMillis())
        sp(c).edit().putString(KEY, o.toString()).apply()
    }

    /** 2분 넘게 지난 표시는 무효 */
    fun get(c: Context): Pending? = runCatching {
        val o = JSONObject(sp(c).getString(KEY, null)!!)
        Pending(
            o.getString("name"),
            o.getInt("autoOff"),
            o.optInt("volume", -1),
            o.optBoolean("fade", true),
            o.getLong("at")
        )
    }.getOrNull()?.takeIf { System.currentTimeMillis() - it.at < 2 * 60_000L }

    fun clear(c: Context) {
        sp(c).edit().remove(KEY).apply()
    }
}

/** 앱 안 글자 크기: FOLLOW = 폰 설정 따름, 그 외는 폰 글꼴과 상관없는 고정 배율(%) */
object TextScale {
    const val KEY = "text_scale"
    const val FOLLOW = 0
    val OPTIONS = listOf(FOLLOW, 85, 100, 115, 130)

    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)

    fun get(c: Context): Int = sp(c).getInt(KEY, FOLLOW).takeIf { it in OPTIONS } ?: FOLLOW
    fun set(c: Context, v: Int) = sp(c).edit().putInt(KEY, v).apply()

    fun label(v: Int): String = when (v) {
        FOLLOW -> "폰 설정 따름"
        85 -> "작게 (85%)"
        100 -> "보통 (100%)"
        115 -> "크게 (115%)"
        130 -> "아주 크게 (130%)"
        else -> "$v%"
    }
}

/** 큰 재생기가 열려 있었는지 (나갔다 들어와도 그대로 열리게) */
object BigPlayerState {
    private const val KEY = "big_open"
    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)
    fun get(c: Context): Boolean = sp(c).getBoolean(KEY, false)
    fun set(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY, v).apply()
}

/**
 * 알림·제어센터·위젯에서 앱을 여는 Intent: 이미 떠 있는 화면을 앞으로 가져오고(새 화면을 쌓지 않음)
 * 큰 재생기를 열라는 표시를 붙임 (MainActivity.onNewIntent / onCreate에서 처리)
 */
fun openPlayerIntent(c: Context): android.content.Intent =
    android.content.Intent(c, MainActivity::class.java)
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(EXTRA_OPEN_BIG, true)

const val EXTRA_OPEN_BIG = "kradio.open_big"

/** 채널 목록·타일을 눌러 재생하면 큰 재생기를 바로 열지 (기본 켬: 큰 재생기를 모르는 사람이 많아서) */
object OpenBigOnPlay {
    const val KEY = "open_big_on_play"
    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)
    fun get(c: Context): Boolean = sp(c).getBoolean(KEY, true)
    fun set(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY, v).apply()
}

/** 타일 보기 크기 단계 (타일 최소 폭 dp). 기본은 76dp(예전과 같음) */
object TileSize {
    val STEPS = listOf(64, 76, 92, 112, 140)
    const val DEFAULT = 76
    private const val KEY = "tile_size"
    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)
    fun get(c: Context): Int = sp(c).getInt(KEY, DEFAULT).takeIf { it in STEPS } ?: DEFAULT
    fun set(c: Context, v: Int) = sp(c).edit().putInt(KEY, v).apply()
    /** 한 줄 최소 개수: 작은 크기는 지금처럼 4개 이상, 크게 하면 3개·2개까지 */
    fun minColumns(v: Int): Int = when { v <= 76 -> 4; v <= 92 -> 3; else -> 2 }
}

/** 메인 화면 전체 채널 보기 방식 (목록 / 타일), 마지막 선택 기억 */
object ChannelTab {
    const val KEY = "channel_tab"
    const val LIST = 1
    const val GRID = 2

    private fun sp(c: Context) = c.getSharedPreferences(ChannelPrefs.PREFS, Context.MODE_PRIVATE)
    fun get(c: Context): Int = if (sp(c).getInt(KEY, LIST) == GRID) GRID else LIST
    fun set(c: Context, v: Int) = sp(c).edit().putInt(KEY, v).apply()
}
