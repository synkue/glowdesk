<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">经营驾驶舱</h1>
        <p class="page-desc">你好，{{ auth.displayName }} · {{ greeting }}，这是门店今日的经营概况</p>
      </div>
      <div class="toolbar" style="margin: 0">
        <el-radio-group v-model="days" size="default" @change="load">
          <el-radio-button :value="7">近 7 天</el-radio-button>
          <el-radio-button :value="14">近 14 天</el-radio-button>
          <el-radio-button :value="30">近 30 天</el-radio-button>
        </el-radio-group>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="kpi-grid" v-loading="loading">
      <div class="kpi-card" style="--kpi-color: #6d5efc">
        <div class="kpi-label"><el-icon><Money /></el-icon>今日实收</div>
        <div class="kpi-value">{{ money(today.revenue) }}</div>
        <div class="kpi-sub">订单 {{ today.orderCount || 0 }} 笔 · 客单价 {{ money(today.avgOrderAmount) }}</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #2dbfa0">
        <div class="kpi-label"><el-icon><TrendCharts /></el-icon>本月营收</div>
        <div class="kpi-value">{{ money(month.revenue) }}</div>
        <div class="kpi-sub">本月订单 {{ month.orderCount || 0 }} 笔 · 毛利 {{ money(month.grossProfit) }}</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #f26b9a">
        <div class="kpi-label"><el-icon><User /></el-icon>今日到店消费客户</div>
        <div class="kpi-value">{{ today.customerCount || 0 }}</div>
        <div class="kpi-sub">今日新客 {{ today.newCustomers || 0 }} 位 · 客户总数 {{ data.totalCustomers || 0 }}</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #f6a723">
        <div class="kpi-label"><el-icon><Calendar /></el-icon>今日预约</div>
        <div class="kpi-value">{{ today.appointmentCount || 0 }}</div>
        <div class="kpi-sub">待服务 {{ today.pendingAppointments || 0 }} · 已完成 {{ today.completedAppointments || 0 }}</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #5aa9f8">
        <div class="kpi-label"><el-icon><CreditCard /></el-icon>今日储值充值</div>
        <div class="kpi-value">{{ money(today.rechargeAmount) }}</div>
        <div class="kpi-sub">会员余额消费 {{ money(today.balanceConsume) }}</div>
      </div>
    </div>

    <div class="grid-2">
      <div class="page-card">
        <div class="panel-title">营收与订单趋势 <span class="muted" style="font-size: 12px; font-weight: 400">近 {{ days }} 天</span></div>
        <ChartBox :option="trendOption" :height="300" />
      </div>
      <div class="page-card">
        <div class="panel-title">本月支付渠道分布</div>
        <ChartBox :option="channelOption" :height="300" />
      </div>
    </div>

    <div class="grid-3">
      <div class="page-card">
        <div class="panel-title">本月热销项目 TOP</div>
        <ChartBox :option="serviceOption" :height="260" />
      </div>
      <div class="page-card">
        <div class="panel-title">今日预约状态</div>
        <ChartBox :option="appOption" :height="260" />
      </div>
      <div class="page-card">
        <div class="panel-title">会员等级分布</div>
        <div class="level-list">
          <div v-for="lv in data.levelDistribution || []" :key="lv.levelId" class="level-row">
            <div class="level-name">
              <span class="lv-dot" :style="{ background: lv.color || '#6d5efc' }"></span>{{ lv.levelName }}
            </div>
            <div class="level-bar">
              <div class="level-fill" :style="{ width: levelPct(lv.count) + '%', background: lv.color || '#6d5efc' }"></div>
            </div>
            <div class="level-count">{{ lv.count }} 人</div>
          </div>
          <el-empty v-if="!(data.levelDistribution || []).length" description="暂无会员数据" :image-size="70" />
        </div>
      </div>
    </div>

    <div class="grid-2">
      <div class="page-card">
        <div class="panel-title">本月员工业绩排行</div>
        <div class="emp-list">
          <div v-for="(e, i) in data.topEmployees || []" :key="e.employeeId" class="emp-row">
            <div class="rank" :class="'r' + (i + 1)">{{ i + 1 }}</div>
            <div class="emp-avatar">{{ (e.employeeName || '?').slice(0, 1) }}</div>
            <div class="emp-main">
              <div class="emp-name">{{ e.employeeName }}</div>
              <div class="emp-sub">业绩 {{ money(e.amount) }} · 提成 {{ money(e.commission) }}</div>
            </div>
            <div class="emp-bar"><div class="emp-fill" :style="{ width: empPct(e.amount) + '%' }"></div></div>
          </div>
          <el-empty v-if="!(data.topEmployees || []).length" description="本月暂无业绩数据" :image-size="70" />
        </div>
      </div>
      <div class="page-card">
        <div class="panel-title">待办提醒</div>
        <div class="todo-grid">
          <div class="todo-item" @click="router.push('/crm/follow-ups')">
            <div class="todo-icon" style="background: #fff1e6; color: #f6a723"><el-icon size="20"><ChatDotRound /></el-icon></div>
            <div>
              <div class="todo-num">{{ data.pendingVisitTasks || 0 }}</div>
              <div class="todo-label">待处理回访任务</div>
            </div>
          </div>
          <div class="todo-item" @click="router.push('/inventory')">
            <div class="todo-icon" style="background: #ffe9f0; color: #f26b9a"><el-icon size="20"><Box /></el-icon></div>
            <div>
              <div class="todo-num">{{ data.lowStockCount || 0 }}</div>
              <div class="todo-label">库存预警商品</div>
            </div>
          </div>
          <div class="todo-item" @click="router.push('/appointments')">
            <div class="todo-icon" style="background: #e9f6ff; color: #5aa9f8"><el-icon size="20"><Calendar /></el-icon></div>
            <div>
              <div class="todo-num">{{ today.pendingAppointments || 0 }}</div>
              <div class="todo-label">今日待服务预约</div>
            </div>
          </div>
          <div class="todo-item" @click="router.push('/refunds')">
            <div class="todo-icon" style="background: #efedff; color: #6d5efc"><el-icon size="20"><RefreshLeft /></el-icon></div>
            <div>
              <div class="todo-num">{{ money(today.refundAmount) }}</div>
              <div class="todo-label">今日退款金额</div>
            </div>
          </div>
        </div>
        <div class="quick-actions">
          <el-button type="primary" @click="router.push('/cashier')"><el-icon><ShoppingCart /></el-icon>收银开单</el-button>
          <el-button @click="router.push('/appointments')"><el-icon><Plus /></el-icon>新建预约</el-button>
          <el-button @click="router.push('/crm/customers')"><el-icon><User /></el-icon>客户建档</el-button>
          <el-button @click="router.push('/ai')"><el-icon><MagicStick /></el-icon>AI 诊断</el-button>
        </div>
      </div>
    </div>

    <div class="page-card">
      <div class="panel-title">最近订单</div>
      <el-table :data="data.recentOrders || []" stripe>
        <el-table-column prop="orderNo" label="订单号" min-width="180" />
        <el-table-column prop="customerName" label="客户" min-width="100" />
        <el-table-column label="实收" width="120">
          <template #default="{ row }"><span class="money">{{ money(row.paidAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="(ORDER_STATUS[row.status]?.type as any) || 'info'" effect="light" round>{{ ORDER_STATUS[row.status]?.label || row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="下单时间" min-width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push({ path: '/orders', query: { orderId: row.id } })">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import ChartBox from '@/components/ChartBox.vue'
