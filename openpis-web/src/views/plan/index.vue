<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">播控计划</h1>
        <p class="pis-page-subtitle">
          编排日计划与周计划时段（支持跨零点与线路/屏组/终端精准投放），发布后自动通过 WebSocket 推送至终端
        </p>
      </div>
      <div class="pis-page-actions">
        <el-button type="primary" @click="router.push('/dashboard/plan/create')">
          <el-icon style="margin-right: 5px"><Plus /></el-icon>新建计划
        </el-button>
      </div>
    </div>

    <div class="pis-card">
      <div class="pis-toolbar">
        <div class="pis-toolbar-left">
          <el-select v-model="searchStatus" placeholder="发布状态" clearable style="width: 130px" @change="handleSearch">
            <el-option label="草稿" :value="0" />
            <el-option label="已发布" :value="1" />
          </el-select>
          <el-input
            v-model="searchKeyword"
            placeholder="搜索计划名称..."
            clearable
            style="width: 240px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-button @click="handleSearch">搜索</el-button>
        </div>
      </div>

      <el-table :data="planList" v-loading="loading" style="width: 100%; margin-top: 16px">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="name" label="计划名称" min-width="180" show-overflow-tooltip />
        <el-table-column label="类型" width="95" align="center">
          <template #default="{ row }">
            <span class="pis-pill pis-pill--primary">
              {{ row.planType === 'daily' ? '日计划' : '周计划' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="投放范围" min-width="150">
          <template #default="{ row }">
            <span class="pis-pill" :class="`pis-pill--${targetScopeMeta(row.targetScope, row.targetValue).tone}`">
              {{ targetScopeMeta(row.targetScope, row.targetValue).label }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="生效期" width="210" align="center">
          <template #default="{ row }">
            <span class="font-mono-num">{{ row.startDate }} ~ {{ row.endDate }}</span>
          </template>
        </el-table-column>
        <el-table-column label="时段数" width="85" align="center">
          <template #default="{ row }">
            <span class="font-mono-num">{{ row.itemCount }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="105" align="center">
          <template #default="{ row }">
            <span class="pis-pill" :class="row.status === 1 ? 'pis-pill--success' : 'pis-pill--neutral'">
              <span v-if="row.status === 1" class="pulse-dot pulse-dot--live"></span>
              {{ row.status === 1 ? '已发布' : '草稿' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="175">
          <template #default="{ row }">
            <span class="font-mono-num">{{ formatDateTime(row.updatedAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button size="small" plain @click="router.push(`/dashboard/plan/edit/${row.id}`)">编辑</el-button>
            <el-button
              v-if="row.status === 0"
              size="small"
              type="success"
              plain
              :loading="togglingId === row.id"
              @click="handlePublish(row)"
            >
              发布
            </el-button>
            <el-button
              v-else
              size="small"
              type="warning"
              plain
              :loading="togglingId === row.id"
              @click="handleUnpublish(row)"
            >
              撤销
            </el-button>
            <el-button size="small" type="danger" text @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pis-pagination">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadData"
        />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deletePlan, getPlanList, publishPlan, unpublishPlan, type PlanListItem } from '@/api/plan'
import { formatDateTime, targetScopeMeta } from '@/utils/format'

const router = useRouter()
const loading = ref(false)
const togglingId = ref<number | null>(null)
const planList = ref<PlanListItem[]>([])
const page = ref(1)
const size = ref(10)
const total = ref(0)
const searchStatus = ref<number | null>(null)
const searchKeyword = ref('')

const loadData = async () => {
  loading.value = true
  try {
    const res = await getPlanList({
      page: page.value,
      size: size.value,
      status: searchStatus.value ?? undefined,
      keyword: searchKeyword.value.trim() || undefined
    })
    planList.value = res.data.content
    total.value = res.data.totalElements
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  page.value = 1
  loadData()
}

const handlePublish = async (row: PlanListItem) => {
  togglingId.value = row.id
  try {
    await publishPlan(row.id)
    ElMessage.success('计划已发布，目标终端将实时同步')
    await loadData()
  } catch {
    // 拦截器已提示
  } finally {
    togglingId.value = null
  }
}

const handleUnpublish = async (row: PlanListItem) => {
  togglingId.value = row.id
  try {
    await unpublishPlan(row.id)
    ElMessage.success('计划已撤销')
    await loadData()
  } catch {
    // 拦截器已提示
  } finally {
    togglingId.value = null
  }
}

const handleDelete = async (row: PlanListItem) => {
  try {
    await ElMessageBox.confirm(`确定删除计划「${row.name}」吗？`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await deletePlan(row.id)
    ElMessage.success('已删除')
    await loadData()
  } catch {
    // 取消或报错
  }
}

onMounted(() => loadData())
</script>
