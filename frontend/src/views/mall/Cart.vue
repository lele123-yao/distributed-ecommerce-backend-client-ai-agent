<template>
  <div class="cart-page">
    <!-- 购物车页头 -->
    <section class="cart-hero fade-up">
      <span class="hero-glow"></span>
      <div class="hero-main">
        <div class="hero-tag"><el-icon><ShoppingCart /></el-icon> 我的购物车</div>
        <h1>挑好的好物，都在这里</h1>
        <p>共 {{ items.length }} 件商品，勾选后即可去结算</p>
        <div class="hero-stats">
          <div class="hero-stat"><b>{{ items.length }}</b><span>件商品</span></div>
          <div class="hero-divider"></div>
          <div class="hero-stat"><b>{{ selected.length }}</b><span>件已选</span></div>
          <div class="hero-divider"></div>
          <div class="hero-stat"><b>¥{{ formatMoney(totalAmount) }}</b><span>已选合计</span></div>
        </div>
      </div>
      <div class="hero-actions">
        <el-button v-if="items.length" round @click="handleClear">
          <el-icon><Delete /></el-icon> 清空购物车
        </el-button>
      </div>
    </section>

    <div v-loading="loading" class="cart-body">
      <template v-if="items.length">
        <div class="table-card">
          <el-table :data="items" @selection-change="handleSelectionChange" row-key="id" class="cart-table">
            <el-table-column type="selection" width="52" :selectable="isSelectable" />
            <el-table-column label="商品" min-width="320">
              <template #default="{ row }">
                <div class="product-cell">
                  <div class="thumb">
                    <img v-if="row.productImage" :src="row.productImage" :alt="row.productName" />
                    <div v-else class="thumb-placeholder">{{ row.productName.slice(0, 2) }}</div>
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
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="单价" width="110">
              <template #default="{ row }">
                <span class="price">¥{{ formatMoney(row.price) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="数量" width="150">
              <template #default="{ row }">
                <el-input-number
                  :model-value="row.quantity"
                  :min="1"
                  :max="Math.max(row.stock || 1, 1)"
                  size="small"
                  @change="(value) => handleQuantityChange(row, value)"
                />
              </template>
            </el-table-column>
            <el-table-column label="小计" width="130">
              <template #default="{ row }">
                <span class="subtotal">¥{{ formatMoney(row.amount) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90">
              <template #default="{ row }">
                <el-button link type="danger" @click="handleRemove(row)">
                  <el-icon><Delete /></el-icon> 删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="cart-bar">
          <div class="bar-left">
            <el-checkbox v-model="allSelected" @change="handleSelectAll">全选</el-checkbox>
            <span class="selected-count">已选 {{ selected.length }} 件</span>
            <span class="promo-hint"><el-icon><Ticket /></el-icon> 满 99 元包邮 · 满 299 元可用券</span>
          </div>
          <div class="bar-right">
            <div class="total">
              <span class="total-label">合计（不含运费）</span>
              <span class="total-amount">¥{{ formatMoney(totalAmount) }}</span>
            </div>
            <el-button type="danger" size="large" round :disabled="!selected.length" @click="goCheckout">
              去结算（{{ selected.length }}）
            </el-button>
          </div>
        </div>
      </template>

      <div v-else class="cart-empty">
        <div class="empty-illust">
          <el-icon :size="46"><ShoppingCart /></el-icon>
        </div>
        <el-empty description="购物车还是空的，去挑几件心仪好物吧">
          <el-button type="danger" round @click="router.push('/mall/home')">去逛逛</el-button>
        </el-empty>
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

const router = useRouter()

const items = ref([])
const selected = ref([])
const loading = ref(false)
const allSelected = ref(false)

const isSelectable = (row) => row.status === 1 && row.stock > 0

const totalAmount = computed(() =>
  selected.value.reduce((sum, item) => sum + Number(item.amount), 0)
)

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
.cart-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 28px 34px;
  border-radius: var(--radius-lg);
  background: var(--grad-brand-deep);
  color: #fff;
  overflow: hidden;
  box-shadow: 0 16px 36px rgba(122, 30, 51, 0.28);
  margin-bottom: 20px;
}

.hero-glow {
  position: absolute;
  width: 320px;
  height: 320px;
  border-radius: 50%;
  right: 22%;
  top: -160px;
  background: rgba(255, 190, 130, 0.45);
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
  margin-bottom: 12px;
  backdrop-filter: blur(6px);
}

.hero-main h1 {
  margin: 0 0 8px;
  font-size: 26px;
  font-weight: 800;
}

.hero-main p {
  margin: 0 0 16px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.8);
}

.hero-stats {
  display: flex;
  align-items: center;
  gap: 18px;
}

.hero-stat {
  display: flex;
  align-items: baseline;
  gap: 5px;
}

.hero-stat b {
  font-size: 22px;
  font-weight: 800;
}

.hero-stat span {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.72);
}

.hero-divider {
  width: 1px;
  height: 20px;
  background: rgba(255, 255, 255, 0.26);
}

.hero-actions {
  position: relative;
  z-index: 2;
}

.hero-actions :deep(.el-button) {
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.28);
  color: #fff;
}

