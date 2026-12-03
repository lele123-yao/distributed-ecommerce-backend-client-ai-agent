<template>
  <div class="profile-page">
    <div class="profile-layout">
      <!-- 左侧：个人卡片 -->
      <aside class="profile-side fade-up">
        <div class="profile-card">
          <span class="p-glow g1"></span>
          <span class="p-glow g2"></span>

          <div class="avatar-wrap">
            <el-avatar :size="82" :src="member.avatar">
              {{ (member.nickname || member.username || 'M').slice(0, 1) }}
            </el-avatar>
          </div>
          <div class="profile-name">{{ member.nickname || member.username }}</div>
          <div class="profile-username">@{{ member.username || '-' }}</div>

          <div class="profile-level">
            <div class="level-head">
              <span><el-icon><StarFilled /></el-icon> Lv.{{ member.level || 1 }} 会员</span>
              <b>{{ growthPercent }}%</b>
            </div>
            <el-progress
              :percentage="growthPercent"
              :stroke-width="8"
              :show-text="false"
              :color="['#ffd666', '#fa8c16']"
            />
            <div class="level-tip">继续消费可提升等级，解锁更多会员权益</div>
          </div>

          <div class="profile-mini-stats">
            <div class="mini-stat-item">
              <b>{{ member.points || 0 }}</b>
              <span>账户积分</span>
            </div>
            <div class="mini-stat-item">
              <b>{{ member.couponCount || 0 }}</b>
              <span>优惠券</span>
            </div>
          </div>

          <div class="profile-benefits">
            <span class="profile-benefit-chip"><el-icon><Star /></el-icon> 专属客服</span>
            <span class="profile-benefit-chip"><el-icon><Present /></el-icon> 生日礼包</span>
            <span class="profile-benefit-chip"><el-icon><RefreshLeft /></el-icon> 极速退款</span>
          </div>

          <div class="profile-meta">
            <span><el-icon><Iphone /></el-icon> {{ member.phone || '未绑定手机' }}</span>
            <span><el-icon><Calendar /></el-icon> {{ formatDate(member.registerTime) }} 注册</span>
          </div>

          <div class="profile-actions">
            <el-button round @click="openEdit">修改资料</el-button>
            <el-button type="danger" round plain @click="handleLogout">退出登录</el-button>
          </div>
        </div>
      </aside>

      <!-- 右侧：资料编辑 + 账号安全 + 快捷入口 -->
      <main class="profile-main fade-up fade-up-1">
        <div class="profile-panel mall-card">
          <div class="panel-head">
            <span class="panel-title"><i class="panel-bar"></i>资料编辑</span>
            <span class="panel-sub">修改后点击保存立即生效</span>
          </div>
          <el-form label-width="80px" class="profile-form">
            <el-form-item label="昵称">
              <el-input v-model="editForm.nickname" placeholder="请输入昵称" maxlength="20" />
            </el-form-item>
            <el-form-item label="手机号">
              <el-input v-model="editForm.phone" placeholder="请输入手机号" maxlength="11" />
            </el-form-item>
            <el-form-item label="登录账号">
              <el-input :model-value="member.username || '-'" disabled />
            </el-form-item>
            <el-form-item label="注册时间">
              <el-input :model-value="formatDateTime(member.registerTime)" disabled />
            </el-form-item>
            <el-form-item>
              <el-button type="danger" round @click="handleSave">保存资料</el-button>
              <el-button round @click="resetEditForm">撤销修改</el-button>
            </el-form-item>
          </el-form>
        </div>

        <div class="profile-panel mall-card">
          <div class="panel-head">
            <span class="panel-title"><i class="panel-bar"></i>账号安全</span>
            <span class="panel-sub">建议定期检查安全设置</span>
          </div>
          <div class="security-list">
            <div class="security-item" @click="handleDemo">
              <div class="security-icon i-pwd"><el-icon><Lock /></el-icon></div>
              <div class="security-text">
                <b>修改登录密码</b>
                <span>定期更换密码，账号更安全</span>
              </div>
              <el-icon class="security-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="security-item" @click="handleDemo">
              <div class="security-icon i-phone"><el-icon><Iphone /></el-icon></div>
              <div class="security-text">
                <b>绑定手机</b>
                <span>{{ member.phone ? '已绑定 ' + member.phone : '绑定手机号，接收订单通知' }}</span>
              </div>
              <el-icon class="security-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="security-item" @click="handleDemo">
              <div class="security-icon i-mail"><el-icon><Message /></el-icon></div>
              <div class="security-text">
                <b>绑定邮箱</b>
                <span>绑定邮箱，找回账号更便捷</span>
              </div>
              <el-icon class="security-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="security-item" @click="handleDemo">
              <div class="security-icon i-device"><el-icon><Monitor /></el-icon></div>
              <div class="security-text">
                <b>登录设备管理</b>
                <span>查看并管理已登录的设备</span>
              </div>
              <el-icon class="security-arrow"><ArrowRight /></el-icon>
            </div>
          </div>
        </div>

        <div class="profile-panel mall-card">
          <div class="panel-head">
            <span class="panel-title"><i class="panel-bar"></i>快捷入口</span>
            <span class="panel-sub">常用功能一键直达</span>
          </div>
          <div class="quick-grid">
            <div class="quick-card" @click="router.push('/mall/orders')">
              <div class="quick-icon i-order"><el-icon :size="22"><List /></el-icon></div>
              <div class="quick-text">
                <div class="quick-title">我的订单</div>
                <div class="quick-sub">支付 / 物流 / 确认收货</div>
              </div>
              <el-icon class="quick-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="quick-card" @click="router.push('/mall/address')">
              <div class="quick-icon i-location"><el-icon :size="22"><Location /></el-icon></div>
              <div class="quick-text">
                <div class="quick-title">收货地址</div>
                <div class="quick-sub">管理常用收货信息</div>
              </div>
              <el-icon class="quick-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="quick-card" @click="router.push('/mall/coupons')">
              <div class="quick-icon i-ticket"><el-icon :size="22"><Ticket /></el-icon></div>
              <div class="quick-text">
                <div class="quick-title">我的优惠券</div>
                <div class="quick-sub">查看已领取的券</div>
              </div>
              <el-icon class="quick-arrow"><ArrowRight /></el-icon>
            </div>
            <div class="quick-card" @click="router.push('/mall/seckill')">
              <div class="quick-icon i-seckill"><el-icon :size="22"><AlarmClock /></el-icon></div>
              <div class="quick-text">
                <div class="quick-title">限时秒杀</div>
                <div class="quick-sub">正在进行的秒杀活动</div>
              </div>
              <el-icon class="quick-arrow"><ArrowRight /></el-icon>
            </div>
          </div>
        </div>
      </main>
    </div>

    <el-dialog v-model="editVisible" title="修改资料" width="420px">
      <el-form label-width="70px">
        <el-form-item label="昵称">
          <el-input v-model="editForm.nickname" placeholder="请输入昵称" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="editForm.phone" placeholder="请输入手机号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="danger" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getMemberInfo, updateMemberProfile } from '@/api'
