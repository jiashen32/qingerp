/**
 * 登录页：账号 + 密码 + 图形验证码；失败提示与锁定提示；成功后按角色落地页跳转（设计 §4.4）。
 */
<template>
  <div class="login-page">
    <div class="login-panel">
      <div class="login-brand">
        <div class="brand-logo">L</div>
        <div>
          <div class="brand-name">轻舟进销存</div>
          <div class="brand-sub">LightERP · 轻量级进销存管理系统</div>
        </div>
      </div>

      <el-form
        ref="formRef"
        class="login-form"
        :model="form"
        :rules="rules"
        label-position="top"
        @submit.prevent="handleSubmit"
      >
        <el-form-item label="账号" prop="username">
          <el-input
            v-model.trim="form.username"
            placeholder="请输入用户名"
            size="large"
            autocomplete="username"
            :prefix-icon="User"
          />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            size="large"
            show-password
            autocomplete="current-password"
            :prefix-icon="Lock"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>
        <el-form-item label="验证码" prop="captchaCode">
          <div class="captcha-row">
            <el-input
              v-model.trim="form.captchaCode"
              placeholder="请输入验证码"
              size="large"
              maxlength="6"
              :prefix-icon="Key"
              @keyup.enter="handleSubmit"
            />
            <img
              class="captcha-img"
              :src="captcha.img"
              alt="图形验证码"
              title="点击刷新验证码"
              @click="refreshCaptcha"
            />
          </div>
        </el-form-item>
        <el-button
          class="login-btn"
          type="primary"
          size="large"
          :loading="loading"
          native-type="submit"
          @click="handleSubmit"
        >
          {{ loading ? '登录中...' : '登 录' }}
        </el-button>
      </el-form>

      <div class="login-tip">
        默认开发账号：<code>admin</code> / <code>admin123</code>；采购员 <code>purchaser</code>、销售员
        <code>sales</code>、仓管员 <code>warehouse</code>、老板 <code>boss</code> 初始密码 <code>123456</code>
      </div>
    </div>
    <div class="login-footer">© 2026 LightERP · 轻舟进销存</div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Key } from '@element-plus/icons-vue'
import * as authApi from '@/api/auth'
import { useUserStore, landingPath } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

/** 表单引用 */
const formRef = ref(null)
/** 提交中标记 */
const loading = ref(false)
/** 验证码信息 */
const captcha = reactive({ uuid: '', img: '' })

/** 表单数据 */
const form = reactive({
  username: '',
  password: '',
  captchaUuid: '',
  captchaCode: ''
})

/** 校验规则 */
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

/**
 * 拉取新的图形验证码并清空已输入的验证码。
 */
async function refreshCaptcha() {
  form.captchaCode = ''
  try {
    const data = await authApi.getCaptcha()
    captcha.uuid = data.uuid
    captcha.img = data.img
  } catch (e) {
    // 拦截器已提示错误
  }
}

/**
 * 提交登录：校验表单 → 调用登录 → 保存 token → 拉取用户信息 → 跳转落地页。
 */
async function handleSubmit() {
  if (loading.value || !formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  loading.value = true
  try {
    await userStore.login({
      username: form.username,
      password: form.password,
      captchaUuid: captcha.uuid,
      captchaCode: form.captchaCode
    })
    await userStore.fetchInfo()
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.push(redirect || landingPath(userStore.roles))
  } catch (err) {
    // 拦截器已对带 HTTP 状态码的错误弹过提示，这里只兜底无状态码的异常
    if (!err || !err.status) {
      ElMessage.error((err && err.message) || '登录失败')
    }
    await refreshCaptcha()
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  refreshCaptcha()
})
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #0f2a2a 0%, #0f766e 60%, #14b8a6 100%);
  padding: 24px;
}

.login-panel {
  width: 420px;
  max-width: 100%;
  background: #ffffff;
  border-radius: 12px;
  box-shadow: 0 20px 50px rgba(0, 0, 0, 0.25);
  padding: 32px 32px 24px;
}

.login-brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 24px;
}

.brand-logo {
  width: 44px;
  height: 44px;
  border-radius: 10px;
  background: var(--lr-primary);
  color: #ffffff;
  font-size: 22px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.brand-name {
  font-size: 20px;
  font-weight: 700;
  color: var(--lr-text);
}

.brand-sub {
  font-size: 12px;
  color: var(--lr-text-secondary);
  margin-top: 2px;
}

.captcha-row {
  display: flex;
  gap: 10px;
  width: 100%;
  align-items: center;
}

.captcha-row .el-input {
  flex: 1;
}

.captcha-img {
  width: 120px;
  height: 40px;
  border-radius: var(--lr-radius-sm);
  border: 1px solid var(--lr-border);
  cursor: pointer;
  background: #f8fafc;
  object-fit: cover;
  flex-shrink: 0;
}

.login-btn {
  width: 100%;
  margin-top: 4px;
  font-size: 15px;
  letter-spacing: 2px;
}

.login-tip {
  margin-top: 18px;
  padding: 10px 12px;
  border-radius: var(--lr-radius-sm);
  background: var(--lr-primary-soft);
  color: #33514f;
  font-size: 12px;
  line-height: 1.7;
}

.login-tip code {
  background: rgba(15, 118, 110, 0.12);
  padding: 1px 5px;
  border-radius: 4px;
  color: var(--lr-primary-dark);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}

.login-footer {
  margin-top: 20px;
  color: rgba(255, 255, 255, 0.75);
  font-size: 12px;
}
</style>
