<template>
  <div class="checkout-page" v-loading="loading">
    <!-- 确认订单页头 -->
    <section class="checkout-hero fade-up">
      <span class="hero-glow"></span>
      <div class="hero-main">
        <div class="hero-tag"><el-icon><Checked /></el-icon> 确认订单</div>
        <h1>核对信息，安心下单</h1>
        <p>确认收货地址与优惠券后提交订单</p>
      </div>
      <div class="hero-steps">
        <div class="step" :class="{ active: checkoutStep >= 1 }"><i>1</i> 确认地址</div>
        <span class="step-line"></span>
        <div class="step" :class="{ active: checkoutStep >= 2 }"><i>2</i> 支付方式</div>
        <span class="step-line"></span>
        <div class="step" :class="{ active: checkoutStep >= 3 }"><i>3</i> 提交订单</div>
      </div>
    </section>

    <div class="checkout-layout">
      <div class="checkout-main">
        <div class="block mall-card">
          <div class="block-head">
            <span class="block-title"><i class="bar"></i>收货地址</span>
            <el-button link type="danger" @click="openAddressDialog">
              <el-icon><Plus /></el-icon> 新增收货地址
            </el-button>
          </div>
          <div v-if="addresses.length" class="address-grid">
            <div
              v-for="addr in addresses"
              :key="addr.id"
              class="address-card"
              :class="{ active: addressId === addr.id }"
              @click="addressId = addr.id"
            >
              <div class="addr-icon"><el-icon><Location /></el-icon></div>
              <div class="addr-body">
                <div class="addr-top">
                  <span class="receiver">{{ addr.receiver }}</span>
                  <span class="phone">{{ addr.phone }}</span>
                  <el-tag v-if="addr.isDefault === 1" size="small" effect="plain">默认</el-tag>
                </div>
                <div class="addr-detail">{{ fullAddress(addr) }}</div>
              </div>
              <el-icon v-if="addressId === addr.id" class="addr-check"><CircleCheckFilled /></el-icon>
            </div>
          </div>
          <el-empty v-else description="还没有收货地址，请先新增" :image-size="80" />
        </div>

        <div class="block mall-card">
          <div class="block-head">
            <span class="block-title"><i class="bar"></i>商品清单</span>
            <span class="block-sub">共 {{ items.length }} 件</span>
          </div>
          <div v-for="item in items" :key="item.productId" class="goods-line">
            <div class="checkout-thumb">
              <img v-if="item.productImage" :src="toLandscape43(item.productImage)" :alt="item.productName" />
              <div v-else class="checkout-thumb-placeholder">{{ item.productName.slice(0, 2) }}</div>
            </div>
            <div class="goods-meta">
              <div class="goods-name">{{ item.productName }}</div>
              <div class="goods-price">¥{{ formatMoney(item.price) }} × {{ item.quantity }}</div>
            </div>
            <div class="goods-amount">¥{{ formatMoney(item.amount) }}</div>
          </div>
        </div>

        <div class="block mall-card">
          <div class="block-head">
            <span class="block-title"><i class="bar"></i>支付方式</span>
            <span class="block-sub">演示环境，仅模拟支付流程</span>
          </div>
          <el-radio-group v-model="paymentMethod" class="checkout-pay-group">
            <el-radio label="alipay" class="checkout-pay-item">
              <div class="checkout-pay-inner">
                <span class="checkout-pay-icon pay-alipay"><el-icon><Wallet /></el-icon></span>
                <div class="checkout-pay-text">
                  <b>支付宝</b>
                  <span>推荐使用，安全快捷</span>
                </div>
              </div>
            </el-radio>
            <el-radio label="wechat" class="checkout-pay-item">
              <div class="checkout-pay-inner">
                <span class="checkout-pay-icon pay-wechat"><el-icon><ChatDotRound /></el-icon></span>
                <div class="checkout-pay-text">
                  <b>微信支付</b>
                  <span>扫码即可完成支付</span>
                </div>
              </div>
            </el-radio>
            <el-radio label="balance" class="checkout-pay-item">
              <div class="checkout-pay-inner">
                <span class="checkout-pay-icon pay-balance"><el-icon><CreditCard /></el-icon></span>
                <div class="checkout-pay-text">
                  <b>余额支付</b>
                  <span>使用账户余额扣款</span>
                </div>
              </div>
            </el-radio>
          </el-radio-group>
          <div class="checkout-pay-tip">
            <el-icon><Lock /></el-icon> 支付信息由平台加密保护，请放心支付
          </div>
        </div>

        <div class="block mall-card">
          <div class="block-head">
            <span class="block-title"><i class="bar"></i>优惠券</span>
            <span class="block-sub">优惠券作用于金额最高的一件商品</span>
          </div>
          <el-select
            v-model="couponId"
            placeholder="不使用优惠券"
            clearable
            style="width: 100%"
            @change="refreshSummary"
          >
            <el-option
              v-for="coupon in coupons"
              :key="coupon.id"
              :label="`${coupon.couponName}（满 ${formatMoney(coupon.threshold)} 减 ${formatMoney(coupon.amount)}）`"
              :value="coupon.couponId"
            />
          </el-select>
        </div>

        <div class="block mall-card">
          <div class="block-head">
            <span class="block-title"><i class="bar"></i>订单备注</span>
          </div>
          <el-input v-model="remark" type="textarea" :rows="2" maxlength="100" show-word-limit placeholder="选填，如：工作日送货" />
        </div>
      </div>

      <!-- 右侧吸附摘要 -->
      <aside class="checkout-aside">
        <div class="summary-card mall-card">
          <div class="summary-title">金额明细</div>

          <div v-if="selectedAddress" class="checkout-summary-addr">
            <el-icon><Location /></el-icon>
            <div class="checkout-summary-addr-body">
              <div class="name">
                {{ selectedAddress.receiver }}
                <span>{{ selectedAddress.phone }}</span>
              </div>
              <div class="detail">{{ fullAddress(selectedAddress) }}</div>
            </div>
          </div>

          <div class="summary-goods">
            <span>商品件数</span>
            <span>{{ items.length }} 件</span>
          </div>
          <div class="summary-line">
            <span>商品金额</span>
            <span>¥{{ formatMoney(totalAmount) }}</span>
          </div>
          <div class="summary-line">
            <span>运费</span>
            <span class="checkout-free-ship">包邮 ¥0.00</span>
          </div>
          <div class="summary-line discount">
            <span><el-icon><Ticket /></el-icon> 优惠券抵扣</span>
            <span>-¥{{ formatMoney(discountAmount) }}</span>
          </div>
          <div class="summary-line">
            <span>支付方式</span>
            <span>{{ paymentLabel }}</span>
          </div>
          <div class="summary-divider"></div>
          <div class="summary-line final">
            <span>应付总额</span>
            <span class="pay-amount">¥{{ formatMoney(finalPayAmount) }}</span>
          </div>
          <el-button type="danger" size="large" round class="submit-btn" :loading="submitting" @click="handleSubmit">
            提交订单 · ¥{{ formatMoney(finalPayAmount) }}
          </el-button>
          <div class="summary-note">
            <el-icon><Lock /></el-icon> 安全支付 · 演示环境模拟
          </div>
        </div>
      </aside>
    </div>

    <el-dialog v-model="addressVisible" title="新增收货地址" width="460px">
      <el-form :model="addressForm" label-width="80px">
        <el-form-item label="收货人">
          <el-input v-model="addressForm.receiver" placeholder="请输入收货人姓名" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="addressForm.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="省 / 市">
          <div class="region-row">
            <el-input v-model="addressForm.province" placeholder="省" />
            <el-input v-model="addressForm.city" placeholder="市" />
            <el-input v-model="addressForm.district" placeholder="区 / 县" />
          </div>
        </el-form-item>
        <el-form-item label="详细地址">
          <el-input v-model="addressForm.detail" type="textarea" :rows="2" placeholder="街道、门牌号、楼层等" />
        </el-form-item>
        <el-form-item label="设为默认">
          <el-switch v-model="addressForm.isDefault" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addressVisible = false">取消</el-button>
        <el-button type="danger" @click="handleSaveAddress">保存并使用</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  createMallOrder,
  getAddressList,
  getCartList,
  getMallProductDetail,
  getUsableCoupons,
  saveAddress
} from '@/api'
import { formatMoney } from '@/utils/format'
import { toLandscape43 } from '@/utils/image'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const submitting = ref(false)
const items = ref([])
const addresses = ref([])
const coupons = ref([])
const addressId = ref(null)
const couponId = ref(null)
const remark = ref('')
const addressVisible = ref(false)
const addressForm = reactive({
  receiver: '',
  phone: '',
  province: '',
  city: '',
  district: '',
  detail: '',
  isDefault: 0
})

