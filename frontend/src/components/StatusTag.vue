<template>
  <el-tag :type="tag.type" size="small" effect="light" class="status-tag" disable-transitions>
    {{ label }}
  </el-tag>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 单据状态标签：0 草稿 / 1 已生效 / 2 已作废。
 * 支持按业务类型别名映射生效态文案（设计 §5.1）：
 * - `purchase` 采购入库：1 → 已入库
 * - `sale` 销售出库：1 → 已出库
 * - `return` 退货单：1 → 已退货
 * - `stock` 调整/盘点/调拨：1 → 已审核
 * 也可通过 `labels` 传入 `{ 1: '自定义文案' }` 覆盖。
 */
const props = defineProps({
  /** 状态码：0 草稿 / 1 已生效 / 2 已作废 */
  status: { type: [Number, String], default: 0 },
  /** 业务别名：purchase / sale / return / stock */
  biz: { type: String, default: '' },
  /** 生效态自定义文案映射，如 { 1: '已入库' } */
  labels: { type: Object, default: () => ({}) }
})

/** 各业务类型的生效态文案 */
const BIZ_LABELS = {
  purchase: '已入库',
  sale: '已出库',
  return: '已退货',
  stock: '已审核'
}

/** 数字状态码 */
const code = computed(() => Number(props.status))

/** 展示文案 */
const label = computed(() => {
  if (props.labels && props.labels[code.value]) return props.labels[code.value]
  if (code.value === 0) return '草稿'
  if (code.value === 2) return '已作废'
  if (code.value === 1) return BIZ_LABELS[props.biz] || '已生效'
  return String(props.status ?? '')
})

/** el-tag 配色：草稿 info、已生效 success、已作废 danger */
const tag = computed(() => {
  if (code.value === 0) return { type: 'info' }
  if (code.value === 1) return { type: 'success' }
  if (code.value === 2) return { type: 'danger' }
  return { type: 'info' }
})
</script>

<style scoped>
.status-tag {
  min-width: 56px;
  justify-content: center;
}
</style>
