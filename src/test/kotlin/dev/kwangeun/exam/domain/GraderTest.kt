package dev.kwangeun.exam.domain

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class GraderTest {

    private fun key(vararg answers: Int) = answers.map { setOf(it) }

    private val rule = ExamRule(
        examId = 1,
        subjects = listOf(
            // 10문항 × 10점, 과락은 공통 비율 40% → 40점
            SubjectRule("KOR", "국어", 10.0, key(1, 2, 3, 4, 5, 1, 2, 3, 4, 5)),
            // 과목별 과락 50점
            SubjectRule("LAW", "법학", 10.0, key(1, 1, 1, 1, 1, 1, 1, 1, 1, 1), cutoffScore = 50.0),
        ),
        defaultCutoffRatio = 0.4,
        averageCutoff = 60.0,
    )

    @Test
    @DisplayName("모든 과목이 과락 기준 이상이고 평균이 60 이상이면 합격")
    fun pass() {
        val result = Grader.grade(rule, mapOf(
            "KOR" to listOf(1, 2, 3, 4, 5, 1, 2, 3, 1, 1),
            "LAW" to List(10) { 1 },
        ))

        assertEquals(80.0, result.subjects[0].score) // 8문항 정답
        assertEquals(100.0, result.subjects[1].score)
        assertEquals(90.0, result.averageScore)
        assertTrue(result.passed)
    }

    @Test
    @DisplayName("평균이 높아도 과목별 과락 기준에 못 미치면 불합격")
    fun failBySubjectCutoff() {
        val result = Grader.grade(rule, mapOf(
            "KOR" to listOf(1, 2, 3, 4, 5, 1, 2, 3, 4, 5),
            "LAW" to listOf(1, 1, 1, 1, 2, 2, 2, 2, 2, 2), // 40점: 공통 기준(40)이면 통과지만 과목 기준 50 미달
        ))

        assertEquals(70.0, result.averageScore)
        assertFalse(result.passed)
        assertEquals(listOf("LAW 과락 (40.0 < 50.0)"), result.failReasons)
    }

    @Test
    @DisplayName("과락은 없어도 평균이 기준 미달이면 불합격")
    fun failByAverage() {
        val result = Grader.grade(rule, mapOf(
            "KOR" to listOf(1, 2, 3, 4, 5, 2, 3, 4, 5, 1), // 50점
            "LAW" to listOf(1, 1, 1, 1, 1, 2, 2, 2, 2, 2), // 50점
        ))

        assertFalse(result.passed)
        assertEquals(listOf("평균 미달 (50.0 < 60.0)"), result.failReasons)
    }

    @Test
    @DisplayName("복수 정답 문항은 인정된 번호 중 하나만 맞아도 정답, 미응답은 오답")
    fun multipleAnswersAndBlank() {
        val multiRule = ExamRule(
            examId = 2,
            subjects = listOf(SubjectRule("KOR", "국어", 2.5, listOf(setOf(2, 4), setOf(1), setOf(3), setOf(5)))),
            averageCutoff = null,
        )

        val result = Grader.grade(multiRule, mapOf("KOR" to listOf(4, 1, null, 5)))

        assertEquals(3, result.subjects[0].correctCount)
        assertEquals(7.5, result.subjects[0].score)
        assertEquals(75.0, result.subjects[0].convertedScore)
    }

    @Test
    @DisplayName("문항 수가 다르거나 범위 밖 번호, 없는 과목이 오면 채점하지 않는다")
    fun rejectsInvalidSheet() {
        assertThrows<IllegalArgumentException> {
            Grader.grade(rule, mapOf("KOR" to List(9) { 1 }, "LAW" to List(10) { 1 }))
        }
        assertThrows<IllegalArgumentException> {
            Grader.grade(rule, mapOf("KOR" to List(10) { 6 }, "LAW" to List(10) { 1 }))
        }
        assertThrows<IllegalArgumentException> {
            Grader.grade(rule, mapOf("KOR" to List(10) { 1 }, "LAW" to List(10) { 1 }, "ENG" to List(10) { 1 }))
        }
    }

    @Test
    @DisplayName("2.5점 문항 누적에서도 부동소수 오차 없이 점수가 맞는다")
    fun roundsScores() {
        val decimalRule = ExamRule(
            examId = 3,
            subjects = listOf(SubjectRule("KOR", "국어", 2.5, List(40) { setOf(1) })),
            averageCutoff = null,
        )
        val result = Grader.grade(decimalRule, mapOf("KOR" to List(29) { 1 } + List(11) { 2 }))

        assertEquals(72.5, result.subjects[0].score)
    }
}
