<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">AI 智能分析</h1>
        <p class="page-desc">客户流失预警、客户画像洞察与门店经营诊断，规则引擎兜底、可接入大模型增强</p>
      </div>
      <div class="toolbar" style="margin: 0">
        <el-tag :type="overview.llmAvailable ? 'success' : 'info'" effect="light" round>{{ overview.llmAvailable ? '大模型已就绪' : '规则引擎模式' }}</el-tag>
        <el-button :icon="Refresh" @click="loadOverview">刷新</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card" style="--kpi-color: #6d5efc">
        <div class="kpi-label">高风险流失客户</div>
        <div class="kpi-value">{{ overview.highRiskCustomers ?? '-' }}</div>
        <div class="kpi-sub">流失风险分 ≥ 70</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #f6a723">
        <div class="kpi-label">中风险流失客户</div>
        <div class="kpi-value">{{ overview.mediumRiskCustomers ?? '-' }}</div>
        <div class="kpi-sub">流失风险分 40 ~ 69</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #2dbfa0">
        <div class="kpi-label">AI 模型</div>
        <div class="kpi-value small-val">{{ overview.config?.model || '-' }}</div>
        <div class="kpi-sub">{{ overview.config?.provider || 'OPENAI_COMPATIBLE' }} · {{ overview.config?.enabled ? '已启用' : '未启用' }}</div>
      </div>
      <div class="kpi-card" style="--kpi-color: #5aa9f8">
        <div class="kpi-label">累计调用次数</div>
        <div class="kpi-value">{{ overview.totalCalls ?? 0 }}</div>
        <div class="kpi-sub">Key 环境变量 {{ overview.config?.apiKeyEnv || '-' }}（{{ overview.config?.apiKeyConfigured ? '已配置' : '未配置' }}）</div>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab">
        <el-tab-pane label="门店经营诊断" name="diagnosis" />
        <el-tab-pane label="流失客户预警" name="churn" />
        <el-tab-pane label="AI 配置" name="config" />
        <el-tab-pane label="调用日志" name="logs" />
      </el-tabs>

      <!-- 诊断 -->
      <template v-if="tab === 'diagnosis'">
        <div class="toolbar">
          <el-checkbox v-model="useLlm" border :disabled="!overview.llmAvailable">使用大模型增强（{{ overview.llmAvailable ? '可用' : '不可用，将使用规则引擎' }}）</el-checkbox>
          <el-button type="primary" :icon="MagicStick" :loading="diagnosing" @click="runDiagnosis">生成经营诊断</el-button>
        </div>
        <div v-if="diagnosis" class="diag">
          <div class="diag-summary">
            <div class="diag-head">
              <span class="strong">诊断结论</span>
              <span class="muted small">{{ fmtDateTime(diagnosis.generatedAt) }} · 模型 {{ diagnosis.model || 'RULE_ENGINE' }}</span>
            </div>
            <p class="diag-summary-text">{{ diagnosis.summary || '暂无结论' }}</p>
          </div>
          <div class="grid-2">
            <div class="diag-panel">
              <div class="panel-title">经营亮点</div>
              <ul class="diag-list">
                <li v-for="(h, i) in diagnosis.highlights || []" :key="i">{{ h }}</li>
                <li v-if="!(diagnosis.highlights || []).length" class="muted">暂无</li>
              </ul>
            </div>
            <div class="diag-panel">
              <div class="panel-title">改进建议</div>
              <ul class="diag-list">
                <li v-for="(s, i) in diagnosis.suggestions || []" :key="i">{{ s }}</li>
                <li v-if="!(diagnosis.suggestions || []).length" class="muted">暂无</li>
              </ul>
            </div>
          </div>
        </div>
        <el-empty v-else description="点击「生成经营诊断」，基于当前门店经营数据输出 AI 诊断报告" :image-size="80" />
      </template>

      <!-- 流失预警 -->
      <template v-if="tab === 'churn'">
        <div class="toolbar">
          <el-select v-model="churnLimit" style="width: 150px" @change="loadChurn">
            <el-option label="风险最高的 10 位" :value="10" />
            <el-option label="风险最高的 20 位" :value="20" />
            <el-option label="风险最高的 50 位" :value="50" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="loadChurn">刷新分析</el-button>
        </div>
        <el-table :data="churnRows" stripe v-loading="loading">
          <el-table-column label="客户" min-width="140">
            <template #default="{ row }">
              <div class="strong">{{ row.name }}</div>
              <div class="muted small">{{ row.phone }}</div>
            </template>
          </el-table-column>
          <el-table-column label="风险分" width="130">
            <template #default="{ row }">
              <div class="risk-wrap">
                <el-progress :percentage="Number(row.churnRiskScore || 0)" :stroke-width="8" :show-text="false" :color="riskColor(row.churnRiskScore)" style="flex: 1" />
                <b :style="{ color: riskColor(row.churnRiskScore) }">{{ row.churnRiskScore }}</b>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="风险等级" width="95">
            <template #default="{ row }">
              <el-tag :type="row.churnRiskLevel === 'HIGH' ? 'danger' : row.churnRiskLevel === 'MEDIUM' ? 'warning' : 'success'" effect="light" round size="small">{{ RISK_LABEL[row.churnRiskLevel] || row.churnRiskLevel }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="消费画像" min-width="190">
            <template #default="{ row }">
              <div>累计消费 {{ money(row.totalConsumeAmount) }} · {{ row.totalConsumeCount || 0 }} 次</div>
              <div class="muted small">余额 {{ money(row.balance) }} · 积分 {{ row.points || 0 }} · 活跃卡 {{ row.activeCards ?? 0 }} 张</div>
            </template>
          </el-table-column>
          <el-table-column label="未到店" width="90">
            <template #default="{ row }">{{ row.daysSinceLastConsume != null ? row.daysSinceLastConsume + ' 天' : '-' }}</template>
          </el-table-column>
          <el-table-column label="AI 洞察摘要" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.insightSummary || '-' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openInsight(row)">查看洞察</el-button>
              <el-button v-if="auth.hasPerm('ai:analyze')" link type="primary" @click="analyze(row)">重新分析</el-button>
              <el-button link type="primary" @click="router.push({ path: '/crm/customers', query: { customerId: row.customerId } })">档案</el-button>
            </template>
          </el-table-column>
        </el-table>
      </template>

      <!-- 配置 -->
      <template v-if="tab === 'config'">
        <div class="form-tip" style="margin-bottom: 12px">
          AI 密钥不落库、不返显，仅从服务器环境变量读取（字段 apiKeyEnv 指定变量名）。未启用或未配置密钥时，系统自动使用本地规则引擎，不影响使用。
        </div>
        <el-form :model="configForm" label-width="130px" style="max-width: 620px">
          <el-form-item label="服务商">
            <el-select v-model="configForm.provider" style="width: 100%">
              <el-option label="OpenAI 兼容接口" value="OPENAI_COMPATIBLE" />
              <el-option label="DeepSeek" value="DEEPSEEK" />
            </el-select>
          </el-form-item>
          <el-form-item label="接口地址"><el-input v-model="configForm.baseUrl" placeholder="https://api.deepseek.com/v1" /></el-form-item>
          <el-form-item label="模型名称"><el-input v-model="configForm.model" placeholder="deepseek-chat" /></el-form-item>
          <el-form-item label="密钥环境变量">
            <el-input v-model="configForm.apiKeyEnv" placeholder="GLOWDESK_AI_API_KEY" />
            <div class="form-tip">当前是否已检测到该环境变量：{{ overview.config?.apiKeyConfigured ? '是' : '否' }}</div>
          </el-form-item>
          <el-form-item label="超时时间(ms)"><el-input-number v-model="configForm.timeoutMs" :min="1000" :max="120000" :step="1000" style="width: 100%" /></el-form-item>
          <el-form-item label="输入单价/1K"><el-input-number v-model="configForm.inputPricePer1k" :min="0" :precision="4" :step="0.001" style="width: 100%" /></el-form-item>
          <el-form-item label="输出单价/1K"><el-input-number v-model="configForm.outputPricePer1k" :min="0" :precision="4" :step="0.001" style="width: 100%" /></el-form-item>
          <el-form-item label="启用大模型"><el-switch v-model="configForm.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
          <el-form-item v-if="auth.hasPerm('ai:config')">
            <el-button type="primary" :loading="saving" @click="saveConfig">保存配置</el-button>
          </el-form-item>
        </el-form>
      </template>

      <!-- 调用日志 -->
      <template v-if="tab === 'logs'">
        <div class="toolbar">
          <el-select v-model="lq.scene" placeholder="场景" clearable style="width: 140px" @change="searchLogs">
            <el-option label="客户洞察" value="CUSTOMER_INSIGHT" />
            <el-option label="门店诊断" value="DIAGNOSIS" />
          </el-select>
          <el-select v-model="lq.status" placeholder="调用状态" clearable style="width: 140px" @change="searchLogs">
            <el-option label="成功" value="SUCCESS" />
            <el-option label="跳过（规则兜底）" value="SKIPPED" />
            <el-option label="失败" value="FAILED" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchLogs">查询</el-button>
        </div>
        <el-table :data="logs" stripe v-loading="loading">
          <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
          <el-table-column prop="scene" label="场景" width="140" />
          <el-table-column prop="model" label="模型" width="130" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 'SUCCESS' ? 'success' : row.status === 'FAILED' ? 'danger' : 'info'" effect="light" round>{{ LOG_STATUS[row.status] || row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="Tokens" width="130">
            <template #default="{ row }">{{ row.promptTokens ?? 0 }} / {{ row.completionTokens ?? 0 }}</template>
          </el-table-column>
          <el-table-column prop="costMs" label="耗时(ms)" width="90" />
          <el-table-column prop="errorMsg" label="错误/跳过原因" min-width="200" show-overflow-tooltip />
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="lq.page" v-model:page-size="lq.size" :total="logTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadLogs" />
        </div>
      </template>
    </div>

    <!-- 洞察详情 -->
    <el-dialog v-model="insightVisible" title="AI 客户洞察" width="620px" destroy-on-close>
      <div v-if="insight" v-loading="insightLoading">
        <div class="insight-head">
          <div>
            <div class="strong" style="font-size: 16px">{{ insight.customerName || insightRow?.name }}</div>
            <div class="muted small">{{ insightRow?.phone }} · 模型 {{ insight.model || 'RULE_ENGINE' }} · {{ fmtDateTime(insight.generatedAt) }}</div>
          </div>
          <div class="insight-risk">
            <span class="muted small">流失风险</span>
            <b :style="{ color: riskColor(insight.churnRiskScore) }">{{ insight.churnRiskScore }} 分 · {{ RISK_LABEL[insight.churnRiskLevel] || insight.churnRiskLevel }}</b>
          </div>
        </div>
        <div class="insight-section">
          <div class="panel-title">客户画像</div>
          <div class="portrait">
            <div v-for="(v, k) in parsePortrait(insight.portraitJson)" :key="k" class="portrait-item">
              <span class="muted small">{{ k }}</span>
              <b>{{ v }}</b>
            </div>
          </div>
        </div>
        <div class="insight-section">
          <div class="panel-title">洞察摘要</div>
          <p class="insight-text">{{ insight.insightSummary || '-' }}</p>
        </div>
        <div class="insight-section">
          <div class="panel-title">跟进建议</div>
          <p class="insight-text">{{ insight.followUpAdvice || '-' }}</p>
        </div>
      </div>
      <template #footer>
        <el-button @click="insightVisible = false">关闭</el-button>
        <el-button v-if="auth.hasPerm('ai:analyze') && insightRow" type="primary" :loading="insightLoading" @click="reanalyzeInDialog">重新分析</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { MagicStick, Refresh, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { fmtDateTime, money } from '@/utils/format'

const RISK_LABEL: Record<string, string> = { HIGH: '高风险', MEDIUM: '中风险', LOW: '低风险' }
const LOG_STATUS: Record<string, string> = { SUCCESS: '成功', SKIPPED: '已跳过', FAILED: '失败' }

const auth = useAuthStore()
const router = useRouter()
const tab = ref('diagnosis')
const loading = ref(false)
const saving = ref(false)
const diagnosing = ref(false)
const useLlm = ref(false)

const overview = ref<any>({})
const diagnosis = ref<any>(null)
const churnRows = ref<any[]>([])
const churnLimit = ref(20)
const configForm = reactive<any>({})

const logs = ref<any[]>([])
const logTotal = ref(0)
const lq = reactive<any>({ scene: '', status: '', page: 1, size: 10 })

const insightVisible = ref(false)
const insightLoading = ref(false)
const insight = ref<any>(null)
const insightRow = ref<any>(null)

function riskColor(score: any) {
  const n = Number(score || 0)
  if (n >= 70) return '#f56c6c'
  if (n >= 40) return '#f6a723'
  return '#2dbfa0'
}
function parsePortrait(v: any) {
  if (!v) return {}
  if (typeof v === 'object') return v
  try {
    return JSON.parse(v)
  } catch {
    return { 画像: String(v) }
  }
}

async function loadOverview() {
  try {
    overview.value = await http.get('/ai/overview')
    const c = overview.value.config || {}
    Object.assign(configForm, {
      provider: c.provider || 'OPENAI_COMPATIBLE',
      baseUrl: c.baseUrl || '',
      model: c.model || '',
      apiKeyEnv: c.apiKeyEnv || 'GLOWDESK_AI_API_KEY',
      timeoutMs: Number(c.timeoutMs ?? 30000),
      inputPricePer1k: Number(c.inputPricePer1k ?? 0),
      outputPricePer1k: Number(c.outputPricePer1k ?? 0),
      enabled: c.enabled === true,
    })
    if (!overview.value.llmAvailable) useLlm.value = false
  } catch {
    // ignore
  }
}
async function runDiagnosis() {
  diagnosing.value = true
  try {
    diagnosis.value = await http.get('/ai/diagnosis', { llm: useLlm.value ? true : false })
  } finally {
    diagnosing.value = false
  }
}
async function loadChurn() {
  loading.value = true
  try {
    churnRows.value = (await http.get('/ai/churn-customers', { limit: churnLimit.value })) || []
  } finally {
    loading.value = false
  }
}
async function loadLogs() {
  loading.value = true
  try {
    const res = await http.get('/ai/call-logs', lq)
    logs.value = res?.records || []
    logTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchLogs() {
  lq.page = 1
  loadLogs()
}

async function saveConfig() {
  saving.value = true
  try {
    await http.put('/ai/config', configForm)
    ElMessage.success('AI 配置已保存')
    loadOverview()
  } finally {
    saving.value = false
  }
}

async function openInsight(row: any) {
  insightRow.value = row
  insightVisible.value = true
  insightLoading.value = true
  insight.value = { ...row, portraitJson: row.portraitJson, insightSummary: row.insightSummary, followUpAdvice: row.followUpAdvice }
  try {
    insight.value = await http.get(`/ai/customers/${row.customerId}/insight`)
  } catch {
    // 可能尚未生成，保留列表行数据
  } finally {
    insightLoading.value = false
  }
}
async function analyze(row: any) {
  try {
    await http.post(`/ai/customers/${row.customerId}/insight?llm=${overview.value.llmAvailable ? 'true' : 'false'}`)
    ElMessage.success('分析完成')
    loadChurn()
  } catch {
    // ignore
  }
}
async function reanalyzeInDialog() {
  if (!insightRow.value) return
  insightLoading.value = true
  try {
    insight.value = await http.post(`/ai/customers/${insightRow.value.customerId}/insight?llm=${overview.value.llmAvailable ? 'true' : 'false'}`)
    ElMessage.success('已重新分析')
    loadChurn()
  } finally {
    insightLoading.value = false
  }
}

watch(tab, (t) => {
  if (t === 'churn') loadChurn()
  else if (t === 'logs') loadLogs()
})

onMounted(loadOverview)
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.small-val {
  font-size: 18px !important;
  line-height: 1.6 !important;
  word-break: break-all;
}
.diag {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.diag-summary {
  background: linear-gradient(135deg, #f6f5ff, #fff5f9);
  border-radius: 14px;
  padding: 16px 18px;
}
.diag-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}
.diag-summary-text {
  margin: 0;
  line-height: 1.7;
  font-size: 14px;
  white-space: pre-wrap;
}
.diag-panel {
  background: #f9f9fe;
  border-radius: 12px;
  padding: 14px 16px;
  border: 1px solid #f0f0f8;
}
.diag-list {
  margin: 0;
  padding-left: 18px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
  line-height: 1.6;
}
.risk-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
}
.insight-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border-radius: 12px;
  background: #f8f9fd;
  margin-bottom: 12px;
}
.insight-risk {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
}
.insight-section {
  margin-bottom: 12px;
}
.portrait {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  gap: 8px;
}
.portrait-item {
  background: #f8f9fd;
  border-radius: 10px;
  padding: 8px 10px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 13px;
}
.insight-text {
  margin: 0;
  line-height: 1.7;
  font-size: 13px;
  white-space: pre-wrap;
  background: #f9f9fe;
  border-radius: 10px;
  padding: 10px 12px;
}
</style>
