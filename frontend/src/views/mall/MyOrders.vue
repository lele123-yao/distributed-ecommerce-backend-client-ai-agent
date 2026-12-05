<template>
  <div class="orders-page">
    <!-- 页头 -->
    <section class="orders-hero fade-up">
      <span class="hero-glow"></span>
      <div class="hero-main">
        <div class="hero-tag"><el-icon><List /></el-icon> 我的订单</div>
        <h1>每一笔订单，都值得被好好跟踪</h1>
        <p>下单后可在此支付、查看物流并确认收货</p>
      </div>
      <div class="hero-stat">
        <div class="stat-num">{{ total }}</div>
        <div class="stat-label">笔订单</div>
      </div>
    </section>

    <!-- 状态筛选 -->
    <div class="orders-tabs fade-up fade-up-1">
      <el-radio-group v-model="status" class="seg-tabs" @change="handleTabChange">
        <el-radio-button :label="null">全部</el-radio-button>
        <el-radio-button :label="0">待支付</el-radio-button>
        <el-radio-button :label="1">已支付</el-radio-button>
        <el-radio-button :label="4">已发货</el-radio-button>
        <el-radio-button :label="3">已完成</el-radio-button>
        <el-radio-button :label="2">已关闭</el-radio-button>
      </el-radio-group>
    </div>

    <div v-loading="loading" class="order-list">
      <div
        v-for="order in orders"
        :key="order.id"
        class="order-card fade-up"
        :class="'status-' + order.status"
      >
        <span class="status-strip"></span>
        <div class="order-head">
          <div class="order-head-left">
            <span class="order-no">订单号：{{ order.orderNo }}</span>
            <span class="order-time">{{ formatDateTime(order.createTime) }}</span>
            <el-tag v-if="order.orderType === 2" size="small" effect="plain">秒杀</el-tag>
          </div>
          <el-tag :type="statusInfo(order.status).type" effect="dark" size="small">
            {{ statusInfo(order.status).label }}
          </el-tag>
        </div>

        <div class="order-body">
          <div class="order-goods">
            <div class="orders-thumb">
              <img v-if="order.productImage" :src="toLandscape43(order.productImage)" :alt="order.productName" />
              <div v-else class="orders-thumb-placeholder">{{ (order.productName || '商品').slice(0, 2) }}</div>
            </div>
            <div class="goods-meta">
              <div class="goods-name" @click="router.push(`/mall/product/${order.productId}`)">
                {{ order.productName }}
              </div>
              <div class="goods-price">¥{{ formatMoney(order.unitPrice) }} × {{ order.quantity }}</div>
            </div>
            <div class="order-amount">
              <div class="amount">¥{{ formatMoney(order.payAmount) }}</div>
              <div class="amount-label">实付</div>
            </div>
          </div>

          <div class="order-info">
            <div class="info-line">
              <span class="info-label">收货信息</span>
              <span>{{ order.receiver }} {{ order.phone }}</span>
            </div>
            <div class="info-line">
              <span class="info-label">收货地址</span>
              <span>{{ order.address }}</span>
            </div>
            <div v-if="order.trackingNo" class="info-line tracking">
              <span class="info-label">物流单号</span>
              <span>{{ order.trackingNo }}</span>
              <span class="ship-time">发货时间：{{ formatDateTime(order.shipTime) }}</span>
            </div>
            <div v-if="order.remark" class="info-line">
              <span class="info-label">备注</span>
              <span>{{ order.remark }}</span>
            </div>
          </div>
        </div>

        <div class="order-foot">
          <div class="order-foot-summary">
            <span>共 {{ order.quantity || 0 }} 件商品</span>
            <span>合计 <b>¥{{ formatMoney(order.payAmount) }}</b></span>
          </div>
          <div class="order-foot-actions">
            <el-button size="small" round @click="handleDetail(order)">查看详情</el-button>
            <template v-if="order.status === 0">
              <el-button size="small" round @click="handleCancel(order)">取消订单</el-button>
              <el-button size="small" type="danger" round @click="handlePay(order)">立即支付</el-button>
            </template>
            <template v-else-if="order.status === 1">
              <span class="wait-ship"><el-icon><Van /></el-icon> 商家正在备货，等待发货</span>
            </template>
            <template v-else-if="order.status === 4">
              <el-button size="small" type="danger" round @click="handleConfirm(order)">确认收货</el-button>
            </template>
            <template v-else-if="order.status === 3">
              <span class="finished">交易已完成，感谢您的购买</span>
            </template>
            <template v-else>
              <span class="finished">订单已关闭</span>
            </template>
          </div>
        </div>
      </div>

      <div v-if="!loading && orders.length === 0" class="empty-wrap">
        <el-empty description="这里还没有相关订单，去挑几件好物吧">
          <el-button type="danger" round @click="router.push('/mall/home')">去逛逛</el-button>
        </el-empty>
      </div>
    </div>

    <div v-if="total > pageSize" class="pager">
      <el-pagination
        background
        layout="prev, pager, next"
        :total="total"
        :page-size="pageSize"
        :current-page="pageNum"
        @current-change="handlePageChange"
      />
    </div>

    <el-dialog v-model="detailVisible" title="订单详情" width="560px">
      <div v-loading="detailLoading">
        <el-descriptions v-if="detail" :column="1" border>
          <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="订单状态">
            <el-tag :type="statusInfo(detail.status).type" size="small">
              {{ statusInfo(detail.status).label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="商品">
            {{ detail.productName }} × {{ detail.quantity }}
          </el-descriptions-item>
          <el-descriptions-item label="实付金额">¥{{ formatMoney(detail.payAmount) }}</el-descriptions-item>
          <el-descriptions-item label="收货人">{{ detail.receiver }} {{ detail.phone }}</el-descriptions-item>
          <el-descriptions-item label="收货地址">{{ detail.address }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.trackingNo" label="物流单号">
            {{ detail.trackingNo }}
          </el-descriptions-item>
          <el-descriptions-item v-if="detail.remark" label="订单备注">{{ detail.remark }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.payTime" label="支付时间">
            {{ formatDateTime(detail.payTime) }}
          </el-descriptions-item>
        </el-descriptions>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { cancelMyOrder, confirmMyOrder, getMyOrderDetail, getMyOrderPage, payMyOrder } from '@/api'
import { formatDateTime, formatMoney, ORDER_STATUS } from '@/utils/format'
import { toLandscape43 } from '@/utils/image'

const router = useRouter()

const orders = ref([])
const status = ref(null)
const pageNum = ref(1)
const pageSize = 5
const total = ref(0)
const loading = ref(false)
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

const statusInfo = (value) => ORDER_STATUS[value] || { label: '未知', type: 'info' }

const load = async () => {
  loading.value = true
  try {
    const res = await getMyOrderPage({
      pageNum: pageNum.value,
      pageSize,
      status: status.value === null ? undefined : status.value
    })
    orders.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleTabChange = () => {
  pageNum.value = 1
  load()
}

const handlePageChange = (page) => {
  pageNum.value = page
  load()
}

const handleDetail = async (order) => {
  detail.value = order
  detailVisible.value = true
  detailLoading.value = true
  try {
    const res = await getMyOrderDetail(order.id)
    detail.value = res.data || order
  } finally {
    detailLoading.value = false
  }
}

const handlePay = async (order) => {
  await ElMessageBox.confirm('演示环境将模拟支付成功，是否继续？', '模拟支付', { type: 'warning' })
  await payMyOrder(order.id)
  ElMessage.success('支付成功')
  load()
}

const handleCancel = async (order) => {
  await ElMessageBox.confirm('确定取消该订单吗？', '提示', { type: 'warning' })
  await cancelMyOrder(order.id)
  ElMessage.success('订单已取消')
  load()
}

const handleConfirm = async (order) => {
  await ElMessageBox.confirm('确认已收到商品吗？', '确认收货', { type: 'info' })
  await confirmMyOrder(order.id)
  ElMessage.success('已确认收货')
  load()
}

onMounted(load)
</script>

<style scoped>
/* ============ 页头 ============ */
.orders-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 26px 34px;
  border-radius: var(--radius-lg);
  background: var(--grad-brand-deep);
  color: #fff;
  overflow: hidden;
  box-shadow: 0 16px 36px rgba(122, 30, 51, 0.26);
  margin-bottom: 18px;
}

.hero-glow {
  position: absolute;
  width: 300px;
  height: 300px;
  border-radius: 50%;
  right: 22%;
  top: -160px;
  background: rgba(255, 190, 130, 0.42);
  filter: blur(70px);
  pointer-events: none;
}

.hero-main {
  position: relative;
  z-index: 2;
}

.hero-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  padding: 5px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.24);
  margin-bottom: 12px;
}

.hero-main h1 {
  margin: 0 0 8px;
  font-size: 25px;
  font-weight: 800;
}

.hero-main p {
  margin: 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.8);
}

.hero-stat {
  position: relative;
  z-index: 2;
  flex-shrink: 0;
  text-align: center;
  padding: 16px 30px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.22);
  backdrop-filter: blur(10px);
}

.stat-num {
  font-size: 34px;
  font-weight: 800;
  line-height: 1;
}

.stat-label {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.72);
  margin-top: 6px;
}

