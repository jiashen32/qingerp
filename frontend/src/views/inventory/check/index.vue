<template>
  <div class="page-container">
    <PageCard title="库存盘点">
      <template #extra>
        <el-button v-hasPerm="'inventory:check:add'" type="primary" :icon="Plus" @click="openCreate">新建盘点单</el-button>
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
            <el-option label="已审核" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model.trim="query.keyword" placeholder="盘点单号" clearable style="width: 180px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="盘点日期">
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
          <el-table-column label="盘点单号" width="170">
            <template #default="{ row }">
              <el-link type="primary" :underline="false" @click="goDetail(row)">{{ row.checkNo }}</el-link>
            </template>
          </el-table-column>
          <el-table-column prop="warehouseName" label="仓库" width="120" />
          <el-table-column prop="checkDate" label="盘点日期" width="110" />
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <StatusTag :status="row.status" :labels="{ 0: '草稿', 1: '已审核' }" />
            </template>
          </el-table-column>
          <el-table-column prop="itemCount" label="明细行数" width="90" align="right" />
          <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
          <el-table-column prop="createTime" label="创建时间" width="160" />
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="goDetail(row)">查看</el-button>
              <el-button
                v-if="userStore.hasPerm('inventory:check:delete')"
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

    <!-- 新建盘点弹窗 -->
    <el-dialog v-model="createVisible" title="新建盘点单" width="460px" destroy-on-close>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="系统将按所选仓库当前库存 > 0 的商品生成盘点快照，同一仓库同时只能存在一张未完成的盘点单。"
        style="margin-bottom: 14px"
      />
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="80px">
        <el-form-item label="盘点仓库" prop="warehouseId">
          <WarehouseSelect v-model="createForm.warehouseId" placeholder="请选择仓库" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="createForm.remark" type="textarea" :rows="2" maxlength="255" placeholder="备注" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" class="create-submit-btn" :loading="creating" @click="handleCreate">创建并开始盘点</el-button>
      </template>
    </el-dialog>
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
import { pageChecks, createCheck, deleteCheck } from '@/api/inventory'

/**
 * 盘点单列表页：筛选分页、新建盘点（选仓库生成快照）、删除草稿、进入详情录入实盘数。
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

/** 加载盘点单分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.warehouseId === null || params.warehouseId === '') delete params.warehouseId
    if (params.status === null || params.status === '') delete params.status
    if (!params.keyword) delete params.keyword
    if (!params.beginDate) delete params.beginDate
    if (!params.endDate) delete params.endDate
    const data = await pageChecks(params)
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

/** 跳转详情 */
function goDetail(row) {
  router.push(`/inventory/check/${row.id}`)
}

/**
 * 删除盘点草稿：二次确认后调用删除接口并刷新。
 * @param {Object} row 盘点单行
 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除盘点草稿「${row.checkNo}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteCheck(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/* ---------------- 新建盘点 ---------------- */

const createVisible = ref(false)
const creating = ref(false)
const createFormRef = ref(null)
const createForm = reactive({ warehouseId: null, remark: '' })
const createRules = {
  warehouseId: [{ required: true, message: '请选择盘点仓库', trigger: 'change' }]
}

/** 打开新建盘点弹窗 */
function openCreate() {
  createForm.warehouseId = null
  createForm.remark = ''
  createVisible.value = true
}

/** 创建盘点单并跳转详情 */
async function handleCreate() {
  if (!createFormRef.value || creating.value) return
  try {
    await createFormRef.value.validate()
  } catch (e) {
    return
  }
  creating.value = true
  try {
    const id = await createCheck({
      warehouseId: createForm.warehouseId,
      remark: createForm.remark || null
    })
    ElMessage.success('盘点单创建成功')
    createVisible.value = false
    router.push(`/inventory/check/${id}`)
  } catch (e) {
    // 拦截器已提示（如同一仓库已有未完成盘点单）
  } finally {
    creating.value = false
  }
}

onMounted(load)
</script>