import { formatDate, formatDateTime } from '@/utils/format'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const member = ref({})
const editVisible = ref(false)
const editForm = reactive({ nickname: '', phone: '' })

// 会员成长进度（按等级简单换算，仅用于展示）
const growthPercent = computed(() =>
  Math.min(Math.max(member.value.level || 1, 1) * 20, 100)
)

const resetEditForm = () => {
  editForm.nickname = member.value.nickname || ''
  editForm.phone = member.value.phone || ''
}

const load = async () => {
  const res = await getMemberInfo()
  member.value = res.data || {}
  resetEditForm()
}

const openEdit = () => {
  resetEditForm()
  editVisible.value = true
}

const handleDemo = () => {
  ElMessage.info('演示功能')
}

const handleSave = async () => {
  await updateMemberProfile({ nickname: editForm.nickname, phone: editForm.phone })
  ElMessage.success('资料已更新')
  editVisible.value = false
  await load()
  await userStore.loadUserInfo()
}

const handleLogout = async () => {
  await userStore.logout()
  ElMessage.success('已退出登录')
  router.push('/login?mode=member')
}

onMounted(load)
</script>

<style scoped>
/* ============ 资料卡 ============ */
.profile-layout {
  display: flex;
  align-items: flex-start;
  gap: 18px;
}

.profile-side {
  width: 320px;
  flex-shrink: 0;
}

.profile-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.profile-card {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 14px;
  background: var(--grad-brand-deep);
  color: #fff;
  border-radius: var(--radius-lg);
  padding: 28px 24px 24px;
  overflow: hidden;
  box-shadow: 0 16px 36px rgba(122, 30, 51, 0.28);
}

.p-glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(60px);
  opacity: 0.5;
  pointer-events: none;
}

.p-glow.g1 {
  width: 280px;
  height: 280px;
  right: 20%;
  top: -150px;
  background: rgba(255, 190, 130, 0.5);
}

.p-glow.g2 {
  width: 220px;
  height: 220px;
  left: 30%;
  bottom: -150px;
  background: rgba(255, 90, 60, 0.45);
}

.avatar-wrap {
  position: relative;
  z-index: 2;
  flex-shrink: 0;
  padding: 3px;
  border-radius: 50%;
  background: linear-gradient(135deg, rgba(255, 255, 255, 0.6), rgba(255, 255, 255, 0.14));
}

.avatar-wrap :deep(.el-avatar) {
  border: 2px solid rgba(255, 255, 255, 0.85);
}

.profile-name {
  position: relative;
  z-index: 2;
  font-size: 21px;
  font-weight: 800;
  line-height: 1.2;
}

.profile-username {
  position: relative;
  z-index: 2;
  margin-top: -8px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.62);
}

.profile-level {
  position: relative;
  z-index: 2;
  width: 100%;
  padding: 12px 14px;
  border-radius: var(--radius-sm);
  background: rgba(255, 255, 255, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.18);
}

.level-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: #ffe3d2;
  margin-bottom: 8px;
}

.level-head span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-weight: 600;
}

