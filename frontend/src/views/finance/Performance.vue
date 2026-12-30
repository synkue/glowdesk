<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">员工业绩与提成</h1>
        <p class="page-desc">员工业绩统计、提成明细、提成规则与手工调整</p>
      </div>
      <div class="toolbar" style="margin: 0">
        <el-button @click="router.push('/settlements')">提成结算单</el-button>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="业绩统计" name="perf" />
        <el-tab-pane label="提成明细" name="records" />
        <el-tab-pane label="提成规则" name="rules" />
        <el-tab-pane label="手工调整" name="adjusts" />
      </el-tabs>

      <!-- 业绩统计 -->
      <template v-if="tab === 'perf'">
        <div class="toolbar">
          <el-date-picker v-model="perfRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" @change="loadPerf" />
          <el-button type="primary" :icon="Search" @click="loadPerf">查询</el-button>
        </div>
        <div class="kpi-grid" style="margin-bottom: 14px">
          <div class="kpi-card" style="--kpi-color: #6d5efc">
            <div class="kpi-label">业绩总额</div>
            <div class="kpi-value">{{ money(perf.totalBaseAmount) }}</div>
            <div class="kpi-sub">{{ perf.startDate }} ~ {{ perf.endDate }}</div>
          </div>
          <div class="kpi-card" style="--kpi-color: #f6a723">
            <div class="kpi-label">提成总额</div>
            <div class="kpi-value">{{ money(perf.totalCommissionAmount) }}</div>
            <div class="kpi-sub">参与员工 {{ (perf.rows || []).length }} 人</div>
          </div>
        </div>
        <el-table :data="perf.rows || []" stripe v-loading="loading">
          <el-table-column type="index" label="排名" width="70" />
          <el-table-column label="员工" min-width="130">
            <template #default="{ row }">
              <div class="strong">{{ row.employeeName }}</div>
              <div class="muted small">{{ row.position || '' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="业绩金额" min-width="130"><template #default="{ row }"><span class="money">{{ money(row.baseAmount) }}</span></template></el-table-column>
          <el-table-column label="提成金额" min-width="130"><template #default="{ row }"><span class="money">{{ money(row.commissionAmount) }}</span></template></el-table-column>
          <el-table-column prop="orderCount" label="订单数" width="90" />
          <el-table-column label="项目数" width="90"><template #default="{ row }">{{ row.itemCount ?? row.itemCount ?? 0 }}</template></el-table-column>
        </el-table>
      </template>

      <!-- 提成明细 -->
      <template v-if="tab === 'records'">
        <div class="toolbar">
          <el-select v-model="rq.employeeId" placeholder="全部员工" clearable filterable style="width: 140px" @change="searchRecords">
            <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
          <el-select v-model="rq.status" placeholder="状态" clearable style="width: 120px" @change="searchRecords">
            <el-option label="待结算" value="PENDING" />
            <el-option label="已结算" value="SETTLED" />
          </el-select>
          <el-date-picker v-model="recRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" @change="searchRecords" />
          <el-button type="primary" :icon="Search" @click="searchRecords">查询</el-button>
        </div>
        <el-table :data="records" stripe v-loading="loading">
          <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
          <el-table-column prop="employeeName" label="员工" width="100" />
          <el-table-column label="订单" min-width="170">
            <template #default="{ row }">
              <span v-if="row.orderNo" class="link" @click="router.push({ path: '/orders', query: { orderId: row.orderId } })">{{ row.orderNo }}</span>
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>
          <el-table-column prop="ruleName" label="提成规则" min-width="130" />
          <el-table-column label="计提基数" width="110"><template #default="{ row }">{{ money(row.baseAmount) }}</template></el-table-column>
          <el-table-column label="方式" width="100">
            <template #default="{ row }">
              <span v-if="Number(row.fixedAmount) > 0">固定 {{ money(row.fixedAmount) }}</span>
              <span v-else>{{ Number(row.rate || 0) }}%</span>
            </template>
          </el-table-column>
          <el-table-column label="提成" width="110"><template #default="{ row }"><span class="money">{{ money(row.commissionAmount) }}</span></template></el-table-column>
          <el-table-column label="状态" width="95">
            <template #default="{ row }">
              <el-tag :type="row.status === 'SETTLED' ? 'success' : 'warning'" effect="light" round size="small">{{ row.status === 'SETTLED' ? '已结算' : '待结算' }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="rq.page" v-model:page-size="rq.size" :total="recordTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadRecords" />
        </div>
      </template>

      <!-- 提成规则 -->
      <template v-if="tab === 'rules'">
        <div class="toolbar">
          <span class="form-tip">规则匹配优先级：员工专属 +4、指定项目/分类 +2 或 +1、全局规则基础分，同分取 priority 小者、再取最新规则。</span>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('commission:rule')" type="primary" :icon="Plus" @click="openRule()">新增规则</el-button>
        </div>
        <el-table :data="rules" stripe v-loading="loading">
          <el-table-column prop="ruleName" label="规则名称" min-width="150" />
          <el-table-column label="适用范围" min-width="150">
            <template #default="{ row }">
              <div>{{ TARGET_LABELS[row.targetType] || row.targetType }}<span v-if="row.targetId" class="muted">：{{ targetName(row) }}</span></div>
              <div v-if="row.employeeId" class="muted small">员工：{{ empName(row.employeeId) }}</div>
              <div v-else class="muted small">全部员工</div>
            </template>
          </el-table-column>
          <el-table-column label="提成方式" min-width="130">
            <template #default="{ row }">
              <span v-if="row.ruleType === 'FIXED'">固定 {{ money(row.fixedAmount) }} / 单</span>
              <span v-else-if="row.ruleType === 'TIERED'">阶梯提成</span>
              <span v-else>{{ Number(row.rate || 0) }}%</span>
            </template>
          </el-table-column>
          <el-table-column prop="priority" label="优先级" width="85" />
          <el-table-column label="状态" width="85">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 || row.status === '1' ? 'success' : 'info'" effect="light" round>{{ row.status === 1 || row.status === '1' ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column v-if="auth.hasPerm('commission:rule')" label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openRule(row)">编辑</el-button>
              <el-button link type="danger" @click="removeRule(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="ruleQuery.page" v-model:page-size="ruleQuery.size" :total="ruleTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadRules" />
        </div>
      </template>

      <!-- 手工调整 -->
      <template v-if="tab === 'adjusts'">
        <div class="toolbar">
          <el-select v-model="aq.employeeId" placeholder="全部员工" clearable filterable style="width: 140px" @change="searchAdjusts">
            <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchAdjusts">查询</el-button>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('commission:rule')" type="primary" :icon="Plus" @click="openAdjust">手工调整</el-button>
        </div>
        <el-table :data="adjusts" stripe v-loading="loading">
          <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
          <el-table-column prop="employeeName" label="员工" width="100" />
          <el-table-column label="调整类型" width="110">
            <template #default="{ row }">{{ ADJUST_TYPE[row.adjustType] || row.adjustType || '手工调整' }}</template>
          </el-table-column>
          <el-table-column label="调整金额" width="120">
            <template #default="{ row }"><span :class="Number(row.amount) >= 0 ? 'plus' : 'minus'">{{ Number(row.amount) > 0 ? '+' : '' }}{{ money(row.amount) }}</span></template>
          </el-table-column>
          <el-table-column prop="reason" label="原因" min-width="180" show-overflow-tooltip />
          <el-table-column label="关联订单" min-width="160">
            <template #default="{ row }">
              <span v-if="row.orderId" class="link" @click="router.push({ path: '/orders', query: { orderId: row.orderId } })">查看订单</span>
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>
          <el-table-column label="结算单" width="100"><template #default="{ row }">{{ row.settlementId ? '已入单' : '未结算' }}</template></el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="aq.page" v-model:page-size="aq.size" :total="adjustTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadAdjusts" />
        </div>
      </template>
    </div>

    <!-- 规则编辑 -->
    <el-dialog v-model="ruleVisible" :title="ruleForm.id ? '编辑提成规则' : '新增提成规则'" width="580px" destroy-on-close>
      <el-form :model="ruleForm" label-width="100px">
        <el-form-item label="规则名称" required><el-input v-model="ruleForm.ruleName" placeholder="如：洗剪吹 10% 提成" /></el-form-item>
        <div class="grid-2">
          <el-form-item label="提成方式" required>
            <el-select v-model="ruleForm.ruleType" style="width: 100%">
              <el-option label="按比例（%）" value="PERCENT" />
              <el-option label="固定金额（元）" value="FIXED" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="ruleForm.ruleType === 'PERCENT'" label="提成比例" required>
            <el-input-number v-model="ruleForm.rate" :min="0" :max="100" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item v-else label="固定金额" required>
            <el-input-number v-model="ruleForm.fixedAmount" :min="0" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="适用范围">
            <el-select v-model="ruleForm.targetType" style="width: 100%" @change="onTargetTypeChange">
              <el-option v-for="(label, key) in TARGET_LABELS" :key="key" :label="label" :value="key" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="ruleForm.targetType !== 'ALL'" label="指定对象" required>
            <el-select v-model="ruleForm.targetId" filterable style="width: 100%">
              <el-option v-for="o in targetOptions" :key="o.id" :label="o.name" :value="o.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="专属员工">
            <el-select v-model="ruleForm.employeeId" clearable filterable placeholder="不选为全部员工" style="width: 100%">
              <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="优先级"><el-input-number v-model="ruleForm.priority" :min="0" :max="999" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="状态"><el-switch v-model="ruleForm.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="ruleVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRule">保存</el-button>
      </template>
    </el-dialog>

    <!-- 手工调整 -->
    <el-dialog v-model="adjustVisible" title="提成手工调整" width="460px" destroy-on-close>
      <el-form :model="adjustForm" label-width="90px">
        <el-form-item label="员工" required>
          <el-select v-model="adjustForm.employeeId" filterable style="width: 100%">
            <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="调整金额" required>
          <el-input-number v-model="adjustForm.amount" :precision="2" :step="10" style="width: 100%" />
        </el-form-item>
        <el-form-item label="调整原因" required><el-input v-model="adjustForm.reason" type="textarea" :rows="2" placeholder="如：客诉扣款 / 活动奖励" /></el-form-item>
        <div class="form-tip">正数为补发，负数为扣减，将计入对应月份提成结算单。</div>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAdjust">确认调整</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { fmtDateTime, money, todayStr } from '@/utils/format'

const TARGET_LABELS: Record<string, string> = { ALL: '全部项目/商品', SERVICE: '指定服务项目', GOODS: '指定商品', CATEGORY: '指定服务分类' }
const ADJUST_TYPE: Record<string, string> = { MANUAL: '手工调整', REFUND_REVERSAL: '退款冲回' }

const auth = useAuthStore()
const router = useRouter()
const tab = ref('perf')
const loading = ref(false)
const saving = ref(false)

const employees = ref<any[]>([])
const services = ref<any[]>([])
const products = ref<any[]>([])
const categories = ref<any[]>([])

const perfRange = ref<string[]>([todayStr().slice(0, 8) + '01', todayStr()])
const perf = ref<any>({ rows: [] })

const records = ref<any[]>([])
const recordTotal = ref(0)
const rq = reactive<any>({ employeeId: null, status: '', dateFrom: '', dateTo: '', page: 1, size: 10 })
const recRange = ref<string[] | null>(null)

const rules = ref<any[]>([])
const ruleTotal = ref(0)
const ruleQuery = reactive<any>({ page: 1, size: 10 })
const ruleVisible = ref(false)
const ruleForm = reactive<any>({})

const adjusts = ref<any[]>([])
const adjustTotal = ref(0)
const aq = reactive<any>({ employeeId: null, page: 1, size: 10 })
const adjustVisible = ref(false)
const adjustForm = reactive<any>({})

function empName(id: number) {
  return employees.value.find((e) => e.id === id)?.name || `#${id}`
}
const targetOptions = computed(() => {
  if (ruleForm.targetType === 'SERVICE') return services.value
  if (ruleForm.targetType === 'GOODS') return products.value
  if (ruleForm.targetType === 'CATEGORY') return categories.value
  return []
})
function targetName(row: any) {
  const list = row.targetType === 'SERVICE' ? services.value : row.targetType === 'GOODS' ? products.value : categories.value
  return list.find((x: any) => x.id === row.targetId)?.name || `#${row.targetId}`
}

async function loadPerf() {
  loading.value = true
  try {
    const [startDate, endDate] = perfRange.value?.length === 2 ? perfRange.value : [todayStr().slice(0, 8) + '01', todayStr()]
    perf.value = await http.get('/finance/performance', { startDate, endDate })
  } finally {
    loading.value = false
  }
}
async function loadRecords() {
  loading.value = true
  try {
    const params: any = { ...rq }
    if (recRange.value?.length === 2) {
      params.dateFrom = recRange.value[0]
      params.dateTo = recRange.value[1]
    }
    const res = await http.get('/finance/commissions', params)
    records.value = res?.records || []
    recordTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchRecords() {
  rq.page = 1
  loadRecords()
}
async function loadRules() {
  loading.value = true
  try {
    const res = await http.get('/finance/commission-rules', ruleQuery)
    rules.value = res?.records || []
    ruleTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
async function loadAdjusts() {
  loading.value = true
  try {
    const res = await http.get('/finance/adjusts', aq)
    adjusts.value = res?.records || []
    adjustTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchAdjusts() {
  aq.page = 1
  loadAdjusts()
}
function onTab() {
  if (tab.value === 'perf') loadPerf()
  else if (tab.value === 'records') loadRecords()
  else if (tab.value === 'rules') loadRules()
  else loadAdjusts()
}

function openRule(row?: any) {
  Object.assign(ruleForm, {
    id: row?.id || null,
    ruleName: row?.ruleName || '',
    ruleType: row?.ruleType === 'FIXED' ? 'FIXED' : 'PERCENT',
    targetType: row?.targetType || 'ALL',
    targetId: row?.targetId || null,
    employeeId: row?.employeeId || null,
    rate: Number(row?.rate ?? 10),
    fixedAmount: Number(row?.fixedAmount ?? 0),
    priority: Number(row?.priority ?? 10),
    enabled: row ? row.status === 1 || row.status === '1' : true,
  })
  ruleVisible.value = true
}
function onTargetTypeChange() {
  ruleForm.targetId = null
}
async function saveRule() {
  if (!ruleForm.ruleName) return ElMessage.warning('请输入规则名称')
  if (ruleForm.targetType !== 'ALL' && !ruleForm.targetId) return ElMessage.warning('请选择指定对象')
  saving.value = true
  try {
    const body: any = {
      id: ruleForm.id,
      ruleName: ruleForm.ruleName,
      ruleType: ruleForm.ruleType,
      targetType: ruleForm.targetType,
      targetId: ruleForm.targetType === 'ALL' ? null : ruleForm.targetId,
      employeeId: ruleForm.employeeId || null,
      rate: ruleForm.ruleType === 'PERCENT' ? Number(ruleForm.rate) : 0,
      fixedAmount: ruleForm.ruleType === 'FIXED' ? Number(ruleForm.fixedAmount) : 0,
      tiers: [],
      priority: Number(ruleForm.priority || 10),
      status: ruleForm.enabled ? 1 : 0,
    }
    if (body.id) await http.put(`/finance/commission-rules/${body.id}`, body)
    else await http.post('/finance/commission-rules', body)
    ElMessage.success('保存成功')
    ruleVisible.value = false
    loadRules()
  } finally {
    saving.value = false
  }
}
async function removeRule(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除提成规则「${row.ruleName}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/finance/commission-rules/${row.id}`)
    ElMessage.success('已删除')
    loadRules()
  } catch {
    // ignore
  }
}

function openAdjust() {
  Object.assign(adjustForm, { employeeId: null, amount: 0, reason: '' })
  adjustVisible.value = true
}
async function submitAdjust() {
  if (!adjustForm.employeeId) return ElMessage.warning('请选择员工')
  if (!adjustForm.amount) return ElMessage.warning('请输入调整金额')
  if (!adjustForm.reason) return ElMessage.warning('请填写调整原因')
  saving.value = true
  try {
    await http.post('/finance/commissions/adjust', adjustForm)
    ElMessage.success('调整成功')
    adjustVisible.value = false
    loadAdjusts()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  loadPerf()
  try {
    const [emp, sv, pd, cat] = await Promise.all([
      http.get('/employees/options').catch(() => []),
      http.get('/services/options').catch(() => []),
      http.get('/inventory/products/options').catch(() => []),
      http.get('/services/categories').catch(() => []),
    ])
    employees.value = Array.isArray(emp) ? emp : emp?.records || []
    services.value = Array.isArray(sv) ? sv : sv?.records || []
    products.value = Array.isArray(pd) ? pd : pd?.records || []
    categories.value = Array.isArray(cat) ? cat : []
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
.link {
  cursor: pointer;
  color: var(--gd-primary-dark);
}
.plus {
  color: var(--gd-mint);
  font-weight: 600;
}
.minus {
  color: var(--gd-rose);
  font-weight: 600;
}
</style>
