<template>
  <div class="dashboard-placeholder">
    <PageCard title="经营看板">
      <div class="placeholder-body">
        <el-empty description="经营看板正在建设中（将在报表任务完成后上线完整指标卡、趋势图与 Top5）" />
        <p class="placeholder-tip">
          当前登录：{{ userStore.displayName || userStore.user?.username }}（角色：{{ userStore.roles.join('、') || '—' }}）
        </p>
      </div>
    </PageCard>
  </div>
</template>

<script setup>
import PageCard from '@/components/PageCard.vue'
import { useUserStore } from '@/stores/user'

/**
 * 经营看板占位页（任务 13 将替换为完整看板：指标卡、30 日趋势、Top5、最近单据）。
 */
const userStore = useUserStore()
</script>

<style scoped>
.placeholder-body {
  padding: 24px 0;
  text-align: center;
}

.placeholder-tip {
  color: var(--lr-text-secondary);
  font-size: 13px;
}
</style>
