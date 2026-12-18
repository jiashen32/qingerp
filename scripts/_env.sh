#!/usr/bin/env bash
# 加载本地环境配置（.cache/env.local.sh 不提交）
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
[ -f "$ROOT/.cache/env.local.sh" ] && set -a && . "$ROOT/.cache/env.local.sh" && set +a
export LIGHTERP_DB_USERNAME="${LIGHTERP_DB_USERNAME:-root}"
export LIGHTERP_DB_PASSWORD="${LIGHTERP_DB_PASSWORD:-}"
export LIGHTERP_REDIS_HOST="${LIGHTERP_REDIS_HOST:-127.0.0.1}"
export LIGHTERP_REDIS_PORT="${LIGHTERP_REDIS_PORT:-6379}"
export LIGHTERP_REDIS_PASSWORD="${LIGHTERP_REDIS_PASSWORD:-}"
export TMP="$ROOT/.cache/tmp" TEMP="$ROOT/.cache/tmp" TMPDIR="$ROOT/.cache/tmp"
export npm_config_cache="$ROOT/.cache/npm-cache" npm_config_tmp="$ROOT/.cache/tmp"
