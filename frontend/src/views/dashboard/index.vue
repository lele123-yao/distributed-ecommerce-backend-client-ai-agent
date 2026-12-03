<template>
  <div class="dash-page" v-loading="loading">
    <!-- 欢迎横幅 -->
    <section class="dash-hero fade-up">
      <span class="dash-hero-glow"></span>
      <span class="dash-hero-glow dash-hero-glow--2"></span>
      <div class="dash-hero-main">
        <div class="dash-hero-tag"><el-icon><DataLine /></el-icon> 数据看板</div>
        <h2>运营数据总览</h2>
        <p>实时掌握商品、会员、订单与营销活动核心指标</p>
      </div>
      <div class="dash-hero-side">
        <div class="dash-hero-media">
          <el-image v-if="heroCover" :src="heroCover" fit="cover" class="dash-hero-img" />
          <template v-else>
            <el-icon :size="40" class="dash-hero-fb-icon"><Goods /></el-icon>
            <span class="dash-hero-media-name">{{ heroProductName }}</span>
          </template>
        </div>
        <span class="dash-sync"><i class="dash-live"></i>数据实时同步</span>
        <div class="dash-hero-actions">
          <el-button class="dash-btn-ghost" :icon="Download" @click="handleExport">导出报表</el-button>
          <el-button class="dash-btn-primary" :icon="List" @click="$router.push('/order')">进入订单</el-button>
          <el-button :icon="Refresh" circle class="dash-refresh" @click="loadData" />
        </div>
      </div>
    </section>

    <!-- 指标卡 -->
    <el-row :gutter="16" class="dash-stat-row fade-up fade-up-1">
      <el-col v-for="card in statCards" :key="card.key" :xs="12" :sm="12" :md="6">
        <div class="dash-stat-card">
          <div class="dash-stat-icon" :style="{ background: card.grad }">
            <el-icon :size="22"><component :is="card.icon" /></el-icon>
          </div>
          <div class="dash-stat-body">
            <div class="dash-stat-label">{{ card.label }}</div>
            <div class="dash-stat-value">
              <span v-if="card.prefix" class="dash-stat-prefix">{{ card.prefix }}</span>{{ card.value }}
              <span v-if="card.suffix" class="dash-stat-suffix">{{ card.suffix }}</span>
            </div>
            <div class="dash-stat-extra">{{ card.extra }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 快捷操作入口 -->
    <div class="mall-card dash-quick fade-up fade-up-2">
      <div class="dash-card-head">
        <span class="dash-card-title">快捷操作</span>
        <span class="dash-card-sub">常用运营入口，一键直达</span>
      </div>
      <div class="dash-quick-grid">
        <div
          v-for="item in quickActions"
          :key="item.path"
          class="dash-quick-item"
          @click="$router.push(item.path)"
        >
          <span class="dash-quick-icon" :style="{ background: item.bg, color: item.color }">
            <el-icon :size="20"><component :is="item.icon" /></el-icon>
          </span>
          <div class="dash-quick-info">
            <div class="dash-quick-label">{{ item.label }}</div>
            <div class="dash-quick-desc">{{ item.desc }}</div>
          </div>
          <el-icon class="dash-quick-arrow"><ArrowRight /></el-icon>
        </div>
      </div>
    </div>

    <!-- 主内容：左侧图表与订单，右侧状态与待办 -->
    <el-row :gutter="16" class="fade-up fade-up-3">
      <el-col :xs="24" :lg="16">
        <div class="mall-card dash-chart-card">
          <div class="dash-card-head">
            <span class="dash-card-title">近 7 天订单趋势</span>
            <div class="dash-legend">
              <span class="dash-dot dash-dot--blue"></span>订单数
              <span class="dash-dot dash-dot--green"></span>成交额
            </div>
          </div>
          <div ref="trendRef" class="dash-chart"></div>
        </div>

        <div class="mall-card dash-table-card">
          <div class="dash-card-head">
            <span class="dash-card-title">最新订单</span>
            <el-button link type="primary" @click="$router.push('/order')">查看全部</el-button>
          </div>
          <el-table :data="recentOrders" size="small">
            <template #empty>
              <el-empty description="暂无最新订单" :image-size="70" />
            </template>
            <el-table-column prop="orderNo" label="订单号" min-width="150" show-overflow-tooltip />
            <el-table-column prop="memberNickname" label="会员" width="90" />
            <el-table-column prop="productName" label="商品" min-width="150" show-overflow-tooltip />
            <el-table-column label="实付" width="100">
              <template #default="{ row }">
                <span class="money">¥{{ formatMoney(row.payAmount) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag size="small" :type="ORDER_STATUS[row.status]?.type">
                  {{ ORDER_STATUS[row.status]?.label || '-' }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-col>

      <el-col :xs="24" :lg="8">
        <div class="mall-card dash-chart-card">
          <div class="dash-card-head">
            <span class="dash-card-title">订单状态分布</span>
          </div>
          <div ref="pieRef" class="dash-chart dash-chart--pie"></div>
        </div>

        <div class="mall-card dash-side-card">
          <div class="dash-card-head">
            <span class="dash-card-title">系统状态</span>
            <span class="dash-card-sub">全部正常</span>
          </div>
          <div class="dash-status-list">
            <div v-for="item in systemStatus" :key="item.name" class="dash-status-item">
              <span class="dash-status-dot"></span>
              <div class="dash-status-info">
                <div class="dash-status-name">{{ item.name }}</div>
                <div class="dash-status-desc">{{ item.desc }}</div>
              </div>
              <span class="dash-status-value">{{ item.value }}</span>
            </div>
          </div>
        </div>

        <div class="mall-card dash-side-card">
          <div class="dash-card-head">
            <span class="dash-card-title">待办事项</span>
            <span class="tag-soft gold">今日</span>
          </div>
          <div class="dash-todo-list">
            <div
              v-for="item in todoList"
              :key="item.label"
              class="dash-todo-item"
              @click="$router.push(item.path)"
            >
              <div class="dash-todo-main">
                <div class="dash-todo-label">{{ item.label }}</div>
                <div class="dash-todo-desc">{{ item.desc }}</div>
              </div>
              <span class="dash-todo-count">{{ item.count }}</span>
              <el-icon class="dash-todo-arrow"><ArrowRight /></el-icon>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import { ArrowRight, DataLine, Download, List, Refresh } from '@element-plus/icons-vue'
import { getDashboardAll } from '@/api'
import { formatMoney, ORDER_STATUS } from '@/utils/format'
import { toLandscape } from '@/utils/image'

const loading = ref(false)
const overview = ref({})
const trend = ref([])
const statusDistribution = ref([])
const topProducts = ref([])
const recentOrders = ref([])

// 欢迎横幅装饰图：取一条商品 cover（优先最新订单商品图），转 16:9 横图；取不到则用渐变占位
const heroCover = computed(() => {
  const candidates = [...recentOrders.value, ...topProducts.value]
  for (const item of candidates) {
    const url = item?.productImage || item?.cover || item?.productCover || item?.image
    if (url) return toLandscape(url)
  }
  return ''
})

const heroProductName = computed(() => {
  const p = recentOrders.value[0] || topProducts.value[0]
  return p?.productName || '热销好物'
})

const trendRef = ref()
const pieRef = ref()
let trendChart = null
let pieChart = null

// 四张核心指标卡（渐变图标）
const statCards = computed(() => [
  {
    key: 'product',
    label: '商品总数',
    value: overview.value.productCount ?? 0,
    suffix: '件',
    icon: 'Goods',
    grad: 'linear-gradient(135deg, #4b84f5 0%, #7a5cff 100%)',
    extra: `在售活动 ${overview.value.seckillCount ?? 0} 场`
  },
  {
    key: 'member',
    label: '会员总数',
    value: overview.value.memberCount ?? 0,
    suffix: '人',
    icon: 'User',
    grad: 'linear-gradient(135deg, #9b6bff 0%, #e05cff 100%)',
    extra: `可领优惠券 ${overview.value.couponCount ?? 0} 张`
  },
  {
    key: 'order',
    label: '订单总数',
    value: overview.value.orderCount ?? 0,
    suffix: '单',
    icon: 'List',
    grad: 'linear-gradient(135deg, #13a8a8 0%, #48d6b0 100%)',
    extra: `今日新增 ${overview.value.todayOrderCount ?? 0} 单`
  },
  {
    key: 'amount',
    label: '累计成交金额',
    value: formatMoney(overview.value.paidAmount),
    prefix: '¥',
    icon: 'Money',
    grad: 'linear-gradient(135deg, #ffb347 0%, #ff7a45 100%)',
    extra: `今日成交 ¥${formatMoney(overview.value.todayAmount)}`
  }
])

// 快捷操作入口（静态演示）
const quickActions = [
  { label: '新增商品', desc: '发布在售商品', icon: 'Plus', color: '#2f6feb', bg: '#eaf1fd', path: '/product' },
  { label: '订单发货', desc: '处理待发货订单', icon: 'Van', color: '#13a8a8', bg: '#e4f7f4', path: '/order' },
  { label: '新增会员', desc: '维护会员资料', icon: 'User', color: '#7a5cff', bg: '#f0ecff', path: '/member' },
  { label: '优惠券', desc: '配置营销券', icon: 'Ticket', color: '#f5811f', bg: '#fff3e6', path: '/coupon' },
  { label: '秒杀活动', desc: '创建限时秒杀', icon: 'AlarmClock', color: '#ff4d4f', bg: '#fff1f0', path: '/seckill' },
  { label: '分类品牌', desc: '维护类目体系', icon: 'Grid', color: '#389e0d', bg: '#f0fbf2', path: '/category' }
]

// 系统状态（静态演示）
const systemStatus = [
  { name: 'MySQL 主从', desc: '2 库 8 表 · 分片正常', value: '99.98%' },
  { name: 'Redis 缓存', desc: '库存 / 购物车', value: '4.2ms' },
  { name: 'RocketMQ', desc: '事务消息投递', value: '正常' },
  { name: 'MinIO 存储', desc: '图片资源服务', value: '正常' }
]

// 待办事项：优先复用接口返回的统计值
const distCount = (status) =>
  Number(statusDistribution.value.find((s) => Number(s.status) === status)?.count || 0)

const todoList = computed(() => [
  { label: '待支付订单', desc: '关注支付转化', count: distCount(0), path: '/order' },
  { label: '待发货订单', desc: '已支付等待发货', count: distCount(1), path: '/order' },
  { label: '在库商品', desc: '持续维护商品信息', count: overview.value.productCount ?? 0, path: '/product' },
  { label: '会员总数', desc: '会员运营与召回', count: overview.value.memberCount ?? 0, path: '/member' }
])

const handleExport = () => {
  ElMessage.info('演示功能')
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getDashboardAll()
    const data = res.data || {}
    overview.value = data.overview || {}
    trend.value = data.trend || []
    statusDistribution.value = data.statusDistribution || []
    topProducts.value = data.topProducts || []
    recentOrders.value = data.recentOrders || []
    await nextTick()
    renderTrend()
    renderPie()
  } finally {
    loading.value = false
  }
}

const renderTrend = () => {
  if (!trendRef.value) return
  if (!trendChart) trendChart = echarts.init(trendRef.value)
  const dates = trend.value.map((t) => t.date)
  const counts = trend.value.map((t) => t.orderCount)
  const amounts = trend.value.map((t) => Number(t.amount || 0))
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 40, right: 20, top: 30, bottom: 30 },
    xAxis: {
      type: 'category',
      data: dates,
      axisLine: { lineStyle: { color: '#e3e9f2' } },
      axisLabel: { color: '#8a94a6' }
    },
    yAxis: [
      {
        type: 'value',
        name: '订单数',
        nameTextStyle: { color: '#9aa5b4' },
        splitLine: { lineStyle: { color: '#f0f3f9' } },
        axisLabel: { color: '#8a94a6' }
      },
      {
        type: 'value',
        name: '成交额',
        nameTextStyle: { color: '#9aa5b4' },
        splitLine: { show: false },
        axisLabel: { color: '#8a94a6' }
      }
    ],
    series: [
      {
        name: '订单数',
        type: 'line',
        smooth: true,
        symbolSize: 7,
        data: counts,
        itemStyle: { color: '#2f6feb' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(47,111,235,0.28)' },
            { offset: 1, color: 'rgba(47,111,235,0.02)' }
          ])
        }
      },
      {
        name: '成交额',
        type: 'bar',
        yAxisIndex: 1,
        barWidth: 14,
        data: amounts,
        itemStyle: { color: 'rgba(19,168,168,0.65)', borderRadius: [6, 6, 0, 0] }
      }
    ]
  })
}

