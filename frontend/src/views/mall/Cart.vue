<template>
  <div class="cart-page">
    <!-- 页头 -->
    <header class="cart-header fade-up">
      <div class="cart-title-wrap">
        <h1 class="cart-title">
          <el-icon><ShoppingCart /></el-icon>
          我的购物车
          <span v-if="items.length" class="cart-badge">{{ items.length }}</span>
        </h1>
        <p class="cart-sub">共 {{ items.length }} 件商品 · 已选 {{ selected.length }} 件</p>
      </div>
      <div class="cart-head-actions">
        <el-button v-if="items.length" round @click="handleClear">
          <el-icon><Delete /></el-icon> 清空购物车
        </el-button>
      </div>
    </header>

    <div v-loading="loading" class="cart-body">
      <div v-if="items.length" class="cart-layout">
        <!-- 左侧：商品列表 -->
        <div class="cart-main">
          <div class="cart-list fade-up">
            <div class="cart-list-head">
              <el-checkbox :model-value="allSelected" @change="handleSelectAll">全选</el-checkbox>
              <span class="col-product">商品信息</span>
              <span class="col-price">单价</span>
              <span class="col-qty">数量</span>
              <span class="col-subtotal">小计</span>
              <span class="col-op">操作</span>
            </div>

            <div
              v-for="row in items"
              :key="row.id"
              class="cart-row"
              :class="{ invalid: !isSelectable(row), unchecked: !isSelected(row) }"
            >
              <div class="cell-check">
                <el-checkbox
                  :model-value="isSelected(row)"
                  :disabled="!isSelectable(row)"
                  @change="(value) => toggleSelect(row, value)"
                />
              </div>

              <div class="cell-product">
                <div class="thumb">
                  <img v-if="row.productImage" :src="toLandscape43(row.productImage)" :alt="row.productName" />
                  <div v-else class="thumb-placeholder">{{ (row.productName || '商品').slice(0, 2) }}</div>
                </div>
                <div class="product-meta">
                  <div class="product-name" @click="router.push(`/mall/product/${row.productId}`)">
                    {{ row.productName }}
                  </div>
                  <div class="product-tags">
                    <span class="tag-soft">自营</span>
                    <span class="tag-soft gold">包邮</span>
                    <el-tag v-if="row.status !== 1" type="info" size="small">已下架</el-tag>
                    <span v-else class="stock-tip">库存 {{ row.stock }} 件</span>
                  </div>
                  <div v-if="!isSelectable(row)" class="invalid-tip">
                    {{ row.status !== 1 ? '商品已下架，无法结算' : '库存不足，暂不可选' }}
                  </div>
                </div>
              </div>

              <div class="cell-price">¥{{ formatMoney(row.price) }}</div>

              <div class="cell-qty">
                <el-input-number
                  :model-value="row.quantity"
                  :min="1"
                  :max="Math.max(row.stock || 1, 1)"
                  size="small"
                  @change="(value) => handleQuantityChange(row, value)"
                />
              </div>

              <div class="cell-subtotal">¥{{ formatMoney(row.amount) }}</div>

              <div class="cell-op">
                <el-button link type="danger" @click="handleRemove(row)">
                  <el-icon><Delete /></el-icon> 删除
                </el-button>
              </div>
            </div>

            <div class="cart-list-foot">
              <span><el-icon><Van /></el-icon> 满 99 元包邮 · 满 299 元可用券</span>
              <span>共 {{ items.length }} 件商品，已选 {{ selected.length }} 件</span>
            </div>
          </div>

          <!-- 优惠券提示条 -->
          <div class="cart-coupon fade-up fade-up-1">
            <div class="cart-coupon-left">
              <div class="cart-coupon-icon"><el-icon><Ticket /></el-icon></div>
              <div>
                <div class="cart-coupon-title">优惠券</div>
                <div class="cart-coupon-desc">{{ couponHint }}</div>
              </div>
            </div>
            <el-button round size="small" type="danger" plain @click="router.push('/mall/coupons')">
              去领券
            </el-button>
          </div>

          <!-- 服务保障 -->
          <div class="cart-tips fade-up fade-up-2">
            <div class="cart-tip-item">
              <el-icon><CircleCheck /></el-icon>
              <div>
                <div class="cart-tip-title">正品保障</div>
                <div class="cart-tip-desc">平台自营，假一赔十</div>
              </div>
            </div>
            <div class="cart-tip-item">
              <el-icon><RefreshLeft /></el-icon>
              <div>
                <div class="cart-tip-title">7 天无理由</div>
                <div class="cart-tip-desc">签收 7 天内可退换</div>
              </div>
            </div>
            <div class="cart-tip-item">
              <el-icon><Service /></el-icon>
              <div>
                <div class="cart-tip-title">售后无忧</div>
                <div class="cart-tip-desc">AI 导购随时答疑</div>
              </div>
            </div>
          </div>
        </div>

        <!-- 右侧：粘性结算摘要 -->
        <aside class="cart-summary fade-up fade-up-2">
          <div class="summary-title">结算摘要</div>

          <div class="summary-row">
            <span>已选商品</span>
            <b>{{ selected.length }} 件</b>
          </div>
          <div class="summary-row">
            <span>商品合计</span>
            <b>¥{{ formatMoney(totalAmount) }}</b>
          </div>
          <div class="summary-row">
            <span>运费</span>
            <b class="free">免运费</b>
          </div>
          <div class="summary-row">
            <span>优惠</span>
            <b class="muted">结算时选择</b>
          </div>

          <div class="summary-ship">
            <template v-if="freeShippingGap > 0">
              <span>再买 ¥{{ formatMoney(freeShippingGap) }} 即可包邮</span>
              <div class="summary-ship-bar">
                <span :style="{ width: shipPercent + '%' }"></span>
              </div>
            </template>
            <span v-else class="summary-ship-done">
              <el-icon><CircleCheck /></el-icon> 已满足包邮条件
            </span>
          </div>

          <div class="summary-total">
            <span>应付合计</span>
            <b>¥{{ formatMoney(totalAmount) }}</b>
          </div>

          <el-button
            type="danger"
            size="large"
            round
            class="checkout-btn"
            :disabled="!selected.length"
            @click="goCheckout"
          >
            去结算（{{ selected.length }}）
          </el-button>
          <el-button link class="continue-btn" @click="router.push('/mall/home')">
            继续购物 <el-icon><ArrowRight /></el-icon>
          </el-button>

          <div class="summary-tip">
            <el-icon><Lock /></el-icon>
            支付安全加密，请放心购买
          </div>
        </aside>
      </div>

      <!-- 空购物车 -->
      <div v-else-if="!loading" class="cart-empty fade-up">
        <div class="empty-illust">
          <el-icon :size="46"><ShoppingCart /></el-icon>
        </div>
        <div class="empty-title">购物车还是空的</div>
        <div class="empty-desc">去挑几件心仪好物，或者先领张券再逛逛</div>
        <div class="empty-actions">
          <el-button type="danger" round size="large" @click="router.push('/mall/home')">去逛逛</el-button>
          <el-button round size="large" @click="router.push('/mall/coupons')">去领券</el-button>
        </div>
        <div class="empty-note">满 99 元包邮 · 满 299 元可用券</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { clearCart, getCartList, removeCartItem, updateCartQuantity } from '@/api'
