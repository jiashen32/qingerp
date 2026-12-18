#!/usr/bin/env bash
# 小程序静态校验：JSON 合法性、页面/组件文件存在、JS 语法、WXML 标签配对、路由目标注册
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
node "$ROOT/scripts/miniapp-verify.js" "$ROOT/miniapp"
