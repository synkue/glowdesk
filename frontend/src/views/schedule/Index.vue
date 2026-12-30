<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">员工排班</h1>
        <p class="page-desc">排班表、批量排班、请假与调班审批、出勤记录</p>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab">
        <el-tab-pane label="排班表" name="schedule" />
        <el-tab-pane label="请假申请" name="leave" />
        <el-tab-pane label="调班申请" name="shift" />
        <el-tab-pane label="出勤记录" name="attendance" />
      </el-tabs>

      <!-- 排班表 -->
      <template v-if="tab === 'schedule'">
        <div class="toolbar">
          <el-date-picker v-model="weekStart" type="date" value-format="YYYY-MM-DD" placeholder="选择周起始日" style="width: 150px" @change="onWeekChange" />
          <el-select v-model="empFilter" placeholder="全部员工" clearable filterable style="width: 150px" @change="loadSchedules">
            <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('schedule:edit')" type="primary" :icon="Plus" @click="openBatch">批量排班</el-button>
        </div>
        <div v-loading="loading" class="week-wrap">
          <table class="week-table">
            <thead>
              <tr>
                <th class="emp-col">员工</th>
                <th v-for="d in weekDays" :key="d.date" :class="{ today: d.date === todayStr() }">
                  <div>{{ d.week }}</div>
                  <div class="muted small">{{ d.date.slice(5) }}</div>
                </th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="emp in displayEmployees" :key="emp.id">
                <td class="emp-col">
                  <div class="strong">{{ emp.name }}</div>
                  <div class="muted small">{{ emp.position || '' }}</div>
                </td>
                <td v-for="d in weekDays" :key="d.date">
                  <div v-for="s in cellSchedules(emp.id, d.date)" :key="s.id" class="shift-chip" :class="s.shiftType || 'MORNING'">
                    <span>{{ s.startTime?.slice(0, 5) }}-{{ s.endTime?.slice(0, 5) }}</span>
                    <el-button v-if="auth.hasPerm('schedule:edit')" link size="small" class="del-btn" @click="removeSchedule(s)">×</el-button>
                  </div>
                  <el-button v-if="auth.hasPerm('schedule:edit')" link type="primary" size="small" @click="openSchedule(emp.id, d.date)">+ 排班</el-button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>

      <!-- 请假 -->
      <template v-if="tab === 'leave'">
        <div class="toolbar">
          <el-select v-model="leaveStatus" placeholder="审批状态" clearable style="width: 130px" @change="loadLeaves">
            <el-option label="待审批" value="PENDING" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已驳回" value="REJECTED" />
          </el-select>
          <div class="grow"></div>
          <el-button type="primary" :icon="Plus" @click="leaveVisible = true">请假申请</el-button>
        </div>
        <el-table :data="leaves" stripe v-loading="loading">
          <el-table-column prop="employeeName" label="员工" width="110" />
          <el-table-column prop="leaveType" label="类型" width="100" />
          <el-table-column label="起止日期" min-width="200">
            <template #default="{ row }">{{ row.startDate }} ~ {{ row.endDate }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="事由" min-width="160" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }"><el-tag :type="row.status === 'APPROVED' ? 'success' : row.status === 'REJECTED' ? 'danger' : 'warning'" effect="light" round>{{ LEAVE_STATUS[row.status] || row.status }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="approveRemark" label="审批意见" min-width="120" />
          <el-table-column label="操作" width="160">
            <template #default="{ row }">
              <template v-if="row.status === 'PENDING'">
                <el-button link type="success" @click="approveLeave(row, true)">通过</el-button>
                <el-button link type="danger" @click="approveLeave(row, false)">驳回</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>
      </template>

      <!-- 调班 -->
      <template v-if="tab === 'shift'">
        <div class="toolbar">
          <el-select v-model="shiftStatus" placeholder="审批状态" clearable style="width: 130px" @change="loadShifts">
            <el-option label="待审批" value="PENDING" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已驳回" value="REJECTED" />
          </el-select>
          <div class="grow"></div>
          <el-button type="primary" :icon="Plus" @click="shiftVisible = true">调班申请</el-button>
        </div>
        <el-table :data="shifts" stripe v-loading="loading">
          <el-table-column prop="employeeName" label="员工" width="110" />
          <el-table-column label="调整至" min-width="220">
            <template #default="{ row }">{{ row.targetDate }} {{ row.targetStartTime?.slice(0, 5) }} - {{ row.targetEndTime?.slice(0, 5) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="原因" min-width="160" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }"><el-tag :type="row.status === 'APPROVED' ? 'success' : row.status === 'REJECTED' ? 'danger' : 'warning'" effect="light" round>{{ LEAVE_STATUS[row.status] || row.status }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="150">
            <template #default="{ row }">
              <template v-if="row.status === 'PENDING'">
                <el-button link type="success" @click="approveShift(row, true)">通过</el-button>
                <el-button link type="danger" @click="approveShift(row, false)">驳回</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>
      </template>

      <!-- 出勤 -->
      <template v-if="tab === 'attendance'">
        <div class="toolbar">
          <el-date-picker v-model="attDate" type="date" value-format="YYYY-MM-DD" style="width: 150px" @change="loadAttendance" />
          <el-select v-model="attEmp" placeholder="全部员工" clearable filterable style="width: 150px" @change="loadAttendance">
            <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
          <div class="grow"></div>
          <el-button type="primary" :icon="Plus" @click="openAttendance()">记录出勤</el-button>
        </div>
        <el-table :data="attendance" stripe v-loading="loading">
          <el-table-column prop="employeeName" label="员工" width="120" />
          <el-table-column prop="workDate" label="日期" width="120" />
          <el-table-column prop="checkIn" label="签到时间" width="120" />
          <el-table-column prop="checkOut" label="签退时间" width="120" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }"><el-tag :type="row.status === 'NORMAL' || row.status === 'PRESENT' ? 'success' : row.status === 'LATE' ? 'warning' : 'info'" effect="light" round>{{ ATT_STATUS[row.status] || row.status }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="150" />
          <el-table-column label="操作" width="100">
            <template #default="{ row }"><el-button link type="primary" @click="openAttendance(row)">编辑</el-button></template>
          </el-table-column>
        </el-table>
      </template>
    </div>

    <!-- 单条排班 -->
    <el-dialog v-model="scheduleVisible" title="安排排班" width="460px" destroy-on-close>
      <el-form :model="scheduleForm" label-width="90px">
        <el-form-item label="员工"><el-input :model-value="empName(scheduleForm.employeeId)" disabled /></el-form-item>
        <el-form-item label="日期"><el-date-picker v-model="scheduleForm.workDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <el-form-item label="班次类型">
          <el-select v-model="scheduleForm.shiftType" style="width: 100%">
            <el-option label="早班" value="MORNING" />
            <el-option label="中班" value="MIDDLE" />
            <el-option label="晚班" value="EVENING" />
            <el-option label="全天" value="FULL" />
            <el-option label="休息" value="REST" />
          </el-select>
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="开始"><el-time-select v-model="scheduleForm.startTime" start="08:00" step="00:30" end="22:00" style="width: 100%" /></el-form-item>
          <el-form-item label="结束"><el-time-select v-model="scheduleForm.endTime" start="08:00" step="00:30" end="23:00" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="备注"><el-input v-model="scheduleForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="scheduleVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveSchedule">保存</el-button>
      </template>
    </el-dialog>

    <!-- 批量排班 -->
    <el-dialog v-model="batchVisible" title="批量排班" width="520px" destroy-on-close>
      <el-form :model="batchForm" label-width="90px">
        <el-form-item label="员工" required>
          <el-select v-model="batchForm.employeeIds" multiple filterable style="width: 100%">
            <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="开始日期" required><el-date-picker v-model="batchForm.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
          <el-form-item label="结束日期" required><el-date-picker v-model="batchForm.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
          <el-form-item label="开始时间"><el-time-select v-model="batchForm.startTime" start="08:00" step="00:30" end="22:00" style="width: 100%" /></el-form-item>
          <el-form-item label="结束时间"><el-time-select v-model="batchForm.endTime" start="08:00" step="00:30" end="23:00" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="班次类型">
          <el-select v-model="batchForm.shiftType" style="width: 100%">
            <el-option label="早班" value="MORNING" />
            <el-option label="中班" value="MIDDLE" />
            <el-option label="晚班" value="EVENING" />
            <el-option label="全天" value="FULL" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="batchForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="batchVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveBatch">确认排班</el-button>
      </template>
    </el-dialog>

    <!-- 请假 -->
    <el-dialog v-model="leaveVisible" title="请假申请" width="480px" destroy-on-close>
      <el-form :model="leaveForm" label-width="90px">
        <el-form-item label="员工" required>
          <el-select v-model="leaveForm.employeeId" filterable style="width: 100%">
            <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="请假类型">
          <el-select v-model="leaveForm.leaveType" style="width: 100%">
            <el-option label="事假" value="PERSONAL" />
            <el-option label="病假" value="SICK" />
            <el-option label="年假" value="ANNUAL" />
            <el-option label="调休" value="OFF" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="开始日期" required><el-date-picker v-model="leaveForm.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
          <el-form-item label="结束日期" required><el-date-picker v-model="leaveForm.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="请假事由"><el-input v-model="leaveForm.reason" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="leaveVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitLeave">提交</el-button>
      </template>
    </el-dialog>

    <!-- 调班 -->
    <el-dialog v-model="shiftVisible" title="调班申请" width="480px" destroy-on-close>
      <el-form :model="shiftForm" label-width="90px">
        <el-form-item label="员工" required>
          <el-select v-model="shiftForm.employeeId" filterable style="width: 100%">
            <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="调整日期" required><el-date-picker v-model="shiftForm.targetDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <div class="grid-2">
          <el-form-item label="开始时间" required><el-time-select v-model="shiftForm.targetStartTime" start="08:00" step="00:30" end="22:00" style="width: 100%" /></el-form-item>
          <el-form-item label="结束时间" required><el-time-select v-model="shiftForm.targetEndTime" start="08:00" step="00:30" end="23:00" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="调班原因"><el-input v-model="shiftForm.reason" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="shiftVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitShift">提交</el-button>
      </template>
    </el-dialog>

    <!-- 出勤 -->
    <el-dialog v-model="attVisible" title="记录出勤" width="460px" destroy-on-close>
      <el-form :model="attForm" label-width="90px">
        <el-form-item label="员工" required>
          <el-select v-model="attForm.employeeId" filterable style="width: 100%">
            <el-option v-for="e in employees" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="日期" required><el-date-picker v-model="attForm.workDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <div class="grid-2">
          <el-form-item label="签到时间"><el-time-picker v-model="attForm.checkIn" value-format="HH:mm:ss" format="HH:mm" style="width: 100%" /></el-form-item>
          <el-form-item label="签退时间"><el-time-picker v-model="attForm.checkOut" value-format="HH:mm:ss" format="HH:mm" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="状态">
          <el-select v-model="attForm.status" style="width: 100%">
            <el-option label="正常" value="NORMAL" />
            <el-option label="迟到" value="LATE" />
            <el-option label="早退" value="EARLY" />
            <el-option label="请假" value="LEAVE" />
            <el-option label="缺勤" value="ABSENT" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="attForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="attVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAttendance">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { todayStr } from '@/utils/format'

