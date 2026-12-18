package dev.kwangeun.exam.domain

import java.math.BigDecimal
import java.math.RoundingMode

data class SubjectGrade(
    val code: String,
    val correctCount: Int,
    val score: Double,
    val maxScore: Double,
    val cutoffScore: Double,
) {
    val failed: Boolean get() = score < cutoffScore

    /** 과목 만점이 달라도 평균을 낼 수 있도록 100점 기준으로 바꾼 점수 */
    val convertedScore: Double get() = round2(score / maxScore * 100)
}

data class GradeResult(
    val subjects: List<SubjectGrade>,
    val totalScore: Double,
    val averageScore: Double,
    val passed: Boolean,
    val failReasons: List<String>,
)

/**
 * 답안 채점. 상태가 없는 순수 함수라 채점 규칙을 단위 테스트로 바로 검증할 수 있다.
 */
object Grader {

    /**
     * @param answers 과목 코드 → 문항별 응답 (null 은 미응답)
     */
    fun grade(rule: ExamRule, answers: Map<String, List<Int?>>): GradeResult {
        val unknown = answers.keys - rule.subjects.map { it.code }.toSet()
        require(unknown.isEmpty()) { "시험에 없는 과목입니다: $unknown" }

        val subjectGrades = rule.subjects.map { subject ->
            val marked = answers[subject.code] ?: throw IllegalArgumentException("답안이 없는 과목입니다: ${subject.code}")
            require(marked.size == subject.questionCount) {
                "${subject.code} 문항 수가 맞지 않습니다: ${marked.size}/${subject.questionCount}"
            }
            require(marked.all { it == null || it in 1..rule.choiceCount }) {
                "${subject.code} 응답 번호는 1~${rule.choiceCount} 사이여야 합니다."
            }
            val correct = subject.answerKey.indices.count { index ->
                val answer = marked[index]
                answer != null && answer in subject.answerKey[index]
            }
            SubjectGrade(
                code = subject.code,
                correctCount = correct,
                score = round2(correct * subject.pointPerQuestion),
                maxScore = subject.maxScore,
                cutoffScore = rule.cutoffOf(subject),
            )
        }

        val average = round2(subjectGrades.sumOf { it.convertedScore } / subjectGrades.size)
        val failReasons = buildList {
            subjectGrades.filter { it.failed }.forEach { add("${it.code} 과락 (${it.score} < ${it.cutoffScore})") }
            rule.averageCutoff?.let { cutoff ->
                if (average < cutoff) add("평균 미달 ($average < $cutoff)")
            }
        }

        return GradeResult(
            subjects = subjectGrades,
            totalScore = round2(subjectGrades.sumOf { it.score }),
            averageScore = average,
            passed = failReasons.isEmpty(),
            failReasons = failReasons,
        )
    }
}

/** 2.5점 문항이 여러 개일 때 부동소수 오차(예: 72.49999)가 과락 판정을 뒤집지 않도록 소수 둘째 자리로 맞춘다. */
internal fun round2(value: Double): Double = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