const cartIds = computed(() => {
  const raw = route.query.cartIds
  return raw ? String(raw).split(',').filter(Boolean) : []
})

const isCartMode = computed(() => cartIds.value.length > 0)

const totalAmount = computed(() =>
  items.value.reduce((sum, item) => sum + Number(item.amount), 0)
)

const selectedCoupon = computed(
  () => coupons.value.find((c) => c.couponId === couponId.value) || null
)

const discountAmount = computed(() => {
  if (!selectedCoupon.value) return 0
  const maxLineAmount = Math.max(...items.value.map((item) => Number(item.amount)), 0)
  return Math.min(Number(selectedCoupon.value.amount), maxLineAmount)
})

const payAmount = computed(() => Math.max(totalAmount.value - discountAmount.value, 0))

// 支付方式（仅前端展示，提交仍走原有下单接口）
const paymentMethod = ref('alipay')

const paymentLabel = computed(
  () => ({ alipay: '支付宝', wechat: '微信支付', balance: '余额支付' }[paymentMethod.value] || '未选择')
)

// 三步进度：确认地址 → 支付方式 → 提交订单
const checkoutStep = computed(() => {
  if (!addressId.value) return 1
  return submitting.value ? 3 : 2
})

const selectedAddress = computed(
  () => addresses.value.find((a) => a.id === addressId.value) || null
)

