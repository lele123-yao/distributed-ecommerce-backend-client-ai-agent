<template>
  <div class="home">
    <!-- 轮播 Banner -->
    <section class="hero fade-up">
      <el-carousel height="320px" :interval="5000" arrow="hover">
        <el-carousel-item v-for="(banner, bIdx) in banners" :key="banner.title">
          <div class="slide" :style="{ background: banner.bg }">
            <span class="slide-glow g1"></span>
            <span class="slide-glow g2"></span>
            <div class="slide-text">
              <div class="slide-tag">{{ banner.tag }}</div>
              <h1>{{ banner.title }}</h1>
              <p>{{ banner.desc }}</p>
              <div class="slide-actions">
                <el-button type="danger" size="large" round @click="router.push(banner.path)">
                  {{ banner.action }}
                  <el-icon class="el-icon--right"><ArrowRight /></el-icon>
                </el-button>
                <span class="slide-note">{{ banner.note }}</span>
              </div>
            </div>
            <div class="slide-visual">
              <img v-if="slideCover(bIdx)" class="home-slide-img" :src="toLandscape(slideCover(bIdx))" :alt="banner.title" />
              <div class="float-card" v-for="(chip, i) in banner.chips" :key="chip" :class="'fc-' + i">
                {{ chip }}
              </div>
            </div>
          </div>
        </el-carousel-item>
      </el-carousel>
    </section>

    <!-- 服务保障 -->
    <section class="service-bar fade-up fade-up-1">
      <div v-for="item in services" :key="item.title" class="service-item">
        <div class="service-icon">
          <el-icon :size="20"><component :is="item.icon" /></el-icon>
        </div>
        <div class="service-text">
          <div class="service-title">{{ item.title }}</div>
          <div class="service-sub">{{ item.desc }}</div>
        </div>
      </div>
    </section>

    <!-- 限时秒杀 -->
    <section v-if="seckillList.length" class="seckill-panel fade-up fade-up-2">
      <div class="seckill-head">
        <div class="seckill-title">
          <el-icon :size="20"><AlarmClock /></el-icon>
          <span>限时秒杀</span>
          <span class="seckill-countdown">
            距结束 <b>{{ countdown(seckillList[0].endTime) }}</b>
          </span>
        </div>
        <span class="section-more" @click="router.push('/mall/seckill')">
          查看全部 <el-icon><ArrowRight /></el-icon>
        </span>
      </div>
      <div class="seckill-rail">
        <div
          v-for="item in seckillList.slice(0, 4)"
          :key="item.id"
          class="seckill-item"
          @click="router.push('/mall/seckill')"
        >
          <div class="sk-img">
            <img v-if="item.productImage" :src="toLandscape(item.productImage)" :alt="item.productName" />
            <div v-else class="sk-placeholder">{{ (item.productName || '秒杀').slice(0, 2) }}</div>
          </div>
          <div class="sk-name">{{ item.productName }}</div>
          <div class="sk-price">
            <span class="sk-now">¥{{ formatMoney(item.seckillPrice) }}</span>
            <span class="sk-old">¥{{ formatMoney(item.originalPrice) }}</span>
          </div>
          <div class="sk-progress">
            <span :style="{ width: soldPercent(item) + '%' }"></span>
          </div>
          <div class="sk-foot">
            <span>已抢 {{ soldPercent(item) }}%</span>
            <span class="sk-btn">去抢购</span>
          </div>
        </div>
      </div>
    </section>

    <!-- 品类精选 -->
    <section v-if="categories.length" class="category-strip fade-up fade-up-3">
      <div class="section-head">
        <h3 class="section-title">品类精选 <span class="section-sub">按品类快速找到心仪好物</span></h3>
      </div>
      <div class="cat-grid">
        <div
          v-for="(cat, index) in categories.slice(0, 8)"
          :key="cat.id"
          class="cat-card"
          :class="{ active: categoryId === cat.id }"
          @click="selectCategory(cat.id)"
        >
          <div class="cat-icon" :style="{ background: catIconBg(index) }">
            <el-icon :size="22"><component :is="catIcons[index % catIcons.length]" /></el-icon>
          </div>
          <span class="cat-name">{{ cat.name }}</span>
        </div>
      </div>
    </section>

    <!-- 商品区 -->
    <div class="content">
      <aside class="sidebar">
        <div class="sidebar-title">
          <el-icon><Menu /></el-icon> 商品分类
        </div>
        <div class="cat-item" :class="{ active: categoryId === null }" @click="selectCategory(null)">
          全部商品
        </div>
        <div
          v-for="cat in categories"
          :key="cat.id"
          class="cat-item"
          :class="{ active: categoryId === cat.id }"
          @click="selectCategory(cat.id)"
        >
          {{ cat.name }}
          <el-icon class="cat-arrow"><ArrowRight /></el-icon>
        </div>

        <div class="sidebar-tip">
          <div class="tip-title">不知道怎么选？</div>
          <div class="tip-desc">点右下角 AI 导购，说出预算和需求，帮你挑。</div>
        </div>
      </aside>

      <section class="goods">
        <div class="goods-head">
          <div class="goods-title">
            {{ route.query.keyword ? `“${route.query.keyword}” 的搜索结果` : '为你推荐' }}
            <span class="goods-count">共 {{ total }} 件</span>
          </div>
          <el-input
            v-model="searchInput"
            class="mobile-search"
            placeholder="搜索商品"
            clearable
            @keyup.enter="doSearch"
          >
            <template #append>
              <el-button @click="doSearch"><el-icon><Search /></el-icon></el-button>
            </template>
          </el-input>
        </div>

        <div v-loading="loading" class="goods-grid">
          <div
            v-for="item in products"
            :key="item.id"
            class="goods-card"
            @click="router.push(`/mall/product/${item.id}`)"
          >
            <div class="goods-img">
              <img v-if="item.cover" :src="toLandscape(item.cover)" :alt="item.name" />
              <div v-else class="img-placeholder">{{ item.name.slice(0, 2) }}</div>
              <div class="goods-tags">
                <span class="tag-soft">自营</span>
                <span class="tag-soft gold">包邮</span>
              </div>
              <div class="quick-cart" @click.stop="quickAdd(item)">
                <el-icon><ShoppingCart /></el-icon>
              </div>
            </div>
            <div class="goods-info">
              <div class="goods-name">{{ item.name }}</div>
              <div class="goods-meta">
                <span class="goods-price"><i>¥</i>{{ formatMoney(item.price) }}</span>
                <span class="goods-sales">已售 {{ item.sales || 0 }}</span>
              </div>
              <div class="goods-stock" :class="{ danger: item.stock === 0 }">
                {{ item.stock > 0 ? `库存 ${item.stock} 件` : '暂时缺货' }}
              </div>
            </div>
          </div>
          <el-empty v-if="!loading && products.length === 0" description="没有找到相关商品" />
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
      </section>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { addCart, getMallCategories, getMallProductPage, getMallSeckill } from '@/api'
