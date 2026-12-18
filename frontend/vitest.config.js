import { defineConfig } from 'vitest/config'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// Vitest 配置：happy-dom 环境 + setup 文件，`@` 指向 src
// element-plus 需内联进测试依赖图，否则其内部 CJS 依赖 async-validator 的 default 互操作在 Node 外部化模式下失效
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  test: {
    environment: 'happy-dom',
    globals: true,
    setupFiles: ['./tests/setup.js'],
    include: ['tests/unit/**/*.spec.js'],
    server: {
      deps: {
        inline: ['element-plus']
      }
    }
  }
})
