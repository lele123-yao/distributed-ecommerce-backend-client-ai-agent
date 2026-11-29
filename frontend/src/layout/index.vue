<template>
  <div class="layout">
    <aside class="sidebar" :class="{ collapsed }">
      <span class="side-glow"></span>
      <div class="logo">
        <div class="logo-icon">M</div>
        <div v-show="!collapsed" class="logo-text">
          <div class="logo-title">AI 商城</div>
          <div class="logo-sub">运营管理后台</div>
        </div>
      </div>
      <div v-show="!collapsed" class="menu-label">运营中心</div>
      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        background-color="transparent"
        text-color="#b9c4d4"
        active-text-color="#ffffff"
        router
        class="side-menu"
      >
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.title }}</template>
        </el-menu-item>
      </el-menu>
      <div v-show="!collapsed" class="sidebar-footer">SpringBoot + Vue3 分布式实战</div>
    </aside>

    <div class="main">
      <header class="header">
        <div class="header-left">
          <el-icon class="collapse-btn" @click="collapsed = !collapsed">
            <Fold v-if="!collapsed" />
            <Expand v-else />
          </el-icon>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item>运营后台</el-breadcrumb-item>
            <el-breadcrumb-item>{{ currentTitle }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>
        <div class="header-right">
          <el-tag effect="plain" size="small" class="env-tag">
            {{ redisLocation }}
          </el-tag>
          <el-dropdown trigger="click" @command="handleCommand">
            <div class="user-info">
              <el-avatar :size="32" :src="avatarUrl">
                {{ userStore.nickname.slice(0, 1) }}
              </el-avatar>
              <span class="user-name">{{ userStore.nickname }}</span>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">
                  <el-icon><User /></el-icon>个人中心
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <router-view v-slot="{ Component }">
          <transition name="fade-slide" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>

    <el-dialog v-model="profileVisible" title="个人中心" width="460px">
      <div class="profile-box">
        <ImageUpload v-model="profile.avatar" dir="avatar" :size="96" tip="点击上传头像" />
        <el-form :model="profile" label-width="76px" style="margin-top: 20px">
          <el-form-item label="账号">
            <el-input :model-value="userStore.user?.username" disabled />
          </el-form-item>
          <el-form-item label="昵称">
            <el-input v-model="profile.nickname" placeholder="请输入昵称" maxlength="20" />
          </el-form-item>
          <el-form-item label="登录IP">
            <el-input :model-value="userStore.user?.loginIp || '-'" disabled />
          </el-form-item>
          <el-form-item label="IP属地">
            <el-input :model-value="userStore.user?.loginLocation || '-'" disabled />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="profileVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveProfile">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'
import { updateProfile } from '@/api'
import ImageUpload from '@/components/ImageUpload.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const collapsed = ref(false)
const profileVisible = ref(false)
const saving = ref(false)

const menus = [
  { path: '/dashboard', title: '首页概览', icon: 'Odometer' },
  { path: '/product', title: '商品管理', icon: 'Goods' },
  { path: '/category', title: '分类品牌', icon: 'Grid' },
  { path: '/dict', title: '数据字典', icon: 'Collection' },
  { path: '/coupon', title: '优惠券管理', icon: 'Ticket' },
  { path: '/seckill', title: '秒杀管理', icon: 'AlarmClock' },
  { path: '/order', title: '订单管理', icon: 'List' },
  { path: '/member', title: '会员管理', icon: 'User' }
]

const activeMenu = computed(() => route.path)
const currentTitle = computed(() => route.meta?.title || '首页概览')
const redisLocation = computed(() => {
  const loc = userStore.user?.loginLocation
  return loc ? `IP属地：${loc}` : 'Redis 哨兵 · 已连接'
})

const avatarUrl = computed(() => userStore.avatar || '')

const profile = reactive({ nickname: '', avatar: '' })

onMounted(() => {
  profile.nickname = userStore.user?.nickname || ''
  profile.avatar = userStore.user?.avatar || ''
})

const handleCommand = async (command) => {
  if (command === 'profile') {
    profileVisible.value = true
    return
  }
  if (command === 'logout') {
    await ElMessageBox.confirm('确定要退出登录吗？', '提示', { type: 'warning' })
    await userStore.logout()
    ElMessage.success('已安全退出')
    router.replace('/login')
  }
}

const saveProfile = async () => {
  if (!profile.nickname) {
    ElMessage.warning('昵称不能为空')
    return
  }
  saving.value = true
  try {
    await updateProfile({ nickname: profile.nickname, avatar: profile.avatar })
    userStore.user = { ...userStore.user, nickname: profile.nickname, avatar: profile.avatar }
    localStorage.setItem('mall_user', JSON.stringify(userStore.user))
    ElMessage.success('资料已更新')
    profileVisible.value = false
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
}

.sidebar {
  position: relative;
  width: 224px;
  background: linear-gradient(180deg, #121d33 0%, #17233d 55%, #1b2a48 100%);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease;
  flex-shrink: 0;
  overflow: hidden;
}

.side-glow {
  position: absolute;
  width: 240px;
  height: 240px;
  border-radius: 50%;
  top: -120px;
  left: -60px;
  background: radial-gradient(circle, rgba(79, 139, 255, 0.35), transparent 70%);
  pointer-events: none;
}

.menu-label {
  position: relative;
  z-index: 1;
  margin: 14px 20px 6px;
  font-size: 11px;
  letter-spacing: 1.5px;
  color: #5b6c88;
  text-transform: uppercase;
}

.sidebar.collapsed {
  width: 68px;
}

.logo {
  position: relative;
  z-index: 1;
  height: 68px;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 0 18px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.07);
}

.logo-icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: linear-gradient(135deg, #4f8bff, #7a5cff);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 800;
  font-size: 18px;
  flex-shrink: 0;
  box-shadow: 0 8px 18px rgba(79, 139, 255, 0.4), inset 0 0 0 1px rgba(255, 255, 255, 0.25);
}

.logo-title {
  color: #fff;
  font-size: 16px;
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: 0.5px;
}

.logo-sub {
  color: #7f8ea8;
  font-size: 11px;
  letter-spacing: 1px;
}

.side-menu {
  position: relative;
  z-index: 1;
  border-right: none;
  flex: 1;
  padding: 6px 10px 12px;
  overflow-y: auto;
}

.side-menu :deep(.el-menu-item) {
  border-radius: 10px;
  height: 44px;
  margin-bottom: 4px;
  font-size: 13.5px;
  transition: all 0.18s ease;
}

.side-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.07);
  color: #e6edf8;
}

