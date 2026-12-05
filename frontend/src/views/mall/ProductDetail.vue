<template>
  <div class="pd-page" v-loading="loading">
    <el-breadcrumb separator="/" class="pd-crumb">
      <el-breadcrumb-item :to="{ path: '/mall/home' }">首页</el-breadcrumb-item>
      <el-breadcrumb-item>{{ product.categoryName || '商品' }}</el-breadcrumb-item>
      <el-breadcrumb-item>{{ product.name || '详情' }}</el-breadcrumb-item>
    </el-breadcrumb>

    <div v-if="product.id" class="pd-detail fade-up">
      <!-- 左侧：主图 + 缩略图 -->
      <div class="pd-gallery">
        <div class="pd-main-img">
          <img v-if="mainImage" :src="toLandscape(mainImage)" :alt="product.name" />
          <div v-else class="pd-img-placeholder">
            <el-icon :size="42"><Picture /></el-icon>
            <span>暂无图片</span>
          </div>
          <div class="pd-gallery-badge">自营 · 包邮</div>
          <div class="pd-gallery-tip">图片仅供参考，以实物为准</div>
        </div>
        <div v-if="gallery.length > 1" class="pd-thumb-list">
          <div
            v-for="(img, index) in gallery"
            :key="index"
            class="pd-thumb"
            :class="{ active: mainImage === img }"
            @click="activeImage = img"
          >
            <img :src="toLandscape(img)" :alt="`${product.name} 缩略图 ${index + 1}`" />
          </div>
        </div>
      </div>

      <!-- 右侧：商品信息 -->
      <div class="pd-info">
        <h1 class="pd-name">{{ product.name }}</h1>

        <div class="pd-tags">
          <span class="tag-soft">自营</span>
          <span class="tag-soft gold">包邮</span>
          <span class="tag-soft blue">7 天无理由</span>
          <span class="tag-soft green">正品保障</span>
          <span class="tag-soft">限时好价</span>
        </div>

        <div class="pd-price-block">
          <div class="pd-price-main">
            <span class="pd-price-label">商城价</span>
            <span class="pd-price"><i>¥</i>{{ formatMoney(product.price) }}</span>
          </div>
          <div class="pd-price-side">
            <div class="pd-sales">已售 {{ product.sales || 0 }} 件</div>
            <div class="pd-stock" :class="{ danger: product.stock === 0 }">
              {{ product.stock > 0 ? `现货 ${product.stock} 件` : '暂时缺货' }}
            </div>
          </div>
        </div>

        <div class="pd-service-tags">
          <span><el-icon><CircleCheck /></el-icon> 正品保障</span>
          <span><el-icon><RefreshLeft /></el-icon> 七天无理由</span>
          <span><el-icon><Van /></el-icon> 顺丰包邮</span>
          <span><el-icon><Service /></el-icon> 售后无忧</span>
        </div>

        <div class="pd-meta-grid">
          <div class="pd-meta-item">
            <span class="pd-meta-label">品牌</span>
            <span class="pd-meta-value">{{ product.brandName || '自营' }}</span>
          </div>
          <div class="pd-meta-item">
            <span class="pd-meta-label">分类</span>
            <span class="pd-meta-value">{{ product.categoryName || '-' }}</span>
          </div>
          <div class="pd-meta-item">
            <span class="pd-meta-label">发货</span>
            <span class="pd-meta-value">16:00 前当日发</span>
          </div>
          <div class="pd-meta-item">
            <span class="pd-meta-label">服务</span>
            <span class="pd-meta-value">7 天退换</span>
          </div>
        </div>

        <div class="pd-row">
          <span class="pd-row-label">数量</span>
          <el-input-number v-model="quantity" :min="1" :max="Math.max(product.stock || 1, 1)" />
          <span class="pd-stock-tip">库存充足，下单后快速发货</span>
        </div>

        <div class="pd-actions">
          <el-button
            size="large"
            type="warning"
            plain
            round
            class="pd-cart-btn"
            :disabled="product.stock === 0"
            @click="handleAddCart"
          >
            <el-icon><ShoppingCart /></el-icon> 加入购物车
          </el-button>
          <el-button
            size="large"
            type="danger"
            round
            class="pd-buy-btn"
            :disabled="product.stock === 0"
            @click="handleBuyNow"
          >
            立即购买
          </el-button>
        </div>

        <div class="pd-sub-actions">
          <el-button round @click="router.push('/mall/cart')">
            <el-icon><ShoppingCart /></el-icon> 去购物车
          </el-button>
          <el-button round :type="favorited ? 'danger' : 'default'" :plain="favorited" @click="handleFavorite">
            <el-icon><Star /></el-icon> {{ favorited ? '已收藏' : '收藏' }}
          </el-button>
          <el-button round @click="handleShare">
            <el-icon><Share /></el-icon> 分享
          </el-button>
          <el-button round @click="router.push('/mall/coupons')">
            <el-icon><Ticket /></el-icon> 领券购
          </el-button>
        </div>
      </div>
    </div>

    <!-- 下方 Tab -->
    <div v-if="product.id" class="pd-tabs-card fade-up fade-up-1">
      <el-tabs v-model="activeTab" class="pd-tabs">
        <el-tab-pane label="商品详情" name="detail">
          <div class="pd-detail-pane">
            <div class="pd-desc-body">{{ product.description || '暂无商品描述，更多细节请咨询 AI 导购。' }}</div>
            <div class="pd-highlight-grid">
              <div class="pd-highlight">
                <el-icon><Goods /></el-icon>
                <div>
                  <div class="pd-highlight-title">精选好物</div>
                  <div class="pd-highlight-desc">平台严选，品质有保障</div>
                </div>
              </div>
              <div class="pd-highlight">
                <el-icon><Van /></el-icon>
                <div>
                  <div class="pd-highlight-title">极速发货</div>
                  <div class="pd-highlight-desc">当日 16:00 前下单次日达</div>
                </div>
              </div>
              <div class="pd-highlight">
                <el-icon><RefreshLeft /></el-icon>
                <div>
                  <div class="pd-highlight-title">无忧退换</div>
                  <div class="pd-highlight-desc">签收 7 天内可申请退换</div>
                </div>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="规格参数" name="specs">
          <div class="pd-spec-grid">
            <div v-for="spec in specs" :key="spec.label" class="pd-spec-item">
              <span class="pd-spec-label">{{ spec.label }}</span>
              <span class="pd-spec-value">{{ spec.value }}</span>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="购买须知" name="notice">
          <div class="pd-notice-pane">
            <div class="pd-notice-item">
              <el-icon class="pd-notice-icon"><Van /></el-icon>
              <div>
                <div class="pd-notice-title">配送说明</div>
                <div class="pd-notice-desc">全场包邮，当日 16:00 前下单次日达，偏远地区顺延。</div>
              </div>
            </div>
            <div class="pd-notice-item">
              <el-icon class="pd-notice-icon"><RefreshLeft /></el-icon>
              <div>
                <div class="pd-notice-title">退换货政策</div>
                <div class="pd-notice-desc">签收 7 天内不影响二次销售可退换，运费按平台规则承担。</div>
              </div>
            </div>
            <div class="pd-notice-item">
              <el-icon class="pd-notice-icon"><Service /></el-icon>
              <div>
                <div class="pd-notice-title">售后服务</div>
                <div class="pd-notice-desc">有问题可随时咨询右下角 AI 导购，或前往订单页申请售后。</div>
              </div>
            </div>
            <div class="pd-notice-item">
              <el-icon class="pd-notice-icon"><Ticket /></el-icon>
              <div>
                <div class="pd-notice-title">优惠说明</div>
                <div class="pd-notice-desc">领券中心可领取满减券，结算时自动匹配可用优惠。</div>
              </div>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 猜你喜欢 -->
    <section v-if="product.id" class="pd-recommend fade-up fade-up-2">
      <div class="section-head">
        <h3 class="section-title">猜你喜欢 <span class="section-sub">根据本商品为你推荐</span></h3>
        <span class="section-more" @click="router.push('/mall/home')">
          查看更多 <el-icon><ArrowRight /></el-icon>
        </span>
      </div>
      <div v-loading="recommendLoading" class="pd-recommend-rail">
        <div
          v-for="item in recommendations"
          :key="item.id"
          class="pd-recommend-card"
          @click="router.push(`/mall/product/${item.id}`)"
        >
          <div class="pd-recommend-img">
            <img v-if="item.cover" :src="toLandscape(item.cover)" :alt="item.name" />
            <div v-else class="pd-img-placeholder">
              <span>{{ (item.name || '商品').slice(0, 2) }}</span>
            </div>
          </div>
          <div class="pd-recommend-name">{{ item.name }}</div>
          <div class="pd-recommend-price">
            <span><i>¥</i>{{ formatMoney(item.price) }}</span>
            <span class="pd-recommend-sales">已售 {{ item.sales || 0 }}</span>
          </div>
        </div>
        <el-empty
          v-if="!recommendLoading && recommendations.length === 0"
          description="暂无推荐商品"
          :image-size="90"
        />
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { addCart, getMallProductDetail, getMallProductPage } from '@/api'
import { formatDate, formatMoney } from '@/utils/format'
import { toLandscape } from '@/utils/image'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const product = ref({})
const quantity = ref(1)
const activeImage = ref('')
const activeTab = ref('detail')
const favorited = ref(false)
const recommendations = ref([])
const recommendLoading = ref(false)

