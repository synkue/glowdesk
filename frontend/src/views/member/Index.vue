<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">会员管理</h1>
        <p class="page-desc">会员卡开卡、充值、退卡、调整，会员等级与积分管理</p>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="会员卡" name="cards" />
        <el-tab-pane label="会员等级" name="levels" />
        <el-tab-pane label="积分流水" name="points" />
      </el-tabs>

      <!-- 会员卡 -->
      <template v-if="tab === 'cards'">
        <div class="toolbar">
          <el-input v-model="cq.keyword" placeholder="卡号搜索" clearable style="width: 170px" @keyup.enter="searchCards" />
          <el-input v-model="cq.customerName" placeholder="客户姓名" disabled v-if="cq.customerId" style="width: 120px" />
          <el-select v-model="cq.cardType" placeholder="卡类型" clearable style="width: 120px" @change="searchCards">
            <el-option v-for="(label, key) in CARD_TYPE" :key="key" :label="label" :value="key" />
          </el-select>
          <el-select v-model="cq.status" placeholder="状态" clearable style="width: 120px" @change="searchCards">
            <el-option v-for="(v, k) in CARD_STATUS" :key="k" :label="v.label" :value="k" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchCards">查询</el-button>
          <el-button v-if="cq.customerId" @click="clearCustomer">清除客户筛选</el-button>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('member:edit')" type="primary" :icon="Plus" @click="openCard()">开卡</el-button>
        </div>
        <el-table :data="cards" stripe v-loading="loading">
          <el-table-column label="会员卡" min-width="190">
            <template #default="{ row }">
              <div class="strong">{{ row.cardName || CARD_TYPE[row.cardType] || row.cardType }}</div>
              <div class="muted small">{{ row.cardNo }}</div>
            </template>
          </el-table-column>
          <el-table-column label="持卡人" min-width="130">
            <template #default="{ row }">
              <div>{{ row.customerName || '-' }}</div>
              <div class="muted small">{{ row.customerPhone || '' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="90"><template #default="{ row }">{{ CARD_TYPE[row.cardType] || row.cardType }}</template></el-table-column>
          <el-table-column label="余额 / 次数" min-width="150">
            <template #default="{ row }">
              <template v-if="row.cardType === 'STORED_VALUE'">
                <div class="money">{{ money(row.balance) }}</div>
                <div class="muted small">本金 {{ money(row.principalBalance) }} · 赠送 {{ money(row.giftBalance) }}</div>
              </template>
              <template v-else>
                <div>剩余 {{ row.remainingTimes ?? 0 }} / 共 {{ row.totalTimes ?? 0 }} 次</div>
              </template>
            </template>
          </el-table-column>
          <el-table-column label="有效期" min-width="110"><template #default="{ row }">{{ fmtDate(row.expireAt) }}</template></el-table-column>
          <el-table-column label="状态" width="95">
            <template #default="{ row }">
              <el-tag :type="(CARD_STATUS[row.status]?.type as any) || 'info'" effect="light" round>{{ CARD_STATUS[row.status]?.label || row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="260" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openCardDetail(row)">详情</el-button>
              <el-button v-if="row.cardType === 'STORED_VALUE' && row.status === 'ACTIVE' && auth.hasPerm('member:recharge')" link type="success" @click="openRecharge(row)">充值</el-button>
              <el-button v-if="row.status === 'ACTIVE' && auth.hasPerm('member:edit')" link type="primary" @click="openAdjust(row)">调整</el-button>
              <el-button v-if="row.status === 'ACTIVE' && auth.hasPerm('member:refund')" link type="danger" @click="openRefund(row)">退卡</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="cq.page" v-model:page-size="cq.size" :total="cardTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadCards" />
        </div>
      </template>

      <!-- 会员等级 -->
      <template v-if="tab === 'levels'">
        <div class="toolbar">
          <span class="form-tip">会员等级按累计消费自动升级，折扣范围 50~100（如 95 表示 95 折）。</span>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('member:level')" type="primary" :icon="Plus" @click="openLevel()">新增等级</el-button>
        </div>
        <el-table :data="levels" stripe v-loading="loading">
          <el-table-column label="等级" min-width="130">
            <template #default="{ row }">
              <span class="lv-dot" :style="{ background: row.color || '#6d5efc' }"></span>{{ row.levelName }}
            </template>
          </el-table-column>
          <el-table-column prop="rank" label="排序" width="80" />
          <el-table-column label="折扣" width="90"><template #default="{ row }">{{ row.discount }} 折</template></el-table-column>
          <el-table-column label="积分倍率" width="100"><template #default="{ row }">{{ row.pointsRate ?? 1 }}x</template></el-table-column>
          <el-table-column label="升级门槛" width="130"><template #default="{ row }">{{ money(row.upgradeThreshold) }}</template></el-table-column>
          <el-table-column prop="benefits" label="会员权益" min-width="200" show-overflow-tooltip />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 || row.status === '1' ? 'success' : 'info'" effect="light" round>{{ row.status === 1 || row.status === '1' ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column v-if="auth.hasPerm('member:level')" label="操作" width="140">
            <template #default="{ row }">
              <el-button link type="primary" @click="openLevel(row)">编辑</el-button>
              <el-button link type="danger" @click="removeLevel(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </template>

      <!-- 积分 -->
      <template v-if="tab === 'points'">
        <div class="toolbar">
          <el-input v-model="pq.keyword" placeholder="客户姓名 / 手机号" clearable style="width: 200px" disabled />
          <el-select v-model="pq.customerId" filterable remote :remote-method="searchCustomers" :loading="custLoading" placeholder="按客户筛选" clearable style="width: 220px" @change="searchPoints">
            <el-option v-for="c in customers" :key="c.id" :label="`${c.name}（${c.phone}）`" :value="c.id" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchPoints">查询</el-button>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('member:edit')" type="primary" :icon="Plus" @click="openPoints">调整积分</el-button>
        </div>
        <el-table :data="pointsLogs" stripe v-loading="loading">
          <el-table-column label="客户" min-width="130">
            <template #default="{ row }">
              <div>{{ row.customerName || '-' }}</div>
              <div class="muted small">{{ row.customerPhone || '' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="变动" width="90">
            <template #default="{ row }">
              <span :class="Number(row.changeAmount) >= 0 ? 'plus' : 'minus'">{{ Number(row.changeAmount) > 0 ? '+' : '' }}{{ row.changeAmount }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="bizType" label="业务类型" width="120" />
          <el-table-column label="变动后积分" width="110"><template #default="{ row }">{{ row.afterPoints ?? row.balanceAfter ?? '-' }}</template></el-table-column>
          <el-table-column prop="remark" label="说明" min-width="180" />
          <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="pq.page" v-model:page-size="pq.size" :total="pointsTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadPoints" />
        </div>
      </template>
    </div>

    <!-- 开卡 -->
    <el-dialog v-model="cardVisible" title="会员开卡" width="540px" destroy-on-close>
      <el-form :model="cardForm" label-width="90px">
        <el-form-item label="客户" required>
          <el-select v-model="cardForm.customerId" filterable remote :remote-method="searchCustomers" :loading="custLoading" placeholder="搜索姓名或手机号" style="width: 100%">
            <el-option v-for="c in customers" :key="c.id" :label="`${c.name}（${c.phone}）`" :value="c.id" />
          </el-select>
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="卡类型" required>
            <el-select v-model="cardForm.cardType" style="width: 100%">
              <el-option v-for="(label, key) in CARD_TYPE" :key="key" :label="label" :value="key" />
            </el-select>
          </el-form-item>
          <el-form-item label="卡名称"><el-input v-model="cardForm.cardName" :placeholder="CARD_TYPE[cardForm.cardType]" /></el-form-item>
          <el-form-item label="有效期至"><el-date-picker v-model="cardForm.expireAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
          <el-form-item label="开卡门店">
            <el-select v-model="cardForm.storeId" style="width: 100%">
              <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
          </el-form-item>
        </div>
        <template v-if="cardForm.cardType !== 'STORED_VALUE'">
          <el-form-item label="包含项目" required>
            <div class="item-rows">
              <div v-for="(it, i) in cardForm.items" :key="i" class="item-row">
                <el-select v-model="it.serviceId" filterable placeholder="选择服务项目" style="flex: 1">
                  <el-option v-for="s in services" :key="s.id" :label="s.name" :value="s.id" />
                </el-select>
                <el-input-number v-model="it.times" :min="1" :max="999" style="width: 110px" />
                <span class="muted small">次</span>
                <el-button link type="danger" @click="cardForm.items.splice(i, 1)">删除</el-button>
              </div>
              <el-button size="small" :icon="Plus" @click="cardForm.items.push({ serviceId: null, times: 1 })">添加项目</el-button>
            </div>
          </el-form-item>
        </template>
        <el-form-item label="备注"><el-input v-model="cardForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="cardVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCard">确认开卡</el-button>
      </template>
    </el-dialog>

    <!-- 充值 -->
    <el-dialog v-model="rechargeVisible" :title="`会员充值 · ${rechargeTarget?.cardNo || ''}`" width="460px" destroy-on-close>
      <div v-if="rechargeTarget" class="brief">
        <span>{{ rechargeTarget.customerName }}</span>
        <span class="muted">当前余额 <b class="money">{{ money(rechargeTarget.balance) }}</b></span>
      </div>
      <el-form :model="rechargeForm" label-width="90px">
        <el-form-item label="充值金额" required><el-input-number v-model="rechargeForm.amount" :min="0.01" :precision="2" :step="100" style="width: 100%" /></el-form-item>
        <el-form-item label="赠送金额"><el-input-number v-model="rechargeForm.giftAmount" :min="0" :precision="2" :step="50" style="width: 100%" /></el-form-item>
        <el-form-item label="支付方式">
          <el-radio-group v-model="rechargeForm.payChannel">
            <el-radio-button value="WECHAT">微信</el-radio-button>
            <el-radio-button value="ALIPAY">支付宝</el-radio-button>
            <el-radio-button value="CASH">现金</el-radio-button>
            <el-radio-button value="BANK_CARD">银行卡</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="rechargeForm.remark" /></el-form-item>
        <div class="form-tip">充值将自动匹配储值满赠活动，重复提交同一笔充值不会重复入账（幂等保护）。</div>
      </el-form>
      <template #footer>
        <el-button @click="rechargeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRecharge">确认充值</el-button>
      </template>
    </el-dialog>

    <!-- 退卡 -->
    <el-dialog v-model="refundVisible" :title="`退卡 · ${refundTarget?.cardNo || ''}`" width="480px" destroy-on-close>
      <div v-if="refundTarget" class="brief">
        <span>{{ refundTarget.customerName }}</span>
        <span class="muted">余额 <b class="money">{{ money(refundTarget.balance) }}</b>（本金 {{ money(refundTarget.principalBalance) }} / 赠送 {{ money(refundTarget.giftBalance) }}）</span>
      </div>
      <el-form :model="refundForm" label-width="100px">
        <el-form-item label="退款金额" required><el-input-number v-model="refundForm.amount" :min="0.01" :max="Number(refundTarget?.balance || 0)" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="关闭会员卡"><el-switch v-model="refundForm.closeCard" /></el-form-item>
        <el-form-item label="退卡原因"><el-input v-model="refundForm.reason" type="textarea" :rows="2" /></el-form-item>
        <div class="form-tip">退卡按本金/赠送比例扣减，剩余赠送金额同步作废。</div>
      </el-form>
      <template #footer>
        <el-button @click="refundVisible = false">取消</el-button>
        <el-button type="danger" :loading="saving" @click="submitRefund">确认退卡</el-button>
      </template>
    </el-dialog>

    <!-- 调整 -->
    <el-dialog v-model="adjustVisible" :title="`调整会员卡 · ${adjustTarget?.cardNo || ''}`" width="460px" destroy-on-close>
      <div v-if="adjustTarget" class="brief">
        <span>{{ adjustTarget.customerName }}</span>
        <span class="muted">余额 <b class="money">{{ money(adjustTarget.balance) }}</b> · 剩余次数 {{ adjustTarget.remainingTimes ?? 0 }}</span>
      </div>
      <el-form :model="adjustForm" label-width="100px">
        <el-form-item label="余额调整"><el-input-number v-model="adjustForm.amount" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="次数调整"><el-input-number v-model="adjustForm.timesDelta" :step="1" style="width: 100%" /></el-form-item>
        <el-form-item label="调整说明"><el-input v-model="adjustForm.remark" /></el-form-item>
        <div class="form-tip">正数为增加，负数为扣减，调整会记录流水用于对账。</div>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAdjust">确认调整</el-button>
      </template>
    </el-dialog>

    <!-- 等级编辑 -->
    <el-dialog v-model="levelVisible" :title="levelForm.id ? '编辑会员等级' : '新增会员等级'" width="520px" destroy-on-close>
      <el-form :model="levelForm" label-width="90px">
        <div class="grid-2">
          <el-form-item label="等级名称" required><el-input v-model="levelForm.levelName" /></el-form-item>
          <el-form-item label="排序" required><el-input-number v-model="levelForm.rank" :min="1" style="width: 100%" /></el-form-item>
          <el-form-item label="折扣(折)" required><el-input-number v-model="levelForm.discount" :min="50" :max="100" :precision="1" style="width: 100%" /></el-form-item>
          <el-form-item label="积分倍率"><el-input-number v-model="levelForm.pointsRate" :min="0" :step="0.1" :precision="2" style="width: 100%" /></el-form-item>
          <el-form-item label="升级门槛"><el-input-number v-model="levelForm.upgradeThreshold" :min="0" :precision="2" :step="500" style="width: 100%" /></el-form-item>
          <el-form-item label="主题色"><el-color-picker v-model="levelForm.color" /></el-form-item>
        </div>
        <el-form-item label="会员权益"><el-input v-model="levelForm.benefits" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="levelForm.enabled" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="levelVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitLevel">保存</el-button>
      </template>
    </el-dialog>

    <!-- 积分调整 -->
    <el-dialog v-model="pointsVisible" title="调整客户积分" width="460px" destroy-on-close>
      <el-form :model="pointsForm" label-width="90px">
        <el-form-item label="客户" required>
          <el-select v-model="pointsForm.customerId" filterable remote :remote-method="searchCustomers" :loading="custLoading" placeholder="搜索姓名或手机号" style="width: 100%">
            <el-option v-for="c in customers" :key="c.id" :label="`${c.name}（${c.phone}）`" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="变动积分" required><el-input-number v-model="pointsForm.changeAmount" :step="10" style="width: 100%" /></el-form-item>
        <el-form-item label="业务类型" required>
          <el-select v-model="pointsForm.bizType" filterable allow-create style="width: 100%">
            <el-option label="手工赠送" value="MANUAL_GIFT" />
            <el-option label="活动奖励" value="ACTIVITY" />
            <el-option label="手工扣减" value="MANUAL_DEDUCT" />
            <el-option label="积分兑换" value="EXCHANGE" />
          </el-select>
        </el-form-item>
        <el-form-item label="说明"><el-input v-model="pointsForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pointsVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitPoints">确认</el-button>
      </template>
    </el-dialog>

    <!-- 卡详情 -->
    <el-drawer v-model="detailVisible" title="会员卡详情" size="620px">
      <div v-if="cardDetail" v-loading="detailLoading">
        <div class="brief big">
          <div>
            <div class="strong" style="font-size: 16px">{{ cardDetail.card?.cardName || CARD_TYPE[cardDetail.card?.cardType] || '会员卡' }}</div>
            <div class="muted small">{{ cardDetail.card?.cardNo }} · {{ cardDetail.customerName }}（{{ cardDetail.customerPhone }}）</div>
          </div>
          <el-tag :type="(CARD_STATUS[cardDetail.card?.status]?.type as any) || 'info'" effect="light" round>{{ CARD_STATUS[cardDetail.card?.status]?.label || cardDetail.card?.status }}</el-tag>
        </div>
        <div class="kpi-mini">
          <div><span class="muted small">当前余额</span><b>{{ money(cardDetail.card?.balance) }}</b></div>
          <div><span class="muted small">本金余额</span><b>{{ money(cardDetail.card?.principalBalance) }}</b></div>
          <div><span class="muted small">赠送余额</span><b>{{ money(cardDetail.card?.giftBalance) }}</b></div>
          <div><span class="muted small">剩余次数</span><b>{{ cardDetail.card?.remainingTimes ?? '-' }}</b></div>
        </div>
        <template v-if="(cardDetail.items || []).length">
          <div class="panel-title" style="margin-top: 16px">次卡项目</div>
          <el-table :data="cardDetail.items" size="small" stripe>
            <el-table-column prop="serviceName" label="服务项目" min-width="140" />
            <el-table-column label="总次数" width="90"><template #default="{ row }">{{ row.totalTimes }}</template></el-table-column>
            <el-table-column label="已使用" width="90"><template #default="{ row }">{{ row.usedTimes }}</template></el-table-column>
            <el-table-column label="剩余" width="90"><template #default="{ row }">{{ (row.totalTimes || 0) - (row.usedTimes || 0) }}</template></el-table-column>
          </el-table>
        </template>
        <div class="panel-title" style="margin-top: 16px">交易流水（最近 50 条）</div>
        <el-table :data="cardDetail.transactions || []" size="small" stripe>
          <el-table-column prop="txNo" label="流水号" min-width="140" />
          <el-table-column label="类型" width="90"><template #default="{ row }">{{ TX_TYPE[row.txType] || row.txType }}</template></el-table-column>
          <el-table-column label="金额 / 次数" width="110">
            <template #default="{ row }">
              <span v-if="Number(row.amount) !== 0" :class="Number(row.amount) > 0 ? 'plus' : 'minus'">{{ Number(row.amount) > 0 ? '+' : '' }}{{ Number(row.amount).toFixed(2) }}</span>
              <span v-if="row.timesChange" :class="Number(row.timesChange) > 0 ? 'plus' : 'minus'">{{ Number(row.timesChange) > 0 ? '+' : '' }}{{ row.timesChange }} 次</span>
            </template>
          </el-table-column>
          <el-table-column label="变动后余额" width="110"><template #default="{ row }">{{ row.balanceAfter != null ? money(row.balanceAfter) : '-' }}</template></el-table-column>
          <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
          <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { CARD_STATUS, CARD_TYPE, TX_TYPE, fmtDate, fmtDateTime, money } from '@/utils/format'

const auth = useAuthStore()
const route = useRoute()
const tab = ref('cards')
const loading = ref(false)
const saving = ref(false)
const stores = ref<any[]>([])
const services = ref<any[]>([])

const cards = ref<any[]>([])
const cardTotal = ref(0)
const cq = reactive<any>({ customerId: null as number | null, customerName: '', keyword: '', cardType: '', status: '', page: 1, size: 10 })

const levels = ref<any[]>([])
const levelVisible = ref(false)
const levelForm = reactive<any>({})

const pointsLogs = ref<any[]>([])
const pointsTotal = ref(0)
const pq = reactive<any>({ customerId: null as number | null, page: 1, size: 10 })
const pointsVisible = ref(false)
const pointsForm = reactive<any>({})

const customers = ref<any[]>([])
const custLoading = ref(false)

const cardVisible = ref(false)
const cardForm = reactive<any>({})
const rechargeVisible = ref(false)
const rechargeTarget = ref<any>(null)
const rechargeForm = reactive<any>({})
const refundVisible = ref(false)
const refundTarget = ref<any>(null)
const refundForm = reactive<any>({})
const adjustVisible = ref(false)
const adjustTarget = ref<any>(null)
const adjustForm = reactive<any>({})

const detailVisible = ref(false)
const detailLoading = ref(false)
const cardDetail = ref<any>(null)

function idemKey() {
  return 'ui-' + Date.now() + '-' + Math.random().toString(36).slice(2, 10)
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

async function loadCards() {
  loading.value = true
  try {
    const params: any = { ...cq }
    if (!params.customerId) delete params.customerId
    const res = await http.get('/member/cards', params)
    cards.value = res?.records || []
    cardTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchCards() {
  cq.page = 1
  loadCards()
}
function clearCustomer() {
  cq.customerId = null
  cq.customerName = ''
  searchCards()
}

async function loadLevels() {
  loading.value = true
  try {
    levels.value = (await http.get('/member/levels')) || []
  } finally {
    loading.value = false
  }
}
async function loadPoints() {
  loading.value = true
  try {
    const params: any = { ...pq }
    if (!params.customerId) delete params.customerId
    const res = await http.get('/member/points', params)
    pointsLogs.value = res?.records || []
    pointsTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchPoints() {
  pq.page = 1
  loadPoints()
}
function onTab() {
  if (tab.value === 'cards') loadCards()
  else if (tab.value === 'levels') loadLevels()
  else loadPoints()
}

function openCard(row?: any, customer?: any) {
  Object.assign(cardForm, {
    customerId: customer?.id || row?.customerId || cq.customerId || null,
    cardType: 'STORED_VALUE',
    cardName: '',
    storeId: auth.currentStoreId || stores.value[0]?.id || null,
    expireAt: null,
    remark: '',
    items: [{ serviceId: null, times: 1 }],
  })
  if (cardForm.customerId && !customers.value.some((c) => c.id === cardForm.customerId)) {
    searchCustomers(customer?.name || '')
  }
  cardVisible.value = true
}
async function submitCard() {
  if (!cardForm.customerId) return ElMessage.warning('请选择客户')
  if (cardForm.cardType !== 'STORED_VALUE' && !cardForm.items.some((i: any) => i.serviceId)) return ElMessage.warning('请至少添加一个服务项目')
  saving.value = true
  try {
    const body: any = { ...cardForm }
    if (body.cardType === 'STORED_VALUE') delete body.items
    else body.items = body.items.filter((i: any) => i.serviceId)
    if (!body.expireAt) delete body.expireAt
    await http.post('/member/cards', body)
    ElMessage.success('开卡成功')
    cardVisible.value = false
    loadCards()
  } finally {
    saving.value = false
  }
}

function openRecharge(row: any) {
  rechargeTarget.value = row
  Object.assign(rechargeForm, { amount: 1000, giftAmount: 0, payChannel: 'WECHAT', remark: '', idempotentKey: idemKey() })
  rechargeVisible.value = true
}
async function submitRecharge() {
  if (!rechargeForm.amount || rechargeForm.amount <= 0) return ElMessage.warning('请输入充值金额')
  saving.value = true
  try {
    await http.post(`/member/cards/${rechargeTarget.value.id}/recharge`, rechargeForm)
    ElMessage.success('充值成功')
    rechargeVisible.value = false
    loadCards()
    if (detailVisible.value) openCardDetail({ id: rechargeTarget.value.id })
  } finally {
    saving.value = false
  }
}

function openRefund(row: any) {
  refundTarget.value = row
  Object.assign(refundForm, { amount: Number(row.balance || 0), reason: '', closeCard: true, idempotentKey: idemKey() })
  refundVisible.value = true
}
async function submitRefund() {
  if (!refundForm.amount || refundForm.amount <= 0) return ElMessage.warning('请输入退款金额')
  saving.value = true
  try {
    await http.post(`/member/cards/${refundTarget.value.id}/refund`, refundForm)
    ElMessage.success('退卡成功')
    refundVisible.value = false
    loadCards()
  } finally {
    saving.value = false
  }
}

function openAdjust(row: any) {
  adjustTarget.value = row
  Object.assign(adjustForm, { amount: 0, timesDelta: 0, remark: '' })
  adjustVisible.value = true
}
async function submitAdjust() {
  if (!adjustForm.amount && !adjustForm.timesDelta) return ElMessage.warning('请输入调整金额或次数')
  saving.value = true
  try {
    await http.put(`/member/cards/${adjustTarget.value.id}/adjust`, adjustForm)
    ElMessage.success('调整成功')
    adjustVisible.value = false
    loadCards()
    if (detailVisible.value) openCardDetail({ id: adjustTarget.value.id })
  } finally {
    saving.value = false
  }
}

function openLevel(row?: any) {
  Object.assign(levelForm, {
    id: row?.id || null,
    levelName: row?.levelName || '',
    rank: Number(row?.rank ?? levels.value.length + 1),
    discount: Number(row?.discount ?? 100),
    pointsRate: Number(row?.pointsRate ?? 1),
    upgradeThreshold: Number(row?.upgradeThreshold ?? 0),
    color: row?.color || '#6d5efc',
    benefits: row?.benefits || '',
    enabled: row ? row.status === 1 || row.status === '1' : true,
  })
  levelVisible.value = true
}
async function submitLevel() {
  if (!levelForm.levelName) return ElMessage.warning('请输入等级名称')
  saving.value = true
  try {
    const body = { ...levelForm, status: levelForm.enabled ? 1 : 0 }
    if (levelForm.id) await http.put(`/member/levels/${levelForm.id}`, body)
    else await http.post('/member/levels', body)
    ElMessage.success('保存成功')
    levelVisible.value = false
    loadLevels()
  } finally {
    saving.value = false
  }
}
async function removeLevel(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除等级「${row.levelName}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/member/levels/${row.id}`)
    ElMessage.success('已删除')
    loadLevels()
  } catch {
    // ignore
  }
}

function openPoints() {
  Object.assign(pointsForm, { customerId: pq.customerId || null, changeAmount: 100, bizType: 'MANUAL_GIFT', remark: '' })
  pointsVisible.value = true
}
async function submitPoints() {
  if (!pointsForm.customerId) return ElMessage.warning('请选择客户')
  if (!pointsForm.changeAmount) return ElMessage.warning('请输入变动积分')
  saving.value = true
  try {
    await http.post(`/member/customers/${pointsForm.customerId}/points`, pointsForm)
    ElMessage.success('积分已调整')
    pointsVisible.value = false
    loadPoints()
  } finally {
    saving.value = false
  }
}

async function openCardDetail(row: any) {
  detailVisible.value = true
  detailLoading.value = true
  cardDetail.value = null
  try {
    cardDetail.value = await http.get(`/member/cards/${row.id}`)
  } finally {
    detailLoading.value = false
  }
}

onMounted(async () => {
  const cid = Number(route.query.customerId)
  if (cid) {
    cq.customerId = cid
    pq.customerId = cid
  }
  loadCards()
  try {
    const [st, sv] = await Promise.all([http.get('/stores/options').catch(() => []), http.get('/services/options').catch(() => [])])
    stores.value = Array.isArray(st) ? st : st?.records || []
    services.value = Array.isArray(sv) ? sv : sv?.records || []
  } catch {
    // ignore
  }
  if (route.query.openCard === '1') openCard()
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.lv-dot {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  margin-right: 8px;
}
.brief {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8f9fd;
  margin-bottom: 14px;
  font-size: 13px;
  &.big {
    margin-bottom: 12px;
  }
}
.item-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}
.item-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.plus {
  color: var(--gd-mint);
  font-weight: 600;
}
.minus {
  color: var(--gd-rose);
  font-weight: 600;
}
.kpi-mini {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  div {
    background: #f8f9fd;
    border-radius: 10px;
    padding: 10px;
    display: flex;
    flex-direction: column;
    gap: 4px;
    b {
      font-size: 15px;
    }
  }
}
</style>
