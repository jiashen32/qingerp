<template>
  <div class="page-container">
    <PageCard title="商品管理">
      <template #extra>
        <el-button v-hasPerm="'basic:product:add'" type="primary" :icon="Plus" @click="openCreate">新增商品</el-button>
        <el-button v-hasPerm="'basic:product:import'" :icon="Upload" @click="importVisible = true">导入</el-button>
        <el-button v-hasPerm="'basic:product:export'" :icon="Download" :loading="exporting" @click="handleExport">导出</el-button>
      </template>

      <!-- 搜索栏 -->
      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="商品关键字">
          <el-input
            v-model.trim="query.keyword"
            placeholder="商品名称/编码/条码"
            clearable
            style="width: 220px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="商品分类">
          <el-tree-select
            v-model="query.categoryId"
            :data="categoryTree"
            :props="{ label: 'name', children: 'children', value: 'id' }"
            node-key="id"
            check-strictly
            clearable
            placeholder="全部分类"
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" class="search-btn" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 列表 -->
      <div class="table-card">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="skuNo" label="商品编码" width="120" />
          <el-table-column label="图片" width="70" align="center">
            <template #default="{ row }">
              <el-avatar v-if="row.image" :size="36" shape="square" :src="row.image" />
              <span v-else class="text-muted">—</span>
            </template>
          </el-table-column>
          <el-table-column prop="name" label="商品名称" min-width="160" show-overflow-tooltip />
          <el-table-column prop="categoryName" label="分类" width="100" />
          <el-table-column prop="spec" label="规格" width="90" />
          <el-table-column prop="unit" label="单位" width="64" />
          <el-table-column prop="barcode" label="条码" width="140" />
          <el-table-column label="参考进价" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtPrice(row.purchasePrice) }}</span></template>
          </el-table-column>
          <el-table-column label="参考售价" width="100" align="right">
            <template #default="{ row }"><span class="num">{{ fmtPrice(row.salePrice) }}</span></template>
          </el-table-column>
          <el-table-column label="库存下限/上限" width="130" align="center">
            <template #default="{ row }">{{ fmtQty(row.minStock) }} / {{ fmtQty(row.maxStock) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="80" align="center">
            <template #default="{ row }">
              <el-switch
                v-model="row.status"
                :active-value="1"
                :inactive-value="0"
                :disabled="!userStore.hasPerm('basic:product:status')"
                @change="(val) => handleStatusChange(row, val)"
              />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" :disabled="!userStore.hasPerm('basic:product:edit')" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" size="small" class="del-btn" :disabled="!userStore.hasPerm('basic:product:delete')" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <Pagination
          v-model:page-num="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          @change="load"
        />
      </div>
    </PageCard>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑商品' : '新增商品'" width="680px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="商品编码" prop="skuNo">
              <el-input v-model.trim="form.skuNo" maxlength="50" placeholder="如 SKU001" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品名称" prop="name">
              <el-input v-model.trim="form.name" maxlength="100" placeholder="商品名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品分类" prop="categoryId">
              <el-tree-select
                v-model="form.categoryId"
                :data="categoryTree"
                :props="{ label: 'name', children: 'children', value: 'id' }"
                node-key="id"
                check-strictly
                clearable
                placeholder="选择分类"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规格" prop="spec">
              <el-input v-model.trim="form.spec" maxlength="100" placeholder="如 500ml" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="单位" prop="unit">
              <el-input v-model.trim="form.unit" maxlength="20" placeholder="如 瓶" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="条码" prop="barcode">
              <el-input v-model.trim="form.barcode" maxlength="64" placeholder="商品条码" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="参考进价" prop="purchasePrice">
              <el-input-number v-model="form.purchasePrice" :min="0" :precision="4" :step="0.5" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="参考售价" prop="salePrice">
              <el-input-number v-model="form.salePrice" :min="0" :precision="4" :step="0.5" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="库存下限" prop="minStock">
              <el-input-number v-model="form.minStock" :min="0" :precision="3" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="库存上限" prop="maxStock">
              <el-input-number v-model="form.maxStock" :min="0" :precision="3" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">启用</el-radio>
                <el-radio :value="0">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品图片">
              <el-upload
                :show-file-list="false"
                :http-request="handleUpload"
                accept="image/jpeg,image/png,image/gif,image/webp"
              >
                <el-avatar v-if="form.image" :size="64" shape="square" :src="form.image" />
                <el-button v-else :icon="Upload" size="small">上传图片</el-button>
              </el-upload>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" placeholder="备注" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 导入弹窗 -->
    <el-dialog v-model="importVisible" title="导入商品" width="520px" destroy-on-close>
      <el-upload
        drag
        :auto-upload="false"
        :limit="1"
        accept=".xlsx,.xls"
        :on-change="onImportFileChange"
        :on-remove="() => (importFile = null)"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">将 Excel 文件拖到此处，或<em>点击选择</em></div>
        <template #tip>
          <div class="el-upload__tip">支持 .xlsx / .xls，表头：商品编码*、商品名称*、分类名称、规格、单位、条码、参考进价、参考售价、库存下限、库存上限、备注</div>
        </template>
      </el-upload>
      <div v-if="importResult" class="import-result">
        <el-alert
          :type="importResult.failCount > 0 ? 'warning' : 'success'"
          :title="`导入完成：成功 ${importResult.successCount} 条，失败 ${importResult.failCount} 条`"
          :closable="false"
          show-icon
        />
        <el-table v-if="importResult.errors && importResult.errors.length" :data="importResult.errors" size="small" border style="margin-top: 12px" max-height="220">
          <el-table-column prop="row" label="行号" width="70" />
          <el-table-column prop="message" label="失败原因" />
        </el-table>
      </div>
      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button type="primary" :loading="importing" :disabled="!importFile" @click="submitImport">开始导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh, Upload, Download, UploadFilled } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import { useUserStore } from '@/stores/user'
