<template>
  <el-dialog v-model="visible" title="媒体预览" width="760px">
    <div v-if="material" class="preview-content">
      <div class="preview-stage">
        <el-image
          v-if="material.type === 'image'"
          :src="getFileUrl(material.filePath)"
          fit="contain"
          style="width: 100%; max-height: 460px"
        />
        <video
          v-else-if="material.type === 'video'"
          :src="getFileUrl(material.filePath)"
          :poster="material.thumbnail ? getFileUrl(material.thumbnail) : undefined"
          controls
          style="width: 100%; max-height: 460px"
        />
        <pre v-else-if="material.type === 'text'" class="text-preview">{{ textContent }}</pre>
      </div>

      <div class="material-info">
        <div class="info-row">
          <span class="info-label">标题</span>
          <span class="info-val">{{ material.title }}</span>
        </div>
        <div class="info-row">
          <span class="info-label">类型</span>
          <span class="pis-pill" :class="`pis-pill--${materialTypeMeta(material.type).tone}`">
            {{ materialTypeMeta(material.type).label }}
          </span>
        </div>
        <div v-if="material.type === 'video'" class="info-row">
          <span class="info-label">参考时长</span>
          <span class="info-val font-mono-num">{{ formatDuration(material.duration) }}</span>
        </div>
        <div v-if="material.description" class="info-row">
          <span class="info-label">描述</span>
          <span class="info-val">{{ material.description }}</span>
        </div>
      </div>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { Material } from '@/api/material'
import { getFileUrl } from '@/utils/file'
import { formatDuration, materialTypeMeta } from '@/utils/format'

const props = defineProps<{
  visible: boolean
  material: Material | null
}>()

const emit = defineEmits<{
  'update:visible': [value: boolean]
}>()

const visible = computed({
  get: () => props.visible,
  set: (val) => emit('update:visible', val)
})

const textContent = ref('')
let fetchToken = 0

watch(
  [() => props.visible, () => props.material],
  async ([isOpen, mat]) => {
    const token = ++fetchToken
    if (!isOpen || !mat || mat.type !== 'text') {
      textContent.value = ''
      return
    }
    textContent.value = '正在加载文本内容...'
    try {
      const res = await fetch(getFileUrl(mat.filePath))
      if (!res.ok) throw new Error('HTTP ' + res.status)
      const txt = await res.text()
      if (token === fetchToken) {
        textContent.value = txt
      }
    } catch {
      if (token === fetchToken) {
        textContent.value = '读取文本失败，请检查文件访问路径配置'
      }
    }
  }
)
</script>

<style scoped>
.preview-stage {
  border-radius: 10px;
  overflow: hidden;
  background: var(--pis-surface-subtle);
  border: 1px solid var(--pis-border);
  padding: 10px;
  text-align: center;
}

.text-preview {
  margin: 0;
  text-align: left;
  max-height: 360px;
  overflow: auto;
  white-space: pre-wrap;
  padding: 12px;
  font-family: var(--pis-font-mono);
  font-size: 13px;
  color: var(--pis-text);
}

.material-info {
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid var(--pis-border);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.info-row {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 13.5px;
}

.info-label {
  width: 72px;
  color: var(--pis-text-muted);
  flex-shrink: 0;
}

.info-val {
  color: var(--pis-text);
  word-break: break-all;
}
</style>