// 演示环境全场包邮，运费不计入应付金额
const freight = computed(() => 0)

const finalPayAmount = computed(() => payAmount.value + freight.value)

const fullAddress = (addr) =>
  `${addr.province || ''}${addr.city || ''}${addr.district || ''}${addr.detail || ''}`

const loadAddresses = async () => {
  const res = await getAddressList()
  addresses.value = res.data || []
  const defaultAddr = addresses.value.find((a) => a.isDefault === 1) || addresses.value[0]
  addressId.value = defaultAddr ? defaultAddr.id : null
}

const loadItems = async () => {
  if (isCartMode.value) {
    const res = await getCartList()
    const all = res.data || []
    items.value = all
      .filter((item) => cartIds.value.includes(String(item.id)))
      .map((item) => ({
        productId: item.productId,
        productName: item.productName,
        productImage: item.productImage,
        price: item.price,
        quantity: item.quantity,
        amount: item.amount,
        status: item.status
      }))
  } else {
    const productId = route.query.productId
    const quantity = Number(route.query.quantity || 1)
    if (!productId) {
      ElMessage.warning('缺少商品信息')
      router.replace('/mall/cart')
      return
    }
    const res = await getMallProductDetail(productId)
    const product = res.data
    items.value = [
      {
        productId: product.id,
        productName: product.name,
        productImage: product.cover,
        price: product.price,
        quantity,
        amount: Number(product.price) * quantity,
        status: product.status
      }
    ]
  }
  const offline = items.value.find((item) => item.status !== 1)
  if (offline) {
    ElMessage.warning(`商品「${offline.productName}」已下架，请返回购物车调整`)
  }
}

const loadCoupons = async () => {
  try {
    const res = await getUsableCoupons(totalAmount.value)
    coupons.value = res.data || []
  } catch (e) {
    coupons.value = []
  }
}

const refreshSummary = () => {
  // 金额变化后重新拉取可用券，已选券不在列表内则清空
  loadCoupons().then(() => {
    if (couponId.value && !coupons.value.some((c) => c.couponId === couponId.value)) {
      couponId.value = null
    }
  })
}

const openAddressDialog = () => {
  Object.assign(addressForm, {
    receiver: '',
    phone: '',
    province: '',
    city: '',
    district: '',
    detail: '',
    isDefault: addresses.value.length === 0 ? 1 : 0
  })
  addressVisible.value = true
}

const handleSaveAddress = async () => {
  if (!addressForm.receiver || !addressForm.phone || !addressForm.detail) {
    ElMessage.warning('请填写收货人、手机号与详细地址')
    return
  }
  const previousAddressIds = new Set(addresses.value.map((addr) => addr.id))
  await saveAddress({ ...addressForm })
  ElMessage.success('地址已保存')
  addressVisible.value = false
  await loadAddresses()
  const savedAddress = addresses.value.find((addr) => !previousAddressIds.has(addr.id))
  if (savedAddress) {
    addressId.value = savedAddress.id
  }
}