const renderPie = () => {
  if (!pieRef.value) return
  if (!pieChart) pieChart = echarts.init(pieRef.value)
  const nameMap = { 0: '待支付', 1: '已支付', 2: '已关闭', 3: '已完成' }
  const colorMap = { 0: '#e6a23c', 1: '#13a8a8', 2: '#a8b3c4', 3: '#2f6feb' }
  const data = statusDistribution.value.map((item) => ({
    name: nameMap[item.status] || `状态${item.status}`,
    value: Number(item.count || 0),
    itemStyle: { color: colorMap[item.status] || '#c0c9d8' }
  }))
  pieChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} 单 ({d}%)' },
    legend: { bottom: 0, icon: 'circle', textStyle: { color: '#7b8794' } },
    series: [
      {
        type: 'pie',
        radius: ['46%', '68%'],
        center: ['50%', '44%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: '#fff', borderWidth: 3 },
        label: { show: false },
        data
      }
    ]
  })
}

const handleResize = () => {
  trendChart?.resize()
  pieChart?.resize()
}

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
  pieChart?.dispose()
})
</script>

<style scoped>
.dash-page {
  padding-bottom: 8px;
}

/* ============ 欢迎横幅 ============ */
.dash-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 26px 30px;
  border-radius: var(--radius-lg);
  background: var(--grad-primary);
  color: #fff;
  overflow: hidden;
  box-shadow: 0 16px 34px rgba(47, 111, 235, 0.26);
  margin-bottom: 18px;
}

