// 在 Windows 上以真实路径大小写启动 vitest（避免 Git Bash 盘符小写路径导致 vitest 运行时模块被加载两份）
import { spawn } from 'node:child_process'
import { realpathSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, resolve } from 'node:path'

const root = dirname(dirname(fileURLToPath(import.meta.url)))
const cwd = realpathSync.native(root)
const bin = resolve(cwd, 'node_modules', 'vitest', 'vitest.mjs')
const child = spawn(process.execPath, [bin, ...process.argv.slice(2)], {
  cwd,
  stdio: 'inherit',
  env: { ...process.env, VITEST_CWD_NORMALIZED: '1' }
})
child.on('exit', (code) => process.exit(code ?? 1))
