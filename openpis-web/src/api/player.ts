import { http, playerHttp, type PageResult } from './request'

// ========== 播放端（无鉴权隔离客户端） ==========

export interface PlayerPlaylistItem {
  materialId: number
  title: string
  materialType: string
  url: string
  duration: number
}

export interface PlayerPlaylist {
  id: number
  name: string
  type: string
  items: PlayerPlaylistItem[]
}

export interface PlayerModule {
  moduleId: string
  name: string
  type: string
  x: number
  y: number
  w: number
  h: number
  zIndex: number
  playlist: PlayerPlaylist | null
}

export interface PlayerCurrent {
  planId: number
  planName: string
  targetScope?: string
  targetValue?: string | null
  programId: number
  programName: string
  playType: string
  layoutWidth: number
  layoutHeight: number
  version?: string
  serverTime?: string
  modules: PlayerModule[]
}

export interface DailyReportPoint {
  date: string
  count: number
}

export interface ProgramReportItem {
  programId: number | null
  name: string
  count: number
}

export interface MaterialReportItem {
  materialId: number | null
  title: string
  count: number
}

export interface DeviceReportItem {
  code: string
  name: string
  count: number
}

export interface PlayTypeReportItem {
  playType: string
  count: number
}

export const getPlayerCurrent = (code: string, at?: string) => {
  return playerHttp.get<PlayerCurrent | null>('/player/current', { params: { code, at } })
}

export const reportPlayLog = (
  logs: Array<{
    deviceCode: string
    programId: number | null
    materialId: number
    startedAt: string
    endedAt: string
  }>
) => {
  return playerHttp.post<void>('/player/log', logs)
}

export const sendHeartbeat = (
  code: string,
  name?: string,
  meta?: { lineName?: string; stationName?: string; groupTag?: string }
) => {
  return playerHttp.post<number>('/device/heartbeat', {
    code,
    name,
    ...meta
  })
}

// ========== 报表（管理端鉴权客户端） ==========

export const getReportDaily = (days = 7) => {
  return http.get<DailyReportPoint[]>('/report/daily', { params: { days } })
}

export const getReportProgram = () => {
  return http.get<ProgramReportItem[]>('/report/program')
}

export const getReportMaterial = (limit = 10) => {
  return http.get<MaterialReportItem[]>('/report/material', { params: { limit } })
}

export const getReportDevice = (limit = 10) => {
  return http.get<DeviceReportItem[]>('/report/device', { params: { limit } })
}

export const getReportPlayType = () => {
  return http.get<PlayTypeReportItem[]>('/report/play-type')
}

export type { PageResult }
