package com.curlyahn.dotbible.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File

data class Hymn(
    val no: Int,
    val title: String,
    val category: String,
    val key: String,
    val meter: String,
    val verses: List<String>,
    val chorus: String?
)

/**
 * 찬송가 가사. 앱에는 들어 있지 않고, 휴대폰에서 찬송가 파일(hymns.json)을 불러오면
 * 이 휴대폰 안(앱 전용 공간)에만 저장됩니다.
 */
class Hymns(context: Context) {
    private val file = File(context.filesDir, "hymns.json")

    @Volatile private var cache: List<Hymn>? = null

    val loaded: Boolean get() = file.exists()

    /** 처음 부를 때 파일을 읽음 (화면에서는 IO 스레드에서 부르기) */
    fun all(): List<Hymn> = cache ?: (if (file.exists()) runCatching { parse(file.readText()) }.getOrDefault(emptyList()) else emptyList())
        .also { cache = it }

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

    /** 찬송가 파일을 불러와 저장. 돌려주는 값: 곡 수 */
    fun importFrom(context: Context, uri: Uri): Int {
        val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val list = parse(text)
        require(list.isNotEmpty()) { "찬송가가 없어요" }
        val tmp = File(file.path + ".tmp")
        tmp.writeText(text)
        tmp.renameTo(file)
        cache = list
        return list.size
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
