package dev.kwangeun.exam.service

import dev.kwangeun.exam.domain.ScoreDistribution
import dev.kwangeun.exam.submission.SubmissionRepository
import java.io.Serializable
import java.time.Instant
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class ExamStatistics(
    val examId: Long,
    val total: ScoreDistribution,
    val bySubject: Map<String, ScoreDistribution>,
    val generatedAt: Instant,
) : Serializable

@Service
class StatisticsService(private val submissionRepository: SubmissionRepository) {

    /**
     * 응시자 전체 점수 분포. 캐시 TTL 동안(기본 10초)은 같은 분포를 돌려준다.
     *
     * sync = true: 캐시가 만료된 순간 성적표 요청이 몰려도 분포 계산은 한 번만 하고 나머지는 그 결과를 기다린다.
     */
    @Cacheable(cacheNames = [CacheNames.EXAM_STATISTICS], key = "#examId", sync = true)
    @Transactional(readOnly = true)
    fun statisticsOf(examId: Long): ExamStatistics {
        val total = ScoreDistribution.of(submissionRepository.findTotalScores(examId))
        val bySubject = submissionRepository.findSubjectScores(examId)
            .groupBy({ it[0] as String }, { (it[1] as Number).toDouble() })
            .mapValues { (_, scores) -> ScoreDistribution.of(scores) }
        return ExamStatistics(examId, total, bySubject, Instant.now())
    }
}
