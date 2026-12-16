<template>
  <div class="pis-page">
    <!-- 顶部态势头栏 -->
    <div class="pis-page-header">
      <div class="occ-title-wrap">
        <div class="occ-logo-box">
          <BrandLogo class="occ-header-logo" />
        </div>
        <div>
          <h1 class="pis-page-title">OCC 运营态势总览</h1>
          <p class="pis-page-subtitle">
            实时监控全线播放终端在线状态、播控计划运行情况与每日信息发布回流数据
          </p>
        </div>
      </div>
      <div class="pis-page-actions">
        <span class="clock-chip font-mono-num">{{ nowText }}</span>
        <el-button :loading="loading" @click="loadAll">
          <el-icon style="margin-right: 5px"><Refresh /></el-icon>刷新态势
        </el-button>
        <el-button type="danger" @click="emergencyDialogVisible = true">
          <el-icon style="margin-right: 5px"><BellFilled /></el-icon>一键紧急插播
        </el-button>
      </div>
    </div>

    <!-- 活跃紧急插播告警横幅 -->
    <div v-if="activeEmergencies.length > 0" class="emergency-banner">
      <div class="emergency-banner-left">
        <span class="pis-pill pis-pill--danger">
          <span class="pulse-dot pulse-dot--live"></span>
          正在应急接管 ({{ activeEmergencies.length }})
        </span>
        <div class="emergency-items">
          <div v-for="em in activeEmergencies" :key="em.planId" class="emergency-item">
            <strong>{{ em.planName }}</strong>
            <span class="pis-pill pis-pill--neutral">{{ targetScopeMeta(em.targetScope, em.targetValue).label }}</span>
            <span class="font-mono-num em-window">{{ em.startTime }} - {{ em.endTime }}</span>
            <el-button
              size="small"
              type="danger"
              plain
              :loading="stoppingId === em.planId"
              @click="handleStopEmergency(em.planId)"
            >
              立即解除
            </el-button>
          </div>
        </div>
      </div>
    </div>

    <!-- 4 个核心 KPI 指标卡 -->
    <div class="kpi-grid">
      <div class="pis-card kpi-card" @click="router.push('/dashboard/device')">
        <div class="kpi-top">
          <span class="kpi-label">在线终端</span>
          <span class="kpi-icon kpi-icon--success"><el-icon><Monitor /></el-icon></span>
        </div>
        <div class="kpi-value font-mono-num">
          {{ summary.onlineDevices }}
          <span class="kpi-total">/ {{ summary.totalDevices }}</span>
        </div>
        <div class="kpi-foot">
          <span class="pis-pill pis-pill--success">
            <span class="pulse-dot pulse-dot--live"></span>
            WS 长连接 {{ summary.wsConnectedDevices }}
          </span>
          <span class="kpi-link">查看矩阵 →</span>
        </div>
      </div>

      <div class="pis-card kpi-card" @click="router.push('/dashboard/report')">
        <div class="kpi-top">
          <span class="kpi-label">今日累计播次</span>
          <span class="kpi-icon kpi-icon--primary"><el-icon><DataLine /></el-icon></span>
        </div>
        <div class="kpi-value font-mono-num">{{ summary.todayPlayCount }}</div>
        <div class="kpi-foot">
          <span class="kpi-hint">7 日累计 {{ sevenDayTotal }} 次</span>
          <span class="kpi-link">查看报表 →</span>
        </div>
      </div>

      <div class="pis-card kpi-card" @click="router.push('/dashboard/plan')">
        <div class="kpi-top">
          <span class="kpi-label">生效播控计划</span>
          <span class="kpi-icon kpi-icon--warning"><el-icon><Calendar /></el-icon></span>
        </div>
        <div class="kpi-value font-mono-num">{{ summary.activePlans }}</div>
        <div class="kpi-foot">
          <span
            class="pis-pill"
            :class="summary.activeEmergencyPlans > 0 ? 'pis-pill--danger' : 'pis-pill--neutral'"
          >
            应急计划 {{ summary.activeEmergencyPlans }}
          </span>
          <span class="kpi-link">排期管理 →</span>
        </div>
      </div>

      <div class="pis-card kpi-card" @click="router.push('/dashboard/material')">
        <div class="kpi-top">
          <span class="kpi-label">内容与编排资产</span>
          <span class="kpi-icon kpi-icon--info"><el-icon><Collection /></el-icon></span>
        </div>
        <div class="kpi-value font-mono-num">
          {{ summary.totalMaterials }}
          <span class="kpi-total">素材</span>
        </div>
        <div class="kpi-foot font-mono-num">
          <span class="kpi-hint">
            播表 {{ summary.totalPlaylists }} · 布局 {{ summary.totalLayouts }} · 栏目 {{ summary.totalPrograms }}
          </span>
        </div>
      </div>
    </div>

    <!-- 主体两栏：近 7 日播控趋势 + 终端实时态势 -->
    <div class="main-grid">
      <div class="pis-card chart-card">
        <div class="card-head">
          <div>
            <h3>近 7 日信息发布频次趋势</h3>
            <p>基于各站台与车载终端回传播放日志实时聚合</p>
          </div>
          <el-button text type="primary" @click="router.push('/dashboard/report')">详细分析</el-button>
        </div>
        <div ref="chartRef" class="trend-chart"></div>
      </div>

      <div class="pis-card device-card">
        <div class="card-head">
          <div>
            <h3>终端在线矩阵</h3>
            <p>最近心跳与当前在播栏目快照</p>
          </div>
          <el-button text type="primary" @click="router.push('/dashboard/device')">全部终端</el-button>
        </div>

        <div v-if="devices.length === 0" class="empty-devices">
          <el-empty description="暂无已注册终端，可点击顶栏「打开演示屏」自动注册" :image-size="68" />
        </div>

        <div v-else class="device-list">
          <div v-for="dev in devices" :key="dev.id" class="device-row">
            <div class="device-main">
              <div class="device-title-line">
                <span class="pis-pill" :class="dev.status === 'online' ? 'pis-pill--success' : 'pis-pill--neutral'">
                  <span class="pulse-dot" :class="{ 'pulse-dot--live': dev.status === 'online' }"></span>
                  {{ dev.status === 'online' ? '在线' : '离线' }}
                </span>
                <span class="device-code font-mono-num">{{ dev.code }}</span>
                <span class="device-name">{{ dev.name }}</span>
              </div>
              <div class="device-sub-line">
                <span v-if="dev.lineName || dev.groupTag" class="meta-chip">
                  {{ [dev.lineName, dev.stationName, dev.groupTag].filter(Boolean).join(' · ') }}
                </span>
                <span class="playing-now">
                  在播：{{ dev.currentProgramName || '暂无命中计划' }}
                </span>
                <span class="heartbeat-time font-mono-num">{{ formatRelativeTime(dev.lastHeartbeat) }}</span>
              </div>
            </div>

            <div class="device-actions">
              <el-button size="small" plain @click="previewScreen(dev.code)">预览</el-button>
              <el-button
                size="small"
                text
                type="primary"
                :disabled="!dev.wsConnected"
                @click="handleReloadDevice(dev.code)"
              >
                刷新
              </el-button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 标准化 PIS 业务链路导航 -->
    <div class="pis-card pipeline-card">
      <div class="pipeline-header">
        <span class="pipeline-title">标准信息发布链路</span>
        <span class="pipeline-sub">点击任一环节快速进入编排工作台</span>
      </div>
      <div class="pipeline-steps">
        <div v-for="(step, idx) in workflowSteps" :key="step.path" class="pipeline-step" @click="router.push(step.path)">
          <span class="step-idx font-mono-num">0{{ idx + 1 }}</span>
          <div class="step-body">
            <div class="step-name">{{ step.title }}</div>
            <div class="step-desc">{{ step.desc }}</div>
          </div>
        </div>
      </div>
    </div>

    <EmergencyBroadcastDialog v-model:visible="emergencyDialogVisible" @success="loadAll" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import {
  getDashboardSummary,
  getDeviceList,
  reloadDevice,
  type DashboardSummary,
  type DeviceItem
} from '@/api/device'
import { getActiveEmergencies, stopEmergency, type EmergencyActiveItem } from '@/api/emergency'
import { getReportDaily, type DailyReportPoint } from '@/api/player'
import { useThemeStore } from '@/stores/theme'
import { formatRelativeTime, targetScopeMeta } from '@/utils/format'
import EmergencyBroadcastDialog from '@/components/EmergencyBroadcastDialog.vue'
import BrandLogo from '@/components/BrandLogo.vue'

