<template>
  <div class="page-container">
    <PageCard title="库存查询">
      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="仓库">
          <div style="width: 180px">
            <WarehouseSelect v-model="query.warehouseId" placeholder="全部仓库" />
          </div>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input
            v-model.trim="query.keyword"
            placeholder="商品名称/编码"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="预警">
          <el-select v-model="query.warnType" placeholder="全部" clearable style="width: 120px">
            <el-option label="缺货" value="low" />
            <el-option label="积压" value="high" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" class="search-btn" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="table-card">
        <div class="table-toolbar">
          <span class="summary-text">
            当前页库存金额合计：<strong class="num total-stock-value">{{ fmtMoney(totalValue) }}</strong>
          </span>
        </div>
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="warehouseName" label="仓库" width="120" />
          <el-table-column prop="skuNo" label="商品编码" width="120" />
          <el-table-column label="商品名称" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">
              <el-link type="primary" :underline="false" @click="openDetail(row)">{{ row.productName }}</el-link>
            </template>
          </el-table-column>
          <el-table-column prop="spec" label="规格" width="110" />
          <el-table-column prop="unit" label="单位" width="60" />
          <el-table-column prop="barcode" label="条码" width="130" />
          <el-table-column label="库存数量" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.quantity) }}</span></template>
          </el-table-column>
          <el-table-column label="平均成本" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtPrice(row.avgCost) }}</span></template>
          </el-table-column>
          <el-table-column label="库存金额" width="120" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.stockValue) }}</span></template>
          </el-table-column>
          <el-table-column label="预警" width="80" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.warnType === 'low'" type="danger" size="small">缺货</el-tag>
              <el-tag v-else-if="row.warnType === 'high'" type="warning" size="small">积压</el-tag>
              <el-tag v-else type="success" size="small">正常</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="库存下限" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.minStock) }}</span></template>
          </el-table-column>
          <el-table-column label="库存上限" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.maxStock) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
              <el-button link type="primary" size="small" class="flow-btn" @click="goFlow(row)">流水</el-button>
            </template>
          </el-table-column>
        </el-table>

        <Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />
      </div>
    </PageCard>

    <!-- 商品库存详情抽屉 -->
    <el-drawer v-model="drawerVisible" :title="`库存详情 - ${stockDetail?.productName || ''}`" size="720px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="stockDetail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="商品编码">{{ stockDetail.skuNo }}</el-descriptions-item>
            <el-descriptions-item label="商品名称">{{ stockDetail.productName }}</el-descriptions-item>
            <el-descriptions-item label="规格">{{ stockDetail.spec || '—' }}</el-descriptions-item>
            <el-descriptions-item label="单位">{{ stockDetail.unit || '—' }}</el-descriptions-item>
            <el-descriptions-item label="参考进价">{{ fmtPrice(stockDetail.purchasePrice) }}</el-descriptions-item>
            <el-descriptions-item label="参考售价">{{ fmtPrice(stockDetail.salePrice) }}</el-descriptions-item>
            <el-descriptions-item label="总库存数量">{{ fmtQty(stockDetail.totalQty) }}</el-descriptions-item>
            <el-descriptions-item label="总库存金额">{{ fmtMoney(stockDetail.totalValue) }}</el-descriptions-item>
          </el-descriptions>

          <h4 class="drawer-title">各仓库存</h4>
          <el-table :data="stockDetail.stocks || []" border size="small">
            <el-table-column prop="warehouseName" label="仓库" width="120" />
            <el-table-column label="库存数量" align="right">
              <template #default="{ row }"><span class="num">{{ fmtQty(row.quantity) }}</span></template>
            </el-table-column>
            <el-table-column label="平均成本" align="right">
              <template #default="{ row }"><span class="num">{{ fmtPrice(row.avgCost) }}</span></template>
            </el-table-column>
            <el-table-column label="库存金额" align="right">
              <template #default="{ row }"><span class="num">{{ fmtMoney(row.stockValue) }}</span></template>
            </el-table-column>
            <el-table-column label="下限 / 上限">
              <template #default="{ row }">{{ fmtQty(row.minStock) }} / {{ fmtQty(row.maxStock) }}</template>
            </el-table-column>
          </el-table>

          <h4 class="drawer-title">最近流水</h4>
          <el-table :data="stockDetail.flows || []" border size="small" empty-text="暂无流水">
            <el-table-column prop="operTime" label="时间" width="160" />
            <el-table-column prop="warehouseName" label="仓库" width="100" />
            <el-table-column prop="bizTypeName" label="业务类型" width="100" />
            <el-table-column label="数量" align="right" width="100">
              <template #default="{ row }">
                <span class="num" :class="row.direction === 1 ? 'qty-in' : 'qty-out'">
                  {{ row.direction === 1 ? '+' : '-' }}{{ fmtQty(row.quantity) }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="结存" align="right" width="100">
              <template #default="{ row }"><span class="num">{{ fmtQty(row.afterQty) }}</span></template>
            </el-table-column>
            <el-table-column prop="bizNo" label="关联单号" min-width="130" />
          </el-table>
        </template>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Refresh } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import WarehouseSelect from '@/components/WarehouseSelect.vue'
import { fmtMoney, fmtQty, fmtPrice } from '@/utils/format'
import { pageStocks, getProductStock } from '@/api/inventory'

/**
 * 库存查询页：按仓库/关键字/预警类型筛选分页查询库存，展示当前页库存金额合计；
 * 点击商品可查看各仓库存与最近流水抽屉，支持跳转该商品的库存流水。
 */
const router = useRouter()

const loading = ref(false)
const detailLoading = ref(false)
const list = ref([])
const total = ref(0)

/** 查询条件 */
const query = reactive({
  warehouseId: null,
  keyword: '',
  warnType: '',
  pageNum: 1,
  pageSize: 10
})

/** 当前页库存金额合计 */
const totalValue = computed(() => {
  let sum = 0
  for (const r of list.value) {
    const n = Number(r.stockValue)
    if (Number.isFinite(n)) sum += n
  }
  return Math.round(sum * 100) / 100
})

/** 加载库存分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.warehouseId === null || params.warehouseId === '') delete params.warehouseId
    if (!params.keyword) delete params.keyword
    if (!params.warnType) delete params.warnType
    const data = await pageStocks(params)
    list.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

/** 搜索 */
function handleSearch() {
  query.pageNum = 1
  load()
}

/** 重置查询 */
function handleReset() {
  query.warehouseId = null
  query.keyword = ''
  query.warnType = ''
  query.pageNum = 1
  load()
}

/* ---------------- 详情抽屉 ---------------- */

const drawerVisible = ref(false)
const stockDetail = ref(null)

/**
 * 打开商品库存详情抽屉。
 * @param {Object} row 库存行
 */
async function openDetail(row) {
  stockDetail.value = null
  drawerVisible.value = true
  detailLoading.value = true
  try {
    stockDetail.value = await getProductStock(row.productId)
  } catch (e) {
    drawerVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

/**
 * 跳转到该商品在该仓库的库存流水。
 * @param {Object} row 库存行
 */
function goFlow(row) {
  router.push({ path: '/inventory/flow', query: { productId: row.productId, warehouseId: row.warehouseId } })
}

onMounted(load)
</script>

<style scoped>
.summary-text {
  color: var(--lr-text-muted);
}

.summary-text strong {
  color: var(--lr-primary);
}

.drawer-title {
  margin: 18px 0 8px;
  font-size: 14px;
  color: var(--lr-text);
}

.qty-in {
  color: #16a34a;
}

.qty-out {
  color: #dc2626;
}
</style>
