<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">{{ isEdit ? '编辑播表' : '新建播表' }}</h1>
        <p class="pis-page-subtitle">从左侧素材池挑选媒体加入播表，支持拖拽排序与自定义每项驻留时长</p>
      </div>
      <div class="pis-page-actions">
        <el-button @click="handleCancel">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存播表</el-button>
      </div>
    </div>

    <div class="pis-card">
      <el-form :model="form" :rules="rules" ref="formRef" label-position="top">
        <div class="base-grid">
          <el-form-item label="播表名称" prop="name">
            <el-input v-model="form.name" placeholder="例如：早高峰站台主视频播表" />
          </el-form-item>
          <el-form-item label="播表类型" prop="type">
            <el-select v-model="form.type" placeholder="请选择类型" style="width: 100%" @change="onTypeChange">
              <el-option label="视频播表（支持视频与图片混排）" value="video" />
              <el-option label="图片播表（纯图片轮播）" value="image" />
              <el-option label="字幕播表（纯文本滚动）" value="text" />
            </el-select>
          </el-form-item>
        </div>
      </el-form>
    </div>

    <div class="editor-grid">
      <!-- 左侧：素材池 -->
      <div class="pis-card pane-card">
        <div class="pane-head">
          <span class="pane-title">可用素材池 ({{ filteredMaterials.length }})</span>
          <el-input
            v-model="materialSearch"
            placeholder="搜索素材标题..."
            size="small"
            style="width: 190px"
            clearable
          />
        </div>

        <div class="pool-body" v-loading="materialLoading">
          <el-empty v-if="filteredMaterials.length === 0" description="暂无匹配类型的素材" :image-size="60" />
          <el-scrollbar v-else height="430px">
            <div
              v-for="item in filteredMaterials"
              :key="item.id"
              class="material-item"
              :class="{ selected: selectedMaterialIds.has(item.id) }"
              @click="toggleSelect(item)"
            >
              <div class="material-thumb">
                <img
                  v-if="item.type === 'image' || (item.type === 'video' && item.thumbnail)"
                  :src="getFileUrl(item.thumbnail || item.filePath)"
                  :alt="item.title"
                />
                <div v-else-if="item.type === 'video'" class="thumb-fallback thumb-fallback--video">
                  <el-icon :size="18"><VideoCamera /></el-icon>
                </div>
                <div v-else class="thumb-fallback thumb-fallback--text">
                  <el-icon :size="18"><Document /></el-icon>
                </div>
              </div>
              <div class="material-info">
                <div class="material-title" :title="item.title">{{ item.title }}</div>
                <div class="material-sub">
                  <span class="pis-pill" :class="`pis-pill--${materialTypeMeta(item.type).tone}`">
                    {{ materialTypeMeta(item.type).label }}
                  </span>
                  <span v-if="item.type === 'video'" class="font-mono-num dur-text">
                    {{ formatDuration(item.duration) }}
                  </span>
                </div>
              </div>
            </div>
          </el-scrollbar>
        </div>

        <div class="pane-foot">
          <el-button type="primary" :disabled="selectedMaterialIds.size === 0" style="width: 100%" @click="addToPlaylist">
            添加选中素材至播表 ({{ selectedMaterialIds.size }})
          </el-button>
        </div>
      </div>

      <!-- 右侧：播表编排序列 -->
      <div class="pis-card pane-card">
        <div class="pane-head">
          <div class="head-left">
            <span class="pane-title">播表序列 ({{ playlistItems.length }} 项)</span>
            <span class="pis-pill pis-pill--neutral font-mono-num">
              预估周期 {{ estimatedCycleText }}
            </span>
          </div>
          <el-button v-if="playlistItems.length > 0" size="small" type="danger" text @click="clearAll">
            清空全部
          </el-button>
        </div>

        <div class="sequence-body">
          <el-empty v-if="playlistItems.length === 0" description="从左侧选择素材添加到播表序列" :image-size="60" />

          <el-scrollbar v-else height="480px">
            <VueDraggable
              v-model="playlistItems"
              handle=".drag-handle"
              ghost-class="ghost-item"
              :animation="150"
              @end="onDragEnd"
            >
              <div
                v-for="(element, index) in playlistItems"
                :key="element.uid"
                class="playlist-item-card"
              >
                <div class="drag-handle" title="按住拖拽排序">
                  <el-icon><Rank /></el-icon>
                </div>
                <div class="item-order font-mono-num">{{ index + 1 }}</div>
                <div class="item-thumb">
                  <img
                    v-if="element.materialType === 'image' || (element.materialType === 'video' && element.thumbnail)"
                    :src="getFileUrl(element.thumbnail || element.filePath)"
                    :alt="element.materialTitle"
                  />
                  <div v-else-if="element.materialType === 'video'" class="thumb-fallback small thumb-fallback--video">
                    <el-icon :size="14"><VideoCamera /></el-icon>
                  </div>
                  <div v-else class="thumb-fallback small thumb-fallback--text">
                    <el-icon :size="14"><Document /></el-icon>
                  </div>
                </div>
                <div class="item-info">
                  <div class="item-title" :title="element.materialTitle">{{ element.materialTitle }}</div>
                  <span class="pis-pill" :class="`pis-pill--${materialTypeMeta(element.materialType).tone}`">
                    {{ materialTypeMeta(element.materialType).label }}
                  </span>
                </div>
                <div class="item-duration">
                  <el-input-number
                    v-model="element.duration"
                    :min="1"
                    :max="86400"
                    size="small"
                    placeholder="默认"
                    controls-position="right"
                    style="width: 100px"
                  />
                </div>
                <el-button size="small" type="danger" text @click="removeItem(index)">移除</el-button>
              </div>
            </VueDraggable>
          </el-scrollbar>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { VueDraggable } from 'vue-draggable-plus'
