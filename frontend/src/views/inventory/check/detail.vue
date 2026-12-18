<template>
  <div class="page-container">
    <PageCard :title="`盘点单 ${detail?.checkNo || ''}`">
      <template #extra>
        <el-button @click="goBack">返回列表</el-button>
        <el-button
          v-if="detail && detail.status === 0 && userStore.hasPerm('inventory:check:edit')"
          class="save-check-btn"
          :icon="DocumentChecked"
          :loading="saving"
          @click="handleSave"
        >保存实盘数量</el-button>
        <el-button
          v-if="detail && detail.status === 0 && userStore.hasPerm('inventory:check:audit')"
          type="primary"
          class="audit-check-btn"
          :icon="Check"
          :loading="auditing"
          @click="handleAudit"
        >审核盘点单</el-button>
      </template>

      <div v-loading="loading">
        <template v-if="detail">
          <FormSection title="单据信息">
            <el-descriptions :column="3" border>
              <el-descriptions-item label="盘点单号">{{ detail.checkNo }}</el-descriptions-item>
              <el-descriptions-item label="盘点日期">{{ detail.checkDate || '—' }}</el-descriptions-item>
              <el-descriptions-item label="状态">
                <StatusTag :status="detail.status" :labels="{ 0: '草稿', 1: '已审核' }" />
              </el-descriptions-item>
              <el-descriptions-item label="盘点仓库">{{ detail.warehouseName }}</el-descriptions-item>
              <el-descriptions-item label="明细行数">{{ detail.itemCount ?? (detail.items || []).length }}</el-descriptions-item>
              <el-descriptions-item label="创建时间">{{ detail.createTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="审核时间">{{ detail.auditTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="审核人">{{ detail.auditByName || detail.auditBy || '—' }}</el-descriptions-item>
              <el-descriptions-item label="备注">{{ detail.remark || '—' }}</el-descriptions-item>
            </el-descriptions>
          </FormSection>

          <FormSection title="盘点明细">
            <el-table :data="detail.items || []" border size="small" row-class-name="check-row">
              <el-table-column type="index" label="#" width="50" align="center" />
              <el-table-column prop="skuNo" label="商品编码" width="120" />
              <el-table-column prop="productName" label="商品名称" min-width="160" show-overflow-tooltip />
              <el-table-column prop="spec" label="规格" width="110" />
              <el-table-column prop="unit" label="单位" width="60" />
              <el-table-column label="账面数量" width="100" align="right">
                <template #default="{ row }"><span class="num">{{ fmtQty(row.bookQty) }}</span></template>
              </el-table-column>
              <el-table-column label="实时库存" width="100" align="right">
                <template #default="{ row }"><span class="num">{{ fmtQty(row.currentQty) }}</span></template>
              </el-table-column>
              <el-table-column label="实盘数量" width="150">
                <template #default="{ row }">
                  <el-input-number
                    v-if="detail.status === 0 && userStore.hasPerm('inventory:check:edit')"
                    v-model="row.actualQty"
                    class="actual-input"
                    :precision="3"
                    :min="0"
                    :controls="false"
                    style="width: 100%"
                  />
                  <span v-else class="num">{{ fmtQty(row.actualQty) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="差异数量" width="110" align="right">
                <template #default="{ row }">
                  <span class="num diff-qty">{{ fmtQty(diffOf(row)) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="差异类型" width="90" align="center">
                <template #default="{ row }">
                  <el-tag v-if="diffOf(row) === null" class="diff-tag" type="info" size="small">未盘</el-tag>
                  <el-tag v-else-if="diffOf(row) > 0" class="diff-tag" type="success" size="small">盘盈</el-tag>
                  <el-tag v-else-if="diffOf(row) < 0" class="diff-tag" type="danger" size="small">盘亏</el-tag>
                  <el-tag v-else class="diff-tag" type="info" size="small">一致</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="成本单价" width="110" align="right">
                <template #default="{ row }"><span class="num">{{ fmtPrice(row.costPrice) }}</span></template>
              </el-table-column>
            </el-table>
            <div class="check-tip">实盘数量留空表示该商品未盘；差异 = 实盘数量 − 账面数量，审核时按实时库存重新计算账面数量与差异。</div>
          </FormSection>
        </template>
        <el-empty v-else-if="!loading" description="单据不存在或无权查看" />
      </div>
    </PageCard>
  </div>
</template>

<script setup>
import { computed, ref, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Check, DocumentChecked } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import FormSection from '@/components/FormSection.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useUserStore } from '@/stores/user'
import { fmtQty, fmtPrice } from '@/utils/format'
import { getCheck, saveCheckItems, auditCheck } from '@/api/inventory'

/**
 * 盘点单详情页：展示单头与明细快照，草稿状态下行内录入实盘数量并实时计算差异（盘盈/盘亏），
 * 支持保存实盘数量与审核盘点单；已审核单据只读展示。
 */
const props = defineProps({
  /** 盘点单 ID（可由路由参数提供，也可由父组件显式传入） */
  id: { type: [Number, String], default: null }
})

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const saving = ref(false)
const auditing = ref(false)
const detail = ref(null)

/** 盘点单 ID：优先 props.id，其次路由参数 */
const checkId = computed(() => {
  if (props.id !== null && props.id !== undefined && props.id !== '') return props.id
  return route.params.id
})

/**
 * 计算单行差异数量（实盘 − 账面，保留 3 位）。
 * @param {Object} row 盘点明细行
 * @returns {number|null} 差异数量；实盘未录入时返回 null
 */
function diffOf(row) {
  if (row.actualQty === null || row.actualQty === undefined || row.actualQty === '') return null
  const actual = Number(row.actualQty)
  const book = Number(row.bookQty ?? 0)
  if (!Number.isFinite(actual) || !Number.isFinite(book)) return null
  return Math.round((actual - book) * 1000) / 1000
}

/** 加载盘点单详情 */
async function load() {
  loading.value = true
  try {
    const data = await getCheck(checkId.value)
    // 规范化明细：确保实际数量为数字或 null，便于输入控件双向绑定
    if (data && Array.isArray(data.items)) {
      data.items = data.items.map((it) => ({
        ...it,
        actualQty: it.actualQty === null || it.actualQty === undefined || it.actualQty === '' ? null : Number(it.actualQty)
      }))
    }
    detail.value = data
  } catch (e) {
    detail.value = null
  } finally {
    loading.value = false
  }
}

/** 返回列表 */
function goBack() {
  router.push('/inventory/check')
}

/** 保存实盘数量 */
async function handleSave() {
  if (!detail.value || saving.value) return
  saving.value = true
  try {
    const items = (detail.value.items || []).map((it) => ({
      id: it.id,
      actualQty: it.actualQty === null || it.actualQty === undefined || it.actualQty === '' ? null : Number(it.actualQty)
    }))
    await saveCheckItems(checkId.value, { items })
    ElMessage.success('实盘数量已保存')
    await load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

/** 审核盘点单 */
async function handleAudit() {
  if (!detail.value || auditing.value) return
  try {
    await ElMessageBox.confirm(
      `确定审核盘点单「${detail.value.checkNo}」吗？审核后将按实时库存计算差异并调整库存。`,
      '审核确认',
      { confirmButtonText: '确定审核', cancelButtonText: '取消', type: 'warning' }
    )
  } catch (e) {
    return
  }
  auditing.value = true
  try {
    await auditCheck(checkId.value)
    ElMessage.success('审核成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    auditing.value = false
  }
}

watch(checkId, (val) => {
  if (val) load()
})

onMounted(load)
</script>

<style scoped>
.check-tip {
  margin-top: 10px;
  color: var(--lr-text-muted);
  font-size: 12px;
}
</style>