const gallery = computed(() => {
  const list = []
  if (product.value.cover) list.push(product.value.cover)
  if (Array.isArray(product.value.images)) list.push(...product.value.images)
  return [...new Set(list.filter(Boolean))]
})

const mainImage = computed(() => activeImage.value || product.value.cover || '')

const specs = computed(() => [
  { label: '商品编号', value: product.value.id ? `SP${String(product.value.id).padStart(6, '0')}` : '-' },
  { label: '品牌', value: product.value.brandName || '自营' },
  { label: '所属分类', value: product.value.categoryName || '-' },
  { label: '库存数量', value: `${product.value.stock || 0} 件` },
  { label: '累计销量', value: `${product.value.sales || 0} 件` },
  { label: '发货地', value: '全国仓 · 顺丰包邮' },
  { label: '质保服务', value: '官方正品 · 一年质保' },
  { label: '上架时间', value: formatDate(product.value.createTime) }
])

const load = async () => {
  loading.value = true
  try {
    const res = await getMallProductDetail(route.params.id)
    product.value = res.data || {}
    activeImage.value = product.value.cover || ''
  } finally {
    loading.value = false
  }
}

const loadRecommend = async () => {
  recommendLoading.value = true
  try {
    const res = await getMallProductPage({ pageNum: 1, pageSize: 8 })
    const records = res.data?.records || []
    recommendations.value = records
      .filter((item) => String(item.id) !== String(route.params.id))
      .slice(0, 6)
  } catch (e) {
    recommendations.value = []
  } finally {
    recommendLoading.value = false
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

const handleFavorite = () => {
  favorited.value = !favorited.value
  ElMessage.success(favorited.value ? '已加入收藏' : '已取消收藏')
}

const handleShare = async () => {
  const url = window.location.href
  try {
    await navigator.clipboard.writeText(url)
    ElMessage.success('商品链接已复制，可粘贴分享')
  } catch (e) {
    const textarea = document.createElement('textarea')
    textarea.value = url
    textarea.style.position = 'fixed'
    textarea.style.opacity = '0'
    document.body.appendChild(textarea)
    textarea.select()
    let copied = false
    try {
      copied = document.execCommand('copy')
    } finally {
      textarea.remove()
    }
    if (copied) {
      ElMessage.success('商品链接已复制，可粘贴分享')
    } else {
      ElMessage.warning('复制失败，请手动复制浏览器地址')
    }
  }
}

onMounted(() => {
  load()
  loadRecommend()
})
</script>

<style scoped>
.pd-crumb {
  margin-bottom: 16px;
}

/* ============ 主信息区 ============ */
.pd-detail {
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius-lg);
  padding: 26px;
  display: flex;
  gap: 34px;
  box-shadow: var(--shadow-sm);
}

.pd-gallery {
  width: 560px;
  max-width: 58%;
  flex-shrink: 0;
}

.pd-main-img {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  min-height: 300px;
  border-radius: 16px;
  overflow: hidden;
  background: linear-gradient(135deg, #fff1ec 0%, #ffe0d8 100%);
  display: flex;
  align-items: center;
  justify-content: center;
}

.pd-main-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.5s ease;
}

.pd-main-img:hover img {
  transform: scale(1.06);
}

.pd-img-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  width: 100%;
  height: 100%;
  color: #e89a82;
  font-size: 14px;
  font-weight: 600;
  background: linear-gradient(135deg, rgba(255, 241, 236, 0.9), rgba(255, 224, 216, 0.9));
}

