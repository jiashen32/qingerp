<template>
  <div class="page-container">
    <PageCard :title="`采购入库单 ${detail?.orderNo || ''}`">
      <template #extra>
        <el-button @click="goBack">返回列表</el-button>
        <el-button
          v-if="detail && detail.status === 0 && userStore.hasPerm('purchase:order:edit')"
          :icon="Edit"
          @click="goEdit"
        >编辑</el-button>
        <el-button
          v-if="detail && detail.status === 0 && userStore.hasPerm('purchase:order:audit')"
          type="primary"
          class="audit-btn"
          :icon="Check"
          :loading="acting"
          @click="handleAudit"
        >审核</el-button>
        <el-button
          v-if="detail && detail.status === 1 && userStore.hasPerm('purchase:order:pay') && unpaid > 0"
          type="success"
          class="pay-btn"
          :icon="Money"
          @click="payVisible = true"
        >付款</el-button>
        <el-button
          v-if="detail && detail.status === 1 && userStore.hasPerm('purchase:order:void')"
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
              <el-descriptions-item label="单据编号">{{ detail.orderNo }}</el-descriptions-item>
              <el-descriptions-item label="单据日期">{{ detail.orderDate }}</el-descriptions-item>
              <el-descriptions-item label="状态">
                <StatusTag :status="detail.status" biz="purchase" />
              </el-descriptions-item>
              <el-descriptions-item label="供应商">{{ detail.supplierName }}</el-descriptions-item>
              <el-descriptions-item label="入库仓库">{{ detail.warehouseName }}</el-descriptions-item>
              <el-descriptions-item label="经办人">{{ detail.handlerName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="总数量">{{ fmtQty(detail.totalQty) }}</el-descriptions-item>
              <el-descriptions-item label="总金额">{{ fmtMoney(detail.totalAmount) }}</el-descriptions-item>
              <el-descriptions-item label="已付金额">{{ fmtMoney(detail.paidAmount) }}</el-descriptions-item>
              <el-descriptions-item label="创建人">{{ detail.createByName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="创建时间">{{ detail.createTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="审核时间">{{ detail.auditTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="备注" :span="3">{{ detail.remark || '—' }}</el-descriptions-item>
            </el-descriptions>
          </FormSection>

          <FormSection title="采购明细">
            <el-table :data="detail.items || []" border size="small">
              <el-table-column type="index" label="#" width="50" align="center" />
              <el-table-column prop="skuNo" label="商品编码" width="120" />
              <el-table-column prop="productName" label="商品名称" min-width="160" show-overflow-tooltip />
              <el-table-column prop="spec" label="规格" width="110" />
              <el-table-column prop="unit" label="单位" width="60" />
              <el-table-column label="数量" width="100" align="right">
                <template #default="{ row }"><span class="num">{{ fmtQty(row.qty) }}</span></template>
              </el-table-column>
              <el-table-column label="单价" width="110" align="right">
                <template #default="{ row }"><span class="num">{{ fmtPrice(row.price) }}</span></template>
              </el-table-column>
              <el-table-column label="金额" width="120" align="right">
                <template #default="{ row }"><span class="num">{{ fmtMoney(row.amount) }}</span></template>
              </el-table-column>
              <el-table-column label="已退数量" width="100" align="right">
                <template #default="{ row }"><span class="num">{{ fmtQty(row.returnedQty ?? 0) }}</span></template>
              </el-table-column>
              <el-table-column label="可退数量" width="100" align="right">
                <template #default="{ row }"><span class="num">{{ fmtQty(row.returnableQty ?? 0) }}</span></template>
              </el-table-column>
              <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
            </el-table>
          </FormSection>

          <FormSection title="付款记录">
            <el-table :data="detail.payments || []" border size="small" empty-text="暂无付款记录">
              <el-table-column prop="paymentNo" label="付款单号" width="160" />
              <el-table-column label="付款金额" width="120" align="right">
                <template #default="{ row }"><span class="num">{{ fmtMoney(row.amount) }}</span></template>
              </el-table-column>
              <el-table-column prop="payDate" label="付款日期" width="110" />
              <el-table-column prop="methodName" label="方式" width="100" />
              <el-table-column prop="createByName" label="经办人" width="100" />
              <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
              <el-table-column prop="createTime" label="创建时间" width="160" />
            </el-table>
          </FormSection>
        </template>
        <el-empty v-else-if="!loading" description="单据不存在或无权查看" />
      </div>
    </PageCard>

    <!-- 付款弹窗 -->
    <PayDialog
      v-model="payVisible"
      type="pay"
      :order-id="detail?.id"
      :order-no="detail?.orderNo"
      :max-amount="unpaid"
      :submit-fn="(payload) => payPurOrder(detail.id, payload)"
      @success="load"
    />
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Edit, Check, Money } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import FormSection from '@/components/FormSection.vue'
import StatusTag from '@/components/StatusTag.vue'
import PayDialog from '@/components/PayDialog.vue'
import { useUserStore } from '@/stores/user'
import { fmtMoney, fmtQty, fmtPrice } from '@/utils/format'
import { getPurOrder, auditPurOrder, voidPurOrder, payPurOrder } from '@/api/purchase'

/**
 * 采购入库单详情页：单头 + 明细（含已退/可退数量）+ 付款记录 + 审核/作废/付款/编辑操作。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const acting = ref(false)
const detail = ref(null)
const payVisible = ref(false)

/** 未付金额 */
const unpaid = computed(() => {
  if (!detail.value) return 0
  const total = Number(detail.value.totalAmount ?? 0)
  const paid = Number(detail.value.paidAmount ?? 0)
  return Math.max(0, Math.round((total - paid) * 100) / 100)
})

/** 加载详情 */
async function load() {
  loading.value = true
  try {
    detail.value = await getPurOrder(route.params.id)
  } catch (e) {
    detail.value = null
  } finally {
    loading.value = false
  }
}

/** 返回列表 */
function goBack() {
  router.push('/purchase/order')
}

/** 跳转编辑 */
function goEdit() {
  router.push(`/purchase/order/${detail.value.id}/edit`)
}

/** 审核 */
async function handleAudit() {
  try {
    await ElMessageBox.confirm(`确定审核采购入库单「${detail.value.orderNo}」吗？审核后将立即增加库存。`, '审核确认', {
      confirmButtonText: '确定审核',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  acting.value = true
  try {
    await auditPurOrder(detail.value.id)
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
    await ElMessageBox.confirm(`确定作废采购入库单「${detail.value.orderNo}」吗？库存将回退。`, '作废确认', {
      confirmButtonText: '确定作废',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  acting.value = true
  try {
    await voidPurOrder(detail.value.id)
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
