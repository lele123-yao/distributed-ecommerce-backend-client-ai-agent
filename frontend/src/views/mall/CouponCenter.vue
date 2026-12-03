<template>
  <div class="coupon-page">
    <!-- 领券战绩横幅 -->
    <section class="coupon-hero fade-up">
      <span class="hero-glow"></span>
      <div class="hero-main">
        <div class="hero-tag"><el-icon><Ticket /></el-icon> 领券中心</div>
        <h1>领券立减，好价再省一笔</h1>
        <p>全场通用券人人可领，会员专享券仅指定会员可见</p>
        <div class="hero-stats">
          <div class="hero-stat">
            <b>{{ coupons.length }}</b>
            <span>张可领取</span>
          </div>
          <div class="hero-divider"></div>
          <div class="hero-stat">
            <b>{{ totalReceived }}</b>
            <span>张已被领取</span>
          </div>
          <div class="hero-divider"></div>
          <div class="hero-stat">
            <b>¥{{ formatMoney(maxSave) }}</b>
            <span>最高可省</span>
          </div>
        </div>
      </div>
      <div class="hero-side">
        <div class="hero-side-card">
          <div class="hero-side-title">
            <el-icon><Present /></el-icon> 我的券包
          </div>
          <div class="hero-side-num">{{ myCoupons.length }} <small>张</small></div>
          <div class="hero-side-desc">未使用 {{ unusedCount }} 张 · 过期前记得用</div>
          <el-button round size="small" class="hero-side-btn" @click="switchTab('mine')">
            查看我的券
          </el-button>
        </div>
      </div>
    </section>

    <!-- 筛选 -->
    <div class="coupon-toolbar fade-up fade-up-1">
      <el-radio-group v-model="tab" class="seg-tabs" @change="loadAll">
        <el-radio-button label="available">可领取</el-radio-button>
        <el-radio-button label="mine">我的券</el-radio-button>
      </el-radio-group>

      <div v-if="tab === 'available'" class="type-filter">
        <span :class="{ active: typeFilter === 'all' }" @click="typeFilter = 'all'">
          全部 <b>{{ coupons.length }}</b>
        </span>
        <span :class="{ active: typeFilter === 'reduce' }" @click="typeFilter = 'reduce'">
          满减 <b>{{ reduceCount }}</b>
        </span>
        <span :class="{ active: typeFilter === 'discount' }" @click="typeFilter = 'discount'">
          折扣 <b>{{ discountCount }}</b>
        </span>
      </div>

      <div v-if="tab === 'mine'" class="status-filter">
        <span :class="{ active: statusFilter === 'all' }" @click="statusFilter = 'all'">全部</span>
        <span :class="{ active: statusFilter === 'unused' }" @click="statusFilter = 'unused'">未使用</span>
        <span :class="{ active: statusFilter === 'used' }" @click="statusFilter = 'used'">已使用</span>
        <span :class="{ active: statusFilter === 'expired' }" @click="statusFilter = 'expired'">已过期</span>
      </div>

      <span class="toolbar-tip">
        <el-icon><InfoFilled /></el-icon>
        {{ tab === 'available' ? '优惠券数量有限，先到先得' : '按状态筛选你已领取的优惠券' }}
      </span>
    </div>

    <el-alert
      v-if="!userStore.isMember"
      type="warning"
      :closable="false"
      show-icon
      title="登录会员账号后即可领取优惠券"
      class="login-tip"
    >
      <el-button type="danger" size="small" round @click="goLogin">立即登录</el-button>
    </el-alert>

    <div v-loading="loading">
      <template v-if="tab === 'available'">
        <div v-if="filteredCoupons.length" class="coupon-grid">
          <div
            v-for="coupon in filteredCoupons"
            :key="coupon.id"
            class="coupon-card fade-up"
            :class="{ soldout: remaining(coupon) <= 0, member: coupon.targetType === 1 }"
          >
            <div class="coupon-left">
              <div class="coupon-type">{{ coupon.type === 2 ? '折扣券' : '满减券' }}</div>
              <div class="amount">
                <template v-if="coupon.type === 2">
                  {{ discountText(coupon) }}<span class="unit">折</span>
                </template>
                <template v-else>
                  <span class="unit">¥</span>{{ formatMoney(coupon.amount) }}
                </template>
              </div>
              <div class="threshold">满 {{ formatMoney(coupon.threshold) }} 元可用</div>
            </div>
            <span class="notch notch-top"></span>
            <span class="notch notch-bottom"></span>
            <div class="coupon-right">
              <div class="coupon-name">{{ coupon.name }}</div>
              <div class="coupon-time">
                {{ formatDate(coupon.startTime) }} ~ {{ formatDate(coupon.endTime) }}
              </div>
              <div class="coupon-tag-row">
                <el-tag :type="coupon.targetType === 1 ? 'danger' : 'success'" size="small" effect="plain">
                  {{ coupon.targetType === 1 ? '会员专享' : '全员可领' }}
                </el-tag>
                <span class="remain">剩余 {{ remaining(coupon) }} 张</span>
              </div>
              <div v-if="coupon.total" class="receive-progress">
                <div class="receive-progress-bar">
                  <span :style="{ width: receivePercent(coupon) + '%' }"></span>
                </div>
                <span class="receive-progress-text">已领 {{ receivePercent(coupon) }}%</span>
              </div>
              <el-button
                type="danger"
                round
                size="small"
                class="receive-btn"
                :disabled="!userStore.isMember || remaining(coupon) <= 0"
                @click="handleReceive(coupon)"
              >
                {{ remaining(coupon) > 0 ? '立即领取' : '已抢完' }}
              </el-button>
            </div>
          </div>
        </div>
        <div v-else class="empty-wrap mall-card">
          <el-empty
            :description="coupons.length ? '该类型暂无可用优惠券，换个类型看看吧' : '暂时没有可领取的优惠券，下次整点再来看看吧'"
            :image-size="120"
          >
            <el-button v-if="coupons.length" type="primary" round @click="typeFilter = 'all'">查看全部券</el-button>
            <el-button v-else type="primary" round @click="router.push('/mall/home')">去逛逛</el-button>
          </el-empty>
        </div>
      </template>

      <template v-else>
        <div v-if="filteredMyCoupons.length" class="coupon-grid">
          <div
            v-for="item in filteredMyCoupons"
            :key="item.id"
            class="coupon-card fade-up"
            :class="{ disabled: item.status !== 0, used: item.status === 1, expired: item.status === 2 }"
          >
            <div class="coupon-left">
              <div class="coupon-type">{{ item.status === 0 ? '可使用' : '已失效' }}</div>
              <div class="amount">
                <span class="unit">¥</span>{{ formatMoney(item.amount) }}
              </div>
              <div class="threshold">满 {{ formatMoney(item.threshold) }} 元可用</div>
            </div>
            <span class="notch notch-top"></span>
            <span class="notch notch-bottom"></span>
            <div class="coupon-right">
              <div class="coupon-name">{{ item.couponName }}</div>
              <div class="coupon-time">领取时间：{{ formatDateTime(item.receiveTime) }}</div>
              <div class="coupon-tag-row">
                <el-tag :type="couponStatus(item.status).type" size="small">
                  {{ couponStatus(item.status).label }}
                </el-tag>
                <el-button v-if="item.status === 0" link type="danger" @click="router.push('/mall/home')">
                  去使用
                </el-button>
              </div>
              <div v-if="item.status === 0" class="coupon-hint">下单时满足门槛自动可用</div>
            </div>
          </div>
        </div>
        <div v-else class="empty-wrap mall-card">
          <el-empty description="这里还没有符合筛选的优惠券" :image-size="120">
            <el-button type="primary" round @click="switchTab('available')">去领券</el-button>
          </el-empty>
        </div>
      </template>
    </div>

    <!-- 使用说明 -->
    <section class="coupon-guide fade-up fade-up-2">
      <div class="section-head">
        <h3 class="section-title">使用说明 <span class="section-sub">三步用券，下单更省</span></h3>
      </div>
      <div class="guide-grid">
        <div class="guide-step">
          <span class="guide-index">01</span>
          <div>
            <div class="guide-title">领取优惠券</div>
            <div class="guide-desc">登录会员后点击「立即领取」，优惠券自动存入券包。</div>
          </div>
        </div>
        <div class="guide-step">
          <span class="guide-index">02</span>
          <div>
            <div class="guide-title">下单自动匹配</div>
            <div class="guide-desc">结算页会根据订单金额自动匹配可用优惠券，也可手动切换。</div>
          </div>
        </div>
        <div class="guide-step">
          <span class="guide-index">03</span>
          <div>
            <div class="guide-title">注意有效期</div>
            <div class="guide-desc">优惠券需在有效期内使用，过期后不可恢复，请及时下单。</div>
          </div>
        </div>
      </div>
      <ul class="guide-rules">
        <li>每张优惠券每人限领 1 张，数量有限，领完即止。</li>
        <li>会员专享券仅对指定会员等级可见，领取前请确认账号状态。</li>
        <li>优惠券不可叠加使用，具体以结算页展示为准。</li>
      </ul>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getMallCoupons, getMyCoupons, receiveMallCoupon } from '@/api'
