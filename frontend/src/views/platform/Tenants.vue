<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">租户管理</h1>
        <p class="page-desc">管理入驻美业门店租户、套餐订阅与启停状态</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新建租户</el-button>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="租户名称 / 编码 / 联系人" clearable style="width: 240px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 130px" @change="search">
          <el-option label="待审核" value="PENDING" />
          <el-option label="正常" value="ACTIVE" />
          <el-option label="已停用" value="DISABLED" />
          <el-option label="已驳回" value="REJECTED" />
        </el-select>
        <el-select v-model="query.planId" placeholder="套餐" clearable style="width: 140px" @change="search">
          <el-option v-for="p in plans" :key="p.id" :label="p.planName" :value="p.id" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="租户" min-width="190">
          <template #default="{ row }">
            <div class="strong">{{ row.name }}</div>
            <div class="muted small">{{ row.tenantCode }} · {{ row.industry || '美业' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="联系人" min-width="120">
          <template #default="{ row }">
            <div>{{ row.contactName || '-' }}</div>
            <div class="muted small">{{ row.contactPhone || '' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="套餐 / 到期" min-width="150">
          <template #default="{ row }">
            <div>{{ row.planName || '-' }}</div>
            <div class="muted small">到期 {{ fmtDate(row.planExpireAt) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="规模" min-width="170">
          <template #default="{ row }">
            <div class="muted small">门店 {{ row.storeCount ?? 0 }}/{{ row.maxStores ?? '-' }} · 员工 {{ row.employeeCount ?? 0 }}/{{ row.maxEmployees ?? '-' }}</div>
            <div class="muted small">客户 {{ row.customerCount ?? 0 }} · 订单 {{ row.orderCount ?? 0 }}</div>
          </template>
        </el-table-column>
        <el-table-column label="平台营收 / 储值" min-width="140">
          <template #default="{ row }">
            <div class="money">{{ money(row.revenue) }}</div>
            <div class="muted small">储值 {{ money(row.rechargeAmount) }} · 余额 {{ money(row.balanceAmount) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="(STATUS[row.status]?.type as any) || 'info'" effect="light" round>{{ STATUS[row.status]?.label || row.status }}</el-tag>
            <div v-if="row.rejectReason" class="muted small">{{ row.rejectReason }}</div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'PENDING'" link type="success" @click="openAudit(row)">审核</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="openRenew(row)">续费</el-button>
            <el-button link type="primary" @click="openSubs(row)">订阅</el-button>
            <el-button v-if="row.status === 'ACTIVE'" link type="danger" @click="toggleStatus(row)">停用</el-button>
            <el-button v-if="row.status === 'DISABLED'" link type="success" @click="toggleStatus(row)">启用</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>

    <!-- 新建/编辑 -->
    <el-dialog v-model="editVisible" :title="editForm.id ? '编辑租户' : '新建租户'" width="660px" destroy-on-close>
      <el-form :model="editForm" label-width="100px">
        <div class="grid-2">
          <el-form-item label="租户名称" required><el-input v-model="editForm.name" /></el-form-item>
          <el-form-item label="租户编码"><el-input v-model="editForm.tenantCode" :disabled="!!editForm.id" placeholder="不填自动生成" /></el-form-item>
          <el-form-item label="所属行业"><el-input v-model="editForm.industry" placeholder="如：美容美发" /></el-form-item>
          <el-form-item label="套餐" required>
            <el-select v-model="editForm.planId" style="width: 100%">
              <el-option v-for="p in plans" :key="p.id" :label="`${p.planName}（¥${p.priceMonthly}/月）`" :value="p.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="联系人"><el-input v-model="editForm.contactName" /></el-form-item>
          <el-form-item label="联系电话"><el-input v-model="editForm.contactPhone" /></el-form-item>
          <el-form-item label="订阅月数"><el-input-number v-model="editForm.months" :min="1" :max="120" style="width: 100%" /></el-form-item>
        </div>
        <template v-if="!editForm.id">
          <el-divider content-position="left">初始管理员账号</el-divider>
          <div class="grid-2">
            <el-form-item label="登录账号" required><el-input v-model="editForm.adminUsername" /></el-form-item>
            <el-form-item label="登录密码" required><el-input v-model="editForm.adminPassword" show-password /></el-form-item>
            <el-form-item label="管理员昵称"><el-input v-model="editForm.adminNickname" /></el-form-item>
          </div>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 审核 -->
    <el-dialog v-model="auditVisible" title="审核租户入驻" width="460px" destroy-on-close>
      <el-form label-width="80px">
        <el-form-item label="租户">{{ auditTarget?.name }}</el-form-item>
        <el-form-item label="审核结果">
          <el-radio-group v-model="auditForm.approved">
            <el-radio :value="true">通过并激活</el-radio>
            <el-radio :value="false">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="说明"><el-input v-model="auditForm.reason" type="textarea" :rows="3" placeholder="驳回原因 / 备注" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAudit">提交</el-button>
      </template>
    </el-dialog>

    <!-- 续费 -->
    <el-dialog v-model="renewVisible" title="租户续费" width="460px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="租户">{{ renewTarget?.name }}</el-form-item>
        <el-form-item label="套餐">
          <el-select v-model="renewForm.planId" style="width: 100%">
            <el-option v-for="p in plans" :key="p.id" :label="`${p.planName}（¥${p.priceMonthly}/月）`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="续费月数"><el-input-number v-model="renewForm.months" :min="1" :max="120" style="width: 100%" /></el-form-item>
        <el-form-item label="实收金额"><el-input-number v-model="renewForm.amount" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="renewForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="renewVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRenew">确认续费</el-button>
      </template>
    </el-dialog>

    <!-- 订阅记录 -->
    <el-dialog v-model="subsVisible" :title="`订阅记录 · ${subsTarget?.name || ''}`" width="720px" destroy-on-close>
      <el-table :data="subs" stripe v-loading="subsLoading">
        <el-table-column prop="planName" label="套餐" min-width="110" />
        <el-table-column label="金额" width="110"><template #default="{ row }">{{ money(row.amount) }}</template></el-table-column>
        <el-table-column prop="months" label="月数" width="70" />
        <el-table-column label="开始" min-width="110"><template #default="{ row }">{{ fmtDate(row.startAt) }}</template></el-table-column>
        <el-table-column label="结束" min-width="110"><template #default="{ row }">{{ fmtDate(row.endAt) }}</template></el-table-column>
        <el-table-column prop="remark" label="备注" min-width="120" />
        <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { fmtDate, fmtDateTime, money } from '@/utils/format'

const STATUS: Record<string, { label: string; type: string }> = {
  PENDING: { label: '待审核', type: 'warning' },
  ACTIVE: { label: '正常', type: 'success' },
  DISABLED: { label: '已停用', type: 'danger' },
  REJECTED: { label: '已驳回', type: 'info' },
  EXPIRED: { label: '已过期', type: 'info' },
}

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const plans = ref<any[]>([])
const query = reactive<any>({ keyword: '', status: '', planId: null, page: 1, size: 10 })

const editVisible = ref(false)
const editForm = reactive<any>({})
const auditVisible = ref(false)
const auditTarget = ref<any>(null)
const auditForm = reactive<any>({ approved: true, reason: '' })
const renewVisible = ref(false)
const renewTarget = ref<any>(null)
const renewForm = reactive<any>({ planId: null, months: 12, amount: 0, remark: '' })
const subsVisible = ref(false)
const subsTarget = ref<any>(null)
const subs = ref<any[]>([])
const subsLoading = ref(false)

async function load() {
  loading.value = true
  try {
    const res = await http.get('/platform/tenants', query)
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
  query.status = ''
  query.planId = null
  search()
}

function openCreate() {
  Object.assign(editForm, { id: null, tenantCode: '', name: '', industry: '', contactName: '', contactPhone: '', planId: plans.value[0]?.id || null, months: 12, adminUsername: '', adminPassword: '', adminNickname: '' })
  editVisible.value = true
}
function openEdit(row: any) {
  Object.assign(editForm, { ...row, months: 12, adminUsername: '', adminPassword: '', adminNickname: '' })
  editVisible.value = true
}
async function saveEdit() {
  if (!editForm.name) return ElMessage.warning('请输入租户名称')
  if (!editForm.planId) return ElMessage.warning('请选择套餐')
  if (!editForm.id && (!editForm.adminUsername || !editForm.adminPassword)) return ElMessage.warning('请填写管理员账号密码')
  saving.value = true
  try {
    if (editForm.id) {
      await http.put(`/platform/tenants/${editForm.id}`, editForm)
    } else {
      await http.post('/platform/tenants', editForm)
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openAudit(row: any) {
  auditTarget.value = row
  auditForm.approved = true
  auditForm.reason = ''
  auditVisible.value = true
}
async function submitAudit() {
  saving.value = true
  try {
    await http.post(`/platform/tenants/${auditTarget.value.id}/approve`, auditForm)
    ElMessage.success('审核完成')
    auditVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openRenew(row: any) {
  renewTarget.value = row
  const plan = plans.value.find((p) => p.id === row.planId)
  Object.assign(renewForm, { planId: row.planId, months: 12, amount: plan ? Number(plan.priceMonthly) * 12 : 0, remark: '' })
  renewVisible.value = true
}
async function submitRenew() {
  saving.value = true
  try {
    await http.post(`/platform/tenants/${renewTarget.value.id}/renew`, renewForm)
    ElMessage.success('续费成功')
    renewVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any) {
  const next = row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  try {
    const { value } = await ElMessageBox.prompt(next === 'DISABLED' ? `确定停用租户「${row.name}」？停用后该租户所有用户将无法登录使用。` : `确定重新启用租户「${row.name}」？`, next === 'DISABLED' ? '停用租户' : '启用租户', { inputPlaceholder: '原因（可选）', confirmButtonText: '确定', cancelButtonText: '取消' })
    await http.post(`/platform/tenants/${row.id}/status`, { status: next, reason: value || '' })
    ElMessage.success('操作成功')
    load()
  } catch {
    // cancelled
  }
}

async function openSubs(row: any) {
  subsTarget.value = row
  subsVisible.value = true
  subsLoading.value = true
  try {
    subs.value = await http.get(`/platform/tenants/${row.id}/subscriptions`)
  } finally {
    subsLoading.value = false
  }
}

onMounted(async () => {
  try {
    plans.value = await http.get('/platform/plans')
  } catch {
    plans.value = []
  }
  load()
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
</style>