const router = useRouter()
const themeStore = useThemeStore()

const loading = ref(false)
const emergencyDialogVisible = ref(false)
const stoppingId = ref<number | null>(null)
const nowText = ref('')

const summary = ref<DashboardSummary>({
  totalDevices: 0,
  onlineDevices: 0,
  offlineDevices: 0,
  wsConnectedDevices: 0,
  activePlans: 0,
  activeEmergencyPlans: 0,
  todayPlayCount: 0,
  totalMaterials: 0,
  totalPlaylists: 0,
  totalLayouts: 0,
  totalPrograms: 0
})
const activeEmergencies = ref<EmergencyActiveItem[]>([])
const devices = ref<DeviceItem[]>([])
const dailyPoints = ref<DailyReportPoint[]>([])

const sevenDayTotal = computed(() => dailyPoints.value.reduce((acc, p) => acc + (p.count || 0), 0))

const workflowSteps = [
  { title: '媒体素材', desc: '图片/视频截帧/字幕', path: '/dashboard/material' },
  { title: '播表编排', desc: '拖拽排序与时长配置', path: '/dashboard/playlist' },
  { title: '版面布局', desc: 'Konva 多区自由画布', path: '/dashboard/layout' },
  { title: '栏目绑定', desc: '模块播表与类型校验', path: '/dashboard/program' },
  { title: '计划发布', desc: '线路/屏组与跨零点', path: '/dashboard/plan' },
  { title: '终端监控', desc: '长连接与在播状态', path: '/dashboard/device' }
]

