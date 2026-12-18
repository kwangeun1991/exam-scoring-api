package dev.kwangeun.exam

import dev.kwangeun.exam.exam.Exam
import dev.kwangeun.exam.exam.ExamRepository
import dev.kwangeun.exam.submission.SubmissionRepository
import kotlin.test.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put

/** 통계 캐시는 끄고(none) 제출 직후 결과를 바로 확인한다. 캐시 지연 자체는 TTL 설정 문제라 여기서 다루지 않는다. */
@SpringBootTest(properties = ["app.demo-data.enabled=false", "spring.cache.type=none"])
@AutoConfigureMockMvc
class ExamApiTest @Autowired constructor(
    private val mockMvc: MockMvc,
    private val examRepository: ExamRepository,
    private val submissionRepository: SubmissionRepository,
) {
    private var examId: Long = 0

    @BeforeEach
    fun setUp() {
        submissionRepository.deleteAll()
        examRepository.deleteAll()
        val exam = Exam(title = "테스트 시험", defaultCutoffRatio = 0.4, averageCutoff = 60.0)
        exam.addSubject("KOR", "국어", 25.0, listOf(setOf(1), setOf(2), setOf(3), setOf(4)))
        exam.addSubject("ENG", "영어", 25.0, listOf(setOf(1), setOf(1), setOf(1), setOf(1)))
        examId = requireNotNull(examRepository.save(exam).id)
    }

    private fun submit(memberId: Long, kor: String, eng: String) = mockMvc.post("/api/exams/$examId/submissions") {
        contentType = MediaType.APPLICATION_JSON
        content = """{"memberId": $memberId, "answers": {"KOR": $kor, "ENG": $eng}}"""
    }

    @Test
    @DisplayName("제출하면 채점 결과를 돌려주고, 성적표에 석차·백분위가 나온다")
    fun submitAndReport() {
        submit(1, "[1,2,3,4]", "[1,1,1,1]").andExpect {
            status { isCreated() }
            jsonPath("$.totalScore") { value(200.0) }
            jsonPath("$.passed") { value(true) }
        }
        submit(2, "[1,2,3,1]", "[1,1,2,2]").andExpect { jsonPath("$.averageScore") { value(62.5) } }
        submit(3, "[1,1,1,1]", "[2,2,2,2]").andExpect {
            jsonPath("$.passed") { value(false) }
            jsonPath("$.failReasons[0]") { value("KOR 과락 (25.0 < 40.0)") }
            jsonPath("$.failReasons[1]") { value("ENG 과락 (0.0 < 40.0)") }
        }

        mockMvc.get("/api/exams/$examId/members/2/report").andExpect {
            status { isOk() }
            jsonPath("$.total.rank") { value(2) }
            jsonPath("$.total.participantCount") { value(3) }
            jsonPath("$.total.percentile") { value(50.0) }
            jsonPath("$.subjects[1].code") { value("ENG") }
            jsonPath("$.subjects[1].position.rank") { value(2) }
        }
    }

    @Test
    @DisplayName("같은 응시자가 다시 제출하면 새 행을 만들지 않고 답안을 고친다")
    fun resubmitOverwrites() {
        submit(1, "[1,1,1,1]", "[1,1,1,1]")
        submit(1, "[1,2,3,4]", "[1,1,1,1]").andExpect { jsonPath("$.totalScore") { value(200.0) } }

        assertEquals(1, submissionRepository.count())
    }

    @Test
    @DisplayName("정답을 복수 정답으로 바꾸고 재채점하면 기존 답안 점수가 바뀐다")
    fun answerKeyChangeAndRegrade() {
        submit(1, "[1,2,3,2]", "[1,1,1,1]").andExpect { jsonPath("$.totalScore") { value(175.0) } }

        mockMvc.put("/admin/exams/$examId/subjects/KOR/answer-key") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"answerKey": [[1],[2],[3],[2,4]]}"""
        }.andExpect { status { isOk() } }
        mockMvc.post("/admin/exams/$examId/regrade").andExpect { jsonPath("$.regraded") { value(1) } }

        mockMvc.get("/api/exams/$examId/members/1/report").andExpect {
            jsonPath("$.total.score") { value(200.0) }
        }
    }

    @Test
    @DisplayName("잘못된 답안·정답은 400, 없는 시험·답안은 404")
    fun rejectsInvalidInput() {
        submit(1, "[1,2,3]", "[1,1,1,1]").andExpect { status { isBadRequest() } }
        submit(1, "[1,2,3,9]", "[1,1,1,1]").andExpect { status { isBadRequest() } }

        mockMvc.put("/admin/exams/$examId/subjects/KOR/answer-key") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"answerKey": [[1],[2],[3]]}"""
        }.andExpect { status { isBadRequest() } }

        mockMvc.post("/api/exams/999999/submissions") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"memberId": 1, "answers": {"KOR": [1]}}"""
        }.andExpect { status { isNotFound() } }
        mockMvc.get("/api/exams/$examId/members/12345/report").andExpect { status { isNotFound() } }
    }
}