import { getMaterialList, type Material } from '@/api/material'
import {
  createPlaylist,
  getPlaylistDetail,
  updatePlaylist,
  type PlaylistItemRequest
} from '@/api/playlist'
import { getFileUrl } from '@/utils/file'
import { formatDuration, materialTypeMeta } from '@/utils/format'

const router = useRouter()
const route = useRoute()

const isEdit = computed(() => !!route.params.id)
const editId = computed(() => Number(route.params.id))

const formRef = ref<FormInstance>()
const saving = ref(false)
const materialLoading = ref(false)

const form = reactive({
  name: '',
  type: 'video'
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入播表名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择播表类型', trigger: 'change' }]
}

const isCompatible = (playlistType: string, materialType: string) => {
  if (playlistType === 'video') return materialType === 'video' || materialType === 'image'
  if (playlistType === 'image') return materialType === 'image'
  if (playlistType === 'text') return materialType === 'text'
  return false
}

const allMaterials = ref<Material[]>([])
const selectedMaterialIds = ref(new Set<number>())
const materialSearch = ref('')

const filteredMaterials = computed(() => {
  let list = allMaterials.value.filter((m) => isCompatible(form.type, m.type))
  if (materialSearch.value.trim()) {
    const kw = materialSearch.value.trim().toLowerCase()
    list = list.filter((m) => m.title.toLowerCase().includes(kw))
  }
  return list
})

const toggleSelect = (item: Material) => {
  const ids = new Set(selectedMaterialIds.value)
  if (ids.has(item.id)) ids.delete(item.id)
  else ids.add(item.id)
  selectedMaterialIds.value = ids
}

const loadMaterials = async () => {
  materialLoading.value = true
  try {
    const res = await getMaterialList({ page: 1, size: 1000 })
    allMaterials.value = res.data.content
  } catch {
    // 拦截器已提示
  } finally {
    materialLoading.value = false
  }
}

interface PlaylistItemLocal {
  uid: string
  materialId: number
  materialTitle: string
  materialType: string
  filePath: string
  thumbnail: string | null
  materialDuration: number | null
  sortOrder: number
  duration: number | undefined
}

let uidCounter = 1
const nextUid = () => `pi-${uidCounter++}`

const playlistItems = ref<PlaylistItemLocal[]>([])

const estimatedCycleText = computed(() => {
  if (playlistItems.value.length === 0) return '0s'
  let totalSec = 0
  for (const item of playlistItems.value) {
    if (item.duration && item.duration > 0) {
      totalSec += item.duration
    } else if (item.materialDuration && item.materialDuration > 0) {
      totalSec += item.materialDuration
    } else if (item.materialType === 'image') {
      totalSec += 10
    } else if (item.materialType === 'text') {
      totalSec += 30
    }
  }
  return formatDuration(totalSec) === '自然播完' ? '按视频实际时长' : formatDuration(totalSec)
})

const onTypeChange = () => {
  selectedMaterialIds.value = new Set()
  const before = playlistItems.value.length
  const kept = playlistItems.value.filter((item) => isCompatible(form.type, item.materialType))
  const removed = before - kept.length
  if (removed > 0) {
    kept.forEach((item, i) => {
      item.sortOrder = i
    })
    playlistItems.value = kept
    ElMessage.warning(`播表类型已切换，已自动移除 ${removed} 个不兼容素材`)
  }
}

const addToPlaylist = () => {
  const selected = allMaterials.value.filter((m) => selectedMaterialIds.value.has(m.id))
  const newItems: PlaylistItemLocal[] = selected.map((m, i) => ({
    uid: nextUid(),
    materialId: m.id,
    materialTitle: m.title,
    materialType: m.type,
    filePath: m.filePath,
    thumbnail: m.thumbnail,
    materialDuration: m.duration,
    sortOrder: playlistItems.value.length + i,
    duration: undefined
  }))
  playlistItems.value = [...playlistItems.value, ...newItems]
  selectedMaterialIds.value = new Set()
  ElMessage.success(`已添加 ${newItems.length} 个媒体`)
}

const removeItem = (index: number) => {
  playlistItems.value.splice(index, 1)
  playlistItems.value.forEach((item, i) => {
    item.sortOrder = i
  })
}

const clearAll = () => {
  playlistItems.value = []
}

const onDragEnd = () => {
  playlistItems.value.forEach((item, i) => {
    item.sortOrder = i
  })
}

const loadPlaylistForEdit = async () => {
  if (!isEdit.value) return
  try {
    const res = await getPlaylistDetail(editId.value)
    const detail = res.data
    form.name = detail.name
    form.type = detail.type
    playlistItems.value = (detail.items || []).map((item) => ({
      uid: nextUid(),
      materialId: item.materialId,
      materialTitle: item.materialTitle || '（素材已删除）',
      materialType: item.materialType || 'image',
      filePath: item.materialFilePath || '',
      thumbnail: item.materialThumbnail,
      materialDuration: item.materialDuration,
      sortOrder: item.sortOrder,
      duration: item.duration ?? undefined
    }))
  } catch {
    // 拦截器已提示
  }
}

const handleSave = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
    saving.value = true

    const items: PlaylistItemRequest[] = playlistItems.value.map((item, i) => ({
      materialId: item.materialId,
      sortOrder: i,
      duration: item.duration || undefined
    }))

    const data = { name: form.name.trim(), type: form.type, items }

    if (isEdit.value) {
      await updatePlaylist(editId.value, data)
      ElMessage.success('播表已更新')
    } else {
      await createPlaylist(data)
      ElMessage.success('播表已创建')
    }
    router.push('/dashboard/playlist')
  } catch {
    // 校验失败或拦截器已提示
  } finally {
    saving.value = false
  }
}