.dash-hero-glow {
  position: absolute;
  width: 300px;
  height: 300px;
  border-radius: 50%;
  right: 14%;
  top: -170px;
  background: rgba(255, 255, 255, 0.28);
  filter: blur(60px);
  pointer-events: none;
}

.dash-hero-glow--2 {
  width: 220px;
  height: 220px;
  left: -90px;
  top: auto;
  bottom: -150px;
  background: rgba(255, 255, 255, 0.16);
}

.dash-hero-main {
  position: relative;
  z-index: 2;
}

.dash-hero-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  padding: 4px 11px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.18);
  border: 1px solid rgba(255, 255, 255, 0.26);
  margin-bottom: 10px;
}

.dash-hero-main h2 {
  margin: 0 0 6px;
  font-size: 25px;
  font-weight: 800;
  letter-spacing: 0.4px;
}

.dash-hero-main p {
  margin: 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.82);
}

.dash-hero-side {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 12px;
}

.dash-sync {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.9);
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.2);
  padding: 5px 12px;
  border-radius: 999px;
}

.dash-live {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #4ade80;
  box-shadow: 0 0 0 3px rgba(74, 222, 128, 0.28);
}

.dash-hero-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.dash-hero-actions .el-button + .el-button {
  margin-left: 0;
}

.dash-btn-ghost,
.dash-refresh {
  background: rgba(255, 255, 255, 0.16);
  border-color: rgba(255, 255, 255, 0.32);
  color: #fff;
}

