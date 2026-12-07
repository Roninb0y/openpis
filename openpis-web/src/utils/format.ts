export interface BadgeMeta {
  label: string
  tone: 'primary' | 'success' | 'warning' | 'danger' | 'info' | 'neutral'
}

export const formatDateTime = (s?: string | null): string => {
  if (!s) return '-'
  return s.replace('T', ' ').slice(0, 19)
}

export const formatRelativeTime = (s?: string | null): string => {
  if (!s) return '从未心跳'
  const parsed = new Date(s.replace(' ', 'T'))
  if (Number.isNaN(parsed.getTime())) return s
  const diffSec = Math.max(0, Math.floor((Date.now() - parsed.getTime()) / 1000))
  if (diffSec < 15) return '刚刚'
  if (diffSec < 60) return `${diffSec} 秒前`
  if (diffSec < 3600) return `${Math.floor(diffSec / 60)} 分钟前`
  if (diffSec < 86400) return `${Math.floor(diffSec / 3600)} 小时前`
  return `${Math.floor(diffSec / 86400)} 天前`
}

export const formatDuration = (seconds?: number | null): string => {
  if (!seconds || seconds <= 0) return '自然播完'
  const m = Math.floor(seconds / 60)
  const s = seconds % 60
  return m > 0 ? `${m}m ${s.toString().padStart(2, '0')}s` : `${s}s`
}

export const materialTypeMeta = (type?: string | null): BadgeMeta => {
  switch (type) {
    case 'video':
      return { label: '视频', tone: 'success' }
    case 'image':
      return { label: '图片', tone: 'primary' }
    case 'text':
      return { label: '字幕', tone: 'warning' }
    case 'flash':
      return { label: 'Flash', tone: 'info' }
    default:
      return { label: type || '未知', tone: 'neutral' }
  }
}

export const playTypeMeta = (playType?: string | null): BadgeMeta => {
  switch (playType) {
    case 'emergency':
      return { label: '紧急插播', tone: 'danger' }
    case 'insert':
      return { label: '临时插播', tone: 'warning' }
    case 'loop':
      return { label: '日常垫播', tone: 'primary' }
    default:
      return { label: playType || '未知', tone: 'neutral' }
  }
}

export const targetScopeMeta = (scope?: string | null, value?: string | null): BadgeMeta => {
  const s = (scope || 'ALL').toUpperCase()
  switch (s) {
    case 'LINE':
      return { label: `线路 · ${value || '-'}`, tone: 'info' }
    case 'GROUP':
      return { label: `屏组 · ${value || '-'}`, tone: 'warning' }
    case 'DEVICE':
      return { label: `终端 · ${value || '-'}`, tone: 'danger' }
    default:
      return { label: '全线终端', tone: 'neutral' }
  }
}

export const deviceStatusMeta = (status?: string | null): BadgeMeta => {
  if (status === 'online') {
    return { label: '在线', tone: 'success' }
  }
  return { label: '离线', tone: 'neutral' }
}
