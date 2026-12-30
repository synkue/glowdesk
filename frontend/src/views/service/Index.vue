<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">服务项目</h1>
        <p class="page-desc">服务分类、项目价格、时长与门店差异化定价</p>
      </div>
      <el-button v-if="auth.hasPerm('service:edit')" type="primary" :icon="Plus" @click="openEdit()">新增服务</el-button>
    </div>

    <div class="svc-layout">
      <div class="page-card cat-panel">
        <div class="panel-title" style="justify-content: space-between">
          <span>服务分类</span>
          <el-button v-if="auth.hasPerm('service:edit')" link type="primary" :icon="Plus" @click="openCat()">添加</el-button>
        </div>
        <div class="cat-list">
          <div class="cat-item" :class="{ active: !query.categoryId }" @click="pickCat(null)">
            <span>全部项目</span>
          </div>
          <div v-for="c in categories" :key="c.id" class="cat-item" :class="{ active: query.categoryId === c.id }" @click="pickCat(c.id)">
            <span>{{ c.name }}</span>
            <span class="cat-ops">
              <template v-if="auth.hasPerm('service:edit')">
                <el-icon @click.stop="openCat(c)"><Edit /></el-icon>
                <el-icon @click.stop="removeCat(c)"><Delete /></el-icon>
              </template>
            </span>
          </div>
        </div>
      </div>

      <div class="page-card" style="min-width: 0">
        <div class="toolbar">
          <el-input v-model="query.keyword" placeholder="项目名称" clearable style="width: 200px" @keyup.enter="search" />
          <el-select v-model="query.status" placeholder="状态" clearable style="width: 110px" @change="search">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        </div>
        <el-table :data="rows" stripe v-loading="loading">
          <el-table-column label="服务项目" min-width="180">
            <template #default="{ row }">
              <div class="strong">{{ row.name }}</div>
              <div class="muted small">{{ row.categoryName || categoryName(row.categoryId) }} · {{ row.durationMinutes || 0 }} 分钟</div>
            </template>
          </el-table-column>
          <el-table-column label="标准价 / 会员价" min-width="150">
            <template #default="{ row }">
              <div class="money">{{ money(row.standardPrice) }}</div>
              <div class="muted small">会员 {{ money(row.memberPrice) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="描述" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ row.description || '-' }}</template>
          </el-table-column>
          <el-table-column prop="sortOrder" label="排序" width="70" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="isOn(row.status) ? 'success' : 'info'" effect="light" round>{{ isOn(row.status) ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column v-if="auth.hasPerm('service:edit')" label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="primary" @click="openPrices(row)">门店价格</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
        </div>
      </div>
    </div>

    <!-- 服务编辑 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑服务' : '新增服务'" width="620px" destroy-on-close>
      <el-form :model="form" label-width="96px">
        <div class="grid-2">
          <el-form-item label="服务名称" required><el-input v-model="form.name" /></el-form-item>
          <el-form-item label="服务分类" required>
            <el-select v-model="form.categoryId" style="width: 100%">
              <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="服务时长" required>
            <el-input-number v-model="form.durationMinutes" :min="10" :max="600" :step="10" style="width: 100%" />
          </el-form-item>
          <el-form-item label="排序"><el-input-number v-model="form.sortOrder" :min="0" style="width: 100%" /></el-form-item>
          <el-form-item label="标准价" required><el-input-number v-model="form.standardPrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          <el-form-item label="会员价" required><el-input-number v-model="form.memberPrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="项目描述"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分类 -->
    <el-dialog v-model="catVisible" :title="catForm.id ? '编辑分类' : '新增分类'" width="420px" destroy-on-close>
      <el-form :model="catForm" label-width="80px">
        <el-form-item label="分类名称" required><el-input v-model="catForm.name" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="catForm.sortOrder" :min="0" style="width: 100%" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="catForm.enabled" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="catVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCat">保存</el-button>
      </template>
    </el-dialog>

    <!-- 门店价格 -->
    <el-dialog v-model="priceVisible" :title="`门店价格 · ${priceTarget?.name || ''}`" width="620px" destroy-on-close>
      <el-table :data="priceRows" size="small">
        <el-table-column prop="storeName" label="门店" min-width="140" />
        <el-table-column label="标准价" width="160">
          <template #default="{ row }"><el-input-number v-model="row.standardPrice" :min="0" :precision="2" size="small" controls-position="right" style="width: 100%" /></template>
        </el-table-column>
        <el-table-column label="会员价" width="160">
          <template #default="{ row }"><el-input-number v-model="row.memberPrice" :min="0" :precision="2" size="small" controls-position="right" style="width: 100%" /></template>
        </el-table-column>
        <el-table-column label="启用" width="70">
          <template #default="{ row }"><el-switch v-model="row.enabled" size="small" /></template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="priceVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePrices">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Edit, Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { money } from '@/utils/format'

const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const categories = ref<any[]>([])
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ keyword: '', categoryId: null, status: '', page: 1, size: 10 })

