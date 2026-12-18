<template>
  <div class="page-container dashboard-page">
    <div v-if="loading && !data" class="dashboard-skeleton">
      <el-skeleton :rows="8" animated />
    </div>

    <el-empty v-else-if="!data" description="暂无看板数据或无权查看">
      <el-button type="primary" :loading="loading" @click="load">重新加载</el-button>
    </el-empty>

    <template v-else>
      <!-- 指标卡 -->
      <div class="stat-grid">
        <div class="stat-card" v-for="item in statCards" :key="item.key" :class="item.className" @click="onCardClick(item)">
          <div class="stat-label">{{ item.label }}</div>
          <div class="stat-value num" :class="item.tone">{{ item.value }}</div>
          <div v-if="item.hint" class="stat-hint">{{ item.hint }}</div>
        </div>
      </div>

      <!-- 图表区 -->
      <el-row :gutter="16" class="chart-row">
        <el-col :xs="24" :lg="15">
          <PageCard title="近 30 日销售 / 采购趋势">
            <template #extra>
              <el-button link type="primary" :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
            </template>
            <LineBarChart v-if="hasTrend" :option="trendOption" height="320px" />
            <el-empty v-else description="近 30 日暂无销售与采购数据" :image-size="80" />
          </PageCard>
        </el-col>
        <el-col :xs="24" :lg="9">
          <PageCard title="销售 Top5（近 30 日）">
            <BarChart v-if="hasTop" :option="topOption" height="320px" />
            <el-empty v-else description="近 30 日暂无销售数据" :image-size="80" />
          </PageCard>
        </el-col>
      </el-row>

      <!-- 最近单据 -->
      <PageCard title="最近单据" class="recent-card">
        <template #extra>
          <el-tag v-if="warningCount > 0" type="danger" effect="light" class="warning-tip" @click="goWarning">
            库存预警 {{ warningCount }} 项，去处理
          </el-tag>
        </template>
        <el-table :data="data.recentOrders || []" border size="small" empty-text="暂无单据" @row-click="onOrderRowClick">
          <el-table-column label="类型" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="row.type === 'sales' ? 'success' : 'primary'" size="small">
                {{ row.type === 'sales' ? '销售出库' : '采购入库' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="单号" width="170">
            <template #default="{ row }">
              <el-link type="primary" :underline="false" @click.stop="goOrder(row)">{{ row.no }}</el-link>
            </template>
          </el-table-column>
          <el-table-column prop="partnerName" label="往来单位" min-width="160" show-overflow-tooltip />
          <el-table-column label="金额" width="130" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.amount) }}</span></template>
          </el-table-column>
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <StatusTag :status="row.status" :biz="row.type === 'sales' ? 'sale' : 'purchase'" />
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="创建时间" width="170" />
        </el-table>
      </PageCard>
    </template>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import StatusTag from '@/components/StatusTag.vue'
import LineBarChart from '@/components/LineBarChart.vue'
import BarChart from '@/components/BarChart.vue'
import { fmtMoney } from '@/utils/format'
import { toTrendOption, toTopOption } from '@/utils/chartOption'
import { getDashboard } from '@/api/report'

/**
 * 经营看板页：9 项指标卡（今日/本月销售采购、本月毛利、库存总值、库存预警、应收、应付）、
 * 近 30 日销售/采购趋势图、销售 Top5 横向条形图、最近单据列表；预警卡点击跳转库存预警页，单据点击跳详情。
 */
const router = useRouter()

const loading = ref(false)
const data = ref(null)

/** 加载看板数据 */
async function load() {
  loading.value = true
  try {
    data.value = await getDashboard()
  } catch (e) {
    // 拦截器已提示；保留已有数据（首次加载失败显示空态）
  } finally {
    loading.value = false
  }
}

/** 库存预警数（Long 可能为 null） */
const warningCount = computed(() => Number(data.value?.warningCount ?? 0) || 0)

