package kr.ohnggni.kradio

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * 사용자 서버 방송의 주간 시간표. 방송국 현지 시각으로 된 표를 받아 두고, 지금 시각에 맞춰 편성으로 바꿈.
 * 채널의 epg 값이 "relay:이름"이면 EpgData가 여기서 찾음
 */
object RelaySchedule {
    private const val PREFS = "kradio_local"
    private const val KEY = "relay_stations"
    private const val KEY_AT = "relay_stations_at"
    private const val REFRESH_MS = 24 * 3600_000L
    private const val RETRY_MS = 30 * 60_000L
    private const val REBUILD_MS = 3600_000L

    private class Show(val days: Set<Int>, val start: LocalTime, val end: LocalTime, val title: String, val sub: String?)
    private class Table(val zone: ZoneId, val shows: List<Show>)

    @Volatile private var tables: Map<String, Table> = emptyMap()
    @Volatile private var built: Pair<Long, Map<String, List<Program>>> = 0L to emptyMap()
    @Volatile private var triedAt = 0L

    private fun sp(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 저장본 읽기 (프로세스 시작 때) */
    fun init(c: Context) { sp(c).getString(KEY, null)?.let { apply(it) } }

    /** 방송 목록을 새로 받았을 때 저장 */
    fun save(c: Context, json: String) {
        sp(c).edit().putString(KEY, json).putLong(KEY_AT, System.currentTimeMillis()).apply()
        apply(json)
    }

    /** 하루 지났으면 다시 받음. 실패하면 30분 쉬고, 그동안은 저장본 사용 */
    suspend fun refresh(c: Context) {
        val now = System.currentTimeMillis()
        if (RelaySettings.base == null || now - triedAt < RETRY_MS || now - sp(c).getLong(KEY_AT, 0L) < REFRESH_MS) return
        triedAt = now
        withContext(Dispatchers.IO) {
            runCatching { RadioDirectory.relayStations(c) }
                .onFailure { Log.w("KRadio", "주간 시간표 받기 실패: ${it.message}") }
        }
    }

    /** 어제부터 사흘 뒤까지의 편성 (한 시간마다 다시 계산) */
    fun programs(epgId: String): List<Program>? {
        val now = System.currentTimeMillis()
        if (now - built.first > REBUILD_MS) built = now to tables.mapValues { build(it.value, now) }
        return built.second[epgId.removePrefix(RelaySettings.SCHEME)]
    }

    private fun apply(json: String) {
        tables = runCatching { parse(json) }.getOrElse {
            Log.w("KRadio", "주간 시간표 해석 실패: ${it.message}")
            emptyMap()
        }
        built = 0L to emptyMap()
    }

    /** {"stations":[{"id", "tz", "shows":[{"days":[1..7], "start":"05:30", "end":"08:30", "title", "sub"?}]}]} */
    private fun parse(json: String): Map<String, Table> {
        val a = JSONObject(json).optJSONArray("stations") ?: return emptyMap()
        val out = HashMap<String, Table>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val shows = o.optJSONArray("shows") ?: continue
            val zone = runCatching { ZoneId.of(o.optString("tz")) }.getOrNull() ?: continue
            out[o.optString("id")] = Table(zone, (0 until shows.length()).mapNotNull { k ->
                runCatching {
                    val s = shows.getJSONObject(k)
                    val d = s.getJSONArray("days")
                    Show((0 until d.length()).map { d.getInt(it) }.toSet(), LocalTime.parse(s.getString("start")),
                        LocalTime.parse(s.getString("end")), s.getString("title"), s.optString("sub").ifEmpty { null })
                }.getOrNull()
            })
        }
        return out
    }

    private fun build(t: Table, now: Long): List<Program> {
        val today = Instant.ofEpochMilli(now).atZone(t.zone).toLocalDate()
        return (-1L..3L).flatMap { n ->
            val day = today.plusDays(n)
            t.shows.filter { day.dayOfWeek.value in it.days }.map { s ->
                // 끝 시각이 시작보다 이르거나 같으면(자정 포함) 다음 날
                val endDay = if (s.end > s.start) day else day.plusDays(1)
                Program(
                    day.atTime(s.start).atZone(t.zone).toInstant().toEpochMilli(),
                    endDay.atTime(s.end).atZone(t.zone).toInstant().toEpochMilli(),
                    s.title, s.sub,
                )
            }
        }.sortedBy { it.start }
    }
}