import { APPOINTMENT_STATUS, CHANNEL, ORDER_STATUS, fmtDateTime, money } from '@/utils/format'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(false)
const days = ref(7)
const data = ref<any>({})

const today = computed(() => data.value.today || {})
const month = computed(() => data.value.month || {})
const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 11) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const trendOption = computed(() => {
  const trend = data.value.trend || []
  return {
    tooltip: { trigger: 'axis' },
    legend: { top: 0, right: 0, textStyle: { color: '#5a607a' } },
    grid: { left: 10, right: 14, top: 36, bottom: 4, containLabel: true },
    xAxis: { type: 'category', data: trend.map((t: any) => t.date.slice(5)), axisLine: { lineStyle: { color: '#e3e6f0' } }, axisLabel: { color: '#8b91a8' } },
    yAxis: [
      { type: 'value', name: '营收', splitLine: { lineStyle: { color: '#f0f1f7' } }, axisLabel: { color: '#8b91a8' } },
      { type: 'value', name: '订单', splitLine: { show: false }, axisLabel: { color: '#8b91a8' } },
    ],
    series: [
      {
        name: '营收',
        type: 'line',
        smooth: true,
        data: trend.map((t: any) => Number(t.revenue || 0)),
        areaStyle: { color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: 'rgba(109,94,252,.28)' }, { offset: 1, color: 'rgba(109,94,252,0)' }] } },
        lineStyle: { width: 3 },
        symbolSize: 7,
      },
      { name: '订单数', type: 'bar', yAxisIndex: 1, barWidth: 14, itemStyle: { color: 'rgba(242,107,154,.65)', borderRadius: [6, 6, 0, 0] }, data: trend.map((t: any) => t.orderCount || 0) },
    ],
  }
})

