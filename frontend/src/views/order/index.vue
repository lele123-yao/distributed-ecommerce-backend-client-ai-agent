<template>
  <div class="order-page">
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">订单管理</h2>
        <p class="page-desc">
          订单通过 ShardingSphere 路由到 2 库 8 表（按 memberId 取模），支持跨分片分页查询
        </p>
      </div>
      <div class="order-head-actions">
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
        <el-button :icon="Download" @click="handleExport">导出</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">模拟下单</el-button>
      </div>
    </div>

    <!-- 订单状态概览 -->
    <div class="order-stat-wrap fade-up fade-up-1">
      <div class="order-stat-head">
        <span class="order-stat-title">订单状态概览</span>
        <span class="order-stat-note">基于当前页数据，点击卡片可快速筛选</span>
      </div>
      <div class="order-stat-grid">
        <div
          v-for="item in statusStatCards"
          :key="item.value"
          class="order-stat-card"
          :class="{ active: isStatusActive(item.value) }"
          :style="{ '--stat-color': item.color, '--stat-bg': item.bg }"
          @click="selectStatus(item.value)"
        >
          <span class="order-stat-icon">
            <el-icon :size="19"><component :is="item.icon" /></el-icon>
          </span>
          <div class="order-stat-info">
            <div class="order-stat-label">{{ item.label }}</div>
            <div class="order-stat-value">{{ item.count }}<em>单</em></div>
          </div>
          <span class="order-stat-tip">{{ item.tip }}</span>
        </div>
      </div>
    </div>

    <div class="mall-card order-main-card fade-up fade-up-2">
      <!-- 状态快捷页签：与筛选区的「状态」下拉双向绑定同一个 query.status -->
      <div class="status-tabs">
        <div
          v-for="tab in statusTabs"
          :key="tab.label"
          class="status-tab"
          :class="{ active: isStatusActive(tab.value) }"
          @click="selectStatus(tab.value)"
        >
          {{ tab.label }}
        </div>
      </div>

      <div class="toolbar">
        <el-form :inline="true" :model="query" class="search-form">
          <el-form-item label="订单号">
            <el-input
              v-model="query.orderNo"
              placeholder="请输入订单号"
              clearable
              style="width: 180px"
              @keyup.enter="handleSearch"
            />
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
            <el-input
              v-model="query.userId"
              placeholder="分片键"
              clearable
              style="width: 110px"
              @keyup.enter="handleSearch"
            />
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
        <div class="spacer"></div>
        <ViewToggle v-model="viewMode" />
      </div>

      <FilterTags :tags="activeTags" @remove="removeTag" @clear="handleReset" />
      <div class="list-total text-muted">共 {{ total }} 条</div>

      <!-- 卡片视图 -->
      <div v-if="viewMode === 'card'" v-loading="loading" class="order-card-list">
        <template v-if="list.length">
          <div v-for="row in list" :key="row.id" class="order-card-item fade-up">
            <div class="order-card-cover">
              <el-image
                v-if="row.productImage"
                :src="toLandscape43(row.productImage)"
                fit="cover"
              />
              <div v-else class="order-card-cover-empty">
                <el-icon :size="28"><Goods /></el-icon>
              </div>
            </div>
            <div class="order-card-main">
              <div class="order-card-row">
                <span class="order-card-no">{{ row.orderNo }}</span>
                <el-tag size="small" :type="ORDER_STATUS[row.status]?.type">
                  {{ ORDER_STATUS[row.status]?.label }}
                </el-tag>
              </div>
              <div class="order-card-member">
                <el-icon><User /></el-icon>
                <span>{{ row.memberNickname || '-' }}</span>
                <span class="sub-text">（ID: {{ row.userId }}）</span>
              </div>
              <div class="order-card-goods">
                <span class="goods-name">{{ row.productName }}</span>
                <span class="order-card-qty">x{{ row.quantity }}</span>
                <el-tag
                  size="small"
                  :type="row.orderType === 2 ? 'danger' : 'info'"
                  effect="plain"
                >
                  {{ row.orderType === 2 ? '秒杀' : '普通' }}
                </el-tag>
              </div>
              <div class="order-card-bottom">
                <div class="order-card-time">
                  <el-icon><Clock /></el-icon>
                  {{ formatDateTime(row.createTime) }}
                </div>
                <div class="order-card-amount">
                  实付 <span class="money">¥{{ formatMoney(row.payAmount) }}</span>
                </div>
              </div>
              <div class="order-card-actions">
                <el-button size="small" type="primary" plain @click="openDetail(row)">详情</el-button>
                <el-button v-if="row.status === 0" size="small" type="success" plain @click="handlePay(row)">支付</el-button>
                <el-button v-if="row.status === 0" size="small" type="warning" plain @click="handleClose(row)">关闭</el-button>
                <el-button v-if="row.status === 1" size="small" type="danger" plain @click="openShip(row)">发货</el-button>
              </div>
            </div>
          </div>
        </template>
        <el-empty v-else description="暂无订单数据，可点击右上角「模拟下单」创建" :image-size="90" />
      </div>

      <el-table v-else v-loading="loading" :data="list" border stripe>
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
          @size-change="handlePageChange"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <!-- 订单详情 -->
    <el-dialog v-model="detailVisible" title="订单详情" width="720px">
      <template #default>
        <div v-if="current" class="order-detail">
          <div class="order-detail-head">
            <div>
              <div class="order-detail-no">{{ current.orderNo }}</div>
              <div class="order-detail-meta">
                下单于 {{ formatDateTime(current.createTime) }} · 会员 {{ current.memberNickname || '-' }}
              </div>
            </div>
            <el-tag :type="ORDER_STATUS[current.status]?.type" effect="dark" size="large">
              {{ ORDER_STATUS[current.status]?.label }}
            </el-tag>
          </div>

          <el-descriptions :column="2" border>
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

          <!-- 订单时间线 -->
          <div class="order-timeline">
            <div class="order-timeline-title">
              <el-icon><Timer /></el-icon>
              订单进度
            </div>
            <el-timeline>
              <el-timeline-item
                v-for="(item, index) in timelineItems"
                :key="index"
                :timestamp="item.time || '待完成'"
                placement="top"
                :type="item.type"
                :hollow="!item.done"
              >
                <div class="order-timeline-label" :class="{ 'is-pending': !item.done }">
                  {{ item.label }}
                </div>
                <div class="order-timeline-desc">{{ item.desc }}</div>
              </el-timeline-item>
            </el-timeline>
          </div>
        </div>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 发货 -->
    <el-dialog v-model="shipVisible" title="订单发货" width="480px">
      <div v-if="shipOrderRow" class="order-ship-card">
        <div class="order-ship-head">
          <span class="order-ship-icon">
            <el-icon :size="20"><Van /></el-icon>
          </span>
          <div>
            <div class="order-ship-no">{{ shipOrderRow.orderNo }}</div>
            <div class="order-ship-sub">请核对收货信息后填写物流单号</div>
          </div>
        </div>
        <div class="order-ship-line">
          <span>收货人</span>
          <b>{{ shipOrderRow.receiver || '-' }}</b>
        </div>
        <div class="order-ship-line">
          <span>联系电话</span>
          <b>{{ shipOrderRow.phone || '-' }}</b>
        </div>
        <div class="order-ship-line">
          <span>收货地址</span>
          <b>{{ shipOrderRow.address || '-' }}</b>
        </div>
      </div>
      <el-form label-width="80px" class="order-ship-form">
        <el-form-item label="物流单号">
          <el-input v-model="shipForm.trackingNo" placeholder="请输入物流单号，如 SF1234567890" />
        </el-form-item>
      </el-form>
      <el-alert
        title="发货后将通过消息通知会员，物流单号可在会员订单中查看"
        type="info"
        :closable="false"
        show-icon
      />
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
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Clock, Download, Goods, Plus, Refresh, Search, User } from '@element-plus/icons-vue'
import FilterTags from '@/components/FilterTags.vue'
import ViewToggle from '@/components/ViewToggle.vue'
import { toLandscape43 } from '@/utils/image'
import { readFilterFromUrl, writeFilterToUrl } from '@/composables/useFilterUrl'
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
const viewMode = ref('card')
const list = ref([])
const total = ref(0)
const dateRange = ref([])
const members = ref([])
const products = ref([])

