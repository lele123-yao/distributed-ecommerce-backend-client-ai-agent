<template>
  <div class="seckill-page">
    <!-- 促销横幅 + 大倒计时 -->
    <section class="seckill-hero fade-up">
      <span class="hero-glow g1"></span>
      <span class="hero-glow g2"></span>
      <div class="hero-main">
        <div class="hero-tag"><el-icon><AlarmClock /></el-icon> 限时秒杀 · 整点开抢</div>
        <h1>限时疯抢，好物抢完即止</h1>
        <p>整点开抢，Redisson 分布式锁防超卖，每人限购</p>
        <div class="hero-badges">
          <span class="hero-badge"><el-icon><Timer /></el-icon> 整点上新</span>
          <span class="hero-badge"><el-icon><Lock /></el-icon> 限购防刷</span>
          <span class="hero-badge"><el-icon><Van /></el-icon> 极速发货</span>
        </div>
      </div>
      <div class="hero-clock">
        <div class="clock-label">{{ heroLabel }}</div>
        <div class="clock-digits">{{ heroCountdown }}</div>
        <div class="clock-sub">当前场次 {{ ongoingList.length }} 件好物 · 手慢无</div>
      </div>
    </section>

    <!-- 场次时间轴 -->
    <section class="sk-timeline fade-up fade-up-1">
      <div
        v-for="(session, index) in sessions"
        :key="session.key"
        class="sk-session"
        :class="[session.key, { active: sessionFilter === session.key }]"
        @click="handleSessionClick(session.key)"
      >
        <div class="sk-session-dot">
          <el-icon><component :is="session.icon" /></el-icon>
        </div>
        <div class="sk-session-info">
          <div class="sk-session-label">{{ session.label }}</div>
          <div class="sk-session-desc">{{ session.desc }}</div>
        </div>
        <div class="sk-session-count">{{ session.count }}</div>
        <span v-if="index < sessions.length - 1" class="sk-session-line"></span>
      </div>
      <div class="sk-timeline-tip">点击场次查看对应商品</div>
    </section>

    <!-- 当前场次商品 -->
    <section class="sk-main fade-up fade-up-2">
      <div class="section-head">
        <h3 class="section-title">
          {{ sessionFilter === 'upcoming' ? '即将开始' : '正在疯抢' }}
          <span class="section-sub">
            {{ sessionFilter === 'upcoming' ? '先到先得，记得按时来抢' : '库存有限，抢完即止' }}
          </span>
        </h3>
        <span class="sk-refresh" @click="load">
          <el-icon><Refresh /></el-icon> 刷新
        </span>
      </div>

      <div v-loading="loading" class="seckill-grid">
        <div
          v-for="item in displayList"
          :key="item.id"
          class="seckill-card"
          :class="{ 'is-upcoming': sessionOf(item) === 'upcoming' }"
        >
          <div class="card-img">
            <img v-if="item.productImage" :src="toLandscape(item.productImage)" :alt="item.productName" />
            <div v-else class="img-placeholder">{{ (item.productName || '秒杀').slice(0, 2) }}</div>
            <div class="ribbon">秒杀价</div>
            <div class="status-chip" :class="statusOf(item).type">{{ statusOf(item).label }}</div>
            <div v-if="saveAmount(item) > 0" class="save-chip">立省 ¥{{ formatMoney(saveAmount(item)) }}</div>
          </div>
          <div class="card-body">
            <div class="title">{{ item.title || item.productName }}</div>
            <div class="goods-name">{{ item.productName }}</div>
            <div class="price-row">
              <span class="seckill-price"><i>¥</i>{{ formatMoney(item.seckillPrice) }}</span>
              <span class="origin-price">¥{{ formatMoney(item.originalPrice) }}</span>
              <span class="limit-chip">限购 {{ item.limitPerUser || 1 }}</span>
            </div>
            <div class="stock-row">
              <el-progress
                :percentage="soldPercent(item)"
                :show-text="false"
                :stroke-width="8"
                color="#ff4d4f"
              />
              <div class="stock-meta">
                <span class="stock-text">已抢 {{ item.sold || 0 }} / {{ (item.stock || 0) + (item.sold || 0) }}</span>
                <span class="stock-percent">{{ soldPercent(item) }}%</span>
              </div>
            </div>
            <div class="countdown">
              <span class="cd-icon"><el-icon><Timer /></el-icon></span>
              <span class="cd-label">{{ sessionOf(item) === 'upcoming' ? '距开始' : '距结束' }}</span>
              <span class="cd-value">{{ countdown(sessionOf(item) === 'upcoming' ? item.startTime : item.endTime) }}</span>
            </div>
            <el-button
              type="danger"
              round
              class="buy-btn"
              :disabled="!canBuy(item)"
              @click="openBuy(item)"
            >
              {{ buyText(item) }}
            </el-button>
            <el-button
              v-if="sessionOf(item) === 'upcoming'"
              round
              plain
              class="remind-btn"
              @click="handleRemind"
            >
              开抢提醒
            </el-button>
          </div>
        </div>
        <el-empty
          v-if="!loading && displayList.length === 0"
          :description="emptyText"
        />
      </div>
    </section>

    <!-- 已结束场次 -->
    <section v-if="endedList.length" ref="endedSection" class="sk-ended fade-up fade-up-3">
      <div class="section-head">
        <h3 class="section-title">已结束场次 <span class="section-sub">本场已结束，期待下次开抢</span></h3>
        <span class="section-more" @click="router.push('/mall/home')">
          去逛逛 <el-icon><ArrowRight /></el-icon>
        </span>
      </div>
      <div class="sk-ended-grid">
        <div v-for="item in endedList" :key="item.id" class="sk-ended-card">
          <div class="sk-ended-img">
            <img v-if="item.productImage" :src="toLandscape(item.productImage)" :alt="item.productName" />
            <div v-else class="img-placeholder">{{ (item.productName || '秒杀').slice(0, 2) }}</div>
            <span class="sk-ended-tag">已结束</span>
          </div>
          <div class="sk-ended-body">
            <div class="sk-ended-name">{{ item.productName }}</div>
            <div class="sk-ended-price">
              <span>¥{{ formatMoney(item.seckillPrice) }}</span>
              <del>¥{{ formatMoney(item.originalPrice) }}</del>
            </div>
            <div class="sk-ended-sold">已抢 {{ item.sold || 0 }} 件</div>
            <el-button round size="small" disabled class="sk-ended-btn">本场已结束</el-button>
          </div>
        </div>
      </div>
    </section>

    <el-dialog v-model="buyVisible" title="确认抢购" width="440px">
      <div v-if="current" class="buy-dialog">
        <div class="buy-goods">
          <span>{{ current.productName }}</span>
          <span class="buy-price">¥{{ formatMoney(current.seckillPrice) }}</span>
        </div>
        <el-form label-width="84px">
          <el-form-item label="抢购数量">
            <el-input-number
              v-model="buyForm.quantity"
              :min="1"
              :max="Math.max(Math.min(current.limitPerUser || 1, current.stock), 1)"
            />
            <span class="limit-tip">每人限购 {{ current.limitPerUser || 1 }} 件</span>
          </el-form-item>
          <el-form-item label="收货地址">
            <el-select v-model="buyForm.addressId" placeholder="请选择收货地址" style="width: 100%">
              <el-option
                v-for="addr in addresses"
                :key="addr.id"
                :label="`${addr.receiver} ${addr.phone} ${addr.fullAddress ? addr.fullAddress : ''}`"
                :value="addr.id"
              />
            </el-select>
            <div v-if="!addresses.length" class="no-address">
              还没有收货地址，
              <el-button link type="danger" @click="router.push('/mall/address')">去添加</el-button>
            </div>
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="buyVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="handleBuy">确认抢购</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { buyMallSeckill, getAddressList, getMallSeckill } from '@/api'
import { formatMoney } from '@/utils/format'
import { toLandscape } from '@/utils/image'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const activities = ref([])
const addresses = ref([])
const loading = ref(false)
const buyVisible = ref(false)
const submitting = ref(false)
const current = ref(null)
const now = ref(Date.now())
const sessionFilter = ref('ongoing')
const endedSection = ref(null)
const buyForm = reactive({ quantity: 1, addressId: null })

