<template>
  <div class="page-container">
    <PageCard title="仓库管理">
      <template #extra>
        <el-button v-hasPerm="'basic:warehouse:add'" type="primary" :icon="Plus" @click="openCreate">新增仓库</el-button>
      </template>

      <div class="table-card">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="code" label="仓库编码" width="110" />
          <el-table-column prop="name" label="仓库名称" min-width="150">
            <template #default="{ row }">
              <span>{{ row.name }}</span>
              <el-tag v-if="row.isDefault === 1" size="small" type="success" style="margin-left: 8px">默认</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="manager" label="负责人" width="100" />
          <el-table-column prop="phone" label="联系电话" width="130" />
          <el-table-column prop="address" label="地址" min-width="180" show-overflow-tooltip />
          <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
          <el-table-column label="状态" width="80" align="center">
            <template #default="{ row }">
              <el-switch
                v-model="row.status"
                :active-value="1"
                :inactive-value="0"
                :disabled="!userStore.hasPerm('basic:warehouse:status')"
                @change="(val) => handleStatusChange(row, val)"
              />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" :disabled="!userStore.hasPerm('basic:warehouse:edit')" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" size="small" :disabled="!userStore.hasPerm('basic:warehouse:delete')" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </PageCard>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑仓库' : '新增仓库'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="仓库编码" prop="code">
          <el-input v-model.trim="form.code" maxlength="50" placeholder="如 WH003" />
        </el-form-item>
        <el-form-item label="仓库名称" prop="name">
          <el-input v-model.trim="form.name" maxlength="100" placeholder="仓库名称" />
        </el-form-item>
        <el-form-item label="负责人" prop="manager">
          <el-input v-model.trim="form.manager" maxlength="50" placeholder="负责人" />
        </el-form-item>
        <el-form-item label="联系电话" prop="phone">
          <el-input v-model.trim="form.phone" maxlength="20" placeholder="联系电话" />
        </el-form-item>
        <el-form-item label="地址" prop="address">
          <el-input v-model.trim="form.address" maxlength="255" placeholder="地址" />
        </el-form-item>
        <el-form-item label="是否默认" prop="isDefault">
          <el-switch v-model="form.isDefault" :active-value="1" :inactive-value="0" active-text="默认仓库" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" placeholder="备注" />
        </el-form-item>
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
import { Plus } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import { useUserStore } from '@/stores/user'
import {
  pageWarehouses,
  createWarehouse,
  updateWarehouse,
  deleteWarehouse,
  changeWarehouseStatus
} from '@/api/basic'
/**
 * 仓库管理页：列表（默认标记）、新增/编辑、删除、启停。
 * 后端 GET /basic/warehouses 直接返回全量列表（非分页），此处按列表渲染。
 */
const userStore = useUserStore()

const loading = ref(false)
const list = ref([])

const dialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref(null)

/** 表单初始值 */
function emptyForm() {
  return {
    code: '',
    name: '',
    manager: '',
    phone: '',
    address: '',
    isDefault: 0,
    status: 1,
    remark: ''
  }
}
const form = reactive(emptyForm())

/** 校验规则 */
const rules = {
  code: [{ required: true, message: '请输入仓库编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入仓库名称', trigger: 'blur' }]
}

/** 加载仓库列表 */
async function load() {
  loading.value = true
  try {
    // 后端仓库列表接口返回 List<WarehouseVO>；兼容分页结构
    const data = await pageWarehouses({ pageNum: 1, pageSize: 100 })
    list.value = Array.isArray(data) ? data : (data && data.list) || []
  } finally {
    loading.value = false
  }
}

/** 打开新增弹窗 */
function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

/**
 * 打开编辑弹窗。
 * @param {Object} row 仓库行
 */
function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, emptyForm(), {
    code: row.code,
    name: row.name,
    manager: row.manager || '',
    phone: row.phone || '',
    address: row.address || '',
    isDefault: row.isDefault ?? 0,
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
      await updateWarehouse(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createWarehouse({ ...form })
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
 * 删除仓库（二次确认）。
 * @param {Object} row 仓库行
 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除仓库「${row.name}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteWarehouse(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 启停切换。
 * @param {Object} row 仓库行
 * @param {number} val 新状态
 */
async function handleStatusChange(row, val) {
  try {
    await changeWarehouseStatus(row.id, val)
    ElMessage.success(val === 1 ? '已启用' : '已停用')
  } catch (e) {
    row.status = val === 1 ? 0 : 1
  }
}

onMounted(load)
</script>
