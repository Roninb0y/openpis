export const FILE_BASE: string =
  import.meta.env.VITE_FILE_BASE_URL || 'http://localhost:8080/uploads'

/**
 * 把后端返回的相对路径拼接为可访问的 URL
 */
export const getFileUrl = (path?: string | null): string => {
  if (!path) return ''
  if (path.startsWith('http://') || path.startsWith('https://')) return path
  return `${FILE_BASE}/${path.replace(/^\//, '').replace(/\\/g, '/')}`
}
