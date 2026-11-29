<template>
  <div class="profile-page">
    <section class="profile-card fade-up">
      <span class="p-glow g1"></span>
      <span class="p-glow g2"></span>
      <div class="avatar-wrap">
        <el-avatar :size="72" :src="member.avatar">
          {{ (member.nickname || member.username || 'M').slice(0, 1) }}
        </el-avatar>
      </div>
      <div class="profile-info">
        <div class="name-row">
          <span class="nickname">{{ member.nickname || member.username }}</span>
          <el-tag size="small" effect="plain" class="level-tag">Lv.{{ member.level || 1 }} 会员</el-tag>
        </div>
        <div class="meta-row">
          <span><el-icon><User /></el-icon> 账号：{{ member.username }}</span>
          <span><el-icon><Iphone /></el-icon> 手机：{{ member.phone || '未绑定' }}</span>
        </div>
        <div class="meta-row">
          <span><el-icon><Calendar /></el-icon> 注册时间：{{ formatDateTime(member.registerTime) }}</span>
        </div>
      </div>
      <div class="profile-actions">
        <el-button round @click="openEdit">修改资料</el-button>
        <el-button type="danger" round plain @click="handleLogout">退出登录</el-button>
      </div>
    </section>

    <div class="stat-strip fade-up fade-up-1">
      <div class="mini-stat">
        <div class="mini-icon i-points"><el-icon><Coin /></el-icon></div>
        <div class="mini-body">
          <b>{{ member.points || 0 }}</b>
          <span>账户积分</span>
        </div>
      </div>
      <div class="mini-stat">
        <div class="mini-icon i-level"><el-icon><StarFilled /></el-icon></div>
        <div class="mini-body">
          <b>Lv.{{ member.level || 1 }}</b>
          <span>会员等级</span>
        </div>
      </div>
      <div class="mini-stat">
        <div class="mini-icon i-safe"><el-icon><CircleCheck /></el-icon></div>
        <div class="mini-body">
          <b>已认证</b>
          <span>账号状态</span>
        </div>
      </div>
    </div>

    <div class="quick-grid fade-up fade-up-2">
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
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getMemberInfo, updateMemberProfile } from '@/api'
import { formatDateTime } from '@/utils/format'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const member = ref({})
const editVisible = ref(false)
const editForm = reactive({ nickname: '', phone: '' })

const load = async () => {
  const res = await getMemberInfo()
  member.value = res.data || {}
}

const openEdit = () => {
  editForm.nickname = member.value.nickname || ''
  editForm.phone = member.value.phone || ''
  editVisible.value = true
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
.profile-card {
  position: relative;
  background: var(--grad-brand-deep);
  color: #fff;
  border-radius: var(--radius-lg);
  padding: 28px 32px;
  display: flex;
  align-items: center;
  gap: 22px;
  overflow: hidden;
  box-shadow: 0 16px 36px rgba(122, 30, 51, 0.28);
  margin-bottom: 16px;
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

.profile-info {
  position: relative;
  z-index: 2;
  flex: 1;
  min-width: 0;
}

.name-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.nickname {
  font-size: 23px;
  font-weight: 800;
}

.level-tag {
  background: rgba(255, 255, 255, 0.16);
  border-color: rgba(255, 255, 255, 0.3);
  color: #fff;
}

.meta-row {
  display: flex;
  gap: 22px;
  font-size: 13px;
  color: #ffd9cf;
  margin-bottom: 7px;
  flex-wrap: wrap;
}

.meta-row span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.profile-actions {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  gap: 10px;
  flex-shrink: 0;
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

/* ============ 统计条 ============ */
.stat-strip {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}

.mini-stat {
  display: flex;
  align-items: center;
  gap: 12px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  padding: 16px 18px;
  box-shadow: var(--shadow-sm);
}

.mini-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  flex-shrink: 0;
}

.i-points { background: var(--grad-gold); }
.i-level { background: var(--grad-primary); }
.i-safe { background: linear-gradient(135deg, #34d399, #10b981); }

.mini-body {
  display: flex;
  flex-direction: column;
}

.mini-body b {
  font-size: 19px;
  color: var(--mall-text-strong);
  line-height: 1.2;
}

.mini-body span {
  font-size: 12px;
  color: var(--mall-muted);
  margin-top: 2px;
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

@media (max-width: 900px) {
  .profile-card {
    flex-direction: column;
    text-align: center;
    padding: 24px;
  }
  .profile-actions {
    flex-direction: row;
  }
  .stat-strip {
    grid-template-columns: 1fr;
  }
}
</style>
