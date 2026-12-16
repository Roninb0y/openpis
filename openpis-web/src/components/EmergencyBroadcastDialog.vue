<template>
  <el-dialog
    :model-value="visible"
    width="560px"
    @close="handleClose"
  >
    <template #header>
      <div class="em-dialog-header">
        <BrandLogo class="em-dialog-logo" />
        <span class="em-dialog-title">一键紧急插播下发</span>
        <span class="pis-pill pis-pill--danger">OCC 最高优先级</span>
      </div>
    </template>
    <el-alert
      type="warning"
      :closable="false"
      show-icon
      style="margin-bottom: 18px"
      title="紧急插播优先级（emergency）高于一切日常垫播与临时插播，发布后将通过 WebSocket 秒级接管目标终端画面。"
    />

    <el-form :model="form" label-width="96px">
      <el-form-item label="插播方式">
        <el-radio-group v-model="form.mode">
          <el-radio-button value="NOTICE">快速文本通告</el-radio-button>
          <el-radio-button value="PROGRAM">已有栏目接管</el-radio-button>
        </el-radio-group>
      </el-form-item>

      <template v-if="form.mode === 'NOTICE'">
        <el-form-item label="轨交预设">
          <div class="preset-row">
            <el-button
              v-for="preset in presets"
              :key="preset.label"
              size="small"
              plain
              @click="applyPreset(preset)"
            >
              {{ preset.label }}
            </el-button>
          </div>
        </el-form-item>

        <el-form-item label="通告标题" required>
          <el-input v-model="form.title" placeholder="例如：1号线临时行车调整通告" maxlength="120" />
        </el-form-item>

        <el-form-item label="通告正文" required>
          <el-input
            v-model="form.noticeText"
            type="textarea"
            :rows="3"
            placeholder="请输入将在终端全屏滚动播放的紧急文本..."
            maxlength="2000"
            show-word-limit
          />
        </el-form-item>
      </template>

      <template v-else>
        <el-form-item label="选择栏目" required>
          <el-select v-model="form.programId" placeholder="请选择要立即接管的栏目" style="width: 100%" filterable>
            <el-option
              v-for="p in programs"
              :key="p.id"
              :label="`${p.name}（${playTypeMeta(p.playType).label}）`"
              :value="p.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="插播名称">
          <el-input v-model="form.title" placeholder="可选，默认使用栏目名称" maxlength="120" />
        </el-form-item>
      </template>

      <el-form-item label="投放范围">
        <el-radio-group v-model="form.targetScope" @change="form.targetValue = ''">
          <el-radio value="ALL">全线终端</el-radio>
          <el-radio value="LINE">按线路</el-radio>
          <el-radio value="GROUP">按屏组</el-radio>
          <el-radio value="DEVICE">指定终端</el-radio>
        </el-radio-group>
      </el-form-item>

      <el-form-item v-if="form.targetScope !== 'ALL'" :label="scopeInputLabel" required>
        <el-select
          v-model="form.targetValue"
          filterable
          allow-create
          default-first-option
          :placeholder="`请选择或输入${scopeInputLabel}`"
          style="width: 100%"
        >
          <el-option
            v-for="opt in targetOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="持续时长">
        <div class="duration-row">
          <el-radio-group v-model="form.durationMinutes" size="small">
            <el-radio-button :value="15">15 分钟</el-radio-button>
            <el-radio-button :value="30">30 分钟</el-radio-button>
            <el-radio-button :value="60">60 分钟</el-radio-button>
            <el-radio-button :value="120">2 小时</el-radio-button>
          </el-radio-group>
          <el-input-number v-model="form.durationMinutes" :min="1" :max="1440" size="small" style="width: 110px" />
        </div>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="handleClose">取消</el-button>
      <el-button type="danger" :loading="submitting" @click="handleSubmit">
        立即下发应急播控
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { broadcastEmergency } from '@/api/emergency'
import { getDeviceGroups, getDeviceList, type DeviceGroupOptions, type DeviceItem } from '@/api/device'
import { getProgramList, type ProgramListItem } from '@/api/program'
import { playTypeMeta } from '@/utils/format'
import BrandLogo from '@/components/BrandLogo.vue'

