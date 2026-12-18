<template>
  <div class="page-container">
    <PageCard title="操作日志">
      <template #extra>
        <el-button v-hasPerm="'system:operlog:clear'" type="danger" plain :icon="Delete" @click="handleClear">清空日志</el-button>
      </template>

      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="操作模块">
          <el-input v-model.trim="query.title" placeholder="操作标题" clearable style="width: 160px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="操作人">
          <el-input v-model.trim="query.operName" placeholder="操作人" clearable style="width: 140px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="结果">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
            <el-option label="成功" :value="0" />
            <el-option label="失败" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item label="操作时间">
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
          <el-table-column prop="title" label="操作模块" width="130" />
          <el-table-column prop="businessType" label="业务类型" width="100" />
          <el-table-column prop="operName" label="操作人" width="100" />
          <el-table-column prop="requestMethod" label="方法" width="70" align="center" />
          <el-table-column prop="operUrl" label="请求地址" min-width="180" show-overflow-tooltip />
          <el-table-column prop="operIp" label="IP" width="130" />
          <el-table-column label="结果" width="70" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === 0 ? 'success' : 'danger'" size="small">{{ row.status === 0 ? '成功' : '失败' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="耗时" width="80" align="right">
            <template #default="{ row }">{{ row.costTime ?? 0 }}ms</template>
          </el-table-column>
          <el-table-column label="操作时间" width="160">
            <template #default="{ row }">{{ fmtDateTime(row.operTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="80" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>
        <Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />
      </div>
    </PageCard>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="操作日志详情" size="560px" destroy-on-close>
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item label="操作模块">{{ detail.title }}</el-descriptions-item>
        <el-descriptions-item label="业务类型">{{ detail.businessType }}</el-descriptions-item>
        <el-descriptions-item label="操作人">{{ detail.operName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="请求方法">{{ detail.method }}</el-descriptions-item>
        <el-descriptions-item label="请求地址">{{ detail.requestMethod }} {{ detail.operUrl }}</el-descriptions-item>
        <el-descriptions-item label="IP">{{ detail.operIp || '—' }}</el-descriptions-item>
        <el-descriptions-item label="结果">
          <el-tag :type="detail.status === 0 ? 'success' : 'danger'" size="small">{{ detail.status === 0 ? '成功' : '失败' }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="耗时">{{ detail.costTime ?? 0 }}ms</el-descriptions-item>
        <el-descriptions-item label="操作时间">{{ fmtDateTime(detail.operTime) }}</el-descriptions-item>
        <el-descriptions-item label="请求参数">
          <pre class="log-pre">{{ prettyJson(detail.operParam) }}</pre>
        </el-descriptions-item>
        <el-descriptions-item label="返回结果">
          <pre class="log-pre">{{ prettyJson(detail.jsonResult) }}</pre>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.errorMsg" label="错误信息">
          <pre class="log-pre text-danger">{{ detail.errorMsg }}</pre>
        </el-descriptions-item>
      </el-descriptions>
    </el-drawer>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Delete } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import { fmtDateTime } from '@/utils/format'
import { pageOperLogs, clearOperLogs } from '@/api/system'

/**
 * 操作日志页：筛选、分页、详情抽屉（请求参数/返回结果）、清空。
 */
const loading = ref(false)
const list = ref([])
const total = ref(0)
const dateRange = ref([])

const query = reactive({
  title: '',
  operName: '',
  status: null,
  beginDate: '',
  endDate: '',
  pageNum: 1,
  pageSize: 10
})

/** 加载操作日志分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (!params.title) delete params.title
    if (!params.operName) delete params.operName
    if (params.status === null || params.status === '') delete params.status
    if (!params.beginDate) delete params.beginDate
    if (!params.endDate) delete params.endDate
    const data = await pageOperLogs(params)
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
  query.title = ''
  query.operName = ''
  query.status = null
  query.beginDate = ''
  query.endDate = ''
  query.pageNum = 1
  dateRange.value = []
  load()
}

/** 清空操作日志（二次确认） */
async function handleClear() {
  try {
    await ElMessageBox.confirm('确定清空全部操作日志吗？此操作不可恢复。', '清空日志', {
      confirmButtonText: '确定清空',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await clearOperLogs()
    ElMessage.success('日志已清空')
    query.pageNum = 1
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/* ---------------- 详情抽屉 ---------------- */

const detailVisible = ref(false)
const detail = ref(null)

/**
 * 打开详情抽屉。
 * @param {Object} row 日志行
 */
function openDetail(row) {
  detail.value = row
  detailVisible.value = true
}

/**
 * 美化 JSON 字符串展示（非法 JSON 原样返回）。
 * @param {string} text 原始文本
 * @returns {string} 格式化后的文本
 */
function prettyJson(text) {
  if (!text) return '—'
  try {
    return JSON.stringify(JSON.parse(text), null, 2)
  } catch (e) {
    return text
  }
}

onMounted(load)
</script>

<style scoped>
.log-pre {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
  font-size: 12px;
  max-height: 220px;
  overflow: auto;
}
</style>