let timer = null

const soldPercent = (item) => {
  const total = (item.stock || 0) + (item.sold || 0)
  if (!total) return 0
  return Math.min(Math.round(((item.sold || 0) / total) * 100), 100)
}

const formatDuration = (diff) => {
  if (diff <= 0) return '00:00:00'
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

const countdown = (endTime) => {
  if (!endTime) return '-'
  const diff = new Date(endTime).getTime() - now.value
  if (diff <= 0) return '已结束'
  return formatDuration(diff)
}

// 根据开始/结束时间判断所属场次
const sessionOf = (item) => {
  const ts = now.value
  const start = item.startTime ? new Date(item.startTime).getTime() : 0
  const end = item.endTime ? new Date(item.endTime).getTime() : Infinity
  if (ts < start) return 'upcoming'
  if (ts >= end) return 'ended'
  return 'ongoing'
}

const ongoingList = computed(() => activities.value.filter((item) => sessionOf(item) === 'ongoing'))
const upcomingList = computed(() => activities.value.filter((item) => sessionOf(item) === 'upcoming'))
const endedList = computed(() => activities.value.filter((item) => sessionOf(item) === 'ended'))

const displayList = computed(() =>
  sessionFilter.value === 'upcoming' ? upcomingList.value : ongoingList.value
)

const emptyText = computed(() =>
  sessionFilter.value === 'upcoming'
    ? '即将开始的场次正在筹备中，稍后再来看看吧'
    : '当前没有正在进行的秒杀，去看看即将开始的场次吧'
)

const sessions = computed(() => [
  { key: 'ongoing', label: '已开抢', desc: '正在疯抢中', icon: 'Flash', count: ongoingList.value.length },
  { key: 'upcoming', label: '即将开始', desc: '定好闹钟别错过', icon: 'Clock', count: upcomingList.value.length },
  { key: 'ended', label: '已结束', desc: '期待下次开抢', icon: 'CircleCheck', count: endedList.value.length }
])

// 大倒计时目标：当前筛选场次中最近的开始/结束时间
const heroTarget = computed(() => {
  const list = sessionFilter.value === 'upcoming' ? upcomingList.value : ongoingList.value
  const times = list
    .map((item) => (sessionFilter.value === 'upcoming' ? item.startTime : item.endTime))
    .filter(Boolean)
    .map((time) => new Date(time).getTime())
  if (!times.length) return null
  return Math.min(...times)
})

const heroLabel = computed(() =>
  sessionFilter.value === 'upcoming' ? '距本场开始' : '本场距结束'
)

const heroCountdown = computed(() => {
  if (!heroTarget.value) return '00:00:00'
  return formatDuration(heroTarget.value - now.value)
})

const saveAmount = (item) => {
  const amount = Number(item.originalPrice || 0) - Number(item.seckillPrice || 0)
  return amount > 0 ? amount : 0
}

const statusOf = (item) => {
  const session = sessionOf(item)
  if (session === 'upcoming') return { label: '即将开始', type: 'upcoming' }
  if (session === 'ended') return { label: '已结束', type: 'ended' }
  if (item.stock <= 0) return { label: '已售罄', type: 'sold' }
  return { label: '抢购中', type: 'ongoing' }
}

const canBuy = (item) => sessionOf(item) === 'ongoing' && item.stock > 0

const buyText = (item) => {
  const session = sessionOf(item)
  if (session === 'upcoming') return '即将开始'
  if (session === 'ended') return '本场已结束'
  return item.stock > 0 ? '立即抢购' : '已售罄'
}

const handleSessionClick = (key) => {
  if (key === 'ended') {
    endedSection.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    return
  }
  sessionFilter.value = key
}

const handleRemind = () => {
  ElMessage.info('演示功能')
}

const load = async () => {
  loading.value = true
  try {
    const res = await getMallSeckill()
    activities.value = res.data || []
    // 没有进行中的场次时，自动切到即将开始场次
    if (sessionFilter.value === 'ongoing' && !ongoingList.value.length && upcomingList.value.length) {
      sessionFilter.value = 'upcoming'
    }
  } finally {
    loading.value = false
  }
}

const loadAddresses = async () => {
  if (!userStore.isMember) return
  try {
    const res = await getAddressList()
    addresses.value = res.data || []
  } catch (e) {
    addresses.value = []
  }
}

const openBuy = async (item) => {
  if (!userStore.isMember) {
    ElMessage.warning('请先登录会员账号')
    router.push(`/login?mode=member&redirect=${encodeURIComponent('/mall/seckill')}`)
    return
  }
  current.value = item
  buyForm.quantity = 1
  await loadAddresses()
  const defaultAddr = addresses.value.find((a) => a.isDefault === 1) || addresses.value[0]
  buyForm.addressId = defaultAddr ? defaultAddr.id : null
  buyVisible.value = true
}

const handleBuy = async () => {
  if (!buyForm.addressId) {
    ElMessage.warning('请选择收货地址')
    return
  }
  submitting.value = true
  try {
    await buyMallSeckill(current.value.id, { ...buyForm })
    ElMessage.success('抢购成功，请尽快支付')
    buyVisible.value = false
    load()
    router.push('/mall/orders')
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  load()
  timer = setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
/* ============ 促销横幅 ============ */
.seckill-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 30px 36px;
  border-radius: var(--radius-lg);
  background: var(--grad-brand-deep);
  color: #fff;
  overflow: hidden;
  box-shadow: 0 16px 36px rgba(122, 30, 51, 0.3);
  margin-bottom: 18px;
}

.hero-glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(60px);
  opacity: 0.5;
  pointer-events: none;
}

.hero-glow.g1 {
  width: 300px;
  height: 300px;
  right: 12%;
  top: -140px;
  background: rgba(255, 180, 120, 0.5);
}

.hero-glow.g2 {
  width: 240px;
  height: 240px;
  right: 36%;
  bottom: -160px;
  background: rgba(255, 90, 60, 0.5);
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
  margin-bottom: 14px;
  backdrop-filter: blur(6px);
}

.hero-main h1 {
  margin: 0 0 10px;
  font-size: 30px;
  font-weight: 800;
  letter-spacing: 0.5px;
}

.hero-main p {
  margin: 0 0 16px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.8);
}

