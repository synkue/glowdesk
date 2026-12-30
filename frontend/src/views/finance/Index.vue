<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">财务报表</h1>
        <p class="page-desc">营收、退款、充值、现金流、毛利与渠道分析，支持日结/月结单</p>
      </div>
      <el-button @click="router.push('/performance')">员工业绩</el-button>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab">
        <el-tab-pane label="经营报表" name="report" />
        <el-tab-pane label="日结 / 月结单" name="statements" />
        <el-tab-pane label="每日汇总" name="daily" />
      </el-tabs>

      <!-- 经营报表 -->
      <template v-if="tab === 'report'">
        <div class="toolbar">
          <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" @change="loadReport" />
          <el-button type="primary" :icon="Search" @click="loadReport">查询</el-button>
        </div>
        <div v-loading="loading">
          <div class="kpi-grid" style="margin-bottom: 16px">
            <div class="kpi-card" style="--kpi-color: #6d5efc">
              <div class="kpi-label">营业收入</div>
              <div class="kpi-value">{{ money(summary.revenue) }}</div>
              <div class="kpi-sub">订单 {{ summary.orderCount || 0 }} 笔 · 客单价 {{ money(summary.avgOrderAmount) }}</div>
            </div>
            <div class="kpi-card" style="--kpi-color: #2dbfa0">
              <div class="kpi-label">实收金额</div>
              <div class="kpi-value">{{ money(summary.paidAmount) }}</div>
              <div class="kpi-sub">退款 {{ money(summary.refundAmount) }}</div>
            </div>
            <div class="kpi-card" style="--kpi-color: #f26b9a">
              <div class="kpi-label">储值充值</div>
              <div class="kpi-value">{{ money(summary.rechargeAmount) }}</div>
              <div class="kpi-sub">会员余额消费 {{ money(summary.balanceConsume) }}</div>
            </div>
            <div class="kpi-card" style="--kpi-color: #f6a723">
              <div class="kpi-label">经营现金流</div>
              <div class="kpi-value">{{ money(summary.cashInflow) }}</div>
              <div class="kpi-sub">提成 {{ money(summary.commissionAmount) }} · 商品成本 {{ money(summary.goodsCost) }}</div>
            </div>
            <div class="kpi-card" style="--kpi-color: #5aa9f8">
              <div class="kpi-label">毛利</div>
              <div class="kpi-value">{{ money(summary.grossProfit) }}</div>
              <div class="kpi-sub">毛利 = 营收 - 商品成本 - 提成</div>
            </div>
          </div>

          <div class="grid-2" style="margin-bottom: 16px">
            <div class="report-panel">
              <div class="panel-title">每日营收与实收趋势</div>
              <ChartBox :option="trendOption" :height="290" />
            </div>
            <div class="grid-2" style="gap: 16px">
              <div class="report-panel">
                <div class="panel-title">收入构成</div>
                <ChartBox :option="compositionOption" :height="290" />
              </div>
              <div class="report-panel">
                <div class="panel-title">支付渠道分布</div>
                <ChartBox :option="channelOption" :height="290" />
              </div>
            </div>
          </div>
        </div>
      </template>

      <!-- 日结/月结单 -->
      <template v-if="tab === 'statements'">
        <div class="toolbar">
          <el-select v-model="sq.settleType" placeholder="类型" clearable style="width: 120px" @change="searchStatements">
            <el-option label="日结" value="DAY" />
            <el-option label="月结" value="MONTH" />
          </el-select>
          <el-input v-model="sq.period" placeholder="周期 2026-01-01 / 2026-01" clearable style="width: 180px" @keyup.enter="searchStatements" />
          <el-button type="primary" :icon="Search" @click="searchStatements">查询</el-button>
          <div class="grow"></div>
          <el-date-picker v-model="genDate" type="date" value-format="YYYY-MM-DD" placeholder="按日生成" style="width: 150px" />
          <el-button v-if="auth.hasPerm('finance:settle')" :loading="generating" @click="generate('DAY', genDate)">生成日结单</el-button>
          <el-date-picker v-model="genMonth" type="month" value-format="YYYY-MM" placeholder="按月生成" style="width: 140px" />
          <el-button v-if="auth.hasPerm('finance:settle')" type="primary" :loading="generating" @click="generate('MONTH', genMonth)">生成月结单</el-button>
        </div>
        <el-table :data="statements" stripe v-loading="loading">
          <el-table-column label="周期" min-width="150">
            <template #default="{ row }">
              <div class="strong">{{ row.period }}</div>
              <div class="muted small">{{ row.settleType === 'DAY' ? '日结单' : '月结单' }} · 门店 #{{ row.storeId }}</div>
            </template>
          </el-table-column>
          <el-table-column label="营业收入" min-width="110"><template #default="{ row }">{{ money(row.revenue) }}</template></el-table-column>
          <el-table-column prop="orderCount" label="订单数" width="85" />
          <el-table-column label="退款" min-width="100"><template #default="{ row }">{{ money(row.refundAmount) }}</template></el-table-column>
          <el-table-column label="充值" min-width="100"><template #default="{ row }">{{ money(row.rechargeAmount) }}</template></el-table-column>
          <el-table-column label="余额消费" min-width="100"><template #default="{ row }">{{ money(row.balanceConsume) }}</template></el-table-column>
          <el-table-column label="现金流" min-width="110"><template #default="{ row }">{{ money(row.cashInflow) }}</template></el-table-column>
          <el-table-column label="毛利" min-width="110"><template #default="{ row }"><span class="money">{{ money(row.grossProfit) }}</span></template></el-table-column>
          <el-table-column label="生成时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }"><el-button link type="primary" @click="openStatement(row)">详情</el-button></template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="sq.page" v-model:page-size="sq.size" :total="statementTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadStatements" />
        </div>
      </template>

      <!-- 每日汇总 -->
      <template v-if="tab === 'daily'">
        <div class="toolbar">
          <el-date-picker v-model="dailyRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" @change="searchDaily" />
          <el-button type="primary" :icon="Search" @click="searchDaily">查询</el-button>
          <div class="grow"></div>
          <el-date-picker v-model="refreshDate" type="date" value-format="YYYY-MM-DD" placeholder="重算日期" style="width: 150px" />
          <el-button v-if="auth.hasPerm('finance:settle')" :loading="refreshing" @click="refreshDaily">重算日报</el-button>
        </div>
        <el-table :data="dailyRows" stripe v-loading="loading">
          <el-table-column prop="statDate" label="日期" width="120" />
          <el-table-column label="营业收入" min-width="110"><template #default="{ row }">{{ money(row.revenue) }}</template></el-table-column>
          <el-table-column prop="orderCount" label="订单数" width="85" />
          <el-table-column prop="customerCount" label="消费客户" width="90" />
          <el-table-column prop="newCustomers" label="新客" width="75" />
          <el-table-column label="客单价" min-width="100"><template #default="{ row }">{{ money(row.avgOrderAmount) }}</template></el-table-column>
          <el-table-column label="充值" min-width="100"><template #default="{ row }">{{ money(row.rechargeAmount) }}</template></el-table-column>
          <el-table-column label="退款" min-width="100"><template #default="{ row }">{{ money(row.refundAmount) }}</template></el-table-column>
          <el-table-column label="余额消费" min-width="100"><template #default="{ row }">{{ money(row.memberBalanceConsume) }}</template></el-table-column>
          <el-table-column label="毛利" min-width="110"><template #default="{ row }"><span class="money">{{ money(row.grossProfit) }}</span></template></el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="dq.page" v-model:page-size="dq.size" :total="dailyTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadDaily" />
        </div>
      </template>
    </div>

    <!-- 日结月结详情 -->
    <el-drawer v-model="statementVisible" :title="`结算单详情 · ${statement?.period || ''}`" size="560px">
      <div v-if="statement">
        <div class="amount-grid">
          <div><span class="muted small">营业收入</span><b>{{ money(statement.revenue) }}</b></div>
          <div><span class="muted small">订单数</span><b>{{ statement.orderCount }}</b></div>
          <div><span class="muted small">退款金额</span><b>{{ money(statement.refundAmount) }}</b></div>
          <div><span class="muted small">充值金额</span><b>{{ money(statement.rechargeAmount) }}</b></div>
          <div><span class="muted small">余额消费</span><b>{{ money(statement.balanceConsume) }}</b></div>
          <div><span class="muted small">提成金额</span><b>{{ money(statement.commissionAmount) }}</b></div>
          <div><span class="muted small">商品成本</span><b>{{ money(statement.goodsCost) }}</b></div>
          <div><span class="muted small">经营现金流</span><b>{{ money(statement.cashInflow) }}</b></div>
          <div><span class="muted small">毛利</span><b class="money">{{ money(statement.grossProfit) }}</b></div>
        </div>
        <div class="form-tip" style="margin-bottom: 8px">快照数据</div>
        <pre class="snapshot">{{ JSON.stringify(statement.snapshot || {}, null, 2) }}</pre>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import ChartBox from '@/components/ChartBox.vue'
