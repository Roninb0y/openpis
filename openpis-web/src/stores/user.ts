import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { getCurrentUser } from '@/api/auth'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const username = ref(localStorage.getItem('username') || '')
  const role = ref(localStorage.getItem('role') || '')

  const isAdmin = computed(() => role.value === 'admin')

  const setUserInfo = (info: { token: string; username: string; role: string }) => {
    token.value = info.token
    username.value = info.username
    role.value = info.role
    localStorage.setItem('token', info.token)
    localStorage.setItem('username', info.username)
    localStorage.setItem('role', info.role)
  }

  const refreshProfile = async () => {
    if (!token.value) return
    try {
      const res = await getCurrentUser()
      username.value = res.data.username
      role.value = res.data.role
      localStorage.setItem('username', res.data.username)
      localStorage.setItem('role', res.data.role)
    } catch {
      // 401 会由请求拦截器统一清理并跳转
    }
  }

  const logout = () => {
    token.value = ''
    username.value = ''
    role.value = ''
    localStorage.removeItem('token')
    localStorage.removeItem('username')
    localStorage.removeItem('role')
  }

  const isLoggedIn = () => !!token.value

  return { token, username, role, isAdmin, setUserInfo, refreshProfile, logout, isLoggedIn }
})
