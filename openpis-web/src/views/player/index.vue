<template>
  <div class="player-screen" ref="screenRef">
    <!-- 有计划：按布局渲染模块 -->
    <div
      v-if="current && current.modules.length > 0"
      class="stage"
      :style="stageStyle"
    >
      <div
        v-for="mod in current.modules"
        :key="currentKey + '-' + mod.moduleId"
        class="module-box"
        :style="moduleBoxStyle(mod)"
      >
        <ModulePlayer
          :module="mod"
          :device-code="deviceCode"
          :program-id="current.programId"
        />
      </div>
    </div>

    <!-- 无计划 -->
    <div v-else class="empty-state">
      <div class="empty-emblem">
        <BrandLogo class="empty-logo" variant="dark" />
      </div>
      <div class="empty-text">当前无播放计划</div>
      <div class="empty-sub">设备编码：{{ deviceCode }}｜等待播控中心下发计划…</div>
    </div>

    <!-- 工程调试 HUD（按 D 键或 ?debug=1 唤出，不影响正常播控画面布局） -->
    <div v-if="debugVisible" class="debug-hud font-mono-num">
      <div class="hud-head">
        <div class="hud-brand">
          <BrandLogo class="hud-logo" variant="dark" />
          <span class="hud-title">OpenPIS · Terminal Telemetry</span>
        </div>
        <button type="button" class="hud-btn" @click="fetchCurrent">立即同步</button>
      </div>
      <div class="hud-grid">
        <span class="hud-k">DEVICE</span>
        <span class="hud-v">{{ deviceCode }}</span>

        <span class="hud-k">SIGNAL</span>
        <span class="hud-v" :class="wsConnected ? 'hud-ok' : 'hud-warn'">
          {{ wsConnected ? 'WS CONNECTED' : 'POLLING FALLBACK' }}
        </span>

        <span class="hud-k">PLAN</span>
        <span class="hud-v">{{ current ? `${current.planName} (#${current.planId})` : 'NONE' }}</span>

        <span class="hud-k">PROGRAM</span>
        <span class="hud-v">{{ current ? `${current.programName} [${current.playType}]` : '-' }}</span>

        <span class="hud-k">SCOPE</span>
        <span class="hud-v">
          {{ current ? `${current.targetScope || 'ALL'}${current.targetValue ? ':' + current.targetValue : ''}` : '-' }}
        </span>

        <span class="hud-k">STAGE</span>
        <span class="hud-v">
          {{ current ? `${current.layoutWidth}×${current.layoutHeight} @ ${scale.toFixed(3)}x` : '-' }}
        </span>

        <span class="hud-k">POLLS</span>
        <span class="hud-v">{{ pollCount }}</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getPlayerCurrent, sendHeartbeat, type PlayerCurrent, type PlayerModule } from '@/api/player'
import { resolveDeviceCode } from '@/utils/device'
import BrandLogo from '@/components/BrandLogo.vue'
import ModulePlayer from './components/ModulePlayer.vue'

const route = useRoute()
const screenRef = ref<HTMLElement | null>(null)

const deviceCode = resolveDeviceCode(route.query.code as string)

const current = ref<PlayerCurrent | null>(null)
const currentKey = ref('')
const reloadNonce = ref(0)
const windowSize = ref({ w: window.innerWidth, h: window.innerHeight })
const debugVisible = ref(route.query.debug === '1')
const wsConnected = ref(false)
const pollCount = ref(0)

let unmounted = false
let pollTimer: number | null = null
let heartbeatTimer: number | null = null
let ws: WebSocket | null = null
let wsRetryTimer: number | null = null
let wsPingTimer: number | null = null

// ========== 布局渲染 ==========

const scale = computed(() => {
  if (!current.value) return 1
  return Math.min(
    windowSize.value.w / current.value.layoutWidth,
    windowSize.value.h / current.value.layoutHeight
  )
})

const stageStyle = computed(() => {
  if (!current.value) return {}
  return {
    width: current.value.layoutWidth * scale.value + 'px',
    height: current.value.layoutHeight * scale.value + 'px'
  }
})

const moduleBoxStyle = (mod: PlayerModule) => ({
  left: (mod.x || 0) * scale.value + 'px',
  top: (mod.y || 0) * scale.value + 'px',
  width: (mod.w || 0) * scale.value + 'px',
  height: (mod.h || 0) * scale.value + 'px',
  zIndex: mod.zIndex || 1
})

// ========== 回执与计划加载 ==========

const sendPlayingAck = () => {
  if (!ws || ws.readyState !== WebSocket.OPEN || !current.value) return
  try {
    ws.send(
      JSON.stringify({
        type: 'PLAYING_ACK',
        planName: current.value.planName,
        programId: current.value.programId,
        programName: current.value.programName
      })
    )
  } catch {
    // 忽略瞬时发送失败
  }
}

const fetchCurrent = async () => {
  try {
    const res = await getPlayerCurrent(deviceCode)
    if (unmounted) return
    pollCount.value++
    const data: PlayerCurrent | null = res.data
    if (!data) {
      current.value = null
      currentKey.value = ''
      return
    }
    const newKey = `${reloadNonce.value}-${data.planId}-${data.programId}-${data.layoutWidth}x${data.layoutHeight}`
    const changed = newKey !== currentKey.value
    current.value = data
    if (changed) {
      currentKey.value = newKey
      sendPlayingAck()
    }
  } catch {
    // 网络异常时保留当前播放内容
  }
}

// ========== WebSocket（计划变更推送，轮询作降级） ==========

