<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">提成结算</h1>
        <p class="page-desc">按月生成员工提成结算单，审批后发放</p>
      </div>
      <div class="toolbar" style="margin: 0">
        <el-date-picker v-model="genMonth" type="month" value-format="YYYY-MM" placeholder="选择结算月份" style="width: 150px" />
        <el-button type="primary" :loading="generating" @click="generate">生成结算单</el-button>
      </div>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-date-picker v-model="query.settleMonth" type="month" value-format="YYYY-MM" placeholder="结算月份" clearable style="width: 140px" @change="search" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px" @change="search">
          <el-option label="待审批" value="PENDING" />
          <el-option label="已审批" value="APPROVED" />
          <el-option label="已发放" value="PAID" />
        </el-select>
        <el-select v-model="query.employeeId" placeholder="全部员工" clearable filterable style="width: 140px" @change="search">
          <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
      </div>

      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column prop="settleMonth" label="结算月份" width="110" />
        <el-table-column prop="employeeName" label="员工" min-width="120" />
        <el-table-column label="提成合计" min-width="120"><template #default="{ row }"><span class="money">{{ money(row.totalCommission) }}</span></template></el-table-column>
        <el-table-column label="调整合计" min-width="110">
          <template #default="{ row }"><span :class="Number(row.adjustmentTotal) >= 0 ? 'plus' : 'minus'">{{ money(row.adjustmentTotal) }}</span></template>
        </el-table-column>
        <el-table-column label="应发金额" min-width="130"><template #default="{ row }"><span class="money payable">{{ money(row.payableAmount) }}</span></template></el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PAID' ? 'success' : row.status === 'APPROVED' ? 'primary' : 'warning'" effect="light" round>{{ SETTLE_STATUS[row.status]?.label || row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="审批 / 发放时间" min-width="150">
          <template #default="{ row }">
            <div class="muted small">审批 {{ fmtDateTime(row.approvedAt) }}</div>
            <div class="muted small">发放 {{ fmtDateTime(row.paidAt) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">明细</el-button>
            <el-button v-if="row.status === 'PENDING' && auth.hasPerm('commission:approve')" link type="success" @click="approve(row)">审批通过</el-button>
            <el-button v-if="row.status === 'APPROVED' && auth.hasPerm('commission:settle')" link type="success" @click="pay(row)">标记发放</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>

    <el-drawer v-model="detailVisible" :title="`结算单明细 · ${detail?.employeeName || ''} ${detail?.settlement?.settleMonth || ''}`" size="640px">
      <div v-if="detail" v-loading="detailLoading">
        <div class="amount-grid">
          <div><span class="muted small">提成合计</span><b>{{ money(detail.settlement.totalCommission) }}</b></div>
          <div><span class="muted small">调整合计</span><b>{{ money(detail.settlement.adjustmentTotal) }}</b></div>
          <div><span class="muted small">应发金额</span><b class="money">{{ money(detail.settlement.payableAmount) }}</b></div>
          <div><span class="muted small">状态</span><b>{{ SETTLE_STATUS[detail.settlement.status]?.label || detail.settlement.status }}</b></div>
        </div>
        <div class="panel-title">结算明细项</div>
        <el-table :data="detail.items || []" size="small" stripe>
          <el-table-column label="类型" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="row.itemType === 'ADJUST' ? 'warning' : 'primary'" effect="light">{{ ITEM_TYPE[row.itemType] || row.itemType }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="关联记录" min-width="180">
            <template #default="{ row }">#{{ row.refId ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="金额" width="120">
            <template #default="{ row }"><span :class="Number(row.amount) >= 0 ? 'plus' : 'minus'">{{ money(row.amount) }}</span></template>
          </el-table-column>
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { fmtDateTime, money, todayStr } from '@/utils/format'

const SETTLE_STATUS: Record<string, { label: string; type: string }> = {
  PENDING: { label: '待审批', type: 'warning' },
  APPROVED: { label: '已审批', type: 'primary' },
  PAID: { label: '已发放', type: 'success' },
}
const ITEM_TYPE: Record<string, string> = { COMMISSION: '提成', ADJUST: '调整' }

const auth = useAuthStore()
const loading = ref(false)
const generating = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const employees = ref<any[]>([])
const genMonth = ref(todayStr().slice(0, 7))
const query = reactive<any>({ settleMonth: '', status: '', employeeId: null, page: 1, size: 10 })

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)

async function load() {
  loading.value = true
  try {
    const params: any = { ...query }
    if (!params.settleMonth) delete params.settleMonth
    const res = await http.get('/finance/settlements', params)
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
async function generate() {
  if (!genMonth.value) return ElMessage.warning('请选择结算月份')
  generating.value = true
  try {
    const res = await http.post(`/finance/settlements/generate?settleMonth=${genMonth.value}`)
    ElMessage.success(`已生成 ${(res || []).length} 张结算单`)
    load()
  } finally {
    generating.value = false
  }
}
async function approve(row: any) {
  try {
    await ElMessageBox.confirm(`确认审批通过「${row.employeeName}」${row.settleMonth} 提成结算单，应发 ${money(row.payableAmount)}？`, '审批通过', { type: 'warning' })
    await http.post(`/finance/settlements/${row.id}/approve`)
    ElMessage.success('审批通过')
    load()
  } catch {
    // ignore
  }
}
async function pay(row: any) {
  try {
    await ElMessageBox.confirm(`确认已向「${row.employeeName}」发放 ${money(row.payableAmount)}？`, '标记发放', { type: 'warning' })
    await http.post(`/finance/settlements/${row.id}/pay`)
    ElMessage.success('已标记发放')
    load()
  } catch {
    // ignore
  }
}
async function openDetail(row: any) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    detail.value = await http.get(`/finance/settlements/${row.id}`)
  } finally {
    detailLoading.value = false
  }
}

onMounted(async () => {
  load()
  try {
    const emp = await http.get('/employees/options').catch(() => [])
    employees.value = Array.isArray(emp) ? emp : emp?.records || []
  } catch {
    employees.value = []
  }
})
</script>

<style scoped lang="scss">
.small {
  font-size: 12px;
}
.plus {
  color: var(--gd-mint);
  font-weight: 600;
}
.minus {
  color: var(--gd-rose);
  font-weight: 600;
}
.payable {
  color: var(--gd-primary-dark);
  font-size: 15px;
}
.amount-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 14px;
  div {
    background: #f8f9fd;
    border-radius: 10px;
    padding: 10px;
    display: flex;
    flex-direction: column;
    gap: 4px;
  }
}
</style>
