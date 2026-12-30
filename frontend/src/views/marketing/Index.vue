<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">营销管理</h1>
        <p class="page-desc">优惠券发放、储值满赠等营销活动与规则配置</p>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="优惠券" name="coupons" />
        <el-tab-pane label="营销活动" name="activities" />
      </el-tabs>

      <!-- 优惠券 -->
      <template v-if="tab === 'coupons'">
        <div class="toolbar">
          <el-input v-model="cq.keyword" placeholder="优惠券名称" clearable style="width: 200px" @keyup.enter="searchCoupons" />
          <el-select v-model="cq.couponType" placeholder="类型" clearable style="width: 130px" @change="searchCoupons">
            <el-option v-for="(label, key) in COUPON_TYPES" :key="key" :label="label" :value="key" />
          </el-select>
          <el-select v-model="cq.status" placeholder="状态" clearable style="width: 110px" @change="searchCoupons">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchCoupons">查询</el-button>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('marketing:edit')" type="primary" :icon="Plus" @click="openCoupon()">新建优惠券</el-button>
        </div>
        <el-table :data="coupons" stripe v-loading="loading">
          <el-table-column label="优惠券" min-width="200">
            <template #default="{ row }">
              <div class="strong">{{ row.name }}</div>
              <div class="muted small">{{ couponRuleText(row) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="100">
            <template #default="{ row }"><el-tag effect="light" round size="small">{{ COUPON_TYPES[row.couponType] || row.couponType }}</el-tag></template>
          </el-table-column>
          <el-table-column label="适用范围" width="120">
            <template #default="{ row }">{{ SCOPE_LABELS[row.scope] || row.scope || '全场通用' }}</template>
          </el-table-column>
          <el-table-column label="发放 / 使用" width="140">
            <template #default="{ row }">
              <div>已发 {{ row.issuedCount ?? 0 }} / {{ row.totalCount ?? '不限' }}</div>
              <div class="muted small">已用 {{ row.usedCount ?? 0 }}</div>
            </template>
          </el-table-column>
          <el-table-column label="有效期" min-width="190">
            <template #default="{ row }">
              <div class="muted small">{{ fmtDateTime(row.validFrom) }} ~ {{ fmtDateTime(row.validTo) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="85">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 || row.status === '1' ? 'success' : 'info'" effect="light" round>{{ row.status === 1 || row.status === '1' ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="170" fixed="right">
            <template #default="{ row }">
              <el-button v-if="auth.hasPerm('marketing:issue')" link type="success" @click="openIssue(row)">发券</el-button>
              <el-button link type="primary" @click="openCouponUsers(row)">领取记录</el-button>
              <template v-if="auth.hasPerm('marketing:edit')">
                <el-button link type="primary" @click="openCoupon(row)">编辑</el-button>
                <el-button link type="danger" @click="removeCoupon(row)">删除</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="cq.page" v-model:page-size="cq.size" :total="couponTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadCoupons" />
        </div>
      </template>

      <!-- 营销活动 -->
      <template v-if="tab === 'activities'">
        <div class="toolbar">
          <el-input v-model="aq.keyword" placeholder="活动名称" clearable style="width: 200px" @keyup.enter="searchActivities" />
          <el-select v-model="aq.activityType" placeholder="活动类型" clearable style="width: 150px" @change="searchActivities">
            <el-option v-for="(label, key) in ACTIVITY_TYPES" :key="key" :label="label" :value="key" />
          </el-select>
          <el-select v-model="aq.status" placeholder="状态" clearable style="width: 110px" @change="searchActivities">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchActivities">查询</el-button>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('marketing:edit')" type="primary" :icon="Plus" @click="openActivity()">新建活动</el-button>
        </div>
        <el-table :data="activities" stripe v-loading="loading">
          <el-table-column label="活动" min-width="200">
            <template #default="{ row }">
              <div class="strong">{{ row.name }}</div>
              <div class="muted small">{{ row.description || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="120">
            <template #default="{ row }"><el-tag effect="light" round size="small">{{ ACTIVITY_TYPES[row.activityType] || row.activityType }}</el-tag></template>
          </el-table-column>
          <el-table-column label="规则" min-width="200">
            <template #default="{ row }">
              <span class="muted small">{{ activityRuleText(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="活动时间" min-width="190">
            <template #default="{ row }"><span class="muted small">{{ fmtDateTime(row.startAt) }} ~ {{ fmtDateTime(row.endAt) }}</span></template>
          </el-table-column>
          <el-table-column label="状态" width="85">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 || row.status === '1' ? 'success' : 'info'" effect="light" round>{{ row.status === 1 || row.status === '1' ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openRecords(row)">参与记录</el-button>
              <template v-if="auth.hasPerm('marketing:edit')">
                <el-button link type="primary" @click="openActivity(row)">编辑</el-button>
                <el-button link type="danger" @click="removeActivity(row)">删除</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="aq.page" v-model:page-size="aq.size" :total="activityTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadActivities" />
        </div>
      </template>
    </div>

    <!-- 优惠券编辑 -->
    <el-dialog v-model="couponVisible" :title="couponForm.id ? '编辑优惠券' : '新建优惠券'" width="660px" destroy-on-close>
      <el-form :model="couponForm" label-width="100px">
        <div class="grid-2">
          <el-form-item label="优惠券名称" required><el-input v-model="couponForm.name" /></el-form-item>
          <el-form-item label="券类型" required>
            <el-select v-model="couponForm.couponType" style="width: 100%">
              <el-option v-for="(label, key) in COUPON_TYPES" :key="key" :label="label" :value="key" />
            </el-select>
          </el-form-item>
          <template v-if="couponForm.couponType !== 'DISCOUNT'">
            <el-form-item label="使用门槛"><el-input-number v-model="couponForm.thresholdAmount" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="减免金额" required><el-input-number v-model="couponForm.reduceAmount" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          </template>
          <template v-else>
            <el-form-item label="折扣率" required><el-input-number v-model="couponForm.discountRate" :min="1" :max="99" style="width: 100%" /></el-form-item>
            <el-form-item label="最高优惠"><el-input-number v-model="couponForm.maxDiscount" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          </template>
          <el-form-item label="发放总量"><el-input-number v-model="couponForm.totalCount" :min="0" placeholder="0 为不限" style="width: 100%" /></el-form-item>
          <el-form-item label="每人限领"><el-input-number v-model="couponForm.perUserLimit" :min="1" style="width: 100%" /></el-form-item>
          <el-form-item label="生效时间" required><el-date-picker v-model="couponForm.validFrom" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
          <el-form-item label="失效时间" required><el-date-picker v-model="couponForm.validTo" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
          <el-form-item label="适用范围">
            <el-select v-model="couponForm.scope" style="width: 100%">
              <el-option v-for="(label, key) in SCOPE_LABELS" :key="key" :label="label" :value="key" />
            </el-select>
          </el-form-item>
          <el-form-item label="适用客户">
            <el-select v-model="couponForm.applicableCustomer" style="width: 100%">
              <el-option label="全部客户" value="ALL" />
              <el-option label="新客" value="NEW" />
              <el-option label="会员" value="MEMBER" />
              <el-option label="生日客户" value="BIRTHDAY" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item v-if="couponForm.scope === 'SERVICE'" label="指定服务">
          <el-select v-model="couponForm.scopeIds" multiple filterable style="width: 100%">
            <el-option v-for="s in services" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="couponForm.scope === 'GOODS'" label="指定商品">
          <el-select v-model="couponForm.scopeIds" multiple filterable style="width: 100%">
            <el-option v-for="p in products" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="couponForm.scope === 'CATEGORY'" label="指定分类">
          <el-select v-model="couponForm.scopeIds" multiple filterable style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="适用门店">
          <el-select v-model="couponForm.applicableStores" multiple placeholder="不选则全部门店通用" style="width: 100%">
            <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="是否可叠加"><el-switch v-model="couponForm.stackable" /></el-form-item>
          <el-form-item label="状态"><el-switch v-model="couponForm.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
        </div>
        <el-form-item label="使用说明"><el-input v-model="couponForm.description" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="couponVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCoupon">保存</el-button>
      </template>
    </el-dialog>

    <!-- 发券 -->
    <el-dialog v-model="issueVisible" :title="`发放优惠券 · ${issueTarget?.name || ''}`" width="520px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="选择客户" required>
          <el-select v-model="issueCustomerIds" multiple filterable remote :remote-method="searchIssueCustomers" :loading="custLoading" placeholder="输入姓名或手机号搜索" style="width: 100%">
            <el-option v-for="c in issueCustomers" :key="c.id" :label="`${c.name}（${c.phone}）`" :value="c.id" />
          </el-select>
        </el-form-item>
        <div class="form-tip">已选 {{ issueCustomerIds.length }} 位客户，每人按限领数量发放；超出限领的客户会被跳过。</div>
      </el-form>
      <template #footer>
        <el-button @click="issueVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitIssue">确认发放</el-button>
      </template>
    </el-dialog>

    <!-- 领取记录 -->
    <el-dialog v-model="usersVisible" :title="`领取记录 · ${usersTarget?.name || ''}`" width="760px" destroy-on-close>
      <el-table :data="couponUsers" stripe v-loading="usersLoading" size="small">
        <el-table-column prop="customerName" label="客户" min-width="100" />
        <el-table-column prop="customerPhone" label="手机号" min-width="120" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><el-tag size="small" :type="USER_COUPON_STATUS[row.status]?.type as any || 'info'" effect="light" round>{{ USER_COUPON_STATUS[row.status]?.label || row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="couponCode" label="券码" min-width="140" />
        <el-table-column label="领取时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.receivedAt || row.createdAt) }}</template></el-table-column>
        <el-table-column label="使用时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.usedAt) }}</template></el-table-column>
      </el-table>
    </el-dialog>

    <!-- 活动编辑 -->
    <el-dialog v-model="activityVisible" :title="activityForm.id ? '编辑活动' : '新建活动'" width="620px" destroy-on-close>
      <el-form :model="activityForm" label-width="100px">
        <div class="grid-2">
          <el-form-item label="活动名称" required><el-input v-model="activityForm.name" /></el-form-item>
          <el-form-item label="活动类型" required>
            <el-select v-model="activityForm.activityType" style="width: 100%">
              <el-option v-for="(label, key) in ACTIVITY_TYPES" :key="key" :label="label" :value="key" />
            </el-select>
          </el-form-item>
          <el-form-item label="开始时间" required><el-date-picker v-model="activityForm.startAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
          <el-form-item label="结束时间" required><el-date-picker v-model="activityForm.endAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item v-if="activityForm.activityType === 'RECHARGE_GIFT'" label="满赠档位" required>
          <div class="tier-rows">
            <div v-for="(t, i) in activityForm.tiers" :key="i" class="tier-row">
              <span class="muted">充值满</span>
              <el-input-number v-model="t.amount" :min="1" :precision="2" :step="500" style="width: 150px" />
              <span class="muted">赠送</span>
              <el-input-number v-model="t.gift" :min="1" :precision="2" :step="50" style="width: 150px" />
              <el-button link type="danger" @click="activityForm.tiers.splice(i, 1)">删除</el-button>
            </div>
            <el-button size="small" :icon="Plus" @click="activityForm.tiers.push({ amount: 1000, gift: 100 })">添加档位</el-button>
          </div>
        </el-form-item>
        <el-form-item label="适用门店">
          <el-select v-model="activityForm.applicableStores" multiple placeholder="不选则全部门店" style="width: 100%">
            <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="活动说明"><el-input v-model="activityForm.description" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="activityForm.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="activityVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveActivity">保存</el-button>
      </template>
    </el-dialog>

    <!-- 活动记录 -->
    <el-dialog v-model="recordsVisible" :title="`参与记录 · ${recordsTarget?.name || ''}`" width="720px" destroy-on-close>
      <el-table :data="records" stripe v-loading="recordsLoading" size="small">
        <el-table-column prop="customerName" label="客户" min-width="100" />
        <el-table-column prop="customerPhone" label="手机号" min-width="120" />
        <el-table-column label="参与金额 / 赠送" min-width="160">
          <template #default="{ row }">{{ money(row.amount) }}<span v-if="row.giftAmount"> / 赠 {{ money(row.giftAmount) }}</span></template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" />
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
import { useAuthStore } from '@/stores/auth'
import { fmtDateTime, money, todayStr } from '@/utils/format'

const COUPON_TYPES: Record<string, string> = { FULL_REDUCTION: '满减券', DISCOUNT: '折扣券', CASH: '代金券' }
const SCOPE_LABELS: Record<string, string> = { ALL: '全场通用', SERVICE: '指定服务', GOODS: '指定商品', CATEGORY: '指定服务分类' }
const ACTIVITY_TYPES: Record<string, string> = { RECHARGE_GIFT: '储值满赠', CONSUME_GIFT: '消费满赠', POINTS_DOUBLE: '积分翻倍', OTHER: '其他活动' }
const USER_COUPON_STATUS: Record<string, { label: string; type: string }> = { UNUSED: { label: '未使用', type: 'warning' }, USED: { label: '已使用', type: 'success' }, EXPIRED: { label: '已过期', type: 'info' }, LOCKED: { label: '已锁定', type: 'warning' } }

const auth = useAuthStore()
const tab = ref('coupons')
const loading = ref(false)
const saving = ref(false)
const stores = ref<any[]>([])
const services = ref<any[]>([])
const products = ref<any[]>([])
const categories = ref<any[]>([])

const coupons = ref<any[]>([])
const couponTotal = ref(0)
const cq = reactive<any>({ keyword: '', couponType: '', status: '', page: 1, size: 10 })
const couponVisible = ref(false)
const couponForm = reactive<any>({})

const activities = ref<any[]>([])
const activityTotal = ref(0)
const aq = reactive<any>({ keyword: '', activityType: '', status: '', page: 1, size: 10 })
const activityVisible = ref(false)
const activityForm = reactive<any>({})

const issueVisible = ref(false)
const issueTarget = ref<any>(null)
const issueCustomerIds = ref<number[]>([])
const issueCustomers = ref<any[]>([])
const custLoading = ref(false)

const usersVisible = ref(false)
const usersTarget = ref<any>(null)
const couponUsers = ref<any[]>([])
const usersLoading = ref(false)

const recordsVisible = ref(false)
const recordsTarget = ref<any>(null)
const records = ref<any[]>([])
const recordsLoading = ref(false)

function couponRuleText(row: any) {
  if (row.couponType === 'DISCOUNT') {
    return `${Number(row.discountRate) / 10} 折` + (row.maxDiscount ? `，最高减 ${money(row.maxDiscount)}` : '')
  }
  const prefix = Number(row.thresholdAmount) > 0 ? `满 ${money(row.thresholdAmount)} ` : '无门槛 '
  return prefix + `减 ${money(row.reduceAmount)}`
}
function activityRuleText(row: any) {
  const rule = row.ruleJson
  if (rule?.tiers?.length) {
    return rule.tiers.map((t: any) => `满${t.amount}赠${t.gift}`).join('；')
  }
  return rule ? JSON.stringify(rule) : '-'
}

async function loadCoupons() {
  loading.value = true
  try {
    const res = await http.get('/marketing/coupons', cq)
    coupons.value = res?.records || []
    couponTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchCoupons() {
  cq.page = 1
  loadCoupons()
}
async function loadActivities() {
  loading.value = true
  try {
    const res = await http.get('/marketing/activities', aq)
    activities.value = res?.records || []
    activityTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchActivities() {
  aq.page = 1
  loadActivities()
}
function onTab() {
  if (tab.value === 'coupons') loadCoupons()
  else loadActivities()
}

function openCoupon(row?: any) {
  const tomorrow = todayStr(1)
  Object.assign(couponForm, {
    id: row?.id || null,
    name: row?.name || '',
    couponType: row?.couponType || 'FULL_REDUCTION',
    thresholdAmount: Number(row?.thresholdAmount ?? 0),
    reduceAmount: Number(row?.reduceAmount ?? 0),
    discountRate: Number(row?.discountRate && Number(row.discountRate) < 100 ? row.discountRate : 85),
    maxDiscount: row?.maxDiscount != null ? Number(row.maxDiscount) : null,
    scope: row?.scope || 'ALL',
    scopeIds: row?.scopeIds || [],
    totalCount: Number(row?.totalCount ?? 100),
    perUserLimit: Number(row?.perUserLimit ?? 1),
    validFrom: row?.validFrom || `${todayStr()}T00:00:00`,
    validTo: row?.validTo || `${tomorrow}T23:59:59`,
    applicableStores: row?.applicableStores || [],
    applicableCustomer: row?.applicableCustomer || 'ALL',
    stackable: row?.stackable === true,
    enabled: row ? row.status === 1 || row.status === '1' : true,
    description: row?.description || '',
  })
  couponVisible.value = true
}
async function saveCoupon() {
  if (!couponForm.name) return ElMessage.warning('请输入优惠券名称')
  if (!couponForm.validFrom || !couponForm.validTo) return ElMessage.warning('请选择有效期')
  saving.value = true
  try {
    const body: any = { ...couponForm, status: couponForm.enabled ? 1 : 0 }
    if (!body.scopeIds) body.scopeIds = []
    if (!body.applicableStores) body.applicableStores = []
    if (body.couponType === 'DISCOUNT' && !body.maxDiscount) body.maxDiscount = null
    if (body.id) await http.put(`/marketing/coupons/${body.id}`, body)
    else await http.post('/marketing/coupons', body)
    ElMessage.success('保存成功')
    couponVisible.value = false
    loadCoupons()
  } finally {
    saving.value = false
  }
}
async function removeCoupon(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除优惠券「${row.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/marketing/coupons/${row.id}`)
    ElMessage.success('已删除')
    loadCoupons()
  } catch {
    // ignore
  }
}

async function searchIssueCustomers(kw: string) {
  custLoading.value = true
  try {
    const res = await http.get('/crm/customers/options', { keyword: kw || undefined, page: 1, size: 20 })
    const list: any[] = res?.records || []
    const map = new Map(issueCustomers.value.map((c) => [c.id, c]))
    list.forEach((c) => map.set(c.id, c))
    issueCustomers.value = Array.from(map.values())
  } finally {
    custLoading.value = false
  }
}
function openIssue(row: any) {
  issueTarget.value = row
  issueCustomerIds.value = []
  issueVisible.value = true
  searchIssueCustomers('')
}
async function submitIssue() {
  if (!issueCustomerIds.value.length) return ElMessage.warning('请选择客户')
  saving.value = true
  try {
    await http.post(`/marketing/coupons/${issueTarget.value.id}/issue`, { customerIds: issueCustomerIds.value })
    ElMessage.success('发放成功')
    issueVisible.value = false
    loadCoupons()
  } finally {
    saving.value = false
  }
}

async function openCouponUsers(row: any) {
  usersTarget.value = row
  usersVisible.value = true
  usersLoading.value = true
  try {
    const res = await http.get('/marketing/coupons/users', { couponId: row.id, page: 1, size: 100 })
    couponUsers.value = res?.records || []
  } finally {
    usersLoading.value = false
  }
}

function openActivity(row?: any) {
  const rule = row?.ruleJson || {}
  Object.assign(activityForm, {
    id: row?.id || null,
    name: row?.name || '',
    activityType: row?.activityType || 'RECHARGE_GIFT',
    description: row?.description || '',
    startAt: row?.startAt || `${todayStr()}T00:00:00`,
    endAt: row?.endAt || `${todayStr(30)}T23:59:59`,
    applicableStores: row?.applicableStores || [],
    enabled: row ? row.status === 1 || row.status === '1' : true,
    tiers: rule.tiers?.length ? rule.tiers.map((t: any) => ({ amount: Number(t.amount), gift: Number(t.gift) })) : [{ amount: 1000, gift: 100 }],
  })
  activityVisible.value = true
}
async function saveActivity() {
  if (!activityForm.name) return ElMessage.warning('请输入活动名称')
  if (!activityForm.startAt || !activityForm.endAt) return ElMessage.warning('请选择活动时间')
  saving.value = true
  try {
    const body: any = {
      id: activityForm.id,
      name: activityForm.name,
      activityType: activityForm.activityType,
      description: activityForm.description,
      ruleJson: activityForm.activityType === 'RECHARGE_GIFT' ? { tiers: activityForm.tiers } : {},
      startAt: activityForm.startAt,
      endAt: activityForm.endAt,
      applicableStores: activityForm.applicableStores || [],
      status: activityForm.enabled ? 1 : 0,
    }
    if (body.id) await http.put(`/marketing/activities/${body.id}`, body)
    else await http.post('/marketing/activities', body)
    ElMessage.success('保存成功')
    activityVisible.value = false
    loadActivities()
  } finally {
    saving.value = false
  }
}
async function removeActivity(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除活动「${row.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/marketing/activities/${row.id}`)
    ElMessage.success('已删除')
    loadActivities()
  } catch {
    // ignore
  }
}

async function openRecords(row: any) {
  recordsTarget.value = row
  recordsVisible.value = true
  recordsLoading.value = true
  try {
    const res = await http.get('/marketing/activities/records', { activityId: row.id, page: 1, size: 100 })
    records.value = res?.records || []
  } finally {
    recordsLoading.value = false
  }
}

onMounted(async () => {
  loadCoupons()
  try {
    const [st, sv, pd, cat] = await Promise.all([
      http.get('/stores/options').catch(() => []),
      http.get('/services/options').catch(() => []),
      http.get('/inventory/products/options').catch(() => []),
      http.get('/services/categories').catch(() => []),
    ])
    stores.value = Array.isArray(st) ? st : st?.records || []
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
.tier-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}
.tier-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
