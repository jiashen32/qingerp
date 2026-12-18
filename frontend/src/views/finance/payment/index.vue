<template>
  <div class="page-container">
    <PageCard title="收付款记录">
      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="类型">
          <el-select v-model="query.type" placeholder="全部" clearable style="width: 120px">
            <el-option label="收款" :value="1" />
            <el-option label="付款" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model.trim="query.keyword" placeholder="单号/往来单位" clearable style="width: 200px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="日期">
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
          <el-table-column prop="paymentNo" label="单号" width="160" />
          <el-table-column label="类型" width="80" align="center">
            <template #default="{ row }">
              <el-tag :type="row.type === 1 ? 'success' : 'warning'" size="small">{{ row.typeName || (row.type === 1 ? '收款' : '付款') }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="sourceOrderNo" label="关联单号" width="160" />
          <el-table-column prop="partnerName" label="往来单位" min-width="150" show-overflow-tooltip />
          <el-table-column label="金额" width="120" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.amount) }}</span></template>
          </el-table-column>
          <el-table-column prop="payDate" label="日期" width="110" />
          <el-table-column prop="methodName" label="方式" width="100" />
          <el-table-column prop="createByName" label="经办人" width="100" />
          <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
          <el-table-column prop="createTime" label="创建时间" width="160" />
          <el-table-column label="操作" width="80" fixed="right">
            <template #default="{ row }">
              <el-button v-hasPerm="'finance:payment:query'" link type="primary" size="small" @click="openDetail(row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>

        <Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />
      </div>
    </PageCard>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="收付款详情" size="480px" destroy-on-close>
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item label="单号">{{ detail.paymentNo }}</el-descriptions-item>
        <el-descriptions-item label="类型">
          <el-tag :type="detail.type === 1 ? 'success' : 'warning'" size="small">{{ detail.typeName || (detail.type === 1 ? '收款' : '付款') }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="关联单号">{{ detail.sourceOrderNo || '—' }}</el-descriptions-item>
        <el-descriptions-item label="往来单位">{{ detail.partnerName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="金额">{{ fmtMoney(detail.amount) }}</el-descriptions-item>
        <el-descriptions-item label="日期">{{ detail.payDate || '—' }}</el-descriptions-item>
        <el-descriptions-item label="方式">{{ detail.methodName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="经办人">{{ detail.createByName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="备注">{{ detail.remark || '—' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.createTime || '—' }}</el-descriptions-item>
      </el-descriptions>
    </el-drawer>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import { fmtMoney } from '@/utils/format'
import { pagePayments, getPayment } from '@/api/finance'

/**
 * 收付款记录页：类型/关键字/日期筛选、分页、详情抽屉。
 * 数据范围由后端按角色强制过滤（SALES 仅收款、PURCHASER 仅付款）。
 */
const loading = ref(false)
const list = ref([])
const total = ref(0)
const dateRange = ref([])

/** 查询条件 */
const query = reactive({
  type: null,
  keyword: '',
  beginDate: '',
  endDate: '',
  pageNum: 1,
  pageSize: 10
})

/** 加载分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.type === null || params.type === '') delete params.type
    if (!params.keyword) delete params.keyword
    if (!params.beginDate) delete params.beginDate
    if (!params.endDate) delete params.endDate
    const data = await pagePayments(params)
    list.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

/** 搜索 */
function handleSearch() {
  query.beginDate = dateRange.value && dateRange.value[0] ? dateRange.value[0] : ''
  query.endDate = dateRange.value && dateRange.value[1] ? dateRange.value[1] : ''
  query.pageNum = 1
  load()
}

/** 重置查询 */
function handleReset() {
  query.type = null
  query.keyword = ''
  query.beginDate = ''
  query.endDate = ''
  query.pageNum = 1
  dateRange.value = []
  load()
}

/* ---------------- 详情 ---------------- */

const detailVisible = ref(false)
const detail = ref(null)

/**
 * 打开详情抽屉（调用详情接口获取最新数据）。
 * @param {Object} row 列表行
 */
async function openDetail(row) {
  detail.value = row
  detailVisible.value = true
  try {
    detail.value = await getPayment(row.id)
  } catch (e) {
    // 保留列表行数据兜底展示
  }
}

onMounted(load)
</script>
