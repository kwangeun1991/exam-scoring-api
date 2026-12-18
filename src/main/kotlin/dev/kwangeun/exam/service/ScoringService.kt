package dev.kwangeun.exam.service

import dev.kwangeun.exam.domain.GradeResult
import dev.kwangeun.exam.domain.Grader
import dev.kwangeun.exam.exam.AnswerSheetCodec
import dev.kwangeun.exam.submission.Channel
import dev.kwangeun.exam.submission.Submission
import dev.kwangeun.exam.submission.SubmissionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ScoringService(
    private val ruleProvider: ExamRuleProvider,
    private val submissionRepository: SubmissionRepository,
) {

    /**
     * 답안을 채점하고 저장한다. 같은 응시자가 다시 제출하면 기존 답안을 덮어쓴다.
     *
     * 통계는 여기서 갱신하지 않는다. 시험 직후에는 제출이 초당 수십~수백 건 몰리는데, 제출마다 통계 캐시를
     * 지우면 매번 전체 응시자 점수를 다시 읽게 된다. 통계는 짧은 TTL(기본 10초)로 주기적으로만 새로 만든다.
     */
    @Transactional
    fun submit(examId: Long, memberId: Long, channel: Channel, answers: Map<String, List<Int?>>): GradeResult {
        val result = Grader.grade(ruleProvider.ruleOf(examId), answers)
        val encoded = AnswerSheetCodec.encode(answers)

        val submission = submissionRepository.findByExamIdAndMemberId(examId, memberId)
            ?.apply {
                this.channel = channel
                this.answers = encoded
            }
            ?: Submission(examId, memberId, channel, encoded)
        submission.applyGrade(result)
        submissionRepository.save(submission)
        return result
    }
}
