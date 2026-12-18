<template>
  <div class="page-container">
    <PageCard :title="isEdit ? '编辑库存调整单' : '新建库存调整单'">
      <template #extra>
        <el-button @click="goBack">返回列表</el-button>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" v-loading="loading">
        <FormSection title="单据信息">
          <el-row :gutter="16">
            <el-col :xs="24" :md="8">
              <el-form-item label="仓库" prop="warehouseId">
                <WarehouseSelect v-model="form.warehouseId" placeholder="请选择仓库" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="调整类型" prop="adjustType">
                <el-select v-model="form.adjustType" placeholder="请选择调整类型" style="width: 100%">
                  <el-option v-for="t in ADJUST_TYPES" :key="t.value" :label="t.label" :value="t.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="调整原因" prop="reason">
                <el-input v-model.trim="form.reason" maxlength="255" placeholder="如 盘点差异/破损/赠品" />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="备注" prop="remark">
                <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" placeholder="备注" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-alert
            type="info"
            :closable="false"
            show-icon
            title="数量填写规则：正数表示增加库存，负数表示减少库存；成本单价用于入库金额核算，可留空按加权平均成本计算。"
          />
        </FormSection>

        <FormSection title="调整明细">
          <OrderItemTable v-model="form.items" mode="adjust" :warehouse-id="form.warehouseId" />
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
import PageCard from '@/components/PageCard.vue'
import FormSection from '@/components/FormSection.vue'
import OrderItemTable from '@/components/OrderItemTable.vue'
import WarehouseSelect from '@/components/WarehouseSelect.vue'
import { getAdjust, createAdjust, updateAdjust } from '@/api/inventory'

/**
 * 库存调整单表单页：新建或编辑草稿（审核在详情/列表页操作）。
 */
const route = useRoute()
const router = useRouter()

/** 调整类型枚举 */
const ADJUST_TYPES = [
  { value: 1, label: '盘盈' },
  { value: 2, label: '盘亏' },
  { value: 3, label: '报损' },
  { value: 4, label: '报溢' },
  { value: 5, label: '其他' }
]

/** 编辑模式：路由带 id */
const isEdit = computed(() => !!route.params.id)
const loading = ref(false)
const saving = ref(false)
const formRef = ref(null)

/** 表单数据 */
const form = reactive({
  warehouseId: null,
  adjustType: 1,
  reason: '',
  remark: '',
  items: [{ productId: null, qty: null, price: null, remark: '' }]
})

/** 校验规则 */
const rules = {
  warehouseId: [{ required: true, message: '请选择仓库', trigger: 'change' }],
  adjustType: [{ required: true, message: '请选择调整类型', trigger: 'change' }]
}

/** 加载待编辑的调整单 */
async function loadDetail() {
  loading.value = true
  try {
    const data = await getAdjust(route.params.id)
    if (data.status !== 0) {
      ElMessage.warning('仅草稿状态的调整单可以编辑')
      router.replace(`/inventory/adjust/${data.id}`)
      return
    }
    form.warehouseId = data.warehouseId
    form.adjustType = data.adjustType
    form.reason = data.reason || ''
    form.remark = data.remark || ''
    form.items = (data.items || []).map((it) => ({
      productId: it.productId,
      qty: Number(it.qty),
      price: it.price === null || it.price === undefined ? null : Number(it.price),
      remark: ''
    }))
    if (form.items.length === 0) form.items = [{ productId: null, qty: null, price: null, remark: '' }]
  } finally {
    loading.value = false
  }
}

/**
 * 过滤并校验明细（忽略数量为空的空行；非零数量行必须选择商品，商品不能重复）。
 * @returns {{ error: string, items: Array }}
 */
function buildItems() {
  const rows = (form.items || []).filter((it) => it.qty !== null && it.qty !== undefined && it.qty !== '' && Number(it.qty) !== 0)
  if (rows.length === 0) return { error: '至少需要一行非零数量的调整明细', items: [] }
  const seen = new Set()
  for (let i = 0; i < rows.length; i++) {
    const it = rows[i]
    if (!it.productId) return { error: `第 ${i + 1} 行请选择商品`, items: [] }
    if (seen.has(it.productId)) return { error: '同一商品不能重复出现在多行明细中', items: [] }
    seen.add(it.productId)
    if (it.price !== null && it.price !== undefined && it.price !== '' && Number(it.price) < 0) {
      return { error: `第 ${i + 1} 行成本单价不能为负数`, items: [] }
    }
  }
  const items = rows.map((it) => ({
    productId: it.productId,
    qty: Number(it.qty),
    price: it.price === null || it.price === undefined || it.price === '' ? null : Number(it.price)
  }))
  return { error: '', items }
}

/** 保存草稿 */
async function handleSave() {
  if (!formRef.value || saving.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  const { error, items } = buildItems()
  if (error) {
    ElMessage.warning(error)
    return
  }
  saving.value = true
  try {
    const payload = {
      warehouseId: form.warehouseId,
      adjustType: form.adjustType,
      reason: form.reason || null,
      remark: form.remark || null,
      items
    }
    let id
    if (isEdit.value) {
      await updateAdjust(route.params.id, payload)
      id = route.params.id
    } else {
      id = await createAdjust(payload)
    }
    ElMessage.success('保存成功')
    router.replace(`/inventory/adjust/${id}`)
  } catch (e) {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

/** 返回列表 */
function goBack() {
  router.push('/inventory/adjust')
}

onMounted(() => {
  if (isEdit.value) loadDetail()
})
</script>

<style scoped>
.form-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 8px;
  border-top: 1px solid var(--lr-border);
}
</style>
