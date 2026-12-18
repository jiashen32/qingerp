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
      :label="labelOf(item)"
    >
      <span class="opt-name">{{ item.name }}</span>
      <span v-if="item.spec" class="opt-extra">{{ item.spec }}</span>
      <span class="opt-code">{{ item.skuNo }}</span>
    </el-option>
  </el-select>
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import { productOptions } from '@/api/basic'

/**
 * 商品远程搜索选择器：调用 `/basic/products/options?keyword=`，仅返回启用商品（上限 50 条）。
 * 绑定值为商品 ID；选中后 `change` 事件回传完整商品选项（含参考进/售价、单位等）。
 */
const props = defineProps({
  /** 选中的商品 ID */
  modelValue: { type: [Number, String], default: null },
  /** 占位文案 */
  placeholder: { type: String, default: '搜索商品名称/编码/条码' },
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
 * 选项展示文案：名称 + 规格。
 * @param {Object} item 商品选项
 * @returns {string} 展示文本
 */
function labelOf(item) {
  return item.spec ? `${item.name}（${item.spec}）` : item.name
}

/**
 * 远程搜索商品。
 * @param {string} [keyword] 关键字
 */
async function remoteSearch(keyword) {
  loading.value = true
  try {
    const data = await productOptions(keyword || undefined)
    options.value = data || []
  } catch (e) {
    options.value = []
  } finally {
    loading.value = false
  }
}

/**
 * 选中变化：同步 v-model 并回传完整选项对象。
 * @param {number|string|null} val 选中的商品ID
 */
function onChange(val) {
  emit('update:modelValue', val)
  const found = options.value.find((o) => o.id === val) || null
  emit('change', found)
}

/** 清空选择 */
function onClear() {
  emit('update:modelValue', null)
  emit('change', null)
}

// 外部回显：若已传入 modelValue 但当前 options 中没有，则按 id 拉取一次详情选项补齐展示
watch(
  () => props.modelValue,
  async (val) => {
    if (val === null || val === undefined || val === '') return
    if (options.value.some((o) => o.id === val)) return
    try {
      const data = await productOptions(undefined)
      options.value = data || []
    } catch (e) {
      // 忽略回显失败
    }
  }
)

onMounted(() => {
  remoteSearch('')
})

defineExpose({ remoteSearch, options })
</script>

<style scoped>
.opt-extra {
  color: var(--lr-text-secondary);
  font-size: 12px;
  margin-left: 6px;
}

.opt-code {
  color: var(--lr-text-muted);
  font-size: 12px;
  float: right;
}
</style>