const handleSubmit = async () => {
  if (!addressId.value) {
    ElMessage.warning('请选择收货地址')
    return
  }
  if (items.value.some((item) => item.status !== 1)) {
    ElMessage.warning('存在已下架商品，请调整后下单')
    return
  }
  submitting.value = true
  try {
    const payload = {
      addressId: addressId.value,
      couponId: couponId.value || null,
      remark: remark.value
    }
    if (isCartMode.value) {
      payload.cartIds = cartIds.value.map((id) => Number(id))
    } else {
      payload.productId = items.value[0].productId
      payload.quantity = items.value[0].quantity
    }
    await createMallOrder(payload)
    ElMessage.success('下单成功，请尽快支付')
    router.push('/mall/orders')
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    await loadItems()
    await loadAddresses()
    await loadCoupons()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
/* ============ 页头 ============ */
.checkout-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 26px 34px;
  border-radius: var(--radius-lg);
  background: var(--grad-brand-deep);
  color: #fff;
  overflow: hidden;
  box-shadow: 0 16px 36px rgba(122, 30, 51, 0.26);
  margin-bottom: 20px;
}

.hero-glow {
  position: absolute;
  width: 300px;
  height: 300px;
  border-radius: 50%;
  right: 24%;
  top: -160px;
  background: rgba(255, 190, 130, 0.42);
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
}

.hero-main h1 {
  margin: 0 0 8px;
  font-size: 26px;
  font-weight: 800;
}

.hero-main p {
  margin: 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.8);
}

.hero-steps {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.step {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.6);
}

.step i {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-style: normal;
  font-size: 11px;
  font-weight: 700;
  background: rgba(255, 255, 255, 0.18);
  color: #fff;
}

.step.active {
  color: #fff;
  font-weight: 600;
}

.step.active i {
  background: #fff;
  color: var(--mall-brand);
}

.step-line {
  width: 26px;
  height: 1px;
  background: rgba(255, 255, 255, 0.3);
}

/* ============ 布局 ============ */
.checkout-layout {
  display: flex;
  align-items: flex-start;
  gap: 18px;
}

.checkout-main {
  flex: 1;
  min-width: 0;
}

.checkout-aside {
  width: 320px;
  flex-shrink: 0;
  position: sticky;
  top: 92px;
}

.block {
  margin-bottom: 16px;
}

.block-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.block-title {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  font-size: 16px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.block-title .bar {
  width: 4px;
  height: 16px;
  border-radius: 4px;
  background: var(--grad-brand);
}

.block-sub {
  font-size: 12px;
  color: var(--mall-muted);
}

/* ============ 地址卡 ============ */
.address-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 12px;
}

.address-card {
  position: relative;
  display: flex;
  gap: 12px;
  align-items: flex-start;
  border: 1.5px solid var(--mall-border);
  border-radius: var(--radius-sm);
  padding: 14px 16px;
  cursor: pointer;
  transition: all 0.2s;
  background: #fff;
}

.address-card:hover {
  border-color: #ffb3a7;
}

.address-card.active {
  border-color: var(--mall-brand);
  background: #fff7f5;
  box-shadow: 0 8px 20px rgba(255, 77, 79, 0.12);
}

.addr-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: #fff1f0;
  color: var(--mall-brand);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.addr-body {
  flex: 1;
  min-width: 0;
}

.addr-top {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.receiver {
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.phone {
  font-size: 13px;
  color: var(--mall-sub-text);
}

.addr-detail {
  font-size: 13px;
  color: #4b5563;
  line-height: 1.6;
}

.addr-check {
  position: absolute;
  right: 12px;
  top: 12px;
  color: var(--mall-brand);
  font-size: 18px;
}

/* ============ 商品行 ============ */
.goods-line {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 0;
  border-bottom: 1px dashed var(--mall-border);
}

.goods-line:last-child {
  border-bottom: none;
}

.checkout-thumb {
  width: 132px;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-sm);
  overflow: hidden;
  background: #f7f8fa;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 16px rgba(31, 45, 61, 0.08);
}

.checkout-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.checkout-thumb-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  color: #fff;
  font-weight: 800;
  letter-spacing: 1px;
  background: var(--grad-brand);
}

