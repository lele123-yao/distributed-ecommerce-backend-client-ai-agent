<template>
  <div>
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">商品管理</h2>
        <p class="page-desc">维护商品基础信息、价格、库存与上下架状态，封面图上传至 MinIO</p>
      </div>
    </div>

    <div class="mall-card fade-up fade-up-1">
      <div class="toolbar">
        <el-form :inline="true" :model="query" class="search-form">
          <el-form-item label="商品名称">
            <el-input v-model="query.name" placeholder="请输入商品名称" clearable style="width: 180px" />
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
        <div class="spacer"></div>
        <el-button type="success" :icon="MagicStick" @click="openRag">同步知识库</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增商品</el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <template #empty>
          <el-empty description="暂无商品数据，点击右上角「新增商品」添加吧" :image-size="90" />
        </template>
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
            <span v-else class="no-image">无图</span>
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
        <el-table-column prop="stock" label="库存" width="90" />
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
          @size-change="loadData"
          @current-change="loadData"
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search, MagicStick } from '@element-plus/icons-vue'
import ImageUpload from '@/components/ImageUpload.vue'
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
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const brands = ref([])
const categoryTree = ref([])
const dialogVisible = ref(false)
const formRef = ref()

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  name: '',
  categoryId: null,
  brandId: null,
  status: null
})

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

const handleSearch = () => {
  query.pageNum = 1
  loadData()
}

const handleReset = () => {
  Object.assign(query, { pageNum: 1, pageSize: 10, name: '', categoryId: null, brandId: null, status: null })
  loadData()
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
.page-head {
  margin-bottom: 16px;
}

.toolbar {
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 14px 16px 4px;
}

.search-form :deep(.el-form-item) {
  margin-bottom: 10px;
}

.table-footer {
  margin-top: 18px;
}

.no-image {
  font-size: 12px;
  color: #b6bfcc;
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
</style>
