# exam-scoring-api

모의고사 답안 채점과 성적 분석(석차·백분위) API 입니다. Kotlin 으로 작성했습니다.

> 실무에서는 PHP(Laravel) 기반 교육 플랫폼에서 시험별 성적 분석·과목별 과락 판정 기능을 개발하고, 시험 직후 몰리는 조회를 캐시로 버텼습니다.
> 그때 다룬 문제를 Kotlin + Spring Boot 로 다시 구현한 개인 프로젝트입니다.
> 회사 코드와 데이터는 포함하지 않았고, 시험·문항·응시자는 모두 가상으로 생성합니다.

**기술**: Kotlin 2.4, Java 21, Spring Boot 4.2, Spring Data JPA, Spring Cache (Caffeine / Redis), MySQL 8.4, H2, Docker, GitHub Actions

## 다룬 문제와 처리

| 문제 | 처리 |
|---|---|
| **과목마다 다른 과락 기준** | 과목별 과락 점수가 있으면 그것을, 없으면 시험 공통 비율(기본 40%)을 씁니다. 평균 기준(기본 60점, 100점 환산)과 함께 판정하고 불합격 사유를 모두 돌려줍니다. (`ExamRule`, `Grader`) |
| **복수 정답·미응답** | 이의제기로 복수 정답이 인정된 문항은 인정된 번호 중 하나만 맞아도 정답입니다. 미응답은 오답입니다. |
| **부동소수 오차로 과락 판정이 뒤집힘** | 2.5점 문항이 쌓이면 72.4999… 같은 값이 나올 수 있어 점수를 소수 둘째 자리로 맞춥니다. |
| **채점 규칙 검증** | 채점은 상태가 없는 순수 함수(`Grader.grade`)라 DB 없이 단위 테스트로 검증합니다. |
| **시험 직후 성적 조회 폭주** | 제출마다 통계를 다시 만들지 않고, 응시자 점수 분포를 10초 TTL 캐시에 둡니다. 만료 순간 요청이 몰려도 `sync = true` 로 계산은 한 번만 합니다. 서버가 여러 대면 Redis 로 공유합니다. 성적표에는 통계 기준 시각을 함께 내려 줍니다. |
| **석차·백분위 계산 비용** | 분포를 만들 때 한 번만 정렬하고, 석차·백분위는 이진 탐색(O(log n))으로 구합니다. 백분위는 동점자를 절반만 반영합니다. (`ScoreDistribution`) |
| **정답 변경 후 재채점** | 전체를 한 트랜잭션으로 묶지 않고 500건씩 끊어 커밋합니다. 키셋 페이지(`id > 마지막 id`)라 뒤 페이지도 느려지지 않고, 같은 정답으로 다시 돌려도 결과가 같아 실패 시 그냥 다시 실행하면 됩니다. (`AnswerKeyService.regradeAll`) |
| **재제출** | 같은 응시자가 다시 제출하면 (시험, 회원) 유일 키 행을 고칩니다. |

## API

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/api/exams/{examId}/submissions` | 답안 제출·채점 `{"memberId":1,"answers":{"KOR":[1,2,null,...]}}` |
| GET | `/api/exams/{examId}/members/{memberId}/report` | 성적표 (전체·과목별 석차, 백분위, 평균, 상위 10% 평균) |
| PUT | `/admin/exams/{examId}/subjects/{code}/answer-key` | 정답 변경 `{"answerKey":[[1],[2,4],...]}` |
| POST | `/admin/exams/{examId}/regrade` | 전체 재채점 |

## 실행

준비물: Docker (JDK 를 설치하지 않아도 됩니다)

```bash
docker compose up -d --build        # MySQL + Redis + 앱 (http://localhost:8082)
bash scripts/smoke-test.sh          # 주요 시나리오 확인

curl localhost:8082/api/exams/1/members/1/report     # 가상 응시자 500명 기준 성적표

./gradlew build                     # JDK 21 이 있을 때
./scripts/gradle-docker.ps1 build   # JDK 없이 Docker 안에서 (Windows PowerShell)
```

`./gradlew bootRun` 으로 단독 실행하면 H2 + Caffeine 캐시로 동작하고, `docker` 프로파일은 MySQL + Redis 를 씁니다.

## CI

`.github/workflows/ci.yml`: **test** (컴파일 + 테스트) → **smoke** (docker compose 로 MySQL·Redis 와 함께 기동 후 `scripts/smoke-test.sh`) → **image** (main 브랜치만 GHCR 에 이미지 push). Dependabot 이 의존성·Actions·베이스 이미지 업데이트를 매주 PR 로 올립니다.

## 확인한 결과 (2026-12-16, 로컬)

- 테스트 14개 통과
  - `GraderTest`: 합격, 과목별 과락, 평균 미달, 복수 정답·미응답, 잘못된 답안, 소수점 반올림
  - `ScoreDistributionTest`: 공동 석차, 동점자 백분위, 분포에 없는 점수, 요약 통계
  - `ExamApiTest`: 제출→성적표, 재제출 덮어쓰기, 정답 변경→재채점, 400/404
- smoke 테스트 통과 (MySQL 8.4, Redis 7.4): 응시자 500명 성적표, 통계 캐시 Redis 저장, 답안 제출, 잘못된 답안 400

예시 성적표 (가상 응시자 1번):

```json
{"averageScore":88.33,"passed":true,
 "total":{"score":265.0,"rank":41,"percentile":91.4,"participantCount":500,"mean":203.64,"top10PercentMean":274.0},
 "subjects":[{"code":"KOR","cutoffScore":40.0,"failed":false,"position":{"score":95.0,"rank":9,"percentile":96.2}}, ...]}
```

## 남은 과제

- memberId 를 요청 본문으로 받습니다. 실제 서비스는 로그인 세션·토큰에서 꺼내야 합니다.
- 응시자가 수십만 명이면 정렬된 점수 배열을 통째로 캐시하기보다 점수 구간별 누적 인원(히스토그램)으로 바꾸는 편이 낫습니다.
- 캐시 적용 전후 응답 시간은 아직 측정하지 않았습니다 (k6 부하 테스트 예정).
