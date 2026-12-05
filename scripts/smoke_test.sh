#!/usr/bin/env bash
# End-to-end check against a running stack (docker compose up). Needs curl + python3.
set -euo pipefail
API=${API:-http://localhost:8080}
AI=${AI:-http://localhost:8000}
USER_NAME="smoke$(date +%s)"
json() { python3 -c "import sys,json; print(json.load(sys.stdin)$1)"; }
expect() { [ "$1" = "$2" ] || { echo "FAIL: $3 (got '$1', expected '$2')"; exit 1; }; echo "ok   $3"; }

echo "Waiting for services..."
for i in $(seq 1 90); do
  if curl -fsS "$API/hello" >/dev/null 2>&1 && curl -fsS "$AI/health" >/dev/null 2>&1; then break; fi
  sleep 2; [ "$i" = 90 ] && { echo "services did not start"; exit 1; }
done

expect "$(curl -s -o /dev/null -w '%{http_code}' -X POST "$API/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$USER_NAME\",\"password\":\"password123\"}")" 201 "register"
TOKEN=$(curl -fsS -X POST "$API/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$USER_NAME\",\"password\":\"password123\"}" | json "['token']")
AUTH="Authorization: Bearer $TOKEN"

expect "$(curl -s -o /dev/null -w '%{http_code}' "$API/tasks")" 401 "no token -> 401"
ID=$(curl -fsS -X POST "$API/tasks" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"title":"Prepare demo","description":"for the README","dueDate":"2030-01-01"}' | json "['id']")
expect "$(curl -fsS "$API/tasks/$ID" -H "$AUTH" | json "['status']")" TODO "create task"
expect "$(curl -fsS -X PATCH "$API/tasks/$ID/status" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"status":"IN_PROGRESS"}' | json "['status']")" IN_PROGRESS "patch status"
expect "$(curl -fsS "$API/tasks?status=IN_PROGRESS" -H "$AUTH" | json "['totalElements']")" 1 "filter by status"
expect "$(curl -fsS "$API/tasks/summary" -H "$AUTH" | json "['taskCount']")" 1 "AI summary via ai-service"
expect "$(curl -fsS -X POST "$API/tasks/$ID/subtasks" -H "$AUTH" | python3 -c 'import sys,json; print(len(json.load(sys.stdin)["subtasks"]) > 0)')" True "AI subtasks via ai-service"
expect "$(curl -s -o /dev/null -w '%{http_code}' "$API/swagger-ui/index.html")" 200 "Swagger UI"
expect "$(curl -s -o /dev/null -w '%{http_code}' -X DELETE "$API/tasks/$ID" -H "$AUTH")" 204 "delete"
echo "SMOKE TEST PASSED"