const LEAVE_STATUS: Record<string, string> = { PENDING: '待审批', APPROVED: '已通过', REJECTED: '已驳回' }
const ATT_STATUS: Record<string, string> = { NORMAL: '正常', PRESENT: '正常', LATE: '迟到', EARLY: '早退', LEAVE: '请假', ABSENT: '缺勤' }

const auth = useAuthStore()
const tab = ref('schedule')
const loading = ref(false)
const saving = ref(false)
const employees = ref<any[]>([])

const weekStart = ref(todayStr())
const empFilter = ref<number | null>(null)
const schedules = ref<any[]>([])
const weekDays = computed(() => {
  const start = new Date(weekStart.value + 'T00:00:00')
  const wk = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return Array.from({ length: 7 }, (_, i) => {
    const d = new Date(start)
    d.setDate(start.getDate() + i)
    const y = d.getFullYear()
    const m = String(d.getMonth() + 1).padStart(2, '0')
    const day = String(d.getDate()).padStart(2, '0')
    return { date: `${y}-${m}-${day}`, week: wk[d.getDay()] }
  })
})
const displayEmployees = computed(() => (empFilter.value ? employees.value.filter((e) => e.id === empFilter.value) : employees.value))

const scheduleVisible = ref(false)
const scheduleForm = reactive<any>({})
const batchVisible = ref(false)
const batchForm = reactive<any>({})
const leaveVisible = ref(false)
const leaveForm = reactive<any>({})
const leaveStatus = ref('')
const leaves = ref<any[]>([])
const shiftVisible = ref(false)
const shiftForm = reactive<any>({})
const shiftStatus = ref('')
const shifts = ref<any[]>([])
const attDate = ref(todayStr())
const attEmp = ref<number | null>(null)
const attendance = ref<any[]>([])
const attVisible = ref(false)
const attForm = reactive<any>({})

