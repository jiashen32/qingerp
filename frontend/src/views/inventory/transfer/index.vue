<template>
  <div class="page-container">
    <PageCard title="库存调拨">
      <template #extra>
        <el-button v-hasPerm="'inventory:transfer:add'" type="primary" :icon="Plus" @click="goCreate">新增调拨单</el-button>
      </template>

      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="仓库">
          <div style="width: 170px">
            <WarehouseSelect v-model="query.warehouseId" placeholder="全部仓库" />
          </div>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 120px">
            <el-option label="草稿" :value="0" />
            <el-option label="已生效" :value="1" />
            <el-option label="已作废" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model.trim="query.keyword" placeholder="调拨单号" clearable style="width: 180px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="调拨日期">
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
          <el-table-column label="调拨单号" width="170">
            <template #default="{ row }">
              <el-link type="primary" :underline="false" @click="goDetail(row)">{{ row.transferNo }}</el-link>
            </template>
          </el-table-column>
          <el-table-column label="调出仓 → 调入仓" min-width="200">
            <template #default="{ row }">{{ row.fromWarehouseName }} → {{ row.toWarehouseName }}</template>
          </el-table-column>
          <el-table-column prop="transferDate" label="调拨日期" width="110" />
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <StatusTag :status="row.status" :labels="{ 0: '草稿', 1: '已生效', 2: '已作废' }" />
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
          <el-table-column prop="createTime" label="创建时间" width="160" />
          <el-table-column label="操作" width="240" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="goDetail(row)">查看</el-button>
              <el-button
                v-if="userStore.hasPerm('inventory:transfer:edit')"
                link
                type="primary"
                size="small"
                :disabled="row.status !== 0"
                @click="goEdit(row)"
              >编辑</el-button>
              <el-button
                v-if="userStore.hasPerm('inventory:transfer:audit')"
                link
                type="primary"
                size="small"
                class="audit-btn"
                :disabled="row.status !== 0"
                @click="handleAudit(row)"
              >审核</el-button>
              <el-button
                v-if="userStore.hasPerm('inventory:transfer:void')"
                link
                type="warning"
                size="small"
                class="void-btn"
                :disabled="row.status !== 1"
                @click="handleVoid(row)"
              >作废</el-button>
              <el-button
                v-if="userStore.hasPerm('inventory:transfer:delete')"
                link
                type="danger"
                size="small"
                class="del-btn"
                :disabled="row.status !== 0"
                @click="handleDelete(row)"
              >删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />
      </div>
    </PageCard>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import WarehouseSelect from '@/components/WarehouseSelect.vue'
import { useUserStore } from '@/stores/user'
import { pageTransfers, deleteTransfer, auditTransfer, voidTransfer } from '@/api/inventory'

/**
 * 库存调拨单列表页：筛选分页、审核、作废、删除、跳转详情/表单。
 */
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const dateRange = ref([])

/** 查询条件 */
const query = reactive({
  warehouseId: null,
  status: null,
  keyword: '',
  beginDate: '',
  endDate: '',
  pageNum: 1,
  pageSize: 10
})

/** 加载调拨单分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.warehouseId === null || params.warehouseId === '') delete params.warehouseId
    if (params.status === null || params.status === '') delete params.status
    if (!params.keyword) delete params.keyword
    if (!params.beginDate) delete params.beginDate
    if (!params.endDate) delete params.endDate
    const data = await pageTransfers(params)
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
  query.warehouseId = null
  query.status = null
  query.keyword = ''
  query.beginDate = ''
  query.endDate = ''
  query.pageNum = 1
  dateRange.value = []
  load()
}

/** 跳转新增 */
function goCreate() {
  router.push('/inventory/transfer/create')
}

/** 跳转详情 */
function goDetail(row) {
  router.push(`/inventory/transfer/${row.id}`)
}

/** 跳转编辑 */
function goEdit(row) {
  router.push(`/inventory/transfer/${row.id}/edit`)
}

/**
 * 审核：二次确认后调用审核接口并刷新。
 * @param {Object} row 调拨单行
 */
async function handleAudit(row) {
  try {
    await ElMessageBox.confirm(`确定审核调拨单「${row.transferNo}」吗？调出仓将出库、调入仓将入库。`, '审核确认', {
      confirmButtonText: '确定审核',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await auditTransfer(row.id)
    ElMessage.success('审核成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 作废：二次确认后调用作废接口并刷新。
 * @param {Object} row 调拨单行
 */
async function handleVoid(row) {
  try {
    await ElMessageBox.confirm(`确定作废调拨单「${row.transferNo}」吗？库存将回退。`, '作废确认', {
      confirmButtonText: '确定作废',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await voidTransfer(row.id)
    ElMessage.success('作废成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 删除草稿：二次确认后调用删除接口并刷新。
 * @param {Object} row 调拨单行
 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除调拨单「${row.transferNo}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteTransfer(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

onMounted(load)
</script>
