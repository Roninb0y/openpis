<template>
  <div class="studio-page">
    <!-- 顶部工作室工具栏 -->
    <div class="studio-topbar pis-card">
      <div class="topbar-left">
        <el-button text @click="handleCancel">
          <el-icon style="margin-right: 4px"><ArrowLeft /></el-icon>返回列表
        </el-button>
        <el-divider direction="vertical" />
        <el-form :model="form" :rules="rules" ref="formRef" inline class="inline-meta">
          <el-form-item prop="name" style="margin-bottom: 0">
            <el-input v-model="form.name" placeholder="输入布局名称..." style="width: 210px" />
          </el-form-item>
          <el-form-item prop="resolution" style="margin-bottom: 0">
            <el-select v-model="form.resolution" style="width: 195px" @change="onResolutionChange">
              <el-option label="1920 × 1080 (横屏 16:9)" value="1920x1080" />
              <el-option label="1080 × 1920 (竖屏 9:16)" value="1080x1920" />
              <el-option label="1920 × 360 (车载条形屏)" value="1920x360" />
              <el-option label="1366 × 768 (标准横屏)" value="1366x768" />
              <el-option label="1024 × 768 (4:3 屏)" value="1024x768" />
              <el-option label="800 × 600 (小屏)" value="800x600" />
            </el-select>
          </el-form-item>
        </el-form>
      </div>

      <div class="topbar-right">
        <el-dropdown trigger="click" @command="applyTemplate">
          <el-button plain size="small">
            轨交模板 <el-icon style="margin-left: 4px"><ArrowDown /></el-icon>
          </el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="station-3zone">站台三区标准版面 (1920×1080)</el-dropdown-item>
              <el-dropdown-item command="train-bar">车载导乘条形屏 (1920×360)</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

        <el-tooltip content="开启 20px 网格吸附">
          <el-button
            size="small"
            :type="snapEnabled ? 'primary' : 'default'"
            :plain="!snapEnabled"
            @click="snapEnabled = !snapEnabled"
          >
            网格吸附
          </el-button>
        </el-tooltip>

        <el-button-group size="small">
          <el-button :disabled="zoomFactor <= 0.6" @click="adjustZoom(-0.15)">-</el-button>
          <el-button @click="zoomFactor = 1">{{ Math.round(zoomFactor * 100) }}%</el-button>
          <el-button :disabled="zoomFactor >= 1.4" @click="adjustZoom(0.15)">+</el-button>
        </el-button-group>

        <el-button-group size="small">
          <el-button :disabled="historyIndex <= 0" @click="undo" title="撤销 (Ctrl+Z)">撤销</el-button>
          <el-button :disabled="historyIndex >= history.length - 1" @click="redo" title="重做 (Ctrl+Y)">重做</el-button>
        </el-button-group>

        <el-button type="primary" :loading="saving" @click="handleSave">
          <el-icon style="margin-right: 4px"><Check /></el-icon>保存布局
        </el-button>
      </div>
    </div>

    <!-- 三栏工作台主体 -->
    <div class="studio-workspace">
      <!-- 左栏：快速添加与图层栈（按 zIndex 降序展示） -->
      <aside class="studio-pane left-pane pis-card">
        <div class="pane-section">
          <div class="pane-title">添加区块</div>
          <div class="add-grid">
            <button type="button" class="add-chip add-chip--video" @click="addModule('video')">+ 视频区</button>
            <button type="button" class="add-chip add-chip--image" @click="addModule('image')">+ 图片区</button>
            <button type="button" class="add-chip add-chip--text" @click="addModule('text')">+ 字幕区</button>
            <button type="button" class="add-chip add-chip--flash" @click="addModule('flash')">+ Flash</button>
          </div>
        </div>

        <div class="pane-section layers-section">
          <div class="pane-header">
            <span class="pane-title">图层栈 ({{ modules.length }})</span>
            <span class="pane-hint">顶层优先</span>
          </div>

          <el-empty v-if="layersDescending.length === 0" description="暂无模块，点击上方添加" :image-size="52" />

          <div v-else class="layer-list">
            <div
              v-for="(mod, idx) in layersDescending"
              :key="mod.id"
              class="layer-item"
              :class="{ active: selectedModuleId === mod.id }"
              @click="selectModule(mod.id)"
            >
              <span class="layer-dot" :style="{ background: typeColors[mod.type] || '#94a3b8' }"></span>
              <div class="layer-meta">
                <div class="layer-name">{{ mod.name }}</div>
                <div class="layer-sub font-mono-num">
                  {{ typeLabel(mod.type) }} · {{ mod.w }}×{{ mod.h }}
                </div>
              </div>
              <div class="layer-actions" @click.stop>
                <el-button
                  text
                  size="small"
                  :disabled="idx === 0"
                  title="上移一层"
                  @click="moveLayer(mod, 'up')"
                >↑</el-button>
                <el-button
                  text
                  size="small"
                  :disabled="idx === layersDescending.length - 1"
                  title="下移一层"
                  @click="moveLayer(mod, 'down')"
                >↓</el-button>
              </div>
            </div>
          </div>
        </div>
      </aside>

      <!-- 中栏：Konva 暗色画布区 -->
      <section class="studio-canvas-area" @click="closeContextMenu">
        <div class="canvas-status-bar font-mono-num">
          <span>画布 {{ layoutWidth }} × {{ layoutHeight }} px</span>
          <span>缩放 {{ Math.round(scale * 100) }}%</span>
          <span>快捷键：Del 删除 · 方向键微调 · Ctrl+Z 撤销</span>
        </div>

        <div class="canvas-scroll">
          <div class="canvas-wrapper" ref="canvasWrapperRef">
            <v-stage ref="stageRef" :config="stageConfig" @mousedown="handleStageMouseDown">
              <v-layer>
                <v-rect :config="bgRect" />
                <v-line v-for="(line, i) in gridLines" :key="'g-' + i" :config="line" />
                <v-group
                  v-for="mod in sortedModules"
                  :key="mod.id"
                  :config="groupConfig(mod)"
                  @dragend="onDragEnd(mod, $event)"
                  @click="selectModule(mod.id)"
                  @tap="selectModule(mod.id)"
                  @contextmenu="onModuleContextMenu(mod, $event)"
                >
                  <v-rect :config="getModRect(mod)" />
                  <v-text :config="getModText(mod)" />
                </v-group>
                <v-transformer ref="transformerRef" :config="transformerConfig" />
              </v-layer>
            </v-stage>

            <div
              v-if="contextMenu.visible"
              class="context-menu"
              :style="{ left: contextMenu.x + 'px', top: contextMenu.y + 'px' }"
            >
              <div class="menu-item" @click="setModuleType('video')">设为视频区</div>
              <div class="menu-item" @click="setModuleType('image')">设为图片区</div>
              <div class="menu-item" @click="setModuleType('text')">设为字幕区</div>
              <div class="menu-item" @click="setModuleType('flash')">设为 Flash 占位</div>
            </div>
          </div>
        </div>
      </section>

      <!-- 右栏：属性检查器 -->
      <aside class="studio-pane right-pane pis-card">
        <div class="pane-title">属性检查器</div>

        <div v-if="!selectedModule" class="inspector-empty">
          <el-empty description="在画布或左侧图层中选中一个区块以编辑精确坐标与层级" :image-size="60" />
        </div>

        <div v-else class="inspector-body">
          <el-form label-position="top" size="small">
            <el-form-item label="模块名称">
              <el-input v-model="selectedModule.name" @change="commitSnapshot" />
            </el-form-item>

            <el-form-item label="媒体类型">
              <el-radio-group v-model="selectedModule.type" size="small" @change="commitSnapshot">
                <el-radio-button value="video">视频</el-radio-button>
                <el-radio-button value="image">图片</el-radio-button>
                <el-radio-button value="text">字幕</el-radio-button>
                <el-radio-button value="flash">Flash</el-radio-button>
              </el-radio-group>
            </el-form-item>

            <div class="coord-grid">
              <el-form-item label="X (px)">
                <el-input-number
                  v-model="selectedModule.x"
                  :min="0"
                  :max="Math.max(0, layoutWidth - selectedModule.w)"
                  controls-position="right"
                  style="width: 100%"
                  @change="commitSnapshot"
                />
              </el-form-item>
              <el-form-item label="Y (px)">
                <el-input-number
                  v-model="selectedModule.y"
                  :min="0"
                  :max="Math.max(0, layoutHeight - selectedModule.h)"
                  controls-position="right"
                  style="width: 100%"
                  @change="commitSnapshot"
                />
              </el-form-item>
              <el-form-item label="宽 W (px)">
                <el-input-number
                  v-model="selectedModule.w"
                  :min="50"
                  :max="layoutWidth"
                  controls-position="right"
                  style="width: 100%"
                  @change="onDimensionChange"
                />
              </el-form-item>
              <el-form-item label="高 H (px)">
                <el-input-number
                  v-model="selectedModule.h"
                  :min="50"
                  :max="layoutHeight"
                  controls-position="right"
                  style="width: 100%"
                  @change="onDimensionChange"
                />
              </el-form-item>
            </div>

            <el-form-item label="快速对齐">
              <div class="align-row">
                <el-button size="small" plain @click="alignModule('centerX')">水平居中</el-button>
                <el-button size="small" plain @click="alignModule('centerY')">垂直居中</el-button>
                <el-button size="small" plain @click="alignModule('fill')">铺满画布</el-button>
              </div>
            </el-form-item>

            <el-form-item label="图层顺序">
              <el-button-group size="small" style="width: 100%; display: flex">
                <el-button style="flex: 1" :disabled="selectedLayerIdx === 0" @click="moveLayer(selectedModule, 'top')">置顶</el-button>
                <el-button style="flex: 1" :disabled="selectedLayerIdx === 0" @click="moveLayer(selectedModule, 'up')">上移</el-button>
                <el-button style="flex: 1" :disabled="selectedLayerIdx === layersDescending.length - 1" @click="moveLayer(selectedModule, 'down')">下移</el-button>
                <el-button style="flex: 1" :disabled="selectedLayerIdx === layersDescending.length - 1" @click="moveLayer(selectedModule, 'bottom')">置底</el-button>
              </el-button-group>
            </el-form-item>
          </el-form>

          <el-button type="danger" plain size="small" style="width: 100%; margin-top: 8px" @click="deleteModule">
            删除该模块
          </el-button>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import type Konva from 'konva'
