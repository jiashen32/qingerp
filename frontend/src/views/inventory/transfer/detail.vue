<template>
  <div class="page-container">
    <PageCard :title="`库存调拨单 ${detail?.transferNo || ''}`">
      <template #extra>
        <el-button @click="goBack">返回列表</el-button>
        <el-button
          v-if="detail && detail.status === 0 && userStore.hasPerm('inventory:transfer:edit')"
          :icon="Edit"
          @click="goEdit"
        >编辑</el-button>
        <el-button
          v-if="detail && detail.status === 0 && userStore.hasPerm('inventory:transfer:audit')"
          type="primary"
          class="audit-btn"
          :icon="Check"
          :loading="acting"
          @click="handleAudit"
        >审核</el-button>
        <el-button
          v-if="detail && detail.status === 1 && userStore.hasPerm('inventory:transfer:void')"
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
              <el-descriptions-item label="调拨单号">{{ detail.transferNo }}</el-descriptions-item>
              <el-descriptions-item label="调拨日期">{{ detail.transferDate || '—' }}</el-descriptions-item>
              <el-descriptions-item label="状态">
                <StatusTag :status="detail.status" :labels="{ 0: '草稿', 1: '已生效', 2: '已作废' }" />
              </el-descriptions-item>
              <el-descriptions-item label="调出仓库">{{ detail.fromWarehouseName }}</el-descriptions-item>
              <el-descriptions-item label="调入仓库">{{ detail.toWarehouseName }}</el-descriptions-item>
              <el-descriptions-item label="审核时间">{{ detail.auditTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="创建时间">{{ detail.createTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</el-descriptions-item>
            </el-descriptions>
          </FormSection>

          <FormSection title="调拨明细">
            <el-table :data="detail.items || []" border size="small">
              <el-table-column type="index" label="#" width="50" align="center" />
              <el-table-column prop="skuNo" label="商品编码" width="120" />
              <el-table-column prop="productName" label="商品名称" min-width="160" show-overflow-tooltip />
              <el-table-column prop="spec" label="规格" width="110" />
              <el-table-column prop="unit" label="单位" width="60" />
              <el-table-column label="调拨数量" width="110" align="right">
                <template #default="{ row }"><span class="num">{{ fmtQty(row.qty) }}</span></template>
              </el-table-column>
              <el-table-column label="成本单价" width="110" align="right">
                <template #default="{ row }"><span class="num">{{ fmtPrice(row.costPrice) }}</span></template>
              </el-table-column>
            </el-table>
            <div class="detail-total">合计数量：<strong class="num">{{ fmtQty(totalQty) }}</strong></div>
          </FormSection>
        </template>
        <el-empty v-else-if="!loading" description="单据不存在或无权查看" />
      </div>
    </PageCard>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Edit, Check } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import FormSection from '@/components/FormSection.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useUserStore } from '@/stores/user'
import { fmtQty, fmtPrice } from '@/utils/format'
import { getTransfer, auditTransfer, voidTransfer } from '@/api/inventory'

/**
 * 库存调拨单详情页：单头 + 明细（数量与成本单价）+ 审核/作废/编辑操作。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const acting = ref(false)
const detail = ref(null)

/** 明细数量合计 */
const totalQty = computed(() => {
  let sum = 0
  for (const it of (detail.value?.items) || []) {
    const n = Number(it.qty)
    if (Number.isFinite(n)) sum += n
  }
  return Math.round(sum * 1000) / 1000
})

/** 加载详情 */
async function load() {
  loading.value = true
  try {
    detail.value = await getTransfer(route.params.id)
  } catch (e) {
    detail.value = null
  } finally {
    loading.value = false
  }
}

/** 返回列表 */
function goBack() {
  router.push('/inventory/transfer')
}

/** 跳转编辑 */
function goEdit() {
  router.push(`/inventory/transfer/${detail.value.id}/edit`)
}

/** 审核 */
async function handleAudit() {
  try {
    await ElMessageBox.confirm(
      `确定审核调拨单「${detail.value.transferNo}」吗？调出仓将出库、调入仓将按成本入库。`,
      '审核确认',
      { confirmButtonText: '确定审核', cancelButtonText: '取消', type: 'warning' }
    )
  } catch (e) {
    return
  }
  acting.value = true
  try {
    await auditTransfer(detail.value.id)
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
    await ElMessageBox.confirm(`确定作废调拨单「${detail.value.transferNo}」吗？库存将回退。`, '作废确认', {
      confirmButtonText: '确定作废',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  acting.value = true
  try {
    await voidTransfer(detail.value.id)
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

<style scoped>
.detail-total {
  margin-top: 10px;
  text-align: right;
  color: var(--lr-text-muted);
}

.detail-total strong {
  color: var(--lr-primary);
  font-size: 15px;
}
</style>