/* ============ 筛选 ============ */
.orders-tabs {
  margin-bottom: 16px;
}

.seg-tabs :deep(.el-radio-button__inner) {
  border: 1px solid var(--mall-border);
  background: #fff;
  color: #4b5563;
  padding: 8px 20px;
  font-weight: 600;
  box-shadow: none;
}

.seg-tabs :deep(.el-radio-button:first-child .el-radio-button__inner) {
  border-radius: 10px 0 0 10px;
}

.seg-tabs :deep(.el-radio-button:last-child .el-radio-button__inner) {
  border-radius: 0 10px 10px 0;
}

.seg-tabs :deep(.el-radio-button__original-radio:checked + .el-radio-button__inner) {
  background: var(--grad-brand);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 6px 16px rgba(255, 77, 79, 0.22);
}

/* ============ 订单卡 ============ */
.order-list {
  min-height: 260px;
}

.order-card {
  position: relative;
  background: #fff;
  border-radius: var(--radius);
  margin-bottom: 16px;
  box-shadow: var(--shadow-sm);
  overflow: hidden;
  border: 1px solid var(--mall-border);
  transition: box-shadow 0.22s ease;
}

.order-card:hover {
  box-shadow: var(--shadow-lg);
}

.status-strip {
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 4px;
  background: #c9d2de;
}

