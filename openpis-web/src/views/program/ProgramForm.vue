<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">{{ isEdit ? '编辑栏目' : '新建栏目' }}</h1>
        <p class="pis-page-subtitle">选定版面布局并为各个区块绑定类型兼容的播表，实时预览站台屏幕呈现效果</p>
      </div>
      <div class="pis-page-actions">
        <el-button @click="handleCancel">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存栏目</el-button>
      </div>
    </div>

    <div class="pis-card" v-loading="loading">
      <el-form :model="form" :rules="rules" ref="formRef" label-position="top">
        <div class="base-grid">
          <el-form-item label="栏目名称" prop="name">
            <el-input v-model="form.name" placeholder="例如：1号线早高峰常态垫播栏目" />
          </el-form-item>

          <el-form-item label="关联布局" prop="layoutId">
            <el-select
              v-model="form.layoutId"
              placeholder="请选择布局"
              style="width: 100%"
              filterable
              @change="onLayoutChange"
            >
              <el-option
                v-for="item in layoutOptions"
                :key="item.id"
                :label="`${item.name}（${item.resolution} · ${item.moduleCount}区）`"
                :value="item.id"
              />
            </el-select>
          </el-form-item>

          <el-form-item label="播放优先级类型" prop="playType">
            <el-radio-group v-model="form.playType">
              <el-radio-button value="loop">日常垫播</el-radio-button>
              <el-radio-button value="insert">临时插播</el-radio-button>
              <el-radio-button value="emergency">紧急插播</el-radio-button>
            </el-radio-group>
          </el-form-item>
        </div>
      </el-form>
    </div>

    <div class="program-grid">
      <!-- 左侧：模块绑定表 -->
      <div class="pis-card">
        <div class="section-head">
          <span class="section-title">模块播表绑定 ({{ modules.length }} 个区块)</span>
          <span class="section-hint">点击右侧预览块可快速定位对应行</span>
        </div>

        <el-empty v-if="modules.length === 0" description="请先选择一个版面布局" :image-size="60" />

        <el-table v-else :data="modules" style="width: 100%; margin-top: 12px" :row-class-name="rowClassName">
          <el-table-column prop="moduleName" label="区块名称" width="130" show-overflow-tooltip />
          <el-table-column label="类型" width="84">
            <template #default="{ row }">
              <span class="pis-pill" :class="`pis-pill--${materialTypeMeta(row.moduleType).tone}`">
                {{ materialTypeMeta(row.moduleType).label }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="绑定播表">
            <template #default="{ row }">
              <el-select
                v-model="row.playlistId"
                placeholder="选择播表（留空则在屏端显示占位）"
                clearable
                filterable
                style="width: 100%"
                @focus="activeModuleId = row.moduleId"
              >
                <el-option
                  v-for="p in playlistsForModule(row.moduleType)"
                  :key="p.id"
                  :label="`${p.name}（${materialTypeMeta(p.type).label} · ${p.itemCount}项）`"
                  :value="p.id"
                />
              </el-select>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 右侧：终端屏幕仿真预览 -->
      <div class="pis-card">
        <div class="section-head">
          <span class="section-title">版面仿真预览</span>
          <span v-if="layoutDetail" class="pis-pill pis-pill--neutral font-mono-num">
            {{ layoutDetail.width }} × {{ layoutDetail.height }}
          </span>
        </div>

        <div v-if="layoutDetail" class="bezel-wrap">
          <div
            class="preview-canvas"
            :style="{
              width: previewWidth + 'px',
              height: Math.round((previewWidth * (layoutDetail.height || 1)) / (layoutDetail.width || 1)) + 'px'
            }"
          >
            <div
              v-for="mod in modules"
              :key="mod.moduleId"
              class="preview-module"
              :class="{ active: activeModuleId === mod.moduleId }"
              :style="moduleStyle(mod)"
              @click="activeModuleId = mod.moduleId"
            >
              <div class="pm-title">{{ mod.moduleName }}</div>
              <div class="pm-sub">
                {{ boundPlaylistLabel(mod.playlistId) }}
              </div>
            </div>
          </div>
        </div>
        <el-empty v-else description="选择布局后将在此显示版面结构" :image-size="60" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { getLayoutDetail, getLayoutList, type LayoutDetail, type LayoutListItem } from '@/api/layout'
import { getPlaylistList, type PlaylistListItem } from '@/api/playlist'
import { createProgram, getProgramDetail, updateProgram } from '@/api/program'
import { materialTypeMeta } from '@/utils/format'

const router = useRouter()
const route = useRoute()

const isEdit = computed(() => !!route.params.id)
const editId = computed(() => Number(route.params.id))

const formRef = ref<FormInstance>()
const loading = ref(false)
const saving = ref(false)
const activeModuleId = ref<string | null>(null)