const route = useRoute()
const router = useRouter()

const defaultQuery = {
  pageNum: 1,
  pageSize: 10,
  orderNo: '',
  status: null,
  orderType: null,
  userId: null
}

// 日期区间由 dateRange 单独维护，这里只为地址栏同步补充两个键
const dateDefaults = { startDate: '', endDate: '' }

const query = reactive({ ...defaultQuery })

// 刷新或从分享链接进入时，用地址栏参数还原筛选条件（日期区间单独回填）
const urlFilter = readFilterFromUrl(route.query, { ...defaultQuery, ...dateDefaults })
const { startDate: urlStartDate, endDate: urlEndDate, ...urlQuery } = urlFilter
Object.assign(query, urlQuery)
if (urlStartDate && urlEndDate) dateRange.value = [urlStartDate, urlEndDate]

// 状态快捷页签：与筛选区的「状态」下拉共用 query.status
const statusTabs = [
  { label: '全部', value: null },
  { label: '待支付(0)', value: 0 },
  { label: '已支付(1)', value: 1 },
  { label: '已关闭(2)', value: 2 },
  { label: '已完成(3)', value: 3 },
  { label: '已发货(4)', value: 4 }
]

// 页签高亮判断：清空状态下拉后（空串）也视为「全部」
const isStatusActive = (value) =>
  value === null ? query.status === null || query.status === '' : query.status === value

