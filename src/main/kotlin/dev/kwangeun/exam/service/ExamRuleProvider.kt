package dev.kwangeun.exam.service

import dev.kwangeun.exam.common.NotFoundException
import dev.kwangeun.exam.domain.ExamRule
import dev.kwangeun.exam.exam.ExamRepository
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ExamRuleProvider(private val examRepository: ExamRepository) {

    /** 제출마다 시험·과목을 다시 읽지 않도록 캐시한다. 정답 변경 시 [AnswerKeyService] 가 제거한다. */
    @Cacheable(cacheNames = [CacheNames.EXAM_RULE], key = "#examId", sync = true)
    @Transactional(readOnly = true)
    fun ruleOf(examId: Long): ExamRule =
        examRepository.findWithSubjects(examId)?.toRule() ?: throw NotFoundException("시험이 없습니다: $examId")
}

object CacheNames {
    const val EXAM_RULE = "examRule"
    const val EXAM_STATISTICS = "examStatistics"
}
