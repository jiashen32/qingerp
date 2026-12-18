<template>
  <div class="page-container">
    <PageCard title="销售出库">
      <template #extra>
        <el-button v-hasPerm="'sales:order:add'" type="primary" :icon="Plus" @click="goCreate">新增销售出库单</el-button>
      </template>

      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px">
            <el-option label="草稿" :value="0" />
            <el-option label="已出库" :value="1" />
            <el-option label="已作废" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model.trim="query.keyword" placeholder="单号/客户" clearable style="width: 200px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="单据日期">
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
          <el-table-column label="单据编号" width="160">
            <template #default="{ row }">
              <el-link type="primary" :underline="false" @click="goDetail(row)">{{ row.orderNo }}</el-link>
            </template>
          </el-table-column>
          <el-table-column prop="orderDate" label="单据日期" width="110" />
          <el-table-column prop="customerName" label="客户" min-width="150" show-overflow-tooltip />
          <el-table-column prop="warehouseName" label="出库仓库" width="110" />
          <el-table-column label="总数量" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.totalQty) }}</span></template>
          </el-table-column>
          <el-table-column label="总金额" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.totalAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="已收金额" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.receivedAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }"><StatusTag :status="row.status" biz="sale" /></template>
          </el-table-column>
          <el-table-column prop="salespersonName" label="业务员" width="100" />
          <el-table-column prop="createTime" label="创建时间" width="160" />
          <el-table-column label="操作" width="260" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="goDetail(row)">查看</el-button>
              <el-button
                v-if="userStore.hasPerm('sales:order:edit')"
                link
                type="primary"
                size="small"
                :disabled="row.status !== 0"
                @click="goEdit(row)"
              >编辑</el-button>
              <el-button
                v-if="userStore.hasPerm('sales:order:audit')"
                link
                type="primary"
                size="small"
                class="audit-btn"
                :disabled="row.status !== 0"
                @click="handleAudit(row)"
              >审核</el-button>
              <el-button
                v-if="userStore.hasPerm('sales:order:receipt')"
                link
                type="success"
                size="small"
                class="receipt-btn"
                :disabled="row.status !== 1 || unreceivedOf(row) <= 0"
                @click="openReceipt(row)"
              >收款</el-button>
              <el-button
                v-if="userStore.hasPerm('sales:order:void')"
                link
                type="warning"
                size="small"
                class="void-btn"
                :disabled="row.status !== 1"
                @click="handleVoid(row)"
              >作废</el-button>
              <el-button
                v-if="userStore.hasPerm('sales:order:delete')"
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

    <!-- 收款弹窗 -->
    <PayDialog
      v-model="receiptVisible"
      type="receipt"
      :order-id="receiptTarget?.id"
      :order-no="receiptTarget?.orderNo"
      :max-amount="receiptTarget ? unreceivedOf(receiptTarget) : 0"
      :submit-fn="(payload) => receiptSalOrder(receiptTarget.id, payload)"
      @success="load"
    />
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
import PayDialog from '@/components/PayDialog.vue'
import { useUserStore } from '@/stores/user'
import { fmtMoney, fmtQty } from '@/utils/format'
import {
  pageSalOrders,
  auditSalOrder,
  voidSalOrder,
  deleteSalOrder,
  receiptSalOrder
} from '@/api/sales'

/**
 * 销售出库单列表页：筛选、分页、审核、收款、作废、删除、跳转详情/表单。
 */
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const dateRange = ref([])

/** 查询条件 */
const query = reactive({
  status: null,
  keyword: '',
  beginDate: '',
  endDate: '',
  pageNum: 1,
  pageSize: 10
})

/** 未收金额 = 总金额 − 已收金额 */
function unreceivedOf(row) {
  const totalAmt = Number(row.totalAmount ?? 0)
  const received = Number(row.receivedAmount ?? 0)
  return Math.max(0, Math.round((totalAmt - received) * 100) / 100)
}

/** 加载销售单分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.status === null || params.status === '') delete params.status
    if (!params.keyword) delete params.keyword
    if (!params.beginDate) delete params.beginDate
    if (!params.endDate) delete params.endDate
    const data = await pageSalOrders(params)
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
  router.push('/sales/order/create')
}

/** 跳转详情 */
function goDetail(row) {
  router.push(`/sales/order/${row.id}`)
}

/** 跳转编辑 */
function goEdit(row) {
  router.push(`/sales/order/${row.id}/edit`)
}

/**
 * 审核：二次确认后调用审核接口并刷新。
 * @param {Object} row 销售单行
 */
async function handleAudit(row) {
  try {
    await ElMessageBox.confirm(`确定审核销售出库单「${row.orderNo}」吗？审核后将立即扣减库存并回填成本。`, '审核确认', {
      confirmButtonText: '确定审核',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await auditSalOrder(row.id)
    ElMessage.success('审核成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 作废：二次确认后调用作废接口并刷新。
 * @param {Object} row 销售单行
 */
async function handleVoid(row) {
  try {
    await ElMessageBox.confirm(`确定作废销售出库单「${row.orderNo}」吗？库存将回补。`, '作废确认', {
      confirmButtonText: '确定作废',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await voidSalOrder(row.id)
    ElMessage.success('作废成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 删除草稿：二次确认后调用删除接口并刷新。
 * @param {Object} row 销售单行
 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除销售出库单「${row.orderNo}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteSalOrder(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/* ---------------- 收款 ---------------- */

const receiptVisible = ref(false)
const receiptTarget = ref(null)

/**
 * 打开收款弹窗。
 * @param {Object} row 销售单行
 */
function openReceipt(row) {
  receiptTarget.value = row
  receiptVisible.value = true
}

onMounted(load)
</script>
