<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">收银开单</h1>
        <p class="page-desc">选择客户、添加服务/商品、指定服务员工，支持优惠券、积分、改价与混合支付</p>
      </div>
      <div class="toolbar" style="margin: 0">
        <el-button @click="router.push('/orders')">订单列表</el-button>
        <el-button @click="resetAll">清空重开</el-button>
      </div>
    </div>

    <div class="cashier-grid">
      <div class="cashier-main">
        <!-- 客户 -->
        <div class="page-card">
          <div class="panel-title">① 选择客户</div>
          <div v-if="!customer" class="cust-pick">
            <el-select v-model="pickedCustomerId" filterable remote :remote-method="searchCustomers" :loading="custLoading" placeholder="输入姓名 / 手机号搜索客户，或先去建档" style="width: 100%" @change="onPickCustomer">
              <el-option v-for="c in customers" :key="c.id" :label="`${c.name}（${c.phone}）`" :value="c.id" />
            </el-select>
            <div class="form-tip" style="margin-top: 8px">
              没有找到客户？<el-button link type="primary" @click="openQuickCustomer">快速建档</el-button>
            </div>
          </div>
          <div v-else class="cust-info">
            <div class="cust-avatar">{{ (customer.name || '?').slice(0, 1) }}</div>
            <div class="cust-main">
              <div class="cust-name">
                {{ customer.name }}
                <el-tag v-if="customer.levelName" size="small" round effect="light" :style="{ color: customer.levelColor, borderColor: customer.levelColor + '55' }">{{ customer.levelName }}</el-tag>
                <span class="muted small">{{ customer.phone }}</span>
              </div>
              <div class="cust-meta">
                <span>会员折扣 <b>{{ customer.levelDiscount ? customer.levelDiscount + ' 折' : '无' }}</b></span>
                <span>积分 <b>{{ customer.points || 0 }}</b></span>
                <span>累计消费 <b>{{ money(customer.totalConsumeAmount) }}</b></span>
                <span v-if="balanceTotal > 0">储值余额 <b class="money">{{ money(balanceTotal) }}</b></span>
              </div>
            </div>
            <div class="cust-ops">
              <el-button size="small" @click="changeCustomer">更换客户</el-button>
              <el-button size="small" @click="openQuickCard">开卡/充值</el-button>
            </div>
          </div>
          <div v-if="customer && customerCards.length" class="card-strip">
            <div v-for="c in customerCards" :key="c.id" class="mini-card" :class="{ times: c.cardType !== 'STORED_VALUE', disabled: c.status !== 'ACTIVE' }">
              <div class="mini-card-name">{{ c.cardName || CARD_TYPE[c.cardType] }}</div>
              <div class="mini-card-val">
                <template v-if="c.cardType === 'STORED_VALUE'">{{ money(c.balance) }}</template>
                <template v-else>剩 {{ c.remainingTimes ?? 0 }} 次</template>
              </div>
              <div class="mini-card-sub">{{ c.cardNo }} · {{ CARD_STATUS[c.status]?.label || c.status }}</div>
            </div>
          </div>
        </div>

        <!-- 添加项目 -->
        <div class="page-card">
          <div class="panel-title">② 添加服务 / 商品</div>
          <div class="add-bar">
            <el-radio-group v-model="addType">
              <el-radio-button value="SERVICE">服务项目</el-radio-button>
              <el-radio-button value="GOODS">商品零售</el-radio-button>
            </el-radio-group>
            <el-select v-model="addId" filterable :placeholder="addType === 'SERVICE' ? '选择服务项目' : '选择商品'" style="flex: 1; min-width: 200px">
              <template v-if="addType === 'SERVICE'">
                <el-option v-for="s in services" :key="s.id" :label="`${s.name} · ¥${s.standardPrice} / ${s.durationMinutes}分钟`" :value="s.id" />
              </template>
              <template v-else>
                <el-option v-for="p in products" :key="p.id" :label="`${p.name} · ¥${p.retailPrice}${p.stockQty != null ? ' · 库存 ' + p.stockQty : ''}`" :value="p.id" />
              </template>
            </el-select>
            <el-input-number v-if="addType === 'GOODS'" v-model="addQty" :min="1" :max="99" style="width: 100px" />
            <el-button type="primary" :icon="Plus" :disabled="!addId" @click="addItem">添加</el-button>
          </div>

          <el-table :data="cart" stripe size="small" class="cart-table">
            <el-table-column label="项目" min-width="190">
              <template #default="{ row }">
                <div class="strong">{{ row.name }}</div>
                <div class="muted small"><el-tag size="small" effect="plain" :type="row.itemType === 'SERVICE' ? 'primary' : 'warning'">{{ row.itemType === 'SERVICE' ? '服务' : '商品' }}</el-tag> 单价 {{ money(row.price) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="数量" width="120">
              <template #default="{ row }">
                <el-input-number v-model="row.quantity" :min="1" :max="99" size="small" controls-position="right" style="width: 90px" />
              </template>
            </el-table-column>
            <el-table-column label="服务员工" min-width="190">
              <template #default="{ row }">
                <div v-if="row.itemType === 'SERVICE'" class="staff-cell">
                  <el-select v-model="row.staffId" filterable clearable placeholder="选择员工" size="small" style="width: 130px">
                    <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
                  </el-select>
                  <el-input-number v-if="row.staffId" v-model="row.shareRatio" :min="0.1" :max="1" :step="0.1" :precision="2" size="small" controls-position="right" style="width: 84px" title="分成比例" />
                </div>
                <span v-else class="muted small">-</span>
              </template>
            </el-table-column>
            <el-table-column label="小计" width="110" align="right">
              <template #default="{ row }"><span class="money">{{ money(row.price * row.quantity) }}</span></template>
            </el-table-column>
            <el-table-column label="" width="60" align="center">
              <template #default="{ $index }"><el-button link type="danger" @click="cart.splice($index, 1)">删除</el-button></template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!cart.length" description="还没有添加任何项目" :image-size="64" />

          <div class="cart-total">
            <span class="muted">项目合计</span>
            <span class="money total-num">{{ money(cartTotal) }}</span>
          </div>
        </div>
      </div>

      <!-- 结算面板 -->
      <div class="cashier-side">
        <div class="page-card">
          <div class="panel-title">③ 优惠与结算</div>
          <div class="side-row">
            <span class="muted">商品/服务合计</span>
            <span>{{ money(cartTotal) }}</span>
          </div>
          <div class="side-row">
            <span class="muted">会员折扣（{{ customer?.levelDiscount ? customer.levelDiscount + ' 折' : '无' }}）</span>
            <span>-{{ money(memberDiscount) }}</span>
          </div>

          <div class="side-field">
            <label>优惠券</label>
            <el-select v-model="couponUserId" clearable placeholder="不使用优惠券" style="width: 100%" :disabled="!customer">
              <el-option v-for="c in availableCoupons" :key="c.id" :label="`${c.couponName}（${couponText(c)}）`" :value="c.id" />
            </el-select>
          </div>
          <div class="side-field">
            <label>使用积分 <span class="muted small">可用 {{ customer?.points || 0 }} 积分</span></label>
            <el-input-number v-model="pointsUsed" :min="0" :max="Number(customer?.points || 0)" :step="100" :disabled="!customer" style="width: 100%" />
          </div>
          <div v-if="auth.hasPerm('order:discount')" class="side-field">
            <label>手动优惠（改价）</label>
            <el-input-number v-model="discountAmount" :min="0" :max="Math.max(0, cartTotal - memberDiscount)" :precision="2" style="width: 100%" />
            <el-input v-if="discountAmount > 0" v-model="priceAdjustReason" placeholder="改价原因（必填）" style="margin-top: 6px" />
          </div>
          <div class="side-field">
            <label>备注</label>
            <el-input v-model="remark" placeholder="订单备注（可选）" />
          </div>

          <div class="estimate">
            <div class="estimate-row">
              <span>预计应付</span>
              <span class="money estimate-num">{{ money(estimatePayable) }}</span>
            </div>
            <div class="form-tip">优惠券与积分抵扣金额以提交结算后的订单为准。</div>
          </div>

          <div class="side-actions">
            <el-button :loading="submitting" @click="submitOrder(true)">挂单</el-button>
            <el-button type="primary" size="large" :loading="submitting" :disabled="!customer || !cart.length" @click="submitOrder(false)">
              {{ estimatePayable <= 0 ? '完成订单' : '去结算收款' }}
            </el-button>
          </div>
        </div>
      </div>
    </div>

    <!-- 快速建档 -->
    <el-dialog v-model="quickCustVisible" title="快速客户建档" width="460px" destroy-on-close>
      <el-form :model="quickCust" label-width="80px">
        <el-form-item label="姓名" required><el-input v-model="quickCust.name" /></el-form-item>
        <el-form-item label="手机号" required><el-input v-model="quickCust.phone" maxlength="11" /></el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="quickCust.gender">
            <el-radio-button value="FEMALE">女</el-radio-button>
            <el-radio-button value="MALE">男</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="quickCust.source" filterable allow-create style="width: 100%">
            <el-option v-for="s in ['自然到店', '老客推荐', '美团/点评', '小红书', '抖音', '微信推广', '其他']" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="quickCustVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingCust" @click="saveQuickCustomer">建档并选中</el-button>
      </template>
    </el-dialog>

    <!-- 快速开卡/充值 -->
    <el-dialog v-model="quickCardVisible" title="会员开卡 / 充值" width="480px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="客户"><el-input :model-value="customer?.name" disabled /></el-form-item>
        <el-form-item label="卡类型">
          <el-radio-group v-model="quickCardForm.cardType">
            <el-radio-button value="STORED_VALUE">储值卡</el-radio-button>
            <el-radio-button value="TIMES">次卡</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="卡名称"><el-input v-model="quickCardForm.cardName" :placeholder="CARD_TYPE[quickCardForm.cardType]" /></el-form-item>
        <template v-if="quickCardForm.cardType === 'STORED_VALUE'">
          <el-form-item label="充值金额"><el-input-number v-model="quickCardForm.amount" :min="0" :precision="2" :step="100" style="width: 100%" /></el-form-item>
          <el-form-item label="赠送金额"><el-input-number v-model="quickCardForm.giftAmount" :min="0" :precision="2" :step="50" style="width: 100%" /></el-form-item>
          <el-form-item label="支付方式">
            <el-radio-group v-model="quickCardForm.payChannel">
              <el-radio-button value="WECHAT">微信</el-radio-button>
              <el-radio-button value="ALIPAY">支付宝</el-radio-button>
              <el-radio-button value="CASH">现金</el-radio-button>
              <el-radio-button value="BANK_CARD">银行卡</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <div class="form-tip" style="margin-left: 90px">开卡后立即充值，充值金额为 0 时仅开卡。</div>
        </template>
        <template v-else>
          <el-form-item label="服务项目">
            <el-select v-model="quickCardForm.serviceId" filterable style="width: 100%">
              <el-option v-for="s in services" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="次数"><el-input-number v-model="quickCardForm.times" :min="1" :max="999" style="width: 100%" /></el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="quickCardVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingCard" @click="saveQuickCard">确认</el-button>
      </template>
    </el-dialog>

    <!-- 收款 -->
    <el-dialog v-model="payVisible" :title="`订单收款 · ${order?.orderNo || ''}`" width="720px" :close-on-click-modal="false" destroy-on-close>
      <div v-if="order" v-loading="payLoading">
        <div class="order-brief">
          <div class="brief-item"><span class="muted small">客户</span><b>{{ order.customerName }}</b></div>
          <div class="brief-item"><span class="muted small">原价</span><b>{{ money(order.totalAmount) }}</b></div>
          <div class="brief-item"><span class="muted small">优惠合计</span><b>-{{ money(totalDiscount) }}</b></div>
          <div class="brief-item"><span class="muted small">应付</span><b class="money">{{ money(order.receivableAmount) }}</b></div>
          <div class="brief-item"><span class="muted small">已收</span><b class="money">{{ money(order.paidAmount) }}</b></div>
          <div class="brief-item highlight"><span class="muted small">待收</span><b class="money">{{ money(remaining) }}</b></div>
        </div>

        <div v-if="orderItems.length" class="pay-items">
          <el-tag v-for="it in orderItems" :key="it.id" size="small" effect="plain" style="margin: 0 6px 6px 0">{{ it.itemName }} ×{{ it.quantity }} · {{ money(it.actualAmount) }}</el-tag>
        </div>

        <div class="panel-title" style="margin-top: 8px">支付方式（支持混合支付）</div>
        <div class="pay-parts">
          <div v-for="(p, i) in parts" :key="i" class="pay-part">
            <el-select v-model="p.channel" style="width: 130px" @change="onPartChannelChange(p)">
              <el-option v-for="(label, key) in CHANNELS" :key="key" :label="label" :value="key" />
            </el-select>
            <template v-if="p.channel === 'MEMBER_BALANCE'">
              <el-select v-model="p.cardId" placeholder="选择储值卡" style="flex: 1; min-width: 150px" @change="onBalanceCardChange(p)">
                <el-option v-for="c in balanceCards" :key="c.id" :label="`${c.cardName || '储值卡'} · 余额 ${money(c.balance)}`" :value="c.id" />
              </el-select>
            </template>
            <template v-else-if="p.channel === 'TIMES_CARD'">
              <el-select v-model="p.orderItemId" placeholder="选择核销项目" style="flex: 1; min-width: 150px" @change="onTimesItemChange(p)">
                <el-option v-for="it in timesEligibleItems(p)" :key="it.id" :label="`${it.itemName}（${money(it.actualAmount)}）`" :value="it.id" />
              </el-select>
              <el-select v-model="p.cardId" placeholder="选择次卡" style="flex: 1; min-width: 130px">
                <el-option v-for="c in timesCardsFor(p.orderItemId)" :key="c.id" :label="`${c.cardName || '次卡'} · 剩${c.remainingTimes ?? 0}次`" :value="c.id" />
              </el-select>
            </template>
            <template v-else-if="p.channel === 'WECHAT' || p.channel === 'ALIPAY' || p.channel === 'BANK_CARD'">
              <el-input v-model="p.channelTradeNo" placeholder="交易流水号（可选）" style="flex: 1; min-width: 130px" />
            </template>
            <template v-else>
              <el-input v-model="p.remark" placeholder="备注（可选）" style="flex: 1; min-width: 130px" />
            </template>
            <el-input-number v-model="p.amount" :min="0.01" :precision="2" :disabled="p.channel === 'TIMES_CARD'" :max="remaining + (Number(p.amount) || 0)" style="width: 130px" />
            <el-button link type="danger" :disabled="parts.length === 1" @click="parts.splice(i, 1)">删除</el-button>
          </div>
        </div>
        <div class="pay-tools">
          <el-button size="small" :icon="Plus" @click="addPart">添加支付方式</el-button>
          <el-button size="small" type="primary" plain :disabled="!balanceCards.length" @click="fillBalance">用会员余额支付剩余 {{ money(remaining) }}</el-button>
          <el-button size="small" plain @click="fillCash">现金支付剩余</el-button>
          <span class="muted small">本单合计已填 <b :class="partsTotal > remaining ? 'minus' : 'plus'">{{ money(partsTotal) }}</b> / 待收 {{ money(remaining) }}</span>
        </div>
      </div>
      <template #footer>
        <el-button @click="payVisible = false">稍后收款（保持待收款）</el-button>
        <el-button type="primary" size="large" :loading="paying" :disabled="!parts.length || partsTotal <= 0 || partsTotal > remaining" @click="submitPay">
          确认收款 {{ money(partsTotal) }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 票据 -->
    <el-dialog v-model="receiptVisible" title="收款成功" width="460px">
      <div v-if="receipt" class="receipt">
        <div class="receipt-title">GlowDesk 收银小票</div>
        <div class="receipt-sub">订单号 {{ receipt.order?.orderNo }}</div>
        <div class="receipt-line" v-for="it in receipt.items || []" :key="it.id">
          <span>{{ it.itemName }} ×{{ it.quantity }}</span>
          <span>{{ money(it.actualAmount) }}</span>
        </div>
        <div class="receipt-divider"></div>
        <div class="receipt-line"><span>原价合计</span><span>{{ money(receipt.order?.totalAmount) }}</span></div>
        <div v-if="Number(receipt.order?.memberDiscountAmount) > 0" class="receipt-line"><span>会员折扣</span><span>-{{ money(receipt.order?.memberDiscountAmount) }}</span></div>
        <div v-if="Number(receipt.order?.couponAmount) > 0" class="receipt-line"><span>优惠券</span><span>-{{ money(receipt.order?.couponAmount) }}</span></div>
        <div v-if="Number(receipt.order?.discountAmount) > 0" class="receipt-line"><span>手动优惠</span><span>-{{ money(receipt.order?.discountAmount) }}</span></div>
        <div v-if="Number(receipt.order?.pointsDeductAmount) > 0" class="receipt-line"><span>积分抵扣（{{ receipt.order?.pointsUsed }}分）</span><span>-{{ money(receipt.order?.pointsDeductAmount) }}</span></div>
        <div class="receipt-line total"><span>实收</span><span>{{ money(receipt.order?.paidAmount) }}</span></div>
        <div class="receipt-divider"></div>
        <div class="receipt-line" v-for="p in receipt.payments || []" :key="p.id">
          <span>{{ CHANNEL[p.channel] || p.channel }}<span v-if="p.direction === 'REFUND'" class="muted">（退款）</span></span>
          <span>{{ money(p.amount) }}</span>
        </div>
        <div class="receipt-line">
          <span>现金找零</span>
          <span>{{ money(changeAmount) }}</span>
        </div>
        <div class="receipt-foot">感谢惠顾，欢迎再次光临 ~</div>
      </div>
      <template #footer>
        <el-button @click="receiptVisible = false">关闭</el-button>
        <el-button type="primary" @click="printReceipt">打印小票</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { CARD_STATUS, CARD_TYPE, CHANNEL, money } from '@/utils/format'

const CHANNELS: Record<string, string> = {
  CASH: '现金',
  WECHAT: '微信',
  ALIPAY: '支付宝',
  BANK_CARD: '银行卡',
  MEMBER_BALANCE: '会员余额',
  TIMES_CARD: '次卡核销',
}

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const customers = ref<any[]>([])
const custLoading = ref(false)
const pickedCustomerId = ref<number | null>(null)
const customer = ref<any>(null)
const customerCards = ref<any[]>([])

const services = ref<any[]>([])
const products = ref<any[]>([])
const employees = ref<any[]>([])

const addType = ref<'SERVICE' | 'GOODS'>('SERVICE')
const addId = ref<number | null>(null)
const addQty = ref(1)
const cart = ref<any[]>([])

const availableCoupons = ref<any[]>([])
const couponUserId = ref<number | null>(null)
const pointsUsed = ref(0)
const discountAmount = ref(0)
const priceAdjustReason = ref('')
const remark = ref('')
const appointmentId = ref<number | null>(null)

const submitting = ref(false)
const payVisible = ref(false)
const payLoading = ref(false)
const paying = ref(false)
const order = ref<any>(null)
const orderItems = ref<any[]>([])
const parts = ref<any[]>([])
const payIdemKey = ref('')
const receiptVisible = ref(false)
const receipt = ref<any>(null)

const quickCustVisible = ref(false)
const savingCust = ref(false)
const quickCust = reactive<any>({})
const quickCardVisible = ref(false)
const savingCard = ref(false)
const quickCardForm = reactive<any>({})
const cardIdemKey = ref('')

const balanceTotal = computed(() => customerCards.value.filter((c) => c.cardType === 'STORED_VALUE' && c.status === 'ACTIVE').reduce((s, c) => s + Number(c.balance || 0), 0))
const cartTotal = computed(() => cart.value.reduce((s, it) => s + Number(it.price || 0) * Number(it.quantity || 1), 0))
const memberDiscount = computed(() => {
  const d = Number(customer.value?.levelDiscount || 100)
  if (!customer.value || d >= 100) return 0
  return Math.round(cartTotal.value * (100 - d)) / 100
})
const estimatePayable = computed(() => Math.max(0, Math.round((cartTotal.value - memberDiscount.value - Number(discountAmount.value || 0)) * 100) / 100))
const totalDiscount = computed(() => {
  const o = order.value || {}
  return Number(o.memberDiscountAmount || 0) + Number(o.couponAmount || 0) + Number(o.discountAmount || 0) + Number(o.pointsDeductAmount || 0)
})
const remaining = computed(() => Math.max(0, Math.round((Number(order.value?.receivableAmount || 0) - Number(order.value?.paidAmount || 0)) * 100) / 100))
const partsTotal = computed(() => Math.round(parts.value.reduce((s, p) => s + Number(p.amount || 0), 0) * 100) / 100)
const balanceCards = computed(() => customerCards.value.filter((c) => c.cardType === 'STORED_VALUE' && c.status === 'ACTIVE' && Number(c.balance || 0) > 0))
const changeAmount = computed(() => {
  const cashPaid = (receipt.value?.payments || []).filter((p: any) => p.channel === 'CASH' && p.direction !== 'REFUND').reduce((s: number, p: any) => s + Number(p.amount || 0), 0)
  return Number(cashReceived.value || 0) > cashPaid ? Number(cashReceived.value) - cashPaid : 0
})
const cashReceived = ref(0)

function couponText(c: any) {
  if (c.couponType === 'DISCOUNT') return `${Number(c.discountRate) / 10}折`
  const pre = Number(c.thresholdAmount) > 0 ? `满${c.thresholdAmount}` : '无门槛'
  return `${pre}减${c.reduceAmount}`
}
function idemKey(prefix: string) {
  return prefix + '-' + Date.now() + '-' + Math.random().toString(36).slice(2, 8)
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
async function onPickCustomer(id: number) {
  const c = customers.value.find((x) => x.id === id)
  if (!c) return
  await loadCustomer({ id })
}
async function loadCustomer(row: any) {
  try {
    const detail = await http.get(`/crm/customers/${row.id}`)
    customer.value = detail?.customer || row
  } catch {
    customer.value = row
  }
  pickedCustomerId.value = customer.value?.id || null
  pointsUsed.value = 0
  couponUserId.value = null
  await Promise.all([loadCustomerCards(), loadAvailableCoupons()])
}
async function loadCustomerCards() {
  if (!customer.value) return
  try {
    customerCards.value = (await http.get(`/member/customers/${customer.value.id}/cards`)) || []
  } catch {
    customerCards.value = []
  }
}
async function loadAvailableCoupons() {
  if (!customer.value) return
  try {
    availableCoupons.value = (await http.get('/marketing/coupons/available', { customerId: customer.value.id })) || []
  } catch {
    availableCoupons.value = []
  }
}
function changeCustomer() {
  customer.value = null
  customerCards.value = []
  availableCoupons.value = []
  pickedCustomerId.value = null
}

function openQuickCustomer() {
  Object.assign(quickCust, { name: '', phone: '', gender: 'FEMALE', source: '自然到店' })
  quickCustVisible.value = true
}
async function saveQuickCustomer() {
  if (!quickCust.name || !quickCust.phone) return ElMessage.warning('请填写姓名与手机号')
  savingCust.value = true
  try {
    const res = await http.post('/crm/customers', { ...quickCust, storeId: auth.currentStoreId || null })
    const created = res?.customer || res
    ElMessage.success('建档成功')
    quickCustVisible.value = false
    customers.value = [created, ...customers.value]
    await loadCustomer(created)
  } finally {
    savingCust.value = false
  }
}
function openQuickCard() {
  Object.assign(quickCardForm, { cardType: 'STORED_VALUE', cardName: '', amount: 1000, giftAmount: 0, payChannel: 'WECHAT', serviceId: services.value[0]?.id || null, times: 10, remark: '' })
  cardIdemKey.value = idemKey('card')
  quickCardVisible.value = true
}
async function saveQuickCard() {
  if (!customer.value) return
  savingCard.value = true
  try {
    const base: any = { customerId: customer.value.id, cardType: quickCardForm.cardType, cardName: quickCardForm.cardName || undefined, storeId: auth.currentStoreId || null }
    if (quickCardForm.cardType === 'TIMES') {
      if (!quickCardForm.serviceId) return ElMessage.warning('请选择服务项目')
      base.items = [{ serviceId: quickCardForm.serviceId, times: quickCardForm.times }]
    }
    const opened = await http.post('/member/cards', base)
    const card = opened?.card || opened
    if (quickCardForm.cardType === 'STORED_VALUE' && Number(quickCardForm.amount) > 0) {
      await http.post(`/member/cards/${card.id}/recharge`, {
        amount: quickCardForm.amount,
        giftAmount: quickCardForm.giftAmount || 0,
        payChannel: quickCardForm.payChannel,
        idempotentKey: cardIdemKey.value,
        remark: quickCardForm.remark || '收银台充值',
      })
    }
    ElMessage.success(quickCardForm.cardType === 'STORED_VALUE' && Number(quickCardForm.amount) > 0 ? '开卡并充值成功' : '开卡成功')
    quickCardVisible.value = false
    await Promise.all([loadCustomerCards(), loadCustomer(customer.value)])
  } finally {
    savingCard.value = false
  }
}

function addItem() {
  if (!addId.value) return
  if (addType.value === 'SERVICE') {
    const s = services.value.find((x) => x.id === addId.value)
    if (!s) return
    cart.value.push({ itemType: 'SERVICE', itemId: s.id, name: s.name, price: Number(s.standardPrice || 0), quantity: 1, staffId: null, shareRatio: 1 })
  } else {
    const p = products.value.find((x) => x.id === addId.value)
    if (!p) return
    cart.value.push({ itemType: 'GOODS', itemId: p.id, name: p.name, price: Number(p.retailPrice || 0), quantity: addQty.value || 1, staffId: null, shareRatio: 1 })
  }
  addId.value = null
  addQty.value = 1
}

async function submitOrder(hold: boolean) {
  if (!customer.value) return ElMessage.warning('请先选择客户')
  if (!cart.value.length) return ElMessage.warning('请添加订单项目')
  if (discountAmount.value > 0 && !priceAdjustReason.value.trim()) return ElMessage.warning('改价需填写改价原因')
  if (cart.value.some((it) => it.itemType === 'SERVICE' && !it.staffId)) {
    // 服务项目未选员工时给出提示但不强制（允许后续补录），仅提醒一次
    ElMessage.warning('部分服务项目尚未选择服务员工，业绩与提成将无法归属')
  }
  submitting.value = true
  try {
    const body: any = {
      customerId: customer.value.id,
      storeId: auth.currentStoreId || null,
      appointmentId: appointmentId.value || undefined,
      couponUserId: couponUserId.value || undefined,
      pointsUsed: Number(pointsUsed.value || 0),
      discountAmount: auth.hasPerm('order:discount') ? Number(discountAmount.value || 0) : 0,
      priceAdjustReason: discountAmount.value > 0 ? priceAdjustReason.value : undefined,
      remark: remark.value || undefined,
      hold,
      items: cart.value.map((it) => ({
        itemType: it.itemType,
        itemId: it.itemId,
        quantity: Number(it.quantity || 1),
        staffs: it.itemType === 'SERVICE' && it.staffId ? [{ employeeId: it.staffId, shareRatio: Number(it.shareRatio || 1) }] : [],
      })),
    }
    const res = await http.post('/orders', body)
    const created = res?.order
    if (hold) {
      ElMessage.success(`挂单成功，订单号 ${created?.orderNo || ''}`)
      resetAll()
      return
    }
    if (created?.status === 'PAID') {
      // 0 元订单直接完成
      receipt.value = res
      cashReceived.value = 0
      receiptVisible.value = true
      resetAll(true)
      return
    }
    await openPay(res)
  } catch {
    // 错误信息已由拦截器提示
  } finally {
    submitting.value = false
  }
}

function openPay(res: any) {
  order.value = res.order
  orderItems.value = res.items || []
  payIdemKey.value = idemKey('pay')
  parts.value = []
  const rem = remaining.value
  const hasBalance = balanceCards.value.length > 0
  if (hasBalance && Number(customerCards.value.reduce((s, c) => s + (c.cardType === 'STORED_VALUE' ? Number(c.balance || 0) : 0), 0)) >= rem) {
    const card = pickBestBalanceCard(rem)
    parts.value.push({ channel: 'MEMBER_BALANCE', amount: rem, cardId: card?.id || null, orderItemId: null, channelTradeNo: '', remark: '' })
  } else {
    parts.value.push({ channel: 'CASH', amount: rem, cardId: null, orderItemId: null, channelTradeNo: '', remark: '' })
  }
  payVisible.value = true
}
function pickBestBalanceCard(amount: number) {
  return [...balanceCards.value].sort((a, b) => Number(b.balance) - Number(a.balance)).find((c) => Number(c.balance) >= amount) || balanceCards.value[0]
}
function addPart() {
  parts.value.push({ channel: 'CASH', amount: Math.max(0.01, remaining.value - partsTotal.value), cardId: null, orderItemId: null, channelTradeNo: '', remark: '' })
}
function fillCash() {
  parts.value = [{ channel: 'CASH', amount: remaining.value, cardId: null, orderItemId: null, channelTradeNo: '', remark: '' }]
}
function fillBalance() {
  if (!balanceCards.value.length) return
  parts.value = [{ channel: 'MEMBER_BALANCE', amount: remaining.value, cardId: pickBestBalanceCard(remaining.value)?.id || null, orderItemId: null, channelTradeNo: '', remark: '' }]
}
function onPartChannelChange(p: any) {
  p.cardId = null
  p.orderItemId = null
  p.channelTradeNo = ''
  p.remark = ''
}
function onBalanceCardChange(p: any) {
  const card = balanceCards.value.find((c) => c.id === p.cardId)
  if (card && Number(card.balance) < Number(p.amount)) p.amount = Number(card.balance)
}
function timesEligibleItems(p: any) {
  const used = new Set(parts.value.filter((x) => x !== p && x.channel === 'TIMES_CARD' && x.orderItemId).map((x) => x.orderItemId))
  return orderItems.value.filter((it) => it.itemType === 'SERVICE' && !used.has(it.id) && Number(it.actualAmount) > 0)
}
function onTimesItemChange(p: any) {
  const it = orderItems.value.find((x) => x.id === p.orderItemId)
  if (it) {
    p.amount = Number(it.actualAmount)
    const cards = timesCardsFor(p.orderItemId)
    if (cards.length) p.cardId = cards[0].id
  }
}
function timesCardsFor(orderItemId: number | null) {
  const it = orderItems.value.find((x) => x.id === orderItemId)
  if (!it) return []
  return customerCards.value.filter((c) => c.cardType === 'TIMES' && c.status === 'ACTIVE' && (c.items || []).some((ci: any) => ci.serviceId === it.itemId && Number(ci.totalTimes || 0) - Number(ci.usedTimes || 0) > 0))
}

async function submitPay() {
  if (!order.value) return
  if (partsTotal.value <= 0) return ElMessage.warning('请输入支付金额')
  if (partsTotal.value > remaining.value) return ElMessage.warning('支付合计超过待收金额')
  for (const p of parts.value) {
    if (p.channel === 'MEMBER_BALANCE' && !p.cardId) return ElMessage.warning('请选择会员储值卡')
    if (p.channel === 'TIMES_CARD' && (!p.cardId || !p.orderItemId)) return ElMessage.warning('次卡核销请选择项目与次卡')
  }
  paying.value = true
  try {
    const res = await http.post(`/orders/${order.value.id}/pay`, {
      idempotentKey: payIdemKey.value,
      parts: parts.value.map((p) => ({
        channel: p.channel,
        amount: Number(p.amount),
        cardId: p.cardId || undefined,
        orderItemId: p.orderItemId || undefined,
        channelTradeNo: p.channelTradeNo || undefined,
        remark: p.remark || undefined,
      })),
    })
    if (res.fullyPaid) {
      payVisible.value = false
      receipt.value = res
      cashReceived.value = Number(parts.value.filter((p) => p.channel === 'CASH').reduce((s, p) => s + Number(p.amount), 0))
      receiptVisible.value = true
      resetAll(true)
      ElMessage.success('收款成功')
    } else {
      ElMessage.success(`本次收款 ${money(res.paidNow)}，订单尚未收齐`)
      order.value = res.order
      orderItems.value = res.items || []
      payIdemKey.value = idemKey('pay')
      parts.value = []
      addPart()
      loadCustomerCards()
    }
  } catch {
    // 错误由拦截器提示
  } finally {
    paying.value = false
  }
}

function printReceipt() {
  window.print()
}

function resetAll(keepReceipt = false) {
  cart.value = []
  addId.value = null
  addQty.value = 1
  couponUserId.value = null
  pointsUsed.value = 0
  discountAmount.value = 0
  priceAdjustReason.value = ''
  remark.value = ''
  appointmentId.value = null
  order.value = null
  orderItems.value = []
  parts.value = []
  if (!keepReceipt) {
    customer.value = null
    customerCards.value = []
    availableCoupons.value = []
    pickedCustomerId.value = null
  } else {
    // 收款完成后仍可继续为该客户开下一单，刷新客户余额/积分
    if (customer.value) loadCustomer(customer.value)
  }
  // 清理路由查询，避免下次刷新重复带入
  if (route.query.customerId || route.query.appointmentId) {
    router.replace({ path: '/cashier' })
  }
}

onMounted(async () => {
  searchCustomers('')
  try {
    const [sv, pd, emp] = await Promise.all([
      http.get('/services/options').catch(() => []),
      http.get('/inventory/products/options', { storeId: auth.currentStoreId || undefined }).catch(() => []),
      http.get('/employees/options', { storeId: auth.currentStoreId || undefined }).catch(() => []),
    ])
    services.value = Array.isArray(sv) ? sv : sv?.records || []
    products.value = Array.isArray(pd) ? pd : pd?.records || []
    employees.value = Array.isArray(emp) ? emp : emp?.records || []
  } catch {
    // ignore
  }
  if (route.query.appointmentId) appointmentId.value = Number(route.query.appointmentId)
  if (route.query.customerId) {
    const cid = Number(route.query.customerId)
    pickedCustomerId.value = cid
    await loadCustomer({ id: cid })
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
.cashier-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
  align-items: start;
}
.cashier-main {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}
.cashier-side {
  position: sticky;
  top: 12px;
}
.cust-pick {
  max-width: 420px;
}
.cust-info {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.cust-avatar {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  background: linear-gradient(135deg, #6d5efc, #f26b9a);
  color: #fff;
  font-weight: 700;
  font-size: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.cust-main {
  flex: 1;
  min-width: 200px;
}
.cust-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 700;
  font-size: 15px;
  flex-wrap: wrap;
}
.cust-meta {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--gd-ink-2);
  margin-top: 4px;
}
.cust-ops {
  display: flex;
  gap: 6px;
}
.card-strip {
  display: flex;
  gap: 10px;
  margin-top: 14px;
  overflow-x: auto;
  padding-bottom: 2px;
}
.mini-card {
  min-width: 150px;
  padding: 10px 12px;
  border-radius: 12px;
  color: #fff;
  background: linear-gradient(135deg, #6d5efc, #8f7bff);
  flex-shrink: 0;
  &.times {
    background: linear-gradient(135deg, #f6a723, #f8c46b);
  }
  &.disabled {
    opacity: 0.45;
  }
}
.mini-card-name {
  font-size: 12px;
  opacity: 0.9;
}
.mini-card-val {
  font-size: 17px;
  font-weight: 700;
  margin: 2px 0;
}
.mini-card-sub {
  font-size: 11px;
  opacity: 0.85;
}
.add-bar {
  display: flex;
  gap: 10px;
  align-items: center;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.cart-table {
  margin-bottom: 6px;
}
.staff-cell {
  display: flex;
  gap: 6px;
  align-items: center;
}
.cart-total {
  display: flex;
  justify-content: flex-end;
  align-items: baseline;
  gap: 12px;
  margin-top: 8px;
  .total-num {
    font-size: 20px;
    color: var(--gd-primary-dark);
  }
}
.side-row {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  margin-bottom: 8px;
}
.side-field {
  margin-top: 12px;
  label {
    display: block;
    font-size: 12px;
    color: var(--gd-ink-2);
    margin-bottom: 5px;
  }
}
.estimate {
  margin-top: 14px;
  padding: 12px;
  border-radius: 12px;
  background: #f8f7ff;
}
.estimate-row {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-bottom: 4px;
}
.estimate-num {
  font-size: 22px;
  color: var(--gd-primary-dark);
}
.side-actions {
  display: flex;
  gap: 10px;
  margin-top: 14px;
  .el-button {
    flex: 1;
  }
}
.order-brief {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 8px;
  margin-bottom: 12px;
}
.brief-item {
  background: #f8f9fd;
  border-radius: 10px;
  padding: 8px 10px;
  display: flex;
  flex-direction: column;
  gap: 3px;
  &.highlight {
    background: #efedff;
    b {
      color: var(--gd-primary-dark);
    }
  }
}
.pay-items {
  margin-bottom: 8px;
}
.pay-parts {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.pay-part {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 8px;
  border-radius: 10px;
  background: #fafafe;
}
.pay-tools {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 10px;
}
.receipt {
  border: 1px dashed #d5d8e6;
  border-radius: 12px;
  padding: 16px;
  font-size: 13px;
  background: #fff;
}
.receipt-title {
  text-align: center;
  font-weight: 700;
  font-size: 16px;
  letter-spacing: 1px;
}
.receipt-sub {
  text-align: center;
  color: var(--gd-ink-3);
  font-size: 12px;
  margin: 4px 0 12px;
}
.receipt-line {
  display: flex;
  justify-content: space-between;
  padding: 3px 0;
  &.total {
    font-weight: 700;
    font-size: 15px;
    margin-top: 4px;
    color: var(--gd-primary-dark);
  }
}
.receipt-divider {
  border-top: 1px dashed #d5d8e6;
  margin: 8px 0;
}
.receipt-foot {
  text-align: center;
  color: var(--gd-ink-3);
  font-size: 12px;
  margin-top: 12px;
}
.plus {
  color: var(--gd-mint);
}
.minus {
  color: var(--gd-rose);
}
@media (max-width: 1100px) {
  .cashier-grid {
    grid-template-columns: 1fr;
  }
  .cashier-side {
    position: static;
  }
  .order-brief {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