import { formatMoney } from '@/utils/format'
import { toLandscape } from '@/utils/image'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const banners = [
  {
    tag: 'AI 商城自营 · 全场包邮',
    title: '每天都是好价日',
    desc: '精选数码、家电、美妆与食品，限时秒杀叠加优惠券更划算',
    action: '去抢秒杀',
    note: '整点上新 · 抢完即止',
    path: '/mall/seckill',
    bg: 'linear-gradient(120deg, #2a0f22 0%, #6d1b2e 48%, #ff5a3c 100%)',
    chips: ['限时秒杀', '立减 ¥300', 'AI 导购']
  },
  {
    tag: '新人专享礼',
    title: '注册即领 3 张券',
    desc: '新人首单立减，叠加会员专享券，到手价更低',
    action: '去领券',
    note: '全员券 · 会员专享券',
    path: '/mall/coupons',
    bg: 'linear-gradient(120deg, #1b1030 0%, #5b21b6 52%, #f472b6 100%)',
    chips: ['满 99 减 10', '满 299 减 30', '新人券']
  },
  {
    tag: '智能购物体验',
    title: '不知道买什么？',
    desc: '告诉 AI 导购你的预算与需求，它会结合库存与优惠给出建议',
    action: '开始选购',
    note: 'RAG 知识库 · 实时库存',
    path: '/mall/home',
    bg: 'linear-gradient(120deg, #0b1a33 0%, #1e3a8a 50%, #38bdf8 100%)',
    chips: ['AI 导购', '实时比价', '售后答疑']
  }
]

