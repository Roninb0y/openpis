<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">账号与权限管理</h1>
        <p class="pis-page-subtitle">
          管理系统运营人员账号与 RBAC 角色权限（仅管理员可访问账号管理与全线设备级高危操作）
        </p>
      </div>
      <div class="pis-page-actions">
        <el-button type="primary" @click="openCreate">
          <el-icon style="margin-right: 5px"><Plus /></el-icon>新增账号
        </el-button>
      </div>
    </div>

    <div class="pis-card">
      <el-table :data="users" v-loading="loading" style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="用户名" min-width="180">
          <template #default="{ row }">
            <div class="user-cell">
              <span class="user-name">{{ row.username }}</span>
              <span v-if="row.username === userStore.username" class="pis-pill pis-pill--primary">当前登录</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="角色权限" width="180">
          <template #default="{ row }">
            <span class="pis-pill" :class="row.role === 'admin' ? 'pis-pill--primary' : 'pis-pill--neutral'">
              {{ row.role === 'admin' ? '管理员 (admin)' : '操作员 (operator)' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="创建时间" width="185">
          <template #default="{ row }">
            <span class="font-mono-num">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button
              size="small"
              plain
              :disabled="row.username === userStore.username"
              @click="toggleRole(row)"
            >
              切换为{{ row.role === 'admin' ? '操作员' : '管理员' }}
            </el-button>
            <el-button
              size="small"
              type="danger"
              text
              :disabled="row.username === userStore.username"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" title="新增系统账号" width="420px" @close="resetForm">
      <el-form :model="form" :rules="rules" ref="formRef" label-width="80px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="3~32 位字符" />
        </el-form-item>
        <el-form-item label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="至少 6 位字符" />
        </el-form-item>
        <el-form-item label="角色" prop="role">
          <el-radio-group v-model="form.role">
            <el-radio value="operator">操作员 (operator)</el-radio>
            <el-radio value="admin">管理员 (admin)</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">确认创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { createUser, deleteUser, getUsers, updateUserRole, type UserItem } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { formatDateTime } from '@/utils/format'

const userStore = useUserStore()
const loading = ref(false)
const users = ref<UserItem[]>([])

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  username: '',
  password: '',
  role: 'operator' as 'admin' | 'operator'
})

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 32, message: '用户名长度需在 3~32 个字符之间', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度需在 6~64 位之间', trigger: 'blur' }
  ]
}

const loadUsers = async () => {
  loading.value = true
  try {
    const res = await getUsers()
    users.value = res.data
  } catch {
    // 错误已提示
  } finally {
    loading.value = false
  }
}

const openCreate = () => {
  resetForm()
  dialogVisible.value = true
}

const resetForm = () => {
  form.username = ''
  form.password = ''
  form.role = 'operator'
  formRef.value?.clearValidate()
}

const submitCreate = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
    saving.value = true
    await createUser({
      username: form.username.trim(),
      password: form.password,
      role: form.role
    })
    ElMessage.success('账号创建成功')
    dialogVisible.value = false
    await loadUsers()
  } catch {
    // 错误已提示
  } finally {
    saving.value = false
  }
}

const toggleRole = async (row: UserItem) => {
  const nextRole = row.role === 'admin' ? 'operator' : 'admin'
  try {
    await updateUserRole(row.id, nextRole)
    ElMessage.success(`已将 ${row.username} 调整为 ${nextRole}`)
    await loadUsers()
  } catch {
    // 错误已提示
  }
}

const handleDelete = async (row: UserItem) => {
  try {
    await ElMessageBox.confirm(`确定删除账号「${row.username}」吗？`, '删除账号', { type: 'warning' })
    await deleteUser(row.id)
    ElMessage.success('账号已删除')
    await loadUsers()
  } catch {
    // 取消或报错
  }
}

onMounted(() => loadUsers())
</script>

<style scoped>
.user-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user-name {
  font-weight: 600;
  color: var(--pis-text);
}
</style>
