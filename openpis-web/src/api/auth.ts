import { http } from './request'

export interface LoginRequest {
  username: string
  password: string
}

export interface LoginResponse {
  token: string
  username: string
  role: string
}

export interface UserItem {
  id: number
  username: string
  role: 'admin' | 'operator' | string
  createdAt: string
  updatedAt: string
}

export interface ChangePasswordPayload {
  oldPassword: string
  newPassword: string
}

export const login = (data: LoginRequest) => {
  return http.post<LoginResponse>('/auth/login', data)
}

export const getCurrentUser = () => {
  return http.get<UserItem>('/auth/me')
}

export const changePassword = (data: ChangePasswordPayload) => {
  return http.put<void>('/auth/password', data)
}

export const getUsers = () => {
  return http.get<UserItem[]>('/users')
}

export const createUser = (data: { username: string; password: string; role: 'admin' | 'operator' }) => {
  return http.post<UserItem>('/users', data)
}

export const updateUserRole = (id: number, role: 'admin' | 'operator') => {
  return http.put<UserItem>(`/users/${id}/role`, { role })
}

export const deleteUser = (id: number) => {
  return http.del<void>(`/users/${id}`)
}
