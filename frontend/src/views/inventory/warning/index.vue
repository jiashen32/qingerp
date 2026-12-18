<template>
  <div class="page-container">
    <PageCard title="库存预警">
      <el-tabs v-model="query.type" class="warn-tabs" @tab-change="handleTabChange">
        <el-tab-pane label="缺货预警" name="low" />
        <el-tab-pane label="积压预警" name="high" />
        <el-tab-pane label="全部预警" name="all" />
      </el-tabs>

      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="仓库">
          <div style="width: 170px">
            <WarehouseSelect v-model="query.warehouseId" placeholder="全部仓库" />
          </div>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input
            v-model.trim="query.keyword"
            placeholder="商品名称/编码"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" class="search-btn" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="table-card">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="warehouseName" label="仓库" width="120" />
          <el-table-column prop="skuNo" label="商品编码" width="120" />
          <el-table-column prop="productName" label="商品名称" min-width="160" show-overflow-tooltip />
          <el-table-column prop="spec" label="规格" width="110" />
          <el-table-column prop="unit" label="单位" width="60" />
          <el-table-column label="当前库存" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.quantity) }}</span></template>
          </el-table-column>
          <el-table-column label="库存下限" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.minStock) }}</span></template>
          </el-table-column>
          <el-table-column label="库存上限" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.maxStock) }}</span></template>
          </el-table-column>
          <el-table-column label="预警类型" width="90" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.type === 'low'" type="danger" size="small">缺货</el-tag>
              <el-tag v-else-if="row.type === 'high'" type="warning" size="small">积压</el-tag>
              <el-tag v-else type="info" size="small">{{ row.type }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="建议补货量" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtQty(row.suggestQty) }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="goFlow(row)">查看流水</el-button>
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
import { Search, Refresh } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import WarehouseSelect from '@/components/WarehouseSelect.vue'
import { fmtQty } from '@/utils/format'
import { pageWarnings } from '@/api/inventory'

/**
 * 库存预警页：按缺货/积压/全部 Tab 与仓库、关键字筛选分页查询预警商品，
 * 展示当前库存、上下限与建议补货量，可跳转查看该商品库存流水。
 */
const router = useRouter()

const loading = ref(false)
const list = ref([])
const total = ref(0)

/** 查询条件 */
const query = reactive({
  type: 'low',
  warehouseId: null,
  keyword: '',
  pageNum: 1,
  pageSize: 10
})

/** 加载预警分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.warehouseId === null || params.warehouseId === '') delete params.warehouseId
    if (!params.keyword) delete params.keyword
    const data = await pageWarnings(params)
    list.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

/** 搜索 */
function handleSearch() {
  query.pageNum = 1
  load()
}

/** 重置查询（保留当前 Tab） */
function handleReset() {
  query.warehouseId = null
  query.keyword = ''
  query.pageNum = 1
  load()
}

/** Tab 切换：回到第 1 页重新查询 */
function handleTabChange() {
  query.pageNum = 1
  load()
}

/**
 * 跳转该商品在该仓库的库存流水。
 * @param {Object} row 预警行
 */
function goFlow(row) {
  router.push({ path: '/inventory/flow', query: { productId: row.productId, warehouseId: row.warehouseId } })
}

onMounted(load)
</script>

<style scoped>
.warn-tabs {
  margin-bottom: 6px;
}
</style>
