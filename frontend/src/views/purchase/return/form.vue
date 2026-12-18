<template>
  <div class="page-container">
    <PageCard :title="isEdit ? '编辑采购退货单' : '新建采购退货单'">
      <template #extra>
        <el-button @click="goBack">返回列表</el-button>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" v-loading="loading">
        <FormSection title="源采购单">
          <el-row :gutter="16">
            <el-col :xs="24" :md="8">
              <el-form-item label="原采购单" prop="sourceOrderId">
                <el-select
                  v-model="form.sourceOrderId"
                  filterable
                  remote
                  :remote-method="searchOrders"
                  :loading="orderLoading"
                  :disabled="isEdit"
                  placeholder="输入单号/供应商搜索已生效采购单"
                  style="width: 100%"
                  @change="onSourceChange"
                >
                  <el-option
                    v-for="o in orderOptions"
                    :key="o.id"
                    :label="`${o.orderNo}（${o.supplierName}）`"
                    :value="o.id"
                  />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-if="sourceInfo" :xs="24" :md="16">
              <el-form-item label="原单信息">
                <span class="source-info">
                  供应商：<strong>{{ sourceInfo.supplierName }}</strong>
                  仓库：<strong>{{ sourceInfo.warehouseName }}</strong>
                  日期：{{ sourceInfo.orderDate }}
                  金额：{{ fmtMoney(sourceInfo.totalAmount) }}
                </span>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="退货日期" prop="returnDate">
                <el-date-picker
                  v-model="form.returnDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  :disabled-date="disabledFuture"
                  placeholder="选择日期"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="24">
              <el-form-item label="备注" prop="remark">
                <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" placeholder="备注" />
              </el-form-item>
            </el-col>
          </el-row>
        </FormSection>

        <FormSection title="退货明细">
          <el-alert
            v-if="!form.sourceOrderId"
            type="info"
            :closable="false"
            show-icon
            title="请先选择原采购入库单，系统将自动带出可退明细"
            style="margin-bottom: 12px"
          />
          <el-table :data="form.items" border size="small" empty-text="暂无明细">
            <el-table-column type="index" label="#" width="50" align="center" />
            <el-table-column prop="skuNo" label="商品编码" width="110" />
            <el-table-column prop="productName" label="商品名称" min-width="150" show-overflow-tooltip />
            <el-table-column prop="spec" label="规格" width="100" />
            <el-table-column prop="unit" label="单位" width="60" />
            <el-table-column label="原数量" width="100" align="right">
              <template #default="{ row }"><span class="num">{{ fmtQty(row.origQty) }}</span></template>
            </el-table-column>
            <el-table-column label="已退数量" width="100" align="right">
              <template #default="{ row }"><span class="num">{{ fmtQty(row.returnedQty) }}</span></template>
            </el-table-column>
            <el-table-column label="可退数量" width="100" align="right">
              <template #default="{ row }"><span class="num">{{ fmtQty(row.returnableQty) }}</span></template>
            </el-table-column>
            <el-table-column label="退货数量" width="150" align="right">
              <template #default="{ row }">
                <el-input-number
                  v-model="row.qty"
                  class="return-qty-input"
                  :min="0"
                  :max="Number(row.returnableQty ?? 0)"
                  :precision="3"
                  :step="1"
                  controls-position="right"
                  :disabled="Number(row.returnableQty ?? 0) <= 0"
                  style="width: 100%"
                />
              </template>
            </el-table-column>
            <el-table-column label="退货单价" width="150" align="right">
              <template #default="{ row }">
                <el-input-number
                  v-model="row.price"
                  class="return-price-input"
                  :min="0"
                  :precision="4"
                  :step="0.1"
                  :controls="false"
                  style="width: 100%"
                />
              </template>
            </el-table-column>
            <el-table-column label="金额" width="110" align="right">
              <template #default="{ row }"><span class="row-amount num">{{ fmtMoney(itemAmount(row)) }}</span></template>
            </el-table-column>
          </el-table>
          <div class="return-total">
            合计数量：<strong class="num">{{ fmtQty(totalQty) }}</strong>
            <span class="gap" />
            合计金额：<strong class="num">{{ fmtMoney(totalAmount) }}</strong>
          </div>
        </FormSection>

        <div class="form-footer">
          <el-button @click="goBack">取消</el-button>
          <el-button type="primary" class="save-btn" :loading="saving" @click="handleSave">保存草稿</el-button>
        </div>
      </el-form>
    </PageCard>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import PageCard from '@/components/PageCard.vue'
