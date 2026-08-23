#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# Audita local development helper
# Usage: ./dev.sh <command> [target]
#
# Commands:
#   start   [api|web|all]   Start services (default: all)
#   stop    [api|web|all]   Stop services  (default: all)
#   restart [api|web|all]   Restart services (default: all)
#   build   [api|web|all]   Build services  (default: all)
#   status                  Show running services
#   logs    [api|web]       Tail logs for a service
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
API_DIR="$SCRIPT_DIR/audita-api"
WEB_DIR="$SCRIPT_DIR/audita-web"

PID_DIR="$SCRIPT_DIR/.dev"
API_PID_FILE="$PID_DIR/api.pid"
WEB_PID_FILE="$PID_DIR/web.pid"
API_LOG="$PID_DIR/api.log"
WEB_LOG="$PID_DIR/web.log"

# ── Colours ──────────────────────────────────────────────────────────────────
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[0;33m'
CYAN='\033[0;36m'
BOLD='\033[1m'
NC='\033[0m'

info()  { echo -e "${CYAN}▸${NC} $*"; }
ok()    { echo -e "${GREEN}✔${NC} $*"; }
warn()  { echo -e "${YELLOW}⚠${NC} $*"; }
err()   { echo -e "${RED}✖${NC} $*" >&2; }

# ── Helpers ──────────────────────────────────────────────────────────────────

ensure_pid_dir() {
    mkdir -p "$PID_DIR"
}

is_running() {
    local pid_file="$1"
    if [[ -f "$pid_file" ]]; then
        local pid
        pid=$(<"$pid_file")
        if kill -0 "$pid" 2>/dev/null; then
            return 0
        fi
        # Stale pid file
        rm -f "$pid_file"
    fi
    return 1
}

get_pid() {
    local pid_file="$1"
    if [[ -f "$pid_file" ]]; then
        cat "$pid_file"
    fi
}

wait_for_port() {
    local port="$1"
    local label="$2"
    local timeout="${3:-60}"
    local elapsed=0
    info "Waiting for $label to start on port $port ..."
    while ! (echo >/dev/tcp/localhost/"$port") 2>/dev/null; do
        if [[ $elapsed -ge $timeout ]]; then
            err "$label did not start within ${timeout}s — check logs: $PID_DIR/${label}.log"
            return 1
        fi
        sleep 1
        elapsed=$((elapsed + 1))
    done
    ok "$label is up on port $port (${elapsed}s)"
}

# Kill any process LISTENING on the given port.
# Only targets listening sockets — avoids killing processes that merely have
# a client connection to the port (e.g. a JDBC connection to PostgreSQL).
kill_port() {
    local port="$1"
    local pids
    if command -v lsof &>/dev/null; then
        # -sTCP:LISTEN filters to only listening sockets
        pids=$(lsof -ti -sTCP:LISTEN :"$port" 2>/dev/null || true)
    elif command -v fuser &>/dev/null; then
        pids=$(fuser "$port"/tcp 2>/dev/null | tr -s ' ' '\n' || true)
    else
        warn "Neither lsof nor fuser available — cannot kill processes on port $port"
        return 0
    fi
    if [[ -n "$pids" ]]; then
        warn "Killing leftover process(es) listening on port $port: $pids"
        echo "$pids" | xargs kill -9 2>/dev/null || true
        sleep 1
    fi
}

# ── Load environment ─────────────────────────────────────────────────────────

# Source a .env file, exporting all variables.
# Existing environment variables are NOT overridden (env file acts as defaults).
load_env_file() {
    local env_file="$1"
    local label="$2"
    if [[ -f "$env_file" ]]; then
        set -a
        # shellcheck disable=SC1090
        source "$env_file"
        set +a
        info "Loaded $label .env from $env_file"
    else
        warn "$label .env not found at $env_file — using existing environment variables"
    fi
}

load_api_env() {
    load_env_file "$API_DIR/.env" "API"
}

load_web_env() {
    load_env_file "$WEB_DIR/.env" "Web"
}

# ── API (Backend) ────────────────────────────────────────────────────────────

start_api() {
    if is_running "$API_PID_FILE"; then
        warn "API already running (PID $(get_pid "$API_PID_FILE"))"
        return 0
    fi

    load_api_env
    ensure_pid_dir

    # Clean up any orphaned process still holding the port
    local api_port="${PORT:-8080}"
    if (echo >/dev/tcp/localhost/"$api_port") 2>/dev/null; then
        warn "Port $api_port is already in use — attempting to kill the process"
        kill_port "$api_port"
    fi

    info "Starting API (Gradle bootRun) ..."
    (
        cd "$API_DIR"
        ./gradlew :api:bootRun >>"$API_LOG" 2>&1
    ) &
    local pid=$!
    disown "$pid" 2>/dev/null || true
    echo "$pid" >"$API_PID_FILE"
    info "API process started (PID $pid) — logging to $API_LOG"

    # Gradle forks a child JVM; wait for the port to confirm it's ready
    wait_for_port "$api_port" "API" 120
}

stop_api() {
    load_api_env
    local api_port="${PORT:-8080}"

    if is_running "$API_PID_FILE"; then
        local pid
        pid=$(get_pid "$API_PID_FILE")
        info "Stopping API (PID $pid) ..."

        # Kill the entire process group (Gradle wrapper + JVM child)
        kill -- -"$pid" 2>/dev/null || true
        # Fallback: kill the pid directly and any children
        kill "$pid" 2>/dev/null || true
        pkill -P "$pid" 2>/dev/null || true

        # Wait briefly for graceful shutdown
        local waited=0
        while kill -0 "$pid" 2>/dev/null && [[ $waited -lt 15 ]]; do
            sleep 1
            waited=$((waited + 1))
        done

        # Force kill if still alive
        if kill -0 "$pid" 2>/dev/null; then
            warn "API did not stop gracefully — sending SIGKILL"
            kill -9 "$pid" 2>/dev/null || true
            pkill -9 -P "$pid" 2>/dev/null || true
        fi

        rm -f "$API_PID_FILE"
    else
        warn "API PID file not found"
    fi

    # Always clean up any orphaned process on the port (Gradle-forked JVM)
    kill_port "$api_port"
    ok "API stopped"
}

# ── Web (Frontend) ───────────────────────────────────────────────────────────

start_web() {
    if is_running "$WEB_PID_FILE"; then
        warn "Web already running (PID $(get_pid "$WEB_PID_FILE"))"
        return 0
    fi

    load_web_env
    ensure_pid_dir

    # Clean up any orphaned process still holding the port
    local web_port="${NUXT_PORT:-7010}"
    if (echo >/dev/tcp/localhost/"$web_port") 2>/dev/null; then
        warn "Port $web_port is already in use — attempting to kill the process"
        kill_port "$web_port"
    fi

    info "Installing frontend dependencies (if needed) ..."
    (cd "$WEB_DIR" && pnpm install --frozen-lockfile 2>/dev/null) || \
        (cd "$WEB_DIR" && pnpm install)

    info "Starting Web (Nuxt dev server) ..."
    (
        cd "$WEB_DIR"
        pnpm dev >>"$WEB_LOG" 2>&1
    ) &
    local pid=$!
    disown "$pid" 2>/dev/null || true
    echo "$pid" >"$WEB_PID_FILE"
    info "Web process started (PID $pid) — logging to $WEB_LOG"

    # Nuxt dev server port (default 7010, but check nuxt.config or output)
    wait_for_port "$web_port" "Web" 60
}

stop_web() {
    load_web_env
    local web_port="${NUXT_PORT:-7010}"

    if is_running "$WEB_PID_FILE"; then
        local pid
        pid=$(get_pid "$WEB_PID_FILE")
        info "Stopping Web (PID $pid) ..."

        kill "$pid" 2>/dev/null || true
        pkill -P "$pid" 2>/dev/null || true

        local waited=0
        while kill -0 "$pid" 2>/dev/null && [[ $waited -lt 10 ]]; do
            sleep 1
            waited=$((waited + 1))
        done

        if kill -0 "$pid" 2>/dev/null; then
            warn "Web did not stop gracefully — sending SIGKILL"
            kill -9 "$pid" 2>/dev/null || true
            pkill -9 -P "$pid" 2>/dev/null || true
        fi

        rm -f "$WEB_PID_FILE"
    else
        warn "Web PID file not found"
    fi

    # Always clean up any orphaned process on the port
    kill_port "$web_port"
    ok "Web stopped"
}

# ── Build ────────────────────────────────────────────────────────────────────

build_api() {
    load_api_env
    info "Building API (Gradle) ..."
    (cd "$API_DIR" && ./gradlew :api:build -x test)
    ok "API build complete"
}

build_web() {
    load_web_env
    info "Building Web (Nuxt) ..."
    (cd "$WEB_DIR" && pnpm install --frozen-lockfile 2>/dev/null || pnpm install)
    (cd "$WEB_DIR" && pnpm build)
    ok "Web build complete"
}

# ── Status ───────────────────────────────────────────────────────────────────

show_status() {
    echo ""
    echo -e "${BOLD}Audita Dev Status${NC}"
    echo "──────────────────────────────"

    if is_running "$API_PID_FILE"; then
        ok "API  — running (PID $(get_pid "$API_PID_FILE"))"
    else
        warn "API  — stopped"
    fi

    if is_running "$WEB_PID_FILE"; then
        ok "Web  — running (PID $(get_pid "$WEB_PID_FILE"))"
    else
        warn "Web  — stopped"
    fi

    echo ""
}

# ── Logs ─────────────────────────────────────────────────────────────────────

tail_logs() {
    local target="${1:-all}"
    case "$target" in
        api)
            if [[ -f "$API_LOG" ]]; then
                tail -f "$API_LOG"
            else
                err "No API log file found"
            fi
            ;;
        web)
            if [[ -f "$WEB_LOG" ]]; then
                tail -f "$WEB_LOG"
            else
                err "No Web log file found"
            fi
            ;;
        all)
            if [[ -f "$API_LOG" || -f "$WEB_LOG" ]]; then
                tail -f "$API_LOG" "$WEB_LOG"
            else
                err "No log files found"
            fi
            ;;
        *)
            err "Unknown target: $target (use api, web, or all)"
            exit 1
            ;;
    esac
}