// 顶部订单状态统计小卡：数量基于当前页 list 计算，点击可快速筛选
const statusStatCards = computed(() => {
  const countBy = (status) => list.value.filter((row) => row.status === status).length
  return [
    { label: '待支付', value: 0, count: countBy(0), icon: 'Clock', color: '#f5811f', bg: '#fff3e6', tip: '需跟进' },
    { label: '已支付', value: 1, count: countBy(1), icon: 'Wallet', color: '#2f6feb', bg: '#eaf1fd', tip: '待发货' },
    { label: '已发货', value: 4, count: countBy(4), icon: 'Van', color: '#7a5cff', bg: '#f0ecff', tip: '运输中' },
    { label: '已完成', value: 3, count: countBy(3), icon: 'CircleCheck', color: '#389e0d', bg: '#f0fbf2', tip: '已完结' }
  ]
})

// 当前生效的筛选条件（订单页状态由页签承接，不再放进标签）
const ORDER_TYPE_TEXT = { 1: '普通订单', 2: '秒杀订单' }

const activeTags = computed(() => {
  const tags = []
  if (query.orderNo) tags.push({ key: 'orderNo', label: `订单号：${query.orderNo}` })
  if (query.orderType !== null && query.orderType !== '') {
    tags.push({ key: 'orderType', label: `类型：${ORDER_TYPE_TEXT[query.orderType] || query.orderType}` })
  }
  if (query.userId !== null && query.userId !== '') {
    tags.push({ key: 'userId', label: `会员ID：${query.userId}` })
  }
  const [start, end] = dateRange.value || []
  if (start && end) tags.push({ key: 'dateRange', label: `下单日期：${start} ~ ${end}` })
  return tags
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

// 同步筛选条件到地址栏（日期区间一并写入，便于分享）
const syncUrl = () => {
  const [start, end] = dateRange.value || []
  writeFilterToUrl(
    router,
    { ...query, startDate: start || '', endDate: end || '' },
    { ...defaultQuery, ...dateDefaults }
  )
}

const handleSearch = () => {
  query.pageNum = 1
  syncUrl()
  loadData()
}

const handleReset = () => {
  Object.assign(query, defaultQuery)
  dateRange.value = []
  syncUrl()
  loadData()
}

// 点击状态页签：设置状态、页码归 1 后重新加载
const selectStatus = (value) => {
  query.status = value
  query.pageNum = 1
  syncUrl()
  loadData()
}

// 分页变化：页码不写入地址栏，但保持筛选条件同步
const handlePageChange = () => {
  syncUrl()
  loadData()
}

// 移除单个筛选条件：重置为默认值后重新查询（日期区间清空 ref）
const removeTag = (key) => {
  if (key === 'dateRange') {
    dateRange.value = []
  } else {
    query[key] = defaultQuery[key]
  }
  handleSearch()
}

const handleExport = () => {
  ElMessage.info('演示功能')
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

// 订单详情时间线
const timelineItems = computed(() => {
  if (!current.value) return []
  const row = current.value
  const closed = row.status === 2
  const finished = row.status === 3
  return [
    {
      label: '提交订单',
      desc: '订单创建成功，等待买家支付',
      time: formatDateTime(row.createTime),
      type: 'primary',
      done: true
    },
    {
      label: '完成支付',
      desc: row.payTime ? '买家已完成支付' : '等待买家支付',
      time: row.payTime ? formatDateTime(row.payTime) : '',
      type: 'success',
      done: !!row.payTime
    },
    {
      label: '商品发货',
      desc: row.shipTime
        ? `已发货${row.trackingNo ? `，物流单号 ${row.trackingNo}` : ''}`
        : '等待商家发货',
      time: row.shipTime ? formatDateTime(row.shipTime) : '',
      type: 'warning',
      done: !!row.shipTime
    },
    {
      label: closed ? '订单关闭' : '订单完成',
      desc: finished ? '交易已完成，感谢惠顾' : closed ? '订单已关闭，交易终止' : '待买家确认收货',
      time: closed ? '已关闭' : finished ? '已完成' : '',
      type: closed ? 'info' : 'success',
      done: finished || closed
    }
  ]
})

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
.order-page {
  padding-bottom: 8px;
}

.order-head-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.order-head-actions .el-button + .el-button {
  margin-left: 0;
}

/* ============ 状态概览卡 ============ */
.order-stat-wrap {
  margin-bottom: 16px;
}

.order-stat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.order-stat-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.order-stat-note {
  font-size: 12px;
  color: var(--mall-muted);
}

.order-stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.order-stat-card {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  background: var(--mall-card);
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
  cursor: pointer;
  overflow: hidden;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.order-stat-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 4px;
  background: var(--stat-color);
  opacity: 0.75;
}

.order-stat-card:hover {
  transform: translateY(-2px);
  border-color: var(--stat-color);
  box-shadow: var(--shadow);
}

.order-stat-card.active {
  border-color: var(--stat-color);
  box-shadow: 0 8px 20px rgba(31, 45, 61, 0.1);
}

.order-stat-icon {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  color: var(--stat-color);
  background: var(--stat-bg);
}

.order-stat-info {
  flex: 1;
  min-width: 0;
}

.order-stat-label {
  font-size: 12px;
  color: var(--mall-sub-text);
}

.order-stat-value {
  margin-top: 2px;
  font-size: 22px;
  font-weight: 800;
  color: var(--mall-text-strong);
  line-height: 1.15;
}

.order-stat-value em {
  font-size: 11px;
  font-style: normal;
  font-weight: 400;
  color: var(--mall-muted);
  margin-left: 2px;
}

.order-stat-tip {
  align-self: flex-start;
  font-size: 11px;
  color: var(--stat-color);
  background: var(--stat-bg);
  border-radius: 999px;
  padding: 2px 8px;
  white-space: nowrap;
}

/* ============ 主卡片与筛选 ============ */
.order-main-card {
  padding-top: 18px;
}

.toolbar {
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 14px 16px 4px;
}

.status-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 14px;
}

.status-tab {
  padding: 5px 14px;
  font-size: 13px;
  color: #4b5563;
  background: #f4f6fa;
  border: 1px solid #eef1f6;
  border-radius: 999px;
  cursor: pointer;
  transition: color 0.18s, background 0.18s, border-color 0.18s;
}

.status-tab:hover {
  color: var(--mall-primary);
  border-color: #c7d7fb;
}

.status-tab.active {
  color: #fff;
  background: var(--grad-primary);
  border-color: transparent;
  box-shadow: 0 6px 14px rgba(47, 111, 235, 0.22);
}

.list-total {
  margin-bottom: 10px;
}

.search-form :deep(.el-form-item) {
  margin-bottom: 10px;
}

.sub-text {
  font-size: 12px;
  color: var(--mall-muted);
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
  color: var(--mall-brand);
  font-weight: 600;
}

/* ============ 详情 ============ */
.order-detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 14px 16px;
  margin-bottom: 14px;
  border-radius: var(--radius-sm);
  background: linear-gradient(120deg, #f2f6ff 0%, #f7f4ff 100%);
  border: 1px solid #e6edfb;
}

.order-detail-no {
  font-size: 16px;
  font-weight: 800;
  color: var(--mall-text-strong);
  word-break: break-all;
}

.order-detail-meta {
  margin-top: 4px;
  font-size: 12px;
  color: var(--mall-sub-text);
}

.order-timeline {
  margin-top: 18px;
  padding: 16px 18px 4px;
  border: 1px dashed var(--mall-border);
  border-radius: var(--radius-sm);
  background: #fafbfe;
}

.order-timeline-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 14px;
  font-size: 13px;
  font-weight: 700;
  color: var(--mall-text);
}

.order-timeline-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--mall-text);
}

