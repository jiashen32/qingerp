<template>
  <div class="page-container">
    <PageCard title="用户管理">
      <template #extra>
        <el-button v-hasPerm="'system:user:add'" type="primary" :icon="Plus" @click="openCreate">新增用户</el-button>
      </template>

      <el-form :inline="true" :model="query" class="search-bar" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input v-model.trim="query.keyword" placeholder="用户名/昵称/手机号" clearable style="width: 200px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="query.roleId" placeholder="全部角色" clearable style="width: 150px">
            <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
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
          <el-table-column prop="username" label="用户名" width="120" />
          <el-table-column prop="nickname" label="昵称" min-width="120" />
          <el-table-column prop="phone" label="手机号" width="130" />
          <el-table-column prop="email" label="邮箱" min-width="160" show-overflow-tooltip />
          <el-table-column label="角色" min-width="160">
            <template #default="{ row }">
              <el-tag v-for="(name, idx) in row.roleNames || []" :key="idx" size="small" class="role-tag">{{ name }}</el-tag>
              <span v-if="!(row.roleNames && row.roleNames.length)" class="text-muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="最近登录" width="160">
            <template #default="{ row }">{{ fmtDateTime(row.lastLoginTime) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <span class="status-switch">
                <el-switch
                  v-model="row.status"
                  :active-value="1"
                  :inactive-value="0"
                  :disabled="!userStore.hasPerm('system:user:status') || row.id === 1"
                  @change="(val) => handleStatusChange(row, val)"
                />
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="290" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" :disabled="!userStore.hasPerm('system:user:edit')" @click="openEdit(row)">编辑</el-button>
              <el-button link type="primary" size="small" :disabled="!userStore.hasPerm('system:user:role') || row.id === 1" @click="openRoles(row)">分配角色</el-button>
              <el-button link type="warning" size="small" :disabled="!userStore.hasPerm('system:user:resetPwd')" @click="handleResetPassword(row)">重置密码</el-button>
              <el-button link type="danger" size="small" :disabled="!userStore.hasPerm('system:user:delete') || row.id === 1" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <Pagination v-model:page-num="query.pageNum" v-model:page-size="query.pageSize" :total="total" @change="load" />
      </div>
    </PageCard>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑用户' : '新增用户'" width="540px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="86px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model.trim="form.username" :disabled="!!editingId" maxlength="50" placeholder="2-50 位，登录账号" />
        </el-form-item>
        <el-form-item v-if="!editingId" label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password maxlength="20" placeholder="6-20 位密码" />
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model.trim="form.nickname" maxlength="50" placeholder="显示名称" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model.trim="form.phone" maxlength="20" placeholder="手机号" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model.trim="form.email" maxlength="100" placeholder="邮箱" />
        </el-form-item>
        <el-form-item label="角色" prop="roleIds">
          <el-select v-model="form.roleIds" multiple placeholder="请选择角色" style="width: 100%">
            <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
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

    <!-- 分配角色弹窗 -->
    <el-dialog v-model="roleDialogVisible" title="分配角色" width="420px" destroy-on-close>
      <div class="role-dialog-tip">用户：<strong>{{ roleTarget?.nickname }}（{{ roleTarget?.username }}）</strong></div>
      <el-checkbox-group v-model="roleEditIds">
        <el-checkbox v-for="r in roles" :key="r.id" :value="r.id" class="role-check-item">{{ r.roleName }}（{{ r.roleCode }}）</el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="roleSaving" @click="saveRoles">保存</el-button>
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
import { fmtDateTime } from '@/utils/format'
import {
  pageUsers,
  createUser,
  updateUser,
  deleteUser,
  resetUserPassword,
  changeUserStatus,
  assignUserRoles,
  listRoles
} from '@/api/system'

/**
 * 用户管理页：分页列表、搜索、新增/编辑、分配角色、重置密码、启停、删除。
 */
const userStore = useUserStore()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const roles = ref([])
const query = reactive({ keyword: '', roleId: null, status: null, pageNum: 1, pageSize: 10 })

const dialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref(null)

/** 表单初始值 */
function emptyForm() {
  return {
    username: '',
    password: '',
    nickname: '',
    phone: '',
    email: '',
    roleIds: [],
    status: 1,
    remark: ''
  }
}
const form = reactive(emptyForm())

/** 校验规则 */
const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 2, max: 50, message: '用户名长度须为 2-50 位', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度须为 6-20 位', trigger: 'blur' }
  ],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }]
}

/** 加载用户分页 */
async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (!params.keyword) delete params.keyword
    if (!params.roleId) delete params.roleId
    if (params.status === null || params.status === '') delete params.status
    const data = await pageUsers(params)
    list.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

/** 加载角色下拉 */
async function loadRoles() {
  try {
    roles.value = await listRoles()
  } catch (e) {
    roles.value = []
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
  query.roleId = null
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
 * @param {Object} row 用户行
 */
function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, emptyForm(), {
    username: row.username,
    nickname: row.nickname || '',
    phone: row.phone || '',
    email: row.email || '',
    roleIds: [...(row.roleIds || [])],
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
    const payload = { ...form, roleIds: form.roleIds || [] }
    if (editingId.value) {
      delete payload.password
      await updateUser(editingId.value, payload)
      ElMessage.success('修改成功')
    } else {
      await createUser(payload)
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
 * 删除用户（二次确认）。
 * @param {Object} row 用户行
 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除用户「${row.username}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteUser(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 重置密码（二次确认，重置为 123456）。
 * @param {Object} row 用户行
 */
async function handleResetPassword(row) {
  try {
    await ElMessageBox.confirm(`确定将用户「${row.username}」的密码重置为 123456 吗？`, '重置密码', {
      confirmButtonText: '确定重置',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await resetUserPassword(row.id)
    ElMessage.success('密码已重置为 123456')
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 启停切换。
 * @param {Object} row 用户行
 * @param {number} val 新状态
 */
async function handleStatusChange(row, val) {
  try {
    await changeUserStatus(row.id, val)
    ElMessage.success(val === 1 ? '已启用' : '已停用')
  } catch (e) {
    row.status = val === 1 ? 0 : 1
  }
}

/* ---------------- 分配角色 ---------------- */

const roleDialogVisible = ref(false)
const roleTarget = ref(null)
const roleEditIds = ref([])
const roleSaving = ref(false)

/**
 * 打开分配角色弹窗。
 * @param {Object} row 用户行
 */
function openRoles(row) {
  roleTarget.value = row
  roleEditIds.value = [...(row.roleIds || [])]
  roleDialogVisible.value = true
}

/** 保存角色分配 */
async function saveRoles() {
  if (!roleTarget.value) return
  roleSaving.value = true
  try {
    await assignUserRoles(roleTarget.value.id, roleEditIds.value)
    ElMessage.success('角色分配成功')
    roleDialogVisible.value = false
    await load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    roleSaving.value = false
  }
}

onMounted(() => {
  loadRoles()
  load()
})
</script>

<style scoped>
.role-tag {
  margin-right: 4px;
}

.role-dialog-tip {
  margin-bottom: 12px;
  color: var(--lr-text-secondary);
}

.role-check-item {
  display: block;
  margin-bottom: 6px;
}
</style>
