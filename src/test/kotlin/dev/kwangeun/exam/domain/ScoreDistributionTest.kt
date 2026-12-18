package dev.kwangeun.exam.domain

import kotlin.test.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class ScoreDistributionTest {

    private val distribution = ScoreDistribution.of(listOf(50.0, 90.0, 70.0, 70.0, 30.0, 70.0, 100.0, 60.0, 80.0, 40.0))

    @Test
    @DisplayName("동점자는 같은 석차를 받고, 다음 석차는 동점자 수만큼 건너뛴다")
    fun tiedRank() {
        assertEquals(1, distribution.rankOf(100.0))
        assertEquals(4, distribution.rankOf(70.0))
        assertEquals(7, distribution.rankOf(60.0))
        assertEquals(10, distribution.rankOf(30.0))
    }

    @Test
    @DisplayName("백분위는 아래 인원에 동점자 절반을 더해 계산한다")
    fun percentileCountsHalfOfTies() {
        // 70점 아래 4명 + 동점 3명의 절반 1.5 → 5.5 / 10
        assertEquals(55.0, distribution.percentileOf(70.0))
        assertEquals(95.0, distribution.percentileOf(100.0))
        assertEquals(5.0, distribution.percentileOf(30.0))
    }

    @Test
    @DisplayName("분포에 없는 점수도 위치를 계산할 수 있다 (통계 캐시 이후 제출한 응시자)")
    fun scoreNotInDistribution() {
        assertEquals(4, distribution.rankOf(75.0))
        assertEquals(70.0, distribution.percentileOf(75.0))
    }

    @Test
    @DisplayName("평균, 표준편차, 상위 10% 평균")
    fun summary() {
        assertEquals(10, distribution.count)
        assertEquals(66.0, distribution.mean)
        assertEquals(20.59, distribution.standardDeviation)
        assertEquals(100.0, distribution.top10PercentMean)
        assertEquals(0, ScoreDistribution.of(emptyList()).count)
        assertEquals(0.0, ScoreDistribution.of(emptyList()).percentileOf(50.0))
    }
}
