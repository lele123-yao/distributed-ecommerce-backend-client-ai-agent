<template>
  <div>
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">订单管理</h2>
        <p class="page-desc">
          订单通过 ShardingSphere 路由到 2 库 8 表（按 memberId 取模），支持跨分片分页查询
        </p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">模拟下单</el-button>
    </div>

    <div class="mall-card fade-up fade-up-1">
      <div class="toolbar">
        <el-form :inline="true" :model="query" class="search-form">
          <el-form-item label="订单号">
            <el-input v-model="query.orderNo" placeholder="请输入订单号" clearable style="width: 180px" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
              <el-option label="待支付" :value="0" />
              <el-option label="已支付" :value="1" />
              <el-option label="已关闭" :value="2" />
              <el-option label="已完成" :value="3" />
              <el-option label="已发货" :value="4" />
            </el-select>
          </el-form-item>
          <el-form-item label="类型">
            <el-select v-model="query.orderType" clearable placeholder="全部" style="width: 120px">
              <el-option label="普通订单" :value="1" />
              <el-option label="秒杀订单" :value="2" />
            </el-select>
          </el-form-item>
          <el-form-item label="会员ID">
            <el-input v-model="query.userId" placeholder="分片键" clearable style="width: 110px" />
          </el-form-item>
          <el-form-item label="下单日期">
            <el-date-picker
              v-model="dateRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始"
              end-placeholder="结束"
              value-format="YYYY-MM-DD"
              style="width: 240px"
              @change="handleSearch"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
        <template #empty>
          <el-empty description="暂无订单数据，可点击右上角「模拟下单」创建" :image-size="90" />
        </template>
        <el-table-column prop="orderNo" label="订单号" width="200" show-overflow-tooltip />
        <el-table-column label="会员" width="130">
          <template #default="{ row }">
            <div>{{ row.memberNickname || '-' }}</div>
            <div class="sub-text">ID: {{ row.userId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="商品" min-width="200">
          <template #default="{ row }">
            <div class="goods-cell">
              <el-image
                v-if="row.productImage"
                :src="row.productImage"
                fit="cover"
                style="width: 36px; height: 36px; border-radius: 6px"
              />
              <span class="goods-name">{{ row.productName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="quantity" label="数量" width="70" />
        <el-table-column label="实付金额" width="110">
          <template #default="{ row }">
            <span class="money">¥{{ formatMoney(row.payAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.orderType === 2 ? 'danger' : 'info'" effect="plain">
              {{ row.orderType === 2 ? '秒杀订单' : '普通订单' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="ORDER_STATUS[row.status]?.type">
              {{ ORDER_STATUS[row.status]?.label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="row.status === 0" link type="success" @click="handlePay(row)">支付</el-button>
            <el-button v-if="row.status === 0" link type="warning" @click="handleClose(row)">关闭</el-button>
            <el-button v-if="row.status === 1" link type="danger" @click="openShip(row)">发货</el-button>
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

    <!-- 订单详情 -->
    <el-dialog v-model="detailVisible" title="订单详情" width="620px">
      <el-descriptions v-if="current" :column="2" border>
        <el-descriptions-item label="订单号" :span="2">{{ current.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="会员">{{ current.memberNickname }}（ID: {{ current.userId }}）</el-descriptions-item>
        <el-descriptions-item label="订单类型">{{ current.orderType === 2 ? '秒杀订单' : '普通订单' }}</el-descriptions-item>
        <el-descriptions-item label="商品" :span="2">{{ current.productName }}</el-descriptions-item>
        <el-descriptions-item label="单价">¥{{ formatMoney(current.unitPrice) }}</el-descriptions-item>
        <el-descriptions-item label="数量">{{ current.quantity }}</el-descriptions-item>
        <el-descriptions-item label="订单金额">¥{{ formatMoney(current.totalAmount) }}</el-descriptions-item>
        <el-descriptions-item label="优惠金额">¥{{ formatMoney(current.discountAmount) }}</el-descriptions-item>
        <el-descriptions-item label="实付金额">¥{{ formatMoney(current.payAmount) }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          {{ ORDER_STATUS[current.status]?.label }}
        </el-descriptions-item>
        <el-descriptions-item label="收货人">{{ current.receiver || '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ current.phone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="收货地址" :span="2">{{ current.address || '-' }}</el-descriptions-item>
        <el-descriptions-item label="物流单号" :span="2">
          <span v-if="current.trackingNo" class="tracking-no">{{ current.trackingNo }}</span>
          <span v-else>待发货</span>
        </el-descriptions-item>
        <el-descriptions-item label="发货时间" :span="2">
          {{ current.shipTime ? formatDateTime(current.shipTime) : '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="下单时间">{{ formatDateTime(current.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ formatDateTime(current.payTime) }}</el-descriptions-item>
        <el-descriptions-item label="分片库表" :span="2">
          <el-tag size="small" type="info" effect="plain">
            mall_order_{{ Math.floorMod(current.userId, 2) }} . t_order_{{ Math.floor(Math.floorMod(current.userId, 8) / 2) }}
          </el-tag>
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 发货 -->
    <el-dialog v-model="shipVisible" title="订单发货" width="460px">
      <div v-if="shipOrderRow" class="ship-info">
        <div class="ship-line">订单号：{{ shipOrderRow.orderNo }}</div>
        <div class="ship-line">
          收货人：{{ shipOrderRow.receiver || '-' }} {{ shipOrderRow.phone || '' }}
        </div>
        <div class="ship-line">收货地址：{{ shipOrderRow.address || '-' }}</div>
      </div>
      <el-form label-width="80px" style="margin-top: 14px">
        <el-form-item label="物流单号">
          <el-input v-model="shipForm.trackingNo" placeholder="请输入物流单号，如 SF1234567890" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="shipVisible = false">取消</el-button>
        <el-button type="primary" :loading="shipping" @click="submitShip">确认发货</el-button>
      </template>
    </el-dialog>

    <!-- 模拟下单 -->
    <el-dialog v-model="createVisible" title="模拟下单" width="560px" destroy-on-close>
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="90px">
        <el-form-item label="下单会员" prop="memberId">
          <el-select v-model="createForm.memberId" placeholder="请选择会员" style="width: 100%" @change="loadMemberCoupons">
            <el-option
              v-for="m in members"
              :key="m.id"
              :label="`${m.nickname}（ID:${m.id}）`"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="商品" prop="productId">
          <el-select v-model="createForm.productId" filterable placeholder="请选择商品" style="width: 100%">
            <el-option
              v-for="p in products"
              :key="p.id"
              :label="`${p.name}（¥${formatMoney(p.price)}）`"
              :value="p.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="数量" prop="quantity">
          <el-input-number v-model="createForm.quantity" :min="1" :max="20" controls-position="right" />
        </el-form-item>
        <el-form-item label="优惠券">
          <el-select v-model="createForm.couponId" clearable placeholder="不使用优惠券" style="width: 100%">
            <el-option
              v-for="c in memberCoupons"
              :key="c.id"
              :label="`${c.couponName}（减 ¥${formatMoney(c.amount)}）`"
              :value="c.couponId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="收货人">
          <el-input v-model="createForm.receiver" placeholder="收货人姓名" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="createForm.phone" placeholder="联系电话" maxlength="11" />
        </el-form-item>
        <el-form-item label="收货地址">
          <el-input v-model="createForm.address" type="textarea" :rows="2" />
        </el-form-item>
        <el-alert
          title="订单创建后通过 RocketMQ 事务消息落库，并投递延迟消息（2 分钟），到期未支付自动关单（MQ 不可用时降级 Redis 过期监听）"
          type="info"
          :closable="false"
          show-icon
        />
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">提交订单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  closeOrder,
  createOrder,
  getMemberOptions,
  getOrderPage,
  getProductPage,
  getUserCouponPage,
  payOrder,
  shipOrder
} from '@/api'
import { formatDateTime, formatMoney, ORDER_STATUS } from '@/utils/format'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const dateRange = ref([])
const members = ref([])
const products = ref([])

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  orderNo: '',
  status: null,
  orderType: null,
  userId: null
})

const loadData = async () => {
  loading.value = true
  try {
    const params = { ...query }
    if (dateRange.value && dateRange.value.length === 2) {
      params.startDate = dateRange.value[0]
      params.endDate = dateRange.value[1]
    }
    if (params.userId === '' || params.userId === null) delete params.userId
    const res = await getOrderPage(params)
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.pageNum = 1
  loadData()
}

const handleReset = () => {
  Object.assign(query, { pageNum: 1, pageSize: 10, orderNo: '', status: null, orderType: null, userId: null })
  dateRange.value = []
  loadData()
}

const handlePay = async (row) => {
  await ElMessageBox.confirm(`确认支付订单 ${row.orderNo}（¥${formatMoney(row.payAmount)}）吗？`, '支付确认', {
    type: 'warning'
  })
  await payOrder(row.id)
  ElMessage.success('支付成功')
  loadData()
}

const handleClose = async (row) => {
  await ElMessageBox.confirm(`确认关闭订单 ${row.orderNo} 吗？`, '提示', { type: 'warning' })
  await closeOrder(row.id)
  ElMessage.success('订单已关闭')
  loadData()
}

/* ============ 详情 ============ */
const detailVisible = ref(false)
const current = ref(null)

const openDetail = (row) => {
  current.value = row
  detailVisible.value = true
}

/* ============ 发货 ============ */
const shipVisible = ref(false)
const shipping = ref(false)
const shipOrderRow = ref(null)
const shipForm = reactive({ trackingNo: '' })

const openShip = (row) => {
  shipOrderRow.value = row
  shipForm.trackingNo = ''
  shipVisible.value = true
}

const submitShip = async () => {
  if (!shipForm.trackingNo.trim()) {
    ElMessage.warning('请填写物流单号')
    return
  }
  shipping.value = true
  try {
    await shipOrder(shipOrderRow.value.id, shipForm.trackingNo.trim())
    ElMessage.success('发货成功，会员可查看物流单号')
    shipVisible.value = false
    loadData()
  } finally {
    shipping.value = false
  }
}

/* ============ 模拟下单 ============ */
const createVisible = ref(false)
const creating = ref(false)
const createFormRef = ref()
const memberCoupons = ref([])

const createForm = reactive({
  memberId: null,
  productId: null,
  quantity: 1,
  couponId: null,
  receiver: '',
  phone: '',
  address: '广东省深圳市南山区科技园 8 号'
})

const createRules = {
  memberId: [{ required: true, message: '请选择会员', trigger: 'change' }],
  productId: [{ required: true, message: '请选择商品', trigger: 'change' }],
  quantity: [{ required: true, message: '请输入数量', trigger: 'blur' }]
}

const openCreate = () => {
  Object.assign(createForm, {
    memberId: members.value[0]?.id || null,
    productId: products.value[0]?.id || null,
    quantity: 1,
    couponId: null,
    receiver: '',
    phone: '',
    address: '广东省深圳市南山区科技园 8 号'
  })
  createVisible.value = true
  loadMemberCoupons()
}

const loadMemberCoupons = async () => {
  createForm.couponId = null
  if (!createForm.memberId) {
    memberCoupons.value = []
    return
  }
  const res = await getUserCouponPage({
    pageNum: 1,
    pageSize: 50,
    memberId: createForm.memberId,
    status: 0
  })
  memberCoupons.value = res.data.records || []
}

const submitCreate = async () => {
  const valid = await createFormRef.value.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    const res = await createOrder({ ...createForm })
    ElMessage.success(`下单成功，订单号：${res.data.orderNo}`)
    createVisible.value = false
    loadData()
  } finally {
    creating.value = false
  }
}

onMounted(async () => {
  const [mRes, pRes] = await Promise.all([
    getMemberOptions(),
    getProductPage({ pageNum: 1, pageSize: 100, status: 1 })
  ])
  members.value = mRes.data || []
  products.value = pRes.data.records || []
  await loadData()
})
</script>

<style scoped>
.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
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

.sub-text {
  font-size: 12px;
  color: #9aa5b4;
}

.goods-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.goods-name {
  font-size: 13px;
  color: #33415c;
}

.tracking-no {
  color: #ff4d4f;
  font-weight: 600;
}

.ship-info {
  background: #f7f8fa;
  border-radius: 10px;
  padding: 12px 14px;
  font-size: 13px;
  color: #4b5563;
}

.ship-line {
  margin-bottom: 6px;
  line-height: 1.6;
}

.ship-line:last-child {
  margin-bottom: 0;
}
</style>