import { createLayout, getLayoutDetail, updateLayout, type ModuleConfig } from '@/api/layout'

interface StageRefProxy {
  getStage: () => Konva.Stage
}

const router = useRouter()
const route = useRoute()
const isEdit = computed(() => !!route.params.id)
const editId = computed(() => Number(route.params.id))

const formRef = ref<FormInstance>()
const saving = ref(false)
const stageRef = ref<StageRefProxy | null>(null)
const transformerRef = ref<StageRefProxy | null>(null)
const canvasWrapperRef = ref<HTMLElement | null>(null)

const form = reactive({
  name: '',
  resolution: '1920x1080'
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入布局名称', trigger: 'blur' }]
}

const resolutionMap: Record<string, { w: number; h: number }> = {
  '1920x1080': { w: 1920, h: 1080 },
  '1080x1920': { w: 1080, h: 1920 },
  '1920x360': { w: 1920, h: 360 },
  '1366x768': { w: 1366, h: 768 },
  '1024x768': { w: 1024, h: 768 },
  '800x600': { w: 800, h: 600 }
}

const layoutWidth = computed(() => resolutionMap[form.resolution]?.w || 1920)
const layoutHeight = computed(() => resolutionMap[form.resolution]?.h || 1080)

const snapEnabled = ref(true)
const SNAP_STEP = 20
const zoomFactor = ref(1)

// 自适应基础缩放：确保横屏与竖屏都在工作台内舒适可见
const baseScale = computed(() => Math.min(720 / layoutWidth.value, 460 / layoutHeight.value))
const scale = computed(() => baseScale.value * zoomFactor.value)

const stageConfig = computed(() => ({
  width: Math.round(layoutWidth.value * scale.value),
  height: Math.round(layoutHeight.value * scale.value)
}))

const bgRect = computed(() => ({
  width: stageConfig.value.width,
  height: stageConfig.value.height,
  fill: '#f1f5f9',
  listening: false
}))

const gridLines = computed(() => {
  if (!snapEnabled.value) return []
  const lines: Array<{ points: number[]; stroke: string; strokeWidth: number; listening: boolean }> = []
  const step = 120
  for (let x = step; x < layoutWidth.value; x += step) {
    lines.push({
      points: [x * scale.value, 0, x * scale.value, stageConfig.value.height],
      stroke: 'rgba(148, 163, 184, 0.25)',
      strokeWidth: 1,
      listening: false
    })
  }
  for (let y = step; y < layoutHeight.value; y += step) {
    lines.push({
      points: [0, y * scale.value, stageConfig.value.width, y * scale.value],
      stroke: 'rgba(148, 163, 184, 0.25)',
      strokeWidth: 1,
      listening: false
    })
  }
  return lines
})

const adjustZoom = (delta: number) => {
  zoomFactor.value = Math.min(1.4, Math.max(0.6, Number((zoomFactor.value + delta).toFixed(2))))
}

// ========== 模块与撤销/重做历史 ==========

const modules = ref<ModuleConfig[]>([])
const selectedModuleId = ref<string | null>(null)
let moduleCounter = 1

const history = ref<string[]>(['[]'])
const historyIndex = ref(0)

const commitSnapshot = () => {
  const snapshot = JSON.stringify(modules.value)
  if (history.value[historyIndex.value] === snapshot) return
  const next = history.value.slice(0, historyIndex.value + 1)
  next.push(snapshot)
  if (next.length > 30) next.shift()
  history.value = next
  historyIndex.value = next.length - 1
}

const undo = () => {
  if (historyIndex.value <= 0) return
  historyIndex.value--
  modules.value = JSON.parse(history.value[historyIndex.value])
  selectedModuleId.value = null
}

const redo = () => {
  if (historyIndex.value >= history.value.length - 1) return
  historyIndex.value++
  modules.value = JSON.parse(history.value[historyIndex.value])
  selectedModuleId.value = null
}

// 画布渲染需按 zIndex 升序（后者覆盖前者），左侧图层栈按降序（顶层在最前）
const sortedModules = computed(() => [...modules.value].sort((a, b) => a.zIndex - b.zIndex))
const layersDescending = computed(() => [...modules.value].sort((a, b) => b.zIndex - a.zIndex))
const selectedModule = computed(() => modules.value.find((m) => m.id === selectedModuleId.value) || null)
const selectedLayerIdx = computed(() =>
  selectedModuleId.value ? layersDescending.value.findIndex((m) => m.id === selectedModuleId.value) : -1
)

const clamp = (v: number, min: number, max: number) => Math.min(Math.max(v, min), Math.max(max, min))
const snap = (v: number) => (snapEnabled.value ? Math.round(v / SNAP_STEP) * SNAP_STEP : Math.round(v))

const addModule = (type: ModuleConfig['type']) => {
  const id = `m${moduleCounter++}`
  const w = Math.max(120, Math.round(layoutWidth.value / 3))
  const h = Math.max(80, Math.round(layoutHeight.value / 3))
  const maxZ = modules.value.length > 0 ? Math.max(...modules.value.map((m) => m.zIndex)) : 0
  modules.value.push({
    id,
    name: `${typeLabel(type)}区${modules.value.length + 1}`,
    type,
    x: snap(40),
    y: snap(40),
    w: Math.min(w, layoutWidth.value),
    h: Math.min(h, layoutHeight.value),
    zIndex: maxZ + 1
  })
  selectModule(id)
  commitSnapshot()
}

const deleteModule = () => {
  if (!selectedModuleId.value) return
  modules.value = modules.value.filter((m) => m.id !== selectedModuleId.value)
  selectedModuleId.value = null
  clearTransformer()
  commitSnapshot()
}

const selectModule = (id: string) => {
  selectedModuleId.value = id
}

const clearTransformer = () => {
  const transformer = transformerRef.value?.getStage()?.findOne('Transformer') as Konva.Transformer | undefined
  if (transformer) transformer.nodes([])
}

const handleStageMouseDown = (e: Konva.KonvaEventObject<MouseEvent>) => {
  if (e.target === e.target.getStage()) {
    selectedModuleId.value = null
    clearTransformer()
  }
}

const groupConfig = (mod: ModuleConfig) => ({
  id: mod.id,
  x: clamp(mod.x, 0, layoutWidth.value - mod.w) * scale.value,
  y: clamp(mod.y, 0, layoutHeight.value - mod.h) * scale.value,
  width: mod.w * scale.value,
  height: mod.h * scale.value,
  draggable: true
})

const onDragEnd = (mod: ModuleConfig, e: Konva.KonvaEventObject<DragEvent>) => {
  const rawX = e.target.x() / scale.value
  const rawY = e.target.y() / scale.value
  mod.x = clamp(snap(rawX), 0, layoutWidth.value - mod.w)
  mod.y = clamp(snap(rawY), 0, layoutHeight.value - mod.h)
  e.target.x(mod.x * scale.value)
  e.target.y(mod.y * scale.value)
  commitSnapshot()
}

const onDimensionChange = () => {
  if (!selectedModule.value) return
  const m = selectedModule.value
  m.w = clamp(m.w, 50, layoutWidth.value)
  m.h = clamp(m.h, 50, layoutHeight.value)
  m.x = clamp(m.x, 0, layoutWidth.value - m.w)
  m.y = clamp(m.y, 0, layoutHeight.value - m.h)
  commitSnapshot()
}

const alignModule = (mode: 'centerX' | 'centerY' | 'fill') => {
  if (!selectedModule.value) return
  const m = selectedModule.value
  if (mode === 'centerX') {
    m.x = Math.round((layoutWidth.value - m.w) / 2)
  } else if (mode === 'centerY') {
    m.y = Math.round((layoutHeight.value - m.h) / 2)
  } else {
    m.x = 0
    m.y = 0
    m.w = layoutWidth.value
    m.h = layoutHeight.value
  }
  commitSnapshot()
}

// ========== 修正后的图层顺序调整（与降序列表完全一致） ==========

const moveLayer = (mod: ModuleConfig, dir: 'top' | 'up' | 'down' | 'bottom') => {
  const ordered = [...layersDescending.value]
  const idx = ordered.findIndex((m) => m.id === mod.id)
  if (idx === -1) return

  if (dir === 'top' && idx > 0) {
    ordered.splice(idx, 1)
    ordered.unshift(mod)
  } else if (dir === 'up' && idx > 0) {
    ;[ordered[idx - 1], ordered[idx]] = [ordered[idx], ordered[idx - 1]]
  } else if (dir === 'down' && idx < ordered.length - 1) {
    ;[ordered[idx], ordered[idx + 1]] = [ordered[idx + 1], ordered[idx]]
  } else if (dir === 'bottom' && idx < ordered.length - 1) {
    ordered.splice(idx, 1)
    ordered.push(mod)
  } else {
    return
  }

  const total = ordered.length
  ordered.forEach((item, i) => {
    item.zIndex = total - i
  })
  modules.value = [...modules.value]
  commitSnapshot()
}

// ========== 右键菜单 ==========

const contextMenu = reactive({ visible: false, x: 0, y: 0, moduleId: '' })

const onModuleContextMenu = (mod: ModuleConfig, e: Konva.KonvaEventObject<PointerEvent>) => {
  e.evt.preventDefault()
  e.cancelBubble = true
  selectModule(mod.id)
  const rect = canvasWrapperRef.value?.getBoundingClientRect()
  if (!rect) return
  contextMenu.moduleId = mod.id
  contextMenu.x = e.evt.clientX - rect.left
  contextMenu.y = e.evt.clientY - rect.top
  contextMenu.visible = true
}

const closeContextMenu = () => {
  contextMenu.visible = false
}

const setModuleType = (type: ModuleConfig['type']) => {
  const mod = modules.value.find((m) => m.id === contextMenu.moduleId)
  if (mod) {
    mod.type = type
    commitSnapshot()
  }
  contextMenu.visible = false
}

// ========== 预设模板 ==========

const applyTemplate = (cmd: string) => {
  if (cmd === 'station-3zone') {
    form.resolution = '1920x1080'
    if (!form.name) form.name = '站台三区标准版面'
    modules.value = [
      { id: 'm1', name: '主视频宣传区', type: 'video', x: 0, y: 0, w: 1360, h: 920, zIndex: 1 },
      { id: 'm2', name: '右侧导乘海报区', type: 'image', x: 1360, y: 0, w: 560, h: 920, zIndex: 2 },
      { id: 'm3', name: '底部滚动字幕区', type: 'text', x: 0, y: 920, w: 1920, h: 160, zIndex: 3 }
    ]
    moduleCounter = 4
  } else if (cmd === 'train-bar') {
    form.resolution = '1920x360'
    if (!form.name) form.name = '车载动态地图条形屏'
    modules.value = [
      { id: 'm1', name: '线路站点图区', type: 'image', x: 0, y: 0, w: 1440, h: 360, zIndex: 1 },
      { id: 'm2', name: '到站提示字幕区', type: 'text', x: 1440, y: 0, w: 480, h: 360, zIndex: 2 }
    ]
    moduleCounter = 3
  }
  selectedModuleId.value = null
  clearTransformer()
  commitSnapshot()
  ElMessage.success('已套用轨交标准模板')
}

// ========== Transformer ==========

interface TransformerBox {
  x: number
  y: number
  width: number
  height: number
  rotation: number
}

const transformerConfig = {
  keepRatio: false,
  enabledAnchors: ['top-left', 'top-right', 'bottom-left', 'bottom-right'],
  boundBoxFunc: (oldBox: TransformerBox, newBox: TransformerBox) => {
    if (newBox.width < 30 || newBox.height < 30) return oldBox
    return newBox
  }
}

watch(selectedModuleId, async (id) => {
  await nextTick()
  const stage = stageRef.value?.getStage()
  const transformer = transformerRef.value?.getStage()?.findOne('Transformer') as Konva.Transformer | undefined
  if (!stage || !transformer) return

  if (id) {
    const nodes = stage.find(`#${id}`)
    if (nodes.length > 0) {
      const node = nodes[0]
      transformer.nodes([node])
      node.off('transformend')
      node.on('transformend', () => {
        const mod = modules.value.find((m) => m.id === id)
        if (mod) {
          const newW = clamp(snap((node.width() * node.scaleX()) / scale.value), 50, layoutWidth.value)
          const newH = clamp(snap((node.height() * node.scaleY()) / scale.value), 50, layoutHeight.value)
          mod.x = clamp(snap(node.x() / scale.value), 0, layoutWidth.value - newW)
          mod.y = clamp(snap(node.y() / scale.value), 0, layoutHeight.value - newH)
          mod.w = newW
          mod.h = newH
          node.scaleX(1)
          node.scaleY(1)
          node.x(mod.x * scale.value)
          node.y(mod.y * scale.value)
          commitSnapshot()
        }
      })
    }
  } else {
    transformer.nodes([])
  }
})

// ========== 渲染配置 ==========

const typeColors: Record<string, string> = {
  video: '#10b981',
  image: '#2563eb',
  text: '#f59e0b',
  flash: '#6366f1'
}

const typeLabel = (t: string) => ({ video: '视频', image: '图片', text: '字幕', flash: 'Flash' })[t] || t

const getModRect = (mod: ModuleConfig) => ({
  width: mod.w * scale.value,
  height: mod.h * scale.value,
  fill: typeColors[mod.type] || '#64748b',
  opacity: 0.88,
  stroke: selectedModuleId.value === mod.id ? '#0f172a' : 'rgba(255,255,255,0.65)',
  strokeWidth: selectedModuleId.value === mod.id ? 2.5 : 1,
  cornerRadius: 4,
  listening: true
})

const getModText = (mod: ModuleConfig) => ({
  text: `${mod.name}\n(${typeLabel(mod.type)} · ${mod.w}×${mod.h})`,
  fontSize: Math.max(11, Math.round(13 * scale.value * 2)),
  fill: '#ffffff',
  width: mod.w * scale.value,
  height: mod.h * scale.value,
  padding: 6,
  align: 'center',
  verticalAlign: 'middle',
  listening: false
})

const onResolutionChange = () => {
  selectedModuleId.value = null
  clearTransformer()
}

// ========== 键盘快捷键 ==========

const onKeyDown = (e: KeyboardEvent) => {
  const active = document.activeElement as HTMLElement | null
  if (
    active &&
    (active.tagName === 'INPUT' ||
      active.tagName === 'TEXTAREA' ||
      active.tagName === 'SELECT' ||
      active.isContentEditable)
  ) {
    return
  }

  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'z') {
    e.preventDefault()
    if (e.shiftKey) redo()
    else undo()
    return
  }
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'y') {
    e.preventDefault()
    redo()
    return
  }

  if (!selectedModule.value) return

  if (e.key === 'Delete' || e.key === 'Backspace') {
    e.preventDefault()
    deleteModule()
    return
  }

  const step = e.shiftKey ? 10 : 1
  const m = selectedModule.value
  if (e.key === 'ArrowLeft') {
    e.preventDefault()
    m.x = clamp(m.x - step, 0, layoutWidth.value - m.w)
    commitSnapshot()
  } else if (e.key === 'ArrowRight') {
    e.preventDefault()
    m.x = clamp(m.x + step, 0, layoutWidth.value - m.w)
    commitSnapshot()
  } else if (e.key === 'ArrowUp') {
    e.preventDefault()
    m.y = clamp(m.y - step, 0, layoutHeight.value - m.h)
    commitSnapshot()
  } else if (e.key === 'ArrowDown') {
    e.preventDefault()
    m.y = clamp(m.y + step, 0, layoutHeight.value - m.h)
    commitSnapshot()
  }
}

