<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">库存管理</h1>
        <p class="page-desc">商品档案、门店库存与预警、采购入库、库存调整与流水</p>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="tab" @tab-change="onTab">
        <el-tab-pane label="商品档案" name="products" />
        <el-tab-pane label="库存查询" name="stocks" />
        <el-tab-pane label="采购管理" name="purchases" />
        <el-tab-pane label="库存流水" name="records" />
        <el-tab-pane label="分类与供应商" name="base" />
      </el-tabs>

      <!-- 商品档案 -->
      <template v-if="tab === 'products'">
        <div class="toolbar">
          <el-input v-model="pq.keyword" placeholder="商品名称 / 编码" clearable style="width: 200px" @keyup.enter="searchProducts" />
          <el-select v-model="pq.categoryId" placeholder="商品分类" clearable style="width: 140px" @change="searchProducts">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchProducts">查询</el-button>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('inventory:edit')" type="primary" :icon="Plus" @click="openProduct()">新增商品</el-button>
        </div>
        <el-table :data="products" stripe v-loading="loading">
          <el-table-column label="商品" min-width="200">
            <template #default="{ row }">
              <div class="strong">{{ row.name }}</div>
              <div class="muted small">{{ row.skuCode || '-' }} · {{ row.categoryName || '-' }} · {{ row.spec || row.unit || '' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="成本价 / 零售价 / 会员价" min-width="180">
            <template #default="{ row }">
              <div>{{ money(row.costPrice) }} / <b>{{ money(row.retailPrice) }}</b> / {{ money(row.memberPrice) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="库存 / 预警" width="130">
            <template #default="{ row }">
              <span :class="Number(row.stockQty) <= Number(row.safetyStock) ? 'warn-text' : 'money'">{{ row.stockQty ?? 0 }}</span>
              <span class="muted small"> / {{ row.safetyStock ?? 0 }} {{ row.unit || '' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 || row.status === '1' ? 'success' : 'info'" effect="light" round>{{ row.status === 1 || row.status === '1' ? '在售' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column v-if="auth.hasPerm('inventory:edit')" label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openProduct(row)">编辑</el-button>
              <el-button link type="danger" @click="removeProduct(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="pq.page" v-model:page-size="pq.size" :total="productTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadProducts" />
        </div>
      </template>

      <!-- 库存查询 -->
      <template v-if="tab === 'stocks'">
        <div class="toolbar">
          <el-input v-model="sq.keyword" placeholder="商品名称 / 编码" clearable style="width: 200px" @keyup.enter="searchStocks" />
          <el-checkbox v-model="sq.lowStock" border @change="searchStocks">仅看库存预警</el-checkbox>
          <el-button type="primary" :icon="Search" @click="searchStocks">查询</el-button>
        </div>
        <el-table :data="stocks" stripe v-loading="loading">
          <el-table-column label="商品" min-width="200">
            <template #default="{ row }">
              <div class="strong">{{ row.productName }}</div>
              <div class="muted small">{{ row.skuCode || '-' }} · {{ row.spec || '' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="当前库存" width="130">
            <template #default="{ row }">
              <span class="stock-num" :class="{ low: Number(row.quantity) <= Number(row.safetyStock) }">{{ row.quantity ?? 0 }}</span>
              <span class="muted small"> {{ row.unit || '件' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="预警库存" width="100"><template #default="{ row }">{{ row.safetyStock ?? 0 }}</template></el-table-column>
          <el-table-column label="成本 / 零售价" min-width="140"><template #default="{ row }">{{ money(row.costPrice) }} / {{ money(row.retailPrice) }}</template></el-table-column>
          <el-table-column label="更新时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.updatedAt) }}</template></el-table-column>
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <el-button v-if="auth.hasPerm('inventory:adjust')" link type="primary" @click="openAdjust(row)">库存调整</el-button>
              <el-button link type="primary" @click="viewRecords(row)">流水</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="sq.page" v-model:page-size="sq.size" :total="stockTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadStocks" />
        </div>
      </template>

      <!-- 采购 -->
      <template v-if="tab === 'purchases'">
        <div class="toolbar">
          <el-select v-model="purQ.status" placeholder="状态" clearable style="width: 130px" @change="searchPurchases">
            <el-option label="待入库" value="PENDING" />
            <el-option label="已入库" value="CONFIRMED" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchPurchases">查询</el-button>
          <div class="grow"></div>
          <el-button v-if="auth.hasPerm('inventory:purchase')" type="primary" :icon="Plus" @click="openPurchase">新建采购单</el-button>
        </div>
        <el-table :data="purchases" stripe v-loading="loading">
          <el-table-column label="采购单号" min-width="180">
            <template #default="{ row }">
              <div class="strong">{{ row.purchaseNo }}</div>
              <div class="muted small">{{ fmtDateTime(row.createdAt) }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="supplierName" label="供应商" min-width="130" />
          <el-table-column label="采购明细" min-width="220">
            <template #default="{ row }">
              <span v-for="it in row.items || []" :key="it.id" class="muted small" style="margin-right: 8px">{{ it.productName }} ×{{ it.quantity }}</span>
            </template>
          </el-table-column>
          <el-table-column label="采购金额" width="120"><template #default="{ row }"><span class="money">{{ money(row.totalAmount) }}</span></template></el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 'CONFIRMED' ? 'success' : 'warning'" effect="light" round>{{ row.status === 'CONFIRMED' ? '已入库' : '待入库' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="入库时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.confirmedAt) }}</template></el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status !== 'CONFIRMED' && auth.hasPerm('inventory:purchase')" type="success" link @click="confirmPurchase(row)">确认入库</el-button>
              <span v-else class="muted small">{{ row.remark || '-' }}</span>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="purQ.page" v-model:page-size="purQ.size" :total="purchaseCount" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadPurchases" />
        </div>
      </template>

      <!-- 流水 -->
      <template v-if="tab === 'records'">
        <div class="toolbar">
          <el-select v-model="rq.recordType" placeholder="变动类型" clearable style="width: 140px" @change="searchRecords">
            <el-option v-for="(label, key) in STOCK_RECORD" :key="key" :label="label" :value="key" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="searchRecords">查询</el-button>
          <el-button v-if="rq.productId" @click="rq.productId = null; searchRecords()">清除商品筛选</el-button>
        </div>
        <el-table :data="records" stripe v-loading="loading">
          <el-table-column label="时间" min-width="140"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
          <el-table-column label="类型" width="110"><template #default="{ row }"><el-tag size="small" effect="light" round>{{ STOCK_RECORD[row.recordType] || row.recordType }}</el-tag></template></el-table-column>
          <el-table-column label="商品" min-width="140"><template #default="{ row }">{{ productName(row.productId) }}</template></el-table-column>
          <el-table-column label="变动数量" width="100">
            <template #default="{ row }"><span :class="Number(row.quantityChange) >= 0 ? 'plus' : 'minus'">{{ Number(row.quantityChange) > 0 ? '+' : '' }}{{ row.quantityChange }}</span></template>
          </el-table-column>
          <el-table-column label="变动前 → 变动后" width="150"><template #default="{ row }">{{ row.beforeQty }} → {{ row.afterQty }}</template></el-table-column>
          <el-table-column prop="bizNo" label="关联单号" min-width="150" />
          <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="rq.page" v-model:page-size="rq.size" :total="recordTotal" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadRecords" />
        </div>
      </template>

      <!-- 分类与供应商 -->
      <template v-if="tab === 'base'">
        <div class="grid-2">
          <div>
            <div class="toolbar">
              <span class="panel-title" style="margin: 0">商品分类</span>
              <div class="grow"></div>
              <el-button v-if="auth.hasPerm('inventory:edit')" size="small" type="primary" :icon="Plus" @click="openCategory()">新增分类</el-button>
            </div>
            <el-table :data="categories" stripe size="small">
              <el-table-column prop="name" label="分类名称" min-width="120" />
              <el-table-column prop="sortOrder" label="排序" width="70" />
              <el-table-column label="状态" width="80">
                <template #default="{ row }"><el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="light">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
              </el-table-column>
              <el-table-column v-if="auth.hasPerm('inventory:edit')" label="操作" width="120">
                <template #default="{ row }">
                  <el-button link type="primary" @click="openCategory(row)">编辑</el-button>
                  <el-button link type="danger" @click="removeCategory(row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
          <div>
            <div class="toolbar">
              <span class="panel-title" style="margin: 0">供应商</span>
              <div class="grow"></div>
              <el-button v-if="auth.hasPerm('inventory:edit')" size="small" type="primary" :icon="Plus" @click="openSupplier()">新增供应商</el-button>
            </div>
            <el-table :data="suppliers" stripe size="small" v-loading="loading">
              <el-table-column label="供应商" min-width="140">
                <template #default="{ row }">
                  <div class="strong">{{ row.name }}</div>
                  <div class="muted small">{{ row.contactName || '' }} {{ row.phone || '' }}</div>
                </template>
              </el-table-column>
              <el-table-column prop="address" label="地址" min-width="140" show-overflow-tooltip />
              <el-table-column v-if="auth.hasPerm('inventory:edit')" label="操作" width="120">
                <template #default="{ row }">
                  <el-button link type="primary" @click="openSupplier(row)">编辑</el-button>
                  <el-button link type="danger" @click="removeSupplier(row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </div>
      </template>
    </div>

    <!-- 商品编辑 -->
    <el-dialog v-model="productVisible" :title="productForm.id ? '编辑商品' : '新增商品'" width="620px" destroy-on-close>
      <el-form :model="productForm" label-width="90px">
        <div class="grid-2">
          <el-form-item label="商品名称" required><el-input v-model="productForm.name" /></el-form-item>
          <el-form-item label="商品编码"><el-input v-model="productForm.skuCode" placeholder="不填自动生成" /></el-form-item>
          <el-form-item label="商品分类" required>
            <el-select v-model="productForm.categoryId" style="width: 100%">
              <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="单位">
            <el-select v-model="productForm.unit" filterable allow-create style="width: 100%">
              <el-option v-for="u in ['件', '瓶', '盒', '支', '套', '盒装']" :key="u" :label="u" :value="u" />
            </el-select>
          </el-form-item>
          <el-form-item label="规格"><el-input v-model="productForm.spec" placeholder="如 500ml" /></el-form-item>
          <el-form-item label="成本价"><el-input-number v-model="productForm.costPrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          <el-form-item label="零售价" required><el-input-number v-model="productForm.retailPrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          <el-form-item label="会员价"><el-input-number v-model="productForm.memberPrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        </div>
        <el-form-item label="商品描述"><el-input v-model="productForm.description" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="productForm.enabled" active-text="在售" inactive-text="停用" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="productVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveProduct">保存</el-button>
      </template>
    </el-dialog>

    <!-- 库存调整 -->
    <el-dialog v-model="adjustVisible" title="库存调整" width="460px" destroy-on-close>
      <div v-if="adjustRow" class="brief">
        <span>{{ adjustRow.productName }}</span>
        <span class="muted">当前库存 <b>{{ adjustRow.quantity ?? 0 }}</b> {{ adjustRow.unit || '' }}</span>
      </div>
      <el-form :model="adjustForm" label-width="90px">
        <el-form-item label="调整数量" required>
          <el-input-number v-model="adjustForm.quantityChange" :step="1" style="width: 100%" />
          <div class="form-tip" style="width: 100%">正数增加库存（盘盈/补录），负数减少库存（盘亏/损耗）。</div>
        </el-form-item>
        <el-form-item label="调整原因" required><el-input v-model="adjustForm.remark" placeholder="如：盘点盘盈 / 破损报废" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAdjust">确认调整</el-button>
      </template>
    </el-dialog>

    <!-- 采购单 -->
    <el-dialog v-model="purchaseVisible" title="新建采购单" width="640px" destroy-on-close>
      <el-form :model="purchaseForm" label-width="90px">
        <div class="grid-2">
          <el-form-item label="供应商">
            <el-select v-model="purchaseForm.supplierId" clearable filterable style="width: 100%">
              <el-option v-for="s in supplierOptions" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="备注"><el-input v-model="purchaseForm.remark" /></el-form-item>
        </div>
        <el-form-item label="采购明细" required>
          <div class="item-rows">
            <div v-for="(it, i) in purchaseForm.items" :key="i" class="item-row">
              <el-select v-model="it.productId" filterable placeholder="选择商品" style="flex: 1; min-width: 160px" @change="onPurchaseProduct(it)">
                <el-option v-for="p in productOptions" :key="p.id" :label="`${p.name}（${p.skuCode || ''}）`" :value="p.id" />
              </el-select>
              <el-input-number v-model="it.quantity" :min="1" size="small" style="width: 95px" />
              <el-input-number v-model="it.costPrice" :min="0" :precision="2" size="small" style="width: 120px" />
              <el-button link type="danger" @click="purchaseForm.items.splice(i, 1)">删除</el-button>
            </div>
            <el-button size="small" :icon="Plus" @click="purchaseForm.items.push({ productId: null, quantity: 1, costPrice: 0 })">添加商品</el-button>
          </div>
        </el-form-item>
        <div class="purchase-total">合计：<b class="money">{{ money(purchaseTotal) }}</b></div>
      </el-form>
      <template #footer>
        <el-button @click="purchaseVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePurchase">保存采购单</el-button>
      </template>
    </el-dialog>

    <!-- 分类编辑 -->
    <el-dialog v-model="categoryVisible" :title="categoryForm.id ? '编辑分类' : '新增分类'" width="420px" destroy-on-close>
      <el-form :model="categoryForm" label-width="80px">
        <el-form-item label="分类名称" required><el-input v-model="categoryForm.name" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="categoryForm.sortOrder" :min="0" style="width: 100%" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="categoryForm.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="categoryVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCategory">保存</el-button>
      </template>
    </el-dialog>

    <!-- 供应商编辑 -->
    <el-dialog v-model="supplierVisible" :title="supplierForm.id ? '编辑供应商' : '新增供应商'" width="460px" destroy-on-close>
      <el-form :model="supplierForm" label-width="80px">
        <el-form-item label="名称" required><el-input v-model="supplierForm.name" /></el-form-item>
        <el-form-item label="联系人"><el-input v-model="supplierForm.contactName" /></el-form-item>
        <el-form-item label="电话"><el-input v-model="supplierForm.phone" /></el-form-item>
        <el-form-item label="地址"><el-input v-model="supplierForm.address" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="supplierForm.remark" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="supplierForm.enabled" active-text="合作中" inactive-text="停用" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="supplierVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveSupplier">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { http } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { STOCK_RECORD, fmtDateTime, money } from '@/utils/format'

const auth = useAuthStore()
const tab = ref('products')
const loading = ref(false)
const saving = ref(false)

const categories = ref<any[]>([])
const suppliers = ref<any[]>([])
const supplierOptions = ref<any[]>([])
const productOptions = ref<any[]>([])

const products = ref<any[]>([])
const productTotal = ref(0)
const pq = reactive<any>({ keyword: '', categoryId: null, page: 1, size: 10 })
const productVisible = ref(false)
const productForm = reactive<any>({})

const stocks = ref<any[]>([])
const stockTotal = ref(0)
const sq = reactive<any>({ keyword: '', lowStock: false, page: 1, size: 10 })
const adjustVisible = ref(false)
const adjustRow = ref<any>(null)
const adjustForm = reactive<any>({})

const purchases = ref<any[]>([])
const purchaseCount = ref(0)
const purQ = reactive<any>({ status: '', page: 1, size: 10 })
const purchaseVisible = ref(false)
const purchaseForm = reactive<any>({ items: [] })
const purchaseTotal = computed(() => purchaseForm.items.reduce((s: number, it: any) => s + Number(it.quantity || 0) * Number(it.costPrice || 0), 0))

const records = ref<any[]>([])
const recordTotal = ref(0)
const rq = reactive<any>({ productId: null as number | null, recordType: '', page: 1, size: 10 })

const categoryVisible = ref(false)
const categoryForm = reactive<any>({})
const supplierVisible = ref(false)
const supplierForm = reactive<any>({})

function productName(id: number) {
  return productOptions.value.find((p) => p.id === id)?.name || `#${id}`
}

async function loadProducts() {
  loading.value = true
  try {
    const res = await http.get('/inventory/products', pq)
    products.value = res?.records || []
    productTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchProducts() {
  pq.page = 1
  loadProducts()
}
async function loadStocks() {
  loading.value = true
  try {
    const res = await http.get('/inventory/stocks', sq)
    stocks.value = res?.records || []
    stockTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchStocks() {
  sq.page = 1
  loadStocks()
}
async function loadPurchases() {
  loading.value = true
  try {
    const res = await http.get('/inventory/purchases', purQ)
    purchases.value = res?.records || []
    purchaseCount.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchPurchases() {
  purQ.page = 1
  loadPurchases()
}
async function loadRecords() {
  loading.value = true
  try {
    const params: any = { ...rq }
    if (!params.productId) delete params.productId
    const res = await http.get('/inventory/stock-records', params)
    records.value = res?.records || []
    recordTotal.value = res?.total || 0
  } finally {
    loading.value = false
  }
}
function searchRecords() {
  rq.page = 1
  loadRecords()
}
function viewRecords(row: any) {
  rq.productId = row.productId
  tab.value = 'records'
  searchRecords()
}
async function loadBase() {
  try {
    const [cat, sup, supOpt] = await Promise.all([
      http.get('/inventory/categories').catch(() => []),
      http.get('/inventory/suppliers', { page: 1, size: 100 }).catch(() => ({ records: [] })),
      http.get('/inventory/suppliers/options').catch(() => []),
    ])
    categories.value = Array.isArray(cat) ? cat : []
    suppliers.value = sup?.records || []
    supplierOptions.value = Array.isArray(supOpt) ? supOpt : []
  } catch {
    // ignore
  }
}
function onTab() {
  if (tab.value === 'products') loadProducts()
  else if (tab.value === 'stocks') loadStocks()
  else if (tab.value === 'purchases') loadPurchases()
  else if (tab.value === 'records') loadRecords()
  else loadBase()
}

function openProduct(row?: any) {
  Object.assign(productForm, {
    id: row?.id || null,
    categoryId: row?.categoryId || categories.value[0]?.id || null,
    name: row?.name || '',
    skuCode: row?.skuCode || '',
    unit: row?.unit || '件',
    spec: row?.spec || '',
    costPrice: Number(row?.costPrice ?? 0),
    retailPrice: Number(row?.retailPrice ?? 0),
    memberPrice: Number(row?.memberPrice ?? 0),
    imageUrl: row?.imageUrl || '',
    description: row?.description || '',
    enabled: row ? row.status === 1 || row.status === '1' : true,
  })
  productVisible.value = true
}
async function saveProduct() {
  if (!productForm.name) return ElMessage.warning('请输入商品名称')
  if (!productForm.categoryId) return ElMessage.warning('请选择商品分类')
  saving.value = true
  try {
    const body = { ...productForm, status: productForm.enabled ? 1 : 0 }
    if (body.id) await http.put(`/inventory/products/${body.id}`, body)
    else await http.post('/inventory/products', body)
    ElMessage.success('保存成功')
    productVisible.value = false
    loadProducts()
    refreshOptions()
  } finally {
    saving.value = false
  }
}
async function removeProduct(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除商品「${row.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/inventory/products/${row.id}`)
    ElMessage.success('已删除')
    loadProducts()
  } catch {
    // ignore
  }
}

function openAdjust(row: any) {
  adjustRow.value = row
  Object.assign(adjustForm, { storeId: auth.currentStoreId || row.storeId || null, productId: row.productId, quantityChange: 1, remark: '' })
  adjustVisible.value = true
}
async function submitAdjust() {
  if (!adjustForm.quantityChange) return ElMessage.warning('请输入调整数量')
  if (!adjustForm.remark) return ElMessage.warning('请填写调整原因')
  saving.value = true
  try {
    await http.post('/inventory/stocks/adjust', adjustForm)
    ElMessage.success('库存已调整')
    adjustVisible.value = false
    loadStocks()
  } finally {
    saving.value = false
  }
}

async function refreshOptions() {
  try {
    const [po, supOpt] = await Promise.all([http.get('/inventory/products/options').catch(() => []), http.get('/inventory/suppliers/options').catch(() => [])])
    productOptions.value = Array.isArray(po) ? po : []
    supplierOptions.value = Array.isArray(supOpt) ? supOpt : []
  } catch {
    // ignore
  }
}
function openPurchase() {
  Object.assign(purchaseForm, { storeId: auth.currentStoreId || null, supplierId: null, remark: '', items: [{ productId: null, quantity: 1, costPrice: 0 }] })
  purchaseVisible.value = true
  refreshOptions()
}
function onPurchaseProduct(it: any) {
  const p = productOptions.value.find((x) => x.id === it.productId)
  if (p && !Number(it.costPrice)) it.costPrice = Number(p.costPrice || 0)
}
async function savePurchase() {
  const items = purchaseForm.items.filter((it: any) => it.productId && it.quantity > 0)
  if (!items.length) return ElMessage.warning('请添加采购商品')
  saving.value = true
  try {
    await http.post('/inventory/purchases', { ...purchaseForm, items })
    ElMessage.success('采购单已创建，确认入库后增加库存')
    purchaseVisible.value = false
    loadPurchases()
  } finally {
    saving.value = false
  }
}
async function confirmPurchase(row: any) {
  try {
    await ElMessageBox.confirm(`确认采购单 ${row.purchaseNo} 入库？入库后将增加门店库存。`, '确认入库', { type: 'warning' })
    await http.post(`/inventory/purchases/${row.id}/confirm`)
    ElMessage.success('入库成功')
    loadPurchases()
  } catch {
    // ignore
  }
}

function openCategory(row?: any) {
  Object.assign(categoryForm, { id: row?.id || null, name: row?.name || '', sortOrder: Number(row?.sortOrder ?? 0), enabled: row ? row.status === 1 : true })
  categoryVisible.value = true
}
async function saveCategory() {
  if (!categoryForm.name) return ElMessage.warning('请输入分类名称')
  saving.value = true
  try {
    const body = { name: categoryForm.name, sortOrder: categoryForm.sortOrder, status: categoryForm.enabled ? 1 : 0 }
    if (categoryForm.id) await http.put(`/inventory/categories/${categoryForm.id}`, body)
    else await http.post('/inventory/categories', body)
    ElMessage.success('保存成功')
    categoryVisible.value = false
    loadBase()
  } finally {
    saving.value = false
  }
}
async function removeCategory(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除分类「${row.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/inventory/categories/${row.id}`)
    ElMessage.success('已删除')
    loadBase()
  } catch {
    // ignore
  }
}
function openSupplier(row?: any) {
  Object.assign(supplierForm, { id: row?.id || null, name: row?.name || '', contactName: row?.contactName || '', phone: row?.phone || '', address: row?.address || '', remark: row?.remark || '', enabled: row ? row.status === 1 : true })
  supplierVisible.value = true
}
async function saveSupplier() {
  if (!supplierForm.name) return ElMessage.warning('请输入供应商名称')
  saving.value = true
  try {
    const body = { ...supplierForm, status: supplierForm.enabled ? 1 : 0 }
    if (body.id) await http.put(`/inventory/suppliers/${body.id}`, body)
    else await http.post('/inventory/suppliers', body)
    ElMessage.success('保存成功')
    supplierVisible.value = false
    loadBase()
  } finally {
    saving.value = false
  }
}
async function removeSupplier(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除供应商「${row.name}」？`, '删除确认', { type: 'warning' })
    await http.delete(`/inventory/suppliers/${row.id}`)
    ElMessage.success('已删除')
    loadBase()
  } catch {
    // ignore
  }
}

onMounted(async () => {
  await loadBase()
  loadProducts()
  refreshOptions()
})
</script>

<style scoped lang="scss">
.strong {
  font-weight: 600;
}
.small {
  font-size: 12px;
}
.warn-text {
  color: var(--gd-rose);
  font-weight: 700;
}
.stock-num {
  font-size: 16px;
  font-weight: 700;
  &.low {
    color: var(--gd-rose);
  }
}
.plus {
  color: var(--gd-mint);
  font-weight: 600;
}
.minus {
  color: var(--gd-rose);
  font-weight: 600;
}
.brief {
  display: flex;
  justify-content: space-between;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8f9fd;
  margin-bottom: 14px;
  font-size: 13px;
}
.item-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}
.item-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.purchase-total {
  text-align: right;
  font-size: 14px;
  .money {
    font-size: 18px;
    color: var(--gd-primary-dark);
  }
}
</style>