const editVisible = ref(false)
const form = reactive<any>({})
const catVisible = ref(false)
const catForm = reactive<any>({})
const priceVisible = ref(false)
const priceTarget = ref<any>(null)
const priceRows = ref<any[]>([])

function isOn(v: any) {
  return v === 1 || v === '1' || v === true
}
function categoryName(id: number) {
  return categories.value.find((c) => c.id === id)?.name || '-'
}

async function loadCategories() {
  categories.value = (await http.get('/services/categories')) || []
}
async function load() {
  loading.value = true
  try {
    const res = await http.get('/services', query)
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
function pickCat(id: number | null) {
  query.categoryId = id
  search()
}

function openEdit(row?: any) {
  Object.assign(form, {
    id: row?.id || null,
    categoryId: row?.categoryId || categories.value[0]?.id || null,
    name: row?.name || '',
    imageUrl: row?.imageUrl || '',
    durationMinutes: Number(row?.durationMinutes ?? 60),
    standardPrice: Number(row?.standardPrice ?? 0),
    memberPrice: Number(row?.memberPrice ?? 0),
    description: row?.description || '',
    sortOrder: Number(row?.sortOrder ?? 0),
    enabled: row ? isOn(row.status) : true,
  })
  editVisible.value = true
}
async function save() {
  if (!form.name) return ElMessage.warning('请输入服务名称')
  if (!form.categoryId) return ElMessage.warning('请选择服务分类')
  if (form.memberPrice === null || form.memberPrice === undefined) return ElMessage.warning('请输入会员价')
  saving.value = true
  try {
    const body = { ...form, status: form.enabled ? 1 : 0 }
    if (form.id) await http.put(`/services/${form.id}`, body)
    else await http.post('/services', body)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}
async function remove(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除服务「${row.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/services/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // ignore
  }
}

function openCat(c?: any) {
  Object.assign(catForm, { id: c?.id || null, name: c?.name || '', sortOrder: Number(c?.sortOrder ?? 0), enabled: c ? isOn(c.status) : true })
  catVisible.value = true
}
async function saveCat() {
  if (!catForm.name) return ElMessage.warning('请输入分类名称')
  saving.value = true
  try {
    const body = { name: catForm.name, sortOrder: catForm.sortOrder, status: catForm.enabled ? 1 : 0 }
    if (catForm.id) await http.put(`/services/categories/${catForm.id}`, body)
    else await http.post('/services/categories', body)
    ElMessage.success('保存成功')
    catVisible.value = false
    loadCategories()
    load()
  } finally {
    saving.value = false
  }
}
async function removeCat(c: any) {
  try {
    await ElMessageBox.confirm(`确定删除分类「${c.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/services/categories/${c.id}`)
    ElMessage.success('已删除')
    if (query.categoryId === c.id) query.categoryId = null
    loadCategories()
    load()
  } catch {
    // ignore
  }
}

async function openPrices(row: any) {
  priceTarget.value = row
  const [stores, detail] = await Promise.all([
    http.get('/stores/options').catch(() => []),
    http.get(`/services/${row.id}`).catch(() => null),
  ])
  const existing: any[] = detail?.storePrices || []
  priceRows.value = (stores || []).map((s: any) => {
    const ex = existing.find((p) => p.storeId === s.id)
    return {
      storeId: s.id,
      storeName: s.name,
      standardPrice: Number(ex?.standardPrice ?? row.standardPrice ?? 0),
      memberPrice: Number(ex?.memberPrice ?? row.memberPrice ?? 0),
      enabled: ex ? ex.enabled !== false : true,
    }
  })
  priceVisible.value = true
}
async function savePrices() {
  saving.value = true
  try {
    await http.put(`/services/${priceTarget.value.id}/store-prices`, { items: priceRows.value })
    ElMessage.success('门店价格已保存')
    priceVisible.value = false
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadCategories().catch(() => {})
  load()
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.svc-layout {
  display: grid;
  grid-template-columns: 220px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
.cat-panel {
  padding: 16px;
}
.cat-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.cat-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px;
  border-radius: 8px;
  font-size: 13px;
  cursor: pointer;
  color: var(--gd-ink-2);
  &:hover {
    background: #f6f6fc;
  }
  &.active {
    background: var(--gd-primary-soft);
    color: var(--gd-primary-dark);
    font-weight: 600;
  }
}
.cat-ops {
  display: none;
  gap: 6px;
  color: var(--gd-ink-3);
  .cat-item:hover & {
    display: inline-flex;
  }
}
@media (max-width: 900px) {
  .svc-layout {
    grid-template-columns: 1fr;
  }
  .cat-list {
    flex-direction: row;
    flex-wrap: wrap;
  }
}
</style>