import { CHANNEL, fmtDateTime, money, todayStr } from '@/utils/format'

const auth = useAuthStore()
const router = useRouter()
const tab = ref('report')
const loading = ref(false)
const generating = ref(false)
const refreshing = ref(false)

const range = ref<string[]>([todayStr().slice(0, 8) + '01', todayStr()])
const report = ref<any>({})
const summary = computed(() => report.value.summary || {})

const trendOption = computed(() => {
  const list = report.value.trend || []
  return {
    tooltip: { trigger: 'axis' },
    legend: { top: 0, right: 0, textStyle: { color: '#5a607a' } },
    grid: { left: 10, right: 14, top: 36, bottom: 4, containLabel: true },
    xAxis: { type: 'category', data: list.map((t: any) => String(t.date).slice(5)), axisLabel: { color: '#8b91a8' }, axisLine: { lineStyle: { color: '#e3e6f0' } } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#f0f1f7' } }, axisLabel: { color: '#8b91a8' } },
    series: [
      { name: '营业收入', type: 'line', smooth: true, data: list.map((t: any) => Number(t.revenue || 0)), lineStyle: { width: 3 }, areaStyle: { color: 'rgba(109,94,252,.14)' } },
      { name: '实收', type: 'line', smooth: true, data: list.map((t: any) => Number(t.paidAmount || 0)), lineStyle: { width: 2 } },
      { name: '退款', type: 'bar', barWidth: 10, data: list.map((t: any) => Number(t.refundAmount || 0)), itemStyle: { color: 'rgba(242,107,154,.65)', borderRadius: [4, 4, 0, 0] } },
    ],
  }
})
const compositionOption = computed(() => {
  const list = report.value.revenueComposition || []
  return {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, icon: 'circle', textStyle: { color: '#5a607a' } },
    series: [{ type: 'pie', radius: ['44%', '70%'], center: ['50%', '44%'], padAngle: 3, itemStyle: { borderRadius: 8 }, label: { show: false }, data: list.map((r: any) => ({ name: r.type === 'SERVICE' ? '服务收入' : '商品收入', value: Number(r.amount || 0) })) }],
  }
})
const channelOption = computed(() => {
  const list = report.value.channels || []
  return {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, icon: 'circle', textStyle: { color: '#5a607a' } },
    series: [{ type: 'pie', radius: ['44%', '70%'], center: ['50%', '44%'], padAngle: 3, itemStyle: { borderRadius: 8 }, label: { show: false }, data: list.map((c: any) => ({ name: CHANNEL[c.channel] || c.channel, value: Number(c.amount || 0) })) }],
  }
})

