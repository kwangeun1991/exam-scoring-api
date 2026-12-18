package dev.kwangeun.exam.web

import dev.kwangeun.exam.domain.GradeResult
import dev.kwangeun.exam.service.AnswerKeyService
import dev.kwangeun.exam.service.MemberReport
import dev.kwangeun.exam.service.ReportService
import dev.kwangeun.exam.service.ScoringService
import dev.kwangeun.exam.submission.Channel
import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Positive
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * 실제 서비스에서는 memberId 를 요청 본문이 아니라 로그인 세션·토큰에서 꺼내야 한다.
 * 이 예제는 인증을 다루지 않으므로 요청으로 받는다.
 */
@RestController
@RequestMapping("/api/exams/{examId}")
class ExamController(
    private val scoringService: ScoringService,
    private val reportService: ReportService,
) {

    data class SubmitRequest(
        @field:Positive val memberId: Long,
        val channel: Channel = Channel.ONLINE,
        @field:NotEmpty val answers: Map<String, List<Int?>>,
    )

    @PostMapping("/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    fun submit(@PathVariable examId: Long, @Valid @RequestBody request: SubmitRequest): GradeResult =
        scoringService.submit(examId, request.memberId, request.channel, request.answers)

    @GetMapping("/members/{memberId}/report")
    fun report(@PathVariable examId: Long, @PathVariable memberId: Long): MemberReport =
        reportService.reportOf(examId, memberId)
}

/** 운영 관리 API. 실제 서비스라면 사내망·관리자 인증 뒤에 둔다. */
@RestController
@RequestMapping("/admin/exams/{examId}")
class ExamAdminController(private val answerKeyService: AnswerKeyService) {

    data class AnswerKeyRequest(@field:NotEmpty val answerKey: List<Set<Int>>)

    @PutMapping("/subjects/{subjectCode}/answer-key")
    fun changeAnswerKey(
        @PathVariable examId: Long,
        @PathVariable subjectCode: String,
        @Valid @RequestBody request: AnswerKeyRequest,
    ) = answerKeyService.changeAnswerKey(examId, subjectCode, request.answerKey)

    @PostMapping("/regrade")
    fun regrade(@PathVariable examId: Long): Map<String, Int> = mapOf("regraded" to answerKeyService.regradeAll(examId))
}
