package com.curlyahn.dotbible.data

/** 예배문: 주기도문(개역개정 마태복음 6:9-13), 사도신경(개역개정 성경에 실린 판) */
object Liturgy {
    data class Text(val title: String, val source: String, val lines: List<String>)

    /** 주기도문은 성경 본문(마 6:9-13)에서 그대로 가져옴 */
    fun lordsPrayer(bible: Bible) = Text(
        "주기도문", "마태복음 6장 9-13절",
        bible.verses(40, 6).filter { it.number in 9..13 }.map { v ->
            // 9절 앞의 "그러므로 너희는 이렇게 기도하라"는 빼고 "하늘에 계신…"부터, 절 번호 없이
            val t = if (v.number == 9) v.text.substring(v.text.indexOf("하늘에").coerceAtLeast(0)) else v.text
            t.replace("(", "").replace(")", "").trim()
        }
    )

    val creed = Text(
        "사도신경", "",
        listOf(
            "전능하사 천지를 만드신 하나님 아버지를 내가 믿사오며,",
            "그 외아들 우리 주 예수 그리스도를 믿사오니,",
            "이는 성령으로 잉태하사 동정녀 마리아에게 나시고,",
            "본디오 빌라도에게 고난을 받으사,",
            "십자가에 못박혀 죽으시고,",
            "장사한 지 사흘 만에 죽은 자 가운데서 다시 살아나시며,",
            "하늘에 오르사, 전능하신 하나님 우편에 앉아 계시다가,",
            "저리로서 산 자와 죽은 자를 심판하러 오시리라.",
            "성령을 믿사오며,",
            "거룩한 공회와, 성도가 서로 교통하는 것과,",
            "죄를 사하여 주시는 것과,",
            "몸이 다시 사는 것과, 영원히 사는 것을 믿사옵나이다.",
            "아멘."
        )
    )

    fun all(bible: Bible) = listOf(lordsPrayer(bible), creed)
}
