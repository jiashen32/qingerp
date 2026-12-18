<template>
  <div class="page-container">
    <el-row :gutter="16">
      <el-col :xs="24" :md="10">
        <PageCard title="个人信息">
          <el-descriptions :column="1" border>
            <el-descriptions-item label="用户名">{{ user?.username || '—' }}</el-descriptions-item>
            <el-descriptions-item label="昵称">{{ user?.nickname || '—' }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ user?.phone || '—' }}</el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ user?.email || '—' }}</el-descriptions-item>
            <el-descriptions-item label="角色">
              <el-tag v-for="r in userStore.roles" :key="r" size="small" class="role-tag">{{ r }}</el-tag>
              <span v-if="!userStore.roles.length">—</span>
            </el-descriptions-item>
          </el-descriptions>
        </PageCard>
      </el-col>

      <el-col :xs="24" :md="14">
        <PageCard title="修改密码">
          <el-form
            ref="formRef"
            :model="form"
            :rules="rules"
            label-width="100px"
            style="max-width: 460px"
          >
            <el-form-item label="原密码" prop="oldPassword">
              <el-input v-model="form.oldPassword" type="password" show-password placeholder="请输入原密码" autocomplete="current-password" />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input v-model="form.newPassword" type="password" show-password placeholder="6-20 位新密码" autocomplete="new-password" />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="form.confirmPassword" type="password" show-password placeholder="请再次输入新密码" autocomplete="new-password" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="submit">保存修改</el-button>
            </el-form-item>
          </el-form>
        </PageCard>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageCard from '@/components/PageCard.vue'
import { useUserStore } from '@/stores/user'
import { updatePassword } from '@/api/auth'

/**
 * 个人中心：查看个人资料、修改密码（修改成功后需重新登录）。
 */
const router = useRouter()
const userStore = useUserStore()

/** 当前用户信息 */
const user = computed(() => userStore.user)

/** 表单引用与保存状态 */
const formRef = ref(null)
const saving = ref(false)

/** 改密表单 */
const form = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

/**
 * 确认密码校验器。
 * @param {Object} rule 规则
 * @param {string} value 输入值
 * @param {Function} callback 回调
 */
function validateConfirm(rule, value, callback) {
  if (!value) callback(new Error('请再次输入新密码'))
  else if (value !== form.newPassword) callback(new Error('两次输入的密码不一致'))
  else callback()
}

/** 校验规则 */
const rules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '新密码长度须为 6-20 位', trigger: 'blur' }
  ],
  confirmPassword: [{ validator: validateConfirm, trigger: 'blur' }]
}

/**
 * 提交修改密码：成功后清空登录态并回到登录页。
 */
async function submit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  saving.value = true
  try {
    await updatePassword({ oldPassword: form.oldPassword, newPassword: form.newPassword })
    ElMessage.success('密码修改成功，请重新登录')
    userStore.clearAuth()
    router.replace('/login')
  } catch (e) {
    // 拦截器已提示错误
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.role-tag {
  margin-right: 6px;
}
</style>