.pd-img-placeholder span {
  font-size: 22px;
  font-weight: 800;
  color: #d97757;
  letter-spacing: 1px;
}

.pd-gallery-badge {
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

.pd-gallery-tip {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  padding: 8px 14px;
  font-size: 11px;
  color: rgba(255, 255, 255, 0.9);
  background: linear-gradient(180deg, transparent, rgba(0, 0, 0, 0.45));
}

.pd-thumb-list {
  display: flex;
  gap: 10px;
  margin-top: 12px;
  overflow-x: auto;
  padding-bottom: 4px;
}

.pd-thumb {
  width: 96px;
  aspect-ratio: 16 / 9;
  flex-shrink: 0;
  border-radius: 10px;
  overflow: hidden;
  border: 2px solid transparent;
  background: linear-gradient(135deg, #fff1ec, #ffe0d8);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #e89a82;
  transition: border-color 0.18s ease, transform 0.18s ease;
}

.pd-thumb:hover {
  transform: translateY(-2px);
}

.pd-thumb:hover,
.pd-thumb.active {
  border-color: var(--mall-brand);
}

.pd-thumb.active {
  box-shadow: 0 6px 14px rgba(255, 77, 79, 0.22);
}

.pd-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.pd-info {
  flex: 1;
  min-width: 0;
}

.pd-name {
  font-size: 25px;
  line-height: 1.4;
  margin: 2px 0 12px;
  color: var(--mall-text-strong);
  font-weight: 800;
}

.pd-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-bottom: 18px;
}

.pd-price-block {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 20px;
  margin-bottom: 18px;
  border-radius: 14px;
  background: linear-gradient(120deg, #fff5f2 0%, #fff1ec 100%);
  border: 1px solid #ffe0d8;
}

.pd-price-main {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.pd-price-label {
  font-size: 13px;
  color: #a2553f;
}

.pd-price {
  font-size: 34px;
  font-weight: 800;
  color: #e03131;
  letter-spacing: -0.5px;
}

.pd-price i {
  font-size: 16px;
  font-style: normal;
  font-weight: 700;
  margin-right: 2px;
}

.pd-price-side {
  margin-left: auto;
  text-align: right;
}

.pd-sales {
  font-size: 12px;
  color: var(--mall-sub-text);
  margin-bottom: 5px;
}

.pd-stock {
  font-size: 13px;
  color: #52c41a;
  font-weight: 600;
}

.pd-stock.danger {
  color: var(--mall-brand);
}

.pd-service-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 16px;
}

.pd-service-tags span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #5b6b7c;
  padding: 5px 10px;
  border-radius: 8px;
  background: #f7f9fc;
  border: 1px solid var(--mall-border);
}

.pd-service-tags .el-icon {
  color: #52c41a;
}

.pd-meta-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 1px;
  background: var(--mall-border);
  border: 1px solid var(--mall-border);
  border-radius: 12px;
  overflow: hidden;
  margin-bottom: 18px;
}

