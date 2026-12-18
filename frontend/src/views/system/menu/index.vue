<template>
  <div class="page-container">
    <PageCard title="菜单管理">
      <template #extra>
        <el-button v-hasPerm="'system:menu:add'" type="primary" :icon="Plus" @click="openCreate(0)">新增顶级菜单</el-button>
      </template>

      <div class="table-toolbar">
        <div class="toolbar-left">
          <el-button type="primary" :icon="Search" @click="load">刷新</el-button>
          <el-button @click="expandAll = !expandAll">{{ expandAll ? '全部折叠' : '全部展开' }}</el-button>
        </div>
        <div class="toolbar-right text-muted">类型：M 目录 / C 菜单 / F 按钮权限</div>
      </div>

      <el-table
        :key="tableKey"
        v-loading="loading"
        :data="tree"
        row-key="id"
        border
        :default-expand-all="expandAll"
        :tree-props="{ children: 'children' }"
      >
        <el-table-column prop="name" label="菜单名称" min-width="180" />
        <el-table-column label="类型" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="typeTag(row.type)" size="small">{{ typeLabel(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="path" label="路由地址" min-width="140" />
        <el-table-column prop="component" label="组件路径" min-width="160" />
        <el-table-column prop="perms" label="权限标识" min-width="160" />
        <el-table-column prop="icon" label="图标" width="110" />
        <el-table-column prop="sort" label="排序" width="70" align="center" />
        <el-table-column label="显示" width="70" align="center">
          <template #default="{ row }">{{ row.visible === 0 ? '隐藏' : '显示' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button v-hasPerm="'system:menu:add'" link type="primary" size="small" :disabled="row.type === 'F'" @click="openCreate(row.id)">新增下级</el-button>
            <el-button v-hasPerm="'system:menu:edit'" link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button v-hasPerm="'system:menu:delete'" link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageCard>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="600px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级菜单" prop="parentId">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            :props="{ label: 'name', children: 'children', value: 'id' }"
            node-key="id"
            check-strictly
            placeholder="顶级菜单"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="菜单类型" prop="menuType">
          <el-radio-group v-model="form.menuType">
            <el-radio value="M">目录 M</el-radio>
            <el-radio value="C">菜单 C</el-radio>
            <el-radio value="F">按钮 F</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="菜单名称" prop="menuName">
          <el-input v-model.trim="form.menuName" maxlength="50" placeholder="菜单名称" />
        </el-form-item>
        <el-form-item v-if="form.menuType !== 'F'" label="路由地址" prop="path">
          <el-input v-model.trim="form.path" maxlength="200" placeholder="如 /system/user" />
        </el-form-item>
        <el-form-item v-if="form.menuType === 'C'" label="组件路径" prop="component">
          <el-input v-model.trim="form.component" maxlength="200" placeholder="如 system/user/index" />
        </el-form-item>
        <el-form-item v-if="form.menuType !== 'M'" label="权限标识" prop="perms">
          <el-input v-model.trim="form.perms" maxlength="100" placeholder="如 system:user:list" />
        </el-form-item>
        <el-form-item v-if="form.menuType !== 'F'" label="图标" prop="icon">
          <el-input v-model.trim="form.icon" maxlength="50" placeholder="Element Plus 图标名，如 Setting" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="form.sort" :min="0" :max="9999" controls-position="right" />
        </el-form-item>
        <el-form-item v-if="form.menuType !== 'F'" label="显示状态" prop="visible">
          <el-radio-group v-model="form.visible">
            <el-radio :value="1">显示</el-radio>
            <el-radio :value="0">隐藏</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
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
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import PageCard from '@/components/PageCard.vue'
import { getMenuTree, createMenu, updateMenu, deleteMenu } from '@/api/system'

/**
 * 菜单管理页：树表展示全部 M/C/F 菜单，支持新增下级、编辑、删除。
 */
const loading = ref(false)
const tree = ref([])
const expandAll = ref(true)
const tableKey = ref(0)

const dialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref(null)

/** 表单初始值 */
function emptyForm() {
  return {
    parentId: 0,
    menuType: 'C',
    menuName: '',
    path: '',
    component: '',
    perms: '',
    icon: '',
    sort: 0,
    visible: 1,
    status: 1
  }
}
const form = reactive(emptyForm())

/** 弹窗标题 */
const dialogTitle = computed(() => (editingId.value ? '编辑菜单' : form.parentId ? '新增下级菜单' : '新增顶级菜单'))

/** 上级菜单选项：顶级 + 现有菜单树（F 类型按钮不作为上级） */
const parentOptions = computed(() => [{ id: 0, name: '顶级菜单', children: pruneButtons(tree.value) }])

/**
 * 过滤掉按钮类型节点（F 不能有子级）。
 * @param {Array} nodes 菜单树
 * @returns {Array} 过滤后的树
 */
function pruneButtons(nodes) {
  return (nodes || [])
    .filter((n) => n.type !== 'F')
    .map((n) => ({ ...n, children: pruneButtons(n.children || []) }))
}

/** 类型文案 */
function typeLabel(type) {
  if (type === 'M') return '目录'
  if (type === 'C') return '菜单'
  return '按钮'
}

/** 类型标签颜色 */
function typeTag(type) {
  if (type === 'M') return 'warning'
  if (type === 'C') return 'primary'
  return 'info'
}

/** 校验规则 */
const rules = {
  parentId: [{ required: true, message: '请选择上级菜单', trigger: 'change' }],
  menuType: [{ required: true, message: '请选择菜单类型', trigger: 'change' }],
  menuName: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
  path: [
    {
      validator: (rule, value, callback) => {
        if (form.menuType !== 'F' && (!value || !value.trim())) callback(new Error('请输入路由地址'))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  component: [
    {
      validator: (rule, value, callback) => {
        if (form.menuType === 'C' && (!value || !value.trim())) callback(new Error('请输入组件路径'))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  perms: [
    {
      validator: (rule, value, callback) => {
        if (form.menuType !== 'M' && (!value || !value.trim())) callback(new Error('请输入权限标识'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

/** 加载菜单树 */
async function load() {
  loading.value = true
  try {
    tree.value = (await getMenuTree()) || []
  } finally {
    loading.value = false
  }
  // 切换展开/折叠需要重建表格
  tableKey.value++
}

/**
 * 打开新增弹窗。
 * @param {number} parentId 上级菜单ID（0 顶级）
 */
function openCreate(parentId) {
  editingId.value = null
  Object.assign(form, emptyForm(), { parentId: parentId || 0, menuType: parentId ? 'C' : 'M' })
  dialogVisible.value = true
}

/**
 * 打开编辑弹窗。
 * @param {Object} row 菜单行
 */
function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, emptyForm(), {
    parentId: row.parentId ?? 0,
    menuType: row.type || 'C',
    menuName: row.name,
    path: row.path || '',
    component: row.component || '',
    perms: row.perms || '',
    icon: row.icon || '',
    sort: row.sort ?? 0,
    visible: row.visible ?? 1,
    status: row.status ?? 1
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
    const payload = {
      parentId: form.parentId ?? 0,
      menuName: form.menuName,
      menuType: form.menuType,
      path: form.menuType === 'F' ? null : form.path || null,
      component: form.menuType === 'C' ? form.component || null : null,
      perms: form.menuType === 'M' ? null : form.perms || null,
      icon: form.menuType === 'F' ? null : form.icon || null,
      sort: form.sort ?? 0,
      visible: form.visible ?? 1,
      status: form.status ?? 1
    }
    if (editingId.value) {
      await updateMenu(editingId.value, payload)
      ElMessage.success('修改成功')
    } else {
      await createMenu(payload)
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
 * 删除菜单（二次确认）。
 * @param {Object} row 菜单行
 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除菜单「${row.name}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteMenu(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

onMounted(load)
</script>
