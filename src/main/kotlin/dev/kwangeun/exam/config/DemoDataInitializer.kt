package dev.kwangeun.exam.config

import dev.kwangeun.exam.domain.Grader
import dev.kwangeun.exam.exam.Exam
import dev.kwangeun.exam.exam.AnswerSheetCodec
import dev.kwangeun.exam.exam.ExamRepository
import dev.kwangeun.exam.submission.Channel
import dev.kwangeun.exam.submission.Submission
import dev.kwangeun.exam.submission.SubmissionRepository
import kotlin.random.Random
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * 로컬 실행용 가상 시험 1개와 응시자 답안. 실제 문항·정답과 무관하다.
 */
@Component
@ConditionalOnProperty(name = ["app.demo-data.enabled"], havingValue = "true")
class DemoDataInitializer(
    private val examRepository: ExamRepository,
    private val submissionRepository: SubmissionRepository,
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun run(args: ApplicationArguments) {
        if (examRepository.count() > 0) return

        val random = Random(42)
        val exam = Exam(title = "가상 모의고사 1회", defaultCutoffRatio = 0.4, averageCutoff = 60.0)
        exam.addSubject("KOR", "국어", 5.0, List(20) { setOf(random.nextInt(1, 6)) })
        exam.addSubject("ENG", "영어", 5.0, List(20) { setOf(random.nextInt(1, 6)) })
        // 과목별 과락 기준이 다른 경우를 보여 주기 위해 한 과목만 50점으로 둔다.
        exam.addSubject("LAW", "법학", 4.0, List(25) { setOf(random.nextInt(1, 6)) }, cutoffScore = 50.0)
        examRepository.save(exam)

        val rule = exam.toRule()
        val submissions = (1..500).map { memberId ->
            val skill = random.nextDouble(0.3, 0.95)
            val answers = rule.subjects.associate { subject ->
                subject.code to subject.answerKey.map { key ->
                    when {
                        random.nextDouble() < 0.03 -> null
                        random.nextDouble() < skill -> key.first()
                        else -> random.nextInt(1, 6)
                    }
                }
            }
            Submission(
                examId = rule.examId,
                memberId = memberId.toLong(),
                channel = if (memberId % 5 == 0) Channel.OFFLINE else Channel.ONLINE,
                answers = AnswerSheetCodec.encode(answers),
            ).apply { applyGrade(Grader.grade(rule, answers)) }
        }
        submissionRepository.saveAll(submissions)
        log.info("예시 시험 생성: examId={}, 응시자 {}명", rule.examId, submissions.size)
    }
}