import { formatDate, formatDateTime, formatMoney } from '@/utils/format'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const tab = ref('available')
const coupons = ref([])
const myCoupons = ref([])
const loading = ref(false)
const statusFilter = ref('all')
const typeFilter = ref('all')

const filteredMyCoupons = computed(() => {
  if (statusFilter.value === 'unused') return myCoupons.value.filter((c) => c.status === 0)
  if (statusFilter.value === 'used') return myCoupons.value.filter((c) => c.status === 1)
  if (statusFilter.value === 'expired') return myCoupons.value.filter((c) => c.status === 2)
  return myCoupons.value
})

const filteredCoupons = computed(() => {
  if (typeFilter.value === 'discount') return coupons.value.filter((c) => c.type === 2)
  if (typeFilter.value === 'reduce') return coupons.value.filter((c) => c.type !== 2)
  return coupons.value
})

const reduceCount = computed(() => coupons.value.filter((c) => c.type !== 2).length)
const discountCount = computed(() => coupons.value.filter((c) => c.type === 2).length)
const totalReceived = computed(() =>
  coupons.value.reduce((sum, c) => sum + Number(c.received || 0), 0)
)
const unusedCount = computed(() => myCoupons.value.filter((c) => c.status === 0).length)
const maxSave = computed(() => {
  const amounts = coupons.value.map((c) =>
    c.type === 2
      ? Number(c.threshold || 0) * (1 - Number(c.discount || 1))
      : Number(c.amount || 0)
  )
  return amounts.length ? Math.max(...amounts) : 0
})

