<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">订单管理</h1>
        <p class="page-desc">查询订单、释放挂单、取消订单、查看支付流水与发起退款</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="router.push('/cashier')">收银开单</el-button>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="订单号 / 客户姓名 / 手机号" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="订单状态" clearable style="width: 130px" @change="search">
          <el-option v-for="(v, k) in ORDER_STATUS" :key="k" :label="v.label" :value="k" />
        </el-select>
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" @change="search" />
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="订单号" min-width="190">
          <template #default="{ row }">
            <div class="strong link" @click="openDetail(row.id)">{{ row.orderNo }}</div>
            <div class="muted small">{{ fmtDateTime(row.createdAt) }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="customerName" label="客户" min-width="100" />
        <el-table-column label="原价 / 优惠" min-width="130">
          <template #default="{ row }">
            <div>{{ money(row.totalAmount) }}</div>
            <div class="muted small">优惠 {{ money(Number(row.memberDiscountAmount || 0) + Number(row.couponAmount || 0) + Number(row.discountAmount || 0) + Number(row.pointsDeductAmount || 0)) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="实收" width="120">
          <template #default="{ row }">
            <div class="money">{{ money(row.paidAmount) }}</div>
            <div v-if="Number(row.refundedAmount) > 0" class="muted small">已退 {{ money(row.refundedAmount) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="(ORDER_STATUS[row.status]?.type as any) || 'info'" effect="light" round>{{ ORDER_STATUS[row.status]?.label || row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row.id)">详情</el-button>
            <template v-if="row.status === 'HOLD'">
              <el-button v-if="auth.hasPerm('order:cashier')" link type="success" @click="release(row)">释放挂单</el-button>
              <el-button v-if="auth.hasPerm('order:cashier')" link type="danger" @click="cancel(row)">取消</el-button>
            </template>
            <template v-if="row.status === 'UNPAID'">
              <el-button v-if="auth.hasPerm('order:cashier')" link type="primary" @click="goPay(row)">收款</el-button>
              <el-button v-if="auth.hasPerm('order:cashier')" link type="danger" @click="cancel(row)">取消</el-button>
            </template>
            <el-button v-if="canRefund(row) && auth.hasPerm('refund:apply')" link type="warning" @click="openRefund(row)">申请退款</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" :title="`订单详情 · ${detail?.order?.orderNo || ''}`" size="720px">
      <div v-if="detail" v-loading="detailLoading">
        <div class="order-head">
          <div>
            <div class="order-no">{{ detail.order.orderNo }}</div>
            <div class="muted small">{{ detail.order.customerName }} · {{ fmtDateTime(detail.order.createdAt) }} · {{ detail.order.remark || '无备注' }}</div>
          </div>
          <el-tag :type="(ORDER_STATUS[detail.order.status]?.type as any) || 'info'" effect="light" round size="large">{{ ORDER_STATUS[detail.order.status]?.label || detail.order.status }}</el-tag>
        </div>

        <div class="amount-grid">
          <div><span class="muted small">原价合计</span><b>{{ money(detail.order.totalAmount) }}</b></div>
          <div><span class="muted small">会员折扣</span><b>-{{ money(detail.order.memberDiscountAmount) }}</b></div>
          <div><span class="muted small">优惠券</span><b>-{{ money(detail.order.couponAmount) }}</b></div>
          <div><span class="muted small">手动优惠</span><b>-{{ money(detail.order.discountAmount) }}</b></div>
          <div><span class="muted small">积分抵扣（{{ detail.order.pointsUsed || 0 }} 分）</span><b>-{{ money(detail.order.pointsDeductAmount) }}</b></div>
          <div><span class="muted small">应收</span><b class="money">{{ money(detail.order.receivableAmount) }}</b></div>
          <div><span class="muted small">实收</span><b class="money">{{ money(detail.order.paidAmount) }}</b></div>
          <div><span class="muted small">已退款</span><b>{{ money(detail.order.refundedAmount) }}</b></div>
        </div>
        <div v-if="detail.order.priceAdjustReason" class="form-tip" style="margin-bottom: 10px">改价原因：{{ detail.order.priceAdjustReason }}</div>

        <div class="drawer-actions">
          <template v-if="detail.order.status === 'HOLD' && auth.hasPerm('order:cashier')">
            <el-button type="success" @click="release(detail.order)">释放挂单</el-button>
            <el-button type="danger" plain @click="cancel(detail.order)">取消订单</el-button>
          </template>
          <template v-if="detail.order.status === 'UNPAID' && auth.hasPerm('order:cashier')">
            <el-button type="primary" @click="goPay(detail.order)">去收款</el-button>
            <el-button type="danger" plain @click="cancel(detail.order)">取消订单</el-button>
          </template>
          <el-button v-if="canRefund(detail.order) && auth.hasPerm('refund:apply')" type="warning" plain @click="openRefund(detail.order)">申请退款</el-button>
          <el-button @click="router.push({ path: '/refunds', query: { orderId: detail.order.id } })">查看退款单</el-button>
        </div>

        <div class="panel-title">订单项目</div>
        <el-table :data="detail.items || []" size="small" stripe>
          <el-table-column label="项目" min-width="160">
            <template #default="{ row }">
              <span class="strong">{{ row.itemName }}</span>
              <el-tag size="small" effect="plain" style="margin-left: 6px">{{ row.itemType === 'SERVICE' ? '服务' : '商品' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="单价 × 数量" width="130">
            <template #default="{ row }">{{ money(row.price) }} × {{ row.quantity }}</template>
          </el-table-column>
          <el-table-column label="优惠" width="90"><template #default="{ row }">-{{ money(row.discountAmount) }}</template></el-table-column>
          <el-table-column label="实付" width="100"><template #default="{ row }"><span class="money">{{ money(row.actualAmount) }}</span></template></el-table-column>
          <el-table-column label="服务员工" min-width="130">
            <template #default="{ row }">
              <span v-for="s in row.staffs || []" :key="s.employeeId" class="muted small">{{ s.employeeName }}（{{ Math.round(Number(s.shareRatio) * 100) }}%） </span>
              <span v-if="!(row.staffs || []).length" class="muted">-</span>
            </template>
          </el-table-column>
        </el-table>

        <div class="panel-title" style="margin-top: 16px">支付流水</div>
        <el-table :data="detail.payments || []" size="small" stripe>
          <el-table-column prop="payNo" label="支付单号" min-width="150" />
          <el-table-column label="方向" width="80">
            <template #default="{ row }"><el-tag size="small" :type="row.direction === 'REFUND' ? 'danger' : 'success'" effect="light">{{ row.direction === 'REFUND' ? '退款' : '支付' }}</el-tag></template>
          </el-table-column>
          <el-table-column label="渠道" width="100"><template #default="{ row }">{{ CHANNEL[row.channel] || row.channel }}</template></el-table-column>
          <el-table-column label="金额" width="110"><template #default="{ row }"><span :class="row.direction === 'REFUND' ? 'minus' : 'money'">{{ row.direction === 'REFUND' ? '-' : '' }}{{ money(row.amount) }}</span></template></el-table-column>
          <el-table-column prop="remark" label="备注" min-width="110" />
          <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.paidAt || row.createdAt) }}</template></el-table-column>
        </el-table>

        <template v-if="(detail.refunds || []).length">
          <div class="panel-title" style="margin-top: 16px">退款记录</div>
          <el-table :data="detail.refunds" size="small" stripe>
            <el-table-column prop="refundNo" label="退款单号" min-width="150" />
            <el-table-column label="金额" width="100"><template #default="{ row }">{{ money(row.amount) }}</template></el-table-column>
            <el-table-column label="类型" width="90"><template #default="{ row }">{{ row.refundType === 'FULL' ? '全额' : '部分' }}</template></el-table-column>
            <el-table-column label="状态" width="95">
              <template #default="{ row }"><el-tag size="small" :type="(REFUND_STATUS[row.status]?.type as any) || 'info'" effect="light" round>{{ REFUND_STATUS[row.status]?.label || row.status }}</el-tag></template>
            </el-table-column>
            <el-table-column prop="reason" label="原因" min-width="120" />
            <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
          </el-table>
        </template>

        <template v-if="(detail.commissions || []).length">
          <div class="panel-title" style="margin-top: 16px">提成明细</div>
          <el-table :data="detail.commissions" size="small" stripe>
            <el-table-column prop="employeeName" label="员工" width="100" />
            <el-table-column label="计提基数" width="120"><template #default="{ row }">{{ money(row.baseAmount) }}</template></el-table-column>
            <el-table-column label="提成" width="110"><template #default="{ row }"><span class="money">{{ money(row.commissionAmount) }}</span></template></el-table-column>
            <el-table-column prop="ruleName" label="规则" min-width="120" />
          </el-table>
        </template>
      </div>
    </el-drawer>

    <!-- 申请退款 -->
    <el-dialog v-model="refundVisible" :title="`申请退款 · ${refundTarget?.orderNo || ''}`" width="480px" destroy-on-close>
      <div v-if="refundTarget" class="brief">
        <span>实收 <b class="money">{{ money(refundTarget.paidAmount) }}</b></span>
        <span class="muted">已退 {{ money(refundTarget.refundedAmount) }} · 可退 <b>{{ money(refundable) }}</b></span>
      </div>
      <el-form :model="refundForm" label-width="90px">
        <el-form-item label="退款类型">
          <el-radio-group v-model="refundForm.refundType">
            <el-radio-button value="FULL">全额退款</el-radio-button>
            <el-radio-button value="PARTIAL">部分退款</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="退款金额" required>
          <el-input-number v-model="refundForm.amount" :min="0.01" :max="refundable" :precision="2" :disabled="refundForm.refundType === 'FULL'" style="width: 100%" />
        </el-form-item>
        <el-form-item label="退款原因"><el-input v-model="refundForm.reason" type="textarea" :rows="2" placeholder="如：客户不满意 / 项目取消" /></el-form-item>
        <div class="form-tip">提交后需财务/管理员审核通过才会执行退款；退款按原支付渠道原路退回，会员余额按比例退回，次卡整笔返还次数。</div>
      </el-form>
      <template #footer>
        <el-button @click="refundVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRefund">提交退款申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { CHANNEL, ORDER_STATUS, REFUND_STATUS, fmtDateTime, money } from '@/utils/format'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ keyword: '', status: '', page: 1, size: 10 })
const dateRange = ref<string[] | null>(null)

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)

const refundVisible = ref(false)
const refundTarget = ref<any>(null)
const refundForm = reactive<any>({ refundType: 'FULL', amount: 0, reason: '', idempotentKey: '' })
const refundable = computed(() => refundTarget.value ? Math.max(0, Math.round((Number(refundTarget.value.paidAmount || 0) - Number(refundTarget.value.refundedAmount || 0)) * 100) / 100) : 0)

function canRefund(row: any) {
  const paid = Number(row.paidAmount || 0)
  const refunded = Number(row.refundedAmount || 0)
  return (row.status === 'PAID' || row.status === 'PARTIAL_REFUNDED') && paid - refunded > 0
}

async function load() {
  loading.value = true
  try {
    const params: any = { ...query }
    if (dateRange.value?.length === 2) {
      params.dateFrom = dateRange.value[0]
      params.dateTo = dateRange.value[1]
    }
    const res = await http.get('/orders', params)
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
  dateRange.value = null
  search()
}

async function openDetail(id: number) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    detail.value = await http.get(`/orders/${id}`)
  } finally {
    detailLoading.value = false
  }
}
async function release(row: any) {
  try {
    await http.post(`/orders/${row.id}/release`)
    ElMessage.success('挂单已释放，可继续收款')
    load()
    if (detailVisible.value && detail.value?.order?.id === row.id) openDetail(row.id)
  } catch {
    // ignore
  }
}
async function cancel(row: any) {
  try {
    await ElMessageBox.confirm(`确定取消订单 ${row.orderNo}？取消后不可恢复。`, '取消订单', { type: 'warning' })
    await http.post(`/orders/${row.id}/cancel`)
    ElMessage.success('订单已取消')
    detailVisible.value = false
    load()
  } catch {
    // ignore
  }
}
function goPay(row: any) {
  if (row.status === 'HOLD') {
    ElMessage.info('挂单需先在订单列表释放后收款')
    return
  }
  router.push({ path: '/cashier', query: { customerId: row.customerId } })
}

function openRefund(row: any) {
  refundTarget.value = row
  Object.assign(refundForm, {
    refundType: 'FULL',
    amount: Math.max(0, Math.round((Number(row.paidAmount || 0) - Number(row.refundedAmount || 0)) * 100) / 100),
    reason: '',
    idempotentKey: 'ui-rf-' + Date.now() + '-' + Math.random().toString(36).slice(2, 8),
  })
  refundVisible.value = true
}
async function submitRefund() {
  const amount = refundForm.refundType === 'FULL' ? refundable.value : Number(refundForm.amount)
  if (!amount || amount <= 0) return ElMessage.warning('请输入退款金额')
  if (amount > refundable.value) return ElMessage.warning('退款金额不能超过可退金额')
  saving.value = true
  try {
    await http.post(`/refunds/apply?orderId=${refundTarget.value.id}`, {
      amount,
      refundType: refundForm.refundType,
      reason: refundForm.reason || undefined,
      idempotentKey: refundForm.idempotentKey,
    })
    ElMessage.success('退款申请已提交，等待审核')
    refundVisible.value = false
    load()
    if (detailVisible.value && detail.value?.order?.id === refundTarget.value.id) openDetail(refundTarget.value.id)
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  load()
  if (route.query.orderId) openDetail(Number(route.query.orderId))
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
.order-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}
.order-no {
  font-size: 17px;
  font-weight: 700;
}
.amount-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 12px;
  div {
    background: #f8f9fd;
    border-radius: 10px;
    padding: 8px 10px;
    display: flex;
    flex-direction: column;
    gap: 3px;
  }
}
.drawer-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.brief {
  display: flex;
  justify-content: space-between;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8f9fd;
  margin-bottom: 14px;
  font-size: 13px;
}
.minus {
  color: var(--gd-rose);
  font-weight: 600;
}
</style>
