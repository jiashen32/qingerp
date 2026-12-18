<template>
  <div class="order-item-table">
    <el-table :data="rows" border size="small" class="item-table" row-class-name="item-row">
      <el-table-column type="index" label="#" width="48" align="center" />
      <el-table-column label="商品" min-width="240">
        <template #default="{ row }">
          <div class="item-row-cell">
            <ProductSelect
              v-model="row.productId"
              :disabled="readonly"
              @change="(opt) => onProductChange(row, opt)"
            />
          </div>
        </template>
      </el-table-column>

      <el-table-column v-if="showPrice" label="单价" width="150" align="right">
        <template #default="{ row }">
          <el-input-number
            v-model="row.price"
            class="price-input"
            :min="mode === 'adjust' ? undefined : 0"
            :precision="pricePrecision"
            :step="0.1"
            :controls="false"
            :disabled="readonly"
            style="width: 100%"
            @change="emitChange"
          />
        </template>
      </el-table-column>

      <el-table-column label="数量" width="150" align="right">
        <template #default="{ row }">
          <el-input-number
            v-model="row.qty"
            class="qty-input"
            :precision="3"
            :step="1"
            :min="adjustMode ? undefined : 0"
            controls-position="right"
            :disabled="readonly"
            style="width: 100%"
            @change="emitChange"
          />
        </template>
      </el-table-column>

      <el-table-column v-if="showPrice" label="金额" width="130" align="right">
        <template #default="{ row }">
          <span class="row-amount num">{{ fmtMoney(rowAmount(row)) }}</span>
        </template>
      </el-table-column>

      <el-table-column v-if="showRemark" label="备注" min-width="140">
        <template #default="{ row }">
          <el-input v-model="row.remark" maxlength="255" :disabled="readonly" placeholder="备注" @change="emitChange" />
        </template>
      </el-table-column>

      <el-table-column v-if="!readonly" label="操作" width="80" align="center" fixed="right">
        <template #default="{ $index }">
          <el-button link type="danger" size="small" class="remove-row-btn" @click="removeRow($index)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="item-footer">
      <div class="footer-left">
        <el-button v-if="!readonly" class="add-row-btn" type="primary" plain size="small" :icon="Plus" @click="addRow">添加一行</el-button>
      </div>
      <div class="footer-right">
        <span class="footer-stat">合计数量：<strong class="total-qty num">{{ fmtQty(totalQty) }}</strong></span>
        <span v-if="showPrice" class="footer-stat">合计金额：<strong class="total-amount num">{{ fmtMoney(totalAmount) }}</strong></span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import ProductSelect from './ProductSelect.vue'
import { fmtMoney, fmtQty } from '@/utils/format'

/**
 * 单据明细行编辑公共组件。
 * - props.modelValue：行数组 `[{ productId, qty, price, remark }]`
 * - mode：purchase 采购 | sale 销售 | adjust 调整（数量可为负数）| transfer 调拨（无价格）
 * - 行金额 = qty × price（四舍五入 2 位），底部实时汇总数量合计与金额合计
 * - 至少保留一行；删除最后一行时重置为空行而不是删除数组
 */
const props = defineProps({
  /** 明细行数组 */
  modelValue: { type: Array, default: () => [] },
  /** 业务模式 */
  mode: { type: String, default: 'purchase', validator: (v) => ['purchase', 'sale', 'adjust', 'transfer'].includes(v) },
  /** 选中仓库 ID（透传商品选择器，预留库存提示） */
  warehouseId: { type: [Number, String], default: null },
  /** 是否只读（详情页展示） */
  readonly: { type: Boolean, default: false },
  /** 单价小数位数 */
  pricePrecision: { type: Number, default: 4 },
  /** 是否显示备注列 */
  showRemark: { type: Boolean, default: true }
})

const emit = defineEmits(['update:modelValue', 'change'])

/** 调拨模式不涉及单价与金额 */
const showPrice = computed(() => props.mode !== 'transfer')

/** 调整模式数量可为负数 */
const adjustMode = computed(() => props.mode === 'adjust')

/** 组件内部行数据（始终至少有一行） */
const rows = computed(() => {
  const list = Array.isArray(props.modelValue) && props.modelValue.length > 0 ? props.modelValue : []
  return list.length > 0 ? list : [emptyRow()]
})

/**
 * 生成一行空明细。
 * @returns {Object} 空行
 */
function emptyRow() {
  return { productId: null, qty: null, price: showPrice.value ? null : undefined, remark: '' }
}

/**
 * 计算单行金额（qty × price，保留 2 位）。
 * @param {Object} row 明细行
 * @returns {number|null} 行金额
 */
function rowAmount(row) {
  if (row.qty === null || row.qty === undefined || row.qty === '') return null
  if (row.price === null || row.price === undefined || row.price === '') return null
  const q = Number(row.qty)
  const p = Number(row.price)
  if (!Number.isFinite(q) || !Number.isFinite(p)) return null
  return Math.round(q * p * 100) / 100
}

/** 数量合计 */
const totalQty = computed(() => {
  let sum = 0
  for (const r of rows.value) {
    const n = Number(r.qty)
    if (Number.isFinite(n)) sum += n
  }
  return Math.round(sum * 1000) / 1000
})

/** 金额合计 */
const totalAmount = computed(() => {
  let sum = 0
  for (const r of rows.value) {
    const a = rowAmount(r)
    if (a !== null) sum += a
  }
  return Math.round(sum * 100) / 100
})

/** 把当前行数组同步给父组件并触发 change 事件 */
function emitChange() {
  emit('update:modelValue', rows.value)
  emit('change', { totalQty: totalQty.value, totalAmount: totalAmount.value })
}

/**
 * 选中商品后回调：采购/销售模式可按参考价自动填充单价（仅当原单价为空时）。
 * @param {Object} row 明细行
 * @param {Object|null} opt 商品选项
 */
function onProductChange(row, opt) {
  if (opt && showPrice.value && (row.price === null || row.price === undefined || row.price === '')) {
    const refPrice = props.mode === 'sale' ? opt.salePrice : opt.purchasePrice
    if (refPrice !== null && refPrice !== undefined) {
      row.price = Number(refPrice)
    }
  }
  emitChange()
}

/** 添加一行 */
function addRow() {
  const next = [...rows.value, emptyRow()]
  emit('update:modelValue', next)
  emit('change', { totalQty: totalQty.value, totalAmount: totalAmount.value })
}

/**
 * 删除指定行；若仅剩一行则重置为空行（保底一行）。
 * @param {number} index 行下标
 */
function removeRow(index) {
  let next = rows.value.filter((_, i) => i !== index)
  if (next.length === 0) next = [emptyRow()]
  emit('update:modelValue', next)
  emit('change', { totalQty: totalQty.value, totalAmount: totalAmount.value })
}

defineExpose({ rowAmount, totalQty, totalAmount })
</script>

<style scoped>
.item-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
  gap: 12px;
  flex-wrap: wrap;
}

.footer-right {
  display: flex;
  gap: 20px;
  color: var(--lr-text);
}

.footer-stat strong {
  color: var(--lr-primary);
  font-size: 15px;
}
</style>