// ========== 保存 / 加载 ==========

const handleSave = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
    if (modules.value.length === 0) {
      ElMessage.warning('请至少添加一个显示模块')
      return
    }
    saving.value = true
    const data = {
      name: form.name.trim(),
      resolution: form.resolution,
      width: layoutWidth.value,
      height: layoutHeight.value,
      modules: modules.value
    }
    if (isEdit.value) {
      await updateLayout(editId.value, data)
      ElMessage.success('布局已更新')
    } else {
      await createLayout(data)
      ElMessage.success('布局已创建')
    }
    router.push('/dashboard/layout')
  } catch {
    // 校验失败或拦截器已提示
  } finally {
    saving.value = false
  }
}

const handleCancel = () => router.push('/dashboard/layout')

const loadLayoutForEdit = async () => {
  if (!isEdit.value) return
  try {
    const res = await getLayoutDetail(editId.value)
    const detail = res.data
    form.name = detail.name
    form.resolution = detail.resolution
    modules.value = detail.modules || []
    const nums = modules.value.map((m) => parseInt(m.id.replace('m', ''), 10) || 0)
    moduleCounter = nums.length > 0 ? Math.max(...nums) + 1 : 1
    history.value = [JSON.stringify(modules.value)]
    historyIndex.value = 0
  } catch {
    // 拦截器已提示
  }
}

