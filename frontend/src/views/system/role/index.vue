<template>
  <div class="page-container">
    <PageCard title="角色管理">
      <template #extra>
        <el-button v-hasPerm="'system:role:add'" type="primary" :icon="Plus" @click="openCreate">新增角色</el-button>
      </template>

      <div class="table-card">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="roleName" label="角色名称" min-width="140" />
          <el-table-column prop="roleCode" label="角色编码" width="140" />
          <el-table-column prop="sort" label="排序" width="80" align="center" />
          <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="240" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" class="perm-btn" :disabled="!userStore.hasPerm('system:role:menu') || row.roleCode === 'ADMIN'" @click="openPerm(row)">分配权限</el-button>
              <el-button link type="primary" size="small" :disabled="!userStore.hasPerm('system:role:edit')" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" size="small" :disabled="!userStore.hasPerm('system:role:delete') || row.roleCode === 'ADMIN'" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </PageCard>

    <!-- 新增/编辑角色弹窗 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑角色' : '新增角色'" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="86px">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model.trim="form.roleName" maxlength="50" placeholder="角色名称" />
        </el-form-item>
        <el-form-item label="角色编码" prop="roleCode">
          <el-input v-model.trim="form.roleCode" maxlength="50" placeholder="大写字母，如 SALES" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="form.sort" :min="0" :max="9999" controls-position="right" />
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

    <!-- 分配权限弹窗 -->
    <el-dialog v-model="permVisible" :title="`分配权限 - ${permTarget?.roleName || ''}`" width="560px" destroy-on-close>
      <div class="perm-tip text-muted">勾选菜单与按钮权限；半选状态表示仅包含部分下级权限，保存时会一并提交。</div>
      <div class="menu-perm-tree">
        <el-tree
          ref="treeRef"
          :data="menuTree"
          node-key="id"
          show-checkbox
          default-expand-all
          :props="{ label: 'name', children: 'children' }"
          class="perm-tree"
        />
      </div>
      <template #footer>
        <el-button @click="permVisible = false">取消</el-button>
        <el-button type="primary" class="perm-save-btn" :loading="permSaving" @click="savePerm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, nextTick, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import { useUserStore } from '@/stores/user'
import {
  listRoles,
  getRole,
  createRole,
  updateRole,
  deleteRole,
  getRoleMenus,
  assignRoleMenus,
  getMenuTree
} from '@/api/system'
import { flattenTree } from '@/utils/tree'

/**
 * 角色管理页：列表、新增/编辑、删除、分配菜单权限（el-tree 勾选 + 半选保存）。
 */
const userStore = useUserStore()

const loading = ref(false)
const list = ref([])

const dialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref(null)

/** 表单数据 */
const form = reactive({ roleName: '', roleCode: '', sort: 0, status: 1, remark: '' })

/** 校验规则 */
const rules = {
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }]
}

/** 加载角色列表 */
async function load() {
  loading.value = true
  try {
    list.value = (await listRoles()) || []
  } finally {
    loading.value = false
  }
}

/** 打开新增弹窗 */
function openCreate() {
  editingId.value = null
  Object.assign(form, { roleName: '', roleCode: '', sort: 0, status: 1, remark: '' })
  dialogVisible.value = true
}

/**
 * 打开编辑弹窗。
 * @param {Object} row 角色行
 */
function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    roleName: row.roleName,
    roleCode: row.roleCode,
    sort: row.sort ?? 0,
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
      await updateRole(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createRole({ ...form })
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
 * 删除角色（二次确认）。
 * @param {Object} row 角色行
 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除角色「${row.roleName}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteRole(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/* ---------------- 分配权限 ---------------- */

const permVisible = ref(false)
const permSaving = ref(false)
const permTarget = ref(null)
const treeRef = ref(null)
const menuTree = ref([])

/**
 * 打开分配权限弹窗：加载菜单树与角色已有菜单，回显勾选/半选状态。
 * @param {Object} row 角色行
 */
async function openPerm(row) {
  permTarget.value = row
  permVisible.value = true
  try {
    const [tree, menuIds] = await Promise.all([getMenuTree(), getRoleMenus(row.id)])
    menuTree.value = tree || []
    await nextTick()
    applyChecked(menuIds || [])
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 把角色已有的菜单 id 回显到树上：
 * - 若某菜单的全部叶子后代都已被授权（或本身就是叶子），则勾选该节点；
 * - 若仅部分后代被授权，则只勾选其下被授权的叶子/子树，父节点由 el-tree 自动计算为半选。
 * @param {number[]} menuIds 角色菜单ID列表
 */
function applyChecked(menuIds) {
  const tree = treeRef.value
  if (!tree) return
  const idSet = new Set(menuIds)
  const flat = flattenTree(menuTree.value || [])
  const fullCheckIds = []
  // 收集每个节点的叶子后代 id（非叶子节点自身无子节点时也视为叶子）
  for (const node of flat) {
    const leaves = collectLeaves(node)
    if (leaves.every((id) => idSet.has(id))) {
      fullCheckIds.push(node.id)
    }
  }
  tree.setCheckedKeys(fullCheckIds)
}

/**
 * 收集节点下所有叶子 id（含节点自身当无子节点时）。
 * @param {Object} node 树节点
 * @returns {number[]} 叶子 id 列表
 */
function collectLeaves(node) {
  const children = node.children || []
  if (children.length === 0) return [node.id]
  const out = []
  for (const c of children) out.push(...collectLeaves(c))
  return out
}

/** 保存权限：提交「已勾选 + 半选」的全部菜单 id */
async function savePerm() {
  const tree = treeRef.value
  if (!tree || !permTarget.value) return
  const ids = [...tree.getCheckedKeys(), ...tree.getHalfCheckedKeys()]
  permSaving.value = true
  try {
    await assignRoleMenus(permTarget.value.id, ids)
    ElMessage.success('权限保存成功')
    permVisible.value = false
  } catch (e) {
    // 拦截器已提示
  } finally {
    permSaving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.perm-tip {
  margin-bottom: 10px;
  font-size: 12px;
}

.menu-perm-tree {
  max-height: 420px;
  overflow: auto;
  border: 1px solid var(--lr-border);
  border-radius: var(--lr-radius-sm);
  padding: 8px 4px;
}
</style>
