<template>
  <div class="form-section">
    <div v-if="title" class="form-section-title">{{ title }}</div>
    <div class="form-section-body">
      <slot />
    </div>
  </div>
</template>

<script setup>
/**
 * 表单分区容器：带小标题的区块，用于单据表单页/详情页的分组展示。
 */
defineProps({
  /** 区块标题 */
  title: { type: String, default: '' }
})
</script>

<style scoped>
.form-section {
  margin-bottom: 18px;
}

.form-section-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--lr-text);
  padding-left: 8px;
  border-left: 3px solid var(--lr-primary);
  line-height: 1.2;
  margin-bottom: 12px;
}

.form-section-body {
  padding: 0 4px;
}
</style>
