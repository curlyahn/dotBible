package com.curlyahn.dotbible.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/*
 * 말씀 암송 (닷버스에서 옮겨 온 기능, 개역개정만)
 * - 카드 세트: 제자훈련 64구절, 네비게이토 60구절, 내 암송, 직접 만든 세트
 * - 목표 횟수만큼 반복하면 복습 간격이 1 → 3 → 7 → 14 → 30일로 늘어남
 * - 기록은 이 휴대폰의 memory.json 에만 저장 (휴대폰 옮기기·내보내기에 포함)
 */

data class VerseDeck(
    val id: String,               // "dmi64", "nav60", "my", 또는 UUID
    val name: String,
    val description: String = "",
    val builtin: Boolean = false,
    val sortOrder: Int = 0
)

data class VerseCard(
    val id: Long,
    val deckId: String,
    val label: String = "",       // "1권 1과 A", "A-1"
    val topic: String = "",
    val book: Int,
    val chapter: Int,
    val verseSpec: String,        // "16", "9-10", "9,11", "" = 장 전체
    val part: String? = null,     // "상" / "하"
    val krvText: String? = null,  // 본문 직접 지정 (절의 일부만 외울 때)
    val builtin: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class VerseProgress(
    val totalReps: Int = 0,
    val reviewStep: Int = 0,
    val mastered: Boolean = false,
    val lastAt: Long? = null,
    val nextAt: Long? = null
)

data class MemoryData(
    val decks: List<VerseDeck> = emptyList(),
    val cards: List<VerseCard> = emptyList(),
    val progress: Map<Long, VerseProgress> = emptyMap(),
    val nextId: Long = 1
)

data class DeckSummary(val deck: VerseDeck, val cardCount: Int, val masteredCount: Int)

class Memory(private val context: Context, private val bible: Bible) {
    private val file = File(context.filesDir, "memory.json")
    private val _data = MutableStateFlow(load())
    val data: StateFlow<MemoryData> = _data.asStateFlow()

    sealed interface AddResult {
        data class Added(val cardId: Long) : AddResult
        data object NotUnderstood : AddResult
        data object NoSuchVerse : AddResult
        data object Duplicate : AddResult
    }

    // ---------- 보기 ----------

    fun summaries(d: MemoryData = _data.value): List<DeckSummary> =
        d.decks.sortedWith(compareBy({ it.sortOrder }, { it.name })).map { deck ->
            val cards = d.cards.filter { it.deckId == deck.id }
            DeckSummary(deck, cards.size, cards.count { d.progress[it.id]?.mastered == true })
        }

    fun cards(deckId: String, d: MemoryData = _data.value) =
        d.cards.filter { it.deckId == deckId }.sortedWith(compareBy({ it.sortOrder }, { it.id }))

    /** 오늘 복습할 카드 (복습일이 지난 것, 오래된 순) */
    fun dueCards(now: Long = System.currentTimeMillis(), d: MemoryData = _data.value): List<VerseCard> =
        d.cards.filter { c -> d.progress[c.id]?.nextAt?.let { it <= now } == true }
            .sortedBy { d.progress[it.id]?.nextAt }

    fun card(id: Long) = _data.value.cards.firstOrNull { it.id == id }
    fun deck(id: String) = _data.value.decks.firstOrNull { it.id == id }

    /** "롬 11:36상", "시 23편" */
    fun label(c: VerseCard): String {
        val b = bible.book(c.book)
        val v = when {
            c.verseSpec.isNotEmpty() -> "${c.chapter}:${c.verseSpec}${c.part ?: ""}"
            c.book == 19 -> "${c.chapter}편"
            else -> "${c.chapter}장"
        }
        return "${b.abbr} $v"
    }

    /** 외울 본문 (시편 표제 [다윗의 시] 같은 것은 뺌) */
    fun text(c: VerseCard): String {
        c.krvText?.takeIf { it.isNotBlank() }?.let { return it }
        val verses = if (c.verseSpec.isEmpty()) bible.verses(c.book, c.chapter)
                     else bible.versesIn(c.book, c.chapter, expandSpec(c.verseSpec))
        return verses.joinToString(" ") { it.text.replace(HEADING, "").trim() }
    }

    // ---------- 구절 입력 해석 ----------

    data class Ref(val book: Int, val chapter: Int, val from: Int?, val to: Int?)

    /** "요 3:16", "요한복음 3장 16절", "롬 8:28-30", "시편 23편" */
    fun parse(input: String): Ref? {
        val m = PATTERN.matchEntire(input.trim()) ?: return null
        val (bookRaw, ch, v1, v2) = m.destructured
        val book = bible.findBookId(bookRaw) ?: return null
        val chapter = ch.toIntOrNull() ?: return null
        if (chapter !in 1..bible.book(book).chapters) return null
        val from = v1.toIntOrNull()
        val to = v2.toIntOrNull() ?: from
        if (from != null && to != null && to < from) return null
        return Ref(book, chapter, from, to)
    }

    fun preview(r: Ref): Pair<String, String> {
        val b = bible.book(r.book)
        val title = b.name + " " + r.chapter + when {
            r.from == null -> if (r.book == 19) "편" else "장"
            r.to != null && r.to != r.from -> ":${r.from}-${r.to}"
            else -> ":${r.from}"
        }
        val verses = bible.verses(r.book, r.chapter).filter { r.from == null || it.number in r.from..(r.to ?: r.from) }
        return title to verses.joinToString(" ") { it.text }
    }

    // ---------- 바꾸기 ----------

    fun addCard(input: String, deckId: String, topic: String = ""): AddResult {
        val r = parse(input) ?: return AddResult.NotUnderstood
        val spec = when {
            r.from == null -> ""
            r.to == null || r.to == r.from -> "${r.from}"
            else -> "${r.from}-${r.to}"
        }
        val check = if (spec.isEmpty()) listOf(1) else expandSpec(spec)
        if (bible.versesIn(r.book, r.chapter, check).size != check.size) return AddResult.NoSuchVerse
        val d = _data.value
        if (d.cards.any { it.deckId == deckId && it.book == r.book && it.chapter == r.chapter && it.verseSpec == spec })
            return AddResult.Duplicate
        val id = d.nextId
        val order = (d.cards.filter { it.deckId == deckId }.maxOfOrNull { it.sortOrder } ?: -1) + 1
        update(d.copy(cards = d.cards + VerseCard(id, deckId, topic = topic, book = r.book, chapter = r.chapter,
            verseSpec = spec, sortOrder = order), nextId = id + 1))
        return AddResult.Added(id)
    }

    fun createDeck(name: String): String {
        val id = UUID.randomUUID().toString()
        val d = _data.value
        update(d.copy(decks = d.decks + VerseDeck(id, name, sortOrder = 100)))
        return id
    }

    fun deleteCard(id: Long) {
        val d = _data.value
        update(d.copy(cards = d.cards.filterNot { it.id == id && !it.builtin }, progress = d.progress - id))
        recordingFile(context, id).delete()
    }

    /** 반복 연습을 마쳤을 때: 누적 횟수 + 다음 복습일 */
    fun finish(cardId: Long, target: Int, completed: Int, now: Long = System.currentTimeMillis()) {
        if (completed <= 0) return
        val d = _data.value
        val old = d.progress[cardId] ?: VerseProgress()
        val step = if (completed >= target) (old.reviewStep + 1).coerceAtMost(REVIEW_DAYS.size) else old.reviewStep
        val days = REVIEW_DAYS[(step - 1).coerceIn(0, REVIEW_DAYS.lastIndex)]
        val p = old.copy(
            totalReps = old.totalReps + completed, reviewStep = step,
            mastered = step >= REVIEW_DAYS.size, lastAt = now,
            nextAt = now + TimeUnit.DAYS.toMillis(days)
        )
        update(d.copy(progress = d.progress + (cardId to p)))
    }

    // ---------- 내보내기 / 불러오기 (Store 기록 파일 안에 함께 들어감) ----------

    fun exportJson(): JSONObject {
        val d = _data.value
        return JSONObject()
            .put("decks", JSONArray().apply { d.decks.filter { !it.builtin }.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("description", it.description).put("sortOrder", it.sortOrder)) } })
            .put("cards", JSONArray().apply {
                d.cards.forEach { c ->
                    val p = d.progress[c.id]
                    if (c.builtin && p == null) return@forEach
                    put(JSONObject().put("deckId", c.deckId).put("builtin", c.builtin).put("topic", c.topic)
                        .put("book", c.book).put("chapter", c.chapter).put("verseSpec", c.verseSpec)
                        .put("part", c.part ?: JSONObject.NULL).put("createdAt", c.createdAt)
                        .apply { if (p != null) put("progress", p.toJson()) })
                }
            })
    }

    /** 합쳐서 불러오기. 같은 구절이면 더 많이 한 기록을 남김. 돌려주는 값: 새로 더해진 카드 수 */
    fun importJson(o: JSONObject): Int {
        var d = _data.value
        o.optJSONArray("decks")?.let { a ->
            for (i in 0 until a.length()) {
                val j = a.getJSONObject(i)
                if (d.decks.none { it.id == j.getString("id") })
                    d = d.copy(decks = d.decks + VerseDeck(j.getString("id"), j.getString("name"), j.optString("description"), sortOrder = j.optInt("sortOrder", 100)))
            }
        }
        var added = 0
        o.optJSONArray("cards")?.let { a ->
            for (i in 0 until a.length()) {
                val j = a.getJSONObject(i)
                val deckId = j.getString("deckId")
                if (d.decks.none { it.id == deckId }) continue
                val book = j.getInt("book"); val ch = j.getInt("chapter"); val spec = j.getString("verseSpec")
                val part = if (j.isNull("part")) null else j.optString("part")
                var card = d.cards.firstOrNull { it.deckId == deckId && it.book == book && it.chapter == ch && it.verseSpec == spec && it.part == part }
                if (card == null) {
                    if (j.optBoolean("builtin")) continue
                    card = VerseCard(d.nextId, deckId, topic = j.optString("topic"), book = book, chapter = ch, verseSpec = spec,
                        part = part, sortOrder = (d.cards.filter { it.deckId == deckId }.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                        createdAt = j.optLong("createdAt", System.currentTimeMillis()))
                    d = d.copy(cards = d.cards + card, nextId = d.nextId + 1)
                    added++
                }
                j.optJSONObject("progress")?.let { pj ->
                    val inc = progressOf(pj)
                    val have = d.progress[card.id]
                    val keep = if (have == null || inc.totalReps > have.totalReps) inc else have
                    d = d.copy(progress = d.progress + (card.id to keep))
                }
            }
        }
        update(d)
        return added
    }

    // ---------- 저장 ----------

    private fun update(d: MemoryData) {
        _data.value = d
        write(d)
    }

    private fun write(d: MemoryData) {
        val o = JSONObject().put("format", 1).put("nextId", d.nextId)
            .put("decks", JSONArray().apply { d.decks.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("description", it.description).put("builtin", it.builtin).put("sortOrder", it.sortOrder)) } })
            .put("cards", JSONArray().apply {
                d.cards.forEach { c ->
                    put(JSONObject().put("id", c.id).put("deckId", c.deckId).put("label", c.label).put("topic", c.topic)
                        .put("book", c.book).put("chapter", c.chapter).put("verseSpec", c.verseSpec)
                        .put("part", c.part ?: JSONObject.NULL).put("krvText", c.krvText ?: JSONObject.NULL)
                        .put("builtin", c.builtin).put("sortOrder", c.sortOrder).put("createdAt", c.createdAt))
                }
            })
            .put("progress", JSONObject().apply { d.progress.forEach { (id, p) -> put(id.toString(), p.toJson()) } })
        val tmp = File(file.path + ".tmp")
        tmp.writeText(o.toString())
        tmp.renameTo(file)
    }

    private fun load(): MemoryData {
        if (file.exists()) runCatching {
            val o = JSONObject(file.readText())
            val decks = o.getJSONArray("decks").let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map {
                VerseDeck(it.getString("id"), it.getString("name"), it.optString("description"), it.optBoolean("builtin"), it.optInt("sortOrder")) } }
            val cards = o.getJSONArray("cards").let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { j ->
                VerseCard(j.getLong("id"), j.getString("deckId"), j.optString("label"), j.optString("topic"), j.getInt("book"),
                    j.getInt("chapter"), j.getString("verseSpec"), j.strOrNull("part"), j.strOrNull("krvText"),
                    j.optBoolean("builtin"), j.optInt("sortOrder"), j.optLong("createdAt")) } }
            val progress = o.optJSONObject("progress")?.let { p -> p.keys().asSequence().associate { it.toLong() to progressOf(p.getJSONObject(it)) } } ?: emptyMap()
            return MemoryData(decks, cards, progress, o.optLong("nextId", (cards.maxOfOrNull { it.id } ?: 0) + 1))
        }
        return seed().also { write(it) }
    }

    /** 처음: 기본 카드 세트와 빈 '내 암송' 세트 */
    private fun seed(): MemoryData {
        val json = context.assets.open("builtin_decks.json").bufferedReader().use { it.readText() }
        val decks = mutableListOf(VerseDeck(MY_DECK, "내 암송", "내가 직접 추가한 구절", sortOrder = -1))
        val cards = mutableListOf<VerseCard>()
        var id = 1L
        val a = JSONObject(json).getJSONArray("decks")
        for (i in 0 until a.length()) {
            val dj = a.getJSONObject(i)
            val deckId = dj.getString("id")
            decks += VerseDeck(deckId, dj.getString("name"), dj.optString("description"), true, dj.optInt("sortOrder"))
            val ca = dj.getJSONArray("cards")
            for (k in 0 until ca.length()) {
                val c = ca.getJSONObject(k)
                cards += VerseCard(id++, deckId, c.optString("label"), c.optString("topic"), c.getInt("bookId"), c.getInt("chapter"),
                    c.getString("verseSpec"), c.strOrNull("part"), c.strOrNull("krvText"), true, k)
            }
        }
        return MemoryData(decks, cards, emptyMap(), id)
    }

    companion object {
        const val MY_DECK = "my"
        const val DUE = "__due"
        val REVIEW_DAYS = longArrayOf(1, 3, 7, 14, 30)
        private val HEADING = Regex("""\[[^\]]*]""")
        private val PATTERN = Regex(
            """^\s*(\d?\s*[가-힣A-Za-z]+\.?)\s*(\d+)\s*(?:(?:[:：]|장|편)\s*(?:(\d+)\s*절?)?)?\s*(?:[-~∼]\s*(\d+)\s*절?)?\s*$"""
        )

        fun expandSpec(spec: String): List<Int> = spec.split(',').flatMap { part ->
            val p = part.trim()
            if ('-' in p) { val (a, b) = p.split('-').map { it.trim().toInt() }; (a..b).toList() } else listOf(p.toInt())
        }

        fun recordingFile(context: Context, cardId: Long): File =
            File(context.filesDir, "recordings").apply { mkdirs() }.resolve("card_$cardId.m4a")

        private fun JSONObject.strOrNull(k: String): String? = if (!has(k) || isNull(k)) null else getString(k)

        private fun VerseProgress.toJson() = JSONObject().put("totalReps", totalReps).put("reviewStep", reviewStep)
            .put("mastered", mastered).put("lastAt", lastAt ?: JSONObject.NULL).put("nextAt", nextAt ?: JSONObject.NULL)

        private fun progressOf(j: JSONObject) = VerseProgress(
            j.optInt("totalReps"), j.optInt("reviewStep"), j.optBoolean("mastered"),
            if (j.isNull("lastAt")) null else j.optLong("lastAt"), if (j.isNull("nextAt")) null else j.optLong("nextAt")
        )
    }
}
