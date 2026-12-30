<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">文件管理</h1>
        <p class="page-desc">图片、附件等上传文件统一管理</p>
      </div>
      <el-upload v-if="auth.hasPerm('system:file:upload')" :show-file-list="false" :http-request="doUpload" :disabled="uploading">
        <el-button type="primary" :icon="Upload" :loading="uploading">上传文件</el-button>
      </el-upload>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="文件名" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-model="query.bizType" placeholder="业务类型" clearable style="width: 140px" @change="search">
          <el-option label="通用" value="COMMON" />
          <el-option label="门店图片" value="STORE" />
          <el-option label="服务图片" value="SERVICE" />
          <el-option label="商品图片" value="PRODUCT" />
          <el-option label="员工头像" value="EMPLOYEE" />
          <el-option label="客户头像" value="CUSTOMER" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="文件" min-width="240">
          <template #default="{ row }">
            <div class="file-cell">
              <el-image v-if="isImage(row)" :src="row.fileUrl" fit="cover" class="thumb" :preview-src-list="[row.fileUrl]" preview-teleported />
              <div v-else class="thumb file-icon">{{ extName(row.originalName) }}</div>
              <div style="min-width: 0">
                <div class="strong ellipsis">{{ row.originalName || row.fileName }}</div>
                <div class="muted small">{{ row.contentType || '-' }} · {{ fmtSize(row.fileSize) }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="bizType" label="业务类型" width="110" />
        <el-table-column label="访问地址" min-width="200">
          <template #default="{ row }">
            <el-button link type="primary" @click="copy(row.fileUrl)">复制链接</el-button>
            <a :href="row.fileUrl" target="_blank" class="muted small" style="margin-left: 8px">预览</a>
          </template>
        </el-table-column>
        <el-table-column label="上传时间" min-width="150"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
        <el-table-column v-if="auth.hasPerm('system:file:upload')" label="操作" width="90" fixed="right">
          <template #default="{ row }"><el-button link type="danger" @click="remove(row)">删除</el-button></template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Upload } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { fmtDateTime } from '@/utils/format'

const auth = useAuthStore()
const loading = ref(false)
const uploading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ keyword: '', bizType: '', page: 1, size: 10 })

function isImage(row: any) {
  const ct = String(row.contentType || '')
  const name = String(row.originalName || row.fileName || '').toLowerCase()
  return ct.startsWith('image/') || /\.(png|jpe?g|gif|webp|bmp|svg)$/.test(name)
}
function extName(name: string) {
  const idx = String(name || '').lastIndexOf('.')
  return idx >= 0 ? String(name).slice(idx + 1).toUpperCase().slice(0, 4) : 'FILE'
}
function fmtSize(size: any) {
  const n = Number(size || 0)
  if (n < 1024) return `${n} B`
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`
  return `${(n / 1024 / 1024).toFixed(2)} MB`
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/system/files', query)
    rows.value = res?.records || []
    total.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function search() {
  query.page = 1
  load()
}
function reset() {
  query.keyword = ''
  query.bizType = ''
  search()
}

async function doUpload(options: any) {
  uploading.value = true
  try {
    const res = await http.upload(`/system/files/upload${query.bizType ? '?bizType=' + query.bizType : ''}`, options.file)
    ElMessage.success('上传成功')
    if (options.onSuccess) options.onSuccess(res)
    load()
  } catch (e) {
    if (options.onError) options.onError(e)
  } finally {
    uploading.value = false
  }
}
async function copy(url: string) {
  try {
    const full = url?.startsWith('http') ? url : location.origin + url
    await navigator.clipboard.writeText(full)
    ElMessage.success('链接已复制')
  } catch {
    ElMessage.warning('复制失败，请手动复制')
  }
}
async function remove(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除文件「${row.originalName || row.fileName}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/system/files/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // ignore
  }
}

onMounted(load)
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.file-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.thumb {
  width: 44px;
  height: 44px;
  border-radius: 10px;
  flex-shrink: 0;
  background: #f1f2f8;
}
.file-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  font-weight: 700;
  color: var(--gd-primary-dark);
}
.ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
