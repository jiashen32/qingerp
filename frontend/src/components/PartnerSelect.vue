<template>
  <el-select
    :model-value="modelValue"
    :placeholder="placeholder"
    :clearable="clearable"
    :disabled="disabled"
    filterable
    remote
    :remote-method="remoteSearch"
    :loading="loading"
    style="width: 100%"
    @update:model-value="onChange"
    @clear="onClear"
  >
    <el-option
      v-for="item in options"
      :key="item.id"
      :value="item.id"
      :label="item.name"
    >
      <span class="opt-name">{{ item.name }}</span>
      <span class="opt-code">{{ item.code }}</span>
    </el-option>
  </el-select>
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import { customerOptions, supplierOptions } from '@/api/basic'

/**
 * 往来单位远程搜索选择器（客户 / 供应商）。
 * 调用 `/basic/customers/options?keyword=` 或 `/basic/suppliers/options?keyword=`，仅返回启用状态。
 */
const props = defineProps({
  /** 选中的往来单位 ID */
  modelValue: { type: [Number, String], default: null },
  /** 类型：customer 客户 | supplier 供应商 */
  type: { type: String, default: 'customer', validator: (v) => ['customer', 'supplier'].includes(v) },
  /** 占位文案 */
  placeholder: { type: String, default: '搜索名称/编码' },
  /** 是否可清空 */
  clearable: { type: Boolean, default: true },
  /** 是否禁用 */
  disabled: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'change'])

/** 选项列表与加载状态 */
const options = ref([])
const loading = ref(false)

/**
 * 远程搜索往来单位。
 * @param {string} [keyword] 关键字
 */
async function remoteSearch(keyword) {
  loading.value = true
  try {
    const fetcher = props.type === 'supplier' ? supplierOptions : customerOptions
    const data = await fetcher(keyword || undefined)
    options.value = data || []
  } catch (e) {
    options.value = []
  } finally {
    loading.value = false
  }
}

/**
 * 选中变化：同步 v-model 并回传完整选项。
 * @param {number|string|null} val 选中的ID
 */
function onChange(val) {
  emit('update:modelValue', val)
  emit('change', options.value.find((o) => o.id === val) || null)
}

/** 清空选择 */
function onClear() {
  emit('update:modelValue', null)
  emit('change', null)
}

// 外部传入 modelValue 时补齐回显选项
watch(
  () => props.modelValue,
  async (val) => {
    if (val === null || val === undefined || val === '') return
    if (options.value.some((o) => o.id === val)) return
    await remoteSearch('')
  }
)

// 切换类型时重新加载并清空选项
watch(
  () => props.type,
  () => {
    options.value = []
    remoteSearch('')
  }
)

onMounted(() => {
  remoteSearch('')
})

defineExpose({ remoteSearch, options })
</script>

<style scoped>
.opt-code {
  color: var(--lr-text-muted);
  font-size: 12px;
  float: right;
}
</style>
