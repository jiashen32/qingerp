#!/usr/bin/env bash
# E2E 全链路测试脚本（任务 16）：
#   1. 重建 lighterp_e2e 数据库（01_schema + 02_init_data + 03_demo_data）
#   2. 清空 E2E Redis 专用库（DB 14）
#   3. 打包并后台启动后端（--spring.profiles.active=e2e，端口 8080）
#   4. 后台启动前端 Vite（端口 5173）
#   5. 等待健康检查通过 → 运行 Playwright（frontend/e2e）
#   6. 退出时清理前后端进程；测试退出码原样返回
# 用法：bash scripts/e2e.sh [-- playwright 额外参数，如 01-auth]
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
. "$ROOT/scripts/_env.sh"
cd "$ROOT"

TMP_DIR="$ROOT/.cache/tmp"
mkdir -p "$TMP_DIR" "$ROOT/logs"
BACKEND_LOG="$TMP_DIR/e2e-backend.log"
FRONTEND_LOG="$TMP_DIR/e2e-frontend.log"
BACKEND_JAR="$ROOT/backend/target/lighterp-server.jar"

BACKEND_PID=""
FRONTEND_PID=""

# 杀掉进程树（Git Bash 下先尝试 kill，再兜底 taskkill）
kill_tree() {
  local pid="$1"
  [ -z "$pid" ] && return 0
  if command -v taskkill >/dev/null 2>&1; then
    taskkill //F //T //PID "$pid" >/dev/null 2>&1 || true
  fi
  kill "$pid" >/dev/null 2>&1 || true
}

cleanup() {
  echo "== 清理进程 =="
  kill_tree "$FRONTEND_PID"
  kill_tree "$BACKEND_PID"
  BACKEND_PID=""
  FRONTEND_PID=""
}
trap cleanup EXIT

# 端口占用检查（避免误连旧进程）
port_busy() {
  (echo > /dev/tcp/127.0.0.1/"$1") 2>/dev/null
}
for port in 8080 5173; do
  if port_busy "$port"; then
    echo "ERROR: 端口 $port 已被占用，请先停止占用进程（可运行 scripts/check-env.sh 查看）" >&2
    exit 1
  fi
done

echo "== [1/5] 重建 lighterp_e2e 数据库 =="
export MYSQL_PWD="$LIGHTERP_DB_PASSWORD"
MYSQL=(mysql -h127.0.0.1 -P3306 -u"$LIGHTERP_DB_USERNAME" --default-character-set=utf8mb4 --protocol=TCP)
"${MYSQL[@]}" -e "DROP DATABASE IF EXISTS lighterp_e2e; CREATE DATABASE lighterp_e2e DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
"${MYSQL[@]}" lighterp_e2e < "$ROOT/sql/01_schema.sql"
"${MYSQL[@]}" lighterp_e2e < "$ROOT/sql/02_init_data.sql"
"${MYSQL[@]}" lighterp_e2e < "$ROOT/sql/03_demo_data.sql"
echo "  lighterp_e2e 重建完成（schema + seed + demo）"

echo "== [2/5] 清空 E2E Redis 库（DB 14） =="
node "$ROOT/frontend/e2e/redis.js" flush

echo "== [3/5] 打包并启动后端（e2e profile） =="
"$ROOT/scripts/mvn.sh" -f "$ROOT/backend/pom.xml" -q -DskipTests package
if [ ! -f "$BACKEND_JAR" ]; then
  echo "ERROR: 后端打包产物不存在：$BACKEND_JAR" >&2
  exit 1
fi
: > "$BACKEND_LOG"
java -Dfile.encoding=UTF-8 -Djava.io.tmpdir="$TMP_DIR" -jar "$BACKEND_JAR" --spring.profiles.active=e2e > "$BACKEND_LOG" 2>&1 &
BACKEND_PID=$!

echo "  等待后端健康检查 http://localhost:8080/api/auth/captcha ..."
BACKEND_OK=0
for i in $(seq 1 120); do
  code=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/api/auth/captcha || true)
  if [ "$code" = "200" ]; then
    BACKEND_OK=1
    echo "  后端已就绪（${i}s）"
    break
  fi
  if ! kill -0 "$BACKEND_PID" 2>/dev/null; then
    echo "ERROR: 后端进程已退出，日志尾部：" >&2
    tail -n 40 "$BACKEND_LOG" >&2
    exit 1
  fi
  sleep 1
done
if [ "$BACKEND_OK" -ne 1 ]; then
  echo "ERROR: 后端等待超时（120s），日志尾部：" >&2
  tail -n 40 "$BACKEND_LOG" >&2
  exit 1
fi

echo "== [4/5] 启动前端 Vite（5173） =="
: > "$FRONTEND_LOG"
(cd "$ROOT/frontend" && exec node node_modules/vite/bin/vite.js --port 5173 --strictPort) > "$FRONTEND_LOG" 2>&1 &
FRONTEND_PID=$!
FRONTEND_OK=0
for i in $(seq 1 60); do
  code=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:5173/ || true)
  if [ "$code" = "200" ]; then
    FRONTEND_OK=1
    echo "  前端已就绪（${i}s）"
    break
  fi
  if ! kill -0 "$FRONTEND_PID" 2>/dev/null; then
    echo "ERROR: 前端进程已退出，日志尾部：" >&2
    tail -n 40 "$FRONTEND_LOG" >&2
    exit 1
  fi
  sleep 1
done
if [ "$FRONTEND_OK" -ne 1 ]; then
  echo "ERROR: 前端等待超时（60s），日志尾部：" >&2
  tail -n 40 "$FRONTEND_LOG" >&2
  exit 1
fi

echo "== [5/5] 运行 Playwright E2E =="
cd "$ROOT/frontend"
node node_modules/@playwright/test/cli.js test --config=e2e/playwright.config.js "$@"
RC=$?
echo "== E2E 结束：exit code = $RC =="
exit "$RC"
