<template>
  <div class="login-shell">
    <!-- 左侧：轨交数字化视觉展示区 -->
    <section class="brand-panel">
      <div class="grid-backdrop"></div>
      <div class="brand-content">
        <div class="brand-badge">
          <span class="pulse-dot pulse-dot--live"></span>
          <span>OCC · 轨道交通数字标牌控制中心</span>
        </div>

        <div class="brand-hero">
          <svg class="brand-emblem" viewBox="0 0 64 64" fill="none" xmlns="http://www.w3.org/2000/svg">
            <rect x="4" y="4" width="56" height="56" rx="14" fill="url(#pisGrad)" fill-opacity="0.18" stroke="url(#pisGrad)" stroke-width="2" />
            <path d="M16 42L26 22H42L48 34" stroke="#60A5FA" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" />
            <circle cx="16" cy="42" r="4" fill="#34D399" />
            <circle cx="26" cy="22" r="4" fill="#60A5FA" />
            <circle cx="42" cy="22" r="4" fill="#60A5FA" />
            <circle cx="48" cy="34" r="4" fill="#F59E0B" />
            <defs>
              <linearGradient id="pisGrad" x1="4" y1="4" x2="60" y2="60" gradientUnits="userSpaceOnUse">
                <stop stop-color="#3B82F6" />
                <stop offset="1" stop-color="#10B981" />
              </linearGradient>
            </defs>
          </svg>
          <div>
            <h1>OpenPIS</h1>
            <p class="hero-sub">轨道交通乘客信息播控平台</p>
          </div>
        </div>

        <p class="brand-desc">
          面向车站站台屏、站厅导向屏与车载多媒体终端的分布式信息发布系统，实现
          「资产编排 → 版面设计 → 多级仲裁调度 → 实时应急插播」全链路闭环。
        </p>

        <div class="feature-list">
          <div class="feature-item">
            <div class="feature-dot feature-dot--blue"></div>
            <div>
              <div class="feature-title">多维确定性调度仲裁</div>
              <div class="feature-sub">支持线路 / 屏组 / 单终端分级投放、跨零点排期与优先级抢占</div>
            </div>
          </div>
          <div class="feature-item">
            <div class="feature-dot feature-dot--emerald"></div>
            <div>
              <div class="feature-title">事务提交后置 WebSocket 推流</div>
              <div class="feature-sub">AFTER_COMMIT 定向信令推送，辅以 30s 轮询兜底与播放连续性保护</div>
            </div>
          </div>
          <div class="feature-item">
            <div class="feature-dot feature-dot--amber"></div>
            <div>
              <div class="feature-title">可视化多区版面与一键应急</div>
              <div class="feature-sub">Konva 自由画布编排与突发客流/晚点事件毫秒级全线应急接管</div>
            </div>
          </div>
        </div>
      </div>

      <div class="brand-footer font-mono-num">
        <span>OpenPIS v2.0 · Spring Boot 3.5 + Vue 3 + WebSocket</span>
      </div>
    </section>

    <!-- 右侧：极简认证表单区 -->
    <section class="form-panel">
      <div class="top-actions">
        <el-button circle size="small" @click="themeStore.toggleTheme()" :title="themeStore.mode === 'dark' ? '切换浅色模式' : '切换深色模式'">
          <el-icon><component :is="themeStore.mode === 'dark' ? 'Sunny' : 'Moon'" /></el-icon>
        </el-button>
      </div>

      <div class="form-box">
        <div class="form-header">
          <h2>控制台登录</h2>
          <p>请输入您的运营账号以进入播控中心</p>
        </div>

        <el-form :model="form" :rules="rules" ref="formRef" label-position="top" @submit.prevent>
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入用户名"
              size="large"
              prefix-icon="User"
              autocomplete="username"
            />
          </el-form-item>

          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              size="large"
              prefix-icon="Lock"
              show-password
              autocomplete="current-password"
              @keyup.enter="handleLogin"
            />
          </el-form-item>

          <el-form-item style="margin-top: 24px">
            <el-button
              type="primary"
              size="large"
              class="submit-btn"
              :loading="loading"
              @click="handleLogin"
            >
              登录控制台
            </el-button>
          </el-form-item>
        </el-form>

        <div class="demo-fill">
          <span class="demo-label">快速体验填充</span>
          <div class="demo-pills">
            <button type="button" class="demo-pill" @click="fillDemo('admin')">
              管理员 (admin)
            </button>
            <button type="button" class="demo-pill" @click="fillDemo('operator')">
              操作员 (operator)
            </button>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { login } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { useThemeStore } from '@/stores/theme'

