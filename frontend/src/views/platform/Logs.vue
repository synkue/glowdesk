<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">平台日志</h1>
        <p class="page-desc">查看平台管理员的登录记录与操作审计日志</p>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab" @tab-change="onTabChange">
        <el-tab-pane label="登录日志" name="login" />
        <el-tab-pane label="操作日志" name="oper" />
      </el-tabs>

      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="账号 / IP / 关键字" clearable style="width: 220px" @keyup.enter="search" />
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table v-if="tab === 'login'" :data="rows" stripe v-loading="loading">
        <el-table-column label="时间" min-width="150"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
        <el-table-column prop="username" label="账号" min-width="110" />
        <el-table-column prop="userType" label="用户类型" width="100" />
        <el-table-column prop="ip" label="IP" min-width="130" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'SUCCESS' || row.status === 1 || row.status === '1' ? 'success' : 'danger'" effect="light" round>{{ row.status === 'SUCCESS' || row.status === 1 || row.status === '1' ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="message" label="消息" min-width="160" />
        <el-table-column prop="userAgent" label="终端" min-width="200" show-overflow-tooltip />
      </el-table>

      <el-table v-else :data="rows" stripe v-loading="loading">
        <el-table-column label="时间" min-width="150"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
        <el-table-column prop="username" label="操作人" min-width="100" />
        <el-table-column prop="module" label="模块" width="110" />
        <el-table-column prop="operation" label="操作" min-width="120" />
        <el-table-column label="请求" min-width="240">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" style="margin-right: 6px">{{ row.requestMethod }}</el-tag>{{ row.requestUri }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 || row.status === '1' || row.status === 'SUCCESS' ? 'success' : 'danger'" effect="light" round>{{ row.status === 1 || row.status === '1' || row.status === 'SUCCESS' ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="costMs" label="耗时(ms)" width="90" />
        <el-table-column prop="errorMsg" label="错误" min-width="160" show-overflow-tooltip />
      </el-table>

      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" />
      </div>
    </div>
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

async function load() {
  loading.value = true
  try {
    const res = await http.get(tab.value === 'login' ? '/platform/logs/login' : '/platform/logs/oper', query)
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
function onTabChange() {
  rows.value = []
  total.value = 0
  query.page = 1
  load()
}
onMounted(load)
</script>
