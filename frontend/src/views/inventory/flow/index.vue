<template>
  <div class="page-container">
    <PageCard title="库存流水">
      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="仓库">
          <div style="width: 170px">
            <WarehouseSelect v-model="query.warehouseId" placeholder="全部仓库" />
          </div>
        </el-form-item>
        <el-form-item label="商品">
          <div style="width: 220px">
            <ProductSelect v-model="query.productId" placeholder="全部商品" />
          </div>
        </el-form-item>
        <el-form-item label="业务类型">
          <el-select v-model="query.bizType" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="b in BIZ_TYPES" :key="b.value" :label="b.label" :value="b.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="业务日期">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 240px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" class="search-btn" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="table-card">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="operTime" label="流水时间" width="160" />
          <el-table-column prop="warehouseName" label="仓库" width="110" />
          <el-table-column label="商品" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <span>{{ row.productName }}</span>
              <span v-if="row.spec" class="spec-text">{{ row.spec }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="unit" label="单位" width="60" />
          <el-table-column prop="bizTypeName" label="业务类型" width="110" />
          <el-table-column label="方向" width="70" align="center">
            <template #default="{ row }">
              <el-tag :type="row.direction === 1 ? 'success' : 'danger'" size="small">
                {{ row.direction === 1 ? '入库' : '出库' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="数量" width="110" align="right">
            <template #default="{ row }">
              <span class="num" :class="row.direction === 1 ? 'qty-in' : 'qty-out'">
                {{ row.direction === 1 ? '+' : '-' }}{{ fmtQty(row.quantity) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="单价" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtPrice(row.price) }}</span></template>
          </el-table-column>
          <el-table-column label="金额" width="120" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.amount) }}</span></template>
          </el-table-column>
          <el-table-column label="变动前" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.beforeQty) }}</span></template>
          </el-table-column>
          <el-table-column label="结存" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.afterQty) }}</span></template>
          </el-table-column>
          <el-table-column label="关联单号" width="160">
            <template #default="{ row }">
              <el-link v-if="bizRoute(row)" type="primary" :underline="false" @click="goBiz(row)">{{ row.bizNo }}</el-link>
              <span v-else>{{ row.bizNo || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="operName" label="操作人" width="100" />
          <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        </el-table>

        <Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />
      </div>
    </PageCard>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, Refresh } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import WarehouseSelect from '@/components/WarehouseSelect.vue'
import ProductSelect from '@/components/ProductSelect.vue'
import { fmtMoney, fmtQty, fmtPrice } from '@/utils/format'
import { pageFlows } from '@/api/inventory'

/**
 * 库存流水页：按仓库/商品/业务类型/日期筛选分页查询库存变动流水；
 * 支持从库存查询页带入 route.query.productId/warehouseId 初始筛选；关联单号可跳转对应单据详情。
 */
const route = useRoute()
const router = useRouter()

/** 业务类型枚举（与后端 BizType 一致） */
const BIZ_TYPES = [
  { value: 1, label: '采购入库' },
  { value: 2, label: '采购退货' },
  { value: 3, label: '销售出库' },
  { value: 4, label: '销售退货' },
  { value: 5, label: '调拨出库' },
  { value: 6, label: '调拨入库' },
  { value: 7, label: '盘盈' },
  { value: 8, label: '盘亏' },
  { value: 9, label: '调整增' },
  { value: 10, label: '调整减' }
]

const loading = ref(false)
const list = ref([])
const total = ref(0)
const dateRange = ref([])

/** 查询条件 */
const query = reactive({
  warehouseId: null,
  productId: null,
  bizType: null,
  beginDate: '',
  endDate: '',
  pageNum: 1,
  pageSize: 10
})

/** 从路由 query 同步初始筛选条件 */
function syncFromRoute() {
  const q = route.query || {}
  query.warehouseId = q.warehouseId ? Number(q.warehouseId) : null
  query.productId = q.productId ? Number(q.productId) : null
  query.bizType = q.bizType ? Number(q.bizType) : null
}

/** 加载流水分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.warehouseId === null || params.warehouseId === '') delete params.warehouseId
    if (params.productId === null || params.productId === '') delete params.productId
    if (params.bizType === null || params.bizType === '') delete params.bizType
    if (!params.beginDate) delete params.beginDate
    if (!params.endDate) delete params.endDate
    const data = await pageFlows(params)
    list.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

/** 搜索：同步日期范围并回到第 1 页 */
function handleSearch() {
  query.beginDate = dateRange.value && dateRange.value[0] ? dateRange.value[0] : ''
  query.endDate = dateRange.value && dateRange.value[1] ? dateRange.value[1] : ''
  query.pageNum = 1
  load()
}

/** 重置查询 */
function handleReset() {
  query.warehouseId = null
  query.productId = null
  query.bizType = null
  query.beginDate = ''
  query.endDate = ''
  query.pageNum = 1
  dateRange.value = []
  load()
}

/**
 * 根据业务类型与业务 ID 解析关联单据详情路由。
 * @param {Object} row 流水行
 * @returns {string|null} 目标路由路径
 */
function bizRoute(row) {
  if (!row.bizId) return null
  switch (row.bizType) {
    case 1:
      return `/purchase/order/${row.bizId}`
    case 2:
      return `/purchase/return/${row.bizId}`
    case 3:
      return `/sales/order/${row.bizId}`
    case 4:
      return `/sales/return/${row.bizId}`
    case 5:
    case 6:
      return `/inventory/transfer/${row.bizId}`
    case 7:
    case 8:
      return `/inventory/check/${row.bizId}`
    case 9:
    case 10:
      return `/inventory/adjust/${row.bizId}`
    default:
      return null
  }
}

/**
 * 跳转关联单据详情。
 * @param {Object} row 流水行
 */
function goBiz(row) {
  const target = bizRoute(row)
  if (target) router.push(target)
}

// 同路由 query 变化时重新同步（如从库存页再次带入筛选）
watch(
  () => route.query,
  () => {
    syncFromRoute()
    handleSearch()
  }
)

onMounted(() => {
  syncFromRoute()
  load()
})
</script>

<style scoped>
.spec-text {
  margin-left: 6px;
  color: var(--lr-text-muted);
  font-size: 12px;
}

.qty-in {
  color: #16a34a;
}

.qty-out {
  color: #dc2626;
}
</style>