const handleCancel = () => router.push('/dashboard/playlist')

onMounted(() => {
  loadMaterials()
  loadPlaylistForEdit()
})
</script>

<style scoped>
.base-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 20px;
}

.editor-grid {
  display: grid;
  grid-template-columns: 1fr 1.15fr;
  gap: 16px;
}

.pane-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.pane-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.head-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.pane-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--pis-text);
}

.material-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 9px 12px;
  border: 1px solid var(--pis-border);
  border-radius: 10px;
  margin-bottom: 8px;
  cursor: pointer;
  background: var(--pis-surface);
  transition: all 0.15s ease;
}

.material-item:hover {
  border-color: var(--pis-border-strong);
  background: var(--pis-surface-hover);
}

.material-item.selected {
  border-color: var(--pis-primary);
  background: var(--pis-primary-soft);
}

.material-thumb,
.item-thumb {
  width: 60px;
  height: 40px;
  border-radius: 6px;
  overflow: hidden;
  flex-shrink: 0;
  background: #0f172a;
}

.item-thumb {
  width: 48px;
  height: 34px;
}

.material-thumb img,
.item-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.thumb-fallback {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.thumb-fallback--video {
  color: #34d399;
  background: #064e3b;
}

.thumb-fallback--text {
  color: #fbbf24;
  background: #451a03;
}

.material-info,
.item-info {
  flex: 1;
  min-width: 0;
}

.material-title,
.item-title {
  font-size: 13px;
  font-weight: 500;
  color: var(--pis-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-bottom: 4px;
}

.material-sub {
  display: flex;
  align-items: center;
  gap: 8px;
}

.dur-text {
  font-size: 11.5px;
  color: var(--pis-text-muted);
}

.playlist-item-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--pis-border);
  border-radius: 10px;
  margin-bottom: 8px;
  background: var(--pis-surface);
}

.ghost-item {
  opacity: 0.45;
  border: 2px dashed var(--pis-primary);
}

.drag-handle {
  cursor: grab;
  color: var(--pis-text-muted);
}

.item-order {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--pis-primary-soft);
  color: var(--pis-primary);
  font-size: 12px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

@media (max-width: 980px) {
  .base-grid,
  .editor-grid {
    grid-template-columns: 1fr;
  }
}
</style>
