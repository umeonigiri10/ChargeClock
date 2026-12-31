package com.umeonigiri.chargescreensaver.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * v1.8.2: 「at Music」— 再生統計の集計データと、その読み書き・表示用の純粋ロジック。
 *
 * うらん（@zip629）の公開リポジトリ `Uraaaaan/music-widget` の at Music
 * （`MusicNow.kt` / `MusicNowScreen.kt` / `ShareCard.kt`）を参考に、
 * ChargeClock（黒地・M3E・0.75倍モーション）に合わせて作り直したもの。
 *
 * このファイルには Android の Context を持ち込まない（ユニットテストで
 * 集計・月替わり・年間集計・壊れたJSON耐性をそのまま確かめられるようにする）。
 */

/** 表示する期間。月（`YYYY-MM`）または年（年間まとめ）。 */
sealed class AtMusicPeriod {
    data class Month(val key: String) : AtMusicPeriod()
    data class Year(val year: Int) : AtMusicPeriod()

    /** 保存キー・共有画像のファイル名に使う短い識別子。 */
    val id: String
        get() = when (this) {
            is Month -> "M:$key"
            is Year -> "Y:$year"
        }

    /** 「2026年12月」「2026年 年間まとめ」のような見出し。 */
    val title: String
        get() = when (this) {
            is Month -> {
                val parts = key.split('-')
                val year = parts.getOrNull(0)?.toIntOrNull() ?: 0
                val month = parts.getOrNull(1)?.toIntOrNull() ?: 0
                "${year}年${month}月"
            }
            is Year -> "${year}年 年間まとめ"
        }
}

/** よく聴いた曲の1行。 */
data class AtMusicSong(
    val title: String,
    val artist: String,
    val plays: Int,
    val seconds: Long
)

/** よく聴いたアーティストの1行。 */
data class AtMusicArtist(
    val artist: String,
    val plays: Int,
    val seconds: Long
)

/** 画面・共有カードに出す、ある期間の集計（多い順に並べ済み）。 */
data class AtMusicSnapshot(
    val period: AtMusicPeriod,
    val totalSeconds: Long,
    val totalPlays: Int,
    val songs: List<AtMusicSong> = emptyList(),
    val artists: List<AtMusicArtist> = emptyList()
) {
    val title: String get() = period.title
    val isEmpty: Boolean get() = totalSeconds <= 0L && totalPlays <= 0
}

/** 直近の日別再生秒数（グラフ用）。 */
data class AtMusicDay(val day: String, val seconds: Long)

/** 期間の見出しと説明（期間の切り替えメニュー用）。 */
data class AtMusicPeriodLabel(
    val period: AtMusicPeriod,
    val title: String,
    val subtitle: String
)

/** 設定トップの「at Music」行に出す1行サマリーの材料。 */
data class AtMusicCategorySummary(
    val enabled: Boolean = true,
    val monthSeconds: Long = 0L,
    val monthPlays: Int = 0
)

/**
 * 集計の保存モデル。月（`YYYY-MM`）ごとに、総再生時間・回数・曲別・アーティスト別・
 * 日別を持つ。過去の月は消さない（年間まとめ・過去月の切り替えのため）。
 *
 * JSON へは [AtMusicCodec] で書き出す。
 */
internal class AtMusicStats {
    /** `YYYY-MM` → その月の集計。挿入順（古い月から）を保つ。 */
    val months: LinkedHashMap<String, AtMusicMonth> = LinkedHashMap()

    fun isEmpty(): Boolean = months.isEmpty()
}

internal class AtMusicMonth {
    var seconds: Long = 0L
    var plays: Int = 0
    var lastActiveAt: Long = 0L
    val songs: LinkedHashMap<String, AtMusicSongData> = LinkedHashMap()
    val artists: LinkedHashMap<String, AtMusicArtistData> = LinkedHashMap()

    /** `yyyy-MM-dd` → その日の再生秒数（グラフ用・直近40日まで）。 */
    val days: LinkedHashMap<String, Long> = LinkedHashMap()
}

