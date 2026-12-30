<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">退款管理</h1>
        <p class="page-desc">退款申请审核，审批通过后按原支付渠道原路退回并自动冲回提成</p>
      </div>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="退款单号" clearable style="width: 190px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="审核状态" clearable style="width: 130px" @change="search">
          <el-option v-for="(v, k) in REFUND_STATUS" :key="k" :label="v.label" :value="k" />
        </el-select>
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" @change="search" />
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="退款单号" min-width="180">
          <template #default="{ row }">
            <div class="strong">{{ row.refundNo }}</div>
            <div class="muted small">{{ fmtDateTime(row.createdAt) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="关联订单" min-width="180">
          <template #default="{ row }">
            <div class="link" @click="router.push({ path: '/orders', query: { orderId: row.orderId } })">{{ row.orderNo }}</div>
            <div class="muted small">{{ row.customerName || '' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="退款金额" width="120"><template #default="{ row }"><span class="money">{{ money(row.amount) }}</span></template></el-table-column>
        <el-table-column label="类型" width="85">
          <template #default="{ row }">{{ row.refundType === 'FULL' ? '全额' : '部分' }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="退款原因" min-width="140" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="(REFUND_STATUS[row.status]?.type as any) || 'info'" effect="light" round>{{ REFUND_STATUS[row.status]?.label || row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="auditRemark" label="审核意见" min-width="120" show-overflow-tooltip />
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <template v-if="row.status === 'PENDING' && auth.hasPerm('refund:audit')">
              <el-button link type="success" @click="audit(row, true)">通过</el-button>
              <el-button link type="danger" @click="audit(row, false)">驳回</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>

    <el-drawer v-model="detailVisible" :title="`退款详情 · ${detail?.refund?.refundNo || ''}`" size="640px">
      <div v-if="detail" v-loading="detailLoading">
        <div class="brief">
          <div>
            <div class="strong" style="font-size: 16px">{{ detail.refund.refundNo }}</div>
            <div class="muted small">订单 {{ detail.order?.orderNo }} · {{ detail.order?.customerName }}</div>
          </div>
          <el-tag :type="(REFUND_STATUS[detail.refund.status]?.type as any) || 'info'" effect="light" round>{{ REFUND_STATUS[detail.refund.status]?.label || detail.refund.status }}</el-tag>
        </div>
        <div class="info-grid">
          <div><span class="muted small">退款金额</span><b class="money">{{ money(detail.refund.amount) }}</b></div>
          <div><span class="muted small">退款类型</span><b>{{ detail.refund.refundType === 'FULL' ? '全额退款' : '部分退款' }}</b></div>
          <div><span class="muted small">退款原因</span><b>{{ detail.refund.reason || '-' }}</b></div>
          <div><span class="muted small">申请时间</span><b>{{ fmtDateTime(detail.refund.createdAt) }}</b></div>
          <div><span class="muted small">审核时间</span><b>{{ fmtDateTime(detail.refund.auditedAt) }}</b></div>
          <div><span class="muted small">处理时间</span><b>{{ fmtDateTime(detail.refund.processedAt) }}</b></div>
        </div>
        <div v-if="detail.refund.auditRemark" class="form-tip" style="margin-bottom: 12px">审核意见：{{ detail.refund.auditRemark }}</div>

        <div class="panel-title">退款分摊（原路退回）</div>
        <el-table :data="detail.legs || []" size="small" stripe>
          <el-table-column label="渠道" width="110"><template #default="{ row }">{{ CHANNEL[row.channel] || row.channel }}</template></el-table-column>
          <el-table-column label="退款金额" width="120"><template #default="{ row }"><span class="money">{{ money(row.amount) }}</span></template></el-table-column>
          <el-table-column label="返还积分" width="100"><template #default="{ row }">{{ row.restoredPoints ?? '-' }}</template></el-table-column>
          <el-table-column prop="remark" label="说明" min-width="150" show-overflow-tooltip />
          <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
        </el-table>

        <div class="panel-title" style="margin-top: 16px">订单摘要</div>
        <el-table :data="detail.order?.items || []" size="small" stripe>
          <el-table-column prop="itemName" label="项目" min-width="140" />
          <el-table-column label="数量" width="70" prop="quantity" />
          <el-table-column label="实付" width="100"><template #default="{ row }">{{ money(row.actualAmount) }}</template></el-table-column>
          <el-table-column label="已退" width="100"><template #default="{ row }">{{ money(row.refundedAmount) }}</template></el-table-column>
        </el-table>

        <div v-if="detail.refund.status === 'PENDING' && auth.hasPerm('refund:audit')" class="actions">
          <el-button type="success" @click="audit(detail.refund, true)">审核通过并退款</el-button>
          <el-button type="danger" plain @click="audit(detail.refund, false)">驳回申请</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { CHANNEL, REFUND_STATUS, fmtDateTime, money } from '@/utils/format'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const loading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ keyword: '', status: '', orderId: null as number | null, page: 1, size: 10 })
const dateRange = ref<string[] | null>(null)

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)

async function load() {
  loading.value = true
  try {
    const params: any = { ...query }
    if (!params.orderId) delete params.orderId
    if (dateRange.value?.length === 2) {
      params.dateFrom = dateRange.value[0]
      params.dateTo = dateRange.value[1]
    }
    const res = await http.get('/refunds', params)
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
  query.orderId = null
  dateRange.value = null
  search()
}

async function openDetail(row: any) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    detail.value = await http.get(`/refunds/${row.id}`)
  } finally {
    detailLoading.value = false
  }
}

async function audit(row: any, approve: boolean) {
  let remark = ''
  try {
    const r = await ElMessageBox.prompt(
      approve ? `确认通过退款 ${money(row.amount)} 并立即执行原路退款？` : `确认驳回该退款申请？`,
      approve ? '通过退款' : '驳回退款',
      { inputPlaceholder: approve ? '审核备注（可选）' : '驳回原因', confirmButtonText: '确定', cancelButtonText: '取消', inputValue: approve ? '同意退款' : '' },
    )
    remark = r.value || ''
  } catch {
    return
  }
  try {
    await http.post(`/refunds/${row.id}/audit`, { approve, auditRemark: remark })
    ElMessage.success(approve ? '退款已完成' : '已驳回')
    load()
    if (detailVisible.value && detail.value?.refund?.id === row.id) openDetail(row)
  } catch {
    // ignore
  }
}

onMounted(() => {
  if (route.query.orderId) query.orderId = Number(route.query.orderId)
  load()
  if (route.query.id) openDetail({ id: Number(route.query.id) })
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
.brief {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px;
  border-radius: 12px;
  background: #f8f9fd;
  margin-bottom: 12px;
}
.info-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 14px;
  div {
    background: #f8f9fd;
    border-radius: 10px;
    padding: 8px 10px;
    display: flex;
    flex-direction: column;
    gap: 3px;
    font-size: 13px;
  }
}
.actions {
  display: flex;
  gap: 10px;
  margin-top: 16px;
}
</style>