const remaining = (coupon) => Math.max((coupon.total || 0) - (coupon.received || 0), 0)

const receivePercent = (coupon) => {
  const total = Number(coupon.total || 0)
  if (!total) return 0
  return Math.min(Math.round((Number(coupon.received || 0) / total) * 100), 100)
}

const discountText = (coupon) => (Number(coupon.discount || 1) * 10).toFixed(1)

const couponStatus = (status) => {
  if (status === 1) return { label: '已使用', type: 'info' }
  if (status === 2) return { label: '已过期', type: 'info' }
  return { label: '未使用', type: 'success' }
}

const loadAll = async () => {
  if (!userStore.isMember) {
    coupons.value = []
    myCoupons.value = []
    return
  }
  loading.value = true
  try {
    if (tab.value === 'available') {
      const res = await getMallCoupons()
      coupons.value = res.data || []
    } else {
      const res = await getMyCoupons()
      myCoupons.value = res.data || []
    }
  } finally {
    loading.value = false
  }
}

const switchTab = (value) => {
  tab.value = value
  loadAll()
}

const goLogin = () => {
  router.push(`/login?mode=member&redirect=${encodeURIComponent('/mall/coupons')}`)
}

const handleReceive = async (coupon) => {
  if (!userStore.isMember) {
    goLogin()
    return
  }
  await receiveMallCoupon(coupon.id)
  ElMessage.success('领取成功，可在「我的券」中查看')
  loadAll()
}

