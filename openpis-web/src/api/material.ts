import { http, type PageResult } from './request'

export interface Material {
  id: number
  title: string
  type: 'image' | 'video' | 'text'
  filePath: string
  thumbnail: string | null
  duration: number | null
  description: string | null
  status: number
  createdAt: string
}

export type { PageResult }

export const uploadMaterial = (
  file: File,
  description?: string,
  duration?: number,
  thumbnail?: File | null
) => {
  const formData = new FormData()
  formData.append('file', file)
  if (description) formData.append('description', description)
  if (duration && duration > 0) formData.append('duration', String(duration))
  if (thumbnail) formData.append('thumbnail', thumbnail)
  return http.post<Material>('/materials/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

export const getMaterialList = (params: {
  page?: number
  size?: number
  type?: string
  keyword?: string
}) => {
  return http.get<PageResult<Material>>('/materials', { params })
}

export const updateMaterial = (
  id: number,
  data: { title?: string; description?: string; duration?: number }
) => {
  return http.put<Material>(`/materials/${id}`, data)
}

export const deleteMaterial = (id: number) => {
  return http.del<void>(`/materials/${id}`)
}
