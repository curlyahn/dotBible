package com.curlyahn.dotbible.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.time.LocalDate

/** 마지막으로 듣던(읽던) 곳 */
data class Position(val book: Int = 1, val chapter: Int = 1, val verse: Int = 1, val savedAt: Long = 0L) {
    val ref get() = ChapterRef(book, chapter)
}

/** 읽어주기 설정 */
data class VoiceSettings(
    val engine: String? = null,   // null = 휴대폰 기본 엔진
    val voice: String? = null,    // null = 엔진 기본 한국어 음성
    val rate: Float = 0.85f,
    val pitch: Float = 1.0f,
    val pauseMs: Int = 350,       // 절 안에서 구와 구 사이 쉼
    val verseGapMs: Int = 600     // 절과 절 사이 쉼
)

/**
 * 휴대폰에만 저장되는 기록과 설정.
 * 진도: 다 읽은(들은) 장과 그 날짜. 한 번 기록된 날짜는 다시 읽어도 바뀌지 않습니다.
 */
class Store(context: Context) {
    private val p = context.getSharedPreferences("dotbible", Context.MODE_PRIVATE)

    private val _position = MutableStateFlow(
        Position(p.getInt("pos_book", 1), p.getInt("pos_chapter", 1), p.getInt("pos_verse", 1), p.getLong("pos_time", 0L))
    )
    val position: StateFlow<Position> = _position.asStateFlow()

    /** 장 키(ChapterRef.key) → 끝낸 날 (epochDay) */
    private val _done = MutableStateFlow(loadDone())
    val done: StateFlow<Map<Int, Long>> = _done.asStateFlow()

    private val _rounds = MutableStateFlow(p.getInt("rounds", 0))
    val rounds: StateFlow<Int> = _rounds.asStateFlow()

    private val _fontSize = MutableStateFlow(p.getFloat("font_size", 26f))
    val fontSize: StateFlow<Float> = _fontSize.asStateFlow()

    private val _voice = MutableStateFlow(loadVoice())
    val voice: StateFlow<VoiceSettings> = _voice.asStateFlow()

    /** 이 휴대폰에만 있는 인사말 (설정 맨 위). 비어 있으면 안 보임 */
    val dedication: String get() = p.getString("dedication", "") ?: ""
    fun setDedication(text: String) { p.edit().putString("dedication", text).apply() }

    /** 성경책 보기: KRV(개역개정만), BOTH(개역개정+NIV), NIV */
    private val _bookView = MutableStateFlow(p.getString("book_view", "KRV") ?: "KRV")
    val bookView: StateFlow<String> = _bookView.asStateFlow()
    fun setBookView(v: String) { _bookView.value = v; p.edit().putString("book_view", v).apply() }

    val hasPosition: Boolean get() = _position.value.savedAt > 0

    fun savePosition(book: Int, chapter: Int, verse: Int) {
        val pos = Position(book, chapter, verse, System.currentTimeMillis())
        _position.value = pos
        p.edit().putInt("pos_book", book).putInt("pos_chapter", chapter).putInt("pos_verse", verse)
            .putLong("pos_time", pos.savedAt).apply()
    }

    fun markDone(ref: ChapterRef) {
        if (ref.key in _done.value) return
        _done.value = _done.value + (ref.key to LocalDate.now().toEpochDay())
        saveDone()
    }

    fun unmarkDone(ref: ChapterRef) {
        if (ref.key !in _done.value) return
        _done.value = _done.value - ref.key
        saveDone()
    }

    /** 진도를 비우고 처음부터. 지금까지 다 읽은 횟수(회독)는 1 올림 */
    fun startNewRound(countAsComplete: Boolean) {
        if (countAsComplete) {
            _rounds.value += 1
            p.edit().putInt("rounds", _rounds.value).apply()
        }
        _done.value = emptyMap()
        saveDone()
        savePosition(1, 1, 1)
    }