.status-0 .status-strip { background: #faad14; }
.status-1 .status-strip { background: #33c46a; }
.status-2 .status-strip { background: #a8b3c4; }
.status-3 .status-strip { background: var(--mall-primary); }
.status-4 .status-strip { background: #ff8f3c; }

.order-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 13px 20px 13px 24px;
  background: #fafbfc;
  border-bottom: 1px solid var(--mall-border);
  gap: 12px;
}

.order-head-left {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12px;
  color: var(--mall-sub-text);
  flex-wrap: wrap;
}

.order-no {
  color: var(--mall-text-strong);
  font-weight: 600;
}

.order-body {
  padding: 16px 20px 4px 24px;
}

.order-goods {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.orders-thumb {
  width: 140px;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-sm);
  overflow: hidden;
  background: #f7f8fa;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 16px rgba(31, 45, 61, 0.08);
}

.orders-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.orders-thumb-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  color: #fff;
  font-weight: 800;
  letter-spacing: 1px;
  background: var(--grad-brand);
}

.goods-meta {
  flex: 1;
  min-width: 0;
}

.goods-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--mall-text-strong);
  cursor: pointer;
  transition: color 0.18s ease;
}

.goods-name:hover {
  color: var(--mall-brand);
}

.goods-price {
  font-size: 12px;
  color: var(--mall-muted);
  margin-top: 6px;
}

.order-amount {
  text-align: right;
}

.amount {
  font-size: 20px;
  font-weight: 800;
  color: var(--mall-brand);
}

.amount-label {
  font-size: 11px;
  color: var(--mall-muted);
}

.order-info {
  margin: 14px 0;
  padding: 12px 14px;
  background: #fafbfc;
  border-radius: var(--radius-sm);
  font-size: 13px;
  color: #4b5563;
}

.info-line {
  display: flex;
  gap: 10px;
  margin-bottom: 6px;
  line-height: 1.6;
}

.info-line:last-child {
  margin-bottom: 0;
}

.info-label {
  color: var(--mall-muted);
  flex-shrink: 0;
  width: 60px;
}

.info-line.tracking {
  color: var(--mall-brand);
  font-weight: 600;
  align-items: center;
}

.ship-time {
  color: var(--mall-muted);
  font-weight: 400;
  margin-left: 12px;
}

.order-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding: 12px 20px 16px;
  border-top: 1px dashed var(--mall-border);
  margin: 0 20px 0 24px;
}

.order-foot-summary {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 12px;
  color: var(--mall-muted);
}

.order-foot-summary b {
  font-size: 16px;
  font-weight: 800;
  color: var(--mall-brand);
}

.order-foot-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.wait-ship,
.finished {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--mall-muted);
}

.wait-ship {
  color: #d48806;
}

.empty-wrap {
  background: #fff;
  border-radius: var(--radius);
  border: 1px solid var(--mall-border);
  box-shadow: var(--shadow-sm);
  padding: 30px 20px;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 8px;
}

@media (max-width: 900px) {
  .orders-hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px;
  }
}
</style>
