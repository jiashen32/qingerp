// 测试环境全局 stub：补齐 happy-dom 缺失的浏览器 API
// 注意：使用 vitest globals（vi / beforeEach），不在 setup 文件中 import vitest
if (!window.matchMedia) {
  window.matchMedia = vi.fn().mockImplementation((query) => ({
    matches: false,
    media: query,
    onchange: null,
    addListener: vi.fn(),
    removeListener: vi.fn(),
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    dispatchEvent: vi.fn()
  }))
}

if (!globalThis.ResizeObserver) {
  globalThis.ResizeObserver = class {
    observe() {}
    unobserve() {}
    disconnect() {}
  }
}

beforeEach(() => {
  // 每个用例前清空本地存储，避免登录态串扰
  localStorage.clear()
  sessionStorage.clear()
})