const chartRef = ref<HTMLElement>()
let chart: echarts.ECharts | null = null

const renderChart = () => {
  if (!chart) return
  const isDark = themeStore.mode === 'dark'
  const axisLabelColor = isDark ? '#94a3b8' : '#64748b'
  const splitLineColor = isDark ? 'rgba(148, 163, 184, 0.12)' : 'rgba(148, 163, 184, 0.2)'
  const primary = isDark ? '#3b82f6' : '#2563eb'

  chart.setOption({
    tooltip: {
      trigger: 'axis',
      backgroundColor: isDark ? '#1e293b' : '#0f172a',
      borderWidth: 0,
      textStyle: { color: '#f8fafc', fontSize: 12 }
    },
    grid: { left: 42, right: 18, top: 18, bottom: 28 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: dailyPoints.value.map((d) => d.date.slice(5)),
      axisLine: { lineStyle: { color: splitLineColor } },
      axisLabel: { color: axisLabelColor, fontSize: 12 }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: splitLineColor, type: 'dashed' } },
      axisLabel: { color: axisLabelColor, fontSize: 12 }
    },
    series: [
      {
        name: '播放次数',
        type: 'line',
        smooth: 0.35,
        symbol: 'circle',
        symbolSize: 7,
        data: dailyPoints.value.map((d) => d.count),
        itemStyle: { color: primary },
        lineStyle: { width: 2.5, color: primary },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: isDark ? 'rgba(59, 130, 246, 0.35)' : 'rgba(37, 99, 235, 0.25)' },
            { offset: 1, color: 'rgba(37, 99, 235, 0.01)' }
          ])
        }
      }
    ]
  })
}

const loadAll = async () => {
  loading.value = true
  try {
    const [sumRes, emRes, devRes, dailyRes] = await Promise.all([
      getDashboardSummary(),
      getActiveEmergencies(),
      getDeviceList({ page: 1, size: 6 }),
      getReportDaily(7)
    ])
    summary.value = sumRes.data
    activeEmergencies.value = emRes.data
    devices.value = devRes.data.content
    dailyPoints.value = dailyRes.data
    renderChart()
  } catch {
    // 错误已提示
  } finally {
    loading.value = false
  }
}

const handleStopEmergency = async (planId: number) => {
  stoppingId.value = planId
  try {
    await stopEmergency(planId)
    ElMessage.success('已解除应急插播，终端正在恢复常规计划')
    await loadAll()
  } catch {
    // 错误已提示
  } finally {
    stoppingId.value = null
  }
}

const previewScreen = (code: string) => {
  window.open(`/player?code=${encodeURIComponent(code)}`, '_blank')
}

const handleReloadDevice = async (code: string) => {
  try {
    await reloadDevice(code)
    ElMessage.success(`已向终端 ${code} 发送强制重载指令`)
  } catch {
    // 错误已提示
  }
}

