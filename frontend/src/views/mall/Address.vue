<template>
  <div class="address-page">
    <!-- 页头 -->
    <section class="address-hero fade-up">
      <span class="hero-glow"></span>
      <div class="hero-main">
        <div class="hero-tag"><el-icon><Location /></el-icon> 收货地址</div>
        <h1>管理你的常用收货地址</h1>
        <p>下单时选择地址，运营按此地址发货</p>
      </div>
      <div class="hero-side">
        <div class="hero-count">
          <b>{{ addresses.length }}</b>
          <span>个地址</span>
        </div>
        <el-button type="danger" round class="add-btn" @click="openDialog()">
          <el-icon><Plus /></el-icon> 新增地址
        </el-button>
      </div>
    </section>

    <div v-loading="loading" class="address-list">
      <div
        v-for="addr in addresses"
        :key="addr.id"
        class="address-card fade-up"
        :class="{ 'is-default': addr.isDefault === 1 }"
        :title="fullAddress(addr)"
      >
        <div class="addr-topbar">
          <span v-if="addr.isDefault === 1" class="addr-default-tag">
            <el-icon><StarFilled /></el-icon> 默认
          </span>
          <span v-else class="addr-type-tag">收货地址</span>
          <div class="addr-icons">
            <el-tooltip content="编辑地址" placement="top">
              <el-button circle text size="small" @click.stop="openDialog(addr)">
                <el-icon><Edit /></el-icon>
              </el-button>
            </el-tooltip>
            <el-tooltip content="删除地址" placement="top">
              <el-button circle text size="small" type="danger" @click.stop="handleDelete(addr)">
                <el-icon><Delete /></el-icon>
              </el-button>
            </el-tooltip>
          </div>
        </div>

        <div class="card-main">
          <div class="addr-icon"><el-icon><Location /></el-icon></div>
          <div class="addr-body">
            <div class="addr-top">
              <span class="receiver">{{ addr.receiver }}</span>
              <span class="phone">{{ addr.phone }}</span>
            </div>
            <div class="addr-region">
              {{ addr.province }} {{ addr.city }} {{ addr.district }}
            </div>
            <div class="addr-detail">{{ addr.detail }}</div>
          </div>
        </div>

        <div class="card-actions">
          <span class="addr-hint">
            <el-icon><InfoFilled /></el-icon> 下单时可选择此地址
          </span>
          <el-button
            v-if="addr.isDefault !== 1"
            link
            type="primary"
            @click="handleSetDefault(addr)"
          >
            设为默认
          </el-button>
          <span v-else class="default-hint">
            <el-icon><CircleCheck /></el-icon> 下单默认使用
          </span>
        </div>
      </div>

      <div v-if="addresses.length" class="address-card address-add-card" @click="openDialog()">
        <div class="add-icon"><el-icon><Plus /></el-icon></div>
        <div class="add-title">新增收货地址</div>
        <div class="add-sub">添加常用地址，下单更快捷</div>
      </div>

      <div v-if="!loading && addresses.length === 0" class="empty-wrap">
        <el-empty description="还没有收货地址，新增一个方便下次下单吧">
          <el-button type="danger" round @click="openDialog()">新增地址</el-button>
        </el-empty>
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑收货地址' : '新增收货地址'" width="460px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="收货人">
          <el-input v-model="form.receiver" placeholder="请输入收货人姓名" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="省 / 市">
          <div class="region-row">
            <el-input v-model="form.province" placeholder="省" />
            <el-input v-model="form.city" placeholder="市" />
            <el-input v-model="form.district" placeholder="区 / 县" />
          </div>
        </el-form-item>
        <el-form-item label="详细地址">
          <el-input v-model="form.detail" type="textarea" :rows="2" placeholder="街道、门牌号、楼层等" />
        </el-form-item>
        <el-form-item label="设为默认">
          <el-switch v-model="form.isDefault" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="danger" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deleteAddress,
  getAddressList,
  saveAddress,
  setDefaultAddress,
  updateAddress
} from '@/api'

const addresses = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const form = reactive({
  id: null,
  receiver: '',
  phone: '',
  province: '',
  city: '',
  district: '',
  detail: '',
  isDefault: 0
})

const fullAddress = (addr) =>
  `${addr.province || ''}${addr.city || ''}${addr.district || ''}${addr.detail || ''}`

const load = async () => {
  loading.value = true
  try {
    const res = await getAddressList()
    addresses.value = res.data || []
  } finally {
    loading.value = false
  }
}

const openDialog = (addr) => {
  Object.assign(form, {
    id: addr?.id || null,
    receiver: addr?.receiver || '',
    phone: addr?.phone || '',
    province: addr?.province || '',
    city: addr?.city || '',
    district: addr?.district || '',
    detail: addr?.detail || '',
    isDefault: addr?.isDefault ?? (addresses.value.length === 0 ? 1 : 0)
  })
  dialogVisible.value = true
}

