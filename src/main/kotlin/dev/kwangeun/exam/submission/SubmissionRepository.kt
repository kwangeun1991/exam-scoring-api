package dev.kwangeun.exam.submission

import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface SubmissionRepository : JpaRepository<Submission, Long> {

    fun findByExamIdAndMemberId(examId: Long, memberId: Long): Submission?

    /**
     * 재채점용 키셋 페이지네이션. OFFSET 방식은 뒤 페이지로 갈수록 앞의 행을 모두 읽고 버리므로
     * 응시자가 많을수록 느려진다. 마지막으로 처리한 id 다음부터 읽으면 페이지 위치와 상관없이 인덱스 범위만 읽는다.
     */
    fun findByExamIdAndIdGreaterThanOrderByIdAsc(examId: Long, lastId: Long, limit: Limit): List<Submission>

    @Query("select s.totalScore from Submission s where s.examId = :examId")
    fun findTotalScores(examId: Long): List<Double>

    /** 과목별 점수 분포용. 엔티티를 올리지 않고 (과목 코드, 점수) 두 값만 읽는다. */
    @Query("select key(sc), value(sc) from Submission s join s.subjectScores sc where s.examId = :examId")
    fun findSubjectScores(examId: Long): List<Array<Any>>
}
