<template>
  <div class="page-container">
    <PageCard title="登录日志">
      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="用户名">
          <el-input v-model.trim="query.username" placeholder="用户名" clearable style="width: 160px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="结果">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
            <el-option label="成功" :value="0" />
            <el-option label="失败" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item label="登录时间">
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
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="table-card">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="username" label="用户名" width="130" />
          <el-table-column prop="ip" label="IP 地址" width="140" />
          <el-table-column prop="userAgent" label="User-Agent" min-width="240" show-overflow-tooltip />
          <el-table-column label="结果" width="80" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === 0 ? 'success' : 'danger'" size="small">{{ row.status === 0 ? '成功' : '失败' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="msg" label="消息" min-width="160" show-overflow-tooltip />
          <el-table-column label="登录时间" width="160">
            <template #default="{ row }">{{ fmtDateTime(row.loginTime) }}</template>
          </el-table-column>
        </el-table>
        <Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />
      </div>
    </PageCard>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import { fmtDateTime } from '@/utils/format'
import { pageLoginLogs } from '@/api/system'

/**
 * 登录日志页：按用户名/结果/时间筛选，分页展示。
 */
const loading = ref(false)
const list = ref([])
const total = ref(0)
const dateRange = ref([])

const query = reactive({
  username: '',
  status: null,
  beginDate: '',
  endDate: '',
  pageNum: 1,
  pageSize: 10
})

/** 加载登录日志分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (!params.username) delete params.username
    if (params.status === null || params.status === '') delete params.status
    if (!params.beginDate) delete params.beginDate
    if (!params.endDate) delete params.endDate
    const data = await pageLoginLogs(params)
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

/** 重置查询条件 */
function handleReset() {
  query.username = ''
  query.status = null
  query.beginDate = ''
  query.endDate = ''
  query.pageNum = 1
  dateRange.value = []
  load()
}

onMounted(load)
</script>
