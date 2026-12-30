<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">菜单管理</h1>
        <p class="page-desc">系统菜单与权限点（租户端只读，平台管理员可维护租户端菜单）</p>
      </div>
      <el-button v-if="auth.isPlatform" type="primary" :icon="Plus" @click="openEdit()">新增菜单</el-button>
    </div>

    <div class="page-card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="菜单名称 / 权限标识" clearable style="width: 220px" />
        <el-button @click="expandAll(true)">全部展开</el-button>
        <el-button @click="expandAll(false)">全部折叠</el-button>
      </div>
      <el-table ref="tableRef" :data="filteredTree" row-key="id" :tree-props="{ children: 'children' }" default-expand-all v-loading="loading">
        <el-table-column label="菜单名称" min-width="220">
          <template #default="{ row }">
            <span class="strong">{{ row.menuName }}</span>
            <el-tag v-if="row.menuType === 'DIR'" size="small" effect="plain" type="info" style="margin-left: 6px">目录</el-tag>
            <el-tag v-else-if="row.menuType === 'MENU'" size="small" effect="plain" style="margin-left: 6px">菜单</el-tag>
            <el-tag v-else size="small" effect="plain" type="warning" style="margin-left: 6px">按钮</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="perms" label="权限标识" min-width="190" />
        <el-table-column prop="path" label="路由地址" min-width="150" />
        <el-table-column prop="component" label="组件路径" min-width="180" show-overflow-tooltip />
        <el-table-column prop="icon" label="图标" width="110" />
        <el-table-column prop="sortOrder" label="排序" width="70" />
        <el-table-column label="可见" width="70">
          <template #default="{ row }">
            <el-tag :type="row.visible === false || row.visible === 0 ? 'info' : 'success'" size="small" effect="light" round>{{ row.visible === false || row.visible === 0 ? '隐藏' : '显示' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="75">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 || row.status === '1' ? 'success' : 'info'" size="small" effect="light" round>{{ row.status === 1 || row.status === '1' ? '正常' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="auth.isPlatform" label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.menuType !== 'BUTTON'" link type="primary" @click="openEdit(null, row.id)">新增子项</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑菜单' : '新增菜单'" width="600px" destroy-on-close>
      <el-form :model="form" label-width="90px">
        <el-form-item label="上级菜单">
          <el-select v-model="form.parentId" style="width: 100%">
            <el-option label="根目录（顶级）" :value="0" />
            <el-option v-for="m in parentOptions" :key="m.id" :label="`${'　'.repeat(m.level)}${m.menuName}`" :value="m.id" />
          </el-select>
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="菜单名称" required><el-input v-model="form.menuName" /></el-form-item>
          <el-form-item label="菜单类型" required>
            <el-select v-model="form.menuType" style="width: 100%">
              <el-option label="目录" value="DIR" />
              <el-option label="菜单" value="MENU" />
              <el-option label="按钮" value="BUTTON" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="form.menuType !== 'BUTTON'" label="路由地址"><el-input v-model="form.path" placeholder="如 /orders" /></el-form-item>
          <el-form-item v-if="form.menuType === 'MENU'" label="组件路径"><el-input v-model="form.component" placeholder="如 order/Index" /></el-form-item>
          <el-form-item label="权限标识"><el-input v-model="form.perms" placeholder="如 order:list" /></el-form-item>
          <el-form-item v-if="form.menuType !== 'BUTTON'" label="图标"><el-input v-model="form.icon" placeholder="Element Plus 图标名" /></el-form-item>
          <el-form-item label="排序"><el-input-number v-model="form.sortOrder" :min="0" style="width: 100%" /></el-form-item>
          <el-form-item label="状态"><el-switch v-model="form.enabled" active-text="正常" inactive-text="停用" /></el-form-item>
        </div>
        <el-form-item v-if="form.menuType !== 'BUTTON'" label="是否显示">
          <el-switch v-model="form.visible" active-text="显示" inactive-text="隐藏" />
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
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const tree = ref<any[]>([])
const keyword = ref('')
const tableRef = ref<any>(null)
const editVisible = ref(false)
const form = reactive<any>({})

function flatten(nodes: any[], level = 0, out: any[] = []) {
  for (const n of nodes || []) {
    out.push({ ...n, level })
    if (n.children?.length) flatten(n.children, level + 1, out)
  }
  return out
}
const parentOptions = computed(() => flatten(tree.value, 0).filter((m) => m.menuType !== 'BUTTON'))

function filterTree(nodes: any[], kw: string): any[] {
  const out: any[] = []
  for (const n of nodes || []) {
    const children = filterTree(n.children || [], kw)
    const hit = !kw || String(n.menuName || '').includes(kw) || String(n.perms || '').includes(kw) || String(n.path || '').includes(kw)
    if (hit || children.length) out.push({ ...n, children })
  }
  return out
}
const filteredTree = computed(() => filterTree(tree.value, keyword.value.trim()))

function expandAll(expand: boolean) {
  const nodesMap = tableRef.value?.store?.states?.lazyTreeNodeMap || {}
  // el-table tree 通过 toggleRowExpansion 控制
  for (const row of flatten(tree.value)) {
    tableRef.value?.toggleRowExpansion(row, expand)
  }
}

async function load() {
  loading.value = true
  try {
    tree.value = (await http.get('/system/menus/tree', { withButtons: true })) || []
  } finally {
    loading.value = false
  }
}
function openEdit(row?: any, parentId?: number) {
  Object.assign(form, {
    id: row?.id || null,
    parentId: row ? row.parentId || 0 : parentId || 0,
    menuName: row?.menuName || '',
    menuType: row?.menuType || (parentId ? 'MENU' : 'DIR'),
    path: row?.path || '',
    component: row?.component || '',
    perms: row?.perms || '',
    icon: row?.icon || '',
    sortOrder: Number(row?.sortOrder ?? 0),
    visible: row ? row.visible !== false && row.visible !== 0 : true,
    enabled: row ? row.status === 1 || row.status === '1' : true,
  })
  editVisible.value = true
}
async function save() {
  if (!form.menuName) return ElMessage.warning('请输入菜单名称')
  saving.value = true
  try {
    const body: any = {
      id: form.id,
      parentId: form.parentId || 0,
      menuName: form.menuName,
      menuType: form.menuType,
      path: form.menuType === 'BUTTON' ? null : form.path,
      component: form.menuType === 'MENU' ? form.component : null,
      perms: form.perms || null,
      icon: form.menuType === 'BUTTON' ? null : form.icon,
      sortOrder: form.sortOrder,
      visible: form.visible,
      status: form.enabled ? 1 : 0,
    }
    if (body.id) await http.put(`/system/menus/${body.id}`, body)
    else await http.post('/system/menus', body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
async function remove(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除菜单「${row.menuName}」？存在子菜单时无法删除。`, '删除确认', { type: 'warning' })
    await http.delete(`/system/menus/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // ignore
  }
}

onMounted(load)
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
</style>
