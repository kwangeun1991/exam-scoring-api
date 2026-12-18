package dev.kwangeun.exam.domain

import java.io.Serializable

/**
 * 과목 하나의 채점 규칙.
 *
 * @param answerKey 문항별 정답. 이의제기로 복수 정답이 인정된 문항은 정답이 둘 이상이다.
 * @param cutoffScore 과목별 과락 점수. null 이면 시험 공통 비율([ExamRule.defaultCutoffRatio])을 쓴다.
 *   시험마다(예: 1차 일부 과목만 과락 기준이 다른 경우) 과목별로 기준이 달라 과목 단위로 둔다.
 */
data class SubjectRule(
    val code: String,
    val name: String,
    val pointPerQuestion: Double,
    val answerKey: List<Set<Int>>,
    val cutoffScore: Double? = null,
) : Serializable {
    init {
        require(code.isNotBlank()) { "과목 코드가 비어 있습니다." }
        require(pointPerQuestion > 0) { "문항 배점은 0보다 커야 합니다: $code" }
        require(answerKey.isNotEmpty()) { "정답이 없습니다: $code" }
        require(answerKey.all { it.isNotEmpty() }) { "정답이 비어 있는 문항이 있습니다: $code" }
    }

    val questionCount: Int get() = answerKey.size
    val maxScore: Double get() = pointPerQuestion * questionCount
}

/**
 * @param defaultCutoffRatio 과목별 과락 점수가 없을 때 만점 대비 과락 비율 (예: 0.4 → 40점 미만 과락)
 * @param averageCutoff 합격에 필요한 평균 점수(100점 환산). null 이면 과락만 본다.
 */
data class ExamRule(
    val examId: Long,
    val subjects: List<SubjectRule>,
    val defaultCutoffRatio: Double = 0.4,
    val averageCutoff: Double? = 60.0,
    val choiceCount: Int = 5,
) : Serializable {
    init {
        require(subjects.isNotEmpty()) { "과목이 없습니다." }
        require(subjects.all { subject -> subject.answerKey.all { key -> key.all { it in 1..choiceCount } } }) {
            "정답 번호는 1~$choiceCount 사이여야 합니다."
        }
        require(subjects.map { it.code }.toSet().size == subjects.size) { "과목 코드가 중복됩니다." }
        require(defaultCutoffRatio in 0.0..1.0) { "과락 비율은 0~1 사이여야 합니다." }
    }

    fun cutoffOf(subject: SubjectRule): Double = subject.cutoffScore ?: (subject.maxScore * defaultCutoffRatio)

    fun subject(code: String): SubjectRule =
        subjects.firstOrNull { it.code == code } ?: throw IllegalArgumentException("시험에 없는 과목입니다: $code")
}