import { formatMoney } from '@/utils/format'
import { toLandscape43 } from '@/utils/image'

const router = useRouter()

const items = ref([])
const selected = ref([])
const loading = ref(false)
const allSelected = ref(false)

const FREE_SHIPPING = 99

const isSelectable = (row) => row.status === 1 && row.stock > 0

const totalAmount = computed(() =>
  selected.value.reduce((sum, item) => sum + Number(item.amount), 0)
)

const freeShippingGap = computed(() =>
  Math.max(Number((FREE_SHIPPING - totalAmount.value).toFixed(2)), 0)
)

const shipPercent = computed(() => {
  if (!totalAmount.value) return 0
  return Math.min(Math.round((totalAmount.value / FREE_SHIPPING) * 100), 100)
})

const couponHint = computed(() => {
  if (totalAmount.value >= 299) return '已满足 299 元用券门槛，结算时可选择优惠券'
  if (totalAmount.value > 0) return `再买 ¥${formatMoney(299 - totalAmount.value)} 可用满 299 减券`
  return '先领券再下单，满减更划算'
})

const isSelected = (row) => selected.value.some((item) => item.id === row.id)

const syncAllSelected = () => {
  const selectable = items.value.filter(isSelectable)
  allSelected.value = selectable.length > 0 && selected.value.length === selectable.length
}

const toggleSelect = (row, value) => {
  if (!isSelectable(row)) return
  if (value) {
    if (!isSelected(row)) selected.value = [...selected.value, row]
  } else {
    selected.value = selected.value.filter((item) => item.id !== row.id)
  }
  syncAllSelected()
}

const load = async () => {
  loading.value = true
  try {
    const res = await getCartList()
    items.value = res.data || []
    selected.value = items.value.filter(isSelectable)
    allSelected.value = items.value.length > 0 && selected.value.length === items.value.filter(isSelectable).length
  } finally {
    loading.value = false
  }
}

const handleSelectionChange = (rows) => {
  selected.value = rows
  const selectable = items.value.filter(isSelectable)
  allSelected.value = selectable.length > 0 && rows.length === selectable.length
}

