#!/usr/bin/env bash
# 数据库初始化脚本：创建 lighterp / lighterp_test / lighterp_e2e 并导入 SQL
# 用法：scripts/db-init.sh [--schema-only]
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
. "$ROOT/scripts/_env.sh"
MYSQL=(mysql -h127.0.0.1 -P3306 -u"$LIGHTERP_DB_USERNAME" --default-character-set=utf8mb4 --protocol=TCP)
[ -n "$LIGHTERP_DB_PASSWORD" ] && export MYSQL_PWD="$LIGHTERP_DB_PASSWORD"
SCHEMA_ONLY=0
[ "${1:-}" = "--schema-only" ] && SCHEMA_ONLY=1
q() { "${MYSQL[@]}" -e "$1"; }
imp() { "${MYSQL[@]}" "$2" < "$1"; }
recreate() { q "DROP DATABASE IF EXISTS \`$1\`; CREATE DATABASE \`$1\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"; }

# 演示库：保留已有数据，按表结构重建由调用方决定；这里首次创建并导入
q "CREATE DATABASE IF NOT EXISTS lighterp DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
recreate lighterp
imp "$ROOT/sql/01_schema.sql" lighterp
if [ "$SCHEMA_ONLY" -eq 0 ]; then
  imp "$ROOT/sql/02_init_data.sql" lighterp
  [ -f "$ROOT/sql/03_demo_data.sql" ] && imp "$ROOT/sql/03_demo_data.sql" lighterp
fi
# 测试库：表结构 + 种子数据
recreate lighterp_test
imp "$ROOT/sql/01_schema.sql" lighterp_test
imp "$ROOT/sql/02_init_data.sql" lighterp_test
# E2E 库：表结构 + 种子 + 演示数据
recreate lighterp_e2e
imp "$ROOT/sql/01_schema.sql" lighterp_e2e
imp "$ROOT/sql/02_init_data.sql" lighterp_e2e
if [ "$SCHEMA_ONLY" -eq 0 ] && [ -f "$ROOT/sql/03_demo_data.sql" ]; then imp "$ROOT/sql/03_demo_data.sql" lighterp_e2e; fi
echo "db-init done: lighterp / lighterp_test / lighterp_e2e"
