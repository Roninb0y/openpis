<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">{{ isEdit ? '编辑播控计划' : '新建播控计划' }}</h1>
        <p class="pis-page-subtitle">
          配置生效周期、目标投放范围（全线/线路/屏组/单终端）及 24 小时时段排期，支持跨零点与重叠仲裁预览
        </p>
      </div>
      <div class="pis-page-actions">
        <el-button @click="handleCancel">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存计划</el-button>
      </div>
    </div>

    <!-- 基本信息与投放范围 -->
    <div class="pis-card" v-loading="loading">
      <el-form :model="form" :rules="rules" ref="formRef" label-position="top">
        <div class="base-grid">
          <el-form-item label="计划名称" prop="name">
            <el-input v-model="form.name" placeholder="例如：1号线早晚高峰运营计划" />
          </el-form-item>

          <el-form-item label="计划类型" prop="planType">
            <el-radio-group v-model="form.planType">
              <el-radio-button value="daily">日计划</el-radio-button>
              <el-radio-button value="weekly">周计划</el-radio-button>
            </el-radio-group>
          </el-form-item>

          <el-form-item label="生效日期范围" prop="dateRange">
            <el-date-picker
              v-model="form.dateRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              style="width: 100%"
            />
          </el-form-item>

          <el-form-item label="目标投放范围">
            <el-select v-model="form.targetScope" style="width: 100%" @change="form.targetValue = ''">
              <el-option label="全线终端 (ALL)" value="ALL" />
              <el-option label="按线路投放 (LINE)" value="LINE" />
              <el-option label="按屏组投放 (GROUP)" value="GROUP" />
              <el-option label="指定终端 (DEVICE)" value="DEVICE" />
            </el-select>
          </el-form-item>

          <el-form-item v-if="form.targetScope !== 'ALL'" :label="scopeValueLabel" required>
            <el-select
              v-model="form.targetValue"
              filterable
              allow-create
              default-first-option
              :placeholder="`选择或输入${scopeValueLabel}`"
              style="width: 100%"
            >
              <el-option
                v-for="opt in scopeOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
        </div>
      </el-form>
    </div>

    <!-- 24 小时可视化时间轴与仲裁预览 -->
    <div class="pis-card">
      <div class="timeline-head">
        <div>
          <h3 class="section-title">
            {{ form.planType === 'daily' ? '24 小时时段分布预览' : `周${WEEK_DAYS[Number(activeDay) - 1]} 24 小时时段分布预览` }}
          </h3>
          <p class="section-sub">色块直观展示每日播放覆盖与跨零点段；同一时刻重叠将按「紧急 &gt; 插播 &gt; 垫播」仲裁</p>
        </div>
        <div class="legend-row">
          <span class="legend-item"><i class="dot dot--loop"></i>垫播</span>
          <span class="legend-item"><i class="dot dot--insert"></i>插播</span>
          <span class="legend-item"><i class="dot dot--emergency"></i>紧急</span>
        </div>
      </div>

      <el-alert
        v-if="overlapWarnings.length > 0"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 14px"
        :title="`检测到当前视图存在 ${overlapWarnings.length} 处时段重叠：${overlapWarnings[0]}（播放端将自动按高优先级接管）`"
      />

      <div class="timeline-box">
        <div class="timeline-ruler font-mono-num">
          <span v-for="tick in RULER_TICKS" :key="tick" class="ruler-tick" :style="{ left: `${(tick / 24) * 100}%` }">
            {{ String(tick).padStart(2, '0') }}:00
          </span>
        </div>

        <div v-if="activeRows.length === 0" class="timeline-empty">
          暂无时间段，点击下方「+ 添加时间段」开始编排
        </div>

        <div v-else class="timeline-tracks">
          <div v-for="(row, idx) in activeRows" :key="idx" class="timeline-track">
            <div class="track-label" :title="programTitle(row.programId)">
              {{ programTitle(row.programId) }}
            </div>
            <div class="track-lane">
              <div
                v-for="(seg, sIdx) in computeSegments(row)"
                :key="sIdx"
                class="track-block"
                :class="`track-block--${programPlayType(row.programId)}`"
                :style="{ left: `${seg.left}%`, width: `${seg.width}%` }"
                :title="`${programTitle(row.programId)} (${row.startTime} - ${row.endTime}${row.crossMidnight ? ' 跨零点' : ''})`"
              >
                <span class="font-mono-num">{{ seg.label }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 时间段明细编辑表 -->
    <div class="pis-card">
      <div class="card-header">
        <span class="section-title">
          {{ form.planType === 'daily' ? '每日时间段明细（生效期内每天生效）' : '周计划按星期配置' }}
        </span>
        <el-button type="primary" size="small" @click="addRow(activeDay)">
          + 添加时间段
        </el-button>
      </div>

      <template v-if="form.planType === 'daily'">
        <el-table :data="dailyRows" style="width: 100%; margin-top: 12px">
          <el-table-column label="绑定栏目" min-width="240">
            <template #default="{ row }">
              <el-select v-model="row.programId" placeholder="请选择栏目" style="width: 100%" filterable>
                <el-option
                  v-for="p in programs"
                  :key="p.id"
                  :label="`${p.name}（${playTypeMeta(p.playType).label}）`"
                  :value="p.id"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="开始时间" width="160">
            <template #default="{ row }">
              <el-time-picker
                v-model="row.startTime"
                format="HH:mm"
                value-format="HH:mm"
                :clearable="false"
                style="width: 100%"
              />
            </template>
          </el-table-column>
          <el-table-column label="结束时间" width="160">
            <template #default="{ row }">
              <el-time-picker
                v-model="row.endTime"
                format="HH:mm"
                value-format="HH:mm"
                :clearable="false"
                style="width: 100%"
              />
            </template>
          </el-table-column>
          <el-table-column label="跨零点" width="100" align="center">
            <template #default="{ row }">
              <el-switch v-model="row.crossMidnight" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90" align="center">
            <template #default="{ $index }">
              <el-button size="small" type="danger" text @click="removeRow(dailyRows, $index)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="dailyRows.length === 0" description="暂无时间段，点击右上角添加" :image-size="60" />
      </template>

      <template v-else>
        <el-tabs v-model="activeDay" style="margin-top: 10px">
          <el-tab-pane
            v-for="(day, index) in WEEK_DAYS"
            :key="index"
            :label="`周${day} (${weeklyRows[index + 1]?.length || 0})`"
            :name="String(index + 1)"
          >
            <el-table :data="weeklyRows[index + 1] || []" style="width: 100%">
              <el-table-column label="绑定栏目" min-width="240">
                <template #default="{ row }">
                  <el-select v-model="row.programId" placeholder="请选择栏目" style="width: 100%" filterable>
                    <el-option
                      v-for="p in programs"
                      :key="p.id"
                      :label="`${p.name}（${playTypeMeta(p.playType).label}）`"
                      :value="p.id"
                    />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column label="开始时间" width="160">
                <template #default="{ row }">
                  <el-time-picker
                    v-model="row.startTime"
                    format="HH:mm"
                    value-format="HH:mm"
                    :clearable="false"
                    style="width: 100%"
                  />
                </template>
              </el-table-column>
              <el-table-column label="结束时间" width="160">
                <template #default="{ row }">
                  <el-time-picker
                    v-model="row.endTime"
                    format="HH:mm"
                    value-format="HH:mm"
                    :clearable="false"
                    style="width: 100%"
                  />
                </template>
              </el-table-column>
              <el-table-column label="跨零点" width="100" align="center">
                <template #default="{ row }">
                  <el-switch v-model="row.crossMidnight" size="small" />
                </template>
              </el-table-column>
              <el-table-column label="操作" width="90" align="center">
                <template #default="{ $index }">
                  <el-button size="small" type="danger" text @click="removeRow(weeklyRows[index + 1], $index)">
                    删除
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-empty
              v-if="!weeklyRows[index + 1] || weeklyRows[index + 1].length === 0"
              :description="`周${day}暂无时间段`"
              :image-size="52"
            />
          </el-tab-pane>
        </el-tabs>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createPlan, getPlanDetail, updatePlan, type ScheduleItem } from '@/api/plan'