const updateClock = () => {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  nowText.value = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(
    now.getHours()
  )}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`
}

const onResize = () => chart?.resize()

let clockTimer: number | null = null

watch(() => themeStore.mode, () => renderChart())

onMounted(() => {
  updateClock()
  clockTimer = window.setInterval(updateClock, 1000)
  if (chartRef.value) {
    chart = echarts.init(chartRef.value)
  }
  window.addEventListener('resize', onResize)
  loadAll()
})

onUnmounted(() => {
  if (clockTimer) clearInterval(clockTimer)
  window.removeEventListener('resize', onResize)
  chart?.dispose()
})
</script>

<style scoped>
.occ-title-wrap {
  display: flex;
  align-items: center;
  gap: 14px;
}

.occ-logo-box {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  background: var(--pis-surface);
  border: 1px solid var(--pis-border);
  box-shadow: var(--pis-shadow-sm);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.occ-header-logo {
  width: 30px;
  height: 30px;
}

.clock-chip {
  padding: 6px 12px;
  border-radius: 8px;
  border: 1px solid var(--pis-border);
  background: var(--pis-surface);
  color: var(--pis-text-secondary);
  font-size: 12.5px;
}

.emergency-banner {
  padding: 14px 18px;
  border-radius: var(--pis-radius-md);
  background: var(--pis-danger-soft);
  border: 1px solid rgba(239, 68, 68, 0.35);
}

.emergency-banner-left {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.emergency-items {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.emergency-item {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 13px;
  color: var(--pis-text);
}

.em-window {
  font-size: 12px;
  color: var(--pis-text-secondary);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.kpi-card {
  cursor: pointer;
  transition: transform 0.15s ease, border-color 0.15s ease, box-shadow 0.15s ease;
}

.kpi-card:hover {
  transform: translateY(-2px);
  border-color: var(--pis-border-strong);
  box-shadow: var(--pis-shadow-md);
}

.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.kpi-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--pis-text-secondary);
}

.kpi-icon {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
}

.kpi-icon--success {
  background: var(--pis-success-soft);
  color: var(--pis-success);
}

.kpi-icon--primary {
  background: var(--pis-primary-soft);
  color: var(--pis-primary);
}

.kpi-icon--warning {
  background: var(--pis-warning-soft);
  color: var(--pis-warning);
}

.kpi-icon--info {
  background: var(--pis-info-soft);
  color: var(--pis-info);
}

.kpi-value {
  margin-top: 12px;
  font-size: 28px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--pis-text);
}

.kpi-total {
  font-size: 14px;
  font-weight: 500;
  color: var(--pis-text-muted);
}

.kpi-foot {
  margin-top: 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
}

.kpi-hint {
  color: var(--pis-text-muted);
}

.kpi-link {
  color: var(--pis-primary);
  font-weight: 500;
}

.main-grid {
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  gap: 16px;
}

.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 12px;
}

.card-head h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--pis-text);
}

.card-head p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--pis-text-muted);
}

.trend-chart {
  width: 100%;
  height: 290px;
}

.device-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.device-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--pis-surface-subtle);
  border: 1px solid transparent;
  transition: border-color 0.15s ease;
}

.device-row:hover {
  border-color: var(--pis-border-strong);
}

.device-main {
  min-width: 0;
  flex: 1;
}

.device-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
}

.device-code {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--pis-text);
}

.device-name {
  font-size: 13px;
  color: var(--pis-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.device-sub-line {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--pis-text-muted);
}

.meta-chip {
  padding: 1px 7px;
  border-radius: 4px;
  background: var(--pis-surface);
  border: 1px solid var(--pis-border);
  color: var(--pis-text-secondary);
}

.playing-now {
  color: var(--pis-text-secondary);
}

.device-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.pipeline-card {
  padding: 16px 20px;
}

.pipeline-header {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 14px;
}

.pipeline-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--pis-text);
}

.pipeline-sub {
  font-size: 12px;
  color: var(--pis-text-muted);
}

.pipeline-steps {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 10px;
}

.pipeline-step {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--pis-border);
  background: var(--pis-surface-subtle);
  cursor: pointer;
  transition: all 0.15s ease;
}

.pipeline-step:hover {
  border-color: var(--pis-primary);
  background: var(--pis-primary-soft);
}

.step-idx {
  font-size: 12px;
  font-weight: 700;
  color: var(--pis-primary);
}

.step-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--pis-text);
}

.step-desc {
  margin-top: 2px;
  font-size: 11px;
  color: var(--pis-text-muted);
}

@media (max-width: 1200px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .main-grid {
    grid-template-columns: 1fr;
  }
  .pipeline-steps {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .kpi-grid,
  .pipeline-steps {
    grid-template-columns: 1fr;
  }
}
</style>
