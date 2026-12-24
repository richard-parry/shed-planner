#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

BUILD=false
OPTION=""
PROFILE=""

while [ "$#" -gt 0 ]; do
  case "$1" in
    --build)
      BUILD=true
      shift
      ;;
    --option)
      if [ "$#" -lt 2 ]; then
        echo "Missing value for --option" >&2
        exit 1
      fi
      OPTION="$2"
      shift 2
      ;;
    --profile)
      if [ "$#" -lt 2 ]; then
        echo "Missing value for --profile" >&2
        exit 1
      fi
      PROFILE="$2"
      shift 2
      ;;
    *)
      echo "Unknown option: $1" >&2
      echo "Usage: $0 [--build] [--option 1|2|3|4|5] [--profile cpu|gpu]" >&2
      exit 1
      ;;
  esac
done

read_startup_option() {
  local choice=""
  while true; do
    echo ""
    echo "============================================================"
    echo "  Shed Planner - Startup Options"
    echo "============================================================"
    echo "  1) Start Shed services locally - no Docker or LocalAI"
    echo "  2) Start Shed services locally - with Docker LocalAI"
    echo "  3) Start Shed services in Docker - no LocalAI"
    echo "  4) Start Shed services in Docker - with LocalAI"
    echo "  5) Exit and do nothing"
    echo "============================================================"
    read -r -p "Select an option [1-5]: " choice
    case "$choice" in
      1|2|3|4|5)
        OPTION="$choice"
        return 0
        ;;
      *)
        echo "Invalid selection '$choice'. Please enter a number from 1 to 5."
        ;;
    esac
  done
}

read_localai_profile() {
  local choice=""
  while true; do
    echo ""
    echo "Select LocalAI profile:"
    echo "  1) CPU (default - no GPU required)"
    echo "  2) NVIDIA GPU (requires NVIDIA Container Toolkit)"
    read -r -p "Select profile [1-2, default 1]: " choice
    case "$choice" in
      ""|1)
        PROFILE="cpu"
        return 0
        ;;
      2)
        PROFILE="gpu"
        return 0
        ;;
      *)
        echo "Invalid selection '$choice'. Please enter 1 or 2."
        ;;
    esac
  done
}

if [ -z "$OPTION" ]; then
  read_startup_option
else
  case "$OPTION" in
    1|2|3|4|5) ;;
    *)
      echo "Invalid --option value: $OPTION (expected 1-5)" >&2
      exit 1
      ;;
  esac
fi

if [ "$OPTION" = "5" ]; then
  echo "Exiting without starting any services."
  exit 0
fi

if [ "$OPTION" = "2" ] || [ "$OPTION" = "4" ]; then
  if [ -z "$PROFILE" ]; then
    read_localai_profile
  else
    case "$PROFILE" in
      cpu|gpu) ;;
      *)
        echo "Invalid --profile value: $PROFILE (expected cpu or gpu)" >&2
        exit 1
        ;;
    esac
  fi
fi

if [ "$OPTION" = "3" ]; then
  export SHED_LOCALAI_ENABLED=false
  echo ""
  echo "Starting Shed Planner services in Docker (LocalAI disabled)..."
  echo "Open http://localhost:8080 in your browser once ready."
  exec docker compose up --build
fi

if [ "$OPTION" = "4" ]; then
  export SHED_LOCALAI_ENABLED=true
  echo ""
  echo "Starting Shed Planner services and LocalAI ($PROFILE) in Docker..."
  echo "  - JSF Front End: http://localhost:8080"
  echo "  - LocalAI API:   http://localhost:8085"
  echo "Open http://localhost:8080 in your browser once ready."
  exec docker compose --profile "$PROFILE" up --build
fi

AUTH_JAR="$ROOT_DIR/shed-planner-auth/target/shed-planner-auth-0.0.1-SNAPSHOT.jar"
SERVICE_JAR="$ROOT_DIR/shed-planner-service/target/shed-planner-service-0.0.1-SNAPSHOT.jar"
JSF_JAR="$ROOT_DIR/shed-planner-jsf/target/shed-planner-jsf-0.0.1-SNAPSHOT.jar"

if [ "$BUILD" = true ] || [ ! -f "$AUTH_JAR" ] || [ ! -f "$SERVICE_JAR" ] || [ ! -f "$JSF_JAR" ]; then
  echo "Building packaged JARs..."
  mvn package -DskipTests -Dpitest.skip=true
fi

mkdir -p "$ROOT_DIR/logs"

PIDS=()
STARTED_LOCALAI=false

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
    echo "All local services stopped."
  fi
  if [ "$STARTED_LOCALAI" = true ]; then
    echo "Stopping Docker LocalAI ($PROFILE profile)..."
    docker compose -f docker-compose.localai.yml --profile "$PROFILE" down || true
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

if [ "$OPTION" = "2" ]; then
  echo "Starting Docker LocalAI ($PROFILE profile) on http://localhost:8085..."
  docker compose -f docker-compose.localai.yml --profile "$PROFILE" up -d
  STARTED_LOCALAI=true
  export SHED_LOCALAI_ENABLED=true
  export SHED_LOCALAI_BASE_URL=http://localhost:8085
else
  export SHED_LOCALAI_ENABLED=false
fi

start_service "shed-planner-auth" "$AUTH_JAR" "http://localhost:8081" "$ROOT_DIR/logs/auth.log"
start_service "shed-planner-service" "$SERVICE_JAR" "http://localhost:8082" "$ROOT_DIR/logs/service.log"
start_service "shed-planner-jsf" "$JSF_JAR" "http://localhost:8080" "$ROOT_DIR/logs/jsf.log"

echo ""
echo "All 3 Shed Planner services are running:"
echo "  - Auth Service:    http://localhost:8081  (logs/auth.log)"
echo "  - Planner Service: http://localhost:8082  (logs/service.log)"
echo "  - JSF Front End:   http://localhost:8080  (logs/jsf.log)"
if [ "$STARTED_LOCALAI" = true ]; then
  echo "  - LocalAI ($PROFILE):   http://localhost:8085  (Docker)"
else
  echo "  - LocalAI:         disabled"
fi
echo ""
echo "Open http://localhost:8080 in your browser."
echo "Press Ctrl+C to stop all services."

wait
