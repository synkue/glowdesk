<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">用户管理</h1>
        <p class="page-desc">租户后台账号，分配角色、岗位与可管理门店</p>
      </div>
      <el-button v-if="auth.hasPerm('system:user:edit')" type="primary" :icon="Plus" @click="openEdit()">新增用户</el-button>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="账号 / 昵称 / 手机号" clearable style="width: 220px" @keyup.enter="search" />
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="用户" min-width="170">
          <template #default="{ row }">
            <div class="user-cell">
              <div class="avatar">{{ (row.nickname || row.username || '?').slice(0, 1) }}</div>
              <div>
                <div class="strong">{{ row.nickname || row.username }}</div>
                <div class="muted small">{{ row.username }} · {{ row.phone || '-' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" min-width="150">
          <template #default="{ row }">
            <el-tag v-for="r in row.roleNames || []" :key="r" size="small" effect="light" round style="margin: 0 4px 4px 0">{{ r }}</el-tag>
            <span v-if="!(row.roleNames || []).length" class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="可管门店" min-width="140">
          <template #default="{ row }">
            <span v-for="id in row.storeIds || []" :key="id" class="muted small" style="margin-right: 6px">{{ storeName(id) }}</span>
            <span v-if="!(row.storeIds || []).length" class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="85">
          <template #default="{ row }">
            <el-tag :type="isOn(row.status) ? 'success' : 'danger'" effect="light" round>{{ isOn(row.status) ? '正常' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最近登录" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.lastLoginAt) }}</template></el-table-column>
        <el-table-column v-if="auth.hasPerm('system:user:edit')" label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="resetPwd(row)">重置密码</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑用户' : '新增用户'" width="640px" destroy-on-close>
      <el-form :model="form" label-width="90px">
        <div class="grid-2">
          <el-form-item label="登录账号" required><el-input v-model="form.username" :disabled="!!form.id" placeholder="字母数字下划线" /></el-form-item>
          <el-form-item v-if="!form.id" label="登录密码" required><el-input v-model="form.password" show-password placeholder="至少 6 位" /></el-form-item>
          <el-form-item label="昵称" required><el-input v-model="form.nickname" /></el-form-item>
          <el-form-item label="手机号"><el-input v-model="form.phone" maxlength="11" /></el-form-item>
          <el-form-item label="邮箱"><el-input v-model="form.email" /></el-form-item>
          <el-form-item label="性别">
            <el-select v-model="form.gender" style="width: 100%">
              <el-option label="女" value="FEMALE" />
              <el-option label="男" value="MALE" />
              <el-option label="保密" value="UNKNOWN" />
            </el-select>
          </el-form-item>
          <el-form-item label="关联员工">
            <el-select v-model="form.employeeId" clearable filterable placeholder="可选，关联员工业绩" style="width: 100%">
              <el-option v-for="e in employees" :key="e.id" :label="`${e.name}（${e.position || ''}）`" :value="e.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-switch v-model="form.enabled" active-text="正常" inactive-text="停用" />
          </el-form-item>
        </div>
        <el-form-item label="分配角色" required>
          <el-select v-model="form.roleIds" multiple style="width: 100%">
            <el-option v-for="r in roles" :key="r.id" :label="`${r.roleName}（${r.dataScope === 'ALL' ? '全部' : r.dataScope === 'STORE' ? '本门店' : '仅本人'}）`" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="可管门店">
          <el-select v-model="form.storeIds" multiple placeholder="不选时按数据权限" style="width: 100%">
            <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="岗位">
          <el-select v-model="form.postIds" multiple style="width: 100%">
            <el-option v-for="p in posts" :key="p.id" :label="p.postName" :value="p.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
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
import { fmtDateTime } from '@/utils/format'

const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ keyword: '', page: 1, size: 10 })
const editVisible = ref(false)
const form = reactive<any>({})
const roles = ref<any[]>([])
const employees = ref<any[]>([])
const stores = ref<any[]>([])
const posts = ref<any[]>([])

function isOn(v: any) {
  return v === 1 || v === '1' || v === true
}
function storeName(id: number) {
  return stores.value.find((s) => s.id === id)?.name || `#${id}`
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/system/users', query)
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
  search()
}

function openEdit(row?: any) {
  Object.assign(form, {
    id: row?.id || null,
    username: row?.username || '',
    password: '',
    nickname: row?.nickname || '',
    phone: row?.phone || '',
    email: row?.email || '',
    gender: row?.gender || 'FEMALE',
    employeeId: row?.employeeId || null,
    enabled: row ? isOn(row.status) : true,
    roleIds: row?.roleIds || [],
    postIds: row?.postIds || [],
    storeIds: row?.storeIds || [],
  })
  editVisible.value = true
}
async function save() {
  if (!form.username) return ElMessage.warning('请输入登录账号')
  if (!form.id && !form.password) return ElMessage.warning('请输入登录密码')
  if (!form.nickname) return ElMessage.warning('请输入昵称')
  if (!form.roleIds?.length) return ElMessage.warning('请至少分配一个角色')
  saving.value = true
  try {
    const body = { ...form, status: form.enabled ? 1 : 0 }
    if (body.id) {
      delete body.password
      await http.put(`/system/users/${body.id}`, body)
    } else {
      await http.post('/system/users', body)
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
async function resetPwd(row: any) {
  try {
    const { value } = await ElMessageBox.prompt(`为用户「${row.username}」设置新密码`, '重置密码', { inputType: 'password', inputPlaceholder: '至少 6 位', inputValidator: (v: string) => (!v || v.length < 6 ? '密码至少 6 位' : true), confirmButtonText: '确定', cancelButtonText: '取消' })
    await http.put(`/system/users/${row.id}/password`, { password: value })
    ElMessage.success('密码已重置')
  } catch {
    // ignore
  }
}
async function remove(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除用户「${row.username}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/system/users/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // ignore
  }
}

onMounted(async () => {
  load()
  try {
    const [r, e, s, p] = await Promise.all([
      http.get('/system/roles').catch(() => []),
      http.get('/employees/options').catch(() => []),
      http.get('/stores/options').catch(() => []),
      http.get('/system/posts/options').catch(() => []),
    ])
    roles.value = Array.isArray(r) ? r : r?.records || []
    employees.value = Array.isArray(e) ? e : e?.records || []
    stores.value = Array.isArray(s) ? s : s?.records || []
    posts.value = Array.isArray(p) ? p : []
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
.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.avatar {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #6d5efc, #8f7bff);
  color: #fff;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
</style>