.hero-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.hero-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  padding: 5px 10px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.16);
  color: rgba(255, 255, 255, 0.92);
}

.hero-clock {
  position: relative;
  z-index: 2;
  flex-shrink: 0;
  text-align: center;
  padding: 18px 28px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.22);
  backdrop-filter: blur(10px);
}

.clock-label {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.76);
  margin-bottom: 6px;
}

.clock-digits {
  font-size: 36px;
  font-weight: 800;
  line-height: 1;
  font-family: Consolas, monospace;
  letter-spacing: 2px;
  background: linear-gradient(135deg, #fff, #ffd9c9);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.clock-sub {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.7);
  margin-top: 8px;
}

/* ============ 场次时间轴 ============ */
.sk-timeline {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
  margin-bottom: 20px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
}

.sk-session {
  position: relative;
  flex: 1;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 12px;
  cursor: pointer;
  transition: background 0.18s ease;
}

.sk-session:hover {
  background: #fafbfd;
}

.sk-session.active {
  background: #fff1f0;
}

.sk-session-dot {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #9aa5b4;
  background: #f2f4f8;
}

.sk-session.ongoing .sk-session-dot {
  color: #fff;
  background: var(--grad-brand);
  box-shadow: 0 4px 12px rgba(255, 77, 79, 0.28);
}

.sk-session.upcoming .sk-session-dot {
  color: #d48806;
  background: #fffbe6;
}

.sk-session.ended .sk-session-dot {
  color: #98a2b3;
  background: #f2f4f8;
}

.sk-session-info {
  min-width: 0;
}

.sk-session-label {
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.sk-session.active .sk-session-label {
  color: var(--mall-brand);
}

.sk-session-desc {
  font-size: 11px;
  color: var(--mall-muted);
  margin-top: 2px;
}

.sk-session-count {
  margin-left: auto;
  font-size: 18px;
  font-weight: 800;
  color: var(--mall-muted);
}

.sk-session.active .sk-session-count {
  color: var(--mall-brand);
}

.sk-session-line {
  position: absolute;
  right: -10px;
  top: 50%;
  width: 8px;
  height: 1px;
  background: var(--mall-border);
}

.sk-timeline-tip {
  flex-shrink: 0;
  font-size: 11px;
  color: var(--mall-muted);
}

/* ============ 秒杀网格 ============ */
.sk-main {
  margin-bottom: 24px;
}

.sk-refresh {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: var(--mall-sub-text);
  cursor: pointer;
}

.sk-refresh:hover {
  color: var(--mall-brand);
}

.seckill-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(310px, 1fr));
  gap: 18px;
  min-height: 200px;
}