const router = useRouter()
const userStore = useUserStore()
const themeStore = useThemeStore()
const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  username: '',
  password: ''
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const fillDemo = (account: 'admin' | 'operator') => {
  form.username = account
  form.password = '123456'
}

const handleLogin = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
    loading.value = true
    const res = await login({ username: form.username.trim(), password: form.password })
    userStore.setUserInfo(res.data)
    ElMessage.success('登录成功')
    router.push('/dashboard')
  } catch {
    // 错误已由拦截器或表单校验提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-shell {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  background: var(--pis-bg);
}

.brand-panel {
  position: relative;
  overflow: hidden;
  background: linear-gradient(145deg, #0b1120 0%, #111c36 55%, #0f172a 100%);
  color: #f8fafc;
  padding: 48px 56px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.grid-backdrop {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(to right, rgba(148, 163, 184, 0.08) 1px, transparent 1px),
    linear-gradient(to bottom, rgba(148, 163, 184, 0.08) 1px, transparent 1px);
  background-size: 36px 36px;
  mask-image: radial-gradient(circle at 30% 35%, black 35%, transparent 80%);
  pointer-events: none;
}

.brand-content {
  position: relative;
  z-index: 1;
  max-width: 560px;
  margin-top: 24px;
}

.brand-badge {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 14px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
  color: #93c5fd;
  background: rgba(59, 130, 246, 0.14);
  border: 1px solid rgba(59, 130, 246, 0.3);
}

.brand-hero {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-top: 28px;
}

.brand-emblem {
  width: 60px;
  height: 60px;
  flex-shrink: 0;
}

.brand-hero h1 {
  margin: 0;
  font-size: 34px;
  font-weight: 700;
  letter-spacing: -0.03em;
  color: #ffffff;
}

.hero-sub {
  margin: 4px 0 0;
  font-size: 15px;
  color: #cbd5e1;
}

.brand-desc {
  margin: 24px 0 36px;
  font-size: 14px;
  line-height: 1.7;
  color: #94a3b8;
}

.feature-list {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.feature-item {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 14px 16px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(148, 163, 184, 0.12);
}

.feature-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  margin-top: 6px;
  flex-shrink: 0;
}

.feature-dot--blue {
  background: #3b82f6;
  box-shadow: 0 0 10px rgba(59, 130, 246, 0.8);
}

.feature-dot--emerald {
  background: #10b981;
  box-shadow: 0 0 10px rgba(16, 185, 129, 0.8);
}

.feature-dot--amber {
  background: #f59e0b;
  box-shadow: 0 0 10px rgba(245, 158, 11, 0.8);
}

.feature-title {
  font-size: 14px;
  font-weight: 600;
  color: #f1f5f9;
}

.feature-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #94a3b8;
  line-height: 1.5;
}

.brand-footer {
  position: relative;
  z-index: 1;
  font-size: 12px;
  color: #64748b;
}

.form-panel {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
  background: var(--pis-surface);
}

.top-actions {
  position: absolute;
  top: 24px;
  right: 24px;
}

.form-box {
  width: 100%;
  max-width: 380px;
}

.form-header h2 {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
  letter-spacing: -0.02em;
  color: var(--pis-text);
}

.form-header p {
  margin: 8px 0 28px;
  font-size: 14px;
  color: var(--pis-text-muted);
}

.submit-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
}

.demo-fill {
  margin-top: 28px;
  padding-top: 20px;
  border-top: 1px dashed var(--pis-border);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.demo-label {
  font-size: 12px;
  color: var(--pis-text-muted);
}

.demo-pills {
  display: flex;
  gap: 10px;
}

.demo-pill {
  flex: 1;
  padding: 8px 12px;
  border-radius: 8px;
  border: 1px solid var(--pis-border);
  background: var(--pis-surface-subtle);
  color: var(--pis-text-secondary);
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.15s ease;
}

.demo-pill:hover {
  border-color: var(--pis-primary);
  color: var(--pis-primary);
  background: var(--pis-primary-soft);
}

@media (max-width: 960px) {
  .login-shell {
    grid-template-columns: 1fr;
  }
  .brand-panel {
    display: none;
  }
}
</style>