.hero-actions :deep(.el-button:hover) {
  background: rgba(255, 255, 255, 0.24);
  color: #fff;
}

/* ============ 主体 ============ */
.cart-body {
  min-height: 320px;
}

.table-card {
  background: #fff;
  border-radius: var(--radius);
  padding: 12px 18px 4px;
  box-shadow: var(--shadow-sm);
  border: 1px solid var(--mall-border);
}

.cart-table {
  width: 100%;
}

.cart-table :deep(.el-table__row) {
  vertical-align: middle;
}

.cart-table :deep(td.el-table__cell) {
  padding: 14px 0;
}

.product-cell {
  display: flex;
  align-items: center;
  gap: 14px;
}

.thumb {
  width: 72px;
  height: 72px;
  border-radius: var(--radius-sm);
  overflow: hidden;
  background: #f7f8fa;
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
  font-size: 16px;
  color: #ccd4df;
  font-weight: 700;
}

.product-name {
  font-size: 14px;
  color: var(--mall-text-strong);
  font-weight: 600;
  cursor: pointer;
  margin-bottom: 7px;
  transition: color 0.18s ease;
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

.price {
  color: var(--mall-sub-text);
  font-weight: 600;
}

.subtotal {
  color: var(--mall-brand);
  font-weight: 800;
  font-size: 16px;
}

/* ============ 结算栏 ============ */
.cart-bar {
  position: sticky;
  bottom: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  margin-top: 18px;
  padding: 16px 22px;
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(10px);
  border: 1px solid #ffe0d8;
  border-radius: var(--radius);
  box-shadow: 0 12px 28px rgba(255, 77, 79, 0.12);
  z-index: 5;
  flex-wrap: wrap;
}

.bar-left {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
}

.selected-count {
  font-size: 13px;
  color: var(--mall-sub-text);
}

.promo-hint {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: #d48806;
  background: #fffbe6;
  border: 1px solid #ffe58f;
  padding: 4px 10px;
  border-radius: 999px;
}

.bar-right {
  display: flex;
  align-items: center;
  gap: 20px;
}

.total {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
}

.total-label {
  font-size: 11px;
  color: var(--mall-muted);
}

.total-amount {
  font-size: 26px;
  font-weight: 800;
  color: var(--mall-brand);
  line-height: 1.2;
}

/* ============ 空状态 ============ */
.cart-empty {
  background: #fff;
  border-radius: var(--radius);
  border: 1px solid var(--mall-border);
  box-shadow: var(--shadow-sm);
  padding: 40px 20px;
  display: flex;
  flex-direction: column;
  align-items: center;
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
  margin-bottom: 4px;
}

@media (max-width: 900px) {
  .cart-hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px;
  }
  .bar-right {
    width: 100%;
    justify-content: space-between;
  }
}
</style>