const channelOption = computed(() => {
  const list = data.value.paymentChannels || []
  return {
    tooltip: { trigger: 'item', formatter: (p: any) => `${p.name}：¥${Number(p.value).toLocaleString()}（${p.percent}%）` },
    legend: { bottom: 0, icon: 'circle', textStyle: { color: '#5a607a' } },
    series: [
      {
        type: 'pie',
        radius: ['46%', '72%'],
        center: ['50%', '44%'],
        padAngle: 3,
        itemStyle: { borderRadius: 8 },
        label: { show: false },
        data: list.map((c: any) => ({ name: CHANNEL[c.channel] || c.channel, value: Number(c.amount || 0) })),
      },
    ],
  }
})

const serviceOption = computed(() => {
  const list = [...(data.value.topServices || [])].reverse()
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 8, right: 22, top: 10, bottom: 4, containLabel: true },
    xAxis: { type: 'value', splitLine: { lineStyle: { color: '#f0f1f7' } }, axisLabel: { color: '#8b91a8' } },
    yAxis: { type: 'category', data: list.map((s: any) => s.name), axisLabel: { color: '#5a607a', width: 96, overflow: 'truncate' }, axisLine: { show: false }, axisTick: { show: false } },
    series: [{ type: 'bar', data: list.map((s: any) => Number(s.amount || 0)), barWidth: 14, itemStyle: { borderRadius: [0, 7, 7, 0], color: { type: 'linear', x: 0, y: 0, x2: 1, y2: 0, colorStops: [{ offset: 0, color: '#8f7bff' }, { offset: 1, color: '#f26b9a' }] } }, label: { show: true, position: 'right', formatter: (p: any) => '¥' + Number(p.value).toLocaleString(), color: '#5a607a', fontSize: 11 } }],
  }
})

const appOption = computed(() => {
  const map = data.value.appointmentStatus || {}
  const list = Object.keys(map).map((k) => ({ name: APPOINTMENT_STATUS[k]?.label || k, value: map[k] }))
  return {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, icon: 'circle', textStyle: { color: '#5a607a' } },
    series: [{ type: 'pie', radius: ['40%', '68%'], center: ['50%', '44%'], itemStyle: { borderRadius: 6 }, label: { show: false }, data: list }],
  }
})

function levelPct(count: number) {
  const total = (data.value.levelDistribution || []).reduce((s: number, l: any) => s + Number(l.count || 0), 0)
  return total ? Math.round((Number(count) / total) * 100) : 0
}
function empPct(amount: number) {
  const max = Math.max(...(data.value.topEmployees || []).map((e: any) => Number(e.amount || 0)), 1)
  return Math.max(6, Math.round((Number(amount) / max) * 100))
}

async function load() {
  loading.value = true
  try {
    data.value = await http.get('/reports/dashboard', { days: days.value })
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<style scoped lang="scss">
.level-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-top: 6px;
}
.level-row {
  display: grid;
  grid-template-columns: 88px 1fr 56px;
  align-items: center;
  gap: 10px;
  font-size: 13px;
}
.lv-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 6px;
}
.level-bar {
  height: 8px;
  background: #f1f2f8;
  border-radius: 8px;
  overflow: hidden;
}
.level-fill {
  height: 100%;
  border-radius: 8px;
  transition: width 0.4s ease;
}
.level-count {
  text-align: right;
  color: var(--gd-ink-2);
}
.emp-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 120px;
}
.emp-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.rank {
  width: 24px;
  height: 24px;
  border-radius: 8px;
  background: #f1f2f8;
  color: var(--gd-ink-2);
  font-size: 12px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  &.r1 {
    background: linear-gradient(135deg, #ffd76a, #f6a723);
    color: #fff;
  }
  &.r2 {
    background: linear-gradient(135deg, #c9cfff, #9aa3e8);
    color: #fff;
  }
  &.r3 {
    background: linear-gradient(135deg, #ffc3a8, #f0906c);
    color: #fff;
  }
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
.emp-main {
  width: 200px;
  flex-shrink: 0;
  .emp-name {
    font-size: 13px;
    font-weight: 600;
  }
  .emp-sub {
    font-size: 12px;
    color: var(--gd-ink-3);
    margin-top: 2px;
  }
}
.emp-bar {
  flex: 1;
  height: 8px;
  border-radius: 8px;
  background: #f1f2f8;
  overflow: hidden;
}
.emp-fill {
  height: 100%;
  border-radius: 8px;
  background: linear-gradient(90deg, #6d5efc, #f26b9a);
}
.todo-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}
.todo-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border-radius: 12px;
  background: #f9f9fe;
  border: 1px solid #f0f0f8;
  cursor: pointer;
  transition: all 0.15s;
  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 8px 18px rgba(31, 35, 51, 0.06);
  }
}
.todo-icon {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.todo-num {
  font-size: 18px;
  font-weight: 700;
}
.todo-label {
  font-size: 12px;
  color: var(--gd-ink-3);
}
.quick-actions {
  margin-top: 16px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
@media (max-width: 700px) {
  .emp-main {
    width: 130px;
  }
  .emp-bar {
    display: none;
  }
}
</style>