internal class AtMusicSongData(
    var title: String = "",
    var artist: String = "",
    var plays: Int = 0,
    var seconds: Long = 0L,
    /** 次の1回までの持ち越し秒数（アプリを再起動しても続きから数える）。 */
    var pending: Long = 0L,
    /** 1秒未満の端数（ms）。曲を切り替えて戻ってきても捨てない。 */
    var carryMs: Long = 0L
)

internal class AtMusicArtistData(
    var plays: Int = 0,
    var seconds: Long = 0L
)

/** 時刻キー（`YYYY-MM` / `yyyy-MM-dd`）と、日付の並び。 */
internal object AtMusicTime {

    fun monthKey(timeMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date(timeMs))

    fun dayKey(timeMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMs))

    fun yearOf(monthKey: String): Int = monthKey.substringBefore('-').toIntOrNull() ?: 0

    /** [nowMs] を含む直近 [count] 日のキー（古い日→今日）。 */
    fun recentDayKeys(nowMs: Long, count: Int): List<String> {
        val safe = count.coerceIn(1, 31)
        val today = Calendar.getInstance().apply { timeInMillis = nowMs }
        return (safe - 1 downTo 0).map { offset ->
            val day = Calendar.getInstance().apply { timeInMillis = today.timeInMillis }
            day.add(Calendar.DAY_OF_YEAR, -offset)
            dayKey(day.timeInMillis)
        }
    }

}

/** 再生時間の表記（画面・共有カード共通）。 */
internal object AtMusicText {

    /**
     * 「4時間38分」「42分」用に、時間と分へ分ける。
     *
     * 30秒以上は切り上げて「1分」として見せる（58分台が「58分」のままでも
     * 良いが、59分30秒で「1時間0分」になり、見出しの桁が変わらない）。
     */
    fun durationParts(seconds: Long): Pair<Long, Long> {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L + 30L) / 60L
        return if (minutes >= 60L) hours + 1L to 0L else hours to minutes
    }

    /** 「4時間38分」「42分」「0分」の1行表記。 */
    fun durationText(seconds: Long): String {
        val (hours, minutes) = durationParts(seconds)
        return if (hours > 0L) "${hours}時間${minutes}分" else "${minutes}分"
    }

    /** 大きな数字のヒーロー用に「時間」と「分」を別々に（例: 18 と 42）。 */
    fun heroParts(seconds: Long): Pair<Long, Long> = durationParts(seconds)

    /** 「128回」。 */
    fun playsText(plays: Int): String = "${plays.coerceAtLeast(0)}回"

    /** 「128回 · 4時間38分」（v2.5.27: 本家 at Music と同じ中黒区切り）。 */
    fun playsAndTimeText(plays: Int, seconds: Long): String =
        "${playsText(plays)} · ${durationText(seconds)}"

    /** v2.5.27: ヘッダーの期間ラベルの短い表記。月は「2026/12」、年は「2026年」。 */
    fun shortPeriodText(period: AtMusicPeriod): String = when (period) {
        is AtMusicPeriod.Month -> period.key.replace('-', '/')
        is AtMusicPeriod.Year -> "${period.year}年"
    }

    /**
     * v2.5.27: 画面フッターに出す、1再生の数え方の注記。
     * 実装（[AtMusicTracker.PLAY_THRESHOLD_PERCENT] と曲の長さ不明時は回数に数えない扱い）と一致させる。
     */
    const val COUNTING_NOTE = "曲の長さの50%以上を聴くと1回として数えます（曲の長さを取得できないときは回数を数えません）"
}

/**
 * v2.5.27: 広告セッションを集計から除外する（本家 at Music の最新仕様に合わせた追加）。
 *
 * Spotify などは広告の再生中にも「Advertisement」等のタイトルや `spotify:ad:` の
 * mediaId を持つセッションを流す。これを曲として数えないよう、タイトル・アーティスト・
 * mediaId を見て判定する（既存の集計データには触れない）。
 */
