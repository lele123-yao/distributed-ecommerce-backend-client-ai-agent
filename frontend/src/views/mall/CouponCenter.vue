<template>
  <div class="coupon-page">
    <!-- 领券横幅 -->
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
            <b>{{ myCoupons.length }}</b>
            <span>张我的券</span>
          </div>
        </div>
      </div>
      <div class="hero-visual">
        <div class="mock-ticket t1"><span>¥10</span><small>满 99 可用</small></div>
        <div class="mock-ticket t2"><span>8.5折</span><small>会员专享</small></div>
        <div class="mock-ticket t3"><span>¥30</span><small>满 299 可用</small></div>
      </div>
    </section>

    <!-- 筛选 -->
    <div class="coupon-toolbar fade-up fade-up-1">
      <el-radio-group v-model="tab" class="seg-tabs" @change="loadAll">
        <el-radio-button label="available">可领取</el-radio-button>
        <el-radio-button label="mine">我的券</el-radio-button>
      </el-radio-group>
      <div v-if="tab === 'mine'" class="status-filter">
        <span :class="{ active: statusFilter === 'all' }" @click="statusFilter = 'all'">全部</span>
        <span :class="{ active: statusFilter === 'unused' }" @click="statusFilter = 'unused'">未使用</span>
        <span :class="{ active: statusFilter === 'used' }" @click="statusFilter = 'used'">已使用</span>
        <span :class="{ active: statusFilter === 'expired' }" @click="statusFilter = 'expired'">已过期</span>
      </div>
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
        <div v-if="coupons.length" class="coupon-grid">
          <div v-for="coupon in coupons" :key="coupon.id" class="coupon-card fade-up">
            <div class="coupon-left">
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
                <span class="remain">剩余 {{ Math.max((coupon.total || 0) - (coupon.received || 0), 0) }} 张</span>
              </div>
              <el-button
                type="danger"
                round
                size="small"
                class="receive-btn"
                :disabled="!userStore.isMember"
                @click="handleReceive(coupon)"
              >
                立即领取
              </el-button>
            </div>
          </div>
        </div>
        <div v-else class="empty-wrap mall-card">
          <el-empty description="暂时没有可领取的优惠券，下次整点再来看看吧" :image-size="120">
            <el-button type="primary" round @click="router.push('/mall/home')">去逛逛</el-button>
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
            </div>
          </div>
        </div>
        <div v-else class="empty-wrap mall-card">
          <el-empty description="这里还没有符合筛选的优惠券" :image-size="120" />
        </div>
      </template>
    </div>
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

const filteredMyCoupons = computed(() => {
  if (statusFilter.value === 'unused') return myCoupons.value.filter((c) => c.status === 0)
  if (statusFilter.value === 'used') return myCoupons.value.filter((c) => c.status === 1)
  if (statusFilter.value === 'expired') return myCoupons.value.filter((c) => c.status === 2)
  return myCoupons.value
})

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

.hero-visual {
  position: relative;
  z-index: 2;
  width: 230px;
  height: 150px;
  flex-shrink: 0;
}

.mock-ticket {
  position: absolute;
  width: 132px;
  padding: 12px 14px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px dashed rgba(255, 255, 255, 0.4);
  backdrop-filter: blur(8px);
  display: flex;
  flex-direction: column;
  gap: 3px;
  animation: floatY 4.5s ease-in-out infinite;
}

.mock-ticket span {
  font-size: 18px;
  font-weight: 800;
}

.mock-ticket small {
  font-size: 10px;
  color: rgba(255, 255, 255, 0.72);
}

.mock-ticket.t1 {
  top: 2px;
  right: 0;
}

.mock-ticket.t2 {
  top: 70px;
  left: 0;
  animation-delay: 0.9s;
}

.mock-ticket.t3 {
  bottom: -8px;
  right: 34px;
  animation-delay: 1.7s;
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

.status-filter {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: 10px;
}

.status-filter span {
  font-size: 12px;
  color: #64748b;
  padding: 5px 12px;
  border-radius: 7px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.status-filter span:hover {
  color: var(--mall-brand);
}

.status-filter span.active {
  background: #fff1f0;
  color: var(--mall-brand);
  font-weight: 600;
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
  transform: translateY(-3px);
  box-shadow: 0 14px 30px rgba(255, 77, 79, 0.12);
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
  width: 138px;
  flex-shrink: 0;
  background: var(--grad-brand);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 18px 10px;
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
  background: #f6f7fb;
  z-index: 2;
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

.receive-btn {
  min-width: 92px;
}

.empty-wrap {
  padding: 30px 20px;
}

@keyframes floatY {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(-8px);
  }
}

@media (max-width: 900px) {
  .coupon-hero {
    padding: 24px;
    flex-direction: column;
    align-items: flex-start;
  }
  .hero-visual {
    display: none;
  }
  .hero-main h1 {
    font-size: 24px;
  }
  .coupon-grid {
    grid-template-columns: 1fr;
  }
}
</style>
