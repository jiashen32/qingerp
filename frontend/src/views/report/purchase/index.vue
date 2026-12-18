<template>
  <div class="page-container">
    <PageCard title="采购报表">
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
        <el-form-item label="分组维度">
          <el-radio-group v-model="query.groupBy" class="group-radio">
            <el-radio-button v-for="g in GROUP_OPTIONS" :key="g.value" :value="g.value">{{ g.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" class="search-btn" :icon="Search" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="table-card" v-loading="loading">
        <div class="report-chart">
          <BarChart v-if="list.length > 0" :option="chartOption" :height="query.groupBy === 'day' ? '260px' : '320px'" />
          <el-empty v-else description="所选条件下暂无采购数据" :image-size="80" />
        </div>

        <el-table :data="list" border stripe show-summary :summary-method="summaryMethod" empty-text="暂无数据">
          <el-table-column type="index" label="#" width="56" align="center" />
          <el-table-column :label="nameLabel" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ row.name || '—' }}</template>
          </el-table-column>
          <el-table-column label="采购数量" width="140" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.qty) }}</span></template>
          </el-table-column>
          <el-table-column label="采购金额" width="150" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.amount) }}</span></template>
          </el-table-column>
          <el-table-column label="单据数" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ row.orderCount ?? 0 }}</span></template>
          </el-table-column>
        </el-table>
      </div>
    </PageCard>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh, Download } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import BarChart from '@/components/BarChart.vue'
import { fmtMoney, fmtQty, monthStart, today } from '@/utils/format'
import { toDailyOption, toReportOption } from '@/utils/chartOption'
import { downloadBlob } from '@/utils/download'
import { getPurchaseReport, exportReport } from '@/api/report'

/**
 * 采购报表页：日期范围（默认本月 1 日~今天）+ 分组维度（商品/供应商/按日）切换，
 * 图表 + 汇总表格（净额 = 已生效入库 − 已生效退货），支持 Excel 导出。
 */
/** 分组维度选项 */
const GROUP_OPTIONS = [
  { value: 'product', label: '商品', nameLabel: '商品名称' },
  { value: 'supplier', label: '供应商', nameLabel: '供应商名称' },
  { value: 'day', label: '按日', nameLabel: '日期' }
]

const loading = ref(false)
const exporting = ref(false)
const list = ref([])
const dateRange = ref([monthStart(), today()])

/** 查询条件 */
const query = reactive({
  beginDate: monthStart(),
  endDate: today(),
  groupBy: 'product'
})

/** 当前维度的名称列标题 */
const nameLabel = computed(() => {
  const g = GROUP_OPTIONS.find((o) => o.value === query.groupBy)
  return g ? g.nameLabel : '名称'
})

/** 图表 option：按日折线，其余维度纵向柱状 */
const chartOption = computed(() => {
  if (query.groupBy === 'day') {
    return toDailyOption([...list.value].sort((a, b) => String(a.name).localeCompare(String(b.name))))
  }
  return toReportOption(list.value)
})

/** 同步日期范围到查询条件 */
function syncDates() {
  query.beginDate = dateRange.value && dateRange.value[0] ? dateRange.value[0] : monthStart()
  query.endDate = dateRange.value && dateRange.value[1] ? dateRange.value[1] : today()
}

/** 加载采购报表 */
async function load() {
  loading.value = true
  try {
    const data = await getPurchaseReport({ ...query })
    list.value = Array.isArray(data) ? data : []
  } catch (e) {
    list.value = []
  } finally {
    loading.value = false
  }
}

/** 点击查询 */
function handleSearch() {
  syncDates()
  load()
}

/** 重置：恢复默认本月日期与商品维度（维度变化由 watch 触发重新请求） */
function handleReset() {
  dateRange.value = [monthStart(), today()]
  syncDates()
  if (query.groupBy !== 'product') {
    query.groupBy = 'product'
  } else {
    load()
  }
}

// 切换分组维度后立即重新请求
watch(
  () => query.groupBy,
  () => {
    syncDates()
    load()
  }
)

/**
 * 表格合计行：合计数量、金额与单据数。
 * @param {{ columns: Array, data: Array }} param 汇总参数
 * @returns {string[]} 各列合计文本
 */
function summaryMethod({ columns, data }) {
  const sums = []
  columns.forEach((col, index) => {
    if (index === 0) {
      sums[index] = '合计'
      return
    }
    if (col.label === '采购数量') {
      sums[index] = fmtQty(data.reduce((s, r) => s + (Number(r.qty) || 0), 0))
      return
    }
    if (col.label === '采购金额') {
      sums[index] = fmtMoney(data.reduce((s, r) => s + (Number(r.amount) || 0), 0))
      return
    }
    if (col.label === '单据数') {
      sums[index] = String(data.reduce((s, r) => s + (Number(r.orderCount) || 0), 0))
      return
    }
    sums[index] = ''
  })
  return sums
}

/** 导出采购报表 Excel */
async function handleExport() {
  if (exporting.value) return
  syncDates()
  exporting.value = true
  try {
    const res = await exportReport('purchase', { ...query })
    downloadBlob(res, '采购报表.xlsx')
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
.report-chart {
  margin-bottom: 16px;
}
</style>
