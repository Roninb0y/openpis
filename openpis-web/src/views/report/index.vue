<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">播控统计报表</h1>
        <p class="pis-page-subtitle">
          聚合分析各终端实际回传的播放日志，量化展示信息发布触达频次、栏目分布与热点素材
        </p>
      </div>
      <div class="pis-page-actions">
        <el-radio-group v-model="days" @change="loadReports">
          <el-radio-button :value="7">近 7 天</el-radio-button>
          <el-radio-button :value="14">近 14 天</el-radio-button>
          <el-radio-button :value="30">近 30 天</el-radio-button>
        </el-radio-group>
        <el-button :loading="loading" @click="loadReports">
          <el-icon style="margin-right: 4px"><Refresh /></el-icon>刷新
        </el-button>
      </div>
    </div>

    <!-- 趋势面积图 + 播控类型分布环形图 -->
    <div class="charts-grid">
      <div class="pis-card">
        <div class="card-head">
          <h3>近 {{ days }} 天播放频次趋势</h3>
          <span class="font-mono-num total-chip">总计 {{ totalPlays }} 次</span>
        </div>
        <div ref="dailyChartRef" class="chart-box"></div>
      </div>

      <div class="pis-card">
        <div class="card-head">
          <h3>播放类型占比分布</h3>
          <span class="muted-hint">垫播 / 插播 / 紧急</span>
        </div>
        <div ref="typeChartRef" class="chart-box"></div>
      </div>
    </div>

    <!-- 三栏排行榜 -->
    <div class="rank-grid">
      <div class="pis-card">
        <div class="card-head">
          <h3>栏目播放排行</h3>
        </div>
        <el-empty v-if="programStats.length === 0" description="暂无播放记录" :image-size="60" />
        <div v-else class="rank-list">
          <div v-for="(item, idx) in programStats" :key="idx" class="rank-row">
            <div class="rank-top">
              <span class="rank-idx font-mono-num" :class="{ 'rank-idx--top': idx < 3 }">{{ idx + 1 }}</span>
              <span class="rank-name" :title="item.name">{{ item.name }}</span>
              <span class="rank-val font-mono-num">{{ item.count }} 次</span>
            </div>
            <div class="rank-bar-bg">
              <div class="rank-bar-fill" :style="{ width: pct(item.count, maxProgramCount) }"></div>
            </div>
          </div>
        </div>
      </div>

      <div class="pis-card">
        <div class="card-head">
          <h3>素材播放 TOP 10</h3>
        </div>
        <el-empty v-if="materialStats.length === 0" description="暂无播放记录" :image-size="60" />
        <div v-else class="rank-list">
          <div v-for="(item, idx) in materialStats" :key="idx" class="rank-row">
            <div class="rank-top">
              <span class="rank-idx font-mono-num" :class="{ 'rank-idx--top': idx < 3 }">{{ idx + 1 }}</span>
              <span class="rank-name" :title="item.title">{{ item.title }}</span>
              <span class="rank-val font-mono-num">{{ item.count }} 次</span>
            </div>
            <div class="rank-bar-bg">
              <div class="rank-bar-fill rank-bar-fill--emerald" :style="{ width: pct(item.count, maxMaterialCount) }"></div>
            </div>
          </div>
        </div>
      </div>

      <div class="pis-card">
        <div class="card-head">
          <h3>活跃终端上报 TOP 10</h3>
        </div>
        <el-empty v-if="deviceStats.length === 0" description="暂无终端上报记录" :image-size="60" />
        <div v-else class="rank-list">
          <div v-for="(item, idx) in deviceStats" :key="idx" class="rank-row">
            <div class="rank-top">
              <span class="rank-idx font-mono-num" :class="{ 'rank-idx--top': idx < 3 }">{{ idx + 1 }}</span>
              <span class="rank-name" :title="`${item.code} (${item.name})`">{{ item.code }} · {{ item.name }}</span>
              <span class="rank-val font-mono-num">{{ item.count }} 次</span>
            </div>
            <div class="rank-bar-bg">
              <div class="rank-bar-fill rank-bar-fill--amber" :style="{ width: pct(item.count, maxDeviceCount) }"></div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import {
  getReportDaily,
  getReportDevice,
  getReportMaterial,
  getReportPlayType,
  getReportProgram,
  type DailyReportPoint,
  type DeviceReportItem,
  type MaterialReportItem,
  type PlayTypeReportItem,
  type ProgramReportItem
} from '@/api/player'
import { useThemeStore } from '@/stores/theme'

const themeStore = useThemeStore()

const days = ref(7)
const loading = ref(false)
const dailyData = ref<DailyReportPoint[]>([])
const playTypeData = ref<PlayTypeReportItem[]>([])
const programStats = ref<ProgramReportItem[]>([])
const materialStats = ref<MaterialReportItem[]>([])
const deviceStats = ref<DeviceReportItem[]>([])

const totalPlays = computed(() => dailyData.value.reduce((s, i) => s + (i.count || 0), 0))
const maxProgramCount = computed(() => Math.max(1, ...programStats.value.map((i) => i.count)))
const maxMaterialCount = computed(() => Math.max(1, ...materialStats.value.map((i) => i.count)))
const maxDeviceCount = computed(() => Math.max(1, ...deviceStats.value.map((i) => i.count)))

