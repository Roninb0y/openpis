<template>
  <el-container class="app-shell">
    <!-- 现代极简可折叠侧栏 -->
    <el-aside :width="collapsed ? '68px' : '232px'" class="app-sidebar">
      <div class="sidebar-brand" @click="router.push('/dashboard/home')">
        <svg class="brand-logo" viewBox="0 0 36 36" fill="none" xmlns="http://www.w3.org/2000/svg">
          <rect width="36" height="36" rx="9" fill="var(--pis-primary)" />
          <path d="M9 23L14.5 12H22.5L27 18" stroke="#FFFFFF" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" />
          <circle cx="9" cy="23" r="2.3" fill="#34D399" />
          <circle cx="14.5" cy="12" r="2.3" fill="#FFFFFF" />
          <circle cx="22.5" cy="12" r="2.3" fill="#FFFFFF" />
          <circle cx="27" cy="18" r="2.3" fill="#FBBF24" />
        </svg>
        <div v-if="!collapsed" class="brand-text">
          <div class="brand-name">OpenPIS</div>
          <div class="brand-sub">轨道交通播控平台</div>
        </div>
      </div>

      <el-scrollbar class="sidebar-scroll">
        <div class="nav-groups">
          <div class="nav-group">
            <div v-if="!collapsed" class="nav-group-title">运营总览</div>
            <el-menu
              :default-active="activeMenu"
              :collapse="collapsed"
              :collapse-transition="false"
              router
              class="sidebar-menu"
            >
              <el-menu-item index="/dashboard/home">
                <el-icon><Odometer /></el-icon>
                <template #title>OCC 态势总览</template>
              </el-menu-item>
              <el-menu-item index="/dashboard/device">
                <el-icon><Monitor /></el-icon>
                <template #title>终端监控中心</template>
              </el-menu-item>
            </el-menu>
          </div>

          <div class="nav-group">
            <div v-if="!collapsed" class="nav-group-title">内容资产</div>
            <el-menu
              :default-active="activeMenu"
              :collapse="collapsed"
              :collapse-transition="false"
              router
              class="sidebar-menu"
            >
              <el-menu-item index="/dashboard/material">
                <el-icon><Picture /></el-icon>
                <template #title>媒体素材库</template>
              </el-menu-item>
              <el-menu-item index="/dashboard/playlist">
                <el-icon><VideoPlay /></el-icon>
                <template #title>播表编排</template>
              </el-menu-item>
              <el-menu-item index="/dashboard/layout">
                <el-icon><Grid /></el-icon>
                <template #title>版面布局</template>
              </el-menu-item>
            </el-menu>
          </div>

          <div class="nav-group">
            <div v-if="!collapsed" class="nav-group-title">调度与分析</div>
            <el-menu
              :default-active="activeMenu"
              :collapse="collapsed"
              :collapse-transition="false"
              router
              class="sidebar-menu"
            >
              <el-menu-item index="/dashboard/program">
                <el-icon><Film /></el-icon>
                <template #title>栏目管理</template>
              </el-menu-item>
              <el-menu-item index="/dashboard/plan">
                <el-icon><Calendar /></el-icon>
                <template #title>播控计划</template>
              </el-menu-item>
              <el-menu-item index="/dashboard/report">
                <el-icon><DataAnalysis /></el-icon>
                <template #title>播放报表</template>
              </el-menu-item>
            </el-menu>
          </div>

          <div v-if="userStore.isAdmin" class="nav-group">
            <div v-if="!collapsed" class="nav-group-title">系统管理</div>
            <el-menu
              :default-active="activeMenu"
              :collapse="collapsed"
              :collapse-transition="false"
              router
              class="sidebar-menu"
            >
              <el-menu-item index="/dashboard/user">
                <el-icon><UserFilled /></el-icon>
                <template #title>账号与权限</template>
              </el-menu-item>
            </el-menu>
          </div>
        </div>
      </el-scrollbar>
    </el-aside>

    <!-- 右侧主工作区 -->
    <el-container class="main-container">
      <el-header class="app-header">
        <div class="header-left">
          <el-button text class="icon-btn" @click="collapsed = !collapsed" :title="collapsed ? '展开侧栏' : '收起侧栏'">
            <el-icon :size="18"><component :is="collapsed ? 'Expand' : 'Fold'" /></el-icon>
          </el-button>
          <div class="breadcrumb">
            <span class="crumb-root">OpenPIS</span>
            <span class="crumb-sep">/</span>
            <span class="crumb-current">{{ currentTitle }}</span>
          </div>
        </div>

        <div class="header-right">
          <el-button type="primary" plain size="small" @click="openPlayer">
            <el-icon style="margin-right: 5px"><Monitor /></el-icon>
            打开演示屏
          </el-button>

          <el-button
            circle
            size="small"
            class="theme-btn"
            @click="themeStore.toggleTheme()"
            :title="themeStore.mode === 'dark' ? '切换浅色主题' : '切换深色主题'"
          >
            <el-icon><component :is="themeStore.mode === 'dark' ? 'Sunny' : 'Moon'" /></el-icon>
          </el-button>

          <el-dropdown trigger="click" @command="handleUserCommand">
            <div class="user-trigger">
              <div class="avatar">{{ avatarLetter }}</div>
              <div class="user-meta">
                <span class="user-name">{{ userStore.username || 'User' }}</span>
                <span class="role-badge" :class="userStore.isAdmin ? 'role-badge--admin' : ''">
                  {{ userStore.isAdmin ? '管理员' : '操作员' }}
                </span>
              </div>
              <el-icon class="caret"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password">
                  <el-icon><Key /></el-icon>修改密码
                </el-dropdown-item>
                <el-dropdown-item divided command="logout">
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="app-main">
        <router-view />
      </el-main>
    </el-container>

    <!-- 修改密码对话框 -->
    <el-dialog v-model="pwdDialogVisible" title="修改登录密码" width="420px" @close="resetPwdForm">
      <el-form :model="pwdForm" :rules="pwdRules" ref="pwdFormRef" label-width="88px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入当前密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少 6 位字符" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPassword">确认修改</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { changePassword } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { useThemeStore } from '@/stores/theme'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const themeStore = useThemeStore()

