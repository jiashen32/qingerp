<template>
  <div class="page-container">
    <PageCard title="进销存汇总">
      <template #extra>
        <el-button v-hasPerm="'report:export'" class="export-btn" :icon="Download" :loading="exporting" @click="handleExport">导出</el-button>
      </template>

      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="日期范围">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            :clearable="false"
            style="width: 240px"
          />
        </el-form-item>
        <el-form-item label="仓库">
          <div style="width: 170px">
            <WarehouseSelect v-model="query.warehouseId" placeholder="全部仓库" />
          </div>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model.trim="query.keyword" placeholder="商品名称/编码" clearable style="width: 180px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" class="search-btn" :icon="Search" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="table-card">
        <el-table v-loading="loading" :data="list" border stripe show-summary :summary-method="summaryMethod" empty-text="暂无数据">
          <el-table-column prop="warehouseName" label="仓库" width="110" />
          <el-table-column prop="productName" label="商品名称" min-width="150" show-overflow-tooltip />
          <el-table-column prop="spec" label="规格" width="90" />
          <el-table-column prop="unit" label="单位" width="56" />
          <el-table-column label="期初数量" width="96" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.beginQty) }}</span></template>
          </el-table-column>
          <el-table-column label="期初金额" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.beginAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="本期入库数" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.inQty) }}</span></template>
          </el-table-column>
          <el-table-column label="本期入库额" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.inAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="本期出库数" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.outQty) }}</span></template>
          </el-table-column>
          <el-table-column label="本期出库额" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.outAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="期末数量" width="96" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.endQty) }}</span></template>
          </el-table-column>
          <el-table-column label="期末金额" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.endAmount) }}</span></template>
          </el-table-column>
        </el-table>

        <!-- 合计行（后端 summary 为全量合计，独立展示便于分页时查看整体汇总） -->
        <div class="summary-row">
          <span class="summary-label">合计（全部筛选结果）：</span>
          <span class="summary-item">期初数量 <strong class="num">{{ fmtQty(summary.beginQty) }}</strong></span>
          <span class="summary-item">期初金额 <strong class="num">{{ fmtMoney(summary.beginAmount) }}</strong></span>
          <span class="summary-item">本期入库数 <strong class="num">{{ fmtQty(summary.inQty) }}</strong></span>
          <span class="summary-item">本期入库额 <strong class="num">{{ fmtMoney(summary.inAmount) }}</strong></span>
          <span class="summary-item">本期出库数 <strong class="num">{{ fmtQty(summary.outQty) }}</strong></span>
          <span class="summary-item">本期出库额 <strong class="num">{{ fmtMoney(summary.outAmount) }}</strong></span>
          <span class="summary-item">期末数量 <strong class="num">{{ fmtQty(summary.endQty) }}</strong></span>
          <span class="summary-item">期末金额 <strong class="num">{{ fmtMoney(summary.endAmount) }}</strong></span>
        </div>

        <Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />
      </div>
    </PageCard>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh, Download } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import WarehouseSelect from '@/components/WarehouseSelect.vue'
import { fmtMoney, fmtQty, monthStart, today } from '@/utils/format'
import { downloadBlob } from '@/utils/download'
import { getStockSummary, exportReport } from '@/api/report'

/**
 * 进销存汇总页：按仓库 × 商品展示期初、本期入库/出库、期末数量与金额；
 * 表格底部为当前页合计行，另展示后端返回的全量合计（summary），支持 Excel 导出。
 */
const loading = ref(false)
const exporting = ref(false)
const list = ref([])
const total = ref(0)
const summary = ref({})
const dateRange = ref([monthStart(), today()])

/** 查询条件 */
const query = reactive({
  beginDate: monthStart(),
  endDate: today(),
  warehouseId: null,
  keyword: '',
  pageNum: 1,
  pageSize: 10
})

/** 同步日期范围到查询条件 */
function syncDates() {
  query.beginDate = dateRange.value && dateRange.value[0] ? dateRange.value[0] : monthStart()
  query.endDate = dateRange.value && dateRange.value[1] ? dateRange.value[1] : today()
}

/** 加载进销存汇总 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.warehouseId === null || params.warehouseId === '') delete params.warehouseId
    if (!params.keyword) delete params.keyword
    const data = await getStockSummary(params)
    list.value = data.list || []
    total.value = data.total || 0
    summary.value = data.summary || {}
  } catch (e) {
    list.value = []
    total.value = 0
    summary.value = {}
  } finally {
    loading.value = false
  }
}

/** 点击查询：回第 1 页 */
function handleSearch() {
  syncDates()
  query.pageNum = 1
  load()
}

/** 重置查询条件（保留默认本月日期） */
function handleReset() {
  dateRange.value = [monthStart(), today()]
  query.warehouseId = null
  query.keyword = ''
  query.pageNum = 1
  syncDates()
  load()
}

/**
 * 当前页合计行。
 * @param {{ columns: Array, data: Array }} param 汇总参数
 * @returns {string[]} 各列合计文本
 */
function summaryMethod({ columns, data }) {
  const sums = []
  columns.forEach((col, index) => {
    if (index === 0) {
      sums[index] = '本页合计'
      return
    }
    const label = col.label || ''
    if (label.includes('数量')) {
      const key = LABEL_KEY[label]
      sums[index] = fmtQty(data.reduce((s, r) => s + (Number(r[key]) || 0), 0))
    } else if (label.includes('金额') || label.includes('额')) {
      const key = LABEL_KEY[label]
      sums[index] = fmtMoney(data.reduce((s, r) => s + (Number(r[key]) || 0), 0))
    } else {
      sums[index] = ''
    }
  })
  return sums
}

/** 列标题 → 行字段映射 */
const LABEL_KEY = {
  期初数量: 'beginQty',
  期初金额: 'beginAmount',
  本期入库数: 'inQty',
  本期入库额: 'inAmount',
  本期出库数: 'outQty',
  本期出库额: 'outAmount',
  期末数量: 'endQty',
  期末金额: 'endAmount'
}

/** 导出进销存汇总 Excel */
async function handleExport() {
  if (exporting.value) return
  syncDates()
  exporting.value = true
  try {
    const params = {
      beginDate: query.beginDate,
      endDate: query.endDate,
      warehouseId: query.warehouseId === null || query.warehouseId === '' ? undefined : query.warehouseId,
      keyword: query.keyword || undefined
    }
    const res = await exportReport('stock-summary', params)
    downloadBlob(res, '进销存汇总.xlsx')
    ElMessage.success('导出成功')
  } catch (e) {
    // 拦截器已提示
  } finally {
    exporting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.summary-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 20px;
  align-items: center;
  margin-top: 12px;
  padding: 10px 12px;
  background: var(--lr-primary-soft);
  border-radius: var(--lr-radius-sm);
  font-size: 13px;
  color: var(--lr-text-secondary);
}

.summary-label {
  font-weight: 600;
  color: var(--lr-text);
}

.summary-item strong {
  color: var(--lr-primary);
}
</style>
