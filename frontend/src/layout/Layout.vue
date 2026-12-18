<template>
  <el-container class="layout">
    <el-aside :width="sidebarWidth" class="layout-aside">
      <Sidebar :collapsed="appStore.sidebarCollapsed" />
    </el-aside>
    <el-container class="layout-main">
      <el-header class="layout-header">
        <Navbar />
      </el-header>
      <el-main class="layout-content">
        <router-view v-slot="{ Component, route }">
          <transition name="fade" mode="out-in">
            <component :is="Component" :key="route.fullPath" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useAppStore } from '@/stores/app'
import Sidebar from './components/Sidebar.vue'
import Navbar from './components/Navbar.vue'

/**
 * 后台主布局：左侧菜单栏（可折叠）+ 顶部导航栏 + 内容区。
 */
const appStore = useAppStore()

/** 侧边栏宽度：折叠时 64px，展开时 220px */
const sidebarWidth = computed(() => (appStore.sidebarCollapsed ? '64px' : '220px'))
</script>

<style scoped>
.layout {
  height: 100vh;
  width: 100%;
  overflow: hidden;
}

.layout-aside {
  background: var(--lr-sidebar-bg);
  transition: width 0.2s ease;
  overflow: hidden;
}

.layout-main {
  min-width: 0;
  height: 100vh;
}

.layout-header {
  height: var(--lr-navbar-height);
  padding: 0;
  background: #ffffff;
  border-bottom: 1px solid var(--lr-border);
  box-shadow: 0 1px 2px rgba(15, 42, 42, 0.04);
  z-index: 10;
}

.layout-content {
  padding: 16px;
  background: var(--lr-bg);
  overflow: auto;
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.15s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