const services = [
  { icon: 'CircleCheck', title: '正品保障', desc: '自营直采 假一赔十' },
  { icon: 'Van', title: '极速发货', desc: '当日下单 次日送达' },
  { icon: 'RefreshLeft', title: '7 天无理由', desc: '退换无忧 运费险' },
  { icon: 'Service', title: '专属客服', desc: 'AI 导购 7×24 在线' }
]

const catIcons = ['Iphone', 'Headset', 'House', 'Coffee', 'Brush', 'Basketball', 'Watch', 'Food']
const catIconBg = (index) => {
  const colors = [
    'linear-gradient(135deg,#eaf1fd,#d6e4ff)',
    'linear-gradient(135deg,#fff1f0,#ffe0dc)',
    'linear-gradient(135deg,#f0fbf2,#d9f2e2)',
    'linear-gradient(135deg,#fffbe6,#fff1b8)',
    'linear-gradient(135deg,#f5f0ff,#e6dcff)',
    'linear-gradient(135deg,#e6fffb,#c7f5f0)',
    'linear-gradient(135deg,#fff2e8,#ffd8bf)',
    'linear-gradient(135deg,#f0f5ff,#d6e4ff)'
  ]
  return colors[index % colors.length]
}

const categories = ref([])
const products = ref([])
const seckillList = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 12
const categoryId = ref(null)
const loading = ref(false)
const searchInput = ref(route.query.keyword || '')
const now = ref(Date.now())
let timer = null

const soldPercent = (item) => {
  const all = (item.stock || 0) + (item.sold || 0)
  if (!all) return 0
  return Math.min(Math.round(((item.sold || 0) / all) * 100), 100)
}

