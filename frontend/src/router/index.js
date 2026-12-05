import { createRouter, createWebHashHistory } from 'vue-router'

const Layout = () => import('@/layout/index.vue')
const MallLayout = () => import('@/layout/MallLayout.vue')

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录' }
  },
  // ==================== C 端会员商城 ====================
  {
    path: '/mall',
    component: MallLayout,
    redirect: '/mall/home',
    children: [
      {
        path: 'home',
        name: 'MallHome',
        component: () => import('@/views/mall/Home.vue'),
        meta: { title: '商城首页', publicMall: true }
      },
      {
        path: 'product/:id',
        name: 'MallProductDetail',
        component: () => import('@/views/mall/ProductDetail.vue'),
        meta: { title: '商品详情', publicMall: true }
      },
      {
        path: 'coupons',
        name: 'MallCouponCenter',
        component: () => import('@/views/mall/CouponCenter.vue'),
        meta: { title: '领券中心', publicMall: true }
      },
      {
        path: 'seckill',
        name: 'MallSeckillZone',
        component: () => import('@/views/mall/SeckillZone.vue'),
        meta: { title: '限时秒杀', publicMall: true }
      },
      {
        path: 'cart',
        name: 'MallCart',
        component: () => import('@/views/mall/Cart.vue'),
        meta: { title: '购物车', requiresAuth: true }
      },
      {
        path: 'checkout',
        name: 'MallCheckout',
        component: () => import('@/views/mall/Checkout.vue'),
        meta: { title: '确认订单', requiresAuth: true }
      },
      {
        path: 'orders',
        name: 'MallMyOrders',
        component: () => import('@/views/mall/MyOrders.vue'),
        meta: { title: '我的订单', requiresAuth: true }
      },
      {
        path: 'address',
        name: 'MallAddress',
        component: () => import('@/views/mall/Address.vue'),
        meta: { title: '收货地址', requiresAuth: true }
      },
      {
        path: 'profile',
        name: 'MallProfile',
        component: () => import('@/views/mall/Profile.vue'),
        meta: { title: '个人中心', requiresAuth: true }
      }
    ]
  },
  // ==================== 运营后台 ====================
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '首页概览', icon: 'Odometer' }
      },
      {
        path: 'product',
        name: 'Product',
        component: () => import('@/views/product/index.vue'),
        meta: { title: '商品管理', icon: 'Goods' }
      },
      {
        path: 'category',
        name: 'Category',
        component: () => import('@/views/category/index.vue'),
        meta: { title: '分类品牌', icon: 'Grid' }
      },
      {
        path: 'dict',
        name: 'Dict',
        component: () => import('@/views/dict/index.vue'),
        meta: { title: '数据字典', icon: 'Collection' }
      },
      {
        path: 'coupon',
        name: 'Coupon',
        component: () => import('@/views/coupon/index.vue'),
        meta: { title: '优惠券管理', icon: 'Ticket' }
      },
      {
        path: 'seckill',
        name: 'Seckill',
        component: () => import('@/views/seckill/index.vue'),
        meta: { title: '秒杀管理', icon: 'AlarmClock' }
      },
      {
        path: 'order',
        name: 'Order',
        component: () => import('@/views/order/index.vue'),
        meta: { title: '订单管理', icon: 'List' }
      },
      {
        path: 'member',
        name: 'Member',
        component: () => import('@/views/member/index.vue'),
        meta: { title: '会员管理', icon: 'User' }
      }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/mall/home' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

// 路由守卫：区分运营后台与会员商城的登录态
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('mall_token')
  const user = JSON.parse(localStorage.getItem('mall_user') || 'null')
  const userType = user?.userType || 'admin'
  const isMall = to.path.startsWith('/mall') || (to.path === '/login' && to.query.mode === 'member')

  document.title = to.meta?.title
    ? `${to.meta.title} · ${isMall ? 'AI 商城' : 'AI 商城运营后台'}`
    : 'AI 商城'

  if (to.path === '/login') {
    next()
    return
  }

  if (!token) {
    // C 端浏览页免登录，其余跳登录
    if (isMall && to.meta.publicMall) {
      next()
      return
    }
    const mode = isMall ? 'member' : 'admin'
    next(`/login?mode=${mode}&redirect=${encodeURIComponent(to.fullPath)}`)
    return
  }

  // 运营账号不能进入会员私有页面，会员也不能进入运营后台
  if (isMall && userType !== 'user' && to.meta.requiresAuth) {
    next('/dashboard')
    return
  }
  if (!isMall && userType === 'user') {
    next('/mall/home')
    return
  }
  next()
})

export default router
