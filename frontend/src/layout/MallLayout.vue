<template>
  <div class="mall-shell">
    <!-- 顶部公告条 -->
    <div class="announce">
      <div class="announce-inner">
        <div class="announce-left">
          <el-icon><BellFilled /></el-icon>
          <span class="announce-msg">{{ announceText }}</span>
        </div>
        <div class="announce-right">
          <span>正品保障</span>
          <i class="sep"></i>
          <span>极速发货</span>
          <i class="sep"></i>
          <span>7 天无理由退换</span>
        </div>
      </div>
    </div>

    <header class="mall-header">
      <div class="header-inner">
        <div class="logo" @click="router.push('/mall/home')">
          <div class="logo-mark">M</div>
          <div class="logo-text">
            <span class="logo-name">AI 商城</span>
            <span class="logo-slogan">好物 · 好价 · 好服务</span>
          </div>
        </div>

        <nav class="nav">
          <router-link
            to="/mall/home"
            class="nav-item"
            :class="{ active: isActive('/mall/home') || route.path === '/mall' }"
          >
            首页
          </router-link>
          <router-link to="/mall/seckill" class="nav-item" :class="{ active: isActive('/mall/seckill') }">
            限时秒杀
          </router-link>
          <router-link to="/mall/coupons" class="nav-item" :class="{ active: isActive('/mall/coupons') }">
            领券中心
          </router-link>
        </nav>

        <div class="search-box">
          <el-input
            v-model="keyword"
            placeholder="搜索商品，如：手机 / 耳机"
            clearable
            size="large"
            @keyup.enter="handleSearch"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
            <template #append>
              <el-button class="search-btn" @click="handleSearch">搜索</el-button>
            </template>
          </el-input>
        </div>

        <div class="header-actions">
          <div class="cart-entry" @click="goCart">
            <el-badge :value="cartCount" :hidden="cartCount === 0">
              <el-icon :size="20"><ShoppingCart /></el-icon>
            </el-badge>
            <span>购物车</span>
          </div>

          <template v-if="userStore.isLogin && userStore.isMember">
            <el-dropdown trigger="click" @command="handleCommand">
              <div class="user-entry">
                <el-avatar :size="30" :src="userStore.avatar">
                  {{ userStore.nickname.slice(0, 1) }}
                </el-avatar>
                <span class="user-name">{{ userStore.nickname }}</span>
                <el-icon><ArrowDown /></el-icon>
              </div>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="/mall/profile">个人中心</el-dropdown-item>
                  <el-dropdown-item command="/mall/orders">我的订单</el-dropdown-item>
                  <el-dropdown-item command="/mall/address">收货地址</el-dropdown-item>
                  <el-dropdown-item command="/mall/coupons">我的优惠券</el-dropdown-item>
                  <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button text @click="router.push('/login?mode=member')">登录</el-button>
            <el-button type="primary" round @click="router.push('/login?mode=member')">注册 / 登录</el-button>
          </template>
        </div>
      </div>
    </header>

    <main class="mall-main">
      <router-view />
    </main>

    <footer class="mall-footer">
      <div class="footer-main">
        <div class="footer-brand">
          <div class="footer-logo">
            <div class="logo-mark sm">M</div>
            <span>AI 商城</span>
          </div>
          <p class="footer-slogan">懂你所想的智能购物助手，<br />让每一次挑选都有答案。</p>
          <div class="footer-badges">
            <span>SpringBoot 3</span>
            <span>Vue 3</span>
            <span>Spring AI</span>
          </div>
        </div>

        <div class="footer-col">
          <h4>购物指南</h4>
          <span>购物流程</span>
          <span>会员介绍</span>
          <span>常见问题</span>
          <span>联系客服</span>
        </div>

        <div class="footer-col">
          <h4>配送与售后</h4>
          <span>配送范围</span>
          <span>运费说明</span>
          <span>退换货政策</span>
          <span>售后流程</span>
        </div>

        <div class="footer-col">
          <h4>技术架构</h4>
          <span>ShardingSphere 2 库 8 表</span>
          <span>RocketMQ 事务消息</span>
          <span>RAG + Function Calling</span>
          <span>Sentinel 限流熔断</span>
        </div>
      </div>

      <div class="footer-bottom">
        <span>© 2026 AI 商城 · 分布式电商演示项目</span>
        <span>仅用于技术演示，不构成真实交易</span>
      </div>
    </footer>

    <!-- 智能导购 AI 助手：悬浮窗，嵌入商城所有用户页面，复用 JWT 登录态 -->
    <AiAssistant />
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { getCartList } from '@/api'
import AiAssistant from '@/components/AiAssistant.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const keyword = ref('')
const cartCount = ref(0)

const announceList = [
  '新人注册即送 3 张优惠券，首单立减',
  '限时秒杀整点上新，抢完即止',
  '全场包邮，满 99 元再享额外立减'
]
const announceIndex = ref(0)
const announceText = computed(() => announceList[announceIndex.value])
let announceTimer = null

const isActive = (path) => route.path === path

const handleSearch = () => {
  router.push({ path: '/mall/home', query: keyword.value ? { keyword: keyword.value } : {} })
}

const goCart = () => {
  if (!userStore.isMember) {
    ElMessage.warning('请先登录会员账号')
    router.push('/login?mode=member')
    return
  }
  router.push('/mall/cart')
}

const refreshCart = async () => {
  if (!userStore.isMember) {
    cartCount.value = 0
    return
  }
  try {
    const res = await getCartList()
    cartCount.value = (res.data || []).reduce((sum, item) => sum + item.quantity, 0)
  } catch (e) {
    cartCount.value = 0
  }
}

