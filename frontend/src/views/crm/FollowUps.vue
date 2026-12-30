<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">客户回访</h1>
        <p class="page-desc">回访任务自动生成与执行，持续跟进客户满意度</p>
      </div>
      <el-button type="primary" :icon="Refresh" :loading="generating" @click="generate">生成回访任务</el-button>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab">
        <el-tab-pane label="回访任务" name="tasks" />
        <el-tab-pane label="跟进记录" name="follows" />
      </el-tabs>

      <template v-if="tab === 'tasks'">
        <div class="toolbar">
          <el-input v-model="tq.keyword" placeholder="客户姓名 / 手机号" clearable style="width: 200px" @keyup.enter="searchTasks" />
          <el-select v-model="tq.taskType" placeholder="任务类型" clearable style="width: 140px" @change="searchTasks">
            <el-option v-for="(label, key) in TASK_TYPE" :key="key" :label="label" :value="key" />
          </el-select>
          <el-select v-model="tq.status" placeholder="状态" clearable style="width: 120px" @change="searchTasks">
            <el-option label="待处理" value="PENDING" />
            <el-option label="已完成" value="DONE" />
            <el-option label="已取消" value="CANCELLED" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchTasks">查询</el-button>
        </div>
        <el-table :data="tasks" stripe v-loading="loading">
          <el-table-column label="客户" min-width="140">
            <template #default="{ row }">
              <div class="strong">{{ row.customerName || '-' }}</div>
              <div class="muted small">{{ row.customerPhone || '' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="110">
            <template #default="{ row }"><el-tag effect="light" round size="small">{{ TASK_TYPE[row.taskType] || row.taskType }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="title" label="任务标题" min-width="170" />
          <el-table-column prop="content" label="任务说明" min-width="200" show-overflow-tooltip />
          <el-table-column label="计划时间" min-width="140">
            <template #default="{ row }">{{ fmtDateTime(row.planAt) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="95">
            <template #default="{ row }">
              <el-tag :type="(TASK_STATUS[row.status]?.type as any) || 'info'" effect="light" round>{{ TASK_STATUS[row.status]?.label || row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 'PENDING'" link type="primary" @click="openComplete(row)">完成回访</el-button>
              <el-button v-if="row.status === 'PENDING'" link type="danger" @click="cancelTask(row)">取消</el-button>
              <el-button link type="primary" @click="router.push({ path: '/crm/customers', query: { customerId: row.customerId } })">档案</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="tq.page" v-model:page-size="tq.size" :total="taskTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadTasks" />
        </div>
      </template>

      <template v-else>
        <div class="toolbar">
          <el-input v-model="fq.keyword" placeholder="客户 / 回访内容" clearable style="width: 220px" @keyup.enter="searchFollows" />
          <el-select v-model="fq.followType" placeholder="跟进方式" clearable style="width: 130px" @change="searchFollows">
            <el-option v-for="(label, key) in FOLLOW_TYPE" :key="key" :label="label" :value="key" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchFollows">查询</el-button>
        </div>
        <el-table :data="follows" stripe v-loading="loading">
          <el-table-column label="客户" min-width="130">
            <template #default="{ row }">
              <div class="strong">{{ row.customerName || '-' }}</div>
              <div class="muted small">{{ row.customerPhone || '' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="方式" width="90">
            <template #default="{ row }"><el-tag size="small" effect="plain">{{ FOLLOW_TYPE[row.followType] || row.followType }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="content" label="回访内容" min-width="240" show-overflow-tooltip />
          <el-table-column prop="result" label="结果" min-width="140" show-overflow-tooltip />
          <el-table-column label="下次跟进" min-width="140">
            <template #default="{ row }">{{ fmtDateTime(row.nextFollowAt) }}</template>
          </el-table-column>
          <el-table-column label="记录时间" min-width="140">
            <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="fq.page" v-model:page-size="fq.size" :total="followTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadFollows" />
        </div>
      </template>
    </div>

    <el-dialog v-model="completeVisible" :title="`完成回访 · ${current?.customerName || ''}`" width="520px" destroy-on-close>
      <div v-if="current" class="task-brief">
        <el-tag size="small" effect="light">{{ TASK_TYPE[current.taskType] || current.taskType }}</el-tag>
        <span>{{ current.title }}</span>
      </div>
      <el-form :model="completeForm" label-width="80px" style="margin-top: 12px">
        <el-form-item label="跟进方式">
          <el-radio-group v-model="completeForm.followType">
            <el-radio-button v-for="(label, key) in FOLLOW_TYPE" :key="key" :value="key">{{ label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="回访内容" required><el-input v-model="completeForm.content" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="跟进结果"><el-input v-model="completeForm.result" /></el-form-item>
        <el-form-item label="下次跟进"><el-date-picker v-model="completeForm.nextFollowAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="completeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitComplete">提交并完成任务</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { FOLLOW_TYPE, TASK_STATUS, TASK_TYPE, fmtDateTime } from '@/utils/format'

const router = useRouter()
const tab = ref('tasks')
const loading = ref(false)
const generating = ref(false)
const saving = ref(false)

const tasks = ref<any[]>([])
const taskTotal = ref(0)
const tq = reactive<any>({ keyword: '', taskType: '', status: 'PENDING', page: 1, size: 10 })

const follows = ref<any[]>([])
const followTotal = ref(0)
const fq = reactive<any>({ keyword: '', followType: '', page: 1, size: 10 })

const completeVisible = ref(false)
const current = ref<any>(null)
const completeForm = reactive<any>({ followType: 'PHONE', content: '', result: '', nextFollowAt: null, taskId: null })

async function loadTasks() {
  loading.value = true
  try {
    const res = await http.get('/crm/visit-tasks', tq)
    tasks.value = res?.records || []
    taskTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchTasks() {
  tq.page = 1
  loadTasks()
}
async function loadFollows() {
  loading.value = true
  try {
    const res = await http.get('/crm/follow-ups', fq)
    follows.value = res?.records || []
    followTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchFollows() {
  fq.page = 1
  loadFollows()
}

function openComplete(row: any) {
  current.value = row
  Object.assign(completeForm, { followType: 'PHONE', content: '', result: '', nextFollowAt: null, taskId: row.id })
  completeVisible.value = true
}
async function submitComplete() {
  if (!completeForm.content) return ElMessage.warning('请填写回访内容')
  saving.value = true
  try {
    await http.post(`/crm/visit-tasks/${current.value.id}/complete`, completeForm)
    ElMessage.success('回访已完成')
    completeVisible.value = false
    loadTasks()
  } finally {
    saving.value = false
  }
}
async function cancelTask(row: any) {
  try {
    await ElMessageBox.confirm('确定取消该回访任务？', '取消任务', { type: 'warning' })
    await http.post(`/crm/visit-tasks/${row.id}/cancel`)
    ElMessage.success('已取消')
    loadTasks()
  } catch {
    // ignore
  }
}
async function generate() {
  generating.value = true
  try {
    const res = await http.post('/crm/visit-tasks/generate')
    ElMessage.success(`已生成 ${res?.created ?? res?.count ?? 0} 条回访任务`)
    loadTasks()
  } finally {
    generating.value = false
  }
}

watch(tab, (t) => {
  if (t === 'tasks') loadTasks()
  else loadFollows()
})
onMounted(loadTasks)
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.task-brief {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border-radius: 10px;
  background: #f8f9fd;
  font-size: 13px;
}
</style>