const handleSave = async () => {
  if (!form.receiver || !form.phone || !form.detail) {
    ElMessage.warning('请填写收货人、手机号与详细地址')
    return
  }
  const payload = {
    receiver: form.receiver,
    phone: form.phone,
    province: form.province,
    city: form.city,
    district: form.district,
    detail: form.detail,
    isDefault: form.isDefault
  }
  if (form.id) {
    await updateAddress(form.id, payload)
    ElMessage.success('地址已更新')
  } else {
    await saveAddress(payload)
    ElMessage.success('地址已保存')
  }
  dialogVisible.value = false
  load()
}

const handleSetDefault = async (addr) => {
  await setDefaultAddress(addr.id)
  ElMessage.success('已设为默认地址')
  load()
}

const handleDelete = async (addr) => {
  await ElMessageBox.confirm(`确定删除「${addr.receiver}」的地址吗？`, '提示', { type: 'warning' })
  await deleteAddress(addr.id)
  ElMessage.success('地址已删除')
  load()
}

onMounted(load)
</script>

<style scoped>
/* ============ 页头 ============ */
.address-hero {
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
  margin-bottom: 18px;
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
  font-size: 25px;
  font-weight: 800;
}

.hero-main p {
  margin: 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.8);
}

.hero-side {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 18px;
  flex-shrink: 0;
}

.hero-count {
  display: flex;
  align-items: baseline;
  gap: 5px;
}

.hero-count b {
  font-size: 32px;
  font-weight: 800;
}

.hero-count span {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.72);
}

.add-btn {
  box-shadow: 0 10px 22px rgba(0, 0, 0, 0.22);
}

/* ============ 地址卡 ============ */
.address-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 16px;
  min-height: 200px;
}

.address-card {
  position: relative;
  background: #fff;
  border-radius: var(--radius);
  padding: 18px 20px;
  box-shadow: var(--shadow-sm);
  border: 1px solid var(--mall-border);
  display: flex;
  flex-direction: column;
  gap: 14px;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.address-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-lg);
}

.address-card.is-default {
  border-color: var(--mall-brand);
  border-width: 1.5px;
  background: linear-gradient(180deg, #fff5f2, #fff);
  box-shadow: 0 14px 30px rgba(255, 77, 79, 0.16);
}

.address-card.is-default::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 4px;
  background: var(--grad-brand);
  border-radius: var(--radius) 0 0 var(--radius);
}

/* 卡片顶部：默认标签 + 右上角操作图标 */
.addr-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.addr-default-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 22px;
  padding: 0 9px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  background: var(--grad-brand);
  border: 1px solid transparent;
  box-shadow: 0 4px 10px rgba(255, 77, 79, 0.28);
}

.addr-type-tag {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  color: var(--mall-sub-text);
  background: #f4f6fb;
  border: 1px solid var(--mall-border);
}

.addr-icons {
  display: flex;
  align-items: center;
  gap: 2px;
  margin: -4px -6px 0 0;
}

.addr-icons :deep(.el-button) {
  color: var(--mall-muted);
}

.addr-icons :deep(.el-button:hover) {
  color: var(--mall-brand);
  background: #fff1f0;
}

.addr-icons :deep(.el-button.el-button--danger:hover) {
  color: var(--mall-brand);
}

.addr-region {
  font-size: 12px;
  color: var(--mall-muted);
  margin-bottom: 4px;
}

.card-main {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.addr-icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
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
  font-size: 15px;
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
  line-height: 1.7;
}

.card-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  border-top: 1px dashed var(--mall-border);
  padding-top: 10px;
}

.addr-hint {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  color: var(--mall-muted);
}

.default-hint {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  font-weight: 600;
  color: #389e0d;
}

/* 虚线新增卡片 */
.address-add-card {
  align-items: center;
  justify-content: center;
  text-align: center;
  gap: 8px;
  min-height: 190px;
  border: 1.5px dashed #d5dce7;
  background: #fcfdff;
  cursor: pointer;
}

.address-add-card:hover {
  transform: translateY(-3px);
  border-color: var(--mall-brand);
  background: #fffaf9;
  box-shadow: 0 12px 26px rgba(255, 77, 79, 0.1);
}

.add-icon {
  width: 46px;
  height: 46px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  color: var(--mall-brand);
  background: #fff1f0;
  border: 1px dashed #ffb8b1;
}

.add-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.add-sub {
  font-size: 12px;
  color: var(--mall-muted);
}

.empty-wrap {
  background: #fff;
  border-radius: var(--radius);
  border: 1px solid var(--mall-border);
  box-shadow: var(--shadow-sm);
  padding: 30px 20px;
  grid-column: 1 / -1;
}

.region-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

@media (max-width: 900px) {
  .address-hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px;
  }
}
</style>
