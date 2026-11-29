<template>
  <div class="detail-page" v-loading="loading">
    <el-breadcrumb separator="/" class="crumb">
      <el-breadcrumb-item :to="{ path: '/mall/home' }">首页</el-breadcrumb-item>
      <el-breadcrumb-item>{{ product.categoryName || '商品' }}</el-breadcrumb-item>
      <el-breadcrumb-item>{{ product.name || '详情' }}</el-breadcrumb-item>
    </el-breadcrumb>

    <div v-if="product.id" class="detail-card fade-up">
      <div class="gallery">
        <img v-if="product.cover" :src="product.cover" :alt="product.name" />
        <div v-else class="gallery-placeholder">暂无图片</div>
        <div class="gallery-badge">自营 · 包邮</div>
      </div>

      <div class="info">
        <h1 class="name">{{ product.name }}</h1>

        <div class="tags">
          <span class="tag-soft">自营</span>
          <span class="tag-soft gold">包邮</span>
          <span class="tag-soft blue">7 天无理由</span>
          <span class="tag-soft green">正品保障</span>
        </div>

        <div class="price-block">
          <span class="price-label">商城价</span>
          <span class="price"><i>¥</i>{{ formatMoney(product.price) }}</span>
          <span class="stock" :class="{ danger: product.stock === 0 }">
            {{ product.stock > 0 ? `现货 ${product.stock} 件` : '暂时缺货' }}
          </span>
        </div>

        <div class="meta-grid">
          <div class="meta-item">
            <span class="meta-label">品牌</span>
            <span class="meta-value">{{ product.brandName || '自营' }}</span>
          </div>
          <div class="meta-item">
            <span class="meta-label">分类</span>
            <span class="meta-value">{{ product.categoryName || '-' }}</span>
          </div>
          <div class="meta-item">
            <span class="meta-label">销量</span>
            <span class="meta-value">{{ product.sales || 0 }} 件</span>
          </div>
          <div class="meta-item">
            <span class="meta-label">库存</span>
            <span class="meta-value">{{ product.stock || 0 }} 件</span>
          </div>
        </div>

        <div class="row">
          <span class="row-label">数量</span>
          <el-input-number v-model="quantity" :min="1" :max="Math.max(product.stock || 1, 1)" />
          <span class="stock-tip">库存充足，下单后快速发货</span>
        </div>

        <div class="row actions">
          <el-button
            size="large"
            type="warning"
            plain
            round
            :disabled="product.stock === 0"
            @click="handleAddCart"
          >
            <el-icon><ShoppingCart /></el-icon> 加入购物车
          </el-button>
          <el-button
            size="large"
            type="danger"
            round
            class="buy-now"
            :disabled="product.stock === 0"
            @click="handleBuyNow"
          >
            立即购买
          </el-button>
          <el-button size="large" round @click="router.push('/mall/cart')">去购物车</el-button>
        </div>

        <div class="service">
          <span><el-icon><CircleCheck /></el-icon> 正品保障</span>
          <span><el-icon><RefreshLeft /></el-icon> 七天无理由退换</span>
          <span><el-icon><Van /></el-icon> 顺丰包邮</span>
          <span><el-icon><Service /></el-icon> 售后无忧</span>
        </div>
      </div>
    </div>

    <div v-if="product.id" class="bottom-grid">
      <div class="desc-card">
        <div class="card-title">
          <span class="bar"></span> 商品详情
        </div>
        <div class="desc-body">{{ product.description || '暂无商品描述' }}</div>
      </div>

      <aside class="aside-card">
        <div class="card-title">
          <span class="bar"></span> 购买须知
        </div>
        <div class="notice-item">
          <el-icon class="notice-icon"><Van /></el-icon>
          <div>
            <div class="notice-title">配送说明</div>
            <div class="notice-desc">全场包邮，当日 16:00 前下单次日达</div>
          </div>
        </div>
        <div class="notice-item">
          <el-icon class="notice-icon"><RefreshLeft /></el-icon>
          <div>
            <div class="notice-title">退换货政策</div>
            <div class="notice-desc">签收 7 天内不影响二次销售可退换</div>
          </div>
        </div>
        <div class="notice-item">
          <el-icon class="notice-icon"><Service /></el-icon>
          <div>
            <div class="notice-title">售后服务</div>
            <div class="notice-desc">有问题可随时咨询右下角 AI 导购</div>
          </div>
        </div>
        <div class="aside-tip">
          <span>不确定是否合适？</span>
          <p>试试右下角 AI 导购，描述你的预算和用途，帮你判断。</p>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { addCart, getMallProductDetail } from '@/api'
import { formatMoney } from '@/utils/format'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const product = ref({})
const quantity = ref(1)

const load = async () => {
  loading.value = true
  try {
    const res = await getMallProductDetail(route.params.id)
    product.value = res.data || {}
  } finally {
    loading.value = false
  }
}

const requireLogin = () => {
  if (userStore.isMember) {
    return true
  }
  ElMessage.warning('请先登录会员账号')
  router.push(`/login?mode=member&redirect=${encodeURIComponent(route.fullPath)}`)
  return false
}