const countdown = (endTime) => {
  if (!endTime) return '--:--:--'
  const diff = new Date(endTime).getTime() - now.value
  if (diff <= 0) return '已结束'
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

// 轮播右侧展示的横屏商品图：秒杀 + 推荐商品循环取图，无图则不展示
const slideCover = (index) => {
  const pool = [
    ...seckillList.value.map((s) => s.productImage),
    ...products.value.map((p) => p.cover)
  ].filter(Boolean)
  if (!pool.length) return ''
  return pool[index % pool.length]
}

const loadCategories = async () => {
  try {
    const res = await getMallCategories()
    categories.value = res.data || []
  } catch (e) {
    categories.value = []
  }
}

const loadSeckill = async () => {
  try {
    const res = await getMallSeckill()
    seckillList.value = res.data || []
  } catch (e) {
    seckillList.value = []
  }
}

const loadProducts = async () => {
  loading.value = true
  try {
    const res = await getMallProductPage({
      pageNum: pageNum.value,
      pageSize,
      keyword: route.query.keyword || undefined,
      categoryId: categoryId.value || undefined
    })
    products.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const selectCategory = (id) => {
  categoryId.value = id
  pageNum.value = 1
  loadProducts()
}

const doSearch = () => {
  router.push({ path: '/mall/home', query: searchInput.value ? { keyword: searchInput.value } : {} })
}

const quickAdd = async (item) => {
  if (!userStore.isMember) {
    ElMessage.warning('请先登录会员账号')
    router.push('/login?mode=member')
    return
  }
  if (item.stock === 0) {
    ElMessage.warning('该商品暂时缺货')
    return
  }
  await addCart(item.id, 1)
  ElMessage.success('已加入购物车')
}

const handlePageChange = (page) => {
  pageNum.value = page
  loadProducts()
}

watch(
  () => route.query.keyword,
  () => {
    searchInput.value = route.query.keyword || ''
    pageNum.value = 1
    loadProducts()
  }
)

onMounted(() => {
  loadCategories()
  loadProducts()
  loadSeckill()
  timer = setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
/* ============ 轮播 ============ */
.hero {
  border-radius: var(--radius-lg);
  overflow: hidden;
  box-shadow: var(--shadow);
}

.hero :deep(.el-carousel__container) {
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.hero :deep(.el-carousel__indicators) {
  left: 56px;
  transform: none;
  bottom: 22px;
}

.hero :deep(.el-carousel__indicator .el-carousel__button) {
  width: 22px;
  height: 4px;
  border-radius: 4px;
  opacity: 0.45;
}

.hero :deep(.el-carousel__indicator.is-active .el-carousel__button) {
  opacity: 1;
  width: 32px;
}

.slide {
  position: relative;
  height: 320px;
  padding: 0 56px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 32px;
  overflow: hidden;
  color: #fff;
}

.slide-glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(60px);
  opacity: 0.55;
  pointer-events: none;
}

.slide-glow.g1 {
  width: 320px;
  height: 320px;
  right: 6%;
  top: -120px;
  background: rgba(255, 255, 255, 0.32);
}

.slide-glow.g2 {
  width: 260px;
  height: 260px;
  right: 30%;
  bottom: -150px;
  background: rgba(255, 196, 120, 0.4);
}

.slide-text {
  position: relative;
  z-index: 2;
  max-width: 560px;
}

.slide-tag {
  display: inline-block;
  font-size: 12px;
  padding: 5px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.22);
  margin-bottom: 16px;
  backdrop-filter: blur(4px);
}

.slide-text h1 {
  margin: 0 0 12px;
  font-size: 40px;
  line-height: 1.15;
  letter-spacing: 1px;
  font-weight: 800;
}

.slide-text p {
  margin: 0 0 24px;
  font-size: 14px;
  line-height: 1.7;
  color: rgba(255, 255, 255, 0.82);
}

.slide-actions {
  display: flex;
  align-items: center;
  gap: 16px;
}

.slide-actions :deep(.el-button--danger) {
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.22);
}

.slide-note {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.7);
}

.slide-visual {
  position: relative;
  z-index: 2;
  width: 380px;
  height: 252px;
  flex-shrink: 0;
}

.home-slide-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  border-radius: 18px;
  border: 1px solid rgba(255, 255, 255, 0.35);
  box-shadow: 0 22px 50px rgba(0, 0, 0, 0.38);
}

.float-card {
  position: absolute;
  z-index: 3;
  padding: 10px 16px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.32);
  border: 1px solid rgba(255, 255, 255, 0.45);
  backdrop-filter: blur(10px);
  font-size: 13px;
  font-weight: 700;
  color: #fff;
  text-shadow: 0 1px 4px rgba(0, 0, 0, 0.4);
  animation: floatY 4s ease-in-out infinite;
  white-space: nowrap;
}

.float-card.fc-0 {
  top: 20px;
  right: 16px;
}

.float-card.fc-1 {
  top: 108px;
  left: 18px;
  animation-delay: 0.8s;
}

.float-card.fc-2 {
  bottom: 18px;
  right: 44px;
  animation-delay: 1.6s;
}

/* ============ 服务保障 ============ */
.service-bar {
  margin-top: 18px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  padding: 18px 10px;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  box-shadow: var(--shadow-sm);
}

.service-item {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 2px 12px;
  position: relative;
}

.service-item:not(:last-child)::after {
  content: '';
  position: absolute;
  right: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 1px;
  height: 30px;
  background: var(--mall-border);
}

.service-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: linear-gradient(135deg, #fff1f0, #ffe3dd);
  color: var(--mall-brand);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.service-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--mall-text-strong);
}

.service-sub {
  font-size: 12px;
  color: var(--mall-muted);
  margin-top: 2px;
}

