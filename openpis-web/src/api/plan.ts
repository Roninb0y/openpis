import { http, type PageResult } from './request'

export interface ScheduleItem {
  programId: number
  dayOfWeek?: number | null
  startTime: string
  endTime: string
  crossMidnight?: boolean
}

export interface PlanListItem {
  id: number
  name: string
  planType: 'daily' | 'weekly'
  targetScope: 'ALL' | 'LINE' | 'GROUP' | 'DEVICE' | string
  targetValue: string | null
  startDate: string
  endDate: string
  status: number
  itemCount: number
  createdAt: string
  updatedAt: string
}

export interface ScheduleItemDetail extends ScheduleItem {
  programName: string
  playType: string
}

export interface PlanDetail {
  id: number
  name: string
  planType: 'daily' | 'weekly'
  targetScope: 'ALL' | 'LINE' | 'GROUP' | 'DEVICE' | string
  targetValue: string | null
  startDate: string
  endDate: string
  status: number
  items: ScheduleItemDetail[]
  createdAt: string
  updatedAt: string
}

export interface PlanSavePayload {
  name: string
  planType: string
  targetScope?: string
  targetValue?: string | null
  startDate: string
  endDate: string
  schedule: { items: ScheduleItem[] }
}

export const getPlanList = (params: {
  page?: number
  size?: number
  status?: number
  keyword?: string
}) => {
  return http.get<PageResult<PlanListItem>>('/plans', { params })
}

export const createPlan = (data: PlanSavePayload) => {
  return http.post<PlanDetail>('/plans', data)
}

export const getPlanDetail = (id: number) => {
  return http.get<PlanDetail>(`/plans/${id}`)
}

export const updatePlan = (id: number, data: PlanSavePayload) => {
  return http.put<PlanDetail>(`/plans/${id}`, data)
}

export const deletePlan = (id: number) => {
  return http.del<void>(`/plans/${id}`)
}

export const publishPlan = (id: number) => {
  return http.post<void>(`/plans/${id}/publish`)
}

export const unpublishPlan = (id: number) => {
  return http.post<void>(`/plans/${id}/unpublish`)
}

export type { PageResult }
