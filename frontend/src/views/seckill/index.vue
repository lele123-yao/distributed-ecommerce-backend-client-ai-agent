<template>
  <div>
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">秒杀管理</h2>
        <p class="page-desc">
          秒杀下单使用 Redisson 分布式锁串行化扣减库存，并配合数据库条件更新双重防止超卖
        </p>
      </div>
    </div>

    <div class="mall-card fade-up fade-up-1">
      <div class="toolbar">
        <el-form :inline="true" :model="query" class="search-form">
          <el-form-item label="活动标题">
            <el-input v-model="query.title" placeholder="请输入活动标题" clearable style="width: 180px" />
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
        <div class="spacer"></div>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增秒杀活动</el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <template #empty>
          <el-empty description="暂无秒杀活动，点击右上角「新增秒杀活动」创建" :image-size="90" />
        </template>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column label="秒杀商品" min-width="230">
          <template #default="{ row }">
            <div class="goods-cell">
              <el-image
                v-if="row.productImage"
                :src="row.productImage"
                fit="cover"
                style="width: 44px; height: 44px; border-radius: 8px"
              />
              <div class="goods-info">
                <div class="goods-title">{{ row.title }}</div>
                <div class="goods-name">{{ row.productName }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="秒杀价" width="120">
          <template #default="{ row }">
            <div class="money">¥{{ formatMoney(row.seckillPrice) }}</div>
            <div class="origin-price">¥{{ formatMoney(row.originalPrice) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="库存进度" width="170">
          <template #default="{ row }">
            <div class="progress-box">
              <el-progress
                :percentage="soldPercent(row)"
                :stroke-width="8"
                :show-text="false"
                :color="soldPercent(row) >= 100 ? '#f56c6c' : '#f5811f'"
              />
              <span class="progress-text">已售 {{ row.sold }}/{{ Number(row.sold) + Number(row.stock) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="limitPerUser" label="限购" width="70" />
        <el-table-column label="活动时间" width="215">
          <template #default="{ row }">
            <div class="time-cell">{{ formatDateTime(row.startTime) }}</div>
            <div class="time-cell">至 {{ formatDateTime(row.endTime) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="SHELF_STATUS[row.status]?.type" size="small">
              {{ SHELF_STATUS[row.status]?.label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" @click="openBuy(row)">立即抢购</el-button>
            <el-button link :type="row.status === 1 ? 'warning' : 'primary'" @click="toggleStatus(row)">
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
          @size-change="loadData"
          @current-change="loadData"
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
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

const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const products = ref([])
const members = ref([])
const dialogVisible = ref(false)
const formRef = ref()

const query = reactive({ pageNum: 1, pageSize: 10, title: '', status: null })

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
  loadData()
}

const handleReset = () => {
  Object.assign(query, { pageNum: 1, pageSize: 10, title: '', status: null })
  loadData()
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

.goods-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.goods-title {
  font-size: 13px;
  color: #24314a;
  font-weight: 500;
}

.goods-name {
  font-size: 12px;
  color: #9aa5b4;
  margin-top: 3px;
}

.origin-price {
  font-size: 12px;
  color: #b0b9c6;
  text-decoration: line-through;
}

.progress-box {
  display: flex;
  align-items: center;
  gap: 8px;
}

.progress-box :deep(.el-progress) {
  flex: 1;
}

.progress-text {
  font-size: 12px;
  color: #7b8794;
  white-space: nowrap;
}

.time-cell {
  font-size: 12px;
  color: #7b8794;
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
</style>
