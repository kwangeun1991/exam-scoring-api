package dev.kwangeun.exam.domain

import java.io.Serializable
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * 한 시험(또는 한 과목)의 점수 분포. 오름차순 정렬된 점수 배열 하나만 들고 있다.
 *
 * 성적표 요청마다 응시자 전체를 다시 정렬하지 않도록, 정렬은 분포를 만들 때 한 번만 하고
 * 석차·백분위는 이진 탐색(O(log n))으로 구한다.
 */
class ScoreDistribution private constructor(private val sorted: DoubleArray) : Serializable {

    val count: Int get() = sorted.size

    val mean: Double get() = if (sorted.isEmpty()) 0.0 else round2(sorted.average())

    val standardDeviation: Double
        get() {
            if (sorted.size < 2) return 0.0
            val avg = sorted.average()
            return round2(sqrt(sorted.sumOf { (it - avg) * (it - avg) } / sorted.size))
        }

    val max: Double get() = sorted.lastOrNull() ?: 0.0

    /** 상위 10% 평균. 응시자가 10명 미만이어도 최소 1명은 포함한다. */
    val top10PercentMean: Double
        get() {
            if (sorted.isEmpty()) return 0.0
            val topCount = ceil(sorted.size * 0.1).toInt().coerceAtLeast(1)
            return round2(sorted.takeLast(topCount).average())
        }

    /** 공동 석차: 나보다 점수가 높은 사람 수 + 1 */
    fun rankOf(score: Double): Int = sorted.size - upperBound(score) + 1

    /**
     * 백분위 = (나보다 낮은 인원 + 동점자 수 / 2) / 전체 × 100.
     * 동점자를 절반만 반영해야 동점자가 많은 구간에서 백분위가 한쪽으로 치우치지 않는다.
     */
    fun percentileOf(score: Double): Double {
        if (sorted.isEmpty()) return 0.0
        val below = lowerBound(score)
        val ties = upperBound(score) - below
        return round2((below + ties / 2.0) / sorted.size * 100)
    }

    /** score 이상이 처음 나오는 위치 = score 보다 작은 값의 개수 */
    private fun lowerBound(score: Double): Int {
        var low = 0
        var high = sorted.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (sorted[mid] < score) low = mid + 1 else high = mid
        }
        return low
    }

    /** score 초과가 처음 나오는 위치 = score 이하 값의 개수 */
    private fun upperBound(score: Double): Int {
        var low = 0
        var high = sorted.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (sorted[mid] <= score) low = mid + 1 else high = mid
        }
        return low
    }

    companion object {
        private const val serialVersionUID = 1L

        fun of(scores: Collection<Double>): ScoreDistribution = ScoreDistribution(scores.toDoubleArray().apply { sort() })
    }
}
