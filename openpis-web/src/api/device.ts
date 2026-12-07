import { http, type PageResult } from './request'

export interface DeviceItem {
  id: number
  code: string
  name: string
  lineName: string | null
  stationName: string | null
  groupTag: string | null
  status: 'online' | 'offline' | string
  wsConnected: boolean
  lastHeartbeat: string | null
  currentProgramId: number | null
  currentProgramName: string | null
  currentPlanName: string | null
  lastIp: string | null
  updatedAt: string | null
}

export interface DeviceGroupOptions {
  lines: string[]
  groups: string[]
}

export interface DashboardSummary {
  totalDevices: number
  onlineDevices: number
  offlineDevices: number
  wsConnectedDevices: number
  activePlans: number
  activeEmergencyPlans: number
  todayPlayCount: number
  totalMaterials: number
  totalPlaylists: number
  totalLayouts: number
  totalPrograms: number
}

export const getDeviceList = (params: {
  page?: number
  size?: number
  status?: string
  lineName?: string
  groupTag?: string
  keyword?: string
}) => {
  return http.get<PageResult<DeviceItem>>('/devices', { params })
}

export const getDashboardSummary = () => {
  return http.get<DashboardSummary>('/devices/summary')
}

export const getDeviceGroups = () => {
  return http.get<DeviceGroupOptions>('/devices/groups')
}

export const createDevice = (data: {
  code: string
  name: string
  lineName?: string
  stationName?: string
  groupTag?: string
}) => {
  return http.post<DeviceItem>('/devices', data)
}

export const updateDevice = (
  id: number,
  data: {
    name?: string
    lineName?: string
    stationName?: string
    groupTag?: string
  }
) => {
  return http.put<DeviceItem>(`/devices/${id}`, data)
}

export const deleteDevice = (id: number) => {
  return http.del<void>(`/devices/${id}`)
}

export const reloadDevice = (code: string) => {
  return http.post<void>(`/devices/${encodeURIComponent(code)}/reload`)
}
