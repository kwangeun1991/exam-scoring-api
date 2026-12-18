package dev.kwangeun.exam.submission

import dev.kwangeun.exam.domain.GradeResult
import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.MapKeyColumn
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import org.hibernate.annotations.BatchSize

enum class Channel { ONLINE, OFFLINE }

/**
 * 응시자 한 명의 답안과 채점 결과. 같은 시험에 다시 제출하면(가채점 수정) 새 행이 아니라 기존 행을 고친다.
 */
@Entity
@Table(
    name = "submission",
    uniqueConstraints = [UniqueConstraint(name = "uk_submission_exam_member", columnNames = ["exam_id", "member_id"])],
    indexes = [Index(name = "ix_submission_exam_id", columnList = "exam_id, id")],
)
class Submission(
    @Column(name = "exam_id", nullable = false)
    val examId: Long,

    @Column(name = "member_id", nullable = false)
    val memberId: Long,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var channel: Channel,

    @Column(nullable = false, length = 2000)
    var answers: String,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(name = "total_score", nullable = false)
    var totalScore: Double = 0.0

    @Column(name = "average_score", nullable = false)
    var averageScore: Double = 0.0

    @Column(nullable = false)
    var passed: Boolean = false

    /** 재채점처럼 여러 답안을 한 번에 다룰 때 답안마다 과목 점수 쿼리가 나가지 않도록 묶어서 읽는다. */
    @BatchSize(size = 100)
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "submission_subject_score", joinColumns = [JoinColumn(name = "submission_id")])
    @MapKeyColumn(name = "subject_code", length = 20)
    @Column(name = "score", nullable = false)
    val subjectScores: MutableMap<String, Double> = mutableMapOf()

    @Column(name = "graded_at", nullable = false)
    var gradedAt: Instant = Instant.now()

    fun applyGrade(result: GradeResult) {
        totalScore = result.totalScore
        averageScore = result.averageScore
        passed = result.passed
        subjectScores.clear()
        result.subjects.forEach { subjectScores[it.code] = it.score }
        gradedAt = Instant.now()
    }
}