.level-head b {
  font-size: 13px;
  color: #fff;
}

.profile-level :deep(.el-progress-bar__outer) {
  background: rgba(255, 255, 255, 0.2);
}

.level-tip {
  margin-top: 8px;
  font-size: 11px;
  line-height: 1.5;
  color: rgba(255, 255, 255, 0.6);
}

.profile-mini-stats {
  position: relative;
  z-index: 2;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  width: 100%;
}

.mini-stat-item {
  padding: 12px 8px;
  border-radius: var(--radius-sm);
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.14);
}

.mini-stat-item b {
  display: block;
  font-size: 20px;
  font-weight: 800;
  line-height: 1.2;
}

.mini-stat-item span {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.7);
}

.profile-benefits {
  position: relative;
  z-index: 2;
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  width: 100%;
}

.profile-benefit-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  font-weight: 600;
  padding: 5px 10px;
  border-radius: 999px;
  color: #ffe3d2;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.18);
}

.profile-meta {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 100%;
  font-size: 12px;
  color: #ffd9cf;
}

.profile-meta span {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
}

.profile-actions {
  position: relative;
  z-index: 2;
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  width: 100%;
  margin-top: 2px;
}

.profile-actions :deep(.el-button:not(.el-button--danger)) {
  background: rgba(255, 255, 255, 0.16);
  border-color: rgba(255, 255, 255, 0.3);
  color: #fff;
}

.profile-actions :deep(.el-button:not(.el-button--danger):hover) {
  background: rgba(255, 255, 255, 0.26);
  color: #fff;
}

.profile-actions :deep(.el-button--danger.is-plain) {
  background: rgba(255, 255, 255, 0.12);
  border-color: rgba(255, 255, 255, 0.34);
  color: #fff;
}

/* ============ 右侧面板 ============ */
.profile-panel {
  position: relative;
  padding: 22px 24px;
  overflow: hidden;
}

.profile-panel::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  width: 100%;
  height: 3px;
  background: var(--grad-brand);
  opacity: 0.9;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  margin-bottom: 16px;
  border-bottom: 1px dashed var(--mall-border);
}

.panel-title {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  font-size: 16px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.panel-bar {
  width: 4px;
  height: 16px;
  border-radius: 4px;
  background: var(--grad-brand);
}

.panel-sub {
  font-size: 12px;
  color: var(--mall-muted);
}

.profile-form {
  max-width: 520px;
}

.profile-form :deep(.el-form-item:last-child) {
  margin-top: 4px;
  margin-bottom: 0;
}

/* ============ 安全设置 ============ */
.security-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.security-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius-sm);
  background: #fcfdff;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.security-item:hover {
  transform: translateY(-2px);
  border-color: #ffc9c2;
  background: #fff7f5;
  box-shadow: 0 10px 22px rgba(255, 77, 79, 0.08);
}

.security-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 18px;
  flex-shrink: 0;
}

.i-pwd { background: var(--grad-brand); }
.i-phone { background: linear-gradient(135deg, #4aa8ff, #1677ff); }
.i-mail { background: linear-gradient(135deg, #a78bfa, #7c3aed); }
.i-device { background: linear-gradient(135deg, #34d399, #10b981); }

.security-text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.security-text b {
  font-size: 14px;
  color: var(--mall-text-strong);
}

.security-text span {
  font-size: 12px;
  color: var(--mall-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.security-arrow {
  color: var(--mall-muted);
  flex-shrink: 0;
}

.security-item:hover .security-arrow {
  color: var(--mall-brand);
}

/* ============ 快捷入口 ============ */
.quick-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 16px;
}

.quick-card {
  display: flex;
  align-items: center;
  gap: 14px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  padding: 18px 20px;
  cursor: pointer;
  box-shadow: var(--shadow-sm);
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.quick-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 16px 32px rgba(255, 77, 79, 0.1);
}

.quick-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  flex-shrink: 0;
}

.i-order { background: var(--grad-brand); }
.i-location { background: linear-gradient(135deg, #ffa940, #fa8c16); }
.i-ticket { background: linear-gradient(135deg, #ffd666, #faad14); }
.i-seckill { background: linear-gradient(135deg, #f472b6, #eb2f96); }

.quick-text {
  flex: 1;
  min-width: 0;
}

.quick-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-text-strong);
  margin-bottom: 3px;
}

.quick-sub {
  font-size: 12px;
  color: var(--mall-muted);
}

.quick-arrow {
  color: var(--mall-muted);
  transition: transform 0.2s ease, color 0.2s ease;
}

.quick-card:hover .quick-arrow {
  transform: translateX(3px);
  color: var(--mall-brand);
}

@media (max-width: 1080px) {
  .profile-layout {
    flex-direction: column;
  }
  .profile-side {
    width: 100%;
  }
}

@media (max-width: 900px) {
  .profile-card {
    padding: 24px;
  }
  .security-list {
    grid-template-columns: 1fr;
  }
  .profile-form {
    max-width: 100%;
  }
  .panel-head {
    flex-wrap: wrap;
  }
}
</style>
