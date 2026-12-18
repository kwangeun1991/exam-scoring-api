package dev.kwangeun.exam.exam

import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface ExamRepository : JpaRepository<Exam, Long> {

    /** 채점 규칙을 만들 때 과목을 바로 쓰므로 지연 로딩으로 과목 수만큼 쿼리가 나가지 않게 함께 읽는다. */
    @EntityGraph(attributePaths = ["subjects"])
    @Query("select e from Exam e where e.id = :id")
    fun findWithSubjects(id: Long): Exam?
}