import FormSection from '@/components/FormSection.vue'
import { fmtMoney, fmtQty } from '@/utils/format'
import {
  pagePurOrders,
  getPurOrder,
  getPurReturnable,
  getPurReturn,
  createPurReturn,
  updatePurReturn
} from '@/api/purchase'

/**
 * 采购退货单表单页：选择已生效的源采购单 → 拉取可退明细 → 填写退货数量与单价 → 保存草稿。
 */
const route = useRoute()
const router = useRouter()

const isEdit = computed(() => !!route.params.id)
const loading = ref(false)
const saving = ref(false)
const formRef = ref(null)

/** 源采购单远程搜索 */
const orderOptions = ref([])
const orderLoading = ref(false)
const sourceInfo = ref(null)

/** 表单数据 */
const form = reactive({
  sourceOrderId: null,
  returnDate: dayjs().format('YYYY-MM-DD'),
  remark: '',
  items: []
})

/** 校验规则 */
const rules = {
  sourceOrderId: [{ required: true, message: '请选择原采购单', trigger: 'change' }],
  returnDate: [{ required: true, message: '请选择退货日期', trigger: 'change' }]
}

/** 禁止选择未来日期 */
function disabledFuture(date) {
  return dayjs(date).isAfter(dayjs(), 'day')
}

/** 远程搜索已生效的采购入库单（status=1） */
async function searchOrders(keyword) {
  orderLoading.value = true
  try {
    const data = await pagePurOrders({ status: 1, keyword: keyword || undefined, pageNum: 1, pageSize: 20 })
    orderOptions.value = data.list || []
  } catch (e) {
    orderOptions.value = []
  } finally {
    orderLoading.value = false
  }
}

/**
 * 单行金额 = 数量 × 单价（保留 2 位）。
 * @param {Object} row 明细行
 * @returns {number|null} 金额
 */
function itemAmount(row) {
  const q = Number(row.qty)
  const p = Number(row.price)
  if (!Number.isFinite(q) || !Number.isFinite(p)) return null
  return Math.round(q * p * 100) / 100
}

/** 合计数量 */
const totalQty = computed(() => {
  let sum = 0
  for (const r of form.items) {
    const n = Number(r.qty)
    if (Number.isFinite(n)) sum += n
  }
  return Math.round(sum * 1000) / 1000
})

/** 合计金额 */
const totalAmount = computed(() => {
  let sum = 0
  for (const r of form.items) {
    const a = itemAmount(r)
    if (a !== null) sum += a
  }
  return Math.round(sum * 100) / 100
})

/**
 * 选择源采购单：拉取可退明细并初始化退货行。
 * @param {number} orderId 原采购单ID
 */
async function onSourceChange(orderId) {
  if (!orderId) return
  loading.value = true
  try {
    const [order, returnable] = await Promise.all([getPurOrder(orderId), getPurReturnable(orderId)])
    sourceInfo.value = order
    form.items = (returnable || []).map((it) => ({
      sourceItemId: it.sourceItemId,
      productId: it.productId,
      skuNo: it.skuNo,
      productName: it.productName,
      spec: it.spec,
      unit: it.unit,
      origQty: Number(it.origQty ?? 0),
      returnedQty: Number(it.returnedQty ?? 0),
      returnableQty: Number(it.returnableQty ?? 0),
      qty: null,
      price: Number(it.price ?? 0)
    }))
  } catch (e) {
    form.items = []
  } finally {
    loading.value = false
  }
}