const form = reactive({
  name: '',
  layoutId: null as number | null,
  playType: 'loop'
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入栏目名称', trigger: 'blur' }],
  layoutId: [{ required: true, message: '请选择布局', trigger: 'change' }],
  playType: [{ required: true, message: '请选择播放类型', trigger: 'change' }]
}

const layoutOptions = ref<LayoutListItem[]>([])
const layoutDetail = ref<LayoutDetail | null>(null)
const playlists = ref<PlaylistListItem[]>([])

interface ModuleRow {
  moduleId: string
  moduleName: string
  moduleType: string
  playlistId: number | null
}

const modules = ref<ModuleRow[]>([])
const previewWidth = 480

const allowedPlaylistType = (moduleType: string): string => {
  const map: Record<string, string> = {
    video: 'video',
    image: 'image',
    text: 'text',
    flash: 'image'
  }
  return map[moduleType] || 'image'
}

const playlistsForModule = (moduleType: string) => {
  const t = allowedPlaylistType(moduleType)
  return playlists.value.filter((p) => p.type === t)
}

const playlistMap = computed(() => new Map(playlists.value.map((p) => [p.id, p])))

const boundPlaylistLabel = (playlistId: number | null) => {
  if (!playlistId) return '未绑定播表'
  const p = playlistMap.value.get(playlistId)
  return p ? `${p.name} (${p.itemCount}项)` : `播表 #${playlistId}`
}

const rowClassName = ({ row }: { row: ModuleRow }) =>
  row.moduleId === activeModuleId.value ? 'active-binding-row' : ''

const onLayoutChange = async (layoutId: number) => {
  if (!layoutId) {
    layoutDetail.value = null
    modules.value = []
    return
  }
  try {
    const res = await getLayoutDetail(layoutId)
    layoutDetail.value = res.data
    const prevMap = new Map(modules.value.map((m) => [m.moduleId, m.playlistId]))
    modules.value = (res.data.modules || []).map((m) => ({
      moduleId: m.id,
      moduleName: m.name,
      moduleType: m.type,
      playlistId: prevMap.get(m.id) ?? null
    }))
  } catch {
    // 拦截器已提示
  }
}

const moduleStyle = (row: ModuleRow) => {
  const mod = layoutDetail.value?.modules.find((m) => m.id === row.moduleId)
  if (!mod) return {}
  const s = previewWidth / (layoutDetail.value?.width || 1)
  const colors: Record<string, string> = {
    video: '#10b981',
    image: '#2563eb',
    text: '#f59e0b',
    flash: '#6366f1'
  }
  const bound = !!row.playlistId
  return {
    left: (mod.x || 0) * s + 'px',
    top: (mod.y || 0) * s + 'px',
    width: (mod.w || 0) * s + 'px',
    height: (mod.h || 0) * s + 'px',
    zIndex: mod.zIndex || 1,
    background: bound ? colors[mod.type] || '#64748b' : '#475569',
    opacity: bound ? 0.92 : 0.45
  }
}

const loadData = async () => {
  loading.value = true
  try {
    const [layoutRes, playlistRes] = await Promise.all([
      getLayoutList({ page: 1, size: 100 }),
      getPlaylistList({ page: 1, size: 1000 })
    ])
    layoutOptions.value = layoutRes.data.content
    playlists.value = playlistRes.data.content

    if (isEdit.value) {
      const res = await getProgramDetail(editId.value)
      const detail = res.data
      form.name = detail.name
      form.layoutId = detail.layoutId
      form.playType = detail.playType
      await onLayoutChange(detail.layoutId)
      for (const mb of detail.modules || []) {
        const row = modules.value.find((m) => m.moduleId === mb.moduleId)
        if (row) row.playlistId = mb.playlistId
      }
    }
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

const handleSave = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
    saving.value = true

    const modulePlaylists = modules.value
      .filter((m) => m.playlistId)
      .map((m) => ({ moduleId: m.moduleId, playlistId: m.playlistId! }))

    const data = {
      name: form.name.trim(),
      layoutId: form.layoutId!,
      playType: form.playType,
      modulePlaylists
    }

    if (isEdit.value) {
      await updateProgram(editId.value, data)
      ElMessage.success('栏目已更新')
    } else {
      await createProgram(data)
      ElMessage.success('栏目已创建')
    }
    router.push('/dashboard/program')
  } catch {
    // 校验失败或拦截器已提示
  } finally {
    saving.value = false
  }
}

const handleCancel = () => router.push('/dashboard/program')

onMounted(() => loadData())
</script>

<style scoped>
.base-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0 20px;
}

.program-grid {
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  gap: 16px;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.section-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--pis-text);
}

.section-hint {
  font-size: 12px;
  color: var(--pis-text-muted);
}

.bezel-wrap {
  margin-top: 14px;
  padding: 14px;
  border-radius: 12px;
  background: #0f172a;
  display: flex;
  justify-content: center;
  overflow: auto;
}

.preview-canvas {
  position: relative;
  background: #1e293b;
  border: 1px solid #334155;
  overflow: hidden;
  flex-shrink: 0;
}

.preview-module {
  position: absolute;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 4px;
  color: #ffffff;
  border: 1px solid rgba(255, 255, 255, 0.55);
  text-align: center;
  overflow: hidden;
  cursor: pointer;
  transition: box-shadow 0.15s ease;
}

.preview-module.active {
  box-shadow: inset 0 0 0 2px #ffffff;
}

.pm-title {
  font-size: 12px;
  font-weight: 600;
}

.pm-sub {
  margin-top: 2px;
  font-size: 10.5px;
  opacity: 0.9;
}

:deep(.active-binding-row) {
  background: var(--pis-primary-soft) !important;
}

@media (max-width: 1100px) {
  .base-grid,
  .program-grid {
    grid-template-columns: 1fr;
  }
}
</style>
