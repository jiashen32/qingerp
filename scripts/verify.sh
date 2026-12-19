#!/usr/bin/env bash
# 一键回归验证脚本（任务 17）：
#   1. 后端全部测试（*Test 单元 + *IT 集成）
#   2. 前端单测 + 生产构建
#   3. Playwright E2E（scripts/e2e.sh：重建库 → 起后端/前端 → 全量 spec → 清理）
#   4. 小程序静态校验（scripts/miniapp-verify.sh）
# 汇总每项结果到 .cache/tmp/verify-summary.log 与屏幕；任意一项失败则整体退出码非 0。
# 用法：bash scripts/verify.sh [--skip-e2e]
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
. "$ROOT/scripts/_env.sh"
cd "$ROOT"
mkdir -p "$ROOT/.cache/tmp" "$ROOT/logs"

SKIP_E2E=0
[ "${1:-}" = "--skip-e2e" ] && SKIP_E2E=1

LOG_DIR="$ROOT/.cache/tmp"
SUMMARY="$LOG_DIR/verify-summary.log"
: > "$SUMMARY"

# 记录一项结果：verify_result <名称> <退出码> <日志路径> <提取模式>
verify_result() {
  local name="$1" code="$2" log="$3" pattern="${4:-Tests run:|passed|PASS|FAIL|ERROR}"
  local tail_line
  tail_line=$(grep -E "$pattern" "$log" 2>/dev/null | tail -1 | sed 's/^[[:space:]]*//')
  local status="PASS"
  [ "$code" -ne 0 ] && status="FAIL"
  printf '[%s] %-16s exit=%s  %s\n' "$status" "$name" "$code" "${tail_line:-（无匹配摘要）}" | tee -a "$SUMMARY"
  return "$code"
}

# 1. 后端测试
echo "== [1/4] 后端测试：mvn test -Dtest='*Test,*IT' =="
BACKEND_LOG="$LOG_DIR/verify-backend.log"
"$ROOT/scripts/mvn.sh" -f "$ROOT/backend/pom.xml" test -Dtest='*Test,*IT' > "$BACKEND_LOG" 2>&1
BACKEND_RC=$?
verify_result "backend-tests" "$BACKEND_RC" "$BACKEND_LOG" "Tests run:|BUILD" || true

# 2. 前端单测 + 构建
echo "== [2/4] 前端单测与构建 =="
FRONTEND_LOG="$LOG_DIR/verify-frontend.log"
(cd "$ROOT/frontend" && npm run test:run && npx vite build) > "$FRONTEND_LOG" 2>&1
FRONTEND_RC=$?
verify_result "frontend" "$FRONTEND_RC" "$FRONTEND_LOG" "Test Files|Tests  |built in|error" || true

# 3. E2E
if [ "$SKIP_E2E" -eq 0 ]; then
  echo "== [3/4] E2E：scripts/e2e.sh =="
  E2E_LOG="$LOG_DIR/verify-e2e.log"
  bash "$ROOT/scripts/e2e.sh" > "$E2E_LOG" 2>&1
  E2E_RC=$?
  verify_result "e2e" "$E2E_RC" "$E2E_LOG" "passed|failed|E2E 结束" || true
else
  echo "== [3/4] E2E：已跳过（--skip-e2e） =="
  E2E_RC=0
fi

# 4. 小程序静态校验
echo "== [4/4] 小程序静态校验 =="
MINI_LOG="$LOG_DIR/verify-miniapp.log"
bash "$ROOT/scripts/miniapp-verify.sh" > "$MINI_LOG" 2>&1
MINI_RC=$?
verify_result "miniapp" "$MINI_RC" "$MINI_LOG" "miniapp-verify|PASS|FAIL" || true

echo "== 汇总（$(date '+%Y-%m-%d %H:%M:%S')） =="
cat "$SUMMARY"

if [ "$BACKEND_RC" -ne 0 ] || [ "$FRONTEND_RC" -ne 0 ] || [ "$E2E_RC" -ne 0 ] || [ "$MINI_RC" -ne 0 ]; then
  echo "VERIFY FAILED"
  exit 1
fi
echo "VERIFY ALL PASS"
exit 0
