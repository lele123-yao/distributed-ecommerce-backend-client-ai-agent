<template>
  <div class="login-page">
    <!-- 左侧品牌区 -->
    <div class="brand-panel">
      <div class="brand-grid"></div>
      <div class="brand-content">
        <div class="brand-logo">
          <div class="logo-icon">M</div>
          <div class="logo-text">
            <span class="logo-name">AI 商城</span>
            <span class="logo-sub">运营管理后台</span>
          </div>
          <span class="brand-badge">ENTERPRISE</span>
        </div>

        <h1>
          分布式电商<br />
          <span class="grad-text">一体化运营平台</span>
        </h1>
        <p class="brand-desc">
          SpringBoot 3 + Vue3 全栈实现，覆盖商品、优惠券、秒杀、订单、会员全链路运营能力。
        </p>

        <div class="feature-list">
          <div class="feature-item">
            <div class="feature-index">01</div>
            <div class="feature-icon"><el-icon><Lock /></el-icon></div>
            <div class="feature-text">
              <div class="feature-title">JWT + Redis 黑名单鉴权</div>
              <div class="feature-sub">主动登出、Token 即时失效、故障自动降级</div>
            </div>
          </div>
          <div class="feature-item">
            <div class="feature-index">02</div>
            <div class="feature-icon"><el-icon><Lightning /></el-icon></div>
            <div class="feature-text">
              <div class="feature-title">Redisson 分布式锁秒杀</div>
              <div class="feature-sub">高并发扣减库存，杜绝超卖与重复提交</div>
            </div>
          </div>
          <div class="feature-item">
            <div class="feature-index">03</div>
            <div class="feature-icon"><el-icon><DataLine /></el-icon></div>
            <div class="feature-text">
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

    <!-- 右侧登录表单 -->
    <div class="form-panel">
      <div class="form-card">
        <div class="card-brand">
          <div class="card-logo">M</div>
          <div class="card-brand-text">
            <span>AI 商城</span>
            <small>AI MALL CONSOLE</small>
          </div>
          <span class="status-pill"><i></i>服务正常</span>
        </div>

        <div class="mode-tabs">
          <div class="mode-tab" :class="{ active: mode === 'admin' }" @click="switchMode('admin')">
            运营后台
          </div>
          <div class="mode-tab" :class="{ active: mode === 'member' }" @click="switchMode('member')">
            会员商城
          </div>
        </div>

        <h2>{{ mode === 'member' ? (isRegister ? '创建账号' : '欢迎选购') : '欢迎回来' }}</h2>
        <p class="form-sub">
          {{ mode === 'member' ? (isRegister ? '填写账号信息，注册成功后自动登录' : '请使用会员账号登录 AI 商城') : '请使用运营账号登录管理后台' }}
        </p>

        <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="handleSubmit">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入账号" clearable>
              <template #prefix>
                <el-icon><User /></el-icon>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item v-if="isRegister" prop="nickname">
            <el-input v-model="form.nickname" placeholder="请输入昵称" maxlength="20" clearable>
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
          <el-form-item v-if="!isRegister">
            <div class="form-options">
              <el-checkbox v-model="remember">记住账号</el-checkbox>
              <div class="option-right">
                <span class="secure-tip">
                  <el-icon><Key /></el-icon> RSA 加密传输
                </span>
                <el-button link type="primary" class="forgot-link" @click="handleForgot">
                  忘记密码？
                </el-button>
              </div>
            </div>
          </el-form-item>
          <el-button
            :type="mode === 'member' ? 'danger' : 'primary'"
            class="login-btn"
            :class="{ 'is-member': mode === 'member' }"
            :loading="loading"
            @click="handleSubmit"
          >
            {{ isRegister ? '注册并登录' : (mode === 'member' ? '登录商城' : '登 录') }}
          </el-button>
        </el-form>

        <div v-if="mode === 'member'" class="register-switch">
          <span>{{ isRegister ? '已有账号？' : '还没有账号？' }}</span>
          <el-button link type="danger" @click="toggleRegister">
            {{ isRegister ? '返回登录' : '立即注册' }}
          </el-button>
        </div>

        <div v-if="!isRegister" class="demo-tip">
          <div class="demo-title">
            <el-icon><MagicStick /></el-icon>
            演示账号
          </div>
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
      <div class="form-copyright">© 2026 AI Mall · 分布式电商运营平台</div>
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
const isRegister = ref(false)
// 登录模式：admin 运营后台 / member 会员商城
const mode = ref(route.query.mode === 'member' ? 'member' : 'admin')