.goods-meta {
  flex: 1;
  min-width: 0;
}

.goods-name {
  font-size: 14px;
  color: var(--mall-text-strong);
  font-weight: 600;
}

.goods-price {
  font-size: 12px;
  color: var(--mall-muted);
  margin-top: 5px;
}

.goods-amount {
  font-size: 16px;
  font-weight: 800;
  color: var(--mall-brand);
}

/* ============ 摘要卡 ============ */
.summary-card {
  padding: 22px;
}

.summary-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--mall-text-strong);
  margin-bottom: 16px;
  padding-bottom: 14px;
  border-bottom: 1px dashed var(--mall-border);
}

.summary-goods,
.summary-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  color: var(--mall-sub-text);
  margin-bottom: 12px;
}

.summary-line span:first-child {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.summary-line.discount {
  color: var(--mall-brand);
}

.summary-divider {
  border-top: 1px dashed var(--mall-border);
  margin: 14px 0;
}

.summary-line.final {
  font-size: 14px;
  color: var(--mall-text-strong);
  font-weight: 600;
  margin-bottom: 18px;
}

.pay-amount {
  font-size: 26px;
  color: var(--mall-brand);
  font-weight: 800;
  line-height: 1;
}

.submit-btn {
  width: 100%;
  height: 48px;
  font-size: 16px;
  font-weight: 700;
}

.summary-note {
  margin-top: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  font-size: 11px;
  color: var(--mall-muted);
}

/* ============ 支付方式 ============ */
.checkout-pay-group {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  width: 100%;
}

.checkout-pay-group :deep(.el-radio) {
  width: 100%;
  height: auto;
  margin-right: 0;
  padding: 14px;
  align-items: flex-start;
  border: 1.5px solid var(--mall-border);
  border-radius: var(--radius-sm);
  background: #fff;
  transition: all 0.2s ease;
}

.checkout-pay-group :deep(.el-radio:hover) {
  border-color: #ffb3a7;
}

.checkout-pay-group :deep(.el-radio.is-checked) {
  border-color: var(--mall-brand);
  background: #fff7f5;
  box-shadow: 0 8px 20px rgba(255, 77, 79, 0.12);
}

.checkout-pay-group :deep(.el-radio__label) {
  width: 100%;
  padding-left: 8px;
}

.checkout-pay-inner {
  display: flex;
  align-items: center;
  gap: 10px;
}

.checkout-pay-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 18px;
  flex-shrink: 0;
}

.pay-alipay { background: linear-gradient(135deg, #4aa8ff, #1677ff); }
.pay-wechat { background: linear-gradient(135deg, #4ade80, #16a34a); }
.pay-balance { background: var(--grad-gold); }

.checkout-pay-text {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.checkout-pay-text b {
  font-size: 14px;
  color: var(--mall-text-strong);
}

.checkout-pay-text span {
  font-size: 11px;
  color: var(--mall-muted);
}

.checkout-pay-tip {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 12px;
  font-size: 12px;
  color: var(--mall-muted);
}

/* ============ 摘要中的地址 ============ */
.checkout-summary-addr {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 12px 14px;
  margin-bottom: 16px;
  border-radius: var(--radius-sm);
  background: #fff7f5;
  border: 1px dashed #ffc9c2;
  color: var(--mall-brand);
}

.checkout-summary-addr .el-icon {
  margin-top: 2px;
  flex-shrink: 0;
}

.checkout-summary-addr-body {
  min-width: 0;
}

.checkout-summary-addr-body .name {
  font-size: 13px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.checkout-summary-addr-body .name span {
  margin-left: 8px;
  font-weight: 400;
  color: var(--mall-sub-text);
}

.checkout-summary-addr-body .detail {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
  color: #4b5563;
  word-break: break-all;
}

.checkout-free-ship {
  color: #389e0d;
  font-weight: 600;
}

.region-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

@media (max-width: 1080px) {
  .checkout-layout {
    flex-direction: column;
  }
  .checkout-aside {
    width: 100%;
    position: static;
  }
}

@media (max-width: 900px) {
  .checkout-hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px;
  }
  .hero-steps {
    display: none;
  }
  .checkout-pay-group {
    grid-template-columns: 1fr;
  }
}
</style>
