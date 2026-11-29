<template>
  <div class="seckill-page">
    <!-- 促销横幅 -->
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
      <div class="hero-stat">
        <div class="stat-num">{{ activities.length }}</div>
        <div class="stat-label">本场在售秒杀</div>
        <div class="stat-sub">件好物 · 手慢无</div>
      </div>
    </section>

    <div v-loading="loading" class="seckill-grid">
      <div v-for="item in activities" :key="item.id" class="seckill-card fade-up fade-up-1">
        <div class="card-img">
          <img v-if="item.productImage" :src="item.productImage" :alt="item.productName" />
          <div v-else class="img-placeholder">{{ (item.productName || '秒杀').slice(0, 2) }}</div>
          <div class="ribbon">秒杀价</div>
          <div v-if="soldPercent(item) >= 80" class="hot-badge">库存紧张</div>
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
            <span class="stock-text">已抢 {{ item.sold || 0 }} / {{ item.stock + (item.sold || 0) }}</span>
          </div>
          <div class="countdown">
            <span class="cd-icon"><el-icon><Timer /></el-icon></span>
            <span class="cd-label">距结束</span>
            <span class="cd-value">{{ countdown(item.endTime) }}</span>
          </div>
          <el-button
            type="danger"
            round
            class="buy-btn"
            :disabled="item.stock <= 0"
            @click="openBuy(item)"
          >
            {{ item.stock > 0 ? '立即抢购' : '已售罄' }}
          </el-button>
        </div>
      </div>
      <el-empty
        v-if="!loading && activities.length === 0"
        description="本场秒杀正在筹备中，稍后再来看看吧"
      />
    </div>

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
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { buyMallSeckill, getAddressList, getMallSeckill } from '@/api'
import { formatMoney } from '@/utils/format'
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
const buyForm = reactive({ quantity: 1, addressId: null })

let timer = null

const soldPercent = (item) => {
  const total = (item.stock || 0) + (item.sold || 0)
  if (!total) return 0
  return Math.min(Math.round(((item.sold || 0) / total) * 100), 100)
}

const countdown = (endTime) => {
  if (!endTime) return '-'
  const diff = new Date(endTime).getTime() - now.value
  if (diff <= 0) return '已结束'
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

const load = async () => {
  loading.value = true
  try {
    const res = await getMallSeckill()
    activities.value = res.data || []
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
  margin-bottom: 22px;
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

.hero-stat {
  position: relative;
  z-index: 2;
  flex-shrink: 0;
  text-align: center;
  padding: 20px 34px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.22);
  backdrop-filter: blur(10px);
}

.stat-num {
  font-size: 42px;
  font-weight: 800;
  line-height: 1;
  background: linear-gradient(135deg, #fff, #ffd9c9);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.stat-label {
  font-size: 13px;
  font-weight: 600;
  margin-top: 8px;
}

.stat-sub {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.68);
  margin-top: 4px;
}

/* ============ 秒杀网格 ============ */
.seckill-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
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

.card-img {
  position: relative;
  height: 190px;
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

.hot-badge {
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

.stock-text {
  display: block;
  margin-top: 6px;
  font-size: 11px;
  color: var(--mall-muted);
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
  .hero-stat {
    align-self: stretch;
  }
  .hero-main h1 {
    font-size: 24px;
  }
}
</style>
