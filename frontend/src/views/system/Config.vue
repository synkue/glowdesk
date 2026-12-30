<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">字典与参数</h1>
        <p class="page-desc">系统数据字典与业务参数配置</p>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab">
        <el-tab-pane label="数据字典" name="dict" />
        <el-tab-pane label="系统参数" name="config" />
      </el-tabs>

      <!-- 字典 -->
      <div v-if="tab === 'dict'" class="dict-layout">
        <div class="dict-types">
          <div class="toolbar">
            <el-input v-model="typeKeyword" placeholder="字典名称 / 类型" clearable size="small" @keyup.enter="loadTypes" @clear="loadTypes" />
            <el-button v-if="canDictEdit" size="small" type="primary" :icon="Plus" @click="openType()">新增</el-button>
          </div>
          <div class="type-list" v-loading="loading">
            <div v-for="t in dictTypes" :key="t.id" class="type-item" :class="{ active: currentType === t.dictType }" @click="pickType(t)">
              <div>
                <div class="strong">{{ t.dictName }}</div>
                <div class="muted small">{{ t.dictType }}</div>
              </div>
              <el-dropdown v-if="canDictEdit" trigger="click" @command="(cmd: string) => onTypeCmd(cmd, t)">
                <el-icon @click.stop><MoreFilled /></el-icon>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="edit">编辑</el-dropdown-item>
                    <el-dropdown-item command="delete" divided>删除</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
            <el-empty v-if="!dictTypes.length" description="暂无字典" :image-size="60" />
          </div>
        </div>

        <div class="dict-data">
          <div class="toolbar">
            <span class="panel-title" style="margin: 0">{{ currentTypeObj?.dictName || '字典数据' }} <span class="muted small" style="font-weight: 400">{{ currentType }}</span></span>
            <div class="grow"></div>
            <el-button v-if="canDictEdit && currentType" size="small" type="primary" :icon="Plus" @click="openData()">新增字典项</el-button>
          </div>
          <el-table :data="dictData" stripe v-loading="loading">
            <el-table-column prop="dictLabel" label="标签" min-width="140" />
            <el-table-column prop="dictValue" label="键值" min-width="140" />
            <el-table-column prop="sortOrder" label="排序" width="70" />
            <el-table-column label="标签样式" width="100">
              <template #default="{ row }">
                <el-tag v-if="row.tagType" size="small" :type="(row.tagType as any) || 'info'" effect="light">{{ row.tagType }}</el-tag>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="80">
              <template #default="{ row }"><el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="light">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="140" />
            <el-table-column v-if="canDictEdit" label="操作" width="130">
              <template #default="{ row }">
                <el-button link type="primary" @click="openData(row)">编辑</el-button>
                <el-button link type="danger" @click="removeData(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </div>

      <!-- 参数 -->
      <template v-if="tab === 'config'">
        <div class="toolbar">
          <el-input v-model="configKeyword" placeholder="参数名 / 参数键" clearable style="width: 220px" @keyup.enter="loadConfigs" />
          <el-button type="primary" :icon="Search" @click="loadConfigs">查询</el-button>
          <div class="grow"></div>
          <el-button v-if="canConfigEdit" type="primary" :icon="Plus" @click="openConfig()">新增参数</el-button>
        </div>
        <el-table :data="configs" stripe v-loading="loading">
          <el-table-column prop="configName" label="参数名称" min-width="150" />
          <el-table-column prop="configKey" label="参数键" min-width="180" />
          <el-table-column prop="configValue" label="参数值" min-width="180" show-overflow-tooltip />
          <el-table-column prop="remark" label="说明" min-width="180" show-overflow-tooltip />
          <el-table-column v-if="canConfigEdit" label="操作" width="100">
            <template #default="{ row }"><el-button link type="danger" @click="removeConfig(row)">删除</el-button></template>
          </el-table-column>
        </el-table>
      </template>
    </div>

    <el-dialog v-model="typeVisible" :title="typeForm.id ? '编辑字典类型' : '新增字典类型'" width="460px" destroy-on-close>
      <el-form :model="typeForm" label-width="90px">
        <el-form-item label="字典名称" required><el-input v-model="typeForm.dictName" /></el-form-item>
        <el-form-item label="字典类型" required><el-input v-model="typeForm.dictType" :disabled="!!typeForm.id" placeholder="如 customer_source" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="typeForm.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="typeForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveType">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="dataVisible" :title="dataForm.id ? '编辑字典项' : '新增字典项'" width="480px" destroy-on-close>
      <el-form :model="dataForm" label-width="90px">
        <el-form-item label="所属字典"><el-input :model-value="currentType" disabled /></el-form-item>
        <el-form-item label="标签" required><el-input v-model="dataForm.dictLabel" /></el-form-item>
        <el-form-item label="键值" required><el-input v-model="dataForm.dictValue" /></el-form-item>
        <div class="grid-2">
          <el-form-item label="排序"><el-input-number v-model="dataForm.sortOrder" :min="0" style="width: 100%" /></el-form-item>
          <el-form-item label="状态"><el-switch v-model="dataForm.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
        </div>
        <el-form-item label="标签样式">
          <el-select v-model="dataForm.tagType" clearable style="width: 100%">
            <el-option label="primary" value="primary" />
            <el-option label="success" value="success" />
            <el-option label="warning" value="warning" />
            <el-option label="danger" value="danger" />
            <el-option label="info" value="info" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="dataForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dataVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveData">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="configVisible" title="新增参数" width="480px" destroy-on-close>
      <el-form :model="configForm" label-width="90px">
        <el-form-item label="参数名称" required><el-input v-model="configForm.configName" /></el-form-item>
        <el-form-item label="参数键" required><el-input v-model="configForm.configKey" placeholder="如 points.deduct_per_yuan" /></el-form-item>
        <el-form-item label="参数值" required><el-input v-model="configForm.configValue" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="configForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="configVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveConfig">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { MoreFilled, Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const tab = ref('dict')
