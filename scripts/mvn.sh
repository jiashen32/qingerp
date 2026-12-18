#!/usr/bin/env bash
# F 盘 Maven 封装：使用 F:\2\erp\.tools\maven，本地仓库固定在 F 盘，临时目录也在 F 盘
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
. "$ROOT/scripts/_env.sh"
export MAVEN_HOME="$ROOT/.tools/maven"
export MAVEN_OPTS="-Djava.io.tmpdir=$ROOT/.cache/tmp -Dfile.encoding=UTF-8"
exec "$MAVEN_HOME/bin/mvn" -s "$ROOT/scripts/maven-settings.xml" -Dmaven.repo.local="$ROOT/.cache/maven-repo" "$@"
