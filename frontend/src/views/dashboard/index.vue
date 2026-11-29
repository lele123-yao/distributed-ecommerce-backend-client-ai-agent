<template>
  <div class="dashboard" v-loading="loading">
    <section class="dash-hero fade-up">
      <span class="hero-glow"></span>
      <div class="dash-hero-main">
        <div class="dash-hero-tag"><el-icon><DataLine /></el-icon> 数据看板</div>
        <h2>运营数据总览</h2>
        <p>实时掌握商品、会员、订单与营销活动核心指标</p>
      </div>
      <div class="dash-hero-side">
        <span class="sync-tip"><i class="dot-live"></i>数据实时同步</span>
        <el-button :icon="Refresh" circle class="refresh-btn" @click="loadData" />
      </div>
    </section>

    <el-row :gutter="16" class="stat-row fade-up fade-up-1">
      <el-col v-for="card in statCards" :key="card.key" :xs="12" :sm="12" :md="6">
        <div class="stat-card">
          <div class="stat-icon" :style="{ background: card.bg, color: card.color }">
            <el-icon :size="20"><component :is="card.icon" /></el-icon>
          </div>
          <div class="stat-body">
            <div class="stat-label">{{ card.label }}</div>
            <div class="stat-value">
              {{ card.prefix }}{{ card.value }}
              <span v-if="card.suffix" class="stat-suffix">{{ card.suffix }}</span>
            </div>
            <div class="stat-extra">{{ card.extra }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="chart-row fade-up fade-up-2">
      <el-col :xs="24" :md="16">
        <div class="mall-card chart-card">
          <div class="card-head">
            <span class="card-title">近 7 天订单趋势</span>
            <div class="legend">
              <span class="dot dot-blue"></span>订单数
              <span class="dot dot-green"></span>成交额
            </div>
          </div>
          <div ref="trendRef" class="chart"></div>
        </div>
      </el-col>
      <el-col :xs="24" :md="8">
        <div class="mall-card chart-card">
          <div class="card-head">
            <span class="card-title">订单状态分布</span>
          </div>
          <div ref="pieRef" class="chart"></div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="fade-up fade-up-3">
      <el-col :xs="24" :md="10">
        <div class="mall-card">
          <div class="card-head">
            <span class="card-title">热销商品 TOP5</span>
            <span class="card-sub">按已支付订单销量统计</span>
          </div>
          <div v-if="topProducts.length === 0" class="empty-tip">暂无成交数据</div>
          <div v-else class="top-list">
            <div v-for="(item, index) in topProducts" :key="item.productName" class="top-item">
              <div class="rank" :class="'rank-' + (index + 1)">{{ index + 1 }}</div>
              <div class="top-info">
                <div class="top-name">{{ item.productName }}</div>
                <div class="top-bar">
                  <div class="top-bar-inner" :style="{ width: barWidth(item.quantity) }"></div>
                </div>
              </div>
              <div class="top-value">
                <div>{{ item.quantity }} 件</div>
                <div class="top-amount">¥{{ formatMoney(item.amount) }}</div>
              </div>
            </div>
          </div>
        </div>
      </el-col>
      <el-col :xs="24" :md="14">
        <div class="mall-card">
          <div class="card-head">
            <span class="card-title">最新订单</span>
            <el-button link type="primary" @click="$router.push('/order')">查看全部</el-button>
          </div>
          <el-table :data="recentOrders" size="small" :show-header="true">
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
    </el-row>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { Refresh } from '@element-plus/icons-vue'
import { getDashboardAll } from '@/api'
import { formatMoney, ORDER_STATUS } from '@/utils/format'

const loading = ref(false)
const overview = ref({})
const trend = ref([])
const statusDistribution = ref([])
const topProducts = ref([])
const recentOrders = ref([])

const trendRef = ref()
const pieRef = ref()
let trendChart = null
let pieChart = null

const statCards = computed(() => [
  {
    key: 'product',
    label: '商品总数',
    value: overview.value.productCount ?? 0,
    suffix: '件',
    icon: 'Goods',
    color: '#2f6feb',
    bg: 'rgba(47,111,235,0.1)',
    extra: `在售活动 ${overview.value.seckillCount ?? 0} 场`
  },
  {
    key: 'member',
    label: '会员总数',
    value: overview.value.memberCount ?? 0,
    suffix: '人',
    icon: 'User',
    color: '#7a5cff',
    bg: 'rgba(122,92,255,0.1)',
    extra: `可领优惠券 ${overview.value.couponCount ?? 0} 张`
  },
  {
    key: 'order',
    label: '订单总数',
    value: overview.value.orderCount ?? 0,
    suffix: '单',
    icon: 'List',
    color: '#13a8a8',
    bg: 'rgba(19,168,168,0.1)',
    extra: `今日新增 ${overview.value.todayOrderCount ?? 0} 单`
  },
  {
    key: 'amount',
    label: '累计成交金额',
    value: formatMoney(overview.value.paidAmount),
    prefix: '¥',
    icon: 'Money',
    color: '#f5811f',
    bg: 'rgba(245,129,31,0.1)',
    extra: `今日成交 ¥${formatMoney(overview.value.todayAmount)}`
  }
])

const maxQuantity = computed(() =>
  Math.max(...topProducts.value.map((t) => t.quantity), 1)
)

const barWidth = (qty) => `${Math.round((qty / maxQuantity.value) * 100)}%`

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
.dash-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 24px 30px;
  border-radius: var(--radius-lg);
  background: var(--grad-primary);
  color: #fff;
  overflow: hidden;
  box-shadow: 0 16px 34px rgba(47, 111, 235, 0.26);
  margin-bottom: 18px;
}

