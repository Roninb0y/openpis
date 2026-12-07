import { http, type PageResult } from './request'

export interface ModuleConfig {
  id: string
  name: string
  type: 'video' | 'image' | 'text' | 'flash'
  x: number
  y: number
  w: number
  h: number
  zIndex: number
}

export interface LayoutListItem {
  id: number
  name: string
  resolution: string
  width: number
  height: number
  moduleCount: number
  createdAt: string
}

export interface LayoutDetail {
  id: number
  name: string
  resolution: string
  width: number
  height: number
  modules: ModuleConfig[]
  createdAt: string
}

export const getLayoutList = (params: { page?: number; size?: number; keyword?: string }) => {
  return http.get<PageResult<LayoutListItem>>('/layouts', { params })
}

export const createLayout = (data: {
  name: string
  resolution: string
  width: number
  height: number
  modules: ModuleConfig[]
}) => {
  return http.post<LayoutDetail>('/layouts', data)
}

export const getLayoutDetail = (id: number) => {
  return http.get<LayoutDetail>(`/layouts/${id}`)
}

export const updateLayout = (
  id: number,
  data: {
    name: string
    resolution: string
    width: number
    height: number
    modules: ModuleConfig[]
  }
) => {
  return http.put<LayoutDetail>(`/layouts/${id}`, data)
}

export const deleteLayout = (id: number) => {
  return http.del<void>(`/layouts/${id}`)
}

export type { PageResult }
