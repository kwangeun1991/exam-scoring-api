package dev.kwangeun.exam

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.cache.annotation.EnableCaching

@EnableCaching
@SpringBootApplication
class ExamScoringApplication

fun main(args: Array<String>) {
    runApplication<ExamScoringApplication>(*args)
}
