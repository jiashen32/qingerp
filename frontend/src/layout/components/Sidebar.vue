<template>
  <div class="sidebar">
    <div class="sidebar-brand" @click="goHome">
      <div class="brand-logo">L</div>
      <transition name="fade">
        <span v-show="!collapsed" class="brand-name">轻舟进销存</span>
      </transition>
    </div>

    <el-scrollbar class="sidebar-scroll">
      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :collapse-transition="false"
        background-color="#0f2a2a"
        text-color="#cbd5e1"
        active-text-color="#ffffff"
        class="sidebar-menu"
        @select="onSelect"
      >
        <template v-for="item in visibleMenus" :key="item.id">
          <!-- 目录：有子菜单 -->
          <el-sub-menu v-if="item.children && item.children.length" :index="String(item.path || item.id)">
            <template #title>
              <el-icon v-if="item.icon">
                <component :is="iconOf(item.icon)" />
              </el-icon>
              <span>{{ item.name }}</span>
            </template>
            <el-menu-item
              v-for="child in visibleChildren(item)"
              :key="child.id"
              :index="child.path"
            >
              <el-icon v-if="child.icon">
                <component :is="iconOf(child.icon)" />
              </el-icon>
              <template #title>{{ child.name }}</template>
            </el-menu-item>
          </el-sub-menu>

          <!-- 菜单：无子菜单（如经营看板） -->
          <el-menu-item v-else :index="item.path">
            <el-icon v-if="item.icon">
              <component :is="iconOf(item.icon)" />
            </el-icon>
            <template #title>{{ item.name }}</template>
          </el-menu-item>
        </template>
      </el-menu>
    </el-scrollbar>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'

/**
 * 侧边栏：按后端返回的 menus 树（M 目录 / C 菜单）渲染 el-menu，支持折叠。
 * 叶子菜单若在当前用户的权限集合中不可访问（无 meta.perm 或 hasPerm 通过）则过滤。
 */
defineProps({
  /** 是否折叠 */
  collapsed: { type: Boolean, default: false }
})

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

/**
 * 侧边栏激活项：详情/表单页通过 meta.activeMenu 高亮所属列表菜单。
 * @returns {string} 当前激活的菜单 path
 */
const activeMenu = computed(() => route.meta.activeMenu || route.path)

/**
 * 过滤后的顶级可见菜单。
 * @returns {Array} 菜单树过滤结果
 */
const visibleMenus = computed(() => filterMenus(userStore.menus || []))

/**
 * 过滤不可访问/隐藏的菜单节点。
 * @param {Array} list 菜单树
 * @returns {Array} 过滤后的菜单树
 */
function filterMenus(list) {
  const out = []
  for (const m of list || []) {
    if (m.visible === 0 || m.status === 0) continue
    const children = filterMenus(m.children || [])
    if (m.type === 'M') {
      if (children.length === 0) continue
      out.push({ ...m, children })
    } else {
      if (m.perms && !userStore.hasPerm(m.perms)) continue
      out.push({ ...m, children })
    }
  }
  return out
}

/**
 * 目录下可见的子菜单。
 * @param {Object} item 目录菜单
 * @returns {Array} 子菜单
 */
function visibleChildren(item) {
  return item.children || []
}

/**
 * 按名称解析 Element Plus 图标组件；不存在时回退为 Menu 图标。
 * @param {string} name 图标名
 * @returns {Object} 图标组件
 */
function iconOf(name) {
  return ElementPlusIconsVue[name] || ElementPlusIconsVue.Menu
}

/**
 * 点击菜单项跳转。
 * @param {string} index 菜单 path
 */
function onSelect(index) {
  if (index && index !== route.path) {
    router.push(index)
  }
}

/**
 * 点击品牌回到落地页。
 */
function goHome() {
  router.push('/')
}
</script>

<style scoped>
.sidebar {
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--lr-sidebar-bg);
}

.sidebar-brand {
  height: var(--lr-navbar-height);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 18px;
  cursor: pointer;
  flex-shrink: 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  overflow: hidden;
  white-space: nowrap;
}

.brand-logo {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: var(--lr-sidebar-brand);
  color: #0f2a2a;
  font-weight: 800;
  font-size: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.brand-name {
  color: #ffffff;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 1px;
}

.sidebar-scroll {
  flex: 1;
  min-height: 0;
}

.sidebar-menu {
  border-right: none;
}

.sidebar-menu :deep(.el-menu-item:hover),
.sidebar-menu :deep(.el-sub-menu__title:hover) {
  background: var(--lr-sidebar-bg-hover);
}

.sidebar-menu :deep(.el-menu-item.is-active) {
  background: var(--lr-sidebar-active-bg);
  color: var(--lr-sidebar-active-text);
  border-right: 3px solid var(--lr-sidebar-brand);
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