watch(() => userStore.isMember, loadAll)

onMounted(loadAll)
</script>

<style scoped>
/* ============ 领券横幅 ============ */
.coupon-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 30px 38px;
  border-radius: var(--radius-lg);
  background: var(--grad-brand-deep);
  color: #fff;
  overflow: hidden;
  box-shadow: 0 16px 36px rgba(122, 30, 51, 0.28);
  margin-bottom: 20px;
}

.hero-glow {
  position: absolute;
  width: 340px;
  height: 340px;
  border-radius: 50%;
  right: 18%;
  top: -180px;
  background: rgba(255, 190, 130, 0.5);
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
  margin: 0 0 18px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.8);
}

.hero-stats {
  display: flex;
  align-items: center;
  gap: 20px;
}

.hero-stat {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.hero-stat b {
  font-size: 26px;
  font-weight: 800;
}

.hero-stat span {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.72);
}

.hero-divider {
  width: 1px;
  height: 22px;
  background: rgba(255, 255, 255, 0.26);
}

.hero-side {
  position: relative;
  z-index: 2;
  flex-shrink: 0;
}

.hero-side-card {
  width: 220px;
  padding: 18px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.24);
  backdrop-filter: blur(10px);
}

.hero-side-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
}

.hero-side-num {
  font-size: 32px;
  font-weight: 800;
  line-height: 1;
}

.hero-side-num small {
  font-size: 13px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.72);
}

.hero-side-desc {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.72);
  margin: 8px 0 12px;
}

.hero-side-btn {
  width: 100%;
  background: rgba(255, 255, 255, 0.92);
  border-color: transparent;
  color: #d9363e;
  font-weight: 600;
}

/* ============ 筛选工具栏 ============ */
.coupon-toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
  margin-bottom: 16px;
}

.seg-tabs :deep(.el-radio-button__inner) {
  border: 1px solid var(--mall-border);
  background: #fff;
  color: #4b5563;
  padding: 9px 22px;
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

.type-filter,
.status-filter {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: 10px;
}

.type-filter span,
.status-filter span {
  font-size: 12px;
  color: #64748b;
  padding: 5px 12px;
  border-radius: 7px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.type-filter span b {
  font-size: 11px;
  margin-left: 2px;
  font-weight: 700;
}

.type-filter span:hover,
.status-filter span:hover {
  color: var(--mall-brand);
}

.type-filter span.active,
.status-filter span.active {
  background: #fff1f0;
  color: var(--mall-brand);
  font-weight: 600;
}

.toolbar-tip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-left: auto;
  font-size: 12px;
  color: var(--mall-muted);
}

.login-tip {
  margin-bottom: 16px;
  border-radius: 12px;
}

/* ============ 券票 ============ */
.coupon-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(360px, 1fr));
  gap: 16px;
}

.coupon-card {
  position: relative;
  display: flex;
  background: #fff;
  border-radius: var(--radius);
  overflow: hidden;
  box-shadow: var(--shadow-sm);
  border: 1px solid #ffe4dc;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.coupon-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 16px 34px rgba(255, 77, 79, 0.16);
}

.coupon-card.soldout {
  filter: saturate(0.55);
  opacity: 0.82;
}

.coupon-card.disabled {
  opacity: 0.66;
  filter: saturate(0.6);
}

