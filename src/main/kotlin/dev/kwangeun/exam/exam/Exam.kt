package dev.kwangeun.exam.exam

import dev.kwangeun.exam.domain.ExamRule
import dev.kwangeun.exam.domain.SubjectRule
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(name = "exam")
class Exam(
    @Column(nullable = false, length = 100)
    var title: String,

    @Column(name = "default_cutoff_ratio", nullable = false)
    var defaultCutoffRatio: Double = 0.4,

    @Column(name = "average_cutoff")
    var averageCutoff: Double? = 60.0,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @OneToMany(mappedBy = "exam", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    val subjects: MutableList<ExamSubject> = mutableListOf()

    fun addSubject(code: String, name: String, pointPerQuestion: Double, answerKey: List<Set<Int>>, cutoffScore: Double? = null) {
        subjects += ExamSubject(this, code, name, pointPerQuestion, AnswerKeyCodec.encode(answerKey), cutoffScore, subjects.size + 1)
    }

    fun subject(code: String): ExamSubject =
        subjects.firstOrNull { it.code == code } ?: throw IllegalArgumentException("시험에 없는 과목입니다: $code")

    fun toRule(): ExamRule = ExamRule(
        examId = requireNotNull(id),
        subjects = subjects.map { it.toRule() },
        defaultCutoffRatio = defaultCutoffRatio,
        averageCutoff = averageCutoff,
    )
}

@Entity
@Table(
    name = "exam_subject",
    uniqueConstraints = [UniqueConstraint(name = "uk_exam_subject_code", columnNames = ["exam_id", "code"])],
)
class ExamSubject(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exam_id")
    val exam: Exam,

    @Column(nullable = false, length = 20)
    val code: String,

    @Column(nullable = false, length = 50)
    var name: String,

    @Column(name = "point_per_question", nullable = false)
    var pointPerQuestion: Double,

    /** 예: "1,3,2|4" → 3번 문항은 2번과 4번 모두 정답 */
    @Column(name = "answer_key", nullable = false, length = 1000)
    var answerKey: String,

    @Column(name = "cutoff_score")
    var cutoffScore: Double?,

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    fun changeAnswerKey(newKey: List<Set<Int>>) {
        // 문항 수가 바뀌면 이미 제출된 답안과 맞지 않아 재채점이 깨진다. 정답 변경은 같은 문항 수 안에서만 허용한다.
        require(newKey.size == AnswerKeyCodec.decode(answerKey).size) { "문항 수는 바꿀 수 없습니다: $code" }
        answerKey = AnswerKeyCodec.encode(newKey)
    }

    fun toRule(): SubjectRule = SubjectRule(code, name, pointPerQuestion, AnswerKeyCodec.decode(answerKey), cutoffScore)
}