.dash-btn-ghost:hover,
.dash-refresh:hover {
  background: rgba(255, 255, 255, 0.3);
  border-color: rgba(255, 255, 255, 0.42);
  color: #fff;
}

.dash-btn-primary {
  background: #fff;
  border-color: #fff;
  color: var(--mall-primary);
  font-weight: 600;
}

.dash-btn-primary:hover {
  background: #f2f6ff;
  border-color: #f2f6ff;
  color: var(--mall-primary);
}

/* ============ 指标卡 ============ */
.dash-stat-card {
  display: flex;
  gap: 14px;
  padding: 20px;
  margin-bottom: 16px;
  background: var(--mall-card);
  border: 1px solid rgba(232, 236, 243, 0.9);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.dash-stat-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-lg);
}

.dash-stat-icon {
  width: 50px;
  height: 50px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  color: #fff;
  box-shadow: 0 8px 18px rgba(47, 111, 235, 0.22);
}

.dash-stat-body {
  min-width: 0;
}

.dash-stat-label {
  font-size: 13px;
  color: var(--mall-sub-text);
}

.dash-stat-value {
  font-size: 25px;
  font-weight: 800;
  color: var(--mall-text-strong);
  margin: 5px 0;
  line-height: 1.2;
}

.dash-stat-prefix {
  font-size: 16px;
  margin-right: 1px;
}

.dash-stat-suffix {
  font-size: 12px;
  font-weight: 400;
  color: var(--mall-muted);
  margin-left: 3px;
}

.dash-stat-extra {
  font-size: 12px;
  color: var(--mall-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ============ 快捷操作 ============ */
.dash-quick {
  margin-bottom: 16px;
}

.dash-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.dash-card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--mall-text);
}

