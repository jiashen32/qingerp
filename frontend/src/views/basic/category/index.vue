<template>
  <div class="page-container">
    <PageCard title="商品分类">
      <template #extra>
        <el-button v-hasPerm="'basic:category:add'" type="primary" :icon="Plus" @click="openCreate(0)">新增顶级分类</el-button>
      </template>

      <div class="table-toolbar">
        <div class="toolbar-left">
          <el-button type="primary" :icon="Search" @click="load">刷新</el-button>
        </div>
        <div class="toolbar-right text-muted">支持多级分类，删除前需先移除子分类与关联商品</div>
      </div>

      <el-table
        v-loading="loading"
        :data="tree"
        row-key="id"
        border
        default-expand-all
        :tree-props="{ children: 'children' }"
      >
        <el-table-column prop="name" label="分类名称" min-width="220" />
        <el-table-column prop="sort" label="排序" width="90" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-switch
              v-model="row.status"
              :active-value="1"
              :inactive-value="0"
              :disabled="!userStore.hasPerm('basic:category:edit')"
              @change="(val) => handleStatusChange(row, val)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button v-hasPerm="'basic:category:add'" link type="primary" size="small" @click="openCreate(row.id)">新增下级</el-button>
            <el-button v-hasPerm="'basic:category:edit'" link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button v-hasPerm="'basic:category:delete'" link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </PageCard>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="460px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级分类" prop="parentId">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            :props="{ label: 'name', children: 'children', value: 'id' }"
            node-key="id"
            check-strictly
            :disabled="editingId !== null"
            placeholder="顶级分类"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="分类名称" prop="name">
          <el-input v-model.trim="form.name" maxlength="50" placeholder="分类名称" />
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
import { useUserStore } from '@/stores/user'
import {
  getCategoryTree,
  createCategory,
  updateCategory,
  deleteCategory,
  changeCategoryStatus
} from '@/api/basic'

/**
 * 商品分类管理页：树形表格展示，支持新增顶级/下级、编辑、删除与启停。
 */
const userStore = useUserStore()

const loading = ref(false)
const tree = ref([])

const dialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref(null)

/** 表单数据 */
const form = reactive({ parentId: 0, name: '', sort: 0, status: 1 })

/** 弹窗标题 */
const dialogTitle = computed(() => (editingId.value ? '编辑分类' : form.parentId ? '新增下级分类' : '新增顶级分类'))

/** 上级分类选项：顶级 + 现有分类树 */
const parentOptions = computed(() => [
  { id: 0, name: '顶级分类', children: tree.value }
])

/** 表单校验规则 */
const rules = {
  name: [{ required: true, message: '请输入分类名称', trigger: 'blur' }],
  sort: [{ required: true, message: '请输入排序值', trigger: 'blur' }]
}

/** 加载分类树 */
async function load() {
  loading.value = true
  try {
    tree.value = await getCategoryTree()
  } finally {
    loading.value = false
  }
}

/**
 * 打开新增弹窗。
 * @param {number} parentId 上级分类ID（0 表示顶级）
 */
function openCreate(parentId) {
  editingId.value = null
  Object.assign(form, { parentId: parentId || 0, name: '', sort: 0, status: 1 })
  dialogVisible.value = true
}

/**
 * 打开编辑弹窗。
 * @param {Object} row 分类行
 */
function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    parentId: row.parentId ?? 0,
    name: row.name,
    sort: row.sort ?? 0,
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
    if (editingId.value) {
      await updateCategory(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createCategory({ ...form })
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
 * 删除分类（需二次确认）。
 * @param {Object} row 分类行
 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除分类「${row.name}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteCategory(row.id)
    ElMessage.success('删除成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

/**
 * 启停切换。
 * @param {Object} row 分类行
 * @param {number} val 新状态
 */
async function handleStatusChange(row, val) {
  try {
    await changeCategoryStatus(row.id, val)
    ElMessage.success(val === 1 ? '已启用' : '已停用')
  } catch (e) {
    row.status = val === 1 ? 0 : 1
  }
}

onMounted(load)
</script>