const statements = ref<any[]>([])
const statementTotal = ref(0)
const sq = reactive<any>({ settleType: '', period: '', page: 1, size: 10 })
const genDate = ref(todayStr())
const genMonth = ref(todayStr().slice(0, 7))
const statementVisible = ref(false)
const statement = ref<any>(null)

const dailyRows = ref<any[]>([])
const dailyTotal = ref(0)
const dq = reactive<any>({ page: 1, size: 10 })
const dailyRange = ref<string[] | null>(null)
const refreshDate = ref(todayStr())

async function loadReport() {
  loading.value = true
  try {
    const [startDate, endDate] = range.value?.length === 2 ? range.value : [todayStr().slice(0, 8) + '01', todayStr()]
    report.value = await http.get('/reports/finance', { startDate, endDate })
  } finally {
    loading.value = false
  }
}
async function loadStatements() {
  loading.value = true
  try {
    const params: any = { ...sq }
    if (!params.period) delete params.period
    if (!params.settleType) delete params.settleType
    const res = await http.get('/finance/statements', params)
    statements.value = res?.records || []
    statementTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchStatements() {
  sq.page = 1
  loadStatements()
}
async function generate(type: string, period: string | null) {
  if (!period) return ElMessage.warning(type === 'DAY' ? '请选择日结日期' : '请选择月结月份')
  generating.value = true
  try {
    const res = await http.post(`/finance/statements/generate?settleType=${type}&period=${period}`)
    ElMessage.success(`已生成 ${(res || []).length} 张${type === 'DAY' ? '日结' : '月结'}单`)
    loadStatements()
  } finally {
    generating.value = false
  }
}
function openStatement(row: any) {
  statement.value = row
  statementVisible.value = true
}
async function loadDaily() {
  loading.value = true
  try {
    const params: any = { ...dq }
    if (dailyRange.value?.length === 2) {
      params.dateFrom = dailyRange.value[0]
      params.dateTo = dailyRange.value[1]
    }
    const res = await http.get('/reports/daily', params)
    dailyRows.value = res?.records || []
    dailyTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchDaily() {
  dq.page = 1
  loadDaily()
}
async function refreshDaily() {
  refreshing.value = true
  try {
    await http.post(`/reports/refresh?date=${refreshDate.value}`)
    ElMessage.success('日报已重算')
    loadDaily()
  } finally {
    refreshing.value = false
  }
}

watch(tab, (t) => {
  if (t === 'report') loadReport()
  else if (t === 'statements') loadStatements()
  else loadDaily()
})
onMounted(loadReport)
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.report-panel {
  background: #fff;
  border-radius: var(--gd-radius);
  box-shadow: var(--gd-shadow);
  padding: 18px 20px;
}
.amount-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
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
.snapshot {
  background: #f8f9fd;
  border-radius: 10px;
  padding: 12px;
  font-size: 12px;
  overflow-x: auto;
  margin: 0;
}
</style>