onMounted(() => {
  loadLayoutForEdit()
  document.addEventListener('click', closeContextMenu)
  document.addEventListener('keydown', onKeyDown)
})

onUnmounted(() => {
  document.removeEventListener('click', closeContextMenu)
  document.removeEventListener('keydown', onKeyDown)
})
</script>

<style scoped>
.studio-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-width: 1600px;
  margin: 0 auto;
}

.studio-topbar {
  padding: 12px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.topbar-left,
.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.studio-workspace {
  display: grid;
  grid-template-columns: 260px 1fr 290px;
  gap: 14px;
  min-height: 620px;
}

.studio-pane {
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.pane-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.layers-section {
  flex: 1;
  min-height: 0;
}

.pane-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.pane-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--pis-text);
}

.pane-hint {
  font-size: 11px;
  color: var(--pis-text-muted);
}

.add-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
}

.add-chip {
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid var(--pis-border);
  background: var(--pis-surface-subtle);
  color: var(--pis-text);
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.15s ease;
}

.add-chip:hover {
  border-color: var(--pis-primary);
  color: var(--pis-primary);
  background: var(--pis-primary-soft);
}

.layer-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 440px;
  overflow-y: auto;
}

.layer-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid var(--pis-border);
  background: var(--pis-surface);
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.layer-item.active {
  border-color: var(--pis-primary);
  background: var(--pis-primary-soft);
}

