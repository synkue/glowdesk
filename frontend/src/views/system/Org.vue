<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">部门岗位</h1>
        <p class="page-desc">组织部门树与岗位档案管理</p>
      </div>
    </div>

    <div class="grid-2">
      <div class="page-card">
        <div class="toolbar">
          <span class="panel-title" style="margin: 0">部门</span>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('system:dept:edit')" size="small" type="primary" :icon="Plus" @click="openDept()">新增部门</el-button>
        </div>
        <el-table :data="depts" row-key="id" :tree-props="{ children: 'children' }" default-expand-all v-loading="loading">
          <el-table-column prop="deptName" label="部门名称" min-width="160" />
          <el-table-column prop="leader" label="负责人" width="100" />
          <el-table-column prop="phone" label="电话" width="120" />
          <el-table-column prop="sortOrder" label="排序" width="70" />
          <el-table-column v-if="auth.hasPerm('system:dept:edit')" label="操作" width="170">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDept(null, row.id)">新增子部门</el-button>
              <el-button link type="primary" @click="openDept(row)">编辑</el-button>
              <el-button link type="danger" @click="removeDept(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="page-card">
        <div class="toolbar">
          <span class="panel-title" style="margin: 0">岗位</span>
          <div class="grow"></div>
          <el-input v-model="postKeyword" placeholder="岗位名称" clearable size="small" style="width: 140px" @keyup.enter="loadPosts" @clear="loadPosts" />
          <el-button v-if="auth.hasPerm('system:dept:edit')" size="small" type="primary" :icon="Plus" @click="openPost()">新增岗位</el-button>
        </div>
        <el-table :data="posts" stripe v-loading="loading">
          <el-table-column label="岗位" min-width="140">
            <template #default="{ row }">
              <div class="strong">{{ row.postName }}</div>
              <div class="muted small">{{ row.postCode }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="sortOrder" label="排序" width="70" />
          <el-table-column label="状态" width="80">
            <template #default="{ row }"><el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="light" round>{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="120" />
          <el-table-column v-if="auth.hasPerm('system:dept:edit')" label="操作" width="120">
            <template #default="{ row }">
              <el-button link type="primary" @click="openPost(row)">编辑</el-button>
              <el-button link type="danger" @click="removePost(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <el-dialog v-model="deptVisible" :title="deptForm.id ? '编辑部门' : '新增部门'" width="480px" destroy-on-close>
      <el-form :model="deptForm" label-width="90px">
        <el-form-item label="上级部门">
          <el-select v-model="deptForm.parentId" style="width: 100%">
            <el-option label="顶级部门" :value="0" />
            <el-option v-for="d in parentDepts" :key="d.id" :label="`${'　'.repeat(d.level)}${d.deptName}`" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="部门名称" required><el-input v-model="deptForm.deptName" /></el-form-item>
        <div class="grid-2">
          <el-form-item label="负责人"><el-input v-model="deptForm.leader" /></el-form-item>
          <el-form-item label="联系电话"><el-input v-model="deptForm.phone" /></el-form-item>
          <el-form-item label="排序"><el-input-number v-model="deptForm.sortOrder" :min="0" style="width: 100%" /></el-form-item>
          <el-form-item label="状态"><el-switch v-model="deptForm.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="deptVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveDept">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="postVisible" :title="postForm.id ? '编辑岗位' : '新增岗位'" width="460px" destroy-on-close>
      <el-form :model="postForm" label-width="90px">
        <div class="grid-2">
          <el-form-item label="岗位编码" required><el-input v-model="postForm.postCode" placeholder="如 BEAUTICIAN" /></el-form-item>
          <el-form-item label="岗位名称" required><el-input v-model="postForm.postName" /></el-form-item>
          <el-form-item label="排序"><el-input-number v-model="postForm.sortOrder" :min="0" style="width: 100%" /></el-form-item>
          <el-form-item label="状态"><el-switch v-model="postForm.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
        </div>
        <el-form-item label="备注"><el-input v-model="postForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="postVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePost">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const depts = ref<any[]>([])
const posts = ref<any[]>([])
const postKeyword = ref('')
const deptVisible = ref(false)
const deptForm = reactive<any>({})
const postVisible = ref(false)
const postForm = reactive<any>({})

function flatten(nodes: any[], level = 0, out: any[] = []) {
  for (const n of nodes || []) {
    out.push({ ...n, level })
    if (n.children?.length) flatten(n.children, level + 1, out)
  }
  return out
}
const parentDepts = computed(() => flatten(depts.value).filter((d) => d.id !== deptForm.id))

async function loadDepts() {
  loading.value = true
  try {
    depts.value = (await http.get('/system/depts')) || []
  } finally {
    loading.value = false
  }
}
async function loadPosts() {
  loading.value = true
  try {
    posts.value = (await http.get('/system/posts', { keyword: postKeyword.value || undefined })) || []
  } finally {
    loading.value = false
  }
}
function openDept(row?: any, parentId?: number) {
  Object.assign(deptForm, {
    id: row?.id || null,
    parentId: row ? row.parentId || 0 : parentId || 0,
    deptName: row?.deptName || '',
    leader: row?.leader || '',
    phone: row?.phone || '',
    sortOrder: Number(row?.sortOrder ?? 0),
    enabled: row ? row.status === 1 || row.status === '1' : true,
  })
  deptVisible.value = true
}
async function saveDept() {
  if (!deptForm.deptName) return ElMessage.warning('请输入部门名称')
  saving.value = true
  try {
    const body = { ...deptForm, parentId: deptForm.parentId || 0, status: deptForm.enabled ? 1 : 0 }
    if (body.id) await http.put(`/system/depts/${body.id}`, body)
    else await http.post('/system/depts', body)
    ElMessage.success('保存成功')
    deptVisible.value = false
    loadDepts()
  } finally {
    saving.value = false
  }
}
async function removeDept(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除部门「${row.deptName}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/system/depts/${row.id}`)
    ElMessage.success('已删除')
    loadDepts()
  } catch {
    // ignore
  }
}

function openPost(row?: any) {
  Object.assign(postForm, {
    id: row?.id || null,
    postCode: row?.postCode || '',
    postName: row?.postName || '',
    sortOrder: Number(row?.sortOrder ?? 0),
    remark: row?.remark || '',
    enabled: row ? row.status === 1 || row.status === '1' : true,
  })
  postVisible.value = true
}
async function savePost() {
  if (!postForm.postCode || !postForm.postName) return ElMessage.warning('请填写岗位编码与名称')
  saving.value = true
  try {
    const body = { ...postForm, status: postForm.enabled ? 1 : 0 }
    if (body.id) await http.put(`/system/posts/${body.id}`, body)
    else await http.post('/system/posts', body)
    ElMessage.success('保存成功')
    postVisible.value = false
    loadPosts()
  } finally {
    saving.value = false
  }
}
async function removePost(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除岗位「${row.postName}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/system/posts/${row.id}`)
    ElMessage.success('已删除')
    loadPosts()
  } catch {
    // ignore
  }
}

onMounted(() => {
  loadDepts()
  loadPosts()
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
</style>