internal object AtMusicAdFilter {

    /** 広告ラベルとして現れる語（多言語）。曲名に紛れやすい短い "ad" 等は入れない。 */
    private val LABELS = listOf(
        "advertisement",
        "advertising",
        "advert",
        "sponsored",
        "sponsor",
        "広告",
        "スポンサー",
        "广告",
        "廣告",
        "광고",
        "реклама",
        "anuncio",
        "publicidad",
        "publicité",
        "publicite",
        "werbung",
        "reklame",
        "reclame",
        "reklam",
        "reklama",
        "advertentie",
        "reclamação",
        "propaganda",
        "pubblicità",
        "pubblicita",
        "โฆษณา",
        "quảng cáo",
        "iklan",
        "commercial"
    )

    /** 判定に使う mediaId の接頭辞。 */
    private val MEDIA_ID_PREFIXES = listOf("spotify:ad:", "spotify:advert", "spotify:advertisement")

    fun isAd(title: String, artist: String = "", mediaId: String = ""): Boolean {
        val id = mediaId.trim().lowercase(Locale.ROOT)
        if (id.isNotEmpty() && MEDIA_ID_PREFIXES.any { id.startsWith(it) }) return true
        return containsLabel(title) || containsLabel(artist)
    }

    private fun containsLabel(text: String): Boolean {
        val normalized = text.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return false
        return LABELS.any { label -> normalized.contains(label) }
    }
}

/** v2.5.27: 詳細画面の検索（曲名・アーティスト名の部分一致・大文字小文字を無視）。 */
internal object AtMusicQuery {

    fun filterSongs(songs: List<AtMusicSong>, query: String): List<AtMusicSong> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return songs
        return songs.filter {
            it.title.lowercase(Locale.ROOT).contains(q) || it.artist.lowercase(Locale.ROOT).contains(q)
        }
    }

    fun filterArtists(artists: List<AtMusicArtist>, query: String): List<AtMusicArtist> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return artists
        return artists.filter { it.artist.lowercase(Locale.ROOT).contains(q) }
    }
}

/** v2.5.27: 詳細画面で「再生中の曲・アーティスト」の行をピルで強調するかの判定。 */
internal object AtMusicHighlight {

    fun isPlayingSong(song: AtMusicSong, currentTitle: String?): Boolean {
        val title = currentTitle?.trim().orEmpty()
        if (title.isEmpty()) return false
        return song.title.trim().equals(title, ignoreCase = true)
    }

    fun isPlayingArtist(artist: AtMusicArtist, currentArtist: String?): Boolean {
        val name = currentArtist?.trim().orEmpty()
        if (name.isEmpty()) return false
        return artist.artist.trim().equals(name, ignoreCase = true)
    }
}

/**
 * グラフの形（純粋ロジック・テスト可能）。
 */
internal object AtMusicGraph {

    /**
     * 直近の日別秒数から、棒の高さ（0..1、古い日→今日）を作る。
     *
     * 日別の記録がまだ無い（旧データ）ときは、月の合計があれば「増えていく」
     * ゆるい上り坂にして、形だけを見せる。0 の日も棒の存在が分かるよう、
     * 最低 15% は残す。
     */
    fun barHeights(days: List<AtMusicDay>, fallbackSeconds: Long = 0L): List<Float> {
        val values = days.map { it.seconds.coerceAtLeast(0L) }
        if (values.isEmpty()) return listOf(0.18f, 0.26f, 0.30f, 0.44f, 0.38f, 0.62f, 0.80f)
        val max = values.maxOrNull() ?: 0L
        if (max <= 0L) {
            val lift = if (fallbackSeconds > 0L) 0.22f else 0.14f
            return values.indices.map { index ->
                0.2f + lift * index / (values.size - 1).coerceAtLeast(1)
            }
        }
        return values.map { value ->
            val ratio = value.toFloat() / max
            (ratio * 0.85f + 0.15f).coerceIn(0.15f, 1f)
        }
    }
}