# ── Main ─────────────────────────────────────────────────────────────────────

usage() {
    echo ""
    echo -e "${BOLD}Usage:${NC} ./dev.sh <command> [target]"
    echo ""
    echo -e "${BOLD}Commands:${NC}"
    echo "  start   [api|web|all]   Start services (default: all)"
    echo "  stop    [api|web|all]   Stop services  (default: all)"
    echo "  restart [api|web|all]   Restart services (default: all)"
    echo "  build   [api|web|all]   Build services  (default: all)"
    echo "  status                  Show running services"
    echo "  logs    [api|web|all]   Tail service logs"
    echo ""
}

COMMAND="${1:-}"
TARGET="${2:-all}"

case "$COMMAND" in
    start)
        case "$TARGET" in
            api)    start_api ;;
            web)    start_web ;;
            all)    start_api; start_web ;;
            *)      err "Unknown target: $TARGET"; usage; exit 1 ;;
        esac
        ;;
    stop)
        case "$TARGET" in
            api)    stop_api ;;
            web)    stop_web ;;
            all)    stop_web; stop_api ;;
            *)      err "Unknown target: $TARGET"; usage; exit 1 ;;
        esac
        ;;
    restart)
        case "$TARGET" in
            api)    stop_api; start_api ;;
            web)    stop_web; start_web ;;
            all)    stop_web; stop_api; start_api; start_web ;;
            *)      err "Unknown target: $TARGET"; usage; exit 1 ;;
        esac
        ;;
    build)
        case "$TARGET" in
            api)    build_api ;;
            web)    build_web ;;
            all)    build_api; build_web ;;
            *)      err "Unknown target: $TARGET"; usage; exit 1 ;;
        esac
        ;;
    status)
        show_status
        ;;
    logs)
        tail_logs "${TARGET}"
        ;;
    *)
        usage
        exit 1
        ;;
esac