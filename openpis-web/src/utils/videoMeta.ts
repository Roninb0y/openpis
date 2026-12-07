export interface VideoMetadataResult {
  duration: number
  thumbnailFile: File | null
  previewUrl: string | null
}

/**
 * 浏览器端零依赖提取视频时长（秒）与首帧封面图，无需服务端 FFmpeg。
 * 若浏览器不支持当前视频编码或超时，静默降级返回 { duration: 0, thumbnailFile: null }。
 */
export const extractVideoMetadata = (file: File): Promise<VideoMetadataResult> => {
  return new Promise((resolve) => {
    const objectUrl = URL.createObjectURL(file)
    const video = document.createElement('video')
    video.preload = 'metadata'
    video.muted = true
    video.playsInline = true

    let settled = false
    const cleanup = () => {
      video.removeAttribute('src')
      video.load()
      URL.revokeObjectURL(objectUrl)
    }

    const finish = (result: VideoMetadataResult) => {
      if (settled) return
      settled = true
      clearTimeout(timer)
      cleanup()
      resolve(result)
    }

    const timer = window.setTimeout(() => {
      finish({ duration: 0, thumbnailFile: null, previewUrl: null })
    }, 6000)

    video.onerror = () => {
      finish({ duration: 0, thumbnailFile: null, previewUrl: null })
    }

    video.onloadedmetadata = () => {
      const durationSec = Number.isFinite(video.duration) && video.duration > 0
        ? Math.max(1, Math.round(video.duration))
        : 0

      // 尝试定位到 0.5 秒处截帧，避免第 0 秒黑帧
      const seekTarget = durationSec > 1 ? Math.min(0.5, video.duration * 0.1) : 0
      try {
        video.currentTime = seekTarget
      } catch {
        finish({ duration: durationSec, thumbnailFile: null, previewUrl: null })
      }

      video.onseeked = () => {
        try {
          const vw = video.videoWidth || 640
          const vh = video.videoHeight || 360
          const targetW = Math.min(640, vw)
          const targetH = Math.max(1, Math.round((vh / vw) * targetW))

          const canvas = document.createElement('canvas')
          canvas.width = targetW
          canvas.height = targetH
          const ctx = canvas.getContext('2d')
          if (!ctx) {
            finish({ duration: durationSec, thumbnailFile: null, previewUrl: null })
            return
          }
          ctx.drawImage(video, 0, 0, targetW, targetH)
          canvas.toBlob(
            (blob) => {
              if (!blob) {
                finish({ duration: durationSec, thumbnailFile: null, previewUrl: null })
                return
              }
              const coverFile = new File([blob], 'cover.jpg', { type: 'image/jpeg' })
              const previewUrl = URL.createObjectURL(blob)
              finish({ duration: durationSec, thumbnailFile: coverFile, previewUrl })
            },
            'image/jpeg',
            0.82
          )
        } catch {
          finish({ duration: durationSec, thumbnailFile: null, previewUrl: null })
        }
      }
    }

    video.src = objectUrl
  })
}
