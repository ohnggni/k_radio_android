package kr.ohnggni.kradio

import android.content.Context
import java.io.File
import java.net.URI
import kotlin.concurrent.thread

/** 이 폰에만 저장하는 사용자 서버 주소 */
object RelaySettings {
    const val SCHEME = "relay:"
    const val TAPS = 15
    private const val PREFS = "kradio_local"
    private const val KEY = "relay_base"
    private const val DEFAULT_PORT = 8095

    /** 지금 쓰는 서버 주소 (끝에 / 없음, null = 설정 안 함) */
    @Volatile var base: String? = null
        private set

    private fun sp(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 화면과 재생 서비스가 시작할 때 저장값을 읽어 둠 */
    fun init(c: Context) {
        stateDir = File(c.applicationContext.noBackupFilesDir, "ts")   // 백업에서 빠지는 위치
        base = sp(c).getString(KEY, null)
        connect()
    }

    fun set(c: Context, value: String?) {
        sp(c).edit().apply { if (value == null) remove(KEY) else putString(KEY, value) }.apply()
        base = value
        if (value == null) forget() else connect()
    }

    @Volatile private var stateDir: File? = null

    /** 서버 주소가 tailnet 주소(100.64~100.127.x.x, *.ts.net)면 "주소:포트", 아니면 null */
    fun tailnetTarget(value: String? = base): String? {
        val u = value?.let { runCatching { URI(it) }.getOrNull() } ?: return null
        if (u.scheme != "http") return null
        val host = u.host ?: return null
        val p = host.split(".")
        val tailnet = host.endsWith(".ts.net") ||
            (p.size == 4 && p[0] == "100" && (p[1].toIntOrNull() ?: 0) in 64..127)
        return if (tailnet) "$host:${if (u.port > 0) u.port else 80}" else null
    }

    /** 앱 안의 Tailscale을 켜고 폰 안의 접속 주소를 돌려줌 (이미 켜져 있으면 바로) */
    private fun localAddress(target: String): String {
        val dir = checkNotNull(stateDir).apply { mkdirs() }
        return tsbridge.Tsbridge.start(dir.absolutePath, "kradio", target)
    }

    private fun connect() {
        val target = tailnetTarget() ?: return
        thread { runCatching { localAddress(target) } }
    }

    private fun forget() {
        runCatching { tsbridge.Tsbridge.stop() }
        stateDir?.deleteRecursively()
    }

    /** "상태" 또는 "상태 로그인주소" */
    fun tunnelStatus(): String = runCatching { tsbridge.Tsbridge.status() }.getOrDefault("Error")

    /** 입력을 "http://주소:포트"로 정리. http://와 포트는 생략 가능, 주소로 볼 수 없으면 null */
    fun normalize(input: String): String? {
        val t = input.trim().trimEnd('/')
        if (t.isEmpty()) return null
        val full = if (t.contains("://")) t else "http://$t"
        val u = runCatching { URI(full) }.getOrNull() ?: return null
        val scheme = u.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        val host = u.host ?: return null
        val port = if (u.port > 0) ":${u.port}" else if (scheme == "http") ":$DEFAULT_PORT" else ""
        return "$scheme://$host$port"
    }

    fun isRelay(url: String?): Boolean = url?.startsWith(SCHEME) == true

    /** relay:이름 → 실제 주소. 다른 주소는 그대로 */
    fun realUrl(url: String): String {
        if (!isRelay(url)) return url
        val set = base ?: error("중계 서버 주소가 설정되지 않음")
        val target = tailnetTarget(set)
        val b = if (target == null) set else "http://${localAddress(target)}"
        return "$b/${url.removePrefix(SCHEME)}"
    }
}
