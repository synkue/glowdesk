<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">门店管理</h1>
        <p class="page-desc">维护门店基础信息与营业状态</p>
      </div>
      <el-button v-if="auth.hasPerm('store:edit')" type="primary" :icon="Plus" @click="openEdit()">新增门店</el-button>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="门店名称 / 编码" clearable style="width: 220px" @keyup.enter="load" @clear="load" />
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
      </div>
      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="门店" min-width="200">
          <template #default="{ row }">
            <div class="store-cell">
              <div class="store-logo">{{ (row.name || '?').slice(0, 1) }}</div>
              <div>
                <div class="strong">{{ row.name }}</div>
                <div class="muted small">{{ row.storeCode }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="电话 / 地址" min-width="200">
          <template #default="{ row }">
            <div>{{ row.phone || '-' }}</div>
            <div class="muted small">{{ row.address || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="负责人" width="100"><template #default="{ row }">{{ managerName(row.managerId) }}</template></el-table-column>
        <el-table-column label="营业时间" width="130">
          <template #default="{ row }">
            <span v-if="row.openTime">{{ String(row.openTime).slice(0, 5) }} - {{ String(row.closeTime || '').slice(0, 5) }}</span>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="营业状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.businessStatus === 'REST' || row.businessStatus === 'CLOSED' ? 'info' : 'success'" effect="light" round>{{ BUSINESS_STATUS[row.businessStatus] || '营业中' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="isOn(row.status) ? 'success' : 'info'" effect="light" round>{{ isOn(row.status) ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <template v-if="auth.hasPerm('store:edit')">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
            <span v-else class="muted small">-</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="visible" :title="form.id ? '编辑门店' : '新增门店'" width="620px" destroy-on-close>
      <el-form :model="form" label-width="90px">
        <div class="grid-2">
          <el-form-item label="门店名称" required><el-input v-model="form.name" /></el-form-item>
          <el-form-item label="门店编码"><el-input v-model="form.storeCode" placeholder="不填自动生成" /></el-form-item>
          <el-form-item label="联系电话"><el-input v-model="form.phone" /></el-form-item>
          <el-form-item label="负责人">
            <el-select v-model="form.managerId" clearable filterable style="width: 100%">
              <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="营业状态">
            <el-select v-model="form.businessStatus" style="width: 100%">
              <el-option label="营业中" value="OPEN" />
              <el-option label="暂停营业" value="REST" />
              <el-option label="已关店" value="CLOSED" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
          </el-form-item>
          <el-form-item label="营业时间"><el-time-picker v-model="form.openTime" value-format="HH:mm:ss" format="HH:mm" style="width: 100%" /></el-form-item>
          <el-form-item label="结束时间"><el-time-picker v-model="form.closeTime" value-format="HH:mm:ss" format="HH:mm" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="门店地址"><el-input v-model="form.address" /></el-form-item>
        <el-form-item label="门店简介"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const BUSINESS_STATUS: Record<string, string> = { OPEN: '营业中', REST: '暂停营业', CLOSED: '已关店' }

const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const rows = ref<any[]>([])
const employees = ref<any[]>([])
const visible = ref(false)
const form = reactive<any>({})

function isOn(v: any) {
  return v === 1 || v === '1' || v === true
}
function managerName(id: number) {
  return employees.value.find((e) => e.id === id)?.name || '-'
}

async function load() {
  loading.value = true
  try {
    rows.value = (await http.get('/stores', { keyword: keyword.value || undefined })) || []
  } finally {
    loading.value = false
  }
}
function openEdit(row?: any) {
  Object.assign(form, {
    id: row?.id || null,
    storeCode: row?.storeCode || '',
    name: row?.name || '',
    phone: row?.phone || '',
    address: row?.address || '',
    managerId: row?.managerId || null,
    businessStatus: row?.businessStatus || 'OPEN',
    openTime: row?.openTime || '09:00:00',
    closeTime: row?.closeTime || '21:00:00',
    description: row?.description || '',
    imageUrl: row?.imageUrl || '',
    enabled: row ? isOn(row.status) : true,
  })
  visible.value = true
}
async function save() {
  if (!form.name) return ElMessage.warning('请输入门店名称')
  saving.value = true
  try {
    const body = { ...form, status: form.enabled ? 1 : 0 }
    if (form.id) await http.put(`/stores/${form.id}`, body)
    else await http.post('/stores', body)
    ElMessage.success('保存成功')
    visible.value = false
    load()
    auth.fetchMe().catch(() => {})
  } finally {
    saving.value = false
  }
}
async function remove(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除门店「${row.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/stores/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // ignore
  }
}

onMounted(async () => {
  load()
  try {
    employees.value = (await http.get('/employees/options').catch(() => [])) || []
  } catch {
    employees.value = []
  }
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.store-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.store-logo {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #6d5efc, #f26b9a);
  color: #fff;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
</style>