.pd-meta-item {
  background: #fafbfd;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.pd-meta-label {
  font-size: 11px;
  color: var(--mall-muted);
}

.pd-meta-value {
  font-size: 13px;
  font-weight: 600;
  color: var(--mall-text);
}

.pd-row {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 18px;
}

.pd-row-label {
  font-size: 13px;
  color: #6b7c93;
  width: 42px;
}

.pd-stock-tip {
  font-size: 12px;
  color: var(--mall-muted);
}

.pd-actions {
  display: flex;
  gap: 14px;
  margin-bottom: 12px;
}

.pd-actions :deep(.el-button) {
  flex: 1;
  min-width: 150px;
  height: 48px;
  font-size: 16px;
  font-weight: 600;
}

.pd-buy-btn {
  box-shadow: var(--shadow-brand);
}

.pd-sub-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  padding-top: 14px;
  border-top: 1px dashed #ebeef5;
}

/* ============ Tab ============ */
.pd-tabs-card {
  margin-top: 18px;
  padding: 8px 24px 20px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.pd-tabs :deep(.el-tabs__header) {
  margin-bottom: 18px;
}

.pd-tabs :deep(.el-tabs__item) {
  font-size: 15px;
  font-weight: 600;
}

.pd-desc-body {
  font-size: 14px;
  color: #4b5563;
  line-height: 1.95;
  white-space: pre-wrap;
  margin-bottom: 18px;
}

.pd-highlight-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px;
}