import { getProgramList, type ProgramListItem } from '@/api/program'
import { getDeviceGroups, getDeviceList, type DeviceGroupOptions, type DeviceItem } from '@/api/device'
import { playTypeMeta } from '@/utils/format'

const router = useRouter()
const route = useRoute()

const isEdit = computed(() => !!route.params.id)
const editId = computed(() => Number(route.params.id))

const WEEK_DAYS = ['一', '二', '三', '四', '五', '六', '日']
const RULER_TICKS = [0, 4, 8, 12, 16, 20, 24]

const formRef = ref<FormInstance>()
const loading = ref(false)
const saving = ref(false)

const form = reactive({
  name: '',
  planType: 'daily' as 'daily' | 'weekly',
  targetScope: 'ALL' as 'ALL' | 'LINE' | 'GROUP' | 'DEVICE',
  targetValue: '',
  dateRange: null as [string, string] | null
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入计划名称', trigger: 'blur' }],
  planType: [{ required: true, message: '请选择计划类型', trigger: 'change' }],
  dateRange: [{ required: true, message: '请选择生效日期', trigger: 'change' }]
}

interface RowItem {
  programId: number | null
  dayOfWeek: number | null
  startTime: string
  endTime: string
  crossMidnight: boolean
}

const dailyRows = ref<RowItem[]>([])
const weeklyRows = reactive<Record<number, RowItem[]>>({
  1: [],
  2: [],
  3: [],
  4: [],
  5: [],
  6: [],
  7: []
})
const activeDay = ref('1')

const programs = ref<ProgramListItem[]>([])
const groupOptions = ref<DeviceGroupOptions>({ lines: [], groups: [] })
const devices = ref<DeviceItem[]>([])

const scopeValueLabel = computed(() => {
  if (form.targetScope === 'LINE') return '目标线路'
  if (form.targetScope === 'GROUP') return '目标屏组'
  return '目标终端编码'
})

const scopeOptions = computed(() => {
  if (form.targetScope === 'LINE') {
    return groupOptions.value.lines.map((l) => ({ label: l, value: l }))
  }
  if (form.targetScope === 'GROUP') {
    return groupOptions.value.groups.map((g) => ({ label: g, value: g }))
  }
  return devices.value.map((d) => ({
    label: `${d.code} · ${d.name}${d.stationName ? ` (${d.stationName})` : ''}`,
    value: d.code
  }))
})

const activeRows = computed(() => {
  if (form.planType === 'daily') return dailyRows.value
  return weeklyRows[Number(activeDay.value)] || []
})

const programById = computed(() => new Map(programs.value.map((p) => [p.id, p])))
const programTitle = (id: number | null) =>
  (id ? programById.value.get(id)?.name : null) || '未选择栏目'
const programPlayType = (id: number | null) =>
  (id ? programById.value.get(id)?.playType : null) || 'loop'

const toMinutes = (hhmm: string): number | null => {
  const m = /^(\d{2}):(\d{2})$/.exec((hhmm || '').trim())
  if (!m) return null
  const h = Number(m[1])
  const min = Number(m[2])
  if (h < 0 || h > 23 || min < 0 || min > 59) return null
  return h * 60 + min
}

const computeSegments = (row: RowItem) => {
  const s = toMinutes(row.startTime)
  const e = toMinutes(row.endTime)
  if (s === null || e === null) return []
  if (row.crossMidnight) {
    if (e >= s) return []
    return [
      { left: (s / 1440) * 100, width: ((1440 - s) / 1440) * 100, label: `${row.startTime}~24:00` },
      { left: 0, width: Math.max(1.5, (e / 1440) * 100), label: `00:00~${row.endTime}` }
    ]
  }
  if (e <= s) return []
  return [{ left: (s / 1440) * 100, width: Math.max(1.5, ((e - s) / 1440) * 100), label: `${row.startTime}-${row.endTime}` }]
}

const overlapWarnings = computed(() => {
  const intervals: Array<{ name: string; playType: string; start: number; end: number }> = []
  for (const row of activeRows.value) {
    const s = toMinutes(row.startTime)
    const e = toMinutes(row.endTime)
    if (s === null || e === null) continue
    const name = programTitle(row.programId)
    const playType = programPlayType(row.programId)
    if (row.crossMidnight && e < s) {
      intervals.push({ name, playType, start: s, end: 1440 })
      intervals.push({ name, playType, start: 0, end: e })
    } else if (!row.crossMidnight && e > s) {
      intervals.push({ name, playType, start: s, end: e })
    }
  }
  const warnings: string[] = []
  for (let i = 0; i < intervals.length; i++) {
    for (let j = i + 1; j < intervals.length; j++) {
      const a = intervals[i]
      const b = intervals[j]
      if (Math.max(a.start, b.start) < Math.min(a.end, b.end)) {
        warnings.push(`「${a.name}」与「${b.name}」时段存在交叉`)
      }
    }
  }
  return warnings
})

const addRow = (dayKey?: string) => {
  const row: RowItem = {
    programId: programs.value[0]?.id ?? null,
    dayOfWeek: null,
    startTime: '08:00',
    endTime: '12:00',
    crossMidnight: false
  }
  if (form.planType === 'daily') {
    dailyRows.value.push(row)
  } else {
    const day = Number(dayKey || activeDay.value)
    row.dayOfWeek = day
    weeklyRows[day].push(row)
  }
}

const removeRow = (list: RowItem[] | undefined, index: number) => {
  list?.splice(index, 1)
}

const validateAndCollectItems = (): ScheduleItem[] | null => {
  const items: ScheduleItem[] = []
  const validateRow = (row: RowItem, label: string): boolean => {
    if (!row.programId) {
      ElMessage.warning(`${label}存在未选择栏目的时间段`)
      return false
    }
    const s = toMinutes(row.startTime)
    const e = toMinutes(row.endTime)
    if (s === null || e === null) {
      ElMessage.warning(`${label}时间格式必须为 HH:mm`)
      return false
    }
    if (row.crossMidnight) {
      if (e >= s) {
        ElMessage.warning(`${label}跨零点时段结束时间必须早于开始时间（如 22:00 - 02:00）`)
        return false
      }
    } else if (e <= s) {
      ElMessage.warning(`${label}结束时间必须晚于开始时间（若需跨零点请开启「跨零点」开关）`)
      return false
    }
    return true
  }

  if (form.planType === 'daily') {
    for (let i = 0; i < dailyRows.value.length; i++) {
      const row = dailyRows.value[i]
      if (!validateRow(row, `第 ${i + 1} 行`)) return null
      items.push({
        programId: row.programId!,
        startTime: row.startTime,
        endTime: row.endTime,
        crossMidnight: row.crossMidnight
      })
    }
  } else {
    for (const day of [1, 2, 3, 4, 5, 6, 7]) {
      for (let i = 0; i < weeklyRows[day].length; i++) {
        const row = weeklyRows[day][i]
        if (!validateRow(row, `周${WEEK_DAYS[day - 1]}第 ${i + 1} 行`)) return null
        items.push({
          programId: row.programId!,
          dayOfWeek: day,
          startTime: row.startTime,
          endTime: row.endTime,
          crossMidnight: row.crossMidnight
        })
      }
    }
  }

  if (items.length === 0) {
    ElMessage.warning('请至少添加一条时间段配置')
    return null
  }
  return items
}

const handleSave = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
    if (form.targetScope !== 'ALL' && !form.targetValue.trim()) {
      ElMessage.warning(`请选择或输入${scopeValueLabel.value}`)
      return
    }
    const items = validateAndCollectItems()
    if (!items) return

    saving.value = true
    const payload = {
      name: form.name.trim(),
      planType: form.planType,
      targetScope: form.targetScope,
      targetValue: form.targetScope === 'ALL' ? null : form.targetValue.trim(),
      startDate: form.dateRange![0],
      endDate: form.dateRange![1],
      schedule: { items }
    }

    if (isEdit.value) {
      await updatePlan(editId.value, payload)
      ElMessage.success('计划已更新')
    } else {
      await createPlan(payload)
      ElMessage.success('计划已创建（草稿），请在列表页点击「发布」生效')
    }
    router.push('/dashboard/plan')
  } catch {
    // 校验失败或拦截器已提示
  } finally {
    saving.value = false
  }
}