    /** 휴대폰을 바꿀 때 옮길 기록 파일 (JSON) */
    fun exportJson(memory: JSONObject? = null): String {
        val pos = _position.value
        return JSONObject()
            .put("app", "dotBible").put("format", 1)
            .put("exportedAt", System.currentTimeMillis())
            .put("position", JSONObject().put("book", pos.book).put("chapter", pos.chapter)
                .put("verse", pos.verse).put("savedAt", pos.savedAt))
            .put("rounds", _rounds.value)
            .put("done", JSONObject().apply { _done.value.toSortedMap().forEach { (k, d) -> put(k.toString(), d) } })
            .put("fontSize", _fontSize.value.toDouble())
            .apply { if (memory != null) put("memory", memory) }   // 말씀 암송 기록
            .toString(2)
    }

    /**
     * 기록 파일을 합쳐서 불러옵니다. 지금 기록을 지우지 않고:
     * - 다 읽은 장은 둘을 합치고, 같은 장이면 더 이른 날짜를 남김
     * - 몇 독은 큰 쪽, 멈춘 위치는 더 최근 것
     * 돌려주는 값: 새로 더해진 장 수. 파일이 맞지 않으면 예외
     */
    fun importJson(text: String, importMemory: (JSONObject) -> Unit = {}): Int {
        val o = JSONObject(text)
        require(o.optString("app") == "dotBible") { "닷바이블 기록 파일이 아니에요" }
        o.optJSONObject("memory")?.let(importMemory)   // 암송: 직접 만든 세트·추가한 구절·외운 기록

        val incoming = mutableMapOf<Int, Long>()
        o.optJSONObject("done")?.let { d ->
            d.keys().forEach { k -> k.toIntOrNull()?.let { incoming[it] = d.optLong(k, 0L) } }
        }
        val merged = _done.value.toMutableMap()
        var added = 0
        incoming.forEach { (k, day) ->
            val have = merged[k]
            if (have == null) { merged[k] = day; added++ }
            else if (day in 1 until have) merged[k] = day
        }
        _done.value = merged
        saveDone()

        val r = o.optInt("rounds", 0)
        if (r > _rounds.value) { _rounds.value = r; p.edit().putInt("rounds", r).apply() }

        o.optJSONObject("position")?.let { j ->
            val savedAt = j.optLong("savedAt", 0L)
            if (savedAt > _position.value.savedAt) {
                val pos = Position(j.optInt("book", 1), j.optInt("chapter", 1), j.optInt("verse", 1), savedAt)
                _position.value = pos
                p.edit().putInt("pos_book", pos.book).putInt("pos_chapter", pos.chapter)
                    .putInt("pos_verse", pos.verse).putLong("pos_time", pos.savedAt).apply()
            }
        }
        if (o.has("fontSize")) setFontSize(o.optDouble("fontSize", 26.0).toFloat())
        return added
    }

    fun setFontSize(size: Float) {
        val s = size.coerceIn(MIN_FONT, MAX_FONT)
        _fontSize.value = s
        p.edit().putFloat("font_size", s).apply()
    }

    fun setVoice(v: VoiceSettings) {
        _voice.value = v
        p.edit()
            .putString("engine", v.engine).putString("voice", v.voice)
            .putFloat("rate", v.rate).putFloat("pitch", v.pitch)
            .putInt("pause_ms", v.pauseMs).putInt("verse_gap_ms", v.verseGapMs)
            .apply()
    }

    private fun loadVoice() = VoiceSettings(
        engine = p.getString("engine", null),
        voice = p.getString("voice", null),
        rate = p.getFloat("rate", 0.85f),
        pitch = p.getFloat("pitch", 1.0f),
        pauseMs = p.getInt("pause_ms", 350),
        verseGapMs = p.getInt("verse_gap_ms", 600)
    )

    private fun loadDone(): Map<Int, Long> =
        (p.getStringSet("done", emptySet()) ?: emptySet()).mapNotNull { s ->
            val parts = s.split(":")
            val k = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            k to (parts.getOrNull(1)?.toLongOrNull() ?: 0L)
        }.toMap()

    private fun saveDone() {
        p.edit().putStringSet("done", _done.value.map { (k, d) -> "$k:$d" }.toSet()).apply()
    }

    companion object {
        const val MIN_FONT = 18f
        const val MAX_FONT = 48f
    }
}
