<template>
  <div class="page-card" :class="{ 'no-padding': noPadding }">
    <div v-if="title || $slots.extra || $slots.title" class="page-card-header">
      <div class="page-card-title">
        <slot name="title">{{ title }}</slot>
      </div>
      <div class="page-card-extra">
        <slot name="extra" />
      </div>
    </div>
    <div class="page-card-body">
      <slot />
    </div>
  </div>
</template>

<script setup>
/**
 * 页面卡片容器：统一的白色圆角卡片 + 可选标题栏与右侧操作区。
 * 用法：`<PageCard title="列表"><template #extra><el-button>新增</el-button></template>...</PageCard>`
 */
defineProps({
  /** 卡片标题 */
  title: { type: String, default: '' },
  /** 是否去掉内边距（表格/图表铺满时使用） */
  noPadding: { type: Boolean, default: false }
})
</script>

<style scoped>
.page-card {
  background: var(--lr-card-bg);
  border-radius: var(--lr-radius);
  box-shadow: var(--lr-shadow);
  overflow: hidden;
}

.page-card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  border-bottom: 1px solid var(--lr-border);
}

.page-card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--lr-text);
}

.page-card-body {
  padding: 16px;
}

.page-card.no-padding .page-card-body {
  padding: 0;
}
</style>
