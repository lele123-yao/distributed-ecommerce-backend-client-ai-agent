<template>
  <div class="login-page">
    <div class="brand-panel">
      <div class="brand-content">
        <div class="brand-logo">
          <div class="logo-icon">M</div>
          <span>AI 商城 · 运营管理后台</span>
        </div>
        <h1>分布式电商运营平台</h1>
        <p class="brand-desc">
          SpringBoot 3 + Vue3 全栈实现，覆盖商品、优惠券、秒杀、订单、会员全链路运营能力。
        </p>
        <div class="feature-list">
          <div class="feature-item">
            <el-icon><Lock /></el-icon>
            <div>
              <div class="feature-title">JWT + Redis 黑名单鉴权</div>
              <div class="feature-sub">主动登出、Token 即时失效、故障降级</div>
            </div>
          </div>
          <div class="feature-item">
            <el-icon><Lightning /></el-icon>
            <div>
              <div class="feature-title">Redisson 分布式锁秒杀</div>
              <div class="feature-sub">高并发扣减库存，杜绝超卖与重复提交</div>
            </div>
          </div>
          <div class="feature-item">
            <el-icon><DataLine /></el-icon>
            <div>
              <div class="feature-title">ShardingSphere 分库分表</div>
              <div class="feature-sub">2 库 8 表按用户 ID 分片，订单水平扩展</div>
            </div>
          </div>
        </div>
        <div class="brand-stats">
          <div class="stat">
            <div class="stat-value">2 库 8 表</div>
            <div class="stat-label">订单分片</div>
          </div>
          <div class="stat">
            <div class="stat-value">两级缓存</div>
            <div class="stat-label">Caffeine + Redis</div>
          </div>
          <div class="stat">
            <div class="stat-value">双降级</div>
            <div class="stat-label">GeoIP + 淘宝</div>
          </div>
        </div>
      </div>
      <div class="glow glow-1"></div>
      <div class="glow glow-2"></div>
    </div>

    <div class="form-panel">
      <div class="form-card">
        <div class="mode-tabs">
          <div class="mode-tab" :class="{ active: mode === 'admin' }" @click="switchMode('admin')">
            运营后台
          </div>
          <div class="mode-tab" :class="{ active: mode === 'member' }" @click="switchMode('member')">
            会员商城
          </div>
        </div>

        <h2>{{ mode === 'member' ? '欢迎选购' : '欢迎回来' }}</h2>
        <p class="form-sub">
          {{ mode === 'member' ? '请使用会员账号登录 AI 商城' : '请使用运营账号登录管理后台' }}
        </p>

        <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="handleLogin">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入账号" clearable>
              <template #prefix>
                <el-icon><User /></el-icon>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              show-password
              clearable
            >
              <template #prefix>
                <el-icon><Lock /></el-icon>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item>
            <div class="form-options">
              <el-checkbox v-model="remember">记住账号</el-checkbox>
              <span class="secure-tip">
                <el-icon><Key /></el-icon> RSA 加密传输
              </span>
            </div>
          </el-form-item>
          <el-button
            :type="mode === 'member' ? 'danger' : 'primary'"
            class="login-btn"
            :loading="loading"
            @click="handleLogin"
          >
            {{ mode === 'member' ? '登录商城' : '登 录' }}
          </el-button>
        </el-form>

        <div class="demo-tip">
          <div class="demo-title">演示账号</div>
          <div class="demo-body">
            <template v-if="mode === 'member'">
              <span>账号：m1001</span>
              <span>密码：123456</span>
            </template>
            <template v-else>
              <span>账号：admin</span>
              <span>密码：123456</span>
            </template>
            <el-button link type="primary" @click="fillDemo">一键填充</el-button>
          </div>
        </div>

        <div class="login-footer">
          登录即代表同意《平台服务协议》，密码经 RSA 加密后传输，并使用 BCrypt 存储
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref()
const loading = ref(false)
const remember = ref(true)
// 登录模式：admin 运营后台 / member 会员商城
const mode = ref(route.query.mode === 'member' ? 'member' : 'admin')

const form = reactive({
  username: localStorage.getItem('mall_username') || 'admin',
  password: ''
})

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6-20 位', trigger: 'blur' }
  ]
}

const switchMode = (target) => {
  if (mode.value === target) return
  mode.value = target
  form.username = target === 'member' ? 'm1001' : 'admin'
  form.password = '123456'
}

onMounted(() => {
  // 便于面试演示：默认填充演示账号
  form.username = mode.value === 'member' ? 'm1001' : 'admin'
  if (!form.password) {
    form.password = '123456'
  }
})

