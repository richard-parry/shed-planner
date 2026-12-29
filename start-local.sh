#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LOGS_DIR="${REPO_ROOT}/logs"

SERVICE_PORT="${SHED_SERVICE_PORT:-8082}"
JSF_PORT="${SHED_JSF_PORT:-8080}"
COMMON_AUTH_URL="${COMMON_AUTH_URL:-http://localhost:9000}"
HEALTH_TIMEOUT_SECONDS="${HEALTH_TIMEOUT_SECONDS:-120}"

SERVICE_LOG="${LOGS_DIR}/shed-planner-service.log"
JSF_LOG="${LOGS_DIR}/shed-planner-jsf.log"

SERVICE_PID=""
JSF_PID=""

require_cmd() {
  if ! command -v "$1" >/dev/null 2>&1; then
    echo "Error: required command '$1' was not found on PATH." >&2
    exit 1
  fi
}

is_healthy() {
  local url="$1"
  if command -v curl >/dev/null 2>&1; then
    curl -fsS --max-time 3 "$url" 2>/dev/null | grep -q '"status"[[:space:]]*:[[:space:]]*"UP"'
    return $?
  fi
  return 1
}

wait_for_health() {
  local name="$1"
  local url="$2"
  local pid="$3"
  local log_file="$4"
  local elapsed=0

  echo "Waiting for ${name} at ${url} ..."
  while [ "$elapsed" -lt "$HEALTH_TIMEOUT_SECONDS" ]; do
    if ! kill -0 "$pid" 2>/dev/null; then
      echo "Error: ${name} exited unexpectedly. Recent log output:" >&2
      tail -n 40 "$log_file" >&2 || true
      exit 1
    fi
    if is_healthy "$url"; then
      echo "${name} is UP (${url})."
      return 0
    fi
    sleep 2
    elapsed=$((elapsed + 2))
  done

  echo "Error: timed out after ${HEALTH_TIMEOUT_SECONDS}s waiting for ${name} (${url}). Check ${log_file}." >&2
  exit 1
}

cleanup() {
  if [ -n "$JSF_PID" ] && kill -0 "$JSF_PID" 2>/dev/null; then
    echo "Stopping shed-planner-jsf (PID ${JSF_PID})..."
    kill "$JSF_PID" 2>/dev/null || true
    wait "$JSF_PID" 2>/dev/null || true
  fi
  if [ -n "$SERVICE_PID" ] && kill -0 "$SERVICE_PID" 2>/dev/null; then
    echo "Stopping shed-planner-service (PID ${SERVICE_PID})..."
    kill "$SERVICE_PID" 2>/dev/null || true
    wait "$SERVICE_PID" 2>/dev/null || true
  fi
}

trap cleanup INT TERM EXIT

require_cmd java
require_cmd mvn
mkdir -p "$LOGS_DIR"

AUTH_HEALTH_URL="${COMMON_AUTH_URL%/}/actuator/health"
if ! is_healthy "$AUTH_HEALTH_URL"; then
  echo "Warning: common-auth does not appear reachable at ${AUTH_HEALTH_URL}. Ensure auth-service is running before signing in." >&2
fi

cd "$REPO_ROOT"

echo "Starting shed-planner-service on port ${SERVICE_PORT} ..."
SERVER_PORT="$SERVICE_PORT" COMMON_AUTH_URL="$COMMON_AUTH_URL" \
  mvn -pl shed-planner-service spring-boot:run >"$SERVICE_LOG" 2>&1 &
SERVICE_PID=$!

wait_for_health "shed-planner-service" "http://localhost:${SERVICE_PORT}/actuator/health" "$SERVICE_PID" "$SERVICE_LOG"

echo "Starting shed-planner-jsf on port ${JSF_PORT} ..."
SERVER_PORT="$JSF_PORT" COMMON_AUTH_URL="$COMMON_AUTH_URL" \
  SHED_PLANNER_BASE_URL="http://localhost:${SERVICE_PORT}" \
  mvn -pl shed-planner-jsf spring-boot:run >"$JSF_LOG" 2>&1 &
JSF_PID=$!

wait_for_health "shed-planner-jsf" "http://localhost:${JSF_PORT}/actuator/health" "$JSF_PID" "$JSF_LOG"

echo ""
echo "Shed Planner is running:"
echo "  UI (shed-planner-jsf):       http://localhost:${JSF_PORT}"
echo "  API (shed-planner-service):  http://localhost:${SERVICE_PORT}"
echo "  common-auth:                 ${COMMON_AUTH_URL}"
echo "  Service log:                 ${SERVICE_LOG}"
echo "  JSF log:                     ${JSF_LOG}"
echo ""
echo "Press Ctrl+C to stop both services."

while kill -0 "$SERVICE_PID" 2>/dev/null && kill -0 "$JSF_PID" 2>/dev/null; do
  sleep 1
done
