package com.curlyahn.dotbible.data

import android.content.Context
import org.json.JSONObject

data class Hymn(
    val no: Int,
    val title: String,
    val category: String,
    val key: String,
    val meter: String,
    val verses: List<String>,
    val chorus: String?
)

/** 새찬송가 645곡 가사 (앱에 들어 있는 assets/hymns.json) */
class Hymns(private val context: Context) {
    @Volatile private var cache: List<Hymn>? = null

    /** 처음 부를 때 읽음 (화면에서는 IO 스레드에서 부르기) */
    fun all(): List<Hymn> = cache ?: runCatching {
        parse(context.assets.open("hymns.json").use { it.readBytes().toString(Charsets.UTF_8) })
    }.getOrDefault(emptyList()).also { cache = it }

    fun get(no: Int): Hymn? = all().firstOrNull { it.no == no }

    fun search(q: String): List<Hymn> {
        val key = q.replace(" ", "")
        if (key.isEmpty()) return emptyList()
        val list = all()
        val byTitle = list.filter { it.title.replace(" ", "").contains(key) }
        val byText = list.filter { h ->
            h !in byTitle && (h.verses + listOfNotNull(h.chorus)).any { it.replace(" ", "").contains(key) }
        }
        return byTitle + byText
    }

    private fun parse(text: String): List<Hymn> {
        val o = JSONObject(text)
        require(o.optString("kind") == "hymns") { "찬송가 파일이 아니에요" }
        val arr = o.getJSONArray("hymns")
        return (0 until arr.length()).map { i ->
            val h = arr.getJSONObject(i)
            val vs = h.optJSONArray("verses")
            Hymn(
                no = h.getInt("no"),
                title = h.optString("title"),
                category = h.optString("category"),
                key = h.optString("key"),
                meter = h.optString("meter"),
                verses = if (vs == null) emptyList() else (0 until vs.length()).map { vs.getString(it) },
                chorus = h.optString("chorus").takeIf { !h.isNull("chorus") && it.isNotBlank() }
            )
        }.sortedBy { it.no }
    }
}
