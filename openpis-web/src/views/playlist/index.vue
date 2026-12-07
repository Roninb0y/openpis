<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">播表管理</h1>
        <p class="pis-page-subtitle">将媒体素材编排为有序播表，支持拖拽调整播放顺序与自定义单条驻留时长</p>
      </div>
      <div class="pis-page-actions">
        <el-button type="primary" @click="router.push('/dashboard/playlist/create')">
          <el-icon style="margin-right: 5px"><Plus /></el-icon>新建播表
        </el-button>
      </div>
    </div>

    <div class="pis-card">
      <div class="pis-toolbar">
        <div class="pis-toolbar-left">
          <el-radio-group v-model="searchType" @change="handleSearch">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="video">视频播表</el-radio-button>
            <el-radio-button value="image">图片播表</el-radio-button>
            <el-radio-button value="text">字幕播表</el-radio-button>
          </el-radio-group>
          <el-input
            v-model="searchKeyword"
            placeholder="搜索播表名称..."
            clearable
            style="width: 240px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-button @click="handleSearch">搜索</el-button>
        </div>
      </div>

      <el-table :data="playlistList" v-loading="loading" style="width: 100%; margin-top: 16px">
        <el-table-column prop="id" label="ID" width="72" />
        <el-table-column prop="name" label="播表名称" min-width="200" show-overflow-tooltip />
        <el-table-column label="类型" width="120">
          <template #default="{ row }">
            <span class="pis-pill" :class="`pis-pill--${materialTypeMeta(row.type).tone}`">
              {{ materialTypeMeta(row.type).label }}播表
            </span>
          </template>
        </el-table-column>
        <el-table-column label="媒体数量" width="110" align="center">
          <template #default="{ row }">
            <span class="font-mono-num">{{ row.itemCount }}</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="180">
          <template #default="{ row }">
            <span class="font-mono-num">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button size="small" plain @click="router.push(`/dashboard/playlist/edit/${row.id}`)">编辑</el-button>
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
import { deletePlaylist, getPlaylistList, type PlaylistListItem } from '@/api/playlist'
import { formatDateTime, materialTypeMeta } from '@/utils/format'

const router = useRouter()
const loading = ref(false)
const playlistList = ref<PlaylistListItem[]>([])
const page = ref(1)
const size = ref(10)
const total = ref(0)
const searchType = ref('')
const searchKeyword = ref('')

const loadData = async () => {
  loading.value = true
  try {
    const res = await getPlaylistList({
      page: page.value,
      size: size.value,
      type: searchType.value || undefined,
      keyword: searchKeyword.value.trim() || undefined
    })
    playlistList.value = res.data.content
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

const handleDelete = async (row: PlaylistListItem) => {
  try {
    await ElMessageBox.confirm(`确定删除播表「${row.name}」吗？此操作不可恢复。`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await deletePlaylist(row.id)
    ElMessage.success('删除成功')
    await loadData()
  } catch {
    // 取消或报错
  }
}

onMounted(() => loadData())
</script>
