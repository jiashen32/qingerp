<template>
  <div class="page-container">
    <PageCard :title="`采购退货单 ${detail?.returnNo || ''}`">
      <template #extra>
        <el-button @click="goBack">返回列表</el-button>
        <el-button
          v-if="detail && detail.status === 0 && userStore.hasPerm('purchase:return:edit')"
          :icon="Edit"
          @click="goEdit"
        >编辑</el-button>
        <el-button
          v-if="detail && detail.status === 0 && userStore.hasPerm('purchase:return:audit')"
          type="primary"
          class="audit-btn"
          :icon="Check"
          :loading="acting"
          @click="handleAudit"
        >审核</el-button>
        <el-button
          v-if="detail && detail.status === 1 && userStore.hasPerm('purchase:return:void')"
          type="warning"
          plain
          class="void-btn"
          :loading="acting"
          @click="handleVoid"
        >作废</el-button>
      </template>

      <div v-loading="loading">
        <template v-if="detail">
          <FormSection title="单据信息">
            <el-descriptions :column="3" border>
              <el-descriptions-item label="退货单号">{{ detail.returnNo }}</el-descriptions-item>
              <el-descriptions-item label="退货日期">{{ detail.returnDate }}</el-descriptions-item>
              <el-descriptions-item label="状态">
                <StatusTag :status="detail.status" biz="return" />
              </el-descriptions-item>
              <el-descriptions-item label="原采购单号">
                <el-link type="primary" :underline="false" @click="goSource">{{ detail.sourceOrderNo }}</el-link>
              </el-descriptions-item>
              <el-descriptions-item label="供应商">{{ detail.supplierName }}</el-descriptions-item>
              <el-descriptions-item label="仓库">{{ detail.warehouseName }}</el-descriptions-item>
              <el-descriptions-item label="总数量">{{ fmtQty(detail.totalQty) }}</el-descriptions-item>
              <el-descriptions-item label="总金额">{{ fmtMoney(detail.totalAmount) }}</el-descriptions-item>
              <el-descriptions-item label="经办人">{{ detail.handlerName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="创建人">{{ detail.createByName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="创建时间">{{ detail.createTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="审核时间">{{ detail.auditTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="备注" :span="3">{{ detail.remark || '—' }}</el-descriptions-item>
            </el-descriptions>
          </FormSection>

          <FormSection title="退货明细">
            <el-table :data="detail.items || []" border size="small">
              <el-table-column type="index" label="#" width="50" align="center" />
              <el-table-column prop="skuNo" label="商品编码" width="120" />
              <el-table-column prop="productName" label="商品名称" min-width="160" show-overflow-tooltip />
              <el-table-column prop="spec" label="规格" width="110" />
              <el-table-column prop="unit" label="单位" width="60" />
              <el-table-column label="退货数量" width="100" align="right">
                <template #default="{ row }"><span class="num">{{ fmtQty(row.qty) }}</span></template>
              </el-table-column>
              <el-table-column label="退货单价" width="110" align="right">
                <template #default="{ row }"><span class="num">{{ fmtPrice(row.price) }}</span></template>
              </el-table-column>
              <el-table-column label="金额" width="120" align="right">
                <template #default="{ row }"><span class="num">{{ fmtMoney(row.amount) }}</span></template>
              </el-table-column>
              <el-table-column label="成本单价" width="110" align="right">
                <template #default="{ row }"><span class="num">{{ fmtPrice(row.costPrice) }}</span></template>
              </el-table-column>
              <el-table-column label="成本金额" width="120" align="right">
                <template #default="{ row }"><span class="num">{{ fmtMoney(row.costAmount) }}</span></template>
              </el-table-column>
            </el-table>
          </FormSection>
        </template>
        <el-empty v-else-if="!loading" description="单据不存在或无权查看" />
      </div>
    </PageCard>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Edit, Check } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import FormSection from '@/components/FormSection.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useUserStore } from '@/stores/user'
import { fmtMoney, fmtQty, fmtPrice } from '@/utils/format'
import { getPurReturn, auditPurReturn, voidPurReturn } from '@/api/purchase'

/**
 * 采购退货单详情页：单头 + 明细（含成本）+ 审核/作废/编辑/跳转源单。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const acting = ref(false)
const detail = ref(null)

/** 加载详情 */
async function load() {
  loading.value = true
  try {
    detail.value = await getPurReturn(route.params.id)
  } catch (e) {
    detail.value = null
  } finally {
    loading.value = false
  }
}

/** 返回列表 */
function goBack() {
  router.push('/purchase/return')
}

/** 跳转源采购单详情 */
function goSource() {
  if (detail.value && detail.value.sourceOrderId) {
    router.push(`/purchase/order/${detail.value.sourceOrderId}`)
  }
}

/** 跳转编辑 */
function goEdit() {
  router.push(`/purchase/return/${detail.value.id}/edit`)
}

/** 审核 */
async function handleAudit() {
  try {
    await ElMessageBox.confirm(`确定审核采购退货单「${detail.value.returnNo}」吗？审核后将减少库存。`, '审核确认', {
      confirmButtonText: '确定审核',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  acting.value = true
  try {
    await auditPurReturn(detail.value.id)
    ElMessage.success('审核成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    acting.value = false
  }
}

/** 作废 */
async function handleVoid() {
  try {
    await ElMessageBox.confirm(`确定作废采购退货单「${detail.value.returnNo}」吗？库存将回补。`, '作废确认', {
      confirmButtonText: '确定作废',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  acting.value = true
  try {
    await voidPurReturn(detail.value.id)
    ElMessage.success('作废成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    acting.value = false
  }
}

onMounted(load)
</script>