/**
 * 集計 JSON の読み書き。
 *
 * 壊れた JSON・型違い・負の値・不正な月キーはすべて捨てて、空の集計として
 * 読み直す（集計のためにアプリを落とさない）。読めなかった項目だけを捨て、
 * 読める月は残す。
 */
internal object AtMusicCodec {

    const val FORMAT_VERSION = 1

    private val MONTH_KEY = Regex("\\d{4}-\\d{2}")
    private val DAY_KEY = Regex("\\d{4}-\\d{2}-\\d{2}")

    fun encode(stats: AtMusicStats): String {
        val root = JSONObject()
        root.put("v", FORMAT_VERSION)
        val months = JSONObject()
        for ((key, month) in stats.months) {
            val obj = JSONObject()
            obj.put("seconds", month.seconds)
            obj.put("plays", month.plays)
            obj.put("last", month.lastActiveAt)
            val songs = JSONArray()
            for (song in month.songs.values) {
                songs.put(
                    JSONObject()
                        .put("title", song.title)
                        .put("artist", song.artist)
                        .put("plays", song.plays)
                        .put("seconds", song.seconds)
                        .put("pending", song.pending)
                        .put("carryMs", song.carryMs)
                )
            }
            obj.put("songs", songs)
            val artists = JSONArray()
            for ((name, artist) in month.artists) {
                artists.put(
                    JSONObject()
                        .put("name", name)
                        .put("plays", artist.plays)
                        .put("seconds", artist.seconds)
                )
            }
            obj.put("artists", artists)
            val days = JSONObject()
            for ((day, seconds) in month.days) days.put(day, seconds)
            obj.put("days", days)
            months.put(key, obj)
        }
        root.put("months", months)
        return root.toString()
    }

    /** 壊れた JSON でも投げない。読めた月だけを返す。 */
    fun decode(raw: String?): AtMusicStats {
        val stats = AtMusicStats()
        if (raw.isNullOrBlank()) return stats
        val root = try {
            JSONObject(raw)
        } catch (_: Throwable) {
            return stats
        }
        val months = try {
            root.optJSONObject("months")
        } catch (_: Throwable) {
            null
        } ?: return stats
        val keys = try {
            months.keys()
        } catch (_: Throwable) {
            null
        } ?: return stats
        while (keys.hasNext()) {
            val key = keys.next()
            if (!MONTH_KEY.matches(key)) continue
            val obj = months.optJSONObject(key) ?: continue
            val month = AtMusicMonth()
            month.seconds = obj.optLong("seconds", 0L).coerceAtLeast(0L)
            month.plays = obj.optInt("plays", 0).coerceAtLeast(0)
            month.lastActiveAt = obj.optLong("last", 0L).coerceAtLeast(0L)
            obj.optJSONArray("songs")?.let { array ->
                for (i in 0 until array.length()) {
                    val song = array.optJSONObject(i) ?: continue
                    val title = song.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val artist = song.optString("artist").takeIf { it.isNotBlank() } ?: continue
                    month.songs[AtMusicTracker.songKey(title, artist)] = AtMusicSongData(
                        title = title,
                        artist = artist,
                        plays = song.optInt("plays", 0).coerceAtLeast(0),
                        seconds = song.optLong("seconds", 0L).coerceAtLeast(0L),
                        pending = song.optLong("pending", 0L).coerceAtLeast(0L),
                        carryMs = song.optLong("carryMs", 0L).coerceIn(0L, 999L)
                    )
                }
            }
            obj.optJSONArray("artists")?.let { array ->
                for (i in 0 until array.length()) {
                    val artist = array.optJSONObject(i) ?: continue
                    val name = artist.optString("name").takeIf { it.isNotBlank() } ?: continue
                    month.artists[name] = AtMusicArtistData(
                        plays = artist.optInt("plays", 0).coerceAtLeast(0),
                        seconds = artist.optLong("seconds", 0L).coerceAtLeast(0L)
                    )
                }
            }
            obj.optJSONObject("days")?.let { days ->
                val dayKeys = days.keys()
                while (dayKeys.hasNext()) {
                    val day = dayKeys.next()
                    if (!DAY_KEY.matches(day)) continue
                    val value = days.optLong(day, 0L)
                    if (value > 0L) month.days[day] = value
                }
            }
            // 月の合計が 0 で中身も無い月は残さない（空の入れものを増やさない）。
            if (month.seconds > 0L || month.plays > 0 || month.songs.isNotEmpty()) {
                stats.months[key] = month
            }
        }
        return stats
    }
}