.seckill-card {
  background: #fff;
  border-radius: var(--radius);
  overflow: hidden;
  box-shadow: var(--shadow-sm);
  border: 1px solid #ffe4dc;
  transition: transform 0.24s ease, box-shadow 0.24s ease;
  display: flex;
  flex-direction: column;
}

.seckill-card:hover {
  transform: translateY(-5px);
  box-shadow: 0 18px 36px rgba(255, 77, 79, 0.16);
}

.seckill-card.is-upcoming {
  border-color: var(--mall-border);
}

.card-img {
  position: relative;
  aspect-ratio: 16 / 9;
  min-height: 180px;
  background: linear-gradient(135deg, #fff5f2, #ffe9e3);
  overflow: hidden;
}

.card-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.4s ease;
}

.seckill-card:hover .card-img img {
  transform: scale(1.05);
}

.img-placeholder {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #f0b9ae;
  font-size: 26px;
  font-weight: 800;
}

.ribbon {
  position: absolute;
  left: 0;
  top: 12px;
  background: var(--grad-brand);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  padding: 4px 14px;
  border-radius: 0 999px 999px 0;
  box-shadow: 0 6px 14px rgba(255, 77, 79, 0.3);
}

.status-chip {
  position: absolute;
  right: 10px;
  top: 12px;
  padding: 3px 9px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  color: #fff;
  background: rgba(43, 16, 28, 0.62);
  backdrop-filter: blur(4px);
}

