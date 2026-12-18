#!/usr/bin/env bash
# 环境探测：MySQL / Redis / 端口 / Node / Java（密码从环境变量或 .cache/env.local.sh 读取）
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
. "$ROOT/scripts/_env.sh"
FAIL=0
ok() { echo "  [PASS] $1"; }
bad() { echo "  [FAIL] $1"; FAIL=1; }

echo "== 基础工具 =="
java -version >/dev/null 2>&1 && ok "java: $(java -version 2>&1 | head -1)" || bad "java 不可用"
node -v >/dev/null 2>&1 && ok "node: $(node -v)" || bad "node 不可用"
[ -x "$ROOT/.tools/maven/bin/mvn" ] && ok "maven: $ROOT/.tools/maven" || bad "maven 未安装到 .tools/maven"

echo "== MySQL =="
export MYSQL_PWD="$LIGHTERP_DB_PASSWORD"
if [ -n "$LIGHTERP_DB_PASSWORD" ] && mysql -h127.0.0.1 -P3306 -u"$LIGHTERP_DB_USERNAME" -e "select 1" >/dev/null 2>&1; then
  ok "MySQL 127.0.0.1:3306 可连接（$(mysql -h127.0.0.1 -u"$LIGHTERP_DB_USERNAME" -N -e 'select version()' 2>/dev/null)）"
else
  bad "MySQL 127.0.0.1:3306 不可连接（检查 .cache/env.local.sh 或环境变量）"
fi

echo "== Redis =="
if python - "$LIGHTERP_REDIS_HOST" "$LIGHTERP_REDIS_PORT" "$LIGHTERP_REDIS_PASSWORD" <<'PY' 2>/dev/null
import socket,sys
h,p,pw=sys.argv[1],int(sys.argv[2]),sys.argv[3]
s=socket.create_connection((h,p),3)
if pw:
    b=pw.encode(); s.sendall(b"*2\r\n$4\r\nAUTH\r\n$%d\r\n%s\r\n"%(len(b),b)); r=s.recv(100)
    if not r.startswith(b"+OK"): sys.exit(1)
s.sendall(b"*1\r\n$4\r\nPING\r\n"); r=s.recv(100); s.close()
sys.exit(0 if r.startswith(b"+PONG") else 2)
PY
then ok "Redis $LIGHTERP_REDIS_HOST:$LIGHTERP_REDIS_PORT 可连接（认证通过）"; else bad "Redis $LIGHTERP_REDIS_HOST:$LIGHTERP_REDIS_PORT 不可连接或认证失败（虚拟机是否开机？）"; fi

echo "== 端口 =="
for port in 8080 5173; do
  if (echo > /dev/tcp/127.0.0.1/$port) 2>/dev/null; then echo "  [INFO] 端口 $port 已被占用"; else echo "  [PASS] 端口 $port 空闲"; fi
done

echo "== 结果 =="
if [ "$FAIL" -eq 0 ]; then echo "ALL PASS"; else echo "SOME CHECKS FAILED"; fi
exit $FAIL
