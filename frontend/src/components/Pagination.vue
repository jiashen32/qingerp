<template>
  <div class="pagination-wrap">
    <el-pagination
      :current-page="pageNum"
      :page-size="pageSize"
      :page-sizes="pageSizes"
      :total="total"
      :layout="layout"
      :background="true"
      :hide-on-single-page="false"
      @current-change="onCurrentChange"
      @size-change="onSizeChange"
    />
  </div>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 统一分页组件：对接后端 PageResult `{list,total,pageNum,pageSize}`。
 * 用法：`<Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />`
 */
const props = defineProps({
  /** 当前页码 */
  pageNum: { type: Number, default: 1 },
  /** 每页条数 */
  pageSize: { type: Number, default: 10 },
  /** 总条数 */
  total: { type: Number, default: 0 },
  /** 可选每页条数 */
  pageSizes: { type: Array, default: () => [10, 20, 50, 100] },
  /** 布局 */
  layout: { type: String, default: 'total, sizes, prev, pager, next, jumper' }
})

const emit = defineEmits(['update:pageNum', 'update:pageSize', 'change'])

/** 当前页码的只读引用 */
const current = computed(() => props.pageNum)

/**
 * 页码变化：同步 pageNum 并触发 change。
 * @param {number} val 新页码
 */
function onCurrentChange(val) {
  emit('update:pageNum', val)
  emit('change', { pageNum: val, pageSize: props.pageSize })
}

/**
 * 每页条数变化：重置到第 1 页并触发 change。
 * @param {number} val 新每页条数
 */
function onSizeChange(val) {
  emit('update:pageSize', val)
  emit('update:pageNum', 1)
  emit('change', { pageNum: 1, pageSize: val })
}

defineExpose({ current })
</script>