.status-chip.ongoing {
  background: rgba(255, 77, 79, 0.92);
}

.status-chip.upcoming {
  background: rgba(212, 136, 6, 0.92);
}

.status-chip.ended,
.status-chip.sold {
  background: rgba(107, 114, 128, 0.85);
}

.save-chip {
  position: absolute;
  left: 12px;
  bottom: 10px;
  font-size: 11px;
  font-weight: 600;
  color: #d9363e;
  background: rgba(255, 255, 255, 0.92);
  border-radius: 999px;
  padding: 3px 10px;
}

.card-body {
  padding: 15px 16px 18px;
  display: flex;
  flex-direction: column;
  flex: 1;
}

.title {
  font-size: 16px;
  font-weight: 700;
  color: var(--mall-text-strong);
  margin-bottom: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.goods-name {
  font-size: 12px;
  color: var(--mall-muted);
  margin-bottom: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.price-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.seckill-price {
  font-size: 25px;
  font-weight: 800;
  color: var(--mall-brand);
  letter-spacing: -0.5px;
}

.seckill-price i {
  font-style: normal;
  font-size: 14px;
  font-weight: 700;
  margin-right: 1px;
}

.origin-price {
  font-size: 13px;
  color: #b0b8c4;
  text-decoration: line-through;
}

.limit-chip {
  margin-left: auto;
  font-size: 11px;
  font-weight: 600;
  color: #d9363e;
  background: #fff1f0;
  border: 1px solid #ffd8d3;
  padding: 2px 8px;
  border-radius: 999px;
}

.stock-row {
  margin: 11px 0 10px;
}

.stock-row :deep(.el-progress-bar__outer) {
  background: #ffe9e3;
}

.stock-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 6px;
  font-size: 11px;
  color: var(--mall-muted);
}

.stock-percent {
  color: var(--mall-brand);
  font-weight: 600;
}

.countdown {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  align-self: flex-start;
  padding: 6px 12px;
  border-radius: 999px;
  background: linear-gradient(135deg, #2a0f22, #7a1e33);
  color: #fff;
  margin-bottom: 14px;
}

.cd-icon {
  display: inline-flex;
  color: #ffb08f;
}

.cd-label {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.72);
}

.cd-value {
  font-size: 14px;
  font-weight: 700;
  font-family: Consolas, monospace;
  letter-spacing: 0.5px;
}

.buy-btn {
  width: 100%;
  margin-top: auto;
}

.remind-btn {
  width: 100%;
  margin: 8px 0 0;
}

/* ============ 已结束 ============ */
.sk-ended {
  padding-top: 6px;
}

.sk-ended-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 16px;
}

