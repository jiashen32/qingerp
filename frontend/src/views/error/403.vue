<template>
  <div class="error-page">
    <div class="error-code">403</div>
    <div class="error-title">无访问权限</div>
    <div class="error-desc">抱歉，您当前的角色没有权限访问该页面，请联系管理员开通权限。</div>
    <div class="error-actions">
      <el-button type="primary" @click="router.replace('/')">返回首页</el-button>
      <el-button @click="router.back()">返回上一页</el-button>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'

/**
 * 403 无权限页：无 token 回登录（守卫兜底），已登录回落地页。
 */
const router = useRouter()
</script>

<style scoped>
.error-page {
  min-height: 60vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 40px 16px;
}

.error-code {
  font-size: 72px;
  font-weight: 800;
  color: var(--lr-primary);
  line-height: 1;
  letter-spacing: 4px;
}

.error-title {
  font-size: 20px;
  font-weight: 600;
  margin-top: 12px;
}

.error-desc {
  color: var(--lr-text-secondary);
  margin-top: 8px;
  max-width: 420px;
}

.error-actions {
  margin-top: 20px;
  display: flex;
  gap: 12px;
}
</style>