function empName(id: number) {
  return employees.value.find((e) => e.id === id)?.name || '-'
}
function cellSchedules(empId: number, date: string) {
  return schedules.value.filter((s) => s.employeeId === empId && s.workDate === date)
}
function onWeekChange() {
  loadSchedules()
}

async function loadSchedules() {
  loading.value = true
  try {
    const end = weekDays.value[6].date
    schedules.value = (await http.get('/schedules', { start: weekStart.value, end, employeeId: empFilter.value || undefined })) || []
  } finally {
    loading.value = false
  }
}
function openSchedule(empId: number, date: string) {
  Object.assign(scheduleForm, { employeeId: empId, storeId: auth.currentStoreId || null, workDate: date, startTime: '10:00', endTime: '19:00', shiftType: 'FULL', remark: '' })
  scheduleVisible.value = true
}
async function saveSchedule() {
  if (!scheduleForm.startTime || !scheduleForm.endTime) return ElMessage.warning('请选择起止时间')
  saving.value = true
  try {
    await http.post('/schedules', scheduleForm)
    ElMessage.success('排班已保存')
    scheduleVisible.value = false
    loadSchedules()
  } finally {
    saving.value = false
  }
}
async function removeSchedule(s: any) {
  try {
    await ElMessageBox.confirm('确定删除该排班？', '删除确认', { type: 'warning' })
    await http.delete(`/schedules/${s.id}`)
    ElMessage.success('已删除')
    loadSchedules()
  } catch {
    // ignore
  }
}
function openBatch() {
  Object.assign(batchForm, { employeeIds: [], startDate: weekStart.value, endDate: weekDays.value[6].date, startTime: '10:00', endTime: '19:00', shiftType: 'FULL', remark: '' })
  batchVisible.value = true
}
async function saveBatch() {
  if (!batchForm.employeeIds?.length) return ElMessage.warning('请选择员工')
  if (!batchForm.startDate || !batchForm.endDate) return ElMessage.warning('请选择起止日期')
  saving.value = true
  try {
    const res = await http.post('/schedules/batch', { ...batchForm, storeId: auth.currentStoreId || null })
    ElMessage.success(`已生成 ${res?.count ?? 0} 条排班`)
    batchVisible.value = false
    loadSchedules()
  } finally {
    saving.value = false
  }
}