/**
 * 集計から、ある期間の表示用スナップショットを作る（多い順）。
 *
 * 1回も数えていない曲・アーティストはランキングに載せない（v2.5.12 では
 * 曲全体の50%に満たない途中の再生で秒数だけ付いた曲が「0回」で並ばないようにする）。
 * 総再生時間にはその途中の秒数もそのまま含める。
 */
internal object AtMusicRanking {

    fun snapshot(
        stats: AtMusicStats,
        period: AtMusicPeriod,
        limit: Int = Int.MAX_VALUE
    ): AtMusicSnapshot {
        val months = when (period) {
            is AtMusicPeriod.Month -> listOfNotNull(stats.months[period.key])
            is AtMusicPeriod.Year -> stats.months.entries
                .filter { AtMusicTime.yearOf(it.key) == period.year }
                .sortedBy { it.key }
                .map { it.value }
        }
        return of(period, months, limit)
    }

    fun of(period: AtMusicPeriod, months: List<AtMusicMonth>, limit: Int = Int.MAX_VALUE): AtMusicSnapshot {
        var seconds = 0L
        var plays = 0
        val songs = LinkedHashMap<String, AtMusicSong>()
        val artists = LinkedHashMap<String, AtMusicArtist>()
        for (month in months) {
            seconds += month.seconds
            plays += month.plays
            for ((key, song) in month.songs) {
                if (song.plays <= 0) continue
                val current = songs[key]
                songs[key] = AtMusicSong(
                    title = song.title,
                    artist = song.artist,
                    plays = (current?.plays ?: 0) + song.plays,
                    seconds = (current?.seconds ?: 0L) + song.seconds
                )
            }
            for ((name, artist) in month.artists) {
                if (artist.plays <= 0) continue
                val current = artists[name]
                artists[name] = AtMusicArtist(
                    artist = name,
                    plays = (current?.plays ?: 0) + artist.plays,
                    seconds = (current?.seconds ?: 0L) + artist.seconds
                )
            }
        }
        val rankedSongs = songs.values.sortedWith(
            compareByDescending<AtMusicSong> { it.plays }
                .thenByDescending { it.seconds }
                .thenBy { it.title }
        ).take(limit)
        val rankedArtists = artists.values.sortedWith(
            compareByDescending<AtMusicArtist> { it.plays }
                .thenByDescending { it.seconds }
                .thenBy { it.artist }
        ).take(limit)
        return AtMusicSnapshot(
            period = period,
            totalSeconds = seconds,
            totalPlays = plays,
            songs = rankedSongs,
            artists = rankedArtists
        )
    }

    /** 直近 [days] 日（今日を含む・古い順）の日別秒数。月をまたいでも合算する。 */
    fun recentDays(
        stats: AtMusicStats,
        nowMs: Long,
        days: Int = 7
    ): List<AtMusicDay> {
        val byDay = HashMap<String, Long>()
        for (month in stats.months.values) {
            for ((day, seconds) in month.days) {
                byDay[day] = (byDay[day] ?: 0L) + seconds
            }
        }
        return AtMusicTime.recentDayKeys(nowMs, days).map { key ->
            AtMusicDay(key, byDay[key] ?: 0L)
        }
    }
}
