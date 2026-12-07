<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">栏目管理</h1>
        <p class="pis-page-subtitle">将版面布局与对应类型播表绑定为可排期栏目，并定义垫播 / 插播 / 紧急优先级</p>
      </div>
      <div class="pis-page-actions">
        <el-button type="primary" @click="router.push('/dashboard/program/create')">
          <el-icon style="margin-right: 5px"><Plus /></el-icon>新建栏目
        </el-button>
      </div>
    </div>

    <div class="pis-card">
      <div class="pis-toolbar">
        <div class="pis-toolbar-left">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索栏目名称..."
            clearable
            style="width: 260px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-button @click="handleSearch">搜索</el-button>
        </div>
      </div>

      <el-table :data="programList" v-loading="loading" style="width: 100%; margin-top: 16px">
        <el-table-column prop="id" label="ID" width="72" />
        <el-table-column prop="name" label="栏目名称" min-width="190" show-overflow-tooltip />
        <el-table-column prop="layoutName" label="关联布局" min-width="160" show-overflow-tooltip />
        <el-table-column label="播放类型" width="125">
          <template #default="{ row }">
            <span class="pis-pill" :class="`pis-pill--${playTypeMeta(row.playType).tone}`">
              {{ playTypeMeta(row.playType).label }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="绑定模块数" width="110" align="center">
          <template #default="{ row }">
            <span class="font-mono-num">{{ row.moduleCount }}</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="180">
          <template #default="{ row }">
            <span class="font-mono-num">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button size="small" plain @click="router.push(`/dashboard/program/edit/${row.id}`)">编辑</el-button>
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
import { deleteProgram, getProgramList, type ProgramListItem } from '@/api/program'
import { formatDateTime, playTypeMeta } from '@/utils/format'

const router = useRouter()
const loading = ref(false)
const programList = ref<ProgramListItem[]>([])
const page = ref(1)
const size = ref(10)
const total = ref(0)
const searchKeyword = ref('')

const loadData = async () => {
  loading.value = true
  try {
    const res = await getProgramList({
      page: page.value,
      size: size.value,
      keyword: searchKeyword.value.trim() || undefined
    })
    programList.value = res.data.content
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

const handleDelete = async (row: ProgramListItem) => {
  try {
    await ElMessageBox.confirm(`确定删除栏目「${row.name}」吗？若已被计划引用将被拦截保护。`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await deleteProgram(row.id)
    ElMessage.success('已删除')
    await loadData()
  } catch {
    // 取消或报错
  }
}

onMounted(() => loadData())
</script>
