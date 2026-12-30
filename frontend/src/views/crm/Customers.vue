<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">客户列表</h1>
        <p class="page-desc">客户档案、会员等级、消费与回访记录统一管理</p>
      </div>
      <div class="toolbar" style="margin: 0">
        <el-button @click="tagVisible = true">标签管理</el-button>
        <el-button type="primary" :icon="Plus" @click="openEdit()">客户建档</el-button>
      </div>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="姓名 / 手机号 / 客户编号" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-model="query.levelId" placeholder="会员等级" clearable style="width: 130px" @change="search">
          <el-option v-for="lv in levels" :key="lv.id" :label="lv.levelName" :value="lv.id" />
        </el-select>
        <el-select v-model="query.advisorId" placeholder="专属顾问" clearable style="width: 140px" @change="search">
          <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
        </el-select>
        <el-select v-model="query.source" placeholder="来源" clearable style="width: 120px" @change="search">
          <el-option v-for="s in SOURCES" :key="s" :label="s" :value="s" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="客户" min-width="170">
          <template #default="{ row }">
            <div class="cust-cell" @click="openDetail(row)">
              <div class="avatar" :style="{ background: row.levelColor || '#6d5efc' }">{{ (row.name || '?').slice(0, 1) }}</div>
              <div>
                <div class="strong">{{ row.name }}</div>
                <div class="muted small">{{ row.phone || '-' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="等级" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.levelName" effect="light" round :style="{ color: row.levelColor, borderColor: row.levelColor + '55', background: (row.levelColor || '#6d5efc') + '18' }">{{ row.levelName }}</el-tag>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="source" label="来源" width="90" />
        <el-table-column label="顾问" width="90">
          <template #default="{ row }">{{ row.advisorName || '-' }}</template>
        </el-table-column>
        <el-table-column label="累计消费" min-width="140">
          <template #default="{ row }">
            <div class="money">{{ money(row.totalConsumeAmount) }}</div>
            <div class="muted small">{{ row.totalConsumeCount || 0 }} 次</div>
          </template>
        </el-table-column>
        <el-table-column label="积分 / 余额" min-width="130">
          <template #default="{ row }">
            <div>积分 {{ row.points || 0 }}</div>
            <div class="muted small">余额 {{ money(row.balance) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="最近消费" min-width="120">
          <template #default="{ row }">{{ fmtDateTime(row.lastConsumeAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">档案</el-button>
            <el-button link type="primary" @click="openFollow(row)">回访</el-button>
            <el-button link type="primary" @click="router.push({ path: '/cashier', query: { customerId: row.id } })">开单</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>

    <!-- 建档/编辑 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑客户' : '客户建档'" width="640px" destroy-on-close>
      <el-form :model="form" label-width="90px">
        <div class="grid-2">
          <el-form-item label="姓名" required><el-input v-model="form.name" /></el-form-item>
          <el-form-item label="手机号" required><el-input v-model="form.phone" maxlength="11" /></el-form-item>
          <el-form-item label="性别">
            <el-select v-model="form.gender" style="width: 100%">
              <el-option label="女" value="FEMALE" />
              <el-option label="男" value="MALE" />
              <el-option label="保密" value="UNKNOWN" />
            </el-select>
          </el-form-item>
          <el-form-item label="生日"><el-date-picker v-model="form.birthday" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
          <el-form-item label="来源">
            <el-select v-model="form.source" filterable allow-create style="width: 100%">
              <el-option v-for="s in SOURCES" :key="s" :label="s" :value="s" />
            </el-select>
          </el-form-item>
          <el-form-item label="专属顾问">
            <el-select v-model="form.advisorId" clearable filterable style="width: 100%">
              <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="会员等级">
            <el-select v-model="form.levelId" clearable style="width: 100%">
              <el-option v-for="lv in levels" :key="lv.id" :label="lv.levelName" :value="lv.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="标签">
            <el-select v-model="form.tagIds" multiple style="width: 100%">
              <el-option v-for="t in tags" :key="t.id" :label="t.tagName" :value="t.id" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 标签管理 -->
    <el-dialog v-model="tagVisible" title="客户标签" width="460px">
      <div class="tag-add">
        <el-input v-model="newTag" placeholder="新标签名称" @keyup.enter="addTag" />
        <el-button type="primary" @click="addTag">添加</el-button>
      </div>
      <div class="tag-list">
        <el-tag v-for="t in tags" :key="t.id" closable effect="light" round @close="removeTag(t)">{{ t.tagName }}</el-tag>
        <el-empty v-if="!tags.length" description="暂无标签" :image-size="60" />
      </div>
    </el-dialog>

    <!-- 回访 -->
    <el-dialog v-model="followVisible" :title="`新增回访 · ${followTarget?.name || ''}`" width="520px" destroy-on-close>
      <el-form :model="followForm" label-width="80px">
        <el-form-item label="跟进方式">
          <el-radio-group v-model="followForm.followType">
            <el-radio-button v-for="(label, key) in FOLLOW_TYPE" :key="key" :value="key">{{ label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="回访内容" required><el-input v-model="followForm.content" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="跟进结果"><el-input v-model="followForm.result" /></el-form-item>
        <el-form-item label="下次跟进"><el-date-picker v-model="followForm.nextFollowAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="followVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitFollow">提交</el-button>
      </template>
    </el-dialog>

    <!-- 客户档案抽屉 -->
    <el-drawer v-model="detailVisible" :title="`客户档案 · ${detail?.customer?.name || ''}`" size="780px">
      <div v-loading="detailLoading" v-if="detail">
        <div class="profile-card">
          <div class="avatar big" :style="{ background: detail.customer.levelColor || '#6d5efc' }">{{ (detail.customer.name || '?').slice(0, 1) }}</div>
          <div class="profile-main">
            <div class="profile-name">
              {{ detail.customer.name }}
              <el-tag v-if="detail.customer.levelName" size="small" round effect="light" :style="{ color: detail.customer.levelColor, borderColor: detail.customer.levelColor + '55' }">{{ detail.customer.levelName }}</el-tag>
            </div>
            <div class="muted small">{{ detail.customer.phone }} · {{ detail.customer.customerNo }} · 来源 {{ detail.customer.source || '-' }} · 顾问 {{ detail.customer.advisorName || '-' }}</div>
            <div class="profile-stats">
              <div><span class="muted small">累计消费</span><b>{{ money(detail.customer.totalConsumeAmount) }}</b></div>
              <div><span class="muted small">消费次数</span><b>{{ detail.customer.totalConsumeCount || 0 }}</b></div>
              <div><span class="muted small">积分</span><b>{{ detail.customer.points || 0 }}</b></div>
              <div><span class="muted small">会员余额</span><b>{{ money(detail.customer.balance) }}</b></div>
            </div>
          </div>
        </div>
        <div class="profile-actions">
          <el-button type="primary" size="small" @click="router.push({ path: '/cashier', query: { customerId: detail.customer.id } })">去开单</el-button>
          <el-button size="small" @click="router.push({ path: '/members', query: { customerId: detail.customer.id } })">会员卡</el-button>
          <el-button size="small" @click="openFollow(detail.customer)">新增回访</el-button>
          <el-button size="small" @click="openEdit(detail.customer)">编辑资料</el-button>
        </div>
        <el-tabs v-model="detailTab">
          <el-tab-pane label="会员卡" name="cards">
            <el-table :data="detail.cards || []" size="small" stripe>
              <el-table-column prop="cardNo" label="卡号" min-width="150" />
              <el-table-column label="类型" width="90"><template #default="{ row }">{{ CARD_TYPE[row.cardType] || row.cardType }}</template></el-table-column>
              <el-table-column label="余额" width="100"><template #default="{ row }">{{ money(row.balance) }}</template></el-table-column>
              <el-table-column label="剩余次数" width="90"><template #default="{ row }">{{ row.remainingTimes ?? '-' }}</template></el-table-column>
              <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag size="small" :type="(CARD_STATUS[row.status]?.type as any) || 'info'">{{ CARD_STATUS[row.status]?.label || row.status }}</el-tag></template></el-table-column>
            </el-table>
          </el-tab-pane>
          <el-tab-pane label="消费订单" name="orders">
            <el-table :data="detail.orders || []" size="small" stripe>
              <el-table-column prop="orderNo" label="订单号" min-width="160" />
              <el-table-column label="实收" width="100"><template #default="{ row }">{{ money(row.paidAmount) }}</template></el-table-column>
              <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag size="small" :type="(ORDER_STATUS[row.status]?.type as any) || 'info'">{{ ORDER_STATUS[row.status]?.label || row.status }}</el-tag></template></el-table-column>
              <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
            </el-table>
          </el-tab-pane>
          <el-tab-pane label="预约记录" name="appointments">
            <el-table :data="detail.appointments || []" size="small" stripe>
              <el-table-column prop="appointDate" label="日期" width="110" />
              <el-table-column prop="startTime" label="时间" width="90" />
              <el-table-column prop="serviceName" label="项目" min-width="120" />
              <el-table-column prop="employeeName" label="员工" width="90" />
              <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag size="small" :type="(APPOINTMENT_STATUS[row.status]?.type as any) || 'info'">{{ APPOINTMENT_STATUS[row.status]?.label || row.status }}</el-tag></template></el-table-column>
            </el-table>
          </el-tab-pane>
          <el-tab-pane label="回访记录" name="followUps">
            <div v-for="f in detail.followUps || []" :key="f.id" class="follow-item">
              <div class="follow-head">
                <el-tag size="small" effect="plain">{{ FOLLOW_TYPE[f.followType] || f.followType }}</el-tag>
                <span class="muted small">{{ f.username || f.operatorName || '' }} · {{ fmtDateTime(f.createdAt) }}</span>
              </div>
              <div>{{ f.content }}</div>
              <div v-if="f.result" class="muted small">结果：{{ f.result }}</div>
            </div>
            <el-empty v-if="!(detail.followUps || []).length" description="暂无回访记录" :image-size="60" />
          </el-tab-pane>
          <el-tab-pane label="积分流水" name="points">
            <el-table :data="detail.pointsLogs || []" size="small" stripe>
              <el-table-column label="变动" width="90"><template #default="{ row }"><span :class="Number(row.changeAmount) >= 0 ? 'plus' : 'minus'">{{ Number(row.changeAmount) > 0 ? '+' : '' }}{{ row.changeAmount }}</span></template></el-table-column>
              <el-table-column prop="bizType" label="业务" width="110" />
              <el-table-column prop="remark" label="说明" min-width="130" />
              <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
            </el-table>
          </el-tab-pane>
          <el-tab-pane label="回访任务" name="tasks">
            <el-table :data="detail.visitTasks || []" size="small" stripe>
              <el-table-column label="类型" width="100"><template #default="{ row }">{{ TASK_TYPE[row.taskType] || row.taskType }}</template></el-table-column>
              <el-table-column prop="title" label="标题" min-width="130" />
              <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag size="small" :type="(TASK_STATUS[row.status]?.type as any) || 'info'">{{ TASK_STATUS[row.status]?.label || row.status }}</el-tag></template></el-table-column>
              <el-table-column label="计划时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.planAt) }}</template></el-table-column>
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { APPOINTMENT_STATUS, CARD_STATUS, CARD_TYPE, FOLLOW_TYPE, ORDER_STATUS, TASK_STATUS, TASK_TYPE, fmtDateTime, money } from '@/utils/format'

const SOURCES = ['自然到店', '老客推荐', '美团/点评', '小红书', '抖音', '微信推广', '转介绍', '其他']

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const levels = ref<any[]>([])
const employees = ref<any[]>([])
const tags = ref<any[]>([])
const query = reactive<any>({ keyword: '', levelId: null, advisorId: null, source: '', page: 1, size: 10 })

const editVisible = ref(false)
const form = reactive<any>({})
const tagVisible = ref(false)
const newTag = ref('')

const followVisible = ref(false)
const followTarget = ref<any>(null)
const followForm = reactive<any>({ followType: 'PHONE', content: '', result: '', nextFollowAt: null })

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)
const detailTab = ref('cards')

async function load() {
  loading.value = true
  try {
    const res = await http.get('/crm/customers', query)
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
  query.levelId = null
  query.advisorId = null
  query.source = ''
  search()
}

function openEdit(row?: any) {
  Object.assign(form, {
    id: row?.id || null,
    storeId: row?.storeId || null,
    name: row?.name || '',
    phone: row?.phone || '',
    gender: row?.gender || 'FEMALE',
    birthday: row?.birthday || null,
    source: row?.source || '自然到店',
    advisorId: row?.advisorId || null,
    levelId: row?.levelId || null,
    remark: row?.remark || '',
    tagIds: [],
    status: row?.status ?? 1,
  })
  editVisible.value = true
}
async function save() {
  if (!form.name || !form.phone) return ElMessage.warning('请填写姓名与手机号')
  saving.value = true
  try {
    if (form.id) await http.put(`/crm/customers/${form.id}`, form)
    else await http.post('/crm/customers', form)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
    if (detailVisible.value && detail.value?.customer?.id === form.id) openDetail({ id: form.id })
  } finally {
    saving.value = false
  }
}
async function remove(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除客户「${row.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/crm/customers/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // cancelled
  }
}

async function addTag() {
  if (!newTag.value.trim()) return
  try {
    await http.post('/crm/tags', { tagName: newTag.value.trim() })
    newTag.value = ''
    tags.value = await http.get('/crm/tags')
  } catch {
    // message shown
  }
}
async function removeTag(t: any) {
  try {
    await http.delete(`/crm/tags/${t.id}`)
    tags.value = await http.get('/crm/tags')
  } catch {
    // ignore
  }
}

function openFollow(row: any) {
  followTarget.value = row
  Object.assign(followForm, { followType: 'PHONE', content: '', result: '', nextFollowAt: null })
  followVisible.value = true
}
async function submitFollow() {
  if (!followForm.content) return ElMessage.warning('请填写回访内容')
  saving.value = true
  try {
    await http.post(`/crm/customers/${followTarget.value.id}/follow-ups`, followForm)
    ElMessage.success('回访已记录')
    followVisible.value = false
    if (detailVisible.value) refreshDetail()
  } finally {
    saving.value = false
  }
}

async function openDetail(row: any) {
  detailVisible.value = true
  detailTab.value = 'cards'
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await http.get(`/crm/customers/${row.id}`)
  } finally {
    detailLoading.value = false
  }
}
async function refreshDetail() {
  if (!detail.value?.customer?.id) return
  try {
    detail.value = await http.get(`/crm/customers/${detail.value.customer.id}`)
  } catch {
    // ignore
  }
}

onMounted(async () => {
  load()
  try {
    const [lv, emp, tg] = await Promise.all([
      http.get('/member/levels').catch(() => []),
      http.get('/employees/options').catch(() => []),
      http.get('/crm/tags').catch(() => []),
    ])
    levels.value = Array.isArray(lv) ? lv : lv?.records || []
    employees.value = Array.isArray(emp) ? emp : emp?.records || []
    tags.value = Array.isArray(tg) ? tg : []
  } catch {
    // ignore
  }
  if (route.query.customerId) openDetail({ id: Number(route.query.customerId) })
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.cust-cell {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
}
.avatar {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  flex-shrink: 0;
  &.big {
    width: 56px;
    height: 56px;
    border-radius: 16px;
    font-size: 22px;
  }
}
.tag-add {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}
.tag-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  min-height: 40px;
}
.profile-card {
  display: flex;
  gap: 14px;
  padding: 14px;
  border-radius: 14px;
  background: linear-gradient(135deg, #f6f5ff, #fff5f9);
  margin-bottom: 12px;
}
.profile-main {
  flex: 1;
  min-width: 0;
}
.profile-name {
  font-size: 17px;
  font-weight: 700;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}
.profile-stats {
  display: flex;
  gap: 22px;
  margin-top: 10px;
  flex-wrap: wrap;
  div {
    display: flex;
    flex-direction: column;
    gap: 2px;
    b {
      font-size: 15px;
    }
  }
}
.profile-actions {
  display: flex;
  gap: 8px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}
.follow-item {
  padding: 10px 12px;
  border-radius: 10px;
  background: #f9f9fe;
  margin-bottom: 8px;
  font-size: 13px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.follow-head {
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
</style>
