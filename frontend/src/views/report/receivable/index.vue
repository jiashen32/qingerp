<template>
  <div class="page-container">
    <PageCard :title="query.type === 'customer' ? '应收应付 - 客户应收' : '应收应付 - 供应商应付'">
      <template #extra>
        <el-button v-hasPerm="'report:export'" class="export-btn" :icon="Download" :loading="exporting" @click="handleExport">导出</el-button>
      </template>

      <el-tabs v-model="query.type" class="receivable-tabs" @tab-change="handleTabChange">
        <el-tab-pane label="客户应收" name="customer" />
        <el-tab-pane label="供应商应付" name="supplier" />
      </el-tabs>

      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item :label="query.type === 'customer' ? '客户' : '供应商'">
          <el-input
            v-model.trim="query.keyword"
            :placeholder="query.type === 'customer' ? '客户名称/编码' : '供应商名称/编码'"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" class="search-btn" :icon="Search" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="table-card">
        <div class="receivable-summary">
          {{ query.type === 'customer' ? '应收' : '应付' }}余额合计：
          <strong class="num total-balance">{{ fmtMoney(totalBalance) }}</strong>
          <span class="summary-tip">点击任意行可查看明细行序列</span>
        </div>
        <el-table v-loading="loading" :data="list" border stripe class="receivable-table" empty-text="暂无数据" @row-click="openDetail">
          <el-table-column prop="code" label="编码" width="110" />
          <el-table-column prop="name" :label="query.type === 'customer' ? '客户名称' : '供应商名称'" min-width="170" show-overflow-tooltip />
          <el-table-column label="期初" width="120" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.initAmount) }}</span></template>
          </el-table-column>
          <el-table-column :label="query.type === 'customer' ? '销售金额' : '采购金额'" width="130" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.orderAmount) }}</span></template>
          </el-table-column>
          <el-table-column :label="query.type === 'customer' ? '退货金额' : '退货金额'" width="120" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.returnAmount) }}</span></template>
          </el-table-column>
          <el-table-column :label="query.type === 'customer' ? '已收金额' : '已付金额'" width="130" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.settledAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="余额" width="140" align="right">
            <template #default="{ row }">
              <span class="num balance-cell" :class="{ 'text-danger': Number(row.balance) > 0, 'text-success': Number(row.balance) < 0 }">
                {{ fmtMoney(row.balance) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" class="detail-btn" @click.stop="openDetail(row)">明细</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </PageCard>

    <!-- 明细行序列抽屉 -->
    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="720px" append-to-body destroy-on-close>
      <div v-loading="detailLoading">
        <el-table :data="detailRows" border size="small" class="detail-table" empty-text="暂无明细">
          <el-table-column prop="date" label="日期" width="110" />
          <el-table-column prop="type" label="类型" width="100" />
          <el-table-column prop="no" label="单号" min-width="160" show-overflow-tooltip />
          <el-table-column label="发生金额" width="120" align="right">
            <template #default="{ row }">
              <span class="num" :class="Number(row.amount) < 0 ? 'text-danger' : ''">{{ fmtMoney(row.amount) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="已收/已付" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.settled) }}</span></template>
          </el-table-column>
          <el-table-column label="累计余额" width="120" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.balance) }}</span></template>
          </el-table-column>
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh, Download } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import { fmtMoney } from '@/utils/format'
import { downloadBlob } from '@/utils/download'
import {
  getReceivable,
  getCustomerReceivableDetails,
  getSupplierReceivableDetails,
  exportReport
} from '@/api/report'

/**
 * 应收应付报表页：客户应收 / 供应商应付两个 Tab，
 * 表格展示期初、单据金额、退货、已收/已付与余额；点击行在抽屉中展示明细行序列；支持导出。
 */
const loading = ref(false)
const exporting = ref(false)
const list = ref([])
const totalBalance = ref(0)

/** 查询条件 */
const query = reactive({
  type: 'customer',
  keyword: ''
})

/** 加载汇总 */
async function load() {
  loading.value = true
  try {
    const params = { type: query.type }
    if (query.keyword) params.keyword = query.keyword
    const data = await getReceivable(params)
    list.value = data.list || []
    totalBalance.value = data.totalBalance ?? 0
  } catch (e) {
    list.value = []
    totalBalance.value = 0
  } finally {
    loading.value = false
  }
}

/** 点击查询 */
function handleSearch() {
  load()
}

/** 重置关键字 */
function handleReset() {
  query.keyword = ''
  load()
}

/** Tab 切换：清空关键字并重新加载 */
function handleTabChange() {
  query.keyword = ''
  closeDetail()
  load()
}

/* ---------------- 明细抽屉 ---------------- */

const drawerVisible = ref(false)
const detailLoading = ref(false)
const detailRows = ref([])
const currentRow = ref(null)

/** 抽屉标题 */
const drawerTitle = computed(() => {
  const row = currentRow.value
  if (!row) return '明细'
  const prefix = query.type === 'customer' ? '客户应收明细' : '供应商应付明细'
  return `${prefix} - ${row.name || ''}`
})

/**
 * 打开明细抽屉：根据当前 Tab 调用客户/供应商明细接口。
 * @param {Object} row 应收/应付行
 */
async function openDetail(row) {
  if (!row) return
  currentRow.value = row
  detailRows.value = []
  drawerVisible.value = true
  detailLoading.value = true
  try {
    if (query.type === 'customer') {
      detailRows.value = (await getCustomerReceivableDetails(row.partnerId)) || []
    } else {
      detailRows.value = (await getSupplierReceivableDetails(row.partnerId)) || []
    }
  } catch (e) {
    detailRows.value = []
  } finally {
    detailLoading.value = false
  }
}

/** 关闭明细抽屉并清空数据 */
function closeDetail() {
  drawerVisible.value = false
  currentRow.value = null
  detailRows.value = []
}

/** 导出应收应付（按当前 Tab 的 type 导出） */
async function handleExport() {
  if (exporting.value) return
  exporting.value = true
  try {
    const params = { type: query.type }
    if (query.keyword) params.keyword = query.keyword
    const res = await exportReport('receivable', params)
    downloadBlob(res, query.type === 'customer' ? '客户应收.xlsx' : '供应商应付.xlsx')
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
.receivable-tabs {
  margin-bottom: 4px;
}

.receivable-summary {
  margin-bottom: 12px;
  color: var(--lr-text-secondary);
  font-size: 13px;
}

.receivable-summary strong {
  color: var(--lr-primary);
  font-size: 17px;
  margin-right: 12px;
}

.summary-tip {
  color: var(--lr-text-muted);
  margin-left: 8px;
}

.receivable-table :deep(.el-table__row) {
  cursor: pointer;
}
</style>
