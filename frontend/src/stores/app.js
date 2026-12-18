import { defineStore } from 'pinia'

/**
 * 应用布局 store：侧边栏折叠状态（持久化到 localStorage）。
 */
export const useAppStore = defineStore('app', {
  state: () => ({
    sidebarCollapsed: localStorage.getItem('lighterp_sidebar_collapsed') === '1'
  }),
  actions: {
    /**
     * 切换侧边栏折叠状态。
     */
    toggleSidebar() {
      this.sidebarCollapsed = !this.sidebarCollapsed
      localStorage.setItem('lighterp_sidebar_collapsed', this.sidebarCollapsed ? '1' : '0')
    },
    /**
     * 设置侧边栏折叠状态。
     * @param {boolean} collapsed 是否折叠
     */
    setSidebarCollapsed(collapsed) {
      this.sidebarCollapsed = !!collapsed
      localStorage.setItem('lighterp_sidebar_collapsed', this.sidebarCollapsed ? '1' : '0')
    }
  }
})