.dash-card-sub {
  font-size: 12px;
  color: var(--mall-muted);
}

.dash-quick-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.dash-quick-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 14px;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius-sm);
  background: #fafbfe;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.dash-quick-item:hover {
  transform: translateY(-2px);
  border-color: #cfe0fb;
  box-shadow: var(--shadow);
}

.dash-quick-icon {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.dash-quick-info {
  flex: 1;
  min-width: 0;
}

.dash-quick-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--mall-text);
  margin-bottom: 3px;
}

.dash-quick-desc {
  font-size: 12px;
  color: var(--mall-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.dash-quick-arrow {
  color: #c3ccd9;
  flex-shrink: 0;
}

.dash-quick-item:hover .dash-quick-arrow {
  color: var(--mall-primary);
}

/* ============ 图表与订单 ============ */
.dash-chart-card,
.dash-table-card,
.dash-side-card {
  margin-bottom: 16px;
}

.dash-legend {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--mall-sub-text);
}

.dash-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}

.dash-dot--blue {
  background: #2f6feb;
}

.dash-dot--green {
  background: #13a8a8;
  margin-left: 8px;
}

.dash-chart {
  width: 100%;
  height: 280px;
}

.dash-chart--pie {
  height: 230px;
}

.dash-side-card {
  padding: 18px 20px;
}

.dash-side-card .dash-card-head {
  margin-bottom: 10px;
}

/* ============ 系统状态 ============ */
.dash-status-list {
  display: flex;
  flex-direction: column;
}

.dash-status-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 0;
  border-bottom: 1px dashed var(--mall-border);
}

.dash-status-item:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.dash-status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #52c41a;
  box-shadow: 0 0 0 3px rgba(82, 196, 26, 0.14);
  flex-shrink: 0;
}

.dash-status-info {
  flex: 1;
  min-width: 0;
}

.dash-status-name {
  font-size: 13px;
  color: var(--mall-text);
  font-weight: 500;
}

.dash-status-desc {
  font-size: 11px;
  color: var(--mall-muted);
  margin-top: 2px;
}

.dash-status-value {
  font-size: 12px;
  font-weight: 600;
  color: #389e0d;
}

/* ============ 待办 ============ */
.dash-todo-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.dash-todo-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  background: #fafbfe;
  border: 1px solid var(--mall-border);
  cursor: pointer;
  transition: background 0.18s ease, border-color 0.18s ease;
}

.dash-todo-item:hover {
  background: #f2f6ff;
  border-color: #cfe0fb;
}

.dash-todo-main {
  flex: 1;
  min-width: 0;
}

.dash-todo-label {
  font-size: 13px;
  color: var(--mall-text);
  font-weight: 500;
}

.dash-todo-desc {
  font-size: 11px;
  color: var(--mall-muted);
  margin-top: 2px;
}

.dash-todo-count {
  font-size: 16px;
  font-weight: 800;
  color: var(--mall-primary);
}

.dash-todo-arrow {
  color: #c3ccd9;
  flex-shrink: 0;
}

/* ============ 欢迎横幅装饰图 ============ */
.dash-hero-media {
  width: 300px;
  aspect-ratio: 16 / 9;
  border-radius: 14px;
  overflow: hidden;
  background: var(--grad-brand-deep);
  box-shadow: 0 12px 28px rgba(16, 25, 43, 0.28);
  border: 1px solid rgba(255, 255, 255, 0.25);
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 8px;
  color: #fff;
}

.dash-hero-img {
  width: 100%;
  height: 100%;
  display: block;
}

.dash-hero-media::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(0, 0, 0, 0) 45%, rgba(0, 0, 0, 0.35) 100%);
  pointer-events: none;
}

.dash-hero-fb-icon {
  opacity: 0.92;
}

.dash-hero-media-name {
  font-size: 13px;
  font-weight: 600;
  max-width: 80%;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ============ 响应式 ============ */
@media (max-width: 992px) {
  .dash-quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .dash-hero {
    flex-direction: column;
    align-items: flex-start;
  }

  .dash-hero-side {
    align-items: flex-start;
  }

  .dash-hero-media {
    display: none;
  }
}

@media (max-width: 640px) {
  .dash-quick-grid {
    grid-template-columns: 1fr;
  }
}
</style>