.coupon-card.used .coupon-left {
  background: linear-gradient(160deg, #b0b8c4, #8a94a6);
}

.coupon-card.expired .coupon-left {
  background: linear-gradient(160deg, #b7bcc5, #9aa5b4);
}

.coupon-left {
  position: relative;
  width: 138px;
  flex-shrink: 0;
  background: var(--grad-brand);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 16px 10px;
  overflow: hidden;
}

/* 面额区斜纹纹理 */
.coupon-left::before {
  content: '';
  position: absolute;
  inset: 0;
  background: repeating-linear-gradient(
    135deg,
    rgba(255, 255, 255, 0.08) 0,
    rgba(255, 255, 255, 0.08) 6px,
    transparent 6px,
    transparent 14px
  );
  pointer-events: none;
}

/* 面额区水印 */
.coupon-left::after {
  content: '¥';
  position: absolute;
  right: -14px;
  bottom: -26px;
  font-size: 96px;
  font-weight: 800;
  line-height: 1;
  color: rgba(255, 255, 255, 0.14);
  pointer-events: none;
}

.coupon-card.member .coupon-left {
  background: var(--grad-gold);
}

.coupon-card.member .coupon-left::after {
  color: rgba(255, 255, 255, 0.2);
}

/* 让文字内容浮于纹理 / 水印之上 */
.coupon-left > * {
  position: relative;
  z-index: 1;
}

.coupon-left::before,
.coupon-left::after {
  z-index: 0;
}

.coupon-type {
  font-size: 10px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.2);
  border: 1px solid rgba(255, 255, 255, 0.32);
  margin-bottom: 8px;
}

.amount {
  font-size: 30px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: -0.5px;
}

.unit {
  font-size: 15px;
  margin-right: 2px;
  font-weight: 600;
}

.threshold {
  font-size: 11px;
  opacity: 0.9;
  margin-top: 10px;
  text-align: center;
}

/* 虚线分隔 + 圆形缺口 */
.coupon-right {
  flex: 1;
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  border-left: 1px dashed #ffd3cd;
}

.notch {
  position: absolute;
  left: 130px;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: var(--mall-bg);
  z-index: 2;
  box-shadow: 0 0 0 1px rgba(31, 45, 61, 0.04);
}

.notch-top {
  top: -8px;
}

.notch-bottom {
  bottom: -8px;
}

.coupon-name {
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.coupon-time {
  font-size: 12px;
  color: var(--mall-muted);
}

.coupon-tag-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: auto;
}

.remain {
  font-size: 12px;
  color: var(--mall-sub-text);
  margin-right: auto;
}

.receive-progress {
  display: flex;
  align-items: center;
  gap: 8px;
}

.receive-progress-bar {
  flex: 1;
  height: 5px;
  border-radius: 999px;
  background: #ffe9e3;
  overflow: hidden;
}

.receive-progress-bar span {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: var(--grad-brand);
}

.receive-progress-text {
  font-size: 10px;
  color: var(--mall-muted);
  flex-shrink: 0;
}

.receive-btn {
  min-width: 92px;
}

.coupon-hint {
  margin-top: auto;
  font-size: 11px;
  color: var(--mall-muted);
}

.empty-wrap {
  padding: 30px 20px;
}

/* ============ 使用说明 ============ */
.coupon-guide {
  margin-top: 24px;
  padding: 20px 22px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.guide-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px;
  margin-bottom: 16px;
}

.guide-step {
  display: flex;
  gap: 12px;
  padding: 16px;
  border-radius: 12px;
  background: #fafbfd;
  border: 1px solid var(--mall-border);
}

.guide-index {
  font-size: 20px;
  font-weight: 800;
  color: #ffb3a7;
  line-height: 1;
}

.guide-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
  margin-bottom: 4px;
}

.guide-desc {
  font-size: 12px;
  color: var(--mall-sub-text);
  line-height: 1.7;
}

.guide-rules {
  margin: 0;
  padding-left: 18px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12px;
  color: var(--mall-sub-text);
  line-height: 1.7;
}

@media (max-width: 900px) {
  .coupon-hero {
    padding: 24px;
    flex-direction: column;
    align-items: flex-start;
  }
  .hero-side {
    width: 100%;
  }
  .hero-side-card {
    width: 100%;
  }
  .hero-main h1 {
    font-size: 24px;
  }
  .coupon-grid {
    grid-template-columns: 1fr;
  }
  .guide-grid {
    grid-template-columns: 1fr;
  }
  .toolbar-tip {
    margin-left: 0;
  }
}
</style>
