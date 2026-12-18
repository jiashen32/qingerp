<template>
  <div class="page-container">
    <PageCard :title="isEdit ? '编辑采购入库单' : '新建采购入库单'">
      <template #extra>
        <el-button @click="goBack">返回列表</el-button>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px" v-loading="loading">
        <FormSection title="单据信息">
          <el-row :gutter="16">
            <el-col :xs="24" :md="8">
              <el-form-item label="供应商" prop="supplierId">
                <PartnerSelect v-model="form.supplierId" type="supplier" placeholder="请选择供应商" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="入库仓库" prop="warehouseId">
                <WarehouseSelect v-model="form.warehouseId" placeholder="请选择仓库" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="8">
              <el-form-item label="单据日期" prop="orderDate">
                <el-date-picker
                  v-model="form.orderDate"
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

        <FormSection title="采购明细">
          <OrderItemTable v-model="form.items" mode="purchase" :warehouse-id="form.warehouseId" />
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
import OrderItemTable from '@/components/OrderItemTable.vue'
import PartnerSelect from '@/components/PartnerSelect.vue'
import WarehouseSelect from '@/components/WarehouseSelect.vue'
import { getPurOrder, createPurOrder, updatePurOrder } from '@/api/purchase'

/**
 * 采购入库单表单页：新建或编辑草稿（仅保存草稿，审核在详情/列表页操作）。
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
  supplierId: null,
  warehouseId: null,
  orderDate: dayjs().format('YYYY-MM-DD'),
  remark: '',
  items: []
})

/** 校验规则 */
const rules = {
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  warehouseId: [{ required: true, message: '请选择入库仓库', trigger: 'change' }],
  orderDate: [{ required: true, message: '请选择单据日期', trigger: 'change' }]
}

/** 禁止选择未来日期 */
function disabledFuture(date) {
  return dayjs(date).isAfter(dayjs(), 'day')
}

/** 加载待编辑的采购单 */
async function loadDetail() {
  loading.value = true
  try {
    const data = await getPurOrder(route.params.id)
    if (data.status !== 0) {
      ElMessage.warning('仅草稿状态的采购单可以编辑')
      router.replace(`/purchase/order/${data.id}`)
      return
    }
    form.supplierId = data.supplierId
    form.warehouseId = data.warehouseId
    form.orderDate = data.orderDate
    form.remark = data.remark || ''
    form.items = (data.items || []).map((it) => ({
      productId: it.productId,
      qty: Number(it.qty),
      price: Number(it.price),
      remark: it.remark || ''
    }))
    if (form.items.length === 0) form.items = [{ productId: null, qty: null, price: null, remark: '' }]
  } finally {
    loading.value = false
  }
}

/**
 * 校验明细：至少一行，每行商品必选、数量 > 0、单价 ≥ 0。
 * @returns {string} 错误信息，空串表示通过
 */
function validateItems() {
  if (!form.items || form.items.length === 0) return '请至少添加一行采购明细'
  for (let i = 0; i < form.items.length; i++) {
    const it = form.items[i]
    if (!it.productId) return `第 ${i + 1} 行请选择商品`
    if (it.qty === null || it.qty === undefined || Number(it.qty) <= 0) return `第 ${i + 1} 行采购数量必须大于 0`
    if (it.price === null || it.price === undefined || Number(it.price) < 0) return `第 ${i + 1} 行采购单价不能为负数`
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
      supplierId: form.supplierId,
      warehouseId: form.warehouseId,
      orderDate: form.orderDate,
      remark: form.remark || null,
      items: form.items.map((it) => ({
        productId: it.productId,
        qty: Number(it.qty),
        price: Number(it.price),
        remark: it.remark || null
      }))
    }
    let id
    if (isEdit.value) {
      await updatePurOrder(route.params.id, payload)
      id = route.params.id
      ElMessage.success('保存成功')
    } else {
      id = await createPurOrder(payload)
      ElMessage.success('保存成功')
    }
    router.replace(`/purchase/order/${id}`)
  } catch (e) {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

/** 返回列表 */
function goBack() {
  router.push('/purchase/order')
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
