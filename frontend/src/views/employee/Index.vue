<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">员工管理</h1>
        <p class="page-desc">员工档案、所属门店与可服务项目（技能）</p>
      </div>
      <el-button v-if="auth.hasPerm('employee:edit')" type="primary" :icon="Plus" @click="openEdit()">新增员工</el-button>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="姓名 / 手机号 / 工号" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-model="query.storeId" placeholder="所属门店" clearable style="width: 150px" @change="search">
          <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 110px" @change="search">
          <el-option label="在职" :value="1" />
          <el-option label="离职" :value="0" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="员工" min-width="170">
          <template #default="{ row }">
            <div class="emp-cell">
              <div class="avatar">{{ (row.name || '?').slice(0, 1) }}</div>
              <div>
                <div class="strong">{{ row.name }} <span class="muted small">{{ row.employeeNo || '' }}</span></div>
                <div class="muted small">{{ row.phone || '-' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="position" label="岗位" width="110" />
        <el-table-column prop="level" label="级别" width="100" />
        <el-table-column prop="storeName" label="所属门店" min-width="130" />
        <el-table-column label="入职日期" width="110"><template #default="{ row }">{{ fmtDate(row.hireDate) }}</template></el-table-column>
        <el-table-column label="底薪" width="100"><template #default="{ row }">{{ money(row.baseSalary) }}</template></el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="isOn(row.status) ? 'success' : 'info'" effect="light" round>{{ isOn(row.status) ? '在职' : '离职' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="auth.hasPerm('employee:edit')" label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="openSkills(row)">服务项目</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑员工' : '新增员工'" width="640px" destroy-on-close>
      <el-form :model="form" label-width="90px">
        <div class="grid-2">
          <el-form-item label="姓名" required><el-input v-model="form.name" /></el-form-item>
          <el-form-item label="工号"><el-input v-model="form.employeeNo" placeholder="不填自动生成" /></el-form-item>
          <el-form-item label="性别">
            <el-select v-model="form.gender" style="width: 100%">
              <el-option label="女" value="FEMALE" />
              <el-option label="男" value="MALE" />
            </el-select>
          </el-form-item>
          <el-form-item label="手机号"><el-input v-model="form.phone" maxlength="11" /></el-form-item>
          <el-form-item label="所属门店" required>
            <el-select v-model="form.storeId" style="width: 100%">
              <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="岗位">
            <el-select v-model="form.position" filterable allow-create style="width: 100%">
              <el-option v-for="p in POSITIONS" :key="p" :label="p" :value="p" />
            </el-select>
          </el-form-item>
          <el-form-item label="级别">
            <el-select v-model="form.level" style="width: 100%">
              <el-option v-for="l in LEVELS" :key="l" :label="l" :value="l" />
            </el-select>
          </el-form-item>
          <el-form-item label="底薪"><el-input-number v-model="form.baseSalary" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          <el-form-item label="入职日期"><el-date-picker v-model="form.hireDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
          <el-form-item label="状态">
            <el-switch v-model="form.enabled" active-text="在职" inactive-text="离职" />
          </el-form-item>
        </div>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="skillVisible" :title="`可服务项目 · ${skillTarget?.name || ''}`" width="560px" destroy-on-close>
      <div class="form-tip" style="margin-bottom: 10px">勾选该员工可以提供的服务项目，预约与收银开单时会按此匹配员工。</div>
      <el-checkbox-group v-model="skillIds" class="skill-grid">
        <el-checkbox v-for="s in services" :key="s.id" :value="s.id" border>{{ s.name }}</el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="skillVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveSkills">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { fmtDate, money, todayStr } from '@/utils/format'

const POSITIONS = ['美容师', '美发师', '店长', '收银员', '顾问', '前台', '保洁', '其他']
const LEVELS = ['初级', '中级', '高级', '资深', '首席']

const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const stores = ref<any[]>([])
const services = ref<any[]>([])
const query = reactive<any>({ keyword: '', storeId: null, status: '', page: 1, size: 10 })
const editVisible = ref(false)
const form = reactive<any>({})
const skillVisible = ref(false)
const skillTarget = ref<any>(null)
const skillIds = ref<number[]>([])

function isOn(v: any) {
  return v === 1 || v === '1' || v === true
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/employees', query)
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
  query.storeId = null
  query.status = ''
  search()
}

function openEdit(row?: any) {
  Object.assign(form, {
    id: row?.id || null,
    storeId: row?.storeId || auth.currentStoreId || stores.value[0]?.id || null,
    employeeNo: row?.employeeNo || '',
    name: row?.name || '',
    gender: row?.gender || 'FEMALE',
    phone: row?.phone || '',
    position: row?.position || '美容师',
    level: row?.level || '中级',
    avatar: row?.avatar || '',
    baseSalary: Number(row?.baseSalary ?? 0),
    hireDate: row?.hireDate || todayStr(),
    remark: row?.remark || '',
    enabled: row ? isOn(row.status) : true,
  })
  editVisible.value = true
}
async function save() {
  if (!form.name) return ElMessage.warning('请输入员工姓名')
  if (!form.storeId) return ElMessage.warning('请选择所属门店')
  saving.value = true
  try {
    const body = { ...form, status: form.enabled ? 1 : 0 }
    if (form.id) await http.put(`/employees/${form.id}`, body)
    else await http.post('/employees', body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
async function remove(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除员工「${row.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/employees/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // ignore
  }
}

async function openSkills(row: any) {
  skillTarget.value = row
  skillIds.value = []
  skillVisible.value = true
  try {
    const detail = await http.get(`/employees/${row.id}`)
    skillIds.value = detail?.serviceIds || []
  } catch {
    skillIds.value = []
  }
}
async function saveSkills() {
  saving.value = true
  try {
    await http.put(`/employees/${skillTarget.value.id}/services`, { serviceIds: skillIds.value })
    ElMessage.success('服务项目已保存')
    skillVisible.value = false
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  load()
  try {
    const [st, sv] = await Promise.all([http.get('/stores/options').catch(() => []), http.get('/services/options').catch(() => [])])
    stores.value = Array.isArray(st) ? st : st?.records || []
    services.value = Array.isArray(sv) ? sv : sv?.records || []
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
.emp-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.avatar {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #8f7bff, #f26b9a);
  color: #fff;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.skill-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
  max-height: 320px;
  overflow-y: auto;
  .el-checkbox {
    margin-right: 0;
    width: 100%;
  }
}
</style>
