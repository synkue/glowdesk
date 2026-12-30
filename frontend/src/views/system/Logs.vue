<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">日志管理</h1>
        <p class="page-desc">登录日志与操作审计日志</p>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="登录日志" name="login" />
        <el-tab-pane label="操作日志" name="oper" />
      </el-tabs>

      <div class="toolbar">
        <el-input v-model="query.keyword" :placeholder="tab === 'login' ? '账号 / IP' : '操作人 / 模块 / 请求地址'" clearable style="width: 230px" @keyup.enter="search" />
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table v-if="tab === 'login'" :data="rows" stripe v-loading="loading">
        <el-table-column label="时间" min-width="150"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
        <el-table-column prop="username" label="账号" min-width="110" />
        <el-table-column prop="userType" label="用户类型" width="100" />
        <el-table-column prop="ip" label="IP" min-width="130" />
        <el-table-column label="状态" width="85">
          <template #default="{ row }">
            <el-tag :type="isSuccess(row.status) ? 'success' : 'danger'" effect="light" round>{{ isSuccess(row.status) ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="message" label="消息" min-width="150" />
        <el-table-column prop="userAgent" label="终端" min-width="200" show-overflow-tooltip />
      </el-table>

      <el-table v-else :data="rows" stripe v-loading="loading">
        <el-table-column label="时间" min-width="150"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
        <el-table-column prop="username" label="操作人" width="100" />
        <el-table-column prop="module" label="模块" width="110" />
        <el-table-column prop="operation" label="操作" width="130" />
        <el-table-column label="请求" min-width="240">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" style="margin-right: 6px">{{ row.requestMethod }}</el-tag>{{ row.requestUri }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="isSuccess(row.status) ? 'success' : 'danger'" effect="light" round>{{ isSuccess(row.status) ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="costMs" label="耗时(ms)" width="90" />
        <el-table-column prop="ip" label="IP" min-width="120" />
        <el-table-column prop="errorMsg" label="错误信息" min-width="160" show-overflow-tooltip />
        <el-table-column label="详情" width="80" fixed="right">
          <template #default="{ row }"><el-button link type="primary" @click="openDetail(row)">查看</el-button></template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>

    <el-drawer v-model="detailVisible" title="操作日志详情" size="520px">
      <div v-if="detail" class="log-detail">
        <div class="row"><span class="muted">操作人</span><span>{{ detail.username }}</span></div>
        <div class="row"><span class="muted">模块 / 操作</span><span>{{ detail.module }} · {{ detail.operation }}</span></div>
        <div class="row"><span class="muted">请求</span><span>{{ detail.requestMethod }} {{ detail.requestUri }}</span></div>
        <div class="row"><span class="muted">状态</span><span>{{ isSuccess(detail.status) ? '成功' : '失败' }}</span></div>
        <div class="row"><span class="muted">耗时</span><span>{{ detail.costMs }} ms</span></div>
        <div class="row"><span class="muted">IP</span><span>{{ detail.ip || '-' }}</span></div>
        <div class="row"><span class="muted">时间</span><span>{{ fmtDateTime(detail.createdAt) }}</span></div>
        <div v-if="detail.errorMsg" class="row"><span class="muted">错误信息</span><span class="err">{{ detail.errorMsg }}</span></div>
        <div class="panel-title" style="margin-top: 14px">请求参数</div>
        <pre class="code-box">{{ pretty(detail.requestParams) }}</pre>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { fmtDateTime } from '@/utils/format'

const tab = ref('login')
const loading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ keyword: '', page: 1, size: 10 })
const detailVisible = ref(false)
const detail = ref<any>(null)

function isSuccess(status: any) {
  return status === 1 || status === '1' || status === 'SUCCESS' || status === true
}
function pretty(v: any) {
  if (!v) return '-'
  try {
    return JSON.stringify(typeof v === 'string' ? JSON.parse(v) : v, null, 2)
  } catch {
    return String(v)
  }
}
function openDetail(row: any) {
  detail.value = row
  detailVisible.value = true
}

async function load() {
  loading.value = true
  try {
    const res = await http.get(tab.value === 'login' ? '/system/logs/login' : '/system/logs/oper', query)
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
function onTab() {
  rows.value = []
  total.value = 0
  query.page = 1
  query.keyword = ''
  load()
}
onMounted(load)
</script>

<style scoped lang="scss">
.log-detail {
  display: flex;
  flex-direction: column;
  gap: 10px;
  font-size: 13px;
  .row {
    display: grid;
    grid-template-columns: 100px 1fr;
    gap: 8px;
  }
  .err {
    color: var(--gd-rose);
  }
}
.code-box {
  background: #f8f9fd;
  border-radius: 10px;
  padding: 12px;
  font-size: 12px;
  overflow-x: auto;
  white-space: pre-wrap;
  word-break: break-all;
  margin: 0;
  max-height: 300px;
}
</style>