const pct = (val: number, max: number) => `${Math.max(4, Math.round((val / max) * 100))}%`

const dailyChartRef = ref<HTMLElement>()
const typeChartRef = ref<HTMLElement>()
let dailyChart: echarts.ECharts | null = null
let typeChart: echarts.ECharts | null = null

const renderCharts = () => {
  const isDark = themeStore.mode === 'dark'
  const textColor = isDark ? '#cbd5e1' : '#475569'
  const splitLineColor = isDark ? 'rgba(148,163,184,0.12)' : 'rgba(148,163,184,0.2)'
  const primary = isDark ? '#3b82f6' : '#2563eb'

  dailyChart?.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 44, right: 18, top: 20, bottom: 28 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: dailyData.value.map((d) => d.date.slice(5)),
      axisLabel: { color: textColor },
      axisLine: { lineStyle: { color: splitLineColor } }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: textColor },
      splitLine: { lineStyle: { color: splitLineColor, type: 'dashed' } }
    },
    series: [
      {
        name: '播放次数',
        type: 'line',
        smooth: 0.35,
        data: dailyData.value.map((d) => d.count),
        itemStyle: { color: primary },
        lineStyle: { width: 2.5, color: primary },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: isDark ? 'rgba(59,130,246,0.34)' : 'rgba(37,99,235,0.24)' },
            { offset: 1, color: 'rgba(37,99,235,0.01)' }
          ])
        }
      }
    ]
  })

  const labelMap: Record<string, { name: string; color: string }> = {
    loop: { name: '日常垫播', color: '#2563eb' },
    insert: { name: '临时插播', color: '#f59e0b' },
    emergency: { name: '紧急插播', color: '#ef4444' },
    unknown: { name: '其他/已删栏目', color: '#94a3b8' }
  }

  typeChart?.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, textStyle: { color: textColor, fontSize: 12 } },
    series: [
      {
        type: 'pie',
        radius: ['52%', '74%'],
        center: ['50%', '44%'],
        itemStyle: { borderRadius: 6, borderColor: isDark ? '#111827' : '#ffffff', borderWidth: 2 },
        label: { show: false },
        data:
          playTypeData.value.length > 0
            ? playTypeData.value.map((p) => {
                const meta = labelMap[p.playType] || { name: p.playType, color: '#6366f1' }
                return { value: p.count, name: meta.name, itemStyle: { color: meta.color } }
              })
            : [{ value: 0, name: '暂无数据', itemStyle: { color: splitLineColor } }]
      }
    ]
  })
}

const loadReports = async () => {
  loading.value = true
  try {
    const [dRes, pRes, mRes, devRes, tRes] = await Promise.all([
      getReportDaily(days.value),
      getReportProgram(),
      getReportMaterial(10),
      getReportDevice(10),
      getReportPlayType()
    ])
    dailyData.value = dRes.data
    programStats.value = pRes.data
    materialStats.value = mRes.data
    deviceStats.value = devRes.data
    playTypeData.value = tRes.data
    renderCharts()
  } catch {
    // 错误已提示
  } finally {
    loading.value = false
  }
}

const handleResize = () => {
  dailyChart?.resize()
  typeChart?.resize()
}

watch(() => themeStore.mode, () => renderCharts())

onMounted(() => {
  if (dailyChartRef.value) dailyChart = echarts.init(dailyChartRef.value)
  if (typeChartRef.value) typeChart = echarts.init(typeChartRef.value)
  window.addEventListener('resize', handleResize)
  loadReports()
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  dailyChart?.dispose()
  typeChart?.dispose()
})
</script>

<style scoped>
.charts-grid {
  display: grid;
  grid-template-columns: 1.55fr 1fr;
  gap: 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.card-head h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--pis-text);
}

.total-chip {
  font-size: 13px;
  font-weight: 600;
  color: var(--pis-primary);
}

.muted-hint {
  font-size: 12px;
  color: var(--pis-text-muted);
}

.chart-box {
  width: 100%;
  height: 290px;
}

.rank-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.rank-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.rank-row {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.rank-top {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.rank-idx {
  width: 20px;
  height: 20px;
  border-radius: 6px;
  background: var(--pis-surface-subtle);
  color: var(--pis-text-muted);
  font-size: 11px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.rank-idx--top {
  background: var(--pis-primary-soft);
  color: var(--pis-primary);
}

.rank-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--pis-text);
}

.rank-val {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--pis-text-secondary);
}

.rank-bar-bg {
  height: 6px;
  border-radius: 999px;
  background: var(--pis-surface-subtle);
  overflow: hidden;
}

.rank-bar-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--pis-primary);
}

.rank-bar-fill--emerald {
  background: var(--pis-success);
}

.rank-bar-fill--amber {
  background: var(--pis-warning);
}

@media (max-width: 1150px) {
  .charts-grid,
  .rank-grid {
    grid-template-columns: 1fr;
  }
}
</style>
