<template>
  <div class="navbar">
    <div class="navbar-left">
      <el-button text class="collapse-btn" :title="appStore.sidebarCollapsed ? '展开菜单' : '收起菜单'" @click="appStore.toggleSidebar()">
        <el-icon :size="18">
          <Expand v-if="appStore.sidebarCollapsed" />
          <Fold v-else />
        </el-icon>
      </el-button>
      <el-breadcrumb separator="/" class="breadcrumb">
        <el-breadcrumb-item v-for="(item, idx) in breadcrumbs" :key="idx">
          {{ item }}
        </el-breadcrumb-item>
      </el-breadcrumb>
    </div>

    <div class="navbar-right">
      <el-dropdown trigger="click" @command="onCommand">
        <span class="user-dropdown">
          <el-avatar :size="28" class="user-avatar">{{ avatarText }}</el-avatar>
          <span class="user-name">{{ userStore.displayName || '未登录' }}</span>
          <el-icon><ArrowDown /></el-icon>
        </span>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="profile">个人中心</el-dropdown-item>
            <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox, ElMessage } from 'element-plus'
import { Fold, Expand, ArrowDown } from '@element-plus/icons-vue'
import { useAppStore } from '@/stores/app'
import { useUserStore } from '@/stores/user'

/**
 * 顶部导航栏：折叠按钮、面包屑、用户下拉（个人中心 / 退出登录）。
 */
const route = useRoute()
const router = useRouter()
const appStore = useAppStore()
const userStore = useUserStore()

/** 头像文字：取显示名首字 */
const avatarText = computed(() => {
  const name = userStore.displayName || 'U'
  return name.slice(0, 1).toUpperCase()
})

/** 面包屑：首页 + 顶栏目录标题（若有）+ 当前页标题（来自 route.meta） */
const breadcrumbs = computed(() => {
  const items = ['首页']
  const matched = route.matched || []
  for (const r of matched) {
    const title = r.meta && r.meta.title
    if (title && !items.includes(title) && title !== '首页') items.push(title)
  }
  if (route.meta && route.meta.title && !items.includes(route.meta.title)) {
    items.push(route.meta.title)
  }
  return items
})

/**
 * 处理用户下拉命令。
 * @param {string} cmd 'profile' | 'logout'
 */
async function onCommand(cmd) {
  if (cmd === 'profile') {
    router.push('/profile')
    return
  }
  if (cmd === 'logout') {
    try {
      await ElMessageBox.confirm('确定要退出登录吗？', '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      })
    } catch (e) {
      return
    }
    await userStore.logout()
    ElMessage.success('已退出登录')
    router.replace('/login')
  }
}
</script>

<style scoped>
.navbar {
  height: var(--lr-navbar-height);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px 0 8px;
}

.navbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.collapse-btn {
  padding: 6px;
}

.breadcrumb {
  font-size: 14px;
}

.navbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-dropdown {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--lr-text);
  outline: none;
}

.user-avatar {
  background: var(--lr-primary);
  color: #ffffff;
  font-weight: 600;
}

.user-name {
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