/* ============ 秒杀 ============ */
.seckill-panel {
  margin-top: 22px;
  border-radius: var(--radius-lg);
  padding: 20px 22px 22px;
  background: linear-gradient(120deg, #fff6f3 0%, #ffeae5 60%, #fff 100%);
  border: 1px solid #ffe0d8;
  box-shadow: 0 10px 26px rgba(255, 90, 60, 0.08);
}

.seckill-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.seckill-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 19px;
  font-weight: 800;
  color: #c92a2a;
}

.seckill-countdown {
  margin-left: 10px;
  font-size: 12px;
  font-weight: 500;
  color: #a8552f;
}

.seckill-countdown b {
  display: inline-block;
  margin-left: 4px;
  padding: 2px 8px;
  border-radius: 6px;
  background: #fff;
  color: #e03131;
  font-family: Consolas, monospace;
  font-size: 13px;
  box-shadow: 0 2px 6px rgba(224, 49, 49, 0.12);
}

.seckill-rail {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}

.seckill-item {
  background: #fff;
  border-radius: 14px;
  padding: 12px;
  cursor: pointer;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
  border: 1px solid #fff0ec;
}

.seckill-item:hover {
  transform: translateY(-4px);
  box-shadow: 0 14px 30px rgba(224, 49, 49, 0.14);
}

.sk-img {
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: 10px;
  overflow: hidden;
  background: #f7f8fa;
}

.sk-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.sk-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  font-weight: 800;
  color: #fff;
  letter-spacing: 1px;
  background: linear-gradient(135deg, #ffa940, #ff4d4f);
}

.sk-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--mall-text);
  margin: 9px 0 6px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sk-price {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.sk-now {
  font-size: 17px;
  font-weight: 800;
  color: #e03131;
}

.sk-old {
  font-size: 12px;
  color: #b9c1cd;
  text-decoration: line-through;
}

.sk-progress {
  height: 5px;
  border-radius: 5px;
  background: #ffe3dd;
  margin: 9px 0 7px;
  overflow: hidden;
}

.sk-progress span {
  display: block;
  height: 100%;
  border-radius: 5px;
  background: var(--grad-brand);
  transition: width 0.5s ease;
}

.sk-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11px;
  color: var(--mall-muted);
}

.sk-btn {
  padding: 2px 10px;
  border-radius: 999px;
  background: #fff1f0;
  color: #e03131;
  font-weight: 600;
}

/* ============ 品类宫格 ============ */
.category-strip {
  margin-top: 26px;
}

.cat-grid {
  display: grid;
  grid-template-columns: repeat(8, 1fr);
  gap: 12px;
}

.cat-card {
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: 14px;
  padding: 16px 8px 14px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 9px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.cat-card:hover,
.cat-card.active {
  transform: translateY(-3px);
  border-color: #ffd3cd;
  box-shadow: 0 12px 24px rgba(255, 77, 79, 0.1);
}

.cat-icon {
  width: 48px;
  height: 48px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #5b6b80;
}

.cat-card:hover .cat-icon,
.cat-card.active .cat-icon {
  color: var(--mall-brand);
}

.cat-name {
  font-size: 12px;
  color: var(--mall-text);
  text-align: center;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}

/* ============ 主体 ============ */
.content {
  display: flex;
  gap: 20px;
  margin-top: 26px;
  align-items: flex-start;
}

.sidebar {
  width: 196px;
  flex-shrink: 0;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  padding: 16px 12px;
  box-shadow: var(--shadow-sm);
  position: sticky;
  top: 104px;
}

.sidebar-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
  padding: 0 8px 12px;
  border-bottom: 1px solid #f0f2f5;
  margin-bottom: 8px;
}

.cat-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 10px;
  font-size: 13px;
  color: #4b5563;
  border-radius: 9px;
  cursor: pointer;
  margin-bottom: 2px;
  transition: all 0.18s ease;
}

.cat-item .cat-arrow {
  opacity: 0;
  transform: translateX(-4px);
  transition: all 0.18s ease;
  font-size: 12px;
}