const handleAddCart = async () => {
  if (!requireLogin()) return
  await addCart(product.value.id, quantity.value)
  ElMessage.success('已加入购物车')
}

const handleBuyNow = () => {
  if (!requireLogin()) return
  router.push({ path: '/mall/checkout', query: { productId: product.value.id, quantity: quantity.value } })
}

onMounted(load)
</script>

<style scoped>
.crumb {
  margin-bottom: 16px;
}

.detail-card {
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius-lg);
  padding: 26px;
  display: flex;
  gap: 34px;
  box-shadow: var(--shadow-sm);
}

.gallery {
  position: relative;
  width: 400px;
  height: 400px;
  flex-shrink: 0;
  border-radius: 16px;
  overflow: hidden;
  background: #f7f8fa;
  display: flex;
  align-items: center;
  justify-content: center;
}

.gallery img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.5s ease;
}

.gallery:hover img {
  transform: scale(1.08);
}

.gallery-placeholder {
  color: #c9d0da;
  font-size: 16px;
}

.gallery-badge {
  position: absolute;
  left: 14px;
  top: 14px;
  padding: 5px 12px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  font-size: 12px;
  backdrop-filter: blur(4px);
}

.info {
  flex: 1;
  min-width: 0;
}

.name {
  font-size: 25px;
  line-height: 1.4;
  margin: 2px 0 12px;
  color: var(--mall-text-strong);
  font-weight: 800;
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-bottom: 18px;
}

.price-block {
  background: linear-gradient(120deg, #fff5f2 0%, #fff1ec 100%);
  border: 1px solid #ffe0d8;
  border-radius: 14px;
  padding: 16px 20px;
  display: flex;
  align-items: baseline;
  gap: 14px;
  margin-bottom: 18px;
}

.price-label {
  font-size: 13px;
  color: #a2553f;
}

.price {
  font-size: 34px;
  font-weight: 800;
  color: #e03131;
  letter-spacing: -0.5px;
}

.price i {
  font-size: 16px;
  font-style: normal;
  font-weight: 700;
  margin-right: 2px;
}

.stock {
  font-size: 13px;
  color: #52c41a;
  margin-left: auto;
}

.stock.danger {
  color: var(--mall-brand);
}

.meta-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 1px;
  background: var(--mall-border);
  border: 1px solid var(--mall-border);
  border-radius: 12px;
  overflow: hidden;
  margin-bottom: 18px;
}

.meta-item {
  background: #fafbfd;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.meta-label {
  font-size: 11px;
  color: var(--mall-muted);
}

.meta-value {
  font-size: 13px;
  font-weight: 600;
  color: var(--mall-text);
}

.row {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 18px;
}

.row-label {
  font-size: 13px;
  color: #6b7c93;
  width: 42px;
}

.stock-tip {
  font-size: 12px;
  color: var(--mall-muted);
}

.actions {
  flex-wrap: wrap;
}

.actions :deep(.el-button) {
  min-width: 118px;
}

.buy-now {
  box-shadow: var(--shadow-brand);
}

.service {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  font-size: 12px;
  color: #7a8798;
  border-top: 1px dashed #ebeef5;
  padding-top: 16px;
  margin-top: 4px;
}

.service span {
  display: flex;
  align-items: center;
  gap: 5px;
}

.service .el-icon {
  color: #52c41a;
}

.bottom-grid {
  display: grid;
  grid-template-columns: 1fr 300px;
  gap: 18px;
  margin-top: 18px;
  align-items: start;
}

.desc-card,
.aside-card {
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius-lg);
  padding: 22px 24px;
  box-shadow: var(--shadow-sm);
}

.card-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 14px;
  color: var(--mall-text-strong);
}

.card-title .bar {
  width: 4px;
  height: 15px;
  border-radius: 4px;
  background: var(--grad-brand);
}

.desc-body {
  font-size: 14px;
  color: #4b5563;
  line-height: 1.95;
  white-space: pre-wrap;
}

.notice-item {
  display: flex;
  gap: 10px;
  padding: 12px 0;
  border-bottom: 1px dashed #eef1f6;
}

.notice-item:last-of-type {
  border-bottom: none;
}

.notice-icon {
  color: var(--mall-brand);
  margin-top: 2px;
}

.notice-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--mall-text);
  margin-bottom: 3px;
}

.notice-desc {
  font-size: 12px;
  line-height: 1.6;
  color: var(--mall-sub-text);
}

.aside-tip {
  margin-top: 12px;
  padding: 14px;
  border-radius: 12px;
  background: linear-gradient(135deg, #fff7f5, #fff1ec);
  border: 1px dashed #ffd3cd;
}

.aside-tip span {
  font-size: 13px;
  font-weight: 700;
  color: #c0392b;
}

.aside-tip p {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: #a0644f;
}

@media (max-width: 1080px) {
  .bottom-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 900px) {
  .detail-card {
    flex-direction: column;
  }
  .gallery {
    width: 100%;
    height: 280px;
  }
  .meta-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