const form = reactive({
  username: localStorage.getItem('mall_username') || 'admin',
  password: '',
  nickname: ''
})

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6-20 位', trigger: 'blur' }
  ]
}

const switchMode = (target) => {
  if (mode.value === target) return
  mode.value = target
  router.replace({ query: { ...route.query, mode: target } })
  isRegister.value = false
  form.username = target === 'member' ? 'm1001' : 'admin'
  form.password = '123456'
  form.nickname = ''
  formRef.value?.clearValidate()
}

const toggleRegister = () => {
  isRegister.value = !isRegister.value
  form.username = ''
  form.password = ''
  form.nickname = ''
  formRef.value?.clearValidate()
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

// 忘记密码：演示环境暂不开放自助找回
const handleForgot = () => {
  ElMessage.info('演示功能')
}

const handleSubmit = async () => {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const isMember = mode.value === 'member'
    const data = isMember
      ? await (isRegister.value ? userStore.registerMember(form) : userStore.loginMember(form))
      : await userStore.login(form)
    if (remember.value && !isMember) {
      localStorage.setItem('mall_username', form.username)
    }
    ElMessage.success(
      isRegister.value
        ? '注册成功，已自动登录'
        : `登录成功${data.loginLocation ? '，当前 IP 属地：' + data.loginLocation : ''}`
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
  min-height: 100vh;
  display: flex;
  background: #f4f6fb;
}

/* ============ 左侧品牌区 ============ */
.brand-panel {
  flex: 1.15;
  position: relative;
  overflow: hidden;
  background: linear-gradient(150deg, #0d1830 0%, #16294d 45%, #1f3c75 100%);
  color: #fff;
  display: flex;
  align-items: center;
  padding: 56px 64px;
}

.brand-grid {
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.04) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.04) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(circle at 30% 30%, #000 0%, transparent 75%);
  -webkit-mask-image: radial-gradient(circle at 30% 30%, #000 0%, transparent 75%);
  pointer-events: none;
}

.brand-content {
  position: relative;
  z-index: 2;
  max-width: 540px;
}

.brand-logo {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 40px;
}

.logo-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: linear-gradient(135deg, #4f8bff, #7a5cff);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 800;
  font-size: 21px;
  color: #fff;
  box-shadow: 0 8px 22px rgba(79, 139, 255, 0.35);
  flex-shrink: 0;
}

.logo-text {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.logo-name {
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 1px;
  color: #fff;
}

.logo-sub {
  font-size: 11px;
  letter-spacing: 2px;
  color: #8fa6c9;
}

.brand-badge {
  margin-left: 4px;
  font-size: 9px;
  letter-spacing: 1.5px;
  color: #9fc0ff;
  border: 1px solid rgba(159, 192, 255, 0.4);
  border-radius: 999px;
  padding: 3px 9px;
}

.brand-panel h1 {
  font-size: 38px;
  line-height: 1.3;
  margin: 0 0 16px;
  font-weight: 800;
  letter-spacing: 0.5px;
}

.grad-text {
  background: linear-gradient(120deg, #8fbcff 0%, #b9a4ff 55%, #ffcf8b 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.brand-desc {
  color: #a8b7d1;
  font-size: 14px;
  line-height: 1.85;
  margin: 0 0 34px;
}

.feature-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.feature-item {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.035);
  transition: all 0.22s ease;
}

.feature-item:hover {
  background: rgba(255, 255, 255, 0.07);
  border-color: rgba(143, 188, 255, 0.35);
  transform: translateX(3px);
}

.feature-index {
  font-size: 11px;
  font-weight: 700;
  color: #6f8cb5;
  padding-top: 3px;
  font-variant-numeric: tabular-nums;
}

.feature-icon {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: rgba(117, 164, 255, 0.14);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.feature-icon .el-icon {
  font-size: 17px;
  color: #75a4ff;
}

.feature-title {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 4px;
  color: #eef4ff;
}

.feature-sub {
  font-size: 12px;
  color: #93a4c2;
  line-height: 1.6;
}

.brand-stats {
  display: flex;
  gap: 40px;
  margin-top: 34px;
  padding-top: 24px;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}

.stat-value {
  font-size: 19px;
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
  pointer-events: none;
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

/* ============ 右侧表单区 ============ */
.form-panel {
  flex: 0.85;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 32px;
  position: relative;
}

.form-card {
  width: 100%;
  max-width: 404px;
  background: #fff;
  border-radius: 20px;
  padding: 30px 34px 26px;
  box-shadow: 0 22px 60px rgba(28, 46, 88, 0.12);
  border: 1px solid rgba(232, 236, 243, 0.8);
}

.card-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 22px;
}

.card-logo {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: var(--grad-primary);
  color: #fff;
  font-weight: 800;
  font-size: 15px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.card-brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.card-brand-text span {
  font-size: 13px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.card-brand-text small {
  font-size: 9px;
  letter-spacing: 1.2px;
  color: var(--mall-muted);
}

.status-pill {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 11px;
  color: #389e0d;
  background: #f0fbf2;
  border: 1px solid #c9f0d3;
  border-radius: 999px;
  padding: 2px 8px;
}

.status-pill i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #52c41a;
  animation: loginPulse 1.8s infinite;
}

@keyframes loginPulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.35;
  }
}

.form-card h2 {
  margin: 0 0 6px;
  font-size: 25px;
  color: #1f2d3d;
  font-weight: 700;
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
  margin: 0 0 26px;
}

.form-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  gap: 8px;
}

.option-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.secure-tip {
  font-size: 12px;
  color: #9aa5b4;
  display: flex;
  align-items: center;
  gap: 4px;
}

.forgot-link {
  font-size: 12px;
}

.login-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  border-radius: 10px;
  background: var(--grad-primary);
  border: none;
  box-shadow: 0 8px 20px rgba(47, 111, 235, 0.24);
  transition: all 0.2s ease;
}

.login-btn:hover {
  transform: translateY(-1px);
  box-shadow: 0 10px 24px rgba(47, 111, 235, 0.32);
}

.login-btn.is-member {
  background: var(--grad-brand);
  box-shadow: 0 8px 20px rgba(255, 77, 79, 0.24);
}

.login-btn.is-member:hover {
  box-shadow: 0 10px 24px rgba(255, 77, 79, 0.32);
}

.register-switch {
  margin-top: 12px;
  display: flex;
  justify-content: center;
  align-items: center;
  font-size: 13px;
  color: #7a8798;
}

.demo-tip {
  margin-top: 22px;
  background: #f4f7fe;
  border: 1px dashed #c9d8f8;
  border-radius: 10px;
  padding: 12px 14px;
}

.demo-title {
  display: flex;
  align-items: center;
  gap: 5px;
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

.form-copyright {
  position: absolute;
  bottom: 18px;
  font-size: 11px;
  color: #b3bcc9;
}

@media (max-width: 980px) {
  .brand-panel {
    display: none;
  }

  .form-panel {
    flex: 1;
  }

  .form-copyright {
    position: static;
    margin-top: 20px;
  }
}
</style>
