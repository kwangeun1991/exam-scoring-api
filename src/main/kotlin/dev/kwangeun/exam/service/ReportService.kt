package dev.kwangeun.exam.service

import dev.kwangeun.exam.common.NotFoundException
import dev.kwangeun.exam.domain.ScoreDistribution
import dev.kwangeun.exam.submission.SubmissionRepository
import java.time.Instant
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class PositionReport(
    val score: Double,
    val rank: Int,
    val percentile: Double,
    val participantCount: Int,
    val mean: Double,
    val top10PercentMean: Double,
)

data class SubjectReport(
    val code: String,
    val name: String,
    val cutoffScore: Double,
    val failed: Boolean,
    val position: PositionReport,
)

data class MemberReport(
    val examId: Long,
    val memberId: Long,
    val averageScore: Double,
    val passed: Boolean,
    val total: PositionReport,
    val subjects: List<SubjectReport>,
    /** 통계가 만들어진 시각. 캐시 TTL 만큼 늦을 수 있어 화면에 기준 시각으로 표시한다. */
    val statisticsGeneratedAt: Instant,
)

@Service
class ReportService(
    private val submissionRepository: SubmissionRepository,
    private val ruleProvider: ExamRuleProvider,
    private val statisticsService: StatisticsService,
) {

    @Transactional(readOnly = true)
    fun reportOf(examId: Long, memberId: Long): MemberReport {
        val submission = submissionRepository.findByExamIdAndMemberId(examId, memberId)
            ?: throw NotFoundException("제출한 답안이 없습니다.")
        val rule = ruleProvider.ruleOf(examId)
        val statistics = statisticsService.statisticsOf(examId)

        val subjects = rule.subjects.map { subject ->
            val score = submission.subjectScores[subject.code] ?: 0.0
            val cutoff = rule.cutoffOf(subject)
            SubjectReport(
                code = subject.code,
                name = subject.name,
                cutoffScore = cutoff,
                failed = score < cutoff,
                position = positionOf(score, statistics.bySubject[subject.code] ?: ScoreDistribution.of(emptyList())),
            )
        }

        return MemberReport(
            examId = examId,
            memberId = memberId,
            averageScore = submission.averageScore,
            passed = submission.passed,
            total = positionOf(submission.totalScore, statistics.total),
            subjects = subjects,
            statisticsGeneratedAt = statistics.generatedAt,
        )
    }

    private fun positionOf(score: Double, distribution: ScoreDistribution) = PositionReport(
        score = score,
        rank = distribution.rankOf(score),
        percentile = distribution.percentileOf(score),
        participantCount = distribution.count,
        mean = distribution.mean,
        top10PercentMean = distribution.top10PercentMean,
    )
}
