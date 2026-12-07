<template>
  <div class="pis-page">
    <div class="pis-page-header">
      <div>
        <h1 class="pis-page-title">媒体素材库</h1>
        <p class="pis-page-subtitle">
          集中管理站台/车载播放的图片、视频与滚动字幕文件（支持视频浏览器首帧截帧与画廊预览）
        </p>
      </div>
      <div class="pis-page-actions">
        <el-button type="primary" @click="showUploadDialog = true">
          <el-icon style="margin-right: 5px"><Upload /></el-icon>上传媒体
        </el-button>
      </div>
    </div>

    <div class="pis-card">
      <div class="pis-toolbar">
        <div class="pis-toolbar-left">
          <el-radio-group v-model="searchType" @change="handleSearch">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="image">图片</el-radio-button>
            <el-radio-button value="video">视频</el-radio-button>
            <el-radio-button value="text">字幕</el-radio-button>
          </el-radio-group>

          <el-input
            v-model="searchKeyword"
            placeholder="搜索素材标题..."
            clearable
            style="width: 240px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-button @click="handleSearch">搜索</el-button>
        </div>

        <div class="pis-toolbar-right">
          <el-radio-group v-model="viewMode" size="small">
            <el-radio-button value="grid">
              <el-icon><Grid /></el-icon> 画廊
            </el-radio-button>
            <el-radio-button value="table">
              <el-icon><List /></el-icon> 列表
            </el-radio-button>
          </el-radio-group>
        </div>
      </div>

      <!-- 画廊视图 -->
      <div v-if="viewMode === 'grid'" v-loading="loading" class="gallery-wrap">
        <el-empty v-if="!loading && materialList.length === 0" description="暂无媒体素材，点击右上角上传" />
        <div v-else class="gallery-grid">
          <div v-for="item in materialList" :key="item.id" class="media-card">
            <div class="media-thumb" @click="handlePreview(item)">
              <img
                v-if="item.type === 'image' || (item.type === 'video' && item.thumbnail)"
                :src="getFileUrl(item.thumbnail || item.filePath)"
                :alt="item.title"
                loading="lazy"
              />
              <div v-else-if="item.type === 'video'" class="thumb-placeholder thumb-placeholder--video">
                <el-icon :size="36"><VideoCamera /></el-icon>
                <span>视频素材</span>
              </div>
              <div v-else class="thumb-placeholder thumb-placeholder--text">
                <el-icon :size="34"><Document /></el-icon>
                <span>字幕文本</span>
              </div>

              <span class="thumb-type">
                <span class="pis-pill" :class="`pis-pill--${materialTypeMeta(item.type).tone}`">
                  {{ materialTypeMeta(item.type).label }}
                </span>
              </span>

              <span v-if="item.type === 'video'" class="thumb-duration font-mono-num">
                {{ formatDuration(item.duration) }}
              </span>
            </div>

            <div class="media-body">
              <div class="media-title" :title="item.title">{{ item.title }}</div>
              <div class="media-meta">
                <span class="font-mono-num">{{ formatDateTime(item.createdAt) }}</span>
              </div>
              <div class="media-actions">
                <el-button size="small" plain @click="handlePreview(item)">预览</el-button>
                <el-button size="small" text type="primary" @click="handleEdit(item)">编辑</el-button>
                <el-button size="small" text type="danger" @click="handleDelete(item)">删除</el-button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 列表视图 -->
      <el-table v-else :data="materialList" v-loading="loading" style="width: 100%; margin-top: 16px">
        <el-table-column prop="id" label="ID" width="72" />
        <el-table-column label="封面" width="110" align="center">
          <template #default="{ row }">
            <el-image
              v-if="row.type === 'image' || (row.type === 'video' && row.thumbnail)"
              :src="getFileUrl(row.thumbnail || row.filePath)"
              :preview-src-list="row.type === 'image' ? [getFileUrl(row.filePath)] : []"
              preview-teleported
              fit="cover"
              style="width: 80px; height: 48px; border-radius: 6px"
            />
            <el-icon v-else-if="row.type === 'video'" :size="24" color="var(--pis-success)"><VideoCamera /></el-icon>
            <el-icon v-else :size="24" color="var(--pis-warning)"><Document /></el-icon>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
        <el-table-column label="类型" width="96">
          <template #default="{ row }">
            <span class="pis-pill" :class="`pis-pill--${materialTypeMeta(row.type).tone}`">
              {{ materialTypeMeta(row.type).label }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="时长" width="110">
          <template #default="{ row }">
            <span class="font-mono-num">{{ row.type === 'video' ? formatDuration(row.duration) : '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" show-overflow-tooltip />
        <el-table-column label="创建时间" width="175">
          <template #default="{ row }">
            <span class="font-mono-num">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button size="small" plain @click="handlePreview(row)">预览</el-button>
            <el-button size="small" text type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button size="small" text type="danger" @click="handleDelete(row)">删除</el-button>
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

    <UploadDialog v-model:visible="showUploadDialog" @success="loadData" />
    <PreviewDialog v-model:visible="showPreviewDialog" :material="currentMaterial" />

    <el-dialog v-model="showEditDialog" title="编辑媒体信息" width="460px">
      <el-form :model="editForm" label-width="86px">
        <el-form-item label="标题">
          <el-input v-model="editForm.title" maxlength="255" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="editForm.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item v-if="editForm.type === 'video'" label="时长(秒)">
          <el-input-number v-model="editForm.duration" :min="0" :max="86400" />
          <span class="edit-tip">设为 0 时按浏览器自然播完切换</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showEditDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deleteMaterial, getMaterialList, updateMaterial, type Material } from '@/api/material'
import { getFileUrl } from '@/utils/file'
import { formatDateTime, formatDuration, materialTypeMeta } from '@/utils/format'
import UploadDialog from './components/UploadDialog.vue'
import PreviewDialog from './components/PreviewDialog.vue'

const loading = ref(false)
const viewMode = ref<'grid' | 'table'>('grid')
const materialList = ref<Material[]>([])
const page = ref(1)
const size = ref(12)
const total = ref(0)
const searchType = ref('')
const searchKeyword = ref('')

const showUploadDialog = ref(false)
const showPreviewDialog = ref(false)
const showEditDialog = ref(false)
const currentMaterial = ref<Material | null>(null)
const saving = ref(false)

const editForm = reactive({
  id: 0,
  title: '',
  description: '',
  duration: 0,
  type: ''
})

const loadData = async () => {
  loading.value = true
  try {
    const res = await getMaterialList({
      page: page.value,
      size: size.value,
      type: searchType.value || undefined,
      keyword: searchKeyword.value.trim() || undefined
    })
    materialList.value = res.data.content
    total.value = res.data.totalElements
  } catch {
    // 错误已由拦截器提示
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  page.value = 1
  loadData()
}

const handlePreview = (row: Material) => {
  currentMaterial.value = row
  showPreviewDialog.value = true
}

const handleEdit = (row: Material) => {
  editForm.id = row.id
  editForm.title = row.title
  editForm.description = row.description || ''
  editForm.duration = row.duration && row.duration > 0 ? row.duration : 0
  editForm.type = row.type
  showEditDialog.value = true
}

const saveEdit = async () => {
  saving.value = true
  try {
    await updateMaterial(editForm.id, {
      title: editForm.title.trim(),
      description: editForm.description,
      duration: editForm.duration
    })
    ElMessage.success('保存成功')
    showEditDialog.value = false
    await loadData()
  } catch {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

const handleDelete = async (row: Material) => {
  try {
    await ElMessageBox.confirm(`确定删除「${row.title}」吗？文件与记录将同步删除。`, '删除确认', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await deleteMaterial(row.id)
    ElMessage.success('删除成功')
    await loadData()
  } catch {
    // 取消或报错
  }
}

onMounted(() => loadData())
</script>

<style scoped>
.gallery-wrap {
  margin-top: 18px;
  min-height: 220px;
}

.gallery-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 16px;
}

.media-card {
  border: 1px solid var(--pis-border);
  border-radius: 12px;
  overflow: hidden;
  background: var(--pis-surface);
  transition: transform 0.16s ease, box-shadow 0.16s ease, border-color 0.16s ease;
}

.media-card:hover {
  transform: translateY(-2px);
  border-color: var(--pis-border-strong);
  box-shadow: var(--pis-shadow-md);
}

.media-thumb {
  position: relative;
  aspect-ratio: 16 / 9;
  background: #0f172a;
  overflow: hidden;
  cursor: pointer;
}

.media-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.thumb-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  font-size: 12px;
}

.thumb-placeholder--video {
  color: #34d399;
  background: linear-gradient(135deg, #0f172a, #064e3b);
}

.thumb-placeholder--text {
  color: #fbbf24;
  background: linear-gradient(135deg, #1e293b, #451a03);
}

.thumb-type {
  position: absolute;
  top: 8px;
  left: 8px;
}

.thumb-duration {
  position: absolute;
  bottom: 8px;
  right: 8px;
  padding: 2px 7px;
  border-radius: 6px;
  background: rgba(15, 23, 42, 0.8);
  color: #f8fafc;
  font-size: 11px;
}

.media-body {
  padding: 12px 14px;
}

.media-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--pis-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.media-meta {
  margin-top: 4px;
  font-size: 11.5px;
  color: var(--pis-text-muted);
}

.media-actions {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--pis-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.edit-tip {
  display: block;
  margin-top: 4px;
  color: var(--pis-text-muted);
  font-size: 12px;
}
</style>
