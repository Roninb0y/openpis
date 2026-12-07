import { http, type PageResult } from './request'

export interface PlaylistItemRequest {
  materialId: number
  sortOrder: number
  duration?: number | null
}

export interface PlaylistListItem {
  id: number
  name: string
  type: string
  itemCount: number
  createdAt: string
}

export interface PlaylistItemDetail {
  id: number
  materialId: number
  materialTitle: string | null
  materialType: string | null
  materialFilePath: string | null
  materialThumbnail: string | null
  materialDuration: number | null
  sortOrder: number
  duration: number | null
}

export interface PlaylistDetail {
  id: number
  name: string
  type: string
  items: PlaylistItemDetail[]
  createdAt: string
}

export const getPlaylistList = (params: {
  page?: number
  size?: number
  type?: string
  keyword?: string
}) => {
  return http.get<PageResult<PlaylistListItem>>('/playlists', { params })
}

export const createPlaylist = (data: { name: string; type: string; items: PlaylistItemRequest[] }) => {
  return http.post<PlaylistDetail>('/playlists', data)
}

export const getPlaylistDetail = (id: number) => {
  return http.get<PlaylistDetail>(`/playlists/${id}`)
}

export const updatePlaylist = (
  id: number,
  data: { name: string; type: string; items: PlaylistItemRequest[] }
) => {
  return http.put<PlaylistDetail>(`/playlists/${id}`, data)
}

export const deletePlaylist = (id: number) => {
  return http.del<void>(`/playlists/${id}`)
}

export type { PageResult }