.side-menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(135deg, #2f6feb, #4b84f5);
  box-shadow: 0 8px 18px rgba(47, 111, 235, 0.38), inset 3px 0 0 rgba(255, 255, 255, 0.85);
  font-weight: 600;
}

.side-menu :deep(.el-menu-item .el-icon) {
  font-size: 17px;
}

.sidebar-footer {
  color: #5f6f88;
  font-size: 11px;
  text-align: center;
  padding: 14px 10px;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
}

.main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.header {
  height: 64px;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(10px);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 22px;
  border-bottom: 1px solid #eef1f6;
  box-shadow: 0 2px 12px rgba(30, 50, 90, 0.04);
  z-index: 10;
}

.header :deep(.el-breadcrumb__inner) {
  color: #8a94a6;
  font-size: 13px;
}

.header :deep(.el-breadcrumb__item:last-child .el-breadcrumb__inner) {
  color: #1f2d45;
  font-weight: 600;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 16px;
}

.collapse-btn {
  font-size: 19px;
  cursor: pointer;
  color: #5b6b80;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.env-tag {
  border-radius: 20px;
  font-weight: 600;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 5px 10px;
  border-radius: 10px;
  transition: background 0.18s ease;
}

.user-info:hover {
  background: #f1f4fa;
}

.user-name {
  font-size: 14px;
  color: #33415c;
  font-weight: 600;
}

.content {
  flex: 1;
  overflow-y: auto;
  padding: 20px 22px 28px;
  background: #f4f6fb;
}

.profile-box {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.fade-slide-enter-active,
.fade-slide-leave-active {
  transition: all 0.18s ease;
}

.fade-slide-enter-from {
  opacity: 0;
  transform: translateY(8px);
}

.fade-slide-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}
</style>