.layer-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  flex-shrink: 0;
}

.layer-meta {
  flex: 1;
  min-width: 0;
}

.layer-name {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--pis-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.layer-sub {
  font-size: 11px;
  color: var(--pis-text-muted);
}

.layer-actions {
  display: flex;
  align-items: center;
}

.studio-canvas-area {
  border-radius: var(--pis-radius-md);
  background: #0f172a;
  border: 1px solid #1e293b;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.canvas-status-bar {
  padding: 8px 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  background: #111827;
  border-bottom: 1px solid #1e293b;
  color: #94a3b8;
  font-size: 11.5px;
}

.canvas-scroll {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  overflow: auto;
}

.canvas-wrapper {
  position: relative;
  display: inline-block;
  box-shadow: 0 18px 40px rgba(0, 0, 0, 0.45);
  border: 1px solid #334155;
}

.context-menu {
  position: absolute;
  background: var(--pis-surface);
  border: 1px solid var(--pis-border);
  border-radius: 8px;
  box-shadow: var(--pis-shadow-md);
  z-index: 1000;
  min-width: 148px;
  padding: 4px;
}

.menu-item {
  padding: 7px 12px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 12.5px;
  color: var(--pis-text);
}

.menu-item:hover {
  background: var(--pis-primary-soft);
  color: var(--pis-primary);
}

.inspector-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.coord-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
}

.align-row {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

@media (max-width: 1200px) {
  .studio-workspace {
    grid-template-columns: 1fr;
  }
}
</style>
