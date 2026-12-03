<template>
  <div class="prod-page">
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">商品管理</h2>
        <p class="page-desc">维护商品基础信息、价格、库存与上下架状态，封面图上传至 MinIO</p>
      </div>
      <div class="prod-head-actions">
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
        <el-button :icon="Download" @click="handleExport">导出</el-button>
        <el-button type="success" :icon="MagicStick" @click="openRag">同步知识库</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增商品</el-button>
      </div>
    </div>

    <!-- 商品统计条 -->
    <div class="prod-stat-strip fade-up fade-up-1">
      <div v-for="item in statItems" :key="item.key" class="prod-stat-item">
        <span class="prod-stat-icon" :style="{ background: item.bg, color: item.color }">
          <el-icon :size="19"><component :is="item.icon" /></el-icon>
        </span>
        <div class="prod-stat-info">
          <div class="prod-stat-label">{{ item.label }}</div>
          <div class="prod-stat-value">{{ item.value }}<em>{{ item.unit }}</em></div>
        </div>
      </div>
      <div class="prod-stat-note">商品总数来自当前筛选结果，在售 / 下架 / 库存预警基于当前页数据统计</div>
    </div>

    <!-- 搜索筛选 -->
    <div class="mall-card prod-filter-card fade-up fade-up-2">
      <div class="prod-card-head">
        <div>
          <div class="prod-card-title">筛选条件</div>
          <div class="prod-card-sub">按名称、分类、品牌与状态快速定位商品</div>
        </div>
      </div>
      <el-form :inline="true" :model="query" class="search-form prod-search-form">
        <el-form-item label="商品名称">
          <el-input
            v-model="query.name"
            placeholder="请输入商品名称"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="分类">
          <el-tree-select
            v-model="query.categoryId"
            :data="categoryTree"
            :props="{ label: 'name', children: 'children' }"
            node-key="id"
            check-strictly
            :render-after-expand="false"
            clearable
            placeholder="全部分类"
            style="width: 170px"
          />
        </el-form-item>
        <el-form-item label="品牌">
          <el-select v-model="query.brandId" clearable placeholder="全部品牌" style="width: 150px">
            <el-option v-for="b in brands" :key="b.id" :label="b.name" :value="b.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部状态" style="width: 120px">
            <el-option label="已上架" :value="1" />
            <el-option label="已下架" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 商品列表 -->
    <div class="mall-card prod-table-card fade-up fade-up-3">
      <div class="prod-list-head">
        <div class="prod-list-title">
          商品列表
          <span class="tag-soft blue">共 {{ total }} 条</span>
        </div>
        <div class="prod-list-right">
          <ViewToggle v-model="viewMode" />
          <div class="prod-batch-actions">
            <span v-if="selectedRows.length" class="prod-selected">
              已选 {{ selectedRows.length }} 项
            </span>
            <el-button
              size="small"
              type="success"
              plain
              :icon="Top"
              :disabled="!selectedRows.length"
              :loading="batchLoading"
              @click="handleBatchStatus(1)"
            >
              批量上架
            </el-button>
            <el-button
              size="small"
              type="warning"
              plain
              :icon="Bottom"
              :disabled="!selectedRows.length"
              :loading="batchLoading"
              @click="handleBatchStatus(0)"
            >
              批量下架
            </el-button>
            <el-button size="small" :icon="Download" @click="handleExport">导出</el-button>
          </div>
        </div>
      </div>

      <FilterTags :tags="activeTags" @remove="removeTag" @clear="handleReset" />
      <div class="list-total text-muted">共 {{ total }} 条</div>

      <!-- 卡片视图 -->
      <div v-if="viewMode === 'card'" v-loading="loading" class="prod-card-grid">
        <template v-if="list.length">
          <div
            v-for="row in list"
            :key="row.id"
            class="prod-card-item fade-up"
          >
            <div class="prod-card-cover">
              <el-image
                v-if="row.cover"
                :src="toLandscape(row.cover)"
                :preview-src-list="[row.cover]"
                preview-teleported
                fit="cover"
              />
              <div v-else class="prod-card-cover-empty">
                <el-icon :size="26"><Picture /></el-icon>
                <span>暂无封面</span>
              </div>
              <el-tag
                class="prod-card-status"
                :type="row.status === 1 ? 'success' : 'info'"
                size="small"
                effect="dark"
              >
                {{ row.status === 1 ? '已上架' : '已下架' }}
              </el-tag>
            </div>
            <div class="prod-card-body">
              <div class="prod-card-name" :title="row.name">{{ row.name }}</div>
              <div class="prod-card-meta">
                <span>{{ row.categoryName || '未分类' }}</span>
                <template v-if="row.brandName">
                  <i class="prod-card-dot" />
                  <span>{{ row.brandName }}</span>
                </template>
              </div>
              <div class="prod-card-info">
                <span class="money">¥{{ formatMoney(row.price) }}</span>
                <span
                  class="prod-card-stock"
                  :class="{ 'prod-stock-low': (row.stock ?? 0) <= 10 }"
                >
                  库存 {{ row.stock ?? 0 }}
                </span>
              </div>
              <div class="prod-card-sales">销量 {{ row.sales ?? 0 }}</div>
            </div>
            <div class="prod-card-actions">
              <el-button size="small" type="primary" plain @click="openEdit(row)">编辑</el-button>
              <el-button
                size="small"
                :type="row.status === 1 ? 'warning' : 'success'"
                plain
                @click="toggleStatus(row)"
              >
                {{ row.status === 1 ? '下架' : '上架' }}
              </el-button>
              <el-button size="small" type="danger" plain @click="handleDelete(row)">删除</el-button>
            </div>
          </div>
        </template>
        <el-empty v-else description="暂无商品数据，点击右上角「新增商品」添加吧" :image-size="90" />
      </div>

      <el-table
        v-else
        v-loading="loading"
        :data="list"
        border
        stripe
        @selection-change="handleSelectionChange"
      >
        <template #empty>
          <el-empty description="暂无商品数据，点击右上角「新增商品」添加吧" :image-size="90" />
        </template>
        <el-table-column type="selection" width="46" />
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="封面" width="80">
          <template #default="{ row }">
            <el-image
              v-if="row.cover"
              :src="row.cover"
              :preview-src-list="[row.cover]"
              preview-teleported
              fit="cover"
              style="width: 46px; height: 46px; border-radius: 8px"
            />
            <span v-else class="prod-no-image">无图</span>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="商品名称" min-width="220" show-overflow-tooltip />
        <el-table-column prop="categoryName" label="分类" width="110" />
        <el-table-column prop="brandName" label="品牌" width="100" />
        <el-table-column label="价格" width="110">
          <template #default="{ row }">
            <span class="money">¥{{ formatMoney(row.price) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="库存" width="90">
          <template #default="{ row }">
            <span :class="{ 'prod-stock-low': (row.stock ?? 0) <= 10 }">{{ row.stock }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="sales" label="销量" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '已上架' : '已下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-footer">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="handlePageChange"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑商品' : '新增商品'"
      width="680px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="商品名称" prop="name">
              <el-input v-model="form.name" placeholder="请输入商品名称" maxlength="60" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品分类" prop="categoryId">
              <el-tree-select
                v-model="form.categoryId"
                :data="categoryTree"
                :props="{ label: 'name', children: 'children' }"
                node-key="id"
                check-strictly
                :render-after-expand="false"
                placeholder="请选择分类"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="品牌">
              <el-select v-model="form.brandId" clearable placeholder="请选择品牌" style="width: 100%">
                <el-option v-for="b in brands" :key="b.id" :label="b.name" :value="b.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="售价" prop="price">
              <el-input-number
                v-model="form.price"
                :min="0.01"
                :precision="2"
                :step="10"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="库存" prop="stock">
              <el-input-number
                v-model="form.stock"
                :min="0"
                :step="10"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">上架</el-radio>
                <el-radio :value="0">下架</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="商品封面">
              <ImageUpload v-model="form.cover" dir="product" :size="110" tip="上传封面" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="商品描述">
              <el-input
                v-model="form.description"
                type="textarea"
                :rows="3"
                maxlength="300"
                show-word-limit
                placeholder="请输入商品描述"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 商品 → RAG 知识库：Key 由管理员本人粘贴，仅存浏览器会话，服务端不落库 -->
    <el-dialog v-model="ragVisible" title="商品同步到 AI 知识库" width="460px">
      <p class="rag-tip">
        同步会调用通义千问 Embedding 生成向量，使用<strong>你自己的 API Key</strong>。
        Key 仅保存在当前浏览器会话，关闭标签页即失效，服务端不存储、不记日志。
      </p>
      <el-input
        v-model="ragKey"
        type="password"
        show-password
        placeholder="粘贴你的 sk-xxxxxxxx API Key"
        clearable
        :disabled="ragRunning"
      />
      <div v-if="ragProgress.total" class="rag-progress">
        <el-progress :percentage="Math.round((ragProgress.done * 100) / ragProgress.total)" />
        <p class="rag-log">
          已处理 {{ ragProgress.done }}/{{ ragProgress.total }}，成功 {{ ragProgress.ok }}，失败 {{ ragProgress.fail }}
        </p>
      </div>
      <el-alert v-if="ragError" :title="ragError" type="error" :closable="false" class="rag-error" />
      <template #footer>
        <el-button @click="ragVisible = false">关闭</el-button>
        <el-button :loading="ragTesting" @click="testRagKey">测试 Key</el-button>
        <el-button type="primary" :loading="ragRunning" @click="startRagSync">开始同步全部商品</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Bottom, Download, MagicStick, Picture, Plus, Refresh, Search, Top } from '@element-plus/icons-vue'
import ImageUpload from '@/components/ImageUpload.vue'
import FilterTags from '@/components/FilterTags.vue'
import ViewToggle from '@/components/ViewToggle.vue'
import { toLandscape } from '@/utils/image'
import { readFilterFromUrl, writeFilterToUrl } from '@/composables/useFilterUrl'
import {
  changeProductStatus,
  deleteProduct,
  getBrandList,
  getCategoryTree,
  getProductPage,
  saveProduct,
  updateProduct
} from '@/api'
import { formatDateTime, formatMoney } from '@/utils/format'

const loading = ref(false)
const viewMode = ref('card')
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const brands = ref([])
const categoryTree = ref([])
const dialogVisible = ref(false)
const formRef = ref()

// 批量操作
const selectedRows = ref([])
const batchLoading = ref(false)

const route = useRoute()
const router = useRouter()

const defaultQuery = {
  pageNum: 1,
  pageSize: 10,
  name: '',
  categoryId: null,
  brandId: null,
  status: null
}

const query = reactive({ ...defaultQuery })

// 刷新或从分享链接进入时，用地址栏参数还原筛选条件
Object.assign(query, readFilterFromUrl(route.query, defaultQuery))

const defaultForm = () => ({
  id: null,
  name: '',
  categoryId: null,
  brandId: null,
  price: 99,
  stock: 100,
  sales: 0,
  cover: '',
  description: '',
  status: 1
})

const form = ref(defaultForm())

const rules = {
  name: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择商品分类', trigger: 'change' }],
  price: [{ required: true, message: '请输入售价', trigger: 'blur' }],
  stock: [{ required: true, message: '请输入库存', trigger: 'blur' }]
}

// 统计条数据：总数取分页 total，其余指标基于当前页 list 计算
const statItems = computed(() => [
  {
    key: 'total',
    label: '商品总数',
    value: total.value,
    unit: '件',
    icon: 'Goods',
    color: '#2f6feb',
    bg: '#eaf1fd'
  },
  {
    key: 'online',
    label: '本页在售',
    value: list.value.filter((row) => row.status === 1).length,
    unit: '件',
    icon: 'CircleCheck',
    color: '#389e0d',
    bg: '#f0fbf2'
  },
  {
    key: 'offline',
    label: '本页下架',
    value: list.value.filter((row) => row.status === 0).length,
    unit: '件',
    icon: 'Remove',
    color: '#8a94a6',
    bg: '#f2f5f9'
  },
  {
    key: 'lowStock',
    label: '库存预警',
    value: list.value.filter((row) => (row.stock ?? 0) <= 10).length,
    unit: '件',
    icon: 'Warning',
    color: '#f5811f',
    bg: '#fff3e6'
  }
])

const loadData = async () => {
  loading.value = true
  try {
    const res = await getProductPage({ ...query })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const loadOptions = async () => {
  const [catRes, brandRes] = await Promise.all([getCategoryTree(), getBrandList()])
  categoryTree.value = catRes.data || []
  brands.value = brandRes.data || []
}

// 在分类树中按 id 查找名称，用于已选条件回显
const findCategoryName = (id, nodes = categoryTree.value) => {
  for (const node of nodes) {
    if (String(node.id) === String(id)) return node.name
    if (node.children?.length) {
      const found = findCategoryName(id, node.children)
      if (found) return found
    }
  }
  return ''
}

// 当前生效的筛选条件（用于 FilterTags 回显）
const activeTags = computed(() => {
  const tags = []
  if (query.name) tags.push({ key: 'name', label: `名称：${query.name}` })
  if (query.categoryId) {
    tags.push({ key: 'categoryId', label: `分类：${findCategoryName(query.categoryId) || query.categoryId}` })
  }
  if (query.brandId) {
    const brand = brands.value.find((b) => String(b.id) === String(query.brandId))
    tags.push({ key: 'brandId', label: `品牌：${brand ? brand.name : query.brandId}` })
  }
  if (query.status === 0 || query.status === 1) {
    tags.push({ key: 'status', label: `状态：${query.status === 1 ? '已上架' : '已下架'}` })
  }
  return tags
})

const handleSearch = () => {
  query.pageNum = 1
  writeFilterToUrl(router, query, defaultQuery)
  loadData()
}

const handleReset = () => {
  Object.assign(query, defaultQuery)
  writeFilterToUrl(router, query, defaultQuery)
  loadData()
}

// 分页变化：页码不写入地址栏，但需要保持筛选条件同步
const handlePageChange = () => {
  writeFilterToUrl(router, query, defaultQuery)
  loadData()
}

// 移除单个筛选条件：重置为默认值后重新查询
const removeTag = (key) => {
  query[key] = defaultQuery[key]
  handleSearch()
}

// ==================== 批量操作 ====================
const handleSelectionChange = (rows) => {
  selectedRows.value = rows
}

const handleBatchStatus = async (next) => {
  const targets = selectedRows.value.filter((row) => row.status !== next)
  if (!targets.length) {
    ElMessage.info(next === 1 ? '所选商品均已上架' : '所选商品均已下架')
    return
  }
  batchLoading.value = true
  try {
    await Promise.all(targets.map((row) => changeProductStatus(row.id, next)))
    ElMessage.success(`已批量${next === 1 ? '上架' : '下架'} ${targets.length} 个商品`)
    loadData()
  } finally {
    batchLoading.value = false
  }
}

const handleExport = () => {
  ElMessage.info('演示功能')
}

// ==================== 商品 → RAG 知识库 ====================
// Key 仅存 sessionStorage（当前标签页会话），通过 X-Api-Key 请求头逐次携带，服务端不保存
const RAG_KEY_STORAGE = 'mall_ai_apikey_admin'
const ragVisible = ref(false)
const ragKey = ref('')
const ragRunning = ref(false)
const ragProgress = reactive({ total: 0, done: 0, ok: 0, fail: 0 })
const ragError = ref('')
const ragTesting = ref(false)

/** 同步前先单测一次 Embedding，避免 20 个商品全部失败才发现问题 */
const testRagKey = async () => {
  const key = ragKey.value.trim()
  if (!key) {
    ElMessage.warning('请先填入 API Key')
    return
  }
  ragTesting.value = true
  ragError.value = ''
  try {
    const resp = await fetch('/api/ai/apikey/verify', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${localStorage.getItem('mall_token')}`,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ apiKey: key })
    })
    const data = await resp.json()
    if (data.code === 200) ElMessage.success('Key 可用，Embedding 模型调用成功')
    else ragError.value = data.msg || '校验失败'
  } catch (e) {
    ragError.value = e.message || '校验失败'
  } finally {
    ragTesting.value = false
  }
}

const openRag = () => {
  ragKey.value = sessionStorage.getItem(RAG_KEY_STORAGE) || ''
  ragError.value = ''
  Object.assign(ragProgress, { total: 0, done: 0, ok: 0, fail: 0 })
  ragVisible.value = true
}

const startRagSync = async () => {
  const key = ragKey.value.trim()
  if (!key) {
    ElMessage.warning('请先填入你自己的 API Key')
    return
  }
  sessionStorage.setItem(RAG_KEY_STORAGE, key)
  ragRunning.value = true
  ragError.value = ''
  Object.assign(ragProgress, { total: 0, done: 0, ok: 0, fail: 0 })
  try {
    const res = await getProductPage({ pageNum: 1, pageSize: 500 })
    const products = res.data.records || []
    ragProgress.total = products.length
    if (!products.length) {
      ElMessage.info('没有需要同步的商品')
      return
    }
    const token = localStorage.getItem('mall_token')
    for (const p of products) {
      try {
        const resp = await fetch(`/api/ai/knowledge/sync-product/${p.id}`, {
          method: 'POST',
          headers: { Authorization: `Bearer ${token}`, 'X-Api-Key': key }
        })
        const data = await resp.json()
        if (data.code === 200) ragProgress.ok++
        else {
          ragProgress.fail++
          ragError.value = data.msg || '同步失败'
        }
      } catch (e) {
        ragProgress.fail++
        ragError.value = e.message || '请求失败'
      }
      ragProgress.done++
    }
    if (ragProgress.fail === 0) ElMessage.success(`同步完成，共 ${ragProgress.ok} 个商品`)
    else ElMessage.warning(`同步结束：成功 ${ragProgress.ok}，失败 ${ragProgress.fail}`)
  } catch (e) {
    ElMessage.error(e.message || '同步失败')
  } finally {
    ragRunning.value = false
  }
}

const openCreate = () => {
  form.value = defaultForm()
  dialogVisible.value = true
}

const openEdit = (row) => {
  form.value = { ...row }
  dialogVisible.value = true
}

const toggleStatus = async (row) => {
  const next = row.status === 1 ? 0 : 1
  await changeProductStatus(row.id, next)
  ElMessage.success(next === 1 ? '商品已上架' : '商品已下架')
  loadData()
}

const handleDelete = async (row) => {
  await ElMessageBox.confirm(`确定删除商品「${row.name}」吗？`, '提示', { type: 'warning' })
  await deleteProduct(row.id)
  ElMessage.success('删除成功')
  loadData()
}

const handleSubmit = async () => {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    if (form.value.id) {
      await updateProduct(form.value.id, form.value)
      ElMessage.success('修改成功')
    } else {
      await saveProduct(form.value)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await loadOptions()
  await loadData()
})
</script>

<style scoped>
.prod-page {
  padding-bottom: 8px;
}

.prod-head-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.prod-head-actions .el-button + .el-button {
  margin-left: 0;
}

/* ============ 统计条 ============ */
.prod-stat-strip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px 0;
  padding: 16px 20px;
  margin-bottom: 16px;
  background: var(--mall-card);
  border: 1px solid rgba(232, 236, 243, 0.9);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
}

.prod-stat-item {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  min-width: 150px;
  padding: 0 18px;
  border-left: 1px solid var(--mall-border);
}

.prod-stat-item:first-child {
  border-left: none;
  padding-left: 0;
}

.prod-stat-icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.prod-stat-label {
  font-size: 12px;
  color: var(--mall-sub-text);
}

.prod-stat-value {
  margin-top: 2px;
  font-size: 21px;
  font-weight: 800;
  color: var(--mall-text-strong);
  line-height: 1.2;
}

.prod-stat-value em {
  font-size: 11px;
  font-style: normal;
  font-weight: 400;
  color: var(--mall-muted);
  margin-left: 2px;
}

.prod-stat-note {
  flex: 1 0 100%;
  font-size: 11px;
  color: var(--mall-muted);
  padding-top: 10px;
  margin-top: 4px;
  border-top: 1px dashed var(--mall-border);
}

/* ============ 筛选卡 ============ */
.prod-filter-card {
  margin-bottom: 16px;
}

.prod-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.prod-card-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.prod-card-sub {
  margin-top: 3px;
  font-size: 12px;
  color: var(--mall-muted);
}

.prod-search-form :deep(.el-form-item) {
  margin-bottom: 8px;
}

/* ============ 列表卡 ============ */
.prod-list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 14px;
}

.prod-list-title {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.prod-batch-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.prod-batch-actions .el-button + .el-button {
  margin-left: 0;
}

.prod-selected {
  font-size: 12px;
  color: var(--mall-primary);
  background: #eaf1fd;
  border-radius: 999px;
  padding: 3px 10px;
}

.list-total {
  margin-bottom: 10px;
}

.prod-no-image {
  font-size: 12px;
  color: #b6bfcc;
}

.prod-stock-low {
  color: #f5811f;
  font-weight: 700;
}

.rag-tip {
  margin: 0 0 12px;
  font-size: 12px;
  line-height: 1.7;
  color: #6b7280;
}
.rag-tip strong {
  color: #ff4d4f;
}
.rag-progress {
  margin-top: 14px;
}
.rag-log {
  margin: 6px 0 0;
  font-size: 12px;
  color: #6b7280;
}
.rag-error {
  margin-top: 12px;
}
.rag-error :deep(.el-alert__title) {
  font-size: 12px;
  line-height: 1.6;
  word-break: break-all;
}

/* ============ 视图切换右侧区 ============ */
.prod-list-right {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}

/* ============ 卡片视图 ============ */
.prod-card-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 16px;
  min-height: 200px;
}

.prod-card-item {
  background: var(--mall-card);
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  overflow: hidden;
  display: flex;
  flex-direction: column;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.prod-card-item:hover {
  transform: translateY(-4px);
  box-shadow: var(--shadow-lg);
}

.prod-card-cover {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #f0f3f9;
  overflow: hidden;
}

.prod-card-cover :deep(.el-image) {
  width: 100%;
  height: 100%;
  display: block;
}

.prod-card-cover-empty {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  background: var(--grad-primary);
  color: rgba(255, 255, 255, 0.88);
  font-size: 12px;
}

.prod-card-status {
  position: absolute;
  top: 8px;
  left: 8px;
}

.prod-card-body {
  padding: 12px 14px 0;
  flex: 1;
  display: flex;
  flex-direction: column;
}

.prod-card-name {
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
  line-height: 1.4;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 39px;
}

.prod-card-meta {
  margin-top: 6px;
  font-size: 12px;
  color: var(--mall-sub-text);
  display: flex;
  align-items: center;
  gap: 4px;
}

.prod-card-dot {
  display: inline-block;
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: var(--mall-muted);
}

.prod-card-info {
  margin-top: 8px;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.prod-card-stock {
  font-size: 12px;
  color: var(--mall-sub-text);
}

.prod-card-sales {
  margin-top: 4px;
  font-size: 11px;
  color: var(--mall-muted);
}

.prod-card-actions {
  display: flex;
  gap: 6px;
  padding: 10px 14px 14px;
  margin-top: 10px;
  border-top: 1px dashed var(--mall-border);
}

.prod-card-actions .el-button {
  flex: 1;
}
</style>