async function loadLeaves() {
  loading.value = true
  try {
    leaves.value = (await http.get('/schedules/leaves', { status: leaveStatus.value || undefined })) || []
  } finally {
    loading.value = false
  }
}
function resetLeave() {
  Object.assign(leaveForm, { employeeId: null, storeId: auth.currentStoreId || null, leaveType: 'PERSONAL', startDate: todayStr(), endDate: todayStr(), reason: '' })
}
async function submitLeave() {
  if (!leaveForm.employeeId) return ElMessage.warning('请选择员工')
  saving.value = true
  try {
    await http.post('/schedules/leaves', leaveForm)
    ElMessage.success('已提交')
    leaveVisible.value = false
    loadLeaves()
  } finally {
    saving.value = false
  }
}
async function approveLeave(row: any, approved: boolean) {
  try {
    await http.post(`/schedules/leaves/${row.id}/approve`, { approved, remark: approved ? '同意' : '不同意' })
    ElMessage.success('审批完成')
    loadLeaves()
  } catch {
    // ignore
  }
}

async function loadShifts() {
  loading.value = true
  try {
    shifts.value = (await http.get('/schedules/shift-changes', { status: shiftStatus.value || undefined })) || []
  } finally {
    loading.value = false
  }
}
async function submitShift() {
  if (!shiftForm.employeeId || !shiftForm.targetDate) return ElMessage.warning('请选择员工与日期')
  saving.value = true
  try {
    await http.post('/schedules/shift-changes', { ...shiftForm, storeId: auth.currentStoreId || null })
    ElMessage.success('已提交')
    shiftVisible.value = false
    loadShifts()
  } finally {
    saving.value = false
  }
}
async function approveShift(row: any, approved: boolean) {
  try {
    await http.post(`/schedules/shift-changes/${row.id}/approve`, { approved, remark: approved ? '同意' : '不同意' })
    ElMessage.success('审批完成')
    loadShifts()
  } catch {
    // ignore
  }
}

