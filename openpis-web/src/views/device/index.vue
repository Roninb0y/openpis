<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">终端监控中心</h1>
        <p class="pis-page-subtitle">
          查看全线站台屏、站厅屏与车载屏的心跳在线状态、当前在播栏目，支持按线路/屏组运维与远程重载
        </p>
      </div>
      <div class="pis-page-actions">
        <el-button v-if="userStore.isAdmin" type="warning" plain @click="handleReloadAll">
          <el-icon style="margin-right: 5px"><RefreshRight /></el-icon>全线终端重载
        </el-button>
        <el-button type="primary" @click="openCreate">
          <el-icon style="margin-right: 5px"><Plus /></el-icon>预登记终端
        </el-button>
      </div>
    </div>

    <!-- 筛选栏 -->
    <div class="pis-card">
      <div class="pis-toolbar">
        <div class="pis-toolbar-left">
          <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 120px" @change="onSearch">
            <el-option label="在线" value="online" />
            <el-option label="离线" value="offline" />
          </el-select>
          <el-select v-model="filters.lineName" placeholder="全部线路" clearable style="width: 140px" @change="onSearch">
            <el-option v-for="l in groupOptions.lines" :key="l" :label="l" :value="l" />
          </el-select>
          <el-select v-model="filters.groupTag" placeholder="全部屏组" clearable style="width: 140px" @change="onSearch">
            <el-option v-for="g in groupOptions.groups" :key="g" :label="g" :value="g" />
          </el-select>
          <el-input
            v-model="filters.keyword"
            placeholder="搜索编码 / 名称 / 站点..."
            clearable
            style="width: 240px"
            @keyup.enter="onSearch"
            @clear="onSearch"
          />
          <el-button @click="onSearch">查询</el-button>
        </div>
        <div class="pis-toolbar-right">
          <el-button :loading="loading" @click="loadDevices">
            <el-icon style="margin-right: 4px"><Refresh /></el-icon>刷新列表
          </el-button>
        </div>
      </div>

      <el-table :data="list" v-loading="loading" style="width: 100%; margin-top: 16px">
        <el-table-column label="状态" width="96">
          <template #default="{ row }">
            <span class="pis-pill" :class="row.status === 'online' ? 'pis-pill--success' : 'pis-pill--neutral'">
              <span class="pulse-dot" :class="{ 'pulse-dot--live': row.status === 'online' }"></span>
              {{ row.status === 'online' ? '在线' : '离线' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="设备编码 / 名称" min-width="200">
          <template #default="{ row }">
            <div class="dev-identity">
              <span class="font-mono-num dev-code">{{ row.code }}</span>
              <span class="dev-name">{{ row.name }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="线路 / 站点 / 分组" min-width="210">
          <template #default="{ row }">
            <div class="meta-tags">
              <span v-if="row.lineName" class="pis-pill pis-pill--info">{{ row.lineName }}</span>
              <span v-if="row.stationName" class="pis-pill pis-pill--neutral">{{ row.stationName }}</span>
              <span v-if="row.groupTag" class="pis-pill pis-pill--warning">{{ row.groupTag }}</span>
              <span v-if="!row.lineName && !row.stationName && !row.groupTag" class="muted-text">未分组</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="信令通道" width="110" align="center">
          <template #default="{ row }">
            <span class="pis-pill" :class="row.wsConnected ? 'pis-pill--primary' : 'pis-pill--neutral'">
              {{ row.wsConnected ? 'WS 实时' : '轮询/离线' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="当前在播栏目 / 计划" min-width="210">
          <template #default="{ row }">
            <div v-if="row.currentProgramName" class="playing-box">
              <div class="playing-prog">{{ row.currentProgramName }}</div>
              <div class="playing-plan">{{ row.currentPlanName || '-' }}</div>
            </div>
            <span v-else class="muted-text">暂无命中计划</span>
          </template>
        </el-table-column>

        <el-table-column label="最后心跳 / IP" width="175">
          <template #default="{ row }">
            <div class="hb-box font-mono-num">
              <div>{{ formatRelativeTime(row.lastHeartbeat) }}</div>
              <div class="hb-ip">{{ row.lastIp || '-' }}</div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button size="small" plain @click="openPreview(row.code)">预览屏</el-button>
            <el-button
              size="small"
              type="primary"
              plain
              :disabled="!row.wsConnected"
              @click="handleReloadOne(row)"
            >
              刷新
            </el-button>
            <el-button size="small" text @click="openEdit(row)">编辑</el-button>
            <el-button
              v-if="userStore.isAdmin"
              size="small"
              type="danger"
              text
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pis-pagination">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadDevices"
        />
      </div>
    </div>

    <!-- 新增 / 编辑终端对话框 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑终端分组信息' : '预登记终端'" width="460px">
      <el-form :model="form" :rules="rules" ref="formRef" label-width="86px">
        <el-form-item label="设备编码" prop="code">
          <el-input v-model="form.code" :disabled="!!editingId" placeholder="例如：LINE1-P01" />
        </el-form-item>
        <el-form-item label="设备名称" prop="name">
          <el-input v-model="form.name" placeholder="例如：1号线人民广场站上行站台屏" />
        </el-form-item>
        <el-form-item label="所属线路">
          <el-input v-model="form.lineName" placeholder="例如：1号线" />
        </el-form-item>
        <el-form-item label="所属站点">
          <el-input v-model="form.stationName" placeholder="例如：人民广场站" />
        </el-form-item>
        <el-form-item label="屏幕分组">
          <el-select v-model="form.groupTag" filterable allow-create clearable placeholder="如：站台屏 / 站厅屏 / 车载屏" style="width: 100%">
            <el-option label="站台屏" value="站台屏" />
            <el-option label="站厅屏" value="站厅屏" />
            <el-option label="车载屏" value="车载屏" />
            <el-option label="出入口屏" value="出入口屏" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  createDevice,
  deleteDevice,
  getDeviceGroups,
  getDeviceList,
  reloadDevice,
  updateDevice,
  type DeviceGroupOptions,
  type DeviceItem
} from '@/api/device'
import { useUserStore } from '@/stores/user'
import { formatRelativeTime } from '@/utils/format'

const userStore = useUserStore()

const loading = ref(false)
const list = ref<DeviceItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const groupOptions = ref<DeviceGroupOptions>({ lines: [], groups: [] })

const filters = reactive({
  status: '',
  lineName: '',
  groupTag: '',
  keyword: ''
})

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const form = reactive({
  code: '',
  name: '',
  lineName: '',
  stationName: '',
  groupTag: ''
})

const rules: FormRules = {
  code: [{ required: true, message: '请输入设备编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入设备名称', trigger: 'blur' }]
}

const loadDevices = async () => {
  loading.value = true
  try {
    const [devRes, grpRes] = await Promise.all([
      getDeviceList({
        page: page.value,
        size: size.value,
        status: filters.status || undefined,
        lineName: filters.lineName || undefined,
        groupTag: filters.groupTag || undefined,
        keyword: filters.keyword || undefined
      }),
      getDeviceGroups()
    ])
    list.value = devRes.data.content
    total.value = devRes.data.totalElements
    groupOptions.value = grpRes.data
  } catch {
    // 错误已提示
  } finally {
    loading.value = false
  }
}

const onSearch = () => {
  page.value = 1
  loadDevices()
}

const openCreate = () => {
  editingId.value = null
  form.code = ''
  form.name = ''
  form.lineName = ''
  form.stationName = ''
  form.groupTag = ''
  dialogVisible.value = true
}

const openEdit = (row: DeviceItem) => {
  editingId.value = row.id
  form.code = row.code
  form.name = row.name
  form.lineName = row.lineName || ''
  form.stationName = row.stationName || ''
  form.groupTag = row.groupTag || ''
  dialogVisible.value = true
}

const submitForm = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
    saving.value = true
    if (editingId.value) {
      await updateDevice(editingId.value, {
        name: form.name.trim(),
        lineName: form.lineName.trim(),
        stationName: form.stationName.trim(),
        groupTag: form.groupTag.trim()
      })
      ElMessage.success('终端信息已更新')
    } else {
      await createDevice({
        code: form.code.trim(),
        name: form.name.trim(),
        lineName: form.lineName.trim() || undefined,
        stationName: form.stationName.trim() || undefined,
        groupTag: form.groupTag.trim() || undefined
      })
      ElMessage.success('终端预登记成功')
    }
    dialogVisible.value = false
    await loadDevices()
  } catch {
    // 错误已提示
  } finally {
    saving.value = false
  }
}

const openPreview = (code: string) => {
  window.open(`/player?code=${encodeURIComponent(code)}`, '_blank')
}

const handleReloadOne = async (row: DeviceItem) => {
  try {
    await reloadDevice(row.code)
    ElMessage.success(`已向 ${row.code} 发送远程重载指令`)
  } catch {
    // 错误已提示
  }
}

const handleReloadAll = async () => {
  try {
    await ElMessageBox.confirm('确定向所有在线 WebSocket 终端发送强制重载指令吗？', '全线终端重载', {
      type: 'warning'
    })
    await reloadDevice('ALL')
    ElMessage.success('全线重载指令已广播')
  } catch {
    // 取消或报错
  }
}

const handleDelete = async (row: DeviceItem) => {
  try {
    await ElMessageBox.confirm(`确定移除终端「${row.name} (${row.code})」吗？`, '提示', { type: 'warning' })
    await deleteDevice(row.id)
    ElMessage.success('已移除终端')
    await loadDevices()
  } catch {
    // 取消或报错
  }
}

onMounted(() => loadDevices())
</script>

<style scoped>
.dev-identity {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.dev-code {
  font-size: 13px;
  font-weight: 600;
  color: var(--pis-text);
}

.dev-name {
  font-size: 12px;
  color: var(--pis-text-muted);
}

.meta-tags {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.playing-box {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.playing-prog {
  font-size: 13px;
  font-weight: 500;
  color: var(--pis-text);
}

.playing-plan {
  font-size: 11.5px;
  color: var(--pis-text-muted);
}

.hb-box {
  font-size: 12.5px;
  color: var(--pis-text-secondary);
}

.hb-ip {
  font-size: 11.5px;
  color: var(--pis-text-muted);
}

.muted-text {
  font-size: 12px;
  color: var(--pis-text-muted);
}
</style>
