<template>
  <div class="seckill-page">
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">秒杀管理</h2>
        <p class="page-desc">
          秒杀下单使用 Redisson 分布式锁串行化扣减库存，并配合数据库条件更新双重防止超卖
        </p>
      </div>
      <div class="page-actions">
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增秒杀活动</el-button>
      </div>
    </div>

    <!-- 概览统计 -->
    <div class="seckill-stats fade-up fade-up-1">
      <div class="stat-item">
        <div class="stat-icon stat-icon-blue"><el-icon><Timer /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ stats.total }}</div>
          <div class="stat-label">活动总数</div>
        </div>
      </div>
      <div class="stat-item">
        <div class="stat-icon stat-icon-green"><el-icon><VideoPlay /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ stats.ongoing }}</div>
          <div class="stat-label">当前页进行中</div>
        </div>
      </div>
      <div class="stat-item">
        <div class="stat-icon stat-icon-orange"><el-icon><ShoppingCartFull /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ stats.sold }}</div>
          <div class="stat-label">当前页已售</div>
        </div>
      </div>
      <div class="stat-item">
        <div class="stat-icon stat-icon-red"><el-icon><Box /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ stats.stock }}</div>
          <div class="stat-label">当前页剩余库存</div>
        </div>
      </div>
    </div>

    <div class="mall-card fade-up fade-up-2 seckill-main">
      <div class="filter-card">
        <el-form :inline="true" :model="query" class="search-form">
          <el-form-item label="活动标题">
            <el-input
              v-model="query.title"
              placeholder="请输入活动标题"
              clearable
              style="width: 180px"
              @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" clearable placeholder="全部" style="width: 130px">
              <el-option label="待上架" :value="0" />
              <el-option label="进行中/已上架" :value="1" />
              <el-option label="已下架" :value="2" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <FilterTags :tags="activeTags" @remove="removeTag" @clear="handleReset" />
      <div class="list-bar">
        <div class="list-total text-muted">共 {{ total }} 场活动 · 当前第 {{ query.pageNum }} 页</div>
        <div class="list-bar-right">
          <ViewToggle v-model="viewMode" />
          <span class="list-hint">
            <el-icon><InfoFilled /></el-icon> 库存与已售数据实时来自活动列表接口
          </span>
        </div>
      </div>

      <div v-if="viewMode === 'card'" v-loading="loading" class="seckill-grid">
        <el-empty
          v-if="!loading && !list.length"
          class="grid-empty"
          description="暂无秒杀活动，点击右上角「新增秒杀活动」创建"
          :image-size="90"
        />

        <div v-for="row in list" :key="row.id" class="seckill-card">
          <div class="card-cover">
            <el-image
              v-if="row.productImage"
              :src="toLandscape(row.productImage)"
              fit="cover"
              class="cover-img"
            />
            <div v-else class="cover-fallback">
              <el-icon><Goods /></el-icon>
              <span>暂无商品图</span>
            </div>

            <span class="tag-soft cover-status" :class="row.status === 1 ? 'green' : row.status === 0 ? 'gold' : ''">
              {{ SHELF_STATUS[row.status]?.label }}
            </span>

            <div class="countdown" :class="`tone-${countdownOf(row).tone}`">
              <el-icon><AlarmClock /></el-icon>
              {{ countdownOf(row).text }}
            </div>
          </div>

          <div class="card-body">
            <div class="card-title" :title="row.title">{{ row.title }}</div>
            <div class="card-product" :title="row.productName">{{ row.productName }}</div>

            <div class="price-row">
              <div class="price-group">
                <span class="seckill-price">¥{{ formatMoney(row.seckillPrice) }}</span>
                <span class="origin-price">¥{{ formatMoney(row.originalPrice) }}</span>
              </div>
              <span class="limit-tag">限购 {{ row.limitPerUser }} 件</span>
            </div>

            <div class="progress-row">
              <span>已售 {{ row.sold }}</span>
              <span>{{ soldPercent(row) }}%</span>
              <span>剩余 {{ row.stock }}</span>
            </div>
            <el-progress
              :percentage="soldPercent(row)"
              :stroke-width="8"
              :show-text="false"
              :color="soldPercent(row) >= 100 ? '#f56c6c' : '#f5811f'"
            />

            <div class="time-line">
              <span>{{ formatDateTime(row.startTime) }}</span>
              <span class="time-sep">至</span>
              <span>{{ formatDateTime(row.endTime) }}</span>
            </div>

            <div class="card-foot">
              <span class="card-id">活动 ID：{{ row.id }}</span>
              <div class="card-actions">
                <el-button link type="success" @click="openBuy(row)">立即抢购</el-button>
                <el-button
                  link
                  :type="row.status === 1 ? 'warning' : 'primary'"
                  @click="toggleStatus(row)"
                >
                  {{ row.status === 1 ? '下架' : '上架' }}
                </el-button>
                <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 表格视图 -->
      <el-table v-else v-loading="loading" :data="list" border stripe class="seckill-table">
        <template #empty>
          <el-empty description="暂无秒杀活动，点击右上角「新增秒杀活动」创建" :image-size="90" />
        </template>
        <el-table-column label="活动图" width="120">
          <template #default="{ row }">
            <el-image
              v-if="row.productImage"
              :src="toLandscape(row.productImage)"
              fit="cover"
              class="sk-thumb"
            />
            <div v-else class="sk-thumb sk-thumb-fallback">
              <el-icon><Goods /></el-icon>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="活动信息" min-width="220">
          <template #default="{ row }">
            <div class="sk-cell-title" :title="row.title">{{ row.title }}</div>
            <div class="sk-cell-sub" :title="row.productName">{{ row.productName }}</div>
            <span class="countdown" :class="`tone-${countdownOf(row).tone}`">
              <el-icon><AlarmClock /></el-icon>{{ countdownOf(row).text }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="秒杀价" width="110">
          <template #default="{ row }">
            <span class="money sk-price">¥{{ formatMoney(row.seckillPrice) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="原价" width="100">
          <template #default="{ row }">
            <span class="sk-origin">¥{{ formatMoney(row.originalPrice) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="售出进度" width="190">
          <template #default="{ row }">
            <div class="sk-progress-box">
              <el-progress
                :percentage="soldPercent(row)"
                :stroke-width="8"
                :show-text="false"
                :color="soldPercent(row) >= 100 ? '#f56c6c' : '#f5811f'"
              />
              <span class="sk-progress-text">已售 {{ row.sold }} / 剩 {{ row.stock }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="SHELF_STATUS[row.status]?.type" size="small">
              {{ SHELF_STATUS[row.status]?.label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="活动时间" width="210">
          <template #default="{ row }">
            <div class="sk-time">{{ formatDateTime(row.startTime) }}</div>
            <div class="sk-time sk-time-sep">至 {{ formatDateTime(row.endTime) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" @click="openBuy(row)">抢购</el-button>
            <el-button
              link
              :type="row.status === 1 ? 'warning' : 'primary'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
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
          layout="total, sizes, prev, pager, next"
          background
          @size-change="handlePageChange"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <!-- 新增/编辑活动 -->
    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑秒杀活动' : '新增秒杀活动'"
      width="640px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="活动标题" prop="title">
          <el-input v-model="form.title" placeholder="如 双十一手机专场" maxlength="40" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="秒杀商品" prop="productId">
              <el-select
                v-model="form.productId"
                filterable
                placeholder="请选择商品"
                style="width: 100%"
                @change="handleProductChange"
              >
                <el-option v-for="p in products" :key="p.id" :label="p.name" :value="p.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="秒杀价" prop="seckillPrice">
              <el-input-number
                v-model="form.seckillPrice"
                :min="0.01"
                :precision="2"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="秒杀库存" prop="stock">
              <el-input-number
                v-model="form.stock"
                :min="1"
                :step="10"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="每人限购">
              <el-input-number v-model="form.limitPerUser" :min="1" :max="10" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="活动时间" prop="range">
              <el-date-picker
                v-model="form.range"
                type="datetimerange"
                range-separator="至"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
                value-format="YYYY-MM-DDTHH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="上架状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">立即上架</el-radio>
                <el-radio :value="0">暂存</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 抢购 -->
    <el-dialog v-model="buyVisible" title="参与秒杀" width="500px" destroy-on-close>
      <el-alert
        :title="`${buyActivity?.title || ''} · 秒杀价 ¥${formatMoney(buyActivity?.seckillPrice)}`"
        type="warning"
        :closable="false"
        show-icon
        class="mb16"
      />
      <el-form ref="buyFormRef" :model="buyForm" :rules="buyRules" label-width="86px">
        <el-form-item label="会员" prop="memberId">
          <el-select v-model="buyForm.memberId" placeholder="请选择会员" style="width: 100%">
            <el-option
              v-for="m in members"
              :key="m.id"
              :label="`${m.nickname}（ID:${m.id}）`"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="数量" prop="quantity">
          <el-input-number
            v-model="buyForm.quantity"
            :min="1"
            :max="buyActivity?.limitPerUser || 5"
            controls-position="right"
          />
          <span class="limit-tip">每人限购 {{ buyActivity?.limitPerUser || 1 }} 件</span>
        </el-form-item>
        <el-form-item label="收货人">
          <el-input v-model="buyForm.receiver" placeholder="收货人姓名" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="buyForm.phone" placeholder="联系电话" maxlength="11" />
        </el-form-item>
        <el-form-item label="收货地址">
          <el-input v-model="buyForm.address" type="textarea" :rows="2" placeholder="收货地址" />
        </el-form-item>
        <div class="buy-tip">
          下单请求会先获取 Redisson 活动锁（tryLock 2s），再校验限购与库存，
          最后通过 <code>UPDATE ... WHERE stock &gt;= n</code> 原子扣减。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="buyVisible = false">取消</el-button>
        <el-button type="danger" :loading="buying" @click="submitBuy">确认抢购</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import FilterTags from '@/components/FilterTags.vue'
import ViewToggle from '@/components/ViewToggle.vue'
import { readFilterFromUrl, writeFilterToUrl } from '@/composables/useFilterUrl'
import {
  buySeckill,
  changeSeckillStatus,
  deleteSeckill,
  getMemberOptions,
  getProductPage,
  getSeckillPage,
  saveSeckill,
  updateSeckill
} from '@/api'
import { formatDateTime, formatMoney, SHELF_STATUS } from '@/utils/format'
import { toLandscape } from '@/utils/image'

const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const products = ref([])
// 视图模式：卡片 / 表格
const viewMode = ref('card')
const members = ref([])
const dialogVisible = ref(false)
const formRef = ref()

const route = useRoute()
const router = useRouter()

const defaultQuery = { pageNum: 1, pageSize: 10, title: '', status: null }

const query = reactive({ ...defaultQuery })

// 刷新或从分享链接进入时，用地址栏参数还原筛选条件
Object.assign(query, readFilterFromUrl(route.query, defaultQuery))

// 概览统计（活动总数为后端总数，其余为当前页汇总）
const stats = computed(() => ({
  total: total.value,
  ongoing: list.value.filter((row) => row.status === 1).length,
  sold: list.value.reduce((sum, row) => sum + Number(row.sold || 0), 0),
  stock: list.value.reduce((sum, row) => sum + Number(row.stock || 0), 0)
}))

// 当前生效的筛选条件（用于 FilterTags 回显）
const activeTags = computed(() => {
  const tags = []
  if (query.title) tags.push({ key: 'title', label: `活动标题：${query.title}` })
  if (query.status !== null && query.status !== '') {
    tags.push({ key: 'status', label: `状态：${SHELF_STATUS[query.status]?.label || query.status}` })
  }
  return tags
})

const defaultForm = () => ({
  id: null,
  title: '',
  productId: null,
  productName: '',
  productImage: '',
  originalPrice: null,
  seckillPrice: 9.9,
  stock: 100,
  limitPerUser: 1,
  status: 1,
  range: []
})

const form = ref(defaultForm())

const rules = {
  title: [{ required: true, message: '请输入活动标题', trigger: 'blur' }],
  productId: [{ required: true, message: '请选择秒杀商品', trigger: 'change' }],
  seckillPrice: [{ required: true, message: '请输入秒杀价', trigger: 'blur' }],
  stock: [{ required: true, message: '请输入秒杀库存', trigger: 'blur' }],
  range: [{ required: true, message: '请选择活动时间', trigger: 'change' }]
}

const soldPercent = (row) => {
  const sold = Number(row.sold || 0)
  const stock = Number(row.stock || 0)
  if (sold + stock === 0) return 0
  return Math.round((sold / (sold + stock)) * 100)
}

/* ============ 倒计时 ============ */
const now = ref(Date.now())
let countdownTimer = null

// 兼容 "YYYY-MM-DD HH:mm:ss" 与 ISO 字符串
const parseTime = (value) => {
  if (!value) return NaN
  return new Date(String(value).replace(' ', 'T')).getTime()
}

const formatDuration = (ms) => {
  let totalSeconds = Math.max(0, Math.floor(ms / 1000))
  const days = Math.floor(totalSeconds / 86400)
  totalSeconds %= 86400
  const h = String(Math.floor(totalSeconds / 3600)).padStart(2, '0')
  const m = String(Math.floor((totalSeconds % 3600) / 60)).padStart(2, '0')
  const s = String(totalSeconds % 60).padStart(2, '0')
  return days > 0 ? `${days}天 ${h}:${m}:${s}` : `${h}:${m}:${s}`
}

// 根据活动时间与状态返回倒计时文案和色调
const countdownOf = (row) => {
  if (row.status === 2) return { text: '已下架', tone: 'muted' }
  const start = parseTime(row.startTime)
  const end = parseTime(row.endTime)
  if (!Number.isNaN(start) && now.value < start) {
    return { text: `距开始 ${formatDuration(start - now.value)}`, tone: 'upcoming' }
  }
  if (!Number.isNaN(end) && now.value >= end) {
    return { text: '活动已结束', tone: 'muted' }
  }
  if (!Number.isNaN(end)) {
    return { text: `距结束 ${formatDuration(end - now.value)}`, tone: 'ongoing' }
  }
  return { text: '时间待定', tone: 'muted' }
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getSeckillPage({ ...query })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const loadOptions = async () => {
  const [pRes, mRes] = await Promise.all([
    getProductPage({ pageNum: 1, pageSize: 100 }),
    getMemberOptions()
  ])
  products.value = pRes.data.records || []
  members.value = mRes.data || []
}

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

// 分页变化：页码不写入地址栏，但保持筛选条件同步
const handlePageChange = () => {
  writeFilterToUrl(router, query, defaultQuery)
  loadData()
}

// 移除单个筛选条件：重置为默认值后重新查询
const removeTag = (key) => {
  query[key] = defaultQuery[key]
  handleSearch()
}

const openCreate = () => {
  form.value = defaultForm()
  dialogVisible.value = true
}

const openEdit = (row) => {
  form.value = {
    ...row,
    range: row.startTime && row.endTime ? [row.startTime, row.endTime] : []
  }
  dialogVisible.value = true
}

const handleProductChange = (productId) => {
  const product = products.value.find((p) => p.id === productId)
  if (product) {
    form.value.originalPrice = product.price
    form.value.productName = product.name
    form.value.productImage = product.cover
  }
}

const toggleStatus = async (row) => {
  const next = row.status === 1 ? 2 : 1
  await changeSeckillStatus(row.id, next)
  ElMessage.success(next === 1 ? '活动已上架' : '活动已下架')
  loadData()
}

const handleDelete = async (row) => {
  await ElMessageBox.confirm(`确定删除活动「${row.title}」吗？`, '提示', { type: 'warning' })
  await deleteSeckill(row.id)
  ElMessage.success('删除成功')
  loadData()
}

const handleSubmit = async () => {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (!form.value.range || form.value.range.length !== 2) {
    ElMessage.warning('请选择活动时间')
    return
  }
  submitting.value = true
  try {
    const payload = {
      title: form.value.title,
      productId: form.value.productId,
      seckillPrice: form.value.seckillPrice,
      stock: form.value.stock,
      limitPerUser: form.value.limitPerUser,
      status: form.value.status,
      startTime: form.value.range[0],
      endTime: form.value.range[1]
    }
    if (form.value.id) {
      await updateSeckill(form.value.id, payload)
      ElMessage.success('修改成功')
    } else {
      await saveSeckill(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    submitting.value = false
  }
}

/* ============ 抢购 ============ */
const buyVisible = ref(false)
const buying = ref(false)
const buyActivity = ref(null)
const buyFormRef = ref()

const buyForm = reactive({
  memberId: null,
  quantity: 1,
  receiver: '',
  phone: '',
  address: '浙江省杭州市西湖区文三路 100 号'
})

const buyRules = {
  memberId: [{ required: true, message: '请选择会员', trigger: 'change' }],
  quantity: [{ required: true, message: '请输入数量', trigger: 'blur' }]
}

const openBuy = (row) => {
  buyActivity.value = row
  buyForm.memberId = members.value[0]?.id || null
  buyForm.quantity = 1
  buyVisible.value = true
}

const submitBuy = async () => {
  const valid = await buyFormRef.value.validate().catch(() => false)
  if (!valid) return
  buying.value = true
  try {
    const res = await buySeckill(buyActivity.value.id, { ...buyForm })
    ElMessage.success(`抢购成功，订单号：${res.data.orderNo}，请在订单管理中支付`)
    buyVisible.value = false
    loadData()
  } finally {
    buying.value = false
  }
}

onMounted(async () => {
  await loadOptions()
  await loadData()
  // 每秒刷新一次当前时间，驱动卡片倒计时
  countdownTimer = setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onUnmounted(() => {
  if (countdownTimer) clearInterval(countdownTimer)
})
</script>

<style scoped>
.seckill-page .page-head {
  margin-bottom: 16px;
}

.page-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

/* 概览统计 */
.seckill-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.stat-item {
  display: flex;
  align-items: center;
  gap: 14px;
  background: var(--mall-card);
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  padding: 16px 18px;
  box-shadow: var(--shadow-sm);
}

.stat-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 21px;
  flex-shrink: 0;
}

.stat-icon-blue {
  background: #eaf1fd;
  color: var(--mall-primary);
}

.stat-icon-green {
  background: #f0fbf2;
  color: #389e0d;
}

.stat-icon-orange {
  background: #fff7e8;
  color: #fa8c16;
}

.stat-icon-red {
  background: #fff1f0;
  color: var(--mall-brand);
}

.stat-value {
  font-size: 22px;
  font-weight: 700;
  color: var(--mall-text-strong);
  line-height: 1.2;
}

.stat-label {
  font-size: 12px;
  color: var(--mall-muted);
  margin-top: 3px;
}

/* 筛选 */
.filter-card {
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 14px 16px 4px;
  margin-bottom: 14px;
}

.filter-card :deep(.el-form-item) {
  margin-bottom: 10px;
}

.list-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.list-hint {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--mall-muted);
}

/* 活动卡片网格 */
.seckill-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
  min-height: 120px;
}

.grid-empty {
  grid-column: 1 / -1;
  padding: 20px 0;
}

.seckill-card {
  display: flex;
  flex-direction: column;
  background: var(--mall-card);
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  overflow: hidden;
  box-shadow: var(--shadow-sm);
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.seckill-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-lg);
}

.card-cover {
  position: relative;
  height: 150px;
  background: linear-gradient(135deg, #fff4ec 0%, #ffe3d3 100%);
  overflow: hidden;
}

.cover-img {
  width: 100%;
  height: 100%;
  display: block;
}

.cover-fallback {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: #f5811f;
  font-size: 12px;
}

.cover-fallback .el-icon {
  font-size: 34px;
  opacity: 0.5;
}

.cover-status {
  position: absolute;
  top: 10px;
  left: 10px;
  background: #fff;
}

.countdown {
  position: absolute;
  right: 10px;
  bottom: 10px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  background: rgba(16, 25, 43, 0.72);
  color: #fff;
  backdrop-filter: blur(2px);
}

.countdown.tone-ongoing {
  background: rgba(255, 77, 79, 0.92);
  box-shadow: 0 4px 12px rgba(255, 77, 79, 0.35);
}

.countdown.tone-upcoming {
  background: rgba(47, 111, 235, 0.92);
}

.countdown.tone-muted {
  background: rgba(16, 25, 43, 0.55);
}

.card-body {
  padding: 14px 16px 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex: 1;
}

.card-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-text-strong);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.card-product {
  font-size: 12px;
  color: var(--mall-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-top: -4px;
}

.price-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.price-group {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.seckill-price {
  font-size: 21px;
  font-weight: 800;
  color: var(--mall-brand);
}

.origin-price {
  font-size: 12px;
  color: #b0b9c6;
  text-decoration: line-through;
}

.limit-tag {
  font-size: 11px;
  color: #d48806;
  background: #fffbe6;
  border: 1px solid #ffe58f;
  border-radius: 5px;
  padding: 1px 6px;
  white-space: nowrap;
}

.progress-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--mall-sub-text);
  margin-top: 2px;
}

.time-line {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 11px;
  color: var(--mall-muted);
  background: #f8fafd;
  border-radius: 7px;
  padding: 7px 9px;
}

.time-sep {
  color: #c3ccd9;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
  padding-top: 10px;
  border-top: 1px dashed #eef1f6;
}

.card-id {
  font-size: 11px;
  color: var(--mall-muted);
  white-space: nowrap;
}

.card-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 0 2px;
}

.card-actions :deep(.el-button + .el-button) {
  margin-left: 8px;
}

.table-footer {
  margin-top: 20px;
}

.mb16 {
  margin-bottom: 16px;
}

.limit-tip {
  margin-left: 10px;
  font-size: 12px;
  color: #9aa5b4;
}

.buy-tip {
  font-size: 12px;
  color: #8a94a6;
  line-height: 1.8;
  background: #fff8ee;
  border-radius: 8px;
  padding: 10px 12px;
}

.buy-tip code {
  color: #f5811f;
}

@media (max-width: 1200px) {
  .seckill-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .seckill-grid {
    grid-template-columns: 1fr;
  }
}

/* 列表栏右侧 */
.list-bar-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

/* 表格视图 */
.seckill-table {
  margin-bottom: 4px;
}

.seckill-table .countdown {
  position: static;
  display: inline-flex;
  margin-top: 6px;
}

.sk-thumb {
  width: 88px;
  height: 50px;
  border-radius: 8px;
  object-fit: cover;
  display: block;
  background: linear-gradient(135deg, #fff4ec 0%, #ffe3d3 100%);
}

.sk-thumb-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #f5811f;
  font-size: 22px;
}

.sk-cell-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--mall-text-strong);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sk-cell-sub {
  font-size: 12px;
  color: var(--mall-muted);
  margin-top: 2px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sk-price {
  font-size: 16px;
}

.sk-origin {
  font-size: 12px;
  color: #b0b9c6;
  text-decoration: line-through;
}

.sk-progress-box {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.sk-progress-box :deep(.el-progress) {
  width: 100%;
}

.sk-progress-text {
  font-size: 11px;
  color: var(--mall-sub-text);
}

.sk-time {
  font-size: 12px;
  color: var(--mall-sub-text);
  line-height: 1.6;
}

.sk-time-sep {
  color: var(--mall-muted);
}
</style>