const handleCancel = () => router.push('/dashboard/plan')

const loadData = async () => {
  loading.value = true
  try {
    const [progRes, grpRes, devRes] = await Promise.all([
      getProgramList({ page: 1, size: 1000 }),
      getDeviceGroups(),
      getDeviceList({ page: 1, size: 200 })
    ])
    programs.value = progRes.data.content
    groupOptions.value = grpRes.data
    devices.value = devRes.data.content

    if (isEdit.value) {
      const detailRes = await getPlanDetail(editId.value)
      const detail = detailRes.data
      form.name = detail.name
      form.planType = detail.planType
      form.targetScope = (detail.targetScope || 'ALL') as 'ALL' | 'LINE' | 'GROUP' | 'DEVICE'
      form.targetValue = detail.targetValue || ''
      form.dateRange = [detail.startDate, detail.endDate]

      for (const item of detail.items || []) {
        const row: RowItem = {
          programId: item.programId,
          dayOfWeek: item.dayOfWeek ?? null,
          startTime: item.startTime,
          endTime: item.endTime,
          crossMidnight: !!item.crossMidnight
        }
        if (form.planType === 'daily') {
          dailyRows.value.push(row)
        } else if (item.dayOfWeek) {
          weeklyRows[item.dayOfWeek].push(row)
        }
      }
    }
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

onMounted(() => loadData())
</script>

<style scoped>
.base-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 0 18px;
}

.timeline-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.section-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--pis-text);
}

