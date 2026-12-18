package dev.kwangeun.exam.service

import dev.kwangeun.exam.common.NotFoundException
import dev.kwangeun.exam.domain.Grader
import dev.kwangeun.exam.exam.AnswerSheetCodec
import dev.kwangeun.exam.exam.ExamRepository
import dev.kwangeun.exam.submission.SubmissionRepository
import org.slf4j.LoggerFactory
import org.springframework.cache.CacheManager
import org.springframework.data.domain.Limit
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

/**
 * 정답 변경(이의제기로 복수 정답 인정 등)과 전체 재채점.
 */
@Service
class AnswerKeyService(
    private val examRepository: ExamRepository,
    private val submissionRepository: SubmissionRepository,
    private val ruleProvider: ExamRuleProvider,
    private val cacheManager: CacheManager,
    transactionManager: PlatformTransactionManager,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val transactionTemplate = TransactionTemplate(transactionManager)

    fun changeAnswerKey(examId: Long, subjectCode: String, newKey: List<Set<Int>>) {
        transactionTemplate.executeWithoutResult {
            val exam = examRepository.findWithSubjects(examId) ?: throw NotFoundException("시험이 없습니다: $examId")
            exam.subject(subjectCode).changeAnswerKey(newKey)
            // 저장 전에 규칙 전체를 다시 만들어 보면서 잘못된 정답(범위 밖 번호 등)을 막는다.
            exam.toRule()
        }
        cacheManager.getCache(CacheNames.EXAM_RULE)?.evict(examId)
    }

    /**
     * 모든 답안을 새 정답으로 다시 채점한다.
     *
     * 전체를 한 트랜잭션으로 묶으면 응시자가 많을 때 트랜잭션이 길어져 락과 undo 로그가 커지고,
     * 중간에 실패하면 처음부터 다시 해야 한다. [chunkSize] 건씩 끊어 각각 커밋한다.
     * 같은 정답으로 다시 돌려도 결과가 같으므로(멱등) 중간에 실패하면 그냥 다시 실행하면 된다.
     *
     * @return 재채점한 답안 수
     */
    fun regradeAll(examId: Long, chunkSize: Int = 500): Int {
        val rule = ruleProvider.ruleOf(examId)
        var lastId = 0L
        var total = 0
        while (true) {
            val processed = transactionTemplate.execute {
                val chunk = submissionRepository.findByExamIdAndIdGreaterThanOrderByIdAsc(examId, lastId, Limit.of(chunkSize))
                chunk.forEach { it.applyGrade(Grader.grade(rule, AnswerSheetCodec.decode(it.answers))) }
                chunk.lastOrNull()?.let { lastId = requireNotNull(it.id) }
                chunk.size
            }
            total += processed
            if (processed < chunkSize) break
        }
        cacheManager.getCache(CacheNames.EXAM_STATISTICS)?.evict(examId)
        log.info("재채점 완료 examId={} count={}", examId, total)
        return total
    }
}
