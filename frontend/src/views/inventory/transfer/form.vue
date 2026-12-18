<template>
  <div class="page-container">
    <PageCard :title="isEdit ? '编辑库存调拨单' : '新建库存调拨单'">
      <template #extra>
        <el-button @click="goBack">返回列表</el-button>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" v-loading="loading">
        <FormSection title="单据信息">
          <el-row :gutter="16">
            <el-col :xs="24" :md="8">
              <el-form-item label="调出仓库" prop="fromWarehouseId">
                <WarehouseSelect v-model="form.fromWarehouseId" placeholder="请选择调出仓库" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="调入仓库" prop="toWarehouseId">
                <WarehouseSelect v-model="form.toWarehouseId" placeholder="请选择调入仓库" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="备注" prop="remark">
                <el-input v-model="form.remark" maxlength="255" placeholder="备注" />
              </el-form-item>
            </el-col>
          </el-row>
        </FormSection>

        <FormSection title="调拨明细">
          <OrderItemTable v-model="form.items" mode="transfer" :warehouse-id="form.fromWarehouseId" :show-remark="false" />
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
import { getTransfer, createTransfer, updateTransfer } from '@/api/inventory'

/**
 * 库存调拨单表单页：新建或编辑草稿（调出仓 → 调入仓，审核在详情/列表页操作）。
 */
const route = useRoute()
const router = useRouter()

/** 编辑模式：路由带 id */
const isEdit = computed(() => !!route.params.id)
const loading = ref(false)
const saving = ref(false)
const formRef = ref(null)

/** 表单数据 */
const form = reactive({
  fromWarehouseId: null,
  toWarehouseId: null,
  remark: '',
  items: [{ productId: null, qty: null }]
})

/** 调入仓库校验：不能与调出仓库相同 */
function validateToWarehouse(rule, value, callback) {
  if (value === null || value === undefined || value === '') {
    callback(new Error('请选择调入仓库'))
    return
  }
  if (form.fromWarehouseId !== null && Number(value) === Number(form.fromWarehouseId)) {
    callback(new Error('调入仓库不能与调出仓库相同'))
    return
  }
  callback()
}

/** 校验规则 */
const rules = {
  fromWarehouseId: [{ required: true, message: '请选择调出仓库', trigger: 'change' }],
  toWarehouseId: [{ required: true, validator: validateToWarehouse, trigger: 'change' }]
}

/** 加载待编辑的调拨单 */
async function loadDetail() {
  loading.value = true
  try {
    const data = await getTransfer(route.params.id)
    if (data.status !== 0) {
      ElMessage.warning('仅草稿状态的调拨单可以编辑')
      router.replace(`/inventory/transfer/${data.id}`)
      return
    }
    form.fromWarehouseId = data.fromWarehouseId
    form.toWarehouseId = data.toWarehouseId
    form.remark = data.remark || ''
    form.items = (data.items || []).map((it) => ({
      productId: it.productId,
      qty: Number(it.qty)
    }))
    if (form.items.length === 0) form.items = [{ productId: null, qty: null }]
  } finally {
    loading.value = false
  }
}

/**
 * 校验明细：至少一行，每行商品必选、数量 > 0、商品不可重复。
 * @returns {string} 错误信息，空串表示通过
 */
function validateItems() {
  const rows = form.items || []
  if (rows.length === 0) return '请至少添加一行调拨明细'
  const seen = new Set()
  for (let i = 0; i < rows.length; i++) {
    const it = rows[i]
    if (!it.productId) return `第 ${i + 1} 行请选择商品`
    if (seen.has(it.productId)) return '同一商品不能重复出现在多行明细中'
    seen.add(it.productId)
    if (it.qty === null || it.qty === undefined || Number(it.qty) <= 0) return `第 ${i + 1} 行调拨数量必须大于 0`
  }
  return ''
}

/** 保存草稿 */
async function handleSave() {
  if (!formRef.value || saving.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  const itemErr = validateItems()
  if (itemErr) {
    ElMessage.warning(itemErr)
    return
  }
  saving.value = true
  try {
    const payload = {
      fromWarehouseId: form.fromWarehouseId,
      toWarehouseId: form.toWarehouseId,
      remark: form.remark || null,
      items: form.items.map((it) => ({ productId: it.productId, qty: Number(it.qty) }))
    }
    let id
    if (isEdit.value) {
      await updateTransfer(route.params.id, payload)
      id = route.params.id
    } else {
      id = await createTransfer(payload)
    }
    ElMessage.success('保存成功')
    router.replace(`/inventory/transfer/${id}`)
  } catch (e) {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

/** 返回列表 */
function goBack() {
  router.push('/inventory/transfer')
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