const handleSelectAll = (value) => {
  allSelected.value = value
  if (value) {
    selected.value = items.value.filter(isSelectable)
  } else {
    selected.value = []
  }
}

const handleQuantityChange = async (row, value) => {
  if (!value) return
  await updateCartQuantity(row.id, value)
  load()
}

const handleRemove = async (row) => {
  await removeCartItem(row.id)
  ElMessage.success('已移出购物车')
  load()
}

const handleClear = async () => {
  await ElMessageBox.confirm('确定清空购物车吗？', '提示', { type: 'warning' })
  await clearCart()
  ElMessage.success('购物车已清空')
  load()
}

const goCheckout = () => {
  if (!selected.value.length) {
    ElMessage.warning('请先勾选商品')
    return
  }
  const cartIds = selected.value.map((item) => item.id).join(',')
  router.push({ path: '/mall/checkout', query: { cartIds } })
}

onMounted(load)
</script>

<style scoped>
/* ============ 页头 ============ */
.cart-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 18px 22px;
  margin-bottom: 18px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.cart-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 800;
  color: var(--mall-text-strong);
}

.cart-title .el-icon {
  color: var(--mall-brand);
}

.cart-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 24px;
  height: 24px;
  padding: 0 8px;
  border-radius: 999px;
  background: #fff1f0;
  color: var(--mall-brand);
  font-size: 13px;
  font-weight: 700;
}

.cart-sub {
  margin: 0;
  font-size: 13px;
  color: var(--mall-sub-text);
}

/* ============ 布局 ============ */
.cart-body {
  min-height: 320px;
}

.cart-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 18px;
  align-items: start;
}

.cart-list {
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
  overflow: hidden;
}

.cart-list-head,
.cart-row {
  display: grid;
  grid-template-columns: 76px minmax(300px, 1fr) 100px 150px 110px 80px;
  align-items: center;
  gap: 8px;
  padding: 0 18px;
}

.cart-list-head {
  height: 46px;
  font-size: 13px;
  font-weight: 600;
  color: #51606f;
  background: #f8fafd;
  border-bottom: 1px solid var(--mall-border);
}

.cart-list-head :deep(.el-checkbox__label) {
  font-weight: 600;
  color: #51606f;
}

.col-price,
.col-qty,
.col-subtotal,
.col-op {
  text-align: center;
}

.cart-row {
  padding-top: 16px;
  padding-bottom: 16px;
  border-bottom: 1px solid #f0f3f8;
  transition: background 0.18s ease;
}

.cart-row:hover {
  background: #fcfdff;
}

.cart-row.unchecked {
  background: #fff;
}

.cart-row.invalid {
  opacity: 0.7;
}

.cell-check {
  display: flex;
  justify-content: flex-start;
}

.cell-product {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.thumb {
  width: 112px;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-sm);
  overflow: hidden;
  background: linear-gradient(135deg, #fff1ec, #ffe0d8);
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.thumb-placeholder {
  font-size: 20px;
  color: #d97757;
  font-weight: 800;
  letter-spacing: 1px;
}

.product-meta {
  min-width: 0;
}

.product-name {
  font-size: 14px;
  color: var(--mall-text-strong);
  font-weight: 600;
  cursor: pointer;
  margin-bottom: 7px;
  transition: color 0.18s ease;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-name:hover {
  color: var(--mall-brand);
}

.product-tags {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.stock-tip {
  font-size: 12px;
  color: var(--mall-muted);
}

.invalid-tip {
  margin-top: 6px;
  font-size: 11px;
  color: var(--mall-brand);
}

.cell-price {
  text-align: center;
  font-size: 14px;
  color: var(--mall-sub-text);
  font-weight: 600;
}

.cell-qty {
  display: flex;
  justify-content: center;
}

.cell-qty :deep(.el-input-number) {
  width: 120px;
}

.cell-subtotal {
  text-align: center;
  font-size: 16px;
  font-weight: 800;
  color: var(--mall-brand);
}

.cell-op {
  text-align: center;
}

.cart-list-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 14px 18px;
  font-size: 12px;
  color: var(--mall-muted);
}

.cart-list-foot span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

/* ============ 优惠券提示 ============ */
.cart-coupon {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-top: 14px;
  padding: 14px 18px;
  border-radius: var(--radius);
  background: linear-gradient(120deg, #fff8f0, #fff1ec);
  border: 1px solid #ffe0d8;
}

.cart-coupon-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.cart-coupon-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: var(--grad-brand);
  box-shadow: 0 6px 14px rgba(255, 77, 79, 0.24);
  flex-shrink: 0;
}

.cart-coupon-title {
  font-size: 13px;
  font-weight: 700;
  color: var(--mall-text-strong);
  margin-bottom: 3px;
}

.cart-coupon-desc {
  font-size: 12px;
  color: #a0644f;
}

/* ============ 服务保障 ============ */
.cart-tips {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  margin-top: 14px;
}

.cart-tip-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
}

.cart-tip-item .el-icon {
  font-size: 20px;
  color: var(--mall-brand);
}

.cart-tip-title {
  font-size: 13px;
  font-weight: 700;
  color: var(--mall-text);
  margin-bottom: 2px;
}

.cart-tip-desc {
  font-size: 11px;
  color: var(--mall-muted);
}

/* ============ 结算摘要 ============ */
.cart-summary {
  position: sticky;
  top: 20px;
  padding: 20px;
  background: #fff;
  border: 1px solid #ffe0d8;
  border-radius: var(--radius-lg);
  box-shadow: 0 12px 28px rgba(255, 77, 79, 0.1);
}

.summary-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 700;
  color: var(--mall-text-strong);
  margin-bottom: 16px;
}

.summary-title::before {
  content: '';
  width: 4px;
  height: 16px;
  border-radius: 4px;
  background: var(--grad-brand);
}

.summary-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  color: var(--mall-sub-text);
  padding: 7px 0;
}