/** 编辑模式加载退货单详情 */
async function loadDetail() {
  loading.value = true
  try {
    const data = await getPurReturn(route.params.id)
    if (data.status !== 0) {
      ElMessage.warning('仅草稿状态的退货单可以编辑')
      router.replace(`/purchase/return/${data.id}`)
      return
    }
    form.sourceOrderId = data.sourceOrderId
    form.returnDate = data.returnDate
    form.remark = data.remark || ''
    sourceInfo.value = {
      supplierName: data.supplierName,
      warehouseName: data.warehouseName,
      orderDate: '',
      totalAmount: null
    }
    const returnable = await getPurReturnable(data.sourceOrderId)
    const retMap = new Map((returnable || []).map((r) => [r.sourceItemId, r]))
    try {
      sourceInfo.value = await getPurOrder(data.sourceOrderId)
      if (!orderOptions.value.some((o) => o.id === data.sourceOrderId)) {
        orderOptions.value = [sourceInfo.value, ...orderOptions.value]
      }
    } catch (e) {
      // 源单信息回显失败忽略
    }
    form.items = (data.items || []).map((it) => {
      const r = retMap.get(it.sourceItemId) || {}
      return {
        sourceItemId: it.sourceItemId,
        productId: it.productId,
        skuNo: it.skuNo,
        productName: it.productName,
        spec: it.spec,
        unit: it.unit,
        origQty: Number(r.origQty ?? 0),
        returnedQty: Number(r.returnedQty ?? 0),
        returnableQty: Number(r.returnableQty ?? 0) + Number(it.qty ?? 0),
        qty: Number(it.qty ?? 0),
        price: Number(it.price ?? 0)
      }
    })
  } finally {
    loading.value = false
  }
}

/** 保存草稿 */
async function handleSave() {
  if (!formRef.value || saving.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  const selected = form.items.filter((it) => Number(it.qty) > 0)
  if (selected.length === 0) {
    ElMessage.warning('请至少填写一行退货数量')
    return
  }
  for (const it of selected) {
    if (Number(it.qty) > Number(it.returnableQty) + 1e-9) {
      ElMessage.warning(`商品「${it.productName}」退货数量超过可退数量`)
      return
    }
    if (it.price === null || it.price === undefined || Number(it.price) < 0) {
      ElMessage.warning(`商品「${it.productName}」退货单价不能为负数`)
      return
    }
  }
  saving.value = true
  try {
    const payload = {
      sourceOrderId: form.sourceOrderId,
      returnDate: form.returnDate,
      remark: form.remark || null,
      items: selected.map((it) => ({
        sourceItemId: it.sourceItemId,
        productId: it.productId,
        qty: Number(it.qty),
        price: Number(it.price)
      }))
    }
    let id
    if (isEdit.value) {
      await updatePurReturn(route.params.id, payload)
      id = route.params.id
      ElMessage.success('保存成功')
    } else {
      id = await createPurReturn(payload)
      ElMessage.success('保存成功')
    }
    router.replace(`/purchase/return/${id}`)
  } catch (e) {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

/** 返回列表 */
function goBack() {
  router.push('/purchase/return')
}

onMounted(() => {
  searchOrders('')
  if (isEdit.value) loadDetail()
})
</script>

<style scoped>
.source-info {
  color: var(--lr-text);
}

.return-total {
  text-align: right;
  margin-top: 10px;
  color: var(--lr-text);
}

.return-total strong {
  color: var(--lr-primary);
  font-size: 15px;
}

.return-total .gap {
  display: inline-block;
  width: 24px;
}

.form-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 8px;
  border-top: 1px solid var(--lr-border);
}
</style>