const collapsed = ref(false)
const activeMenu = computed(() => (route.meta.activeMenu as string) || route.path)
const currentTitle = computed(() => (route.meta.title as string) || '控制台')
const avatarLetter = computed(() => (userStore.username || 'U').slice(0, 1).toUpperCase())

const openPlayer = () => {
  window.open('/player?code=LINE1-P01', '_blank')
}

const pwdDialogVisible = ref(false)
const pwdSaving = ref(false)
const pwdFormRef = ref<FormInstance>()
const pwdForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const pwdRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 64, message: '新密码长度需在 6~64 位之间', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请确认新密码', trigger: 'blur' },
    {
      validator: (_rule, val, cb) => {
        if (val !== pwdForm.newPassword) cb(new Error('两次输入的新密码不一致'))
        else cb()
      },
      trigger: 'blur'
    }
  ]
}

const resetPwdForm = () => {
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirmPassword = ''
  pwdFormRef.value?.clearValidate()
}

const submitPassword = async () => {
  if (!pwdFormRef.value) return
  try {
    await pwdFormRef.value.validate()
    pwdSaving.value = true
    await changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    ElMessage.success('密码修改成功，请妥善保管新密码')
    pwdDialogVisible.value = false
  } catch {
    // 错误已提示
  } finally {
    pwdSaving.value = false
  }
}

const handleUserCommand = (cmd: string) => {
  if (cmd === 'password') {
    pwdDialogVisible.value = true
  } else if (cmd === 'logout') {
    userStore.logout()
    ElMessage.success('已退出登录')
    router.push('/login')
  }
}

onMounted(() => {
  userStore.refreshProfile()
})
</script>

<style scoped>
.app-shell {
  min-height: 100vh;
  background: var(--pis-bg);
}

.app-sidebar {
  background: var(--pis-sidebar-bg);
  border-right: 1px solid var(--pis-border);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease;
  position: sticky;
  top: 0;
  height: 100vh;
  z-index: 20;
}

.sidebar-brand {
  height: 56px;
  padding: 0 16px;
  display: flex;
  align-items: center;
  gap: 11px;
  border-bottom: 1px solid var(--pis-border);
  cursor: pointer;
  flex-shrink: 0;
}

.brand-logo {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
}

.brand-text {
  min-width: 0;
}

.brand-name {
  font-size: 16px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--pis-text);
  line-height: 1.2;
}

.brand-sub {
  font-size: 11px;
  color: var(--pis-text-muted);
  white-space: nowrap;
}

.sidebar-scroll {
  flex: 1;
}

.nav-groups {
  padding: 12px 10px 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.nav-group-title {
  padding: 0 10px 6px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--pis-text-muted);
}

.sidebar-menu {
  border-right: none !important;
  background: transparent !important;
}

.sidebar-menu :deep(.el-menu-item) {
  height: 38px;
  line-height: 38px;
  border-radius: 8px;
  margin-bottom: 2px;
  color: var(--pis-text-secondary);
  font-size: 13.5px;
  font-weight: 500;
}

.sidebar-menu :deep(.el-menu-item:hover) {
  background: var(--pis-surface-subtle) !important;
  color: var(--pis-text);
}

.sidebar-menu :deep(.el-menu-item.is-active) {
  background: var(--pis-primary-soft) !important;
  color: var(--pis-primary) !important;
  font-weight: 600;
}

.main-container {
  min-width: 0;
}

.app-header {
  height: 56px !important;
  padding: 0 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: var(--pis-header-bg);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid var(--pis-border);
  position: sticky;
  top: 0;
  z-index: 15;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.icon-btn {
  padding: 6px;
  color: var(--pis-text-secondary);
}

.breadcrumb {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.crumb-root {
  color: var(--pis-text-muted);
}

.crumb-sep {
  color: var(--pis-border-strong);
}

.crumb-current {
  font-weight: 600;
  color: var(--pis-text);
}

.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 10px 4px 6px;
  border-radius: 999px;
  border: 1px solid var(--pis-border);
  background: var(--pis-surface);
  cursor: pointer;
  transition: border-color 0.15s ease;
}

.user-trigger:hover {
  border-color: var(--pis-border-strong);
}

.avatar {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: var(--pis-primary);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.user-meta {
  display: flex;
  align-items: center;
  gap: 6px;
}

.user-name {
  font-size: 13px;
  font-weight: 500;
  color: var(--pis-text);
}

.role-badge {
  font-size: 11px;
  padding: 1px 6px;
  border-radius: 999px;
  background: var(--pis-surface-subtle);
  color: var(--pis-text-secondary);
}

.role-badge--admin {
  background: var(--pis-primary-soft);
  color: var(--pis-primary);
}

.caret {
  font-size: 12px;
  color: var(--pis-text-muted);
}

.app-main {
  padding: 22px 24px 32px;
}
</style>
