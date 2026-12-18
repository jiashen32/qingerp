<template>
  <el-select
    :model-value="modelValue"
    :placeholder="placeholder"
    :clearable="clearable"
    :disabled="disabled"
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
      <span>{{ item.name }}</span>
      <el-tag v-if="item.isDefault === 1" size="small" type="success" style="margin-left: 8px">默认</el-tag>
      <span class="opt-code">{{ item.code }}</span>
    </el-option>
  </el-select>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { warehouseOptions } from '@/api/basic'

/**
 * 仓库下拉选择器：调用 `/basic/warehouses/options`（启用仓库，默认仓库排在最前）。
 * 绑定值为仓库 ID；未传 modelValue 时不会自动选中，由业务表单决定默认值。
 */
const props = defineProps({
  /** 选中的仓库 ID */
  modelValue: { type: [Number, String], default: null },
  /** 占位文案 */
  placeholder: { type: String, default: '请选择仓库' },
  /** 是否可清空 */
  clearable: { type: Boolean, default: true },
  /** 是否禁用 */
  disabled: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'change'])

/** 仓库选项 */
const options = ref([])

/**
 * 加载仓库选项。
 */
async function load() {
  try {
    const data = await warehouseOptions()
    options.value = data || []
  } catch (e) {
    options.value = []
  }
}

/**
 * 选中变化。
 * @param {number|string|null} val 选中的仓库ID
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

/**
 * 获取默认仓库 ID（isDefault === 1 的选项，否则第一个）。
 * @returns {number|null} 默认仓库ID
 */
function defaultWarehouseId() {
  const def = options.value.find((o) => o.isDefault === 1) || options.value[0]
  return def ? def.id : null
}

onMounted(load)

defineExpose({ load, options, defaultWarehouseId })
</script>

<style scoped>
.opt-code {
  color: var(--lr-text-muted);
  font-size: 12px;
  float: right;
}
</style>