.cat-item:hover {
  background: #fff5f3;
  color: var(--mall-brand);
}

.cat-item:hover .cat-arrow {
  opacity: 1;
  transform: translateX(0);
}

.cat-item.active {
  background: #fff1ec;
  color: var(--mall-brand);
  font-weight: 600;
}

.sidebar-tip {
  margin-top: 14px;
  padding: 14px;
  border-radius: 12px;
  background: linear-gradient(135deg, #fff7f5, #fff1ec);
  border: 1px dashed #ffd3cd;
}

.tip-title {
  font-size: 13px;
  font-weight: 700;
  color: #c0392b;
  margin-bottom: 6px;
}

.tip-desc {
  font-size: 12px;
  line-height: 1.6;
  color: #a0644f;
}

/* ============ 商品区 ============ */
.goods {
  flex: 1;
  min-width: 0;
}

.goods-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  gap: 12px;
}

.goods-title {
  font-size: 20px;
  font-weight: 800;
  color: var(--mall-text-strong);
}

.goods-count {
  font-size: 12px;
  color: var(--mall-muted);
  font-weight: 400;
  margin-left: 8px;
}

.mobile-search {
  width: 240px;
}

.goods-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 18px;
  min-height: 200px;
}

.goods-card {
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  overflow: hidden;
  cursor: pointer;
  box-shadow: var(--shadow-sm);
  transition: transform 0.22s ease, box-shadow 0.22s ease, border-color 0.22s ease;
  display: flex;
  flex-direction: column;
}

.goods-card:hover {
  transform: translateY(-5px);
  box-shadow: var(--shadow-lg);
  border-color: #ffd3cd;
}

.goods-img {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #f7f8fa;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.goods-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.4s ease;
}

.goods-card:hover .goods-img img {
  transform: scale(1.06);
}

.img-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 30px;
  font-weight: 800;
  color: #fff;
  letter-spacing: 1px;
  background: var(--grad-brand);
}

.goods-tags {
  position: absolute;
  top: 10px;
  left: 10px;
  display: flex;
  gap: 5px;
}

.quick-cart {
  position: absolute;
  right: 10px;
  bottom: 10px;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: var(--grad-brand);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8px 18px rgba(255, 77, 79, 0.34);
  opacity: 0;
  transform: translateY(8px) scale(0.9);
  transition: all 0.22s ease;
  z-index: 2;
}

.goods-card:hover .quick-cart {
  opacity: 1;
  transform: translateY(0) scale(1);
}

.quick-cart:hover {
  transform: scale(1.1);
}

.goods-info {
  padding: 12px 14px 16px;
}

.goods-name {
  font-size: 14px;
  color: var(--mall-text);
  font-weight: 600;
  height: 40px;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  line-height: 1.45;
}

.goods-meta {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-top: 9px;
}

.goods-price {
  color: #e03131;
  font-size: 20px;
  font-weight: 800;
  letter-spacing: -0.3px;
}

.goods-price i {
  font-size: 12px;
  font-style: normal;
  font-weight: 600;
  margin-right: 1px;
}

.goods-sales {
  font-size: 12px;
  color: var(--mall-muted);
}

.goods-stock {
  margin-top: 6px;
  font-size: 12px;
  color: #8a94a6;
}

.goods-stock.danger {
  color: var(--mall-brand);
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 26px;
}

@media (max-width: 1080px) {
  .cat-grid {
    grid-template-columns: repeat(4, 1fr);
  }
  .seckill-rail {
    grid-template-columns: repeat(2, 1fr);
  }
  .slide-visual {
    display: none;
  }
}

@media (max-width: 900px) {
  .service-bar {
    grid-template-columns: repeat(2, 1fr);
    gap: 14px;
  }
  .service-item:not(:last-child)::after {
    display: none;
  }
  .sidebar {
    display: none;
  }
  .slide {
    padding: 0 24px;
  }
  .slide-text h1 {
    font-size: 28px;
  }
  .slide-text p {
    font-size: 13px;
  }
  .mobile-search {
    width: 180px;
  }
}
</style>
