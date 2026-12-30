<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">预约管理</h1>
        <p class="page-desc">预约日历与状态流转，自动校验员工时间冲突</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openEdit()">新建预约</el-button>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-radio-group v-model="viewMode" @change="onModeChange">
          <el-radio-button value="calendar">日视图</el-radio-button>
          <el-radio-button value="list">列表</el-radio-button>
        </el-radio-group>
        <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 150px" @change="load" />
        <el-select v-model="employeeId" placeholder="全部员工" clearable filterable style="width: 150px" @change="load">
          <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
        </el-select>
        <template v-if="viewMode === 'list'">
          <el-select v-model="status" placeholder="状态" clearable style="width: 120px" @change="searchList">
            <el-option v-for="(v, k) in APPOINTMENT_STATUS" :key="k" :label="v.label" :value="k" />
          </el-select>
          <el-input v-model="keyword" placeholder="客户 / 手机号 / 项目" clearable style="width: 190px; flex: 1" @keyup.enter="searchList" />
          <el-button type="primary" :icon="Search" @click="searchList">查询</el-button>
        </template>
        <div class="grow"></div>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>

      <!-- 日视图 -->
      <div v-if="viewMode === 'calendar'" v-loading="loading" class="cal-wrap">
        <div class="cal-summary">
          <span>{{ date }} 共 <b>{{ calendar.total || 0 }}</b> 个预约</span>
          <div class="cal-legend">
            <span v-for="(v, k) in APPOINTMENT_STATUS" :key="k" class="legend-item"><i :class="'dot-' + k"></i>{{ v.label }}</span>
          </div>
        </div>
        <div v-if="(calendar.employees || []).length" class="cal-grid">
          <div v-for="emp in calendar.employees" :key="emp.id" class="cal-col">
            <div class="cal-col-head">
              <div class="emp-avatar">{{ (emp.name || '?').slice(0, 1) }}</div>
              <div>
                <div class="strong">{{ emp.name }}</div>
                <div class="muted small">{{ emp.position || '员工' }} · {{ (emp.appointments || []).length }} 个预约</div>
              </div>
            </div>
            <div class="cal-col-body">
              <div v-for="a in emp.appointments || []" :key="a.id" class="appt-card" :style="{ borderLeftColor: statusColor(a.status) }" @click="openDetail(a)">
                <div class="appt-time">{{ a.startTime }}<span v-if="a.endTime"> - {{ a.endTime }}</span></div>
                <div class="appt-title">{{ a.serviceName || '服务项目' }}</div>
                <div class="appt-cust">{{ a.customerName }} · {{ a.customerPhone || '' }}</div>
                <el-tag size="small" :type="(APPOINTMENT_STATUS[a.status]?.type as any) || 'info'" effect="light" round>{{ APPOINTMENT_STATUS[a.status]?.label || a.status }}</el-tag>
              </div>
              <div v-if="!(emp.appointments || []).length" class="cal-empty">暂无预约</div>
            </div>
          </div>
        </div>
        <el-empty v-else description="当天暂无可排班员工或门店未选择" :image-size="80" />
      </div>

      <!-- 列表视图 -->
      <template v-else>
        <el-table :data="rows" stripe v-loading="loading">
          <el-table-column label="预约时间" min-width="140">
            <template #default="{ row }">
              <div class="strong">{{ row.appointDate }}</div>
              <div class="muted small">{{ row.startTime }}<span v-if="row.endTime"> - {{ row.endTime }}</span></div>
            </template>
          </el-table-column>
          <el-table-column label="客户" min-width="130">
            <template #default="{ row }">
              <div>{{ row.customerName || '-' }}</div>
              <div class="muted small">{{ row.customerPhone || '' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="serviceName" label="服务项目" min-width="130" />
          <el-table-column prop="employeeName" label="预约员工" width="100" />
          <el-table-column prop="storeName" label="门店" min-width="110" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="(APPOINTMENT_STATUS[row.status]?.type as any) || 'info'" effect="light" round>{{ APPOINTMENT_STATUS[row.status]?.label || row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="230" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 'PENDING'" link type="primary" @click="changeStatus(row, 'CONFIRMED')">确认</el-button>
              <el-button v-if="row.status === 'CONFIRMED'" link type="primary" @click="changeStatus(row, 'ARRIVED')">到店</el-button>
              <el-button v-if="row.status === 'ARRIVED'" link type="primary" @click="changeStatus(row, 'IN_SERVICE')">开始服务</el-button>
              <el-button v-if="row.status === 'IN_SERVICE'" link type="success" @click="changeStatus(row, 'COMPLETED')">完成</el-button>
              <el-button v-if="['PENDING', 'CONFIRMED'].includes(row.status)" link type="primary" @click="openEdit(row)">改约</el-button>
              <el-button v-if="row.status === 'ARRIVED' || row.status === 'IN_SERVICE'" link type="success" @click="router.push({ path: '/cashier', query: { customerId: row.customerId, appointmentId: row.id } })">开单</el-button>
              <el-button v-if="!['COMPLETED', 'CANCELLED', 'NO_SHOW'].includes(row.status)" link type="danger" @click="openStatus(row)">改状态</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="page" v-model:page-size="size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadList" />
        </div>
      </template>
    </div>

    <!-- 新建/编辑 -->
    <el-dialog v-model="editVisible" :title="form.id ? '修改预约' : '新建预约'" width="600px" destroy-on-close>
      <el-form :model="form" label-width="90px">
        <el-form-item label="客户" required>
          <el-select v-model="form.customerId" filterable remote :remote-method="searchCustomers" :loading="custLoading" placeholder="输入姓名或手机号搜索" style="width: 100%" @change="onCustomerChange">
            <el-option v-for="c in customers" :key="c.id" :label="`${c.name}（${c.phone}）`" :value="c.id" />
          </el-select>
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="服务项目" required>
            <el-select v-model="form.serviceId" filterable style="width: 100%">
              <el-option v-for="s in services" :key="s.id" :label="`${s.name}（${s.durationMinutes}分钟 ¥${s.standardPrice}）`" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="预约员工" required>
            <el-select v-model="form.employeeId" filterable style="width: 100%">
              <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="预约日期" required><el-date-picker v-model="form.appointDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
          <el-form-item label="开始时间" required><el-time-select v-model="form.startTime" start="08:00" step="00:15" end="22:00" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="来源">
          <el-radio-group v-model="form.source">
            <el-radio-button value="STORE">门店</el-radio-button>
            <el-radio-button value="PHONE">电话</el-radio-button>
            <el-radio-button value="ONLINE">线上</el-radio-button>
            <el-radio-button value="WECHAT">微信</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 状态变更 -->
    <el-dialog v-model="statusVisible" title="变更预约状态" width="440px" destroy-on-close>
      <el-form label-width="80px">
        <el-form-item label="预约">
          <div>{{ statusTarget?.appointDate }} {{ statusTarget?.startTime }} · {{ statusTarget?.customerName }} · {{ statusTarget?.serviceName }}</div>
        </el-form-item>
        <el-form-item label="目标状态">
          <el-select v-model="statusForm.status" style="width: 100%">
            <el-option v-for="(v, k) in APPOINTMENT_STATUS" :key="k" :label="v.label" :value="k" :disabled="k === statusTarget?.status" />
          </el-select>
        </el-form-item>
        <el-form-item label="原因"><el-input v-model="statusForm.reason" placeholder="取消/未到店原因" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="statusVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitStatus">确认</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-drawer v-model="detailVisible" title="预约详情" size="440px">
      <div v-if="detail" v-loading="detailLoading" class="detail-box">
        <div class="detail-row"><span class="muted">状态</span><el-tag :type="(APPOINTMENT_STATUS[detail.status]?.type as any) || 'info'" effect="light" round>{{ APPOINTMENT_STATUS[detail.status]?.label || detail.status }}</el-tag></div>
        <div class="detail-row"><span class="muted">客户</span><span>{{ detail.customerName }}（{{ detail.customerPhone }}）</span></div>
        <div class="detail-row"><span class="muted">服务项目</span><span>{{ detail.serviceName }}</span></div>
        <div class="detail-row"><span class="muted">预约员工</span><span>{{ detail.employeeName }}</span></div>
        <div class="detail-row"><span class="muted">预约时间</span><span>{{ detail.appointDate }} {{ detail.startTime }}<span v-if="detail.endTime"> - {{ detail.endTime }}</span></span></div>
        <div class="detail-row"><span class="muted">门店</span><span>{{ detail.storeName || '-' }}</span></div>
        <div class="detail-row"><span class="muted">来源</span><span>{{ detail.source || '-' }}</span></div>
        <div class="detail-row"><span class="muted">备注</span><span>{{ detail.remark || '-' }}</span></div>
        <div class="detail-actions">
          <el-button v-if="detail.status === 'PENDING'" type="primary" @click="changeStatus(detail, 'CONFIRMED')">确认预约</el-button>
          <el-button v-if="detail.status === 'CONFIRMED'" type="primary" @click="changeStatus(detail, 'ARRIVED')">标记到店</el-button>
          <el-button v-if="detail.status === 'ARRIVED'" type="primary" @click="changeStatus(detail, 'IN_SERVICE')">开始服务</el-button>
          <el-button v-if="detail.status === 'IN_SERVICE'" type="success" @click="changeStatus(detail, 'COMPLETED')">完成服务</el-button>
          <el-button v-if="['ARRIVED', 'IN_SERVICE', 'COMPLETED'].includes(detail.status)" type="success" plain @click="router.push({ path: '/cashier', query: { customerId: detail.customerId, appointmentId: detail.id } })">去开单</el-button>
          <el-button v-if="!['COMPLETED', 'CANCELLED', 'NO_SHOW'].includes(detail.status)" @click="openStatus(detail)">变更状态</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { APPOINTMENT_STATUS, fmtDateTime, todayStr } from '@/utils/format'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const viewMode = ref<'calendar' | 'list'>('calendar')
const date = ref(todayStr())
const employeeId = ref<number | null>(null)
const status = ref('')
const keyword = ref('')
const page = ref(1)
const size = ref(10)
const total = ref(0)
const loading = ref(false)
const saving = ref(false)

const calendar = ref<any>({ date: date.value, employees: [], total: 0 })
const rows = ref<any[]>([])
const employees = ref<any[]>([])
const services = ref<any[]>([])
const customers = ref<any[]>([])
const custLoading = ref(false)

const editVisible = ref(false)
const form = reactive<any>({})
const statusVisible = ref(false)
const statusTarget = ref<any>(null)
const statusForm = reactive<any>({ status: '', reason: '' })
const detailVisible = ref(false)
const detail = ref<any>(null)
const detailLoading = ref(false)

function statusColor(s: string) {
  const map: Record<string, string> = { PENDING: '#f6a723', CONFIRMED: '#6d5efc', ARRIVED: '#2dbfa0', IN_SERVICE: '#2dbfa0', COMPLETED: '#8b91a8', CANCELLED: '#f56c6c', NO_SHOW: '#f56c6c' }
  return map[s] || '#6d5efc'
}

async function load() {
  if (viewMode.value === 'calendar') {
    loading.value = true
    try {
      calendar.value = await http.get('/appointments/calendar', { date: date.value, employeeId: employeeId.value || undefined })
    } finally {
      loading.value = false
    }
  } else {
    loadList()
  }
}
async function loadList() {
  loading.value = true
  try {
    const res = await http.get('/appointments', {
      dateFrom: date.value,
      dateTo: date.value,
      status: status.value || undefined,
      keyword: keyword.value || undefined,
      employeeId: employeeId.value || undefined,
      page: page.value,
      size: size.value,
    })
    rows.value = res?.records || []
    total.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchList() {
  page.value = 1
  loadList()
}
function onModeChange() {
  load()
}

async function searchCustomers(kw: string) {
  custLoading.value = true
  try {
    const res = await http.get('/crm/customers/options', { keyword: kw || undefined, page: 1, size: 20 })
    customers.value = res?.records || []
  } finally {
    custLoading.value = false
  }
}
function onCustomerChange(id: number) {
  const c = customers.value.find((x) => x.id === id)
  if (c) form.customerName = c.name
}

function openEdit(row?: any) {
  Object.assign(form, {
    id: row?.id || null,
    customerId: row?.customerId || null,
    customerName: row?.customerName || '',
    serviceId: row?.serviceId || null,
    employeeId: row?.employeeId || employeeId.value || null,
    storeId: row?.storeId || auth.currentStoreId || null,
    appointDate: row?.appointDate || date.value,
    startTime: row?.startTime || '10:00',
    source: row?.source || 'STORE',
    remark: row?.remark || '',
  })
  if (row?.customerId && !customers.value.some((c) => c.id === row.customerId)) {
    customers.value = [{ id: row.customerId, name: row.customerName || '客户', phone: row.customerPhone || '' }, ...customers.value]
  }
  editVisible.value = true
}
async function save() {
  if (!form.customerId) return ElMessage.warning('请选择客户')
  if (!form.serviceId) return ElMessage.warning('请选择服务项目')
  if (!form.employeeId) return ElMessage.warning('请选择预约员工')
  if (!form.appointDate || !form.startTime) return ElMessage.warning('请选择预约日期与时间')
  saving.value = true
  try {
    if (form.id) await http.put(`/appointments/${form.id}`, form)
    else await http.post('/appointments', form)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } catch {
    // 409 冲突等错误由拦截器提示，保持弹窗
  } finally {
    saving.value = false
  }
}

async function changeStatus(row: any, next: string) {
  let reason = ''
  if (next === 'CANCELLED' || next === 'NO_SHOW') {
    try {
      const r = await ElMessageBox.prompt(next === 'CANCELLED' ? '确定取消该预约？' : '确定标记客户未到店？', '确认操作', { inputPlaceholder: '原因（可选）', confirmButtonText: '确定', cancelButtonText: '取消' })
      reason = r.value || ''
    } catch {
      return
    }
  }
  try {
    await http.post(`/appointments/${row.id}/status`, { status: next, reason })
    ElMessage.success('状态已更新')
    detailVisible.value = false
    load()
  } catch {
    // ignore
  }
}

function openStatus(row: any) {
  statusTarget.value = row
  statusForm.status = ''
  statusForm.reason = ''
  statusVisible.value = true
}
async function submitStatus() {
  if (!statusForm.status) return ElMessage.warning('请选择目标状态')
  saving.value = true
  try {
    await http.post(`/appointments/${statusTarget.value.id}/status`, statusForm)
    ElMessage.success('状态已更新')
    statusVisible.value = false
    detailVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function openDetail(a: any) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = { ...a }
  try {
    detail.value = await http.get(`/appointments/${a.id}`)
  } finally {
    detailLoading.value = false
  }
}

onMounted(async () => {
  if (route.query.date) date.value = String(route.query.date)
  load()
  try {
    const [emp, svc] = await Promise.all([
      http.get('/employees/options', { storeId: auth.currentStoreId || undefined }).catch(() => []),
      http.get('/services/options').catch(() => []),
    ])
    employees.value = Array.isArray(emp) ? emp : emp?.records || []
    services.value = Array.isArray(svc) ? svc : svc?.records || []
  } catch {
    // ignore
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
.cal-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 12px;
  font-size: 13px;
  color: var(--gd-ink-2);
}
.cal-legend {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}
.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--gd-ink-3);
  i {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    display: inline-block;
  }
}
.cal-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 12px;
  align-items: start;
}
.cal-col {
  border: 1px solid var(--gd-border);
  border-radius: 12px;
  overflow: hidden;
  background: #fbfbfe;
}
.cal-col-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  background: #fff;
  border-bottom: 1px solid var(--gd-border);
}
.emp-avatar {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: var(--gd-primary-soft);
  color: var(--gd-primary-dark);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  flex-shrink: 0;
}
.cal-col-body {
  padding: 10px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-height: 120px;
}
.cal-empty {
  color: var(--gd-ink-3);
  font-size: 12px;
  text-align: center;
  padding: 24px 0;
}
.appt-card {
  background: #fff;
  border-radius: 10px;
  padding: 8px 10px 8px 12px;
  border-left: 3px solid var(--gd-primary);
  box-shadow: 0 2px 8px rgba(31, 35, 51, 0.05);
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 3px;
  transition: all 0.15s;
  &:hover {
    transform: translateY(-1px);
    box-shadow: 0 6px 14px rgba(31, 35, 51, 0.08);
  }
}
.appt-time {
  font-size: 12px;
  font-weight: 700;
  color: var(--gd-primary-dark);
}
.appt-title {
  font-size: 13px;
  font-weight: 600;
}
.appt-cust {
  font-size: 12px;
  color: var(--gd-ink-3);
  margin-bottom: 2px;
}
.detail-box {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.detail-row {
  display: grid;
  grid-template-columns: 90px 1fr;
  gap: 8px;
  font-size: 13px;
}
.detail-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 8px;
}
</style>
