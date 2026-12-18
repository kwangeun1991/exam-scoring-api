package dev.kwangeun.exam.exam

/**
 * 정답·답안을 한 컬럼 문자열로 저장하기 위한 변환.
 *
 * 문항이 수십 개인 답안을 문항별 행으로 저장하면 응시자 수 × 문항 수만큼 행이 늘어난다.
 * 채점은 항상 답안 전체 단위로 하므로 문자열 하나로 저장한다.
 */
object AnswerKeyCodec {

    /** [[1], [3], [2, 4]] ↔ "1,3,2|4" */
    fun encode(key: List<Set<Int>>): String = key.joinToString(",") { answers -> answers.sorted().joinToString("|") }

    fun decode(value: String): List<Set<Int>> = value.split(",").map { token ->
        token.split("|").map { it.trim().toInt() }.toSet()
    }
}

object AnswerSheetCodec {

    private const val NO_ANSWER = 0

    /** {"KOR": [1, null, 3]} ↔ "KOR:1,0,3" (0 = 미응답), 과목 구분은 ";" */
    fun encode(answers: Map<String, List<Int?>>): String = answers.entries
        .sortedBy { it.key }
        .joinToString(";") { (code, marks) -> "$code:" + marks.joinToString(",") { (it ?: NO_ANSWER).toString() } }

    fun decode(value: String): Map<String, List<Int?>> = value.split(";").associate { part ->
        val (code, marks) = part.split(":", limit = 2)
        code to marks.split(",").map { mark -> mark.toInt().takeIf { it != NO_ANSWER } }
    }
}
