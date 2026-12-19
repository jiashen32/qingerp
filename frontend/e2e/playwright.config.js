/**
 * Playwright E2E 配置（任务 16）。
 * - 运行方式：bash scripts/e2e.sh（负责重建库、起后端 8080、起前端 5173、跑本配置、清理进程）
 * - 也可在服务已启动时：cd frontend && npm run test:e2e
 * - 浏览器使用本机已安装的 Chrome（channel: 'chrome'），不下载浏览器到 C 盘
 * - 报告与失败产物输出到 F 盘 .cache/tmp（相对本配置目录：frontend/e2e → ../../.cache/tmp）
 */
import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: '.',
  testMatch: /.*\.spec\.js/,
  // E2E 共享同一套 lighterp_e2e 数据，顺序执行避免相互干扰
  fullyParallel: false,
  workers: 1,
  forbidOnly: !!process.env.CI,
  retries: 0,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: [
    ['list'],
    ['html', { outputFolder: '../../.cache/tmp/playwright-report', open: 'never' }]
  ],
  outputDir: '../../.cache/tmp/test-results',
  use: {
    baseURL: 'http://localhost:5173',
    channel: 'chrome',
    headless: true,
    viewport: { width: 1440, height: 900 },
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    acceptDownloads: true
  }
})
