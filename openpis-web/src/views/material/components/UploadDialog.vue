<template>
  <el-dialog v-model="visible" title="上传媒体素材" width="560px" :close-on-click-modal="false" @close="resetForm">
    <el-form :model="form" label-position="top">
      <el-form-item label="选择文件">
        <el-upload
          ref="uploadRef"
          action="#"
          :auto-upload="false"
          :on-change="handleFileChange"
          :on-remove="handleFileRemove"
          :limit="1"
          drag
          style="width: 100%"
        >
          <el-icon :size="34" color="var(--pis-primary)"><UploadFilled /></el-icon>
          <div class="el-upload__text">拖拽文件到此处，或 <em>点击选择文件</em></div>
          <template #tip>
            <div class="el-upload__tip">
              支持图片 (jpg/png/gif/webp ≤10MB)、视频 (mp4/mov/avi/mkv ≤200MB)、字幕文本 (txt ≤1MB)
            </div>
          </template>
        </el-upload>
      </el-form-item>

      <!-- 视频自动解析封面与时长预览 -->
      <div v-if="isVideo" class="video-meta-box">
        <div class="cover-preview">
          <img v-if="coverPreviewUrl" :src="coverPreviewUrl" alt="视频首帧封面" />
          <div v-else class="cover-placeholder">
            <el-icon :size="24"><VideoCamera /></el-icon>
            <span>{{ parsingMeta ? '解析首帧中...' : '未提取到封面' }}</span>
          </div>
        </div>
        <div class="video-meta-fields">
          <div class="meta-status">
            <span class="pis-pill" :class="parsingMeta ? 'pis-pill--warning' : 'pis-pill--success'">
              {{ parsingMeta ? '正在解析视频元数据...' : '浏览器已自动识别时长与封面' }}
            </span>
          </div>
          <el-form-item label="视频参考时长（秒）" style="margin-bottom: 0; margin-top: 8px">
            <el-input-number v-model="form.duration" :min="0" :max="86400" size="small" />
            <span class="tip-text">设为 0 时按浏览器实际播放结束事件自动衔接</span>
          </el-form-item>
        </div>
      </div>

      <el-form-item label="素材描述" style="margin-top: 12px">
        <el-input v-model="form.description" type="textarea" :rows="2" placeholder="可选：备注适用线路、站台或用途" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="loading" :disabled="parsingMeta" @click="handleSubmit">
        开始上传
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage, type UploadFile } from 'element-plus'
import { uploadMaterial } from '@/api/material'
import { extractVideoMetadata } from '@/utils/videoMeta'

const props = defineProps<{ visible: boolean }>()
const emit = defineEmits<{
  'update:visible': [value: boolean]
  success: []
}>()

const visible = computed({
  get: () => props.visible,
  set: (val) => emit('update:visible', val)
})

const uploadRef = ref<{ clearFiles: () => void }>()
const loading = ref(false)
const parsingMeta = ref(false)
const selectedFile = ref<File | null>(null)
const coverFile = ref<File | null>(null)
const coverPreviewUrl = ref<string | null>(null)

const form = reactive({
  description: '',
  duration: 0
})

const VIDEO_EXTS = ['mp4', 'avi', 'mov', 'mkv', 'flv']

const isVideo = computed(() => {
  if (!selectedFile.value) return false
  const name = selectedFile.value.name.toLowerCase()
  return VIDEO_EXTS.some((ext) => name.endsWith('.' + ext))
})

const revokeCoverPreview = () => {
  if (coverPreviewUrl.value) {
    URL.revokeObjectURL(coverPreviewUrl.value)
    coverPreviewUrl.value = null
  }
  coverFile.value = null
}

const handleFileChange = async (file: UploadFile) => {
  revokeCoverPreview()
  selectedFile.value = file.raw || null
  if (!selectedFile.value) return

  if (isVideo.value) {
    parsingMeta.value = true
    const currentFile = selectedFile.value
    const meta = await extractVideoMetadata(currentFile)
    if (selectedFile.value === currentFile) {
      if (meta.duration > 0) {
        form.duration = meta.duration
      }
      coverFile.value = meta.thumbnailFile
      coverPreviewUrl.value = meta.previewUrl
    } else if (meta.previewUrl) {
      URL.revokeObjectURL(meta.previewUrl)
    }
    parsingMeta.value = false
  }
}

const handleFileRemove = () => {
  revokeCoverPreview()
  selectedFile.value = null
  form.duration = 0
}

const handleSubmit = async () => {
  if (!selectedFile.value) {
    ElMessage.warning('请先选择要上传的媒体文件')
    return
  }
  loading.value = true
  try {
    await uploadMaterial(
      selectedFile.value,
      form.description.trim() || undefined,
      isVideo.value ? form.duration : undefined,
      isVideo.value ? coverFile.value : null
    )
    ElMessage.success('上传成功')
    emit('success')
    visible.value = false
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

const resetForm = () => {
  revokeCoverPreview()
  selectedFile.value = null
  parsingMeta.value = false
  form.description = ''
  form.duration = 0
  uploadRef.value?.clearFiles()
}
</script>

<style scoped>
.video-meta-box {
  display: flex;
  gap: 14px;
  padding: 12px;
  border-radius: 10px;
  background: var(--pis-surface-subtle);
  border: 1px solid var(--pis-border);
}

.cover-preview {
  width: 128px;
  height: 76px;
  border-radius: 8px;
  overflow: hidden;
  background: #0f172a;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
}

.cover-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  color: #94a3b8;
  font-size: 11px;
}

.video-meta-fields {
  flex: 1;
  min-width: 0;
}

.tip-text {
  display: block;
  margin-top: 4px;
  color: var(--pis-text-muted);
  font-size: 12px;
}
</style>