const fillDemo = () => {
  form.username = mode.value === 'member' ? 'm1001' : 'admin'
  form.password = '123456'
  ElMessage.success('已填充演示账号')
}

const handleLogin = async () => {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const isMember = mode.value === 'member'
    const data = isMember ? await userStore.loginMember(form) : await userStore.login(form)
    if (remember.value && !isMember) {
      localStorage.setItem('mall_username', form.username)
    }
    ElMessage.success(
      `登录成功${data.loginLocation ? '，当前 IP 属地：' + data.loginLocation : ''}`
    )
    const defaultPath = isMember ? '/mall/home' : '/dashboard'
    const redirect = route.query.redirect ? decodeURIComponent(route.query.redirect) : defaultPath
    router.replace(redirect)
  } catch (e) {
    // 错误信息已统一提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  height: 100vh;
  display: flex;
  background: #f4f6fb;
}

.brand-panel {
  flex: 1.15;
  position: relative;
  overflow: hidden;
  background: linear-gradient(150deg, #14213d 0%, #1b2f57 45%, #24407a 100%);
  color: #fff;
  display: flex;
  align-items: center;
  padding: 0 64px;
}

.brand-content {
  position: relative;
  z-index: 2;
  max-width: 520px;
}

.brand-logo {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 15px;
  letter-spacing: 1px;
  color: #cdd9ee;
  margin-bottom: 42px;
}

.logo-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: linear-gradient(135deg, #4f8bff, #7a5cff);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 19px;
  color: #fff;
}

.brand-panel h1 {
  font-size: 36px;
  line-height: 1.25;
  margin: 0 0 16px;
  font-weight: 700;
}

.brand-desc {
  color: #a8b7d1;
  font-size: 14px;
  line-height: 1.8;
  margin: 0 0 34px;
}

.feature-list {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.feature-item {
  display: flex;
  gap: 14px;
  align-items: flex-start;
}

.feature-item .el-icon {
  font-size: 20px;
  color: #75a4ff;
  background: rgba(117, 164, 255, 0.12);
  padding: 9px;
  border-radius: 10px;
}

.feature-title {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 4px;
}

.feature-sub {
  font-size: 12px;
  color: #93a4c2;
}

.brand-stats {
  display: flex;
  gap: 40px;
  margin-top: 44px;
  padding-top: 26px;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}

.stat-value {
  font-size: 20px;
  font-weight: 700;
  color: #fff;
}

.stat-label {
  font-size: 12px;
  color: #8b9cba;
  margin-top: 4px;
}

.glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(90px);
  opacity: 0.45;
}

.glow-1 {
  width: 380px;
  height: 380px;
  background: #2f6feb;
  right: -120px;
  top: -80px;
}

.glow-2 {
  width: 300px;
  height: 300px;
  background: #7a5cff;
  left: -100px;
  bottom: -120px;
}

.form-panel {
  flex: 0.85;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
}

.form-card {
  width: 100%;
  max-width: 400px;
  background: #fff;
  border-radius: 18px;
  padding: 40px 36px 30px;
  box-shadow: 0 18px 50px rgba(28, 46, 88, 0.1);
}

.form-card h2 {
  margin: 0 0 6px;
  font-size: 26px;
  color: #1f2d3d;
}

.mode-tabs {
  display: flex;
  background: #f4f6fb;
  border-radius: 10px;
  padding: 4px;
  margin-bottom: 22px;
}

.mode-tab {
  flex: 1;
  text-align: center;
  padding: 9px 0;
  font-size: 14px;
  color: #6b7c93;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.2s;
}

.mode-tab.active {
  background: #fff;
  color: #1f2d3d;
  font-weight: 600;
  box-shadow: 0 2px 8px rgba(28, 46, 88, 0.1);
}

.form-sub {
  color: #8a94a6;
  font-size: 13px;
  margin: 0 0 28px;
}

.form-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.secure-tip {
  font-size: 12px;
  color: #9aa5b4;
  display: flex;
  align-items: center;
  gap: 4px;
}

.login-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  border-radius: 10px;
  background: linear-gradient(135deg, #2f6feb, #4b84f5);
  border: none;
}

.demo-tip {
  margin-top: 22px;
  background: #f4f7fe;
  border: 1px dashed #c9d8f8;
  border-radius: 10px;
  padding: 12px 14px;
}

.demo-title {
  font-size: 12px;
  color: #6b7c93;
  margin-bottom: 6px;
}

.demo-body {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 13px;
  color: #2f6feb;
}

.login-footer {
  margin-top: 20px;
  font-size: 11px;
  color: #a6b0be;
  line-height: 1.7;
  text-align: center;
}

@media (max-width: 980px) {
  .brand-panel {
    display: none;
  }
}
</style>