.pd-highlight {
  display: flex;
  gap: 12px;
  padding: 16px;
  border-radius: 12px;
  background: #fafbfd;
  border: 1px solid var(--mall-border);
}

.pd-highlight .el-icon {
  font-size: 22px;
  color: var(--mall-brand);
  margin-top: 2px;
}

.pd-highlight-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
  margin-bottom: 4px;
}

.pd-highlight-desc {
  font-size: 12px;
  color: var(--mall-sub-text);
  line-height: 1.6;
}

.pd-spec-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 1px;
  background: var(--mall-border);
  border: 1px solid var(--mall-border);
  border-radius: 12px;
  overflow: hidden;
}

.pd-spec-item {
  display: flex;
  gap: 12px;
  padding: 13px 16px;
  background: #fff;
  font-size: 13px;
}

.pd-spec-label {
  width: 92px;
  flex-shrink: 0;
  color: var(--mall-muted);
}

.pd-spec-value {
  color: var(--mall-text);
  font-weight: 600;
}

.pd-notice-pane {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14px;
}

.pd-notice-item {
  display: flex;
  gap: 10px;
  padding: 14px 16px;
  border-radius: 12px;
  background: #fafbfd;
  border: 1px solid var(--mall-border);
}

.pd-notice-icon {
  color: var(--mall-brand);
  font-size: 18px;
  margin-top: 2px;
}

.pd-notice-title {
  font-size: 13px;
  font-weight: 700;
  color: var(--mall-text);
  margin-bottom: 4px;
}

.pd-notice-desc {
  font-size: 12px;
  line-height: 1.7;
  color: var(--mall-sub-text);
}

/* ============ 推荐 ============ */
.pd-recommend {
  margin-top: 22px;
}

.pd-recommend-rail {
  display: flex;
  gap: 14px;
  overflow-x: auto;
  padding-bottom: 8px;
  min-height: 120px;
}

.pd-recommend-card {
  width: 244px;
  flex-shrink: 0;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  padding: 10px;
  cursor: pointer;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.pd-recommend-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow);
}

.pd-recommend-img {
  aspect-ratio: 16 / 9;
  border-radius: 10px;
  overflow: hidden;
  background: linear-gradient(135deg, #fff1ec, #ffe0d8);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 10px;
}

.pd-recommend-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.pd-recommend-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--mall-text);
  line-height: 1.5;
  height: 39px;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  margin-bottom: 6px;
}

.pd-recommend-price {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.pd-recommend-price span:first-child {
  font-size: 18px;
  font-weight: 800;
  color: var(--mall-brand);
}

.pd-recommend-price i {
  font-style: normal;
  font-size: 12px;
}

.pd-recommend-sales {
  font-size: 11px;
  color: var(--mall-muted);
}

@media (max-width: 1080px) {
  .pd-highlight-grid {
    grid-template-columns: 1fr;
  }
  .pd-notice-pane {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 900px) {
  .pd-detail {
    flex-direction: column;
  }
  .pd-gallery {
    width: 100%;
  }
  .pd-main-img {
    height: 300px;
  }
  .pd-meta-grid,
  .pd-spec-grid {
    grid-template-columns: repeat(2, 1fr);
  }
  .pd-actions {
    flex-direction: column;
  }
}
</style>
