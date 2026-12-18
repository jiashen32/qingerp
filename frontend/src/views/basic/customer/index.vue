<template>
  <div class="page-container">
    <PageCard title="客户管理">
      <template #extra>
        <el-button v-hasPerm="'basic:customer:add'" type="primary" :icon="Plus" @click="openCreate">新增客户</el-button>
      </template>

      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input v-model.trim="query.keyword" placeholder="客户名称/编码" clearable style="width: 220px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="table-card">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="code" label="客户编码" width="110" />
          <el-table-column prop="name" label="客户名称" min-width="160" show-overflow-tooltip />
          <el-table-column prop="contact" label="联系人" width="90" />
          <el-table-column prop="phone" label="联系电话" width="120" />
          <el-table-column prop="address" label="地址" min-width="160" show-overflow-tooltip />
          <el-table-column label="信用额度" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.creditLimit) }}</span></template>
          </el-table-column>
          <el-table-column label="期初应收" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ fmtMoney(row.initReceivable) }}</span></template>
          </el-table-column>
          <el-table-column label="状态" width="80" align="center">
            <template #default="{ row }">
              <el-switch
                v-model="row.status"
                :active-value="1"
                :inactive-value="0"
                :disabled="!userStore.hasPerm('basic:customer:status')"
                @change="(val) => handleStatusChange(row, val)"
              />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" :disabled="!userStore.hasPerm('basic:customer:edit')" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" size="small" :disabled="!userStore.hasPerm('basic:customer:delete')" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />
      </div>
    </PageCard>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑客户' : '新增客户'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="客户编码" prop="code">
              <el-input v-model.trim="form.code" maxlength="50" placeholder="如 C001" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="客户名称" prop="name">
              <el-input v-model.trim="form.name" maxlength="100" placeholder="客户名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人" prop="contact">
              <el-input v-model.trim="form.contact" maxlength="50" placeholder="联系人" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="phone">
              <el-input v-model.trim="form.phone" maxlength="20" placeholder="联系电话" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="地址" prop="address">
              <el-input v-model.trim="form.address" maxlength="255" placeholder="地址" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="信用额度" prop="creditLimit">
              <el-input-number v-model="form.creditLimit" :min="0" :precision="2" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="期初应收" prop="initReceivable">
              <el-input-number v-model="form.initReceivable" :min="0" :precision="2" controls-position="right" style="width: 100%" />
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
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import Pagination from '@/components/Pagination.vue'
import { useUserStore } from '@/stores/user'
import { fmtMoney } from '@/utils/format'
import {
  pageCustomers,
  createCustomer,
  updateCustomer,
  deleteCustomer,
  changeCustomerStatus
} from '@/api/basic'

/**
 * 客户管理页：分页列表、关键字/状态筛选、新增/编辑（含信用额度与期初应收）、删除、启停。
 */
const userStore = useUserStore()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ keyword: '', status: null, pageNum: 1, pageSize: 10 })

const dialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref(null)

/** 表单初始值 */
function emptyForm() {
  return {
    code: '',
    name: '',
    contact: '',
    phone: '',
    address: '',
    creditLimit: 0,
    initReceivable: 0,
    status: 1,
    remark: ''
  }
}
const form = reactive(emptyForm())

/** 校验规则 */
const rules = {
  code: [{ required: true, message: '请输入客户编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入客户名称', trigger: 'blur' }]
}

/** 加载客户分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (!params.keyword) delete params.keyword
    if (params.status === null || params.status === '') delete params.status
    const data = await pageCustomers(params)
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

/** 重置查询 */
function handleReset() {
  query.keyword = ''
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

/**
 * 打开编辑弹窗。
 * @param {Object} row 客户行
 */
function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, emptyForm(), {
    code: row.code,
    name: row.name,
    contact: row.contact || '',
    phone: row.phone || '',
    address: row.address || '',
    creditLimit: Number(row.creditLimit ?? 0),
    initReceivable: Number(row.initReceivable ?? 0),
    status: row.status ?? 1,
    remark: row.remark || ''
  })
  dialogVisible.value = true
}

/** 提交保存 */
async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await updateCustomer(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createCustomer({ ...form })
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

/**
 * 删除客户（二次确认）。
 * @param {Object} row 客户行
 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除客户「${row.name}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteCustomer(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 启停切换。
 * @param {Object} row 客户行
 * @param {number} val 新状态
 */
async function handleStatusChange(row, val) {
  try {
    await changeCustomerStatus(row.id, val)
    ElMessage.success(val === 1 ? '已启用' : '已停用')
  } catch (e) {
    row.status = val === 1 ? 0 : 1
  }
}

onMounted(load)
</script>
