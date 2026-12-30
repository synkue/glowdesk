<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <h1 class="page-title">平台概览</h1>
        <p class="page-desc">GlowDesk 美业云管家 · 多租户 SaaS 运营总览</p>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card" style="--kpi-color: #6d5efc">
        <div class="kpi-label">租户总数</div>
        <div class="kpi-value">{{ data.tenantTotal || 0 }}</div>
        <div class="kpi-sub">正常 {{ data.activeTenants || 0 }} · 待审核 {{ data.pendingTenants || 0 }} · 停用 {{ data.disabledTenants || 0 }}</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #2dbfa0">
        <div class="kpi-label">门店 / 员工</div>
        <div class="kpi-value">{{ data.storeTotal || 0 }} <span class="unit">/ {{ data.employeeTotal || 0 }}</span></div>
        <div class="kpi-sub">覆盖客户 {{ data.customerTotal || 0 }} 位</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #f26b9a">
        <div class="kpi-label">平台订单总数</div>
        <div class="kpi-value">{{ data.orderTotal || 0 }}</div>
        <div class="kpi-sub">累计交易额 {{ money(data.gmv) }}</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #f6a723">
        <div class="kpi-label">订阅收入</div>
        <div class="kpi-value">{{ money(data.subscriptionRevenue) }}</div>
        <div class="kpi-sub">租户预收余额 {{ money(data.balanceTotal) }}</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #5aa9f8">
        <div class="kpi-label">累计储值充值</div>
        <div class="kpi-value">{{ money(data.rechargeTotal) }}</div>
        <div class="kpi-sub">全平台会员储值总额</div>
      </div>
    </div>

    <div class="grid-2">
      <div class="page-card">
        <div class="panel-title">租户增长趋势</div>
        <ChartBox :option="trendOption" :height="280" />
      </div>
      <div class="page-card">
        <div class="panel-title">套餐分布</div>
        <ChartBox :option="planOption" :height="280" />
      </div>
    </div>

    <div class="page-card">
      <div class="panel-title">最近入驻租户</div>
      <el-table :data="data.recentTenants || []" stripe>
        <el-table-column prop="name" label="租户名称" min-width="150" />
        <el-table-column prop="tenantCode" label="租户编码" min-width="130" />
        <el-table-column prop="planName" label="套餐" width="110" />
        <el-table-column label="到期时间" min-width="120">
          <template #default="{ row }">{{ fmtDate(row.planExpireAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="(TENANT_STATUS[row.status]?.type as any) || 'info'" round effect="light">{{ TENANT_STATUS[row.status]?.label || row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="150">
          <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default>
            <el-button link type="primary" @click="router.push('/platform/tenants')">管理</el-button>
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
import ChartBox from '@/components/ChartBox.vue'
import { fmtDate, fmtDateTime, money } from '@/utils/format'

const TENANT_STATUS: Record<string, { label: string; type: string }> = {
  PENDING: { label: '待审核', type: 'warning' },
  ACTIVE: { label: '正常', type: 'success' },
  DISABLED: { label: '已停用', type: 'danger' },
  REJECTED: { label: '已驳回', type: 'info' },
  EXPIRED: { label: '已过期', type: 'info' },
}

const router = useRouter()
const loading = ref(false)
const data = ref<any>({})

const trendOption = computed(() => {
  const list = data.value.tenantTrend || []
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 10, right: 16, top: 24, bottom: 4, containLabel: true },
    xAxis: { type: 'category', data: list.map((t: any) => t.month), axisLabel: { color: '#8b91a8' }, axisLine: { lineStyle: { color: '#e3e6f0' } } },
    yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f0f1f7' } }, axisLabel: { color: '#8b91a8' } },
    series: [{ name: '新增租户', type: 'bar', barWidth: 24, data: list.map((t: any) => t.count || 0), itemStyle: { borderRadius: [6, 6, 0, 0], color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: '#8f7bff' }, { offset: 1, color: '#d7d0ff' }] } } }],
  }
})

const planOption = computed(() => {
  const list = data.value.planDistribution || []
  return {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, icon: 'circle', textStyle: { color: '#5a607a' } },
    series: [{ type: 'pie', radius: ['44%', '70%'], center: ['50%', '44%'], padAngle: 3, itemStyle: { borderRadius: 8 }, label: { show: false }, data: list.map((p: any) => ({ name: p.planName || '未分配', value: p.count || 0 })) }],
  }
})

async function load() {
  loading.value = true
  try {
    data.value = await http.get('/platform/dashboard')
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<style scoped lang="scss">
.unit {
  font-size: 16px;
  font-weight: 500;
  color: var(--gd-ink-3);
}
</style>