const props = defineProps<{
  visible: boolean
}>()

const emit = defineEmits<{
  'update:visible': [val: boolean]
  success: []
}>()

const submitting = ref(false)
const programs = ref<ProgramListItem[]>([])
const groupOptions = ref<DeviceGroupOptions>({ lines: [], groups: [] })
const devices = ref<DeviceItem[]>([])

const form = reactive({
  mode: 'NOTICE' as 'NOTICE' | 'PROGRAM',
  title: '',
  noticeText: '',
  programId: null as number | null,
  targetScope: 'ALL' as 'ALL' | 'LINE' | 'GROUP' | 'DEVICE',
  targetValue: '',
  durationMinutes: 30
})

const presets = [
  {
    label: '列车晚点提示',
    title: '列车运行调整通告',
    text: '【运营通知】受前方区间临时调度影响，本线部分列车预计晚点 5~8 分钟，请各位乘客听从车站工作人员引导，有序候车。'
  },
  {
    label: '大客流限流疏导',
    title: '车站大客流安全提示',
    text: '【客流疏导】当前站台客流较大，请勿在扶梯口及屏蔽门处滞留，先下后上、分散车门排队候车，如需帮助请联系站务人员。'
  },
  {
    label: '末班车发车提醒',
    title: '末班车运营提醒',
    text: '【末班车提醒】距今日末班车进站不足 15 分钟，请需乘车的乘客抓紧时间刷卡进站，合理安排换乘路线。'
  }
]

const scopeInputLabel = computed(() => {
  if (form.targetScope === 'LINE') return '目标线路'
  if (form.targetScope === 'GROUP') return '目标屏组'
  return '目标终端编码'
})

const targetOptions = computed(() => {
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

const applyPreset = (preset: { title: string; text: string }) => {
  form.title = preset.title
  form.noticeText = preset.text
}

const loadOptions = async () => {
  try {
    const [progRes, grpRes, devRes] = await Promise.all([
      getProgramList({ page: 1, size: 200 }),
      getDeviceGroups(),
      getDeviceList({ page: 1, size: 200 })
    ])
    programs.value = progRes.data.content
    groupOptions.value = grpRes.data
    devices.value = devRes.data.content
  } catch {
    // 拦截器已提示
  }
}

watch(
  () => props.visible,
  (val) => {
    if (val) loadOptions()
  }
)

const handleClose = () => {
  emit('update:visible', false)
}

const handleSubmit = async () => {
  if (form.mode === 'NOTICE') {
    if (!form.title.trim()) {
      ElMessage.warning('请填写通告标题')
      return
    }
    if (!form.noticeText.trim()) {
      ElMessage.warning('请填写通告正文')
      return
    }
  } else if (!form.programId) {
    ElMessage.warning('请选择要接管的栏目')
    return
  }
  if (form.targetScope !== 'ALL' && !form.targetValue.trim()) {
    ElMessage.warning(`请选择或输入${scopeInputLabel.value}`)
    return
  }

  submitting.value = true
  try {
    await broadcastEmergency({
      mode: form.mode,
      title: form.title.trim() || undefined,
      noticeText: form.noticeText.trim() || undefined,
      programId: form.programId,
      durationMinutes: form.durationMinutes,
      targetScope: form.targetScope,
      targetValue: form.targetScope === 'ALL' ? null : form.targetValue.trim()
    })
    ElMessage.success('紧急插播已下发并推送至目标终端')
    emit('success')
    emit('update:visible', false)
  } catch {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.em-dialog-header {
  display: flex;
  align-items: center;
  gap: 10px;
}

.em-dialog-logo {
  width: 24px;
  height: 24px;
  flex-shrink: 0;
}

.em-dialog-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--pis-text);
}

.preset-row {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.duration-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
</style>