import { fmtPrice, fmtQty } from '@/utils/format'
import {
  pageProducts,
  getCategoryTree,
  createProduct,
  updateProduct,
  deleteProduct,
  changeProductStatus,
  importProducts,
  exportProducts,
  uploadFile
} from '@/api/basic'
import { downloadBlob } from '@/utils/download'

/**
 * 商品管理页：搜索、分类筛选、分页、新增/编辑弹窗、图片上传、导入导出、启停。
 */
const userStore = useUserStore()

/** 列表与加载状态 */
const loading = ref(false)
const list = ref([])
const total = ref(0)
/** 分类树（用于筛选与表单） */
const categoryTree = ref([])

/** 查询条件 */
const query = reactive({
  keyword: '',
  categoryId: null,
  status: null,
  pageNum: 1,
  pageSize: 10
})

/** 新增/编辑弹窗状态 */
const dialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref(null)

/** 表单初始值 */
function emptyForm() {
  return {
    skuNo: '',
    name: '',
    categoryId: null,
    spec: '',
    unit: '',
    barcode: '',
    purchasePrice: 0,
    salePrice: 0,
    minStock: 0,
    maxStock: 0,
    image: '',
    status: 1,
    remark: ''
  }
}
const form = reactive(emptyForm())

/** 表单校验规则 */
const rules = {
  skuNo: [{ required: true, message: '请输入商品编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
  purchasePrice: [{ required: true, message: '请输入参考进价', trigger: 'blur' }],
  salePrice: [{ required: true, message: '请输入参考售价', trigger: 'blur' }],
  minStock: [{ required: true, message: '请输入库存下限', trigger: 'blur' }],
  maxStock: [
    { required: true, message: '请输入库存上限', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (Number(value) < Number(form.minStock)) callback(new Error('库存上限不能小于库存下限'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

/** 加载商品分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (!params.categoryId) delete params.categoryId
    if (params.status === null || params.status === '') delete params.status
    if (!params.keyword) delete params.keyword
    const data = await pageProducts(params)
    list.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

/** 加载分类树 */
async function loadCategories() {
  try {
    categoryTree.value = await getCategoryTree()
  } catch (e) {
    // 拦截器已提示
  }
}

/** 搜索：回到第 1 页 */
function handleSearch() {
  query.pageNum = 1
  load()
}

/** 重置查询条件 */
function handleReset() {
  query.keyword = ''
  query.categoryId = null
  query.status = null
  query.pageNum = 1
  load()
}

/** 打开新增弹窗 */
function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

/** 打开编辑弹窗 */
function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, emptyForm(), {
    skuNo: row.skuNo,
    name: row.name,
    categoryId: row.categoryId ?? null,
    spec: row.spec || '',
    unit: row.unit || '',
    barcode: row.barcode || '',
    purchasePrice: Number(row.purchasePrice ?? 0),
    salePrice: Number(row.salePrice ?? 0),
    minStock: Number(row.minStock ?? 0),
    maxStock: Number(row.maxStock ?? 0),
    image: row.image || '',
    status: row.status ?? 1,
    remark: row.remark || ''
  })
  dialogVisible.value = true
}

/** 自定义图片上传 */
async function handleUpload(options) {
  try {
    const res = await uploadFile(options.file)
    form.image = res.url
    ElMessage.success('图片上传成功')
  } catch (e) {
    // 拦截器已提示
  }
}

/** 提交新增/编辑 */
async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  saving.value = true
  try {
    const payload = {
      ...form,
      categoryId: form.categoryId || null,
      image: form.image || null
    }
    if (editingId.value) {
      await updateProduct(editingId.value, payload)
      ElMessage.success('修改成功')
    } else {
      await createProduct(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

/** 删除商品（需二次确认） */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除商品「${row.name}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteProduct(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/** 启停切换 */
async function handleStatusChange(row, val) {
  try {
    await changeProductStatus(row.id, val)
    ElMessage.success(val === 1 ? '已启用' : '已停用')
  } catch (e) {
    row.status = val === 1 ? 0 : 1
  }
}

/* ---------------- 导入导出 ---------------- */

const exporting = ref(false)
const importVisible = ref(false)
const importing = ref(false)
const importFile = ref(null)
const importResult = ref(null)

/** 导出商品 Excel */
async function handleExport() {
  exporting.value = true
  try {
    const res = await exportProducts()
    downloadBlob(res, '商品列表.xlsx')
  } catch (e) {
    // 拦截器已提示
  } finally {
    exporting.value = false
  }
}

/** 选择导入文件 */
function onImportFileChange(file) {
  importFile.value = file.raw
  importResult.value = null
}

/** 执行导入 */
async function submitImport() {
  if (!importFile.value) return
  importing.value = true
  try {
    importResult.value = await importProducts(importFile.value)
    ElMessage.success('导入处理完成')
    await load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    importing.value = false
  }
}

onMounted(() => {
  loadCategories()
  load()
})
</script>

<style scoped>
.import-result {
  margin-top: 16px;
}
</style>