const loading = ref(false)
const saving = ref(false)
const canDictEdit = computed(() => auth.hasPerm('system:dict:edit'))
const canConfigEdit = computed(() => auth.hasPerm('system:config:edit'))

const dictTypes = ref<any[]>([])
const typeKeyword = ref('')
const currentType = ref('')
const currentTypeObj = computed(() => dictTypes.value.find((t) => t.dictType === currentType.value))
const dictData = ref<any[]>([])
const typeVisible = ref(false)
const typeForm = reactive<any>({})
const dataVisible = ref(false)
const dataForm = reactive<any>({})

const configs = ref<any[]>([])
const configKeyword = ref('')
const configVisible = ref(false)
const configForm = reactive<any>({})

async function loadTypes() {
  loading.value = true
  try {
    dictTypes.value = (await http.get('/system/dicts/types', { keyword: typeKeyword.value || undefined })) || []
    if (!currentType.value && dictTypes.value.length) currentType.value = dictTypes.value[0].dictType
    if (currentType.value) loadData()
  } finally {
    loading.value = false
  }
}
async function loadData() {
  if (!currentType.value) {
    dictData.value = []
    return
  }
  loading.value = true
  try {
    dictData.value = (await http.get('/system/dicts/data', { dictType: currentType.value })) || []
  } finally {
    loading.value = false
  }
}
function pickType(t: any) {
  currentType.value = t.dictType
  loadData()
}
function onTypeCmd(cmd: string, t: any) {
  if (cmd === 'edit') openType(t)
  else removeType(t)
}
function openType(row?: any) {
  Object.assign(typeForm, { id: row?.id || null, dictName: row?.dictName || '', dictType: row?.dictType || '', remark: row?.remark || '', enabled: row ? row.status === 1 : true })
  typeVisible.value = true
}
async function saveType() {
  if (!typeForm.dictName || !typeForm.dictType) return ElMessage.warning('请填写字典名称与类型')
  saving.value = true
  try {
    const body = { ...typeForm, status: typeForm.enabled ? 1 : 0 }
    if (body.id) await http.put(`/system/dicts/types/${body.id}`, body)
    else await http.post('/system/dicts/types', body)
    ElMessage.success('保存成功')
    typeVisible.value = false
    loadTypes()
  } finally {
    saving.value = false
  }
}
async function removeType(t: any) {
  try {
    await ElMessageBox.confirm(`确定删除字典「${t.dictName}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/system/dicts/types/${t.id}`)
    ElMessage.success('已删除')
    if (currentType.value === t.dictType) currentType.value = ''
    loadTypes()
  } catch {
    // ignore
  }
}
function openData(row?: any) {
  Object.assign(dataForm, {
    id: row?.id || null,
    dictType: currentType.value,
    dictLabel: row?.dictLabel || '',
    dictValue: row?.dictValue || '',
    sortOrder: Number(row?.sortOrder ?? 0),
    tagType: row?.tagType || '',
    remark: row?.remark || '',
    enabled: row ? row.status === 1 : true,
  })
  dataVisible.value = true
}
async function saveData() {
  if (!dataForm.dictLabel || !dataForm.dictValue) return ElMessage.warning('请填写标签与键值')
  saving.value = true
  try {
    const body = { ...dataForm, dictType: currentType.value, status: dataForm.enabled ? 1 : 0 }
    if (body.id) await http.put(`/system/dicts/data/${body.id}`, body)
    else await http.post('/system/dicts/data', body)
    ElMessage.success('保存成功')
    dataVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}
async function removeData(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除字典项「${row.dictLabel}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/system/dicts/data/${row.id}`)
    ElMessage.success('已删除')
    loadData()
  } catch {
    // ignore
  }
}

async function loadConfigs() {
  loading.value = true
  try {
    configs.value = (await http.get('/system/configs', { keyword: configKeyword.value || undefined })) || []
  } finally {
    loading.value = false
  }
}
function openConfig() {
  Object.assign(configForm, { configKey: '', configValue: '', configName: '', remark: '' })
  configVisible.value = true
}
async function saveConfig() {
  if (!configForm.configKey || !configForm.configName || configForm.configValue === '') return ElMessage.warning('请完整填写参数')
  saving.value = true
  try {
    await http.post('/system/configs', configForm)
    ElMessage.success('保存成功')
    configVisible.value = false
    loadConfigs()
  } finally {
    saving.value = false
  }
}
async function removeConfig(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除参数「${row.configKey}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/system/configs/${row.id}`)
    ElMessage.success('已删除')
    loadConfigs()
  } catch {
    // ignore
  }
}

onMounted(() => {
  loadTypes()
  loadConfigs()
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.dict-layout {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
.type-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-height: 120px;
  max-height: 480px;
  overflow-y: auto;
}
.type-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 10px;
  cursor: pointer;
  font-size: 13px;
  &:hover {
    background: #f6f6fc;
  }
  &.active {
    background: var(--gd-primary-soft);
    .strong {
      color: var(--gd-primary-dark);
    }
  }
}
@media (max-width: 900px) {
  .dict-layout {
    grid-template-columns: 1fr;
  }
}
</style>