/** 指标卡配置（9 项，顺序与设计 §10.2 一致） */
const statCards = computed(() => {
  const d = data.value || {}
  return [
    { key: 'todaySales', label: '今日销售额', value: fmtMoney(d.todaySales), tone: 'primary' },
    { key: 'todayPurchase', label: '今日采购额', value: fmtMoney(d.todayPurchase) },
    { key: 'monthSales', label: '本月销售额', value: fmtMoney(d.monthSales), tone: 'primary', hint: '本月净额（含退货冲减）' },
    { key: 'monthPurchase', label: '本月采购额', value: fmtMoney(d.monthPurchase), hint: '本月净额（含退货冲减）' },
    { key: 'monthProfit', label: '本月毛利', value: fmtMoney(d.monthProfit), tone: Number(d.monthProfit) < 0 ? 'danger' : 'primary' },
    { key: 'stockValue', label: '库存总值', value: fmtMoney(d.stockValue) },
    {
      key: 'warningCount',
      label: '库存预警',
      value: `${warningCount.value} 项`,
      tone: warningCount.value > 0 ? 'danger' : 'success',
      className: 'warning-card',
      clickable: true,
      hint: '点击查看预警明细'
    },
    { key: 'receivableTotal', label: '应收余额', value: fmtMoney(d.receivableTotal) },
    { key: 'payableTotal', label: '应付余额', value: fmtMoney(d.payableTotal) }
  ]
})

/** 趋势是否有数据 */
const hasTrend = computed(() => Array.isArray(data.value?.trend) && data.value.trend.length > 0)

/** Top5 是否有数据 */
const hasTop = computed(() => Array.isArray(data.value?.topProducts) && data.value.topProducts.length > 0)

/** 趋势图 option */
const trendOption = computed(() => toTrendOption(data.value?.trend || []))

/** Top5 图 option */
const topOption = computed(() => toTopOption(data.value?.topProducts || []))

/**
 * 指标卡点击：预警卡跳转库存预警页。
 * @param {Object} item 指标卡配置
 */
function onCardClick(item) {
  if (item.key === 'warningCount') goWarning()
}

/** 跳转库存预警页 */
function goWarning() {
  router.push('/inventory/warning')
}

/**
 * 解析最近单据详情路由。
 * @param {Object} row 最近单据行
 * @returns {string} 路由路径
 */
function orderRoute(row) {
  return row.type === 'sales' ? `/sales/order/${row.id}` : `/purchase/order/${row.id}`
}

/**
 * 跳转单据详情。
 * @param {Object} row 最近单据行
 */
function goOrder(row) {
  if (!row || !row.id) return
  router.push(orderRoute(row))
}

/**
 * 行点击跳转单据详情。
 * @param {Object} row 最近单据行
 */
function onOrderRowClick(row) {
  goOrder(row)
}

onMounted(load)
</script>

<style scoped>
.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.stat-card {
  background: var(--lr-card-bg);
  border-radius: var(--lr-radius);
  box-shadow: var(--lr-shadow);
  padding: 16px 18px;
  border-left: 3px solid var(--lr-primary-light);
  transition: box-shadow 0.15s ease, transform 0.15s ease;
}

.stat-card.warning-card {
  border-left-color: var(--lr-danger);
  cursor: pointer;
}

.stat-card.warning-card:hover {
  box-shadow: 0 4px 12px rgba(15, 42, 42, 0.12);
  transform: translateY(-1px);
}

.stat-label {
  font-size: 13px;
  color: var(--lr-text-secondary);
  margin-bottom: 8px;
}

.stat-value {
  font-size: 22px;
  font-weight: 600;
  color: var(--lr-text);
  line-height: 1.2;
  word-break: break-all;
}

.stat-value.primary {
  color: var(--lr-primary);
}

.stat-value.danger {
  color: var(--lr-danger);
}

.stat-value.success {
  color: var(--lr-success);
}

.stat-hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--lr-text-muted);
}

.chart-row {
  margin-bottom: 16px;
}

.chart-row .el-col {
  margin-bottom: 16px;
}

.warning-tip {
  cursor: pointer;
}

.recent-card :deep(.el-table__row) {
  cursor: pointer;
}
</style>