.section-sub {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--pis-text-muted);
}

.legend-row {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12px;
  color: var(--pis-text-secondary);
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.dot {
  width: 10px;
  height: 10px;
  border-radius: 3px;
  display: inline-block;
}

.dot--loop {
  background: #2563eb;
}

.dot--insert {
  background: #f59e0b;
}

.dot--emergency {
  background: #ef4444;
}

.timeline-box {
  border: 1px solid var(--pis-border);
  border-radius: 10px;
  background: var(--pis-surface-subtle);
  padding: 12px 16px;
}

.timeline-ruler {
  position: relative;
  height: 22px;
  margin-left: 140px;
  border-bottom: 1px solid var(--pis-border-strong);
  margin-bottom: 10px;
}

.ruler-tick {
  position: absolute;
  top: 0;
  transform: translateX(-50%);
  font-size: 11px;
  color: var(--pis-text-muted);
}

.timeline-empty {
  padding: 20px;
  text-align: center;
  font-size: 12.5px;
  color: var(--pis-text-muted);
}

.timeline-tracks {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.timeline-track {
  display: flex;
  align-items: center;
  gap: 12px;
}

.track-label {
  width: 128px;
  font-size: 12.5px;
  font-weight: 500;
  color: var(--pis-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex-shrink: 0;
}

.track-lane {
  position: relative;
  flex: 1;
  height: 28px;
  border-radius: 6px;
  background: var(--pis-surface);
  border: 1px solid var(--pis-border);
  overflow: hidden;
}

.track-block {
  position: absolute;
  top: 3px;
  bottom: 3px;
  border-radius: 4px;
  color: #ffffff;
  font-size: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0 6px;
  overflow: hidden;
  white-space: nowrap;
}

.track-block--loop {
  background: #2563eb;
}

.track-block--insert {
  background: #f59e0b;
}

.track-block--emergency {
  background: #ef4444;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