const handleCommand = async (command) => {
  if (command === 'logout') {
    await userStore.logout()
    ElMessage.success('已退出登录')
    router.push('/login?mode=member')
    return
  }
  router.push(command)
}

onMounted(() => {
  refreshCart()
  announceTimer = setInterval(() => {
    announceIndex.value = (announceIndex.value + 1) % announceList.length
  }, 4000)
})

watch(() => route.fullPath, refreshCart)
watch(
  () => route.query.keyword,
  (value) => {
    keyword.value = value || ''
  },
  { immediate: true }
)
</script>

<style scoped>
.mall-shell {
  min-height: 100vh;
  background: #f6f7fb;
  display: flex;
  flex-direction: column;
}

/* 公告条 */
.announce {
  background: linear-gradient(90deg, #2a1420 0%, #6d1b2e 55%, #b02a30 100%);
  color: #ffe3d9;
  font-size: 12px;
}

.announce-inner {
  max-width: 1240px;
  margin: 0 auto;
  padding: 0 20px;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.announce-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.announce-msg {
  animation: fadeUp 0.5s ease both;
}

.announce-right {
  display: flex;
  align-items: center;
  gap: 10px;
  opacity: 0.82;
}

.sep {
  width: 1px;
  height: 10px;
  background: rgba(255, 255, 255, 0.28);
}

/* 头部 */
.mall-header {
  position: sticky;
  top: 0;
  z-index: 100;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: saturate(180%) blur(12px);
  box-shadow: 0 2px 16px rgba(31, 45, 61, 0.06);
}

.header-inner {
  max-width: 1240px;
  margin: 0 auto;
  height: 72px;
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 0 20px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  flex-shrink: 0;
}

.logo-mark {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: var(--grad-brand);
  color: #fff;
  font-weight: 700;
  font-size: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 16px rgba(255, 77, 79, 0.3);
}

.logo-mark.sm {
  width: 30px;
  height: 30px;
  font-size: 15px;
  border-radius: 9px;
}

.logo-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.logo-name {
  font-size: 18px;
  font-weight: 800;
  letter-spacing: 0.5px;
  color: var(--mall-text-strong);
}

.logo-slogan {
  font-size: 11px;
  color: var(--mall-muted);
}

.nav {
  display: flex;
  gap: 4px;
  flex-shrink: 0;
}

.nav-item {
  position: relative;
  padding: 8px 14px;
  border-radius: 9px;
  font-size: 14px;
  color: #4b5563;
  text-decoration: none;
  transition: all 0.2s;
}

.nav-item:hover {
  color: var(--mall-brand);
}

.nav-item.active {
  color: var(--mall-brand);
  background: #fff1f0;
  font-weight: 600;
}

.search-box {
  flex: 1;
  max-width: 440px;
}

.search-box :deep(.el-input__wrapper) {
  border-radius: 999px 0 0 999px;
  padding-left: 14px;
  box-shadow: 0 0 0 1px #ffe0dc inset;
}

.search-box :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--mall-brand) inset;
}

.search-box :deep(.el-input-group__append) {
  border-radius: 0 999px 999px 0;
  background: var(--grad-brand);
  border: none;
  padding: 0 18px;
}

.search-btn {
  background: transparent;
  border: none;
  color: #fff;
  font-weight: 600;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-left: auto;
}

.cart-entry {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  color: #4b5563;
  cursor: pointer;
  padding: 7px 12px;
  border-radius: 10px;
  transition: background 0.2s, color 0.2s;
}

.cart-entry:hover {
  background: #fff1f0;
  color: var(--mall-brand);
}

.user-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 5px 10px;
  border-radius: 999px;
  transition: background 0.2s;
}

.user-entry:hover {
  background: #f5f6fa;
}

.user-name {
  font-size: 13px;
  color: var(--mall-text);
  max-width: 90px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mall-main {
  flex: 1;
  width: 100%;
  max-width: 1240px;
  margin: 0 auto;
  padding: 22px 20px 48px;
}

/* 页脚 */
.mall-footer {
  background: #171c26;
  color: #8b95a5;
  font-size: 12px;
}

.footer-main {
  max-width: 1240px;
  margin: 0 auto;
  padding: 40px 20px 28px;
  display: grid;
  grid-template-columns: 1.6fr 1fr 1fr 1.2fr;
  gap: 32px;
}

.footer-brand .footer-logo {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #f2f5fa;
  font-size: 17px;
  font-weight: 700;
  margin-bottom: 14px;
}

.footer-slogan {
  margin: 0 0 16px;
  line-height: 1.8;
  color: #7d8798;
}

.footer-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.footer-badges span {
  padding: 4px 9px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.08);
  color: #a6b0c0;
  font-size: 11px;
}

.footer-col {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.footer-col h4 {
  margin: 0 0 4px;
  font-size: 13px;
  font-weight: 600;
  color: #e6ebf3;
}

.footer-col span {
  color: #7d8798;
  cursor: default;
  transition: color 0.18s;
}

.footer-col span:hover {
  color: #c3ccd9;
}

.footer-bottom {
  border-top: 1px solid rgba(255, 255, 255, 0.07);
  max-width: 1240px;
  margin: 0 auto;
  padding: 16px 20px;
  display: flex;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  color: #616b7b;
}

@media (max-width: 1080px) {
  .search-box {
    max-width: 300px;
  }
  .footer-main {
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 900px) {
  .announce-right,
  .nav {
    display: none;
  }
  .search-box {
    max-width: none;
  }
  .footer-main {
    grid-template-columns: 1fr;
    gap: 24px;
  }
}
</style>