.order-timeline-label.is-pending {
  color: var(--mall-muted);
  font-weight: 400;
}

.order-timeline-desc {
  margin-top: 3px;
  font-size: 12px;
  color: var(--mall-sub-text);
}

/* ============ 发货 ============ */
.order-ship-card {
  padding: 14px 16px;
  border-radius: var(--radius-sm);
  background: #f8fafd;
  border: 1px solid #eef1f6;
}

.order-ship-head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 12px;
  margin-bottom: 10px;
  border-bottom: 1px dashed var(--mall-border);
}

.order-ship-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  color: #fff;
  background: var(--grad-primary);
  box-shadow: 0 8px 16px rgba(47, 111, 235, 0.24);
}

.order-ship-no {
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
  word-break: break-all;
}

.order-ship-sub {
  margin-top: 3px;
  font-size: 12px;
  color: var(--mall-muted);
}

.order-ship-line {
  display: flex;
  gap: 10px;
  font-size: 12px;
  line-height: 1.8;
  color: var(--mall-sub-text);
}

.order-ship-line span {
  flex-shrink: 0;
  width: 56px;
  color: var(--mall-muted);
}

.order-ship-line b {
  font-weight: 500;
  color: var(--mall-text);
  word-break: break-all;
}

.order-ship-form {
  margin-top: 14px;
}