.summary-row b {
  font-weight: 600;
  color: var(--mall-text);
}

.summary-row b.free {
  color: #389e0d;
}

.summary-row b.muted {
  font-weight: 500;
  color: var(--mall-muted);
}

.summary-ship {
  margin: 8px 0 4px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #fff8f0;
  border: 1px dashed #ffd8c2;
  font-size: 11px;
  color: #c07a3e;
}

.summary-ship-bar {
  height: 5px;
  margin-top: 8px;
  border-radius: 999px;
  background: #ffe9d8;
  overflow: hidden;
}

.summary-ship-bar span {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: var(--grad-gold);
  transition: width 0.3s ease;
}

.summary-ship-done {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #389e0d;
  font-weight: 600;
}

.summary-total {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin: 12px 0 16px;
  padding-top: 14px;
  border-top: 1px dashed var(--mall-border);
  font-size: 13px;
  color: var(--mall-text);
}

.summary-total b {
  font-size: 28px;
  font-weight: 800;
  color: var(--mall-brand);
  line-height: 1;
}

.checkout-btn {
  width: 100%;
  height: 46px;
  font-size: 16px;
  font-weight: 600;
  box-shadow: var(--shadow-brand);
}

.continue-btn {
  width: 100%;
  margin: 10px 0 0;
  color: var(--mall-sub-text);
}

.continue-btn:hover {
  color: var(--mall-brand);
}

.summary-tip {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  margin-top: 12px;
  font-size: 11px;
  color: var(--mall-muted);
}

/* ============ 空状态 ============ */
.cart-empty {
  background: #fff;
  border-radius: var(--radius-lg);
  border: 1px solid var(--mall-border);
  box-shadow: var(--shadow-sm);
  padding: 60px 20px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.empty-illust {
  width: 110px;
  height: 110px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #ff8f7a;
  background: radial-gradient(circle at 30% 25%, #fff1ec, #ffe0d8);
  box-shadow: inset 0 0 0 1px #ffe0d8;
  margin-bottom: 16px;
}

.empty-title {
  font-size: 18px;
  font-weight: 700;
  color: var(--mall-text-strong);
  margin-bottom: 6px;
}

.empty-desc {
  font-size: 13px;
  color: var(--mall-sub-text);
  margin-bottom: 20px;
}

.empty-actions {
  display: flex;
  gap: 12px;
  margin-bottom: 18px;
}

.empty-note {
  font-size: 12px;
  color: var(--mall-muted);
}

@media (max-width: 1080px) {
  .cart-layout {
    grid-template-columns: 1fr;
  }
  .cart-summary {
    position: static;
  }
}

@media (max-width: 900px) {
  .cart-header {
    flex-direction: column;
    align-items: flex-start;
  }
  .cart-list-head {
    display: none;
  }
  .cart-row {
    grid-template-columns: 32px 1fr;
    grid-template-areas:
      'check product'
      'check price'
      'check qty'
      'check subtotal'
      'check op';
    row-gap: 10px;
    padding: 16px 14px;
  }
  .cell-check {
    grid-area: check;
    align-self: start;
    padding-top: 4px;
  }
  .cell-product {
    grid-area: product;
  }
  .cell-price {
    grid-area: price;
    text-align: left;
  }
  .cell-qty {
    grid-area: qty;
    justify-content: flex-start;
  }
  .cell-subtotal {
    grid-area: subtotal;
    text-align: left;
  }
  .cell-op {
    grid-area: op;
    text-align: left;
  }
  .cart-tips {
    grid-template-columns: 1fr;
  }
  .cart-coupon {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