.hero-glow {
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
  font-size: 24px;
  font-weight: 800;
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
  align-items: center;
  gap: 14px;
}

.sync-tip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.9);
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.2);
  padding: 6px 12px;
  border-radius: 999px;
}

.dot-live {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #4ade80;
  box-shadow: 0 0 0 3px rgba(74, 222, 128, 0.28);
}

.refresh-btn {
  background: rgba(255, 255, 255, 0.18);
  border-color: rgba(255, 255, 255, 0.32);
  color: #fff;
}

.refresh-btn:hover {
  background: rgba(255, 255, 255, 0.3);
  color: #fff;
}

.stat-row {
  margin-bottom: 4px;
}

.stat-card {
  background: #fff;
  border-radius: var(--radius);
  padding: 20px;
  display: flex;
  gap: 14px;
  border: 1px solid #eef1f6;
  box-shadow: var(--shadow-sm);
  margin-bottom: 16px;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.stat-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 14px 30px rgba(30, 50, 90, 0.1);
}

.stat-icon {
  width: 50px;
  height: 50px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background-image: linear-gradient(135deg, rgba(255, 255, 255, 0.75), rgba(255, 255, 255, 0)) !important;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.6);
}

.stat-label {
  font-size: 13px;
  color: #8a94a6;
}

.stat-value {
  font-size: 25px;
  font-weight: 800;
  color: #1f2d3d;
  margin: 5px 0;
  line-height: 1.2;
}

.stat-suffix {
  font-size: 12px;
  font-weight: 400;
  color: #9aa5b4;
  margin-left: 3px;
}

.stat-extra {
  font-size: 12px;
  color: #9aa5b4;
}

.chart-row {
  margin-bottom: 2px;
}

.chart-card {
  margin-bottom: 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #24314a;
}

.card-sub {
  font-size: 12px;
  color: #9aa5b4;
}

.legend {
  font-size: 12px;
  color: #8a94a6;
  display: flex;
  align-items: center;
  gap: 6px;
}

.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}

.dot-blue {
  background: #2f6feb;
}

.dot-green {
  background: #13a8a8;
  margin-left: 8px;
}

.chart {
  width: 100%;
  height: 290px;
}

.top-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 6px 2px 10px;
}

.top-item {
  display: flex;
  align-items: center;
  gap: 12px;
}

.rank {
  width: 24px;
  height: 24px;
  border-radius: 7px;
  background: #eef2f9;
  color: #7b8794;
  font-size: 12px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.rank-1 {
  background: #ffe9d6;
  color: #f5811f;
}

.rank-2 {
  background: #e3ecff;
  color: #2f6feb;
}

.rank-3 {
  background: #e2f6f4;
  color: #13a8a8;
}

.top-info {
  flex: 1;
  min-width: 0;
}

.top-name {
  font-size: 13px;
  color: #33415c;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-bottom: 6px;
}

.top-bar {
  height: 6px;
  border-radius: 6px;
  background: #f0f3f9;
  overflow: hidden;
}

.top-bar-inner {
  height: 100%;
  border-radius: 6px;
  background: linear-gradient(90deg, #4b84f5, #7a5cff);
}

.top-value {
  text-align: right;
  font-size: 12px;
  color: #7b8794;
}

.top-amount {
  color: #f5811f;
  font-weight: 600;
  margin-top: 3px;
}

.empty-tip {
  color: #9aa5b4;
  font-size: 13px;
  padding: 40px 0;
  text-align: center;
}
</style>
