<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">角色权限</h1>
        <p class="page-desc">配置角色菜单权限与数据范围（全部 / 本门店 / 仅本人）</p>
      </div>
      <el-button v-if="auth.hasPerm('system:role:edit')" type="primary" :icon="Plus" @click="openEdit()">新增角色</el-button>
    </div>

    <div class="page-card">
      <el-table :data="rows" stripe v-loading="loading">
        <el-table-column label="角色" min-width="170">
          <template #default="{ row }">
            <div class="strong">{{ row.roleName }}</div>
            <div class="muted small">{{ row.roleCode }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="220" show-overflow-tooltip />
        <el-table-column label="数据范围" width="110">
          <template #default="{ row }">
            <el-tag size="small" effect="light" round :type="row.dataScope === 'ALL' ? 'success' : row.dataScope === 'STORE' ? 'primary' : 'info'">{{ SCOPE_LABELS[row.dataScope] || row.dataScope }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="菜单权限数" width="110">
          <template #default="{ row }">{{ (row.menuIds || []).length }} 项</template>
        </el-table-column>
        <el-table-column label="状态" width="85">
          <template #default="{ row }">
            <el-tag :type="isOn(row.status) ? 'success' : 'info'" effect="light" round>{{ isOn(row.status) ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="auth.hasPerm('system:role:edit')" label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑角色' : '新增角色'" width="680px" destroy-on-close>
      <el-form :model="form" label-width="90px">
        <div class="grid-2">
          <el-form-item label="角色编码" required><el-input v-model="form.roleCode" :disabled="!!form.id" placeholder="如 STORE_MANAGER" /></el-form-item>
          <el-form-item label="角色名称" required><el-input v-model="form.roleName" /></el-form-item>
          <el-form-item label="数据范围" required>
            <el-select v-model="form.dataScope" style="width: 100%">
              <el-option label="全部数据" value="ALL" />
              <el-option label="本门店数据" value="STORE" />
              <el-option label="仅本人数据" value="OWN" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
          </el-form-item>
        </div>
        <el-form-item label="角色说明"><el-input v-model="form.description" /></el-form-item>
        <el-form-item label="菜单权限">
          <div class="tree-box">
            <div class="tree-tools">
              <el-button size="small" @click="checkAll(true)">全选</el-button>
              <el-button size="small" @click="checkAll(false)">清空</el-button>
              <el-button size="small" @click="expandAll(true)">展开</el-button>
              <el-button size="small" @click="expandAll(false)">折叠</el-button>
            </div>
            <el-tree
              ref="treeRef"
              :data="menuTree"
              :props="{ label: 'menuName', children: 'children' }"
              node-key="id"
              show-checkbox
              default-expand-all
              :default-checked-keys="form.menuIds"
              :render-content="renderNode"
            />
          </div>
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
import { h, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, ElTag } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const SCOPE_LABELS: Record<string, string> = { ALL: '全部数据', STORE: '本门店', OWN: '仅本人' }
const TYPE_LABELS: Record<string, string> = { DIR: '目录', MENU: '菜单', BUTTON: '按钮' }

const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const menuTree = ref<any[]>([])
const editVisible = ref(false)
const form = reactive<any>({})
const treeRef = ref<any>(null)

function isOn(v: any) {
  return v === 1 || v === '1' || v === true
}
function renderNode(_h: any, { data }: any) {
  return h('span', { class: 'tree-node' }, [
    h('span', data.menuName),
    h(ElTag, { size: 'small', effect: 'plain', type: data.menuType === 'BUTTON' ? 'warning' : data.menuType === 'DIR' ? 'info' : 'primary', style: 'margin-left:6px' }, () => TYPE_LABELS[data.menuType] || data.menuType),
    data.perms ? h('span', { class: 'perms' }, data.perms) : null,
  ])
}
function flatten(nodes: any[], out: any[] = []) {
  for (const n of nodes || []) {
    out.push(n)
    if (n.children?.length) flatten(n.children, out)
  }
  return out
}
function checkAll(checked: boolean) {
  const all = flatten(menuTree.value).map((n) => n.id)
  treeRef.value?.setCheckedKeys(checked ? all : [])
}
function expandAll(expand: boolean) {
  const nodesMap = treeRef.value?.store?.nodesMap || {}
  Object.values(nodesMap).forEach((node: any) => {
    node.expanded = expand
  })
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/system/roles')
    rows.value = Array.isArray(res) ? res : res?.records || []
  } finally {
    loading.value = false
  }
}
async function loadMenus() {
  try {
    const res = await http.get('/system/menus/tree', { withButtons: true })
    menuTree.value = Array.isArray(res) ? res : []
  } catch {
    menuTree.value = []
  }
}
function openEdit(row?: any) {
  Object.assign(form, {
    id: row?.id || null,
    roleCode: row?.roleCode || '',
    roleName: row?.roleName || '',
    description: row?.description || '',
    dataScope: row?.dataScope || 'STORE',
    enabled: row ? isOn(row.status) : true,
    menuIds: row?.menuIds ? [...row.menuIds] : [],
  })
  editVisible.value = true
  nextTick(() => {
    // 仅设置叶子节点，父节点由半选自动推导
    const all = flatten(menuTree.value)
    const parentIds = new Set(all.filter((n) => n.children?.length).map((n) => n.id))
    const leafIds = (form.menuIds || []).filter((id: number) => !parentIds.has(id))
    treeRef.value?.setCheckedKeys(leafIds)
  })
}
async function save() {
  if (!form.roleCode || !form.roleName) return ElMessage.warning('请填写角色编码与名称')
  const checked: number[] = treeRef.value?.getCheckedKeys() || []
  const half: number[] = treeRef.value?.getHalfCheckedKeys() || []
  saving.value = true
  try {
    const body: any = {
      id: form.id,
      roleCode: form.roleCode,
      roleName: form.roleName,
      description: form.description,
      dataScope: form.dataScope,
      status: form.enabled ? 1 : 0,
      menuIds: [...checked, ...half],
    }
    if (body.id) await http.put(`/system/roles/${body.id}`, body)
    else await http.post('/system/roles', body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
async function remove(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除角色「${row.roleName}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/system/roles/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // ignore
  }
}

onMounted(() => {
  load()
  loadMenus()
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.tree-box {
  width: 100%;
  border: 1px solid var(--gd-border);
  border-radius: 10px;
  padding: 10px;
  max-height: 340px;
  overflow-y: auto;
}
.tree-tools {
  display: flex;
  gap: 6px;
  margin-bottom: 8px;
}
:deep(.tree-node) {
  display: inline-flex;
  align-items: center;
  font-size: 13px;
}
:deep(.perms) {
  margin-left: 6px;
  font-size: 11px;
  color: var(--gd-ink-3);
}
</style>
