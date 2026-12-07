import { http } from './request'

export interface EmergencyActiveItem {
  planId: number
  planName: string
  programId: number
  programName: string
  targetScope: 'ALL' | 'LINE' | 'GROUP' | 'DEVICE' | string
  targetValue: string | null
  startDate: string
  endDate: string
  startTime: string
  endTime: string
  crossMidnight: boolean
  updatedAt: string
}

export interface EmergencyBroadcastRequest {
  mode: 'NOTICE' | 'PROGRAM'
  title?: string
  noticeText?: string
  programId?: number | null
  durationMinutes: number
  targetScope: 'ALL' | 'LINE' | 'GROUP' | 'DEVICE'
  targetValue?: string | null
}

export const getActiveEmergencies = () => {
  return http.get<EmergencyActiveItem[]>('/emergency/active')
}

export const broadcastEmergency = (data: EmergencyBroadcastRequest) => {
  return http.post<EmergencyActiveItem>('/emergency/broadcast', data)
}

export const stopEmergency = (planId: number) => {
  return http.post<void>(`/emergency/${planId}/stop`)
}
