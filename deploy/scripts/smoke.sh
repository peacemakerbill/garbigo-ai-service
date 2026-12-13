#!/usr/bin/env bash
# Quick check of a running Garbigo AI service.
#
#   bash deploy/scripts/smoke.sh https://ai.example.com
#   AI_TOKEN='<a token from auth-service>' bash deploy/scripts/smoke.sh https://ai.example.com
#
# The token is read from the environment so it never lands in your shell history or in this file.
set -uo pipefail

BASE="${1:-http://localhost:8085}"
BASE="${BASE%/}"
fail=0

check() { # name, expected, actual
  if [ "$2" = "$3" ]; then echo "ok    $1 ($3)"; else echo "FAIL  $1 (wanted $2, got $3)"; fail=1; fi
}

code() { curl -s -o /dev/null -w "%{http_code}" --max-time 15 "$@"; }

check "health answers" 200 "$(code "$BASE/health")"
check "health says UP" yes "$(curl -s --max-time 15 "$BASE/health" | grep -q '"status":"UP"' && echo yes || echo no)"
check "assistant refuses a missing token" 401 "$(code "$BASE/ai/status")"
check "assistant refuses a bad token" 401 "$(code -H 'Authorization: Bearer not-a-real-token' "$BASE/ai/status")"
check "audit is not open" 401 "$(code "$BASE/ai/admin/audit")"

console="$(code "$BASE/console")"
if [ "$console" = "404" ]; then echo "ok    console is off (404)"; else echo "note  console answers $console. Set AI_CONSOLE_ENABLED=false in production."; fi

if [ -n "${AI_TOKEN:-}" ]; then
  check "status with your token" 200 "$(code -H "Authorization: Bearer $AI_TOKEN" "$BASE/ai/status")"
  check "tool list with your token" 200 "$(code -H "Authorization: Bearer $AI_TOKEN" "$BASE/ai/tools")"
else
  echo "skip  token checks (set AI_TOKEN to run them)"
fi

[ "$fail" = 0 ] && echo "All checks passed." || { echo "Some checks failed."; exit 1; }