.sk-ended-card {
  display: flex;
  gap: 12px;
  padding: 12px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  opacity: 0.78;
}

.sk-ended-img {
  position: relative;
  width: 78px;
  height: 78px;
  flex-shrink: 0;
  border-radius: 10px;
  overflow: hidden;
  background: #f5f6f9;
}

.sk-ended-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  filter: grayscale(0.4);
}

.sk-ended-img .img-placeholder {
  font-size: 16px;
  color: #c4ccd8;
}

.sk-ended-tag {
  position: absolute;
  left: 0;
  top: 0;
  padding: 2px 6px;
  font-size: 10px;
  color: #fff;
  background: rgba(107, 114, 128, 0.85);
  border-radius: 0 0 8px 0;
}

.sk-ended-body {
  flex: 1;
  min-width: 0;
}

.sk-ended-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--mall-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-bottom: 6px;
}

.sk-ended-price {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-bottom: 4px;
}

.sk-ended-price span {
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-sub-text);
}

.sk-ended-price del {
  font-size: 11px;
  color: var(--mall-muted);
}

.sk-ended-sold {
  font-size: 11px;
  color: var(--mall-muted);
  margin-bottom: 8px;
}

.sk-ended-btn {
  width: 100%;
}

/* ============ 抢购弹窗 ============ */
.buy-dialog .buy-goods {
  display: flex;
  justify-content: space-between;
  background: #fff7f5;
  border-radius: 10px;
  padding: 12px 14px;
  margin-bottom: 16px;
  font-size: 14px;
  color: var(--mall-text-strong);
}

.buy-price {
  color: var(--mall-brand);
  font-weight: 700;
}

.limit-tip {
  font-size: 12px;
  color: var(--mall-muted);
  margin-left: 10px;
}

.no-address {
  font-size: 12px;
  color: var(--mall-sub-text);
  margin-top: 6px;
}

@media (max-width: 900px) {
  .seckill-hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 24px;
  }
  .hero-clock {
    align-self: stretch;
  }
  .hero-main h1 {
    font-size: 24px;
  }
  .clock-digits {
    font-size: 30px;
  }
  .sk-timeline {
    flex-direction: column;
    align-items: stretch;
  }
  .sk-session-line {
    display: none;
  }
  .sk-timeline-tip {
    text-align: center;
    padding-top: 4px;
  }
}
</style>