@media (max-width: 992px) {
  .order-stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .order-stat-grid {
    grid-template-columns: 1fr;
  }
  .order-card-item {
    flex-direction: column;
  }
  .order-card-cover {
    width: 100%;
  }
}

/* ============ 订单卡片视图 ============ */
.order-card-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 200px;
}

.order-card-item {
  display: flex;
  gap: 14px;
  padding: 14px;
  background: var(--mall-card);
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.order-card-item:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-lg);
}

.order-card-cover {
  width: 150px;
  flex-shrink: 0;
  aspect-ratio: 4 / 3;
  border-radius: 12px;
  overflow: hidden;
  background: #f0f3f9;
}

.order-card-cover :deep(.el-image) {
  width: 100%;
  height: 100%;
  display: block;
}

.order-card-cover-empty {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--grad-primary);
  color: rgba(255, 255, 255, 0.85);
}

.order-card-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.order-card-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.order-card-no {
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
  font-family: 'SFMono-Regular', Consolas, monospace;
}

.order-card-member {
  margin-top: 6px;
  font-size: 12px;
  color: var(--mall-sub-text);
  display: flex;
  align-items: center;
  gap: 4px;
}

.order-card-goods {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.order-card-qty {
  font-size: 12px;
  color: var(--mall-muted);
}

.order-card-bottom {
  margin-top: auto;
  padding-top: 10px;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
}

.order-card-time {
  font-size: 11px;
  color: var(--mall-muted);
  display: flex;
  align-items: center;
  gap: 4px;
}

.order-card-amount {
  font-size: 12px;
  color: var(--mall-sub-text);
}

.order-card-actions {
  margin-top: 10px;
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
</style>
