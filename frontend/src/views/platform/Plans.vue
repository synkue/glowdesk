<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">套餐管理</h1>
        <p class="page-desc">配置 SaaS 订阅套餐的价格、门店/员工配额与功能特性</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openEdit()">新增套餐</el-button>
    </div>

    <div class="page-card">
      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="套餐" min-width="170">
          <template #default="{ row }">
            <div class="strong">{{ row.planName }}</div>
            <div class="muted small">{{ row.planCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="月付 / 年付" min-width="150">
          <template #default="{ row }">
            <div class="money">{{ money(row.priceMonthly) }}<span class="muted small"> / 月</span></div>
            <div class="money">{{ money(row.priceYearly) }}<span class="muted small"> / 年</span></div>
          </template>
        </el-table-column>
        <el-table-column label="配额" min-width="130">
          <template #default="{ row }">
            <div>门店 {{ row.maxStores ?? '不限' }}</div>
            <div>员工 {{ row.maxEmployees ?? '不限' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="试用天数" width="90" prop="trialDays" />
        <el-table-column label="功能特性" min-width="220">
          <template #default="{ row }">
            <el-tag v-for="f in parseFeatures(row.features)" :key="f" size="small" effect="plain" class="feat-tag">{{ featureLabel(f) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 || row.status === '1' || row.status === true ? 'success' : 'info'" effect="light" round>{{ isOn(row.status) ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sortOrder" label="排序" width="70" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="visible" :title="form.id ? '编辑套餐' : '新增套餐'" width="640px" destroy-on-close>
      <el-form :model="form" label-width="96px">
        <div class="grid-2">
          <el-form-item label="套餐编码" required><el-input v-model="form.planCode" :disabled="!!form.id" placeholder="如 PRO" /></el-form-item>
          <el-form-item label="套餐名称" required><el-input v-model="form.planName" placeholder="如 专业版" /></el-form-item>
          <el-form-item label="月付价格" required><el-input-number v-model="form.priceMonthly" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          <el-form-item label="年付价格" required><el-input-number v-model="form.priceYearly" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          <el-form-item label="最大门店数"><el-input-number v-model="form.maxStores" :min="1" style="width: 100%" /></el-form-item>
          <el-form-item label="最大员工数"><el-input-number v-model="form.maxEmployees" :min="1" style="width: 100%" /></el-form-item>
          <el-form-item label="试用天数"><el-input-number v-model="form.trialDays" :min="0" style="width: 100%" /></el-form-item>
          <el-form-item label="排序"><el-input-number v-model="form.sortOrder" :min="0" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="功能特性">
          <el-select v-model="form.features" multiple filterable allow-create default-first-option placeholder="选择或输入功能标识" style="width: 100%">
            <el-option v-for="(label, key) in FEATURE_LABELS" :key="key" :label="`${label}（${key}）`" :value="key" />
          </el-select>
        </el-form-item>
        <el-form-item label="套餐描述"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
        </el-form-item>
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
import { Plus } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { money } from '@/utils/format'

const FEATURE_LABELS: Record<string, string> = {
  crm: '客户管理',
  appointment: '预约管理',
  member: '会员储值',
  marketing: '营销活动',
  inventory: '库存管理',
  ai: 'AI 智能分析',
  multi_store: '多门店',
  report: '经营报表',
  commission: '提成结算',
}

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const visible = ref(false)
const form = reactive<any>({})

function isOn(v: any) {
  return v === 1 || v === '1' || v === true || v === 'ACTIVE' || v === 'ENABLED'
}
function parseFeatures(v: any): string[] {
  if (!v) return []
  if (Array.isArray(v)) return v
  try {
    const arr = JSON.parse(v)
    return Array.isArray(arr) ? arr : []
  } catch {
    return String(v).split(',').filter(Boolean)
  }
}
function featureLabel(f: string) {
  return FEATURE_LABELS[f] || f
}

async function load() {
  loading.value = true
  try {
    rows.value = await http.get('/platform/plans')
  } finally {
    loading.value = false
  }
}

function openEdit(row?: any) {
  Object.assign(form, {
    id: row?.id || null,
    planCode: row?.planCode || '',
    planName: row?.planName || '',
    description: row?.description || '',
    priceMonthly: Number(row?.priceMonthly ?? 0),
    priceYearly: Number(row?.priceYearly ?? 0),
    maxStores: Number(row?.maxStores ?? 1),
    maxEmployees: Number(row?.maxEmployees ?? 10),
    features: parseFeatures(row?.features),
    trialDays: Number(row?.trialDays ?? 0),
    sortOrder: Number(row?.sortOrder ?? 0),
    enabled: row ? isOn(row.status) : true,
  })
  visible.value = true
}
async function save() {
  if (!form.planCode || !form.planName) return ElMessage.warning('请填写套餐编码与名称')
  saving.value = true
  try {
    const body = { ...form, status: form.enabled ? 1 : 0 }
    if (form.id) await http.put(`/platform/plans/${form.id}`, body)
    else await http.post('/platform/plans', body)
    ElMessage.success('保存成功')
    visible.value = false
    load()
  } finally {
    saving.value = false
  }
}
async function remove(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除套餐「${row.planName}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/platform/plans/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // cancelled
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
.feat-tag {
  margin: 0 4px 4px 0;
}
</style>
