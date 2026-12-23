#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

BUILD=false
for arg in "$@"; do
  case "$arg" in
    --build)
      BUILD=true
      ;;
    *)
      echo "Unknown option: $arg" >&2
      echo "Usage: $0 [--build]" >&2
      exit 1
      ;;
  esac
done

AUTH_JAR="$ROOT_DIR/shed-planner-auth/target/shed-planner-auth-0.0.1-SNAPSHOT.jar"
SERVICE_JAR="$ROOT_DIR/shed-planner-service/target/shed-planner-service-0.0.1-SNAPSHOT.jar"
JSF_JAR="$ROOT_DIR/shed-planner-jsf/target/shed-planner-jsf-0.0.1-SNAPSHOT.jar"

if [ "$BUILD" = true ] || [ ! -f "$AUTH_JAR" ] || [ ! -f "$SERVICE_JAR" ] || [ ! -f "$JSF_JAR" ]; then
  echo "Building packaged JARs..."
  mvn package -DskipTests -Dpitest.skip=true
fi

mkdir -p "$ROOT_DIR/logs"

PIDS=()

cleanup() {
  if [ "${#PIDS[@]}" -gt 0 ]; then
    echo ""
    echo "Stopping Shed Planner services..."
    for (( i=${#PIDS[@]}-1; i>=0; i-- )); do
      pid="${PIDS[$i]}"
      if kill -0 "$pid" 2>/dev/null; then
        kill "$pid" 2>/dev/null || true
      fi
    done
    wait 2>/dev/null || true
    echo "All services stopped."
  fi
}

trap cleanup INT TERM EXIT

wait_for_health() {
  local name="$1"
  local url="$2"
  local pid="$3"
  local log_file="$4"
  local timeout=60
  local elapsed=0

  while [ "$elapsed" -lt "$timeout" ]; do
    if ! kill -0 "$pid" 2>/dev/null; then
      echo "$name exited unexpectedly. Last log lines:" >&2
      tail -n 30 "$log_file" >&2 || true
      exit 1
    fi
    if curl -fsS "$url/actuator/health" >/dev/null 2>&1; then
      return 0
    fi
    sleep 1
    elapsed=$((elapsed + 1))
  done

  echo "Timed out waiting for $name at $url/actuator/health" >&2
  tail -n 30 "$log_file" >&2 || true
  exit 1
}

start_service() {
  local name="$1"
  local jar="$2"
  local url="$3"
  local log_file="$4"

  echo "Starting $name ($url)..."
  java -jar "$jar" >"$log_file" 2>&1 &
  local pid=$!
  PIDS+=("$pid")
  wait_for_health "$name" "$url" "$pid" "$log_file"
  echo "$name is UP."
}

start_service "shed-planner-auth" "$AUTH_JAR" "http://localhost:8081" "$ROOT_DIR/logs/auth.log"
start_service "shed-planner-service" "$SERVICE_JAR" "http://localhost:8082" "$ROOT_DIR/logs/service.log"
start_service "shed-planner-jsf" "$JSF_JAR" "http://localhost:8080" "$ROOT_DIR/logs/jsf.log"

echo ""
echo "All 3 Shed Planner services are running:"
echo "  - Auth Service:    http://localhost:8081  (logs/auth.log)"
echo "  - Planner Service: http://localhost:8082  (logs/service.log)"
echo "  - JSF Front End:   http://localhost:8080  (logs/jsf.log)"
echo ""
echo "Open http://localhost:8080 in your browser."
echo "Press Ctrl+C to stop all services."

wait
