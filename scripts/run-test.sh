#!/usr/bin/env bash
# 运行后端指定测试：scripts/run-test.sh 'TestName1,TestName2' [logfile]
# 例：scripts/run-test.sh 'ResultTest,SeqServiceTest'
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PATTERN="${1:-*Test}"
LOG="${2:-$ROOT/.cache/tmp/test-run.log}"
mkdir -p "$ROOT/.cache/tmp"
"$ROOT/scripts/mvn.sh" -q -f "$ROOT/backend/pom.xml" test -Dtest="$PATTERN" > "$LOG" 2>&1
CODE=$?
echo "EXIT=$CODE"
grep -E "Tests run:|ERROR|FAIL|BUILD" "$LOG" | tail -30
exit $CODE
