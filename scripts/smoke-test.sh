#!/usr/bin/env bash
# docker compose 로 띄운 서비스를 실제 MySQL·Redis 위에서 호출해 본다. CI 의 smoke 단계에서 쓴다.
#   docker compose up -d --build && bash scripts/smoke-test.sh
set -euo pipefail

BASE=http://localhost:8082
fail() { echo "FAIL: $*" >&2; exit 1; }

for _ in $(seq 1 90); do
  curl -fsS "$BASE/actuator/health" 2>/dev/null | grep -q '"UP"' && break
  sleep 2
done
curl -fsS "$BASE/actuator/health" | grep -q '"UP"' || fail "서비스가 기동되지 않았습니다"

echo "== 예시 응시자 500명 기준 성적표"
curl -fsS "$BASE/api/exams/1/members/1/report" | grep -q '"participantCount":500' || fail "성적표 응답 이상"

echo "== 통계 캐시가 Redis 에 저장됨"
docker compose exec -T redis redis-cli --scan --pattern 'exam:examStatistics*' | grep -q . || fail "통계 캐시가 Redis 에 없음"

echo "== 새 응시자 답안 제출 → 채점 결과"
answers=$(printf '%s,' $(seq 1 20 | sed 's/.*/1/') | sed 's/,$//')
law=$(printf '%s,' $(seq 1 25 | sed 's/.*/1/') | sed 's/,$//')
curl -fsS -X POST "$BASE/api/exams/1/submissions" -H 'Content-Type: application/json' \
  -d "{\"memberId\":9001,\"answers\":{\"KOR\":[$answers],\"ENG\":[$answers],\"LAW\":[$law]}}" \
  | grep -q '"totalScore"' || fail "답안 제출 실패"

echo "== 잘못된 답안(문항 수 부족)은 400"
status=$(curl -s -o /dev/null -w '%{http_code}' -X POST "$BASE/api/exams/1/submissions" -H 'Content-Type: application/json' \
  -d '{"memberId":9002,"answers":{"KOR":[1],"ENG":[1],"LAW":[1]}}')
[ "$status" = "400" ] || fail "잘못된 답안 응답 코드 $status"

echo "smoke 테스트 통과"