async function loadAttendance() {
  loading.value = true
  try {
    attendance.value = (await http.get('/schedules/attendance', { date: attDate.value, employeeId: attEmp.value || undefined })) || []
  } finally {
    loading.value = false
  }
}
function openAttendance(row?: any) {
  Object.assign(attForm, {
    id: row?.id || null,
    employeeId: row?.employeeId || null,
    storeId: row?.storeId || auth.currentStoreId || null,
    workDate: row?.workDate || attDate.value,
    checkIn: row?.checkIn || null,
    checkOut: row?.checkOut || null,
    status: row?.status || 'NORMAL',
    remark: row?.remark || '',
  })
  attVisible.value = true
}
async function submitAttendance() {
  if (!attForm.employeeId) return ElMessage.warning('请选择员工')
  saving.value = true
  try {
    await http.post('/schedules/attendance', attForm)
    ElMessage.success('已保存')
    attVisible.value = false
    loadAttendance()
  } finally {
    saving.value = false
  }
}

watch(leaveVisible, (v) => {
  if (v) resetLeave()
})
watch(tab, (t) => {
  if (t === 'schedule') loadSchedules()
  else if (t === 'leave') loadLeaves()
  else if (t === 'shift') loadShifts()
  else loadAttendance()
})

onMounted(async () => {
  try {
    const emp = await http.get('/employees/options', { storeId: auth.currentStoreId || undefined })
    employees.value = Array.isArray(emp) ? emp : emp?.records || []
  } catch {
    employees.value = []
  }
  loadSchedules()
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.week-wrap {
  overflow-x: auto;
}
.week-table {
  width: 100%;
  border-collapse: collapse;
  min-width: 900px;
  th,
  td {
    border: 1px solid var(--gd-border);
    padding: 8px;
    vertical-align: top;
    font-size: 13px;
    text-align: center;
  }
  th {
    background: #f8f9fd;
    color: var(--gd-ink-2);
    font-weight: 500;
    &.today {
      background: var(--gd-primary-soft);
      color: var(--gd-primary-dark);
    }
  }
  .emp-col {
    width: 110px;
    text-align: left;
    white-space: nowrap;
  }
  td {
    min-width: 116px;
  }
}
.shift-chip {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 2px;
  padding: 4px 6px;
  border-radius: 8px;
  font-size: 12px;
  margin-bottom: 4px;
  background: #efedff;
  color: #5646e8;
  &.EVENING {
    background: #e9f6ff;
    color: #2a7fd4;
  }
  &.MIDDLE {
    background: #fff1e6;
    color: #c97c0a;
  }
  &.REST {
    background: #f1f2f8;
    color: #8b91a8;
  }
}
.del-btn {
  color: inherit;
  padding: 0;
  height: auto;
  font-size: 14px;
}
</style>
