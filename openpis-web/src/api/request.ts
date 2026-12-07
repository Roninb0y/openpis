import axios, { type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'

export interface ApiResponse<T = unknown> {
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  content: T[]
  totalElements: number
  totalPages: number
  number: number
  size: number
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'

const request = axios.create({
  baseURL: API_BASE_URL,
  timeout: 30000
})

/**
 * 播放端专用无鉴权 Axios 实例：
 * 不注入管理端 Token、不拦截 401 跳转登录页，防止过期管理凭证劫持免登录播放终端。
 */
export const playerRequest = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000
})

playerRequest.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res === null || typeof res !== 'object' || res.code === undefined) {
      return res
    }
    if (res.code !== 200) {
      return Promise.reject(new Error(res.message || '播放端请求失败'))
    }
    return res
  },
  (error) => Promise.reject(error)
)

const clearAuth = () => {
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('role')
  if (!location.pathname.startsWith('/login')) {
    location.href = '/login'
  }
}

request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

request.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res === null || typeof res !== 'object' || res.code === undefined) {
      return res
    }
    if (res.code !== 200) {
      if (res.code === 401) {
        ElMessage.error(res.message || '登录已过期，请重新登录')
        clearAuth()
      } else if (res.code === 403) {
        ElMessage.warning(res.message || '权限不足，需要管理员权限')
      } else {
        ElMessage.error(res.message || '请求失败')
      }
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      ElMessage.error('登录已过期，请重新登录')
      clearAuth()
    } else if (status === 403) {
      ElMessage.warning(error.response?.data?.message || '权限不足，需要管理员权限')
    } else {
      const message = error.response?.data?.message || '网络错误，请检查后端服务'
      ElMessage.error(message)
    }
    return Promise.reject(error)
  }
)

export const http = {
  get<T>(url: string, config?: AxiosRequestConfig): Promise<ApiResponse<T>> {
    return request.get(url, config) as unknown as Promise<ApiResponse<T>>
  },
  post<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<ApiResponse<T>> {
    return request.post(url, data, config) as unknown as Promise<ApiResponse<T>>
  },
  put<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<ApiResponse<T>> {
    return request.put(url, data, config) as unknown as Promise<ApiResponse<T>>
  },
  del<T>(url: string, config?: AxiosRequestConfig): Promise<ApiResponse<T>> {
    return request.delete(url, config) as unknown as Promise<ApiResponse<T>>
  }
}

export const playerHttp = {
  get<T>(url: string, config?: AxiosRequestConfig): Promise<ApiResponse<T>> {
    return playerRequest.get(url, config) as unknown as Promise<ApiResponse<T>>
  },
  post<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<ApiResponse<T>> {
    return playerRequest.post(url, data, config) as unknown as Promise<ApiResponse<T>>
  }
}

export default request