const clearWsTimers = () => {
  if (wsRetryTimer) {
    clearTimeout(wsRetryTimer)
    wsRetryTimer = null
  }
  if (wsPingTimer) {
    clearInterval(wsPingTimer)
    wsPingTimer = null
  }
}

const connectWebSocket = () => {
  if (unmounted) return
  try {
    const apiBase = import.meta.env.VITE_API_BASE_URL || '/api'
    const wsBase = apiBase.replace(/^http/, 'ws').replace(/\/api\/?$/, '')
    const proto = location.protocol === 'https:' ? 'wss' : 'ws'
    const base = wsBase.startsWith('ws') ? wsBase : `${proto}://${location.host}`
    const socket = new WebSocket(`${base}/ws/player?code=${encodeURIComponent(deviceCode)}`)
    ws = socket

    socket.onopen = () => {
      if (unmounted) {
        socket.close()
        return
      }
      wsConnected.value = true
      sendPlayingAck()
      if (wsPingTimer) clearInterval(wsPingTimer)
      wsPingTimer = window.setInterval(() => {
        if (socket.readyState === WebSocket.OPEN) {
          socket.send('PING')
        }
      }, 30000)
    }

    socket.onmessage = (event) => {
      const payload = String(event.data || '')
      if (payload.includes('FORCE_RELOAD')) {
        reloadNonce.value++
        fetchCurrent()
      } else if (payload.includes('PLAN_CHANGED')) {
        fetchCurrent()
      }
    }

    socket.onclose = () => {
      wsConnected.value = false
      if (wsPingTimer) {
        clearInterval(wsPingTimer)
        wsPingTimer = null
      }
      if (!unmounted) {
        wsRetryTimer = window.setTimeout(connectWebSocket, 5000)
      }
    }

    socket.onerror = () => {
      socket.close()
    }
  } catch {
    wsConnected.value = false
  }
}

const startHeartbeat = () => {
  sendHeartbeat(deviceCode).catch(() => {})
  heartbeatTimer = window.setInterval(() => {
    sendHeartbeat(deviceCode).catch(() => {})
  }, 60000)
}

const onResize = () => {
  windowSize.value = { w: window.innerWidth, h: window.innerHeight }
}

const onKeyDown = (e: KeyboardEvent) => {
  if (e.key === 'd' || e.key === 'D') {
    debugVisible.value = !debugVisible.value
  }
}

onMounted(() => {
  fetchCurrent()
  pollTimer = window.setInterval(fetchCurrent, 30000)
  startHeartbeat()
  connectWebSocket()
  window.addEventListener('resize', onResize)
  window.addEventListener('keydown', onKeyDown)
})

onUnmounted(() => {
  unmounted = true
  if (pollTimer) clearInterval(pollTimer)
  if (heartbeatTimer) clearInterval(heartbeatTimer)
  clearWsTimers()
  window.removeEventListener('resize', onResize)
  window.removeEventListener('keydown', onKeyDown)
  if (ws) {
    ws.onopen = null
    ws.onmessage = null
    ws.onclose = null
    ws.onerror = null
    ws.close()
    ws = null
  }
})
</script>

<style scoped>
.player-screen {
  width: 100vw;
  height: 100vh;
  background: #000;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  position: fixed;
  top: 0;
  left: 0;
}

.stage {
  position: relative;
  background: #111;
}

.module-box {
  position: absolute;
  overflow: hidden;
  background: #222;
}

.empty-state {
  text-align: center;
  color: #666;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.empty-emblem {
  width: 104px;
  height: 104px;
  border-radius: 26px;
  background: rgba(15, 23, 42, 0.72);
  border: 1px solid rgba(148, 163, 184, 0.22);
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  animation: emblem-breathe 3.2s ease-in-out infinite;
}

.empty-logo {
  width: 68px;
  height: 68px;
}

@keyframes emblem-breathe {
  0%,
  100% {
    box-shadow: 0 12px 32px rgba(0, 0, 0, 0.45), 0 0 0 0 rgba(225, 59, 117, 0.14);
  }
  50% {
    box-shadow: 0 12px 32px rgba(0, 0, 0, 0.45), 0 0 0 10px rgba(225, 59, 117, 0);
  }
}

.empty-text {
  font-size: 24px;
  color: #999;
  margin-top: 16px;
}

.empty-sub {
  font-size: 14px;
  color: #555;
  margin-top: 8px;
}

.debug-hud {
  position: fixed;
  top: 14px;
  right: 14px;
  z-index: 9999;
  width: 340px;
  padding: 12px 14px;
  border-radius: 10px;
  background: rgba(15, 23, 42, 0.88);
  backdrop-filter: blur(8px);
  border: 1px solid rgba(148, 163, 184, 0.25);
  color: #f8fafc;
  font-size: 11.5px;
  box-shadow: 0 12px 30px rgba(0, 0, 0, 0.45);
}

.hud-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  padding-bottom: 8px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.2);
}

.hud-brand {
  display: flex;
  align-items: center;
  gap: 8px;
}

.hud-logo {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
}

.hud-title {
  font-weight: 700;
  color: #60a5fa;
}

.hud-btn {
  padding: 3px 9px;
  border-radius: 6px;
  border: 1px solid rgba(96, 165, 250, 0.45);
  background: rgba(37, 99, 235, 0.25);
  color: #e0f2fe;
  font-size: 11px;
  cursor: pointer;
}

.hud-grid {
  display: grid;
  grid-template-columns: 68px 1fr;
  gap: 5px 8px;
}

.hud-k {
  color: #94a3b8;
}

.hud-v {
  color: #f1f5f9;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.hud-ok {
  color: #34d399;
}

.hud-warn {
  color: #fbbf24;
}
</style>
