<template>
  <div class="member-page">
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">会员管理</h2>
        <p class="page-desc">维护会员资料、等级与状态，会员 ID 同时作为订单分库分表的分片键</p>
      </div>
      <div class="member-head-actions">
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
        <el-button :icon="Download" @click="handleExport">导出</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增会员</el-button>
      </div>
    </div>

    <el-row :gutter="16" class="fade-up fade-up-1">
      <!-- 左侧窄栏：概览 + 等级分布 + 快捷卡 -->
      <el-col :xs="24" :md="7" :lg="6">
        <div class="mall-card member-overview">
          <div class="member-card-head">
            <span class="member-card-title">会员概览</span>
            <span class="tag-soft blue">实时</span>
          </div>
          <div class="member-overview-main">
            <span class="member-overview-num">{{ total }}</span>
            <span class="member-overview-unit">位会员</span>
          </div>
          <div class="member-overview-sub">
            当前页正常 {{ normalCount }} 位 · 禁用 {{ disabledCount }} 位
          </div>
          <div class="member-overview-split">
            <div class="member-overview-cell">
              <span class="member-overview-label">黄金及以上</span>
              <b>{{ highLevelCount }}</b>
            </div>
            <div class="member-overview-cell">
              <span class="member-overview-label">平均积分</span>
              <b>{{ avgPoints }}</b>
            </div>
          </div>
        </div>

        <div class="mall-card member-level-card">
          <div class="member-card-head">
            <span class="member-card-title">等级分布</span>
            <span class="member-card-sub">当前页统计</span>
          </div>
          <div v-if="!list.length" class="member-empty">暂无会员数据</div>
          <div v-else class="member-level-list">
            <div v-for="item in levelStats" :key="item.level" class="member-level-item">
              <div class="member-level-top">
                <span class="member-level-name">
                  <i class="member-level-dot" :style="{ background: item.color }"></i>
                  {{ item.label }}
                </span>
                <span class="member-level-count">{{ item.count }} 人</span>
              </div>
              <div class="member-level-bar">
                <div
                  class="member-level-bar-inner"
                  :style="{ width: item.percent + '%', background: item.color }"
                ></div>
              </div>
            </div>
          </div>
          <el-button class="member-level-btn" :icon="DataLine" @click="showLevelDemo">
            查看等级规则
          </el-button>
        </div>

        <div class="member-quick-card">
          <span class="member-quick-icon">
            <el-icon :size="22"><UserFilled /></el-icon>
          </span>
          <div class="member-quick-title">邀请新会员</div>
          <div class="member-quick-desc">快速录入会员资料，自动生成积分账户</div>
          <el-button type="primary" :icon="Plus" @click="openCreate">新增会员</el-button>
        </div>
      </el-col>

      <!-- 右侧主区：筛选 + 会员表格 -->
      <el-col :xs="24" :md="17" :lg="18">
        <div class="mall-card member-filter-card">
          <div class="member-card-head">
            <span class="member-card-title">筛选条件</span>
            <span class="member-card-sub">按关键字、等级与状态查找会员</span>
          </div>
          <el-form :inline="true" :model="query" class="search-form member-search-form">
            <el-form-item label="关键字">
              <el-input
                v-model="query.keyword"
                placeholder="账号 / 昵称 / 手机号"
                clearable
                style="width: 200px"
                @keyup.enter="handleSearch"
              />
            </el-form-item>
            <el-form-item label="等级">
              <el-select v-model="query.level" clearable placeholder="全部等级" style="width: 130px">
                <el-option v-for="(v, k) in MEMBER_LEVEL" :key="k" :label="v.label" :value="Number(k)" />
              </el-select>
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
                <el-option label="正常" :value="1" />
                <el-option label="禁用" :value="0" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
              <el-button :icon="Refresh" @click="handleReset">重置</el-button>
            </el-form-item>
          </el-form>
        </div>

        <div class="mall-card member-table-card">
          <div class="member-list-head">
            <div class="member-list-title">
              会员列表
              <span class="tag-soft blue">共 {{ total }} 条</span>
            </div>
            <ViewToggle v-model="viewMode" />
          </div>

          <FilterTags :tags="activeTags" @remove="removeTag" @clear="handleReset" />
          <div class="list-total text-muted">共 {{ total }} 条</div>

          <!-- 卡片视图 -->
          <div v-if="viewMode === 'card'" v-loading="loading" class="member-card-grid">
            <template v-if="list.length">
              <div v-for="row in list" :key="row.id" class="member-card-item fade-up">
                <div class="member-card-top">
                  <div class="member-card-avatar">
                    <el-avatar v-if="row.avatar" :size="56" :src="row.avatar" />
                    <div v-else class="member-card-avatar-fallback">
                      {{ (row.nickname || row.username || '?').slice(0, 1) }}
                    </div>
                  </div>
                  <span class="member-card-id">ID {{ row.id }}</span>
                </div>
                <div class="member-card-name-row">
                  <span class="member-card-nickname">{{ row.nickname || '-' }}</span>
                  <el-tag :type="MEMBER_LEVEL[row.level]?.type" size="small" effect="plain">
                    {{ MEMBER_LEVEL[row.level]?.label || '普通会员' }}
                  </el-tag>
                </div>
                <div class="member-card-account">账号：{{ row.username || '-' }}</div>
                <div class="member-card-info">
                  <div class="member-card-info-item">
                    <el-icon><Phone /></el-icon>
                    <span>{{ row.phone || '-' }}</span>
                  </div>
                  <div class="member-card-info-item">
                    <el-icon><Coin /></el-icon>
                    <span>{{ row.points ?? 0 }} 积分</span>
                  </div>
                  <div class="member-card-info-item">
                    <el-icon><Calendar /></el-icon>
                    <span>{{ formatDateTime(row.registerTime) }}</span>
                  </div>
                </div>
                <div class="member-card-status">
                  <span>账户状态</span>
                  <el-switch
                    :model-value="row.status === 1"
                    @change="(val) => toggleStatus(row, val)"
                  />
                </div>
                <div class="member-card-actions">
                  <el-button size="small" type="primary" plain @click="openEdit(row)">编辑</el-button>
                  <el-button size="small" type="danger" plain @click="handleDelete(row)">删除</el-button>
                </div>
              </div>
            </template>
            <el-empty v-else description="暂无会员数据，点击右上角「新增会员」添加" :image-size="90" />
          </div>

          <el-table v-else v-loading="loading" :data="list" border stripe>
            <template #empty>
              <el-empty description="暂无会员数据，点击右上角「新增会员」添加" :image-size="90" />
            </template>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column label="头像" width="80">
              <template #default="{ row }">
                <el-avatar :size="38" :src="row.avatar">{{ row.nickname?.slice(0, 1) }}</el-avatar>
              </template>
            </el-table-column>
            <el-table-column prop="username" label="账号" width="130" />
            <el-table-column prop="nickname" label="昵称" width="130" />
            <el-table-column prop="phone" label="手机号" width="130" />
            <el-table-column label="等级" width="110">
              <template #default="{ row }">
                <el-tag :type="MEMBER_LEVEL[row.level]?.type" size="small" effect="plain">
                  {{ MEMBER_LEVEL[row.level]?.label || '普通会员' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="points" label="积分" width="90" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-switch
                  :model-value="row.status === 1"
                  @change="(val) => toggleStatus(row, val)"
                />
              </template>
            </el-table-column>
            <el-table-column label="注册时间" width="170">
              <template #default="{ row }">{{ formatDateTime(row.registerTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="table-footer">
            <el-pagination
              v-model:current-page="query.pageNum"
              v-model:page-size="query.pageSize"
              :page-sizes="[10, 20, 50]"
              :total="total"
              layout="total, sizes, prev, pager, next, jumper"
              background
              @size-change="handlePageChange"
              @current-change="handlePageChange"
            />
          </div>
        </div>
      </el-col>
    </el-row>

    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑会员' : '新增会员'"
      width="560px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="86px">
        <div class="avatar-row">
          <ImageUpload v-model="form.avatar" dir="avatar" :size="90" tip="会员头像" />
        </div>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="账号" prop="username">
              <el-input v-model="form.username" placeholder="登录账号" :disabled="!!form.id" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="form.nickname" placeholder="昵称" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" placeholder="手机号" maxlength="11" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="会员等级">
              <el-select v-model="form.level" style="width: 100%">
                <el-option v-for="(v, k) in MEMBER_LEVEL" :key="k" :label="v.label" :value="Number(k)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="积分">
              <el-input-number v-model="form.points" :min="0" :step="100" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">正常</el-radio>
                <el-radio :value="0">禁用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, Coin, DataLine, Download, Phone, Plus, Refresh, Search } from '@element-plus/icons-vue'
import ImageUpload from '@/components/ImageUpload.vue'
import FilterTags from '@/components/FilterTags.vue'
import ViewToggle from '@/components/ViewToggle.vue'
import { readFilterFromUrl, writeFilterToUrl } from '@/composables/useFilterUrl'
import {
  changeMemberStatus,
  deleteMember,
  getMemberPage,
  saveMember,
  updateMember
} from '@/api'
import { formatDateTime, MEMBER_LEVEL } from '@/utils/format'

const loading = ref(false)
const viewMode = ref('card')
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref()

const route = useRoute()
const router = useRouter()

const defaultQuery = { pageNum: 1, pageSize: 10, keyword: '', level: null, status: null }

const query = reactive({ ...defaultQuery })

// 刷新或从分享链接进入时，用地址栏参数还原筛选条件
Object.assign(query, readFilterFromUrl(route.query, defaultQuery))

// 左侧概览：基于当前页数据统计
const normalCount = computed(() => list.value.filter((m) => m.status === 1).length)
const disabledCount = computed(() => list.value.filter((m) => m.status === 0).length)
const highLevelCount = computed(() => list.value.filter((m) => Number(m.level) >= 3).length)
const avgPoints = computed(() => {
  if (!list.value.length) return 0
  const sum = list.value.reduce((acc, m) => acc + Number(m.points || 0), 0)
  return Math.round(sum / list.value.length)
})

// 等级分布：按当前页会员等级计算占比
const LEVEL_COLOR = { 1: '#9aa5b4', 2: '#8fb8e8', 3: '#f0b429', 4: '#ff4d4f' }
const levelStats = computed(() => {
  const pageSize = list.value.length || 1
  return Object.entries(MEMBER_LEVEL).map(([key, meta]) => {
    const level = Number(key)
    const count = list.value.filter((m) => Number(m.level) === level).length
    return {
      level,
      label: meta.label,
      count,
      percent: Math.round((count / pageSize) * 100),
      color: LEVEL_COLOR[level] || '#c0c9d8'
    }
  })
})

// 当前生效的筛选条件（用于 FilterTags 回显）
const activeTags = computed(() => {
  const tags = []
  if (query.keyword) tags.push({ key: 'keyword', label: `关键字：${query.keyword}` })
  if (query.level !== null && query.level !== '') {
    tags.push({ key: 'level', label: `等级：${MEMBER_LEVEL[query.level]?.label || query.level}` })
  }
  if (query.status === 0 || query.status === 1) {
    tags.push({ key: 'status', label: `状态：${query.status === 1 ? '正常' : '禁用'}` })
  }
  return tags
})

const defaultForm = () => ({
  id: null,
  username: '',
  nickname: '',
  phone: '',
  avatar: '',
  level: 1,
  points: 0,
  status: 1
})

const form = ref(defaultForm())

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  phone: [{ pattern: /^1\d{10}$/, message: '手机号格式不正确', trigger: 'blur' }]
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getMemberPage({ ...query })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.pageNum = 1
  writeFilterToUrl(router, query, defaultQuery)
  loadData()
}

const handleReset = () => {
  Object.assign(query, defaultQuery)
  writeFilterToUrl(router, query, defaultQuery)
  loadData()
}

// 分页变化：页码不写入地址栏，但保持筛选条件同步
const handlePageChange = () => {
  writeFilterToUrl(router, query, defaultQuery)
  loadData()
}

// 移除单个筛选条件：重置为默认值后重新查询
const removeTag = (key) => {
  query[key] = defaultQuery[key]
  handleSearch()
}

const handleExport = () => {
  ElMessage.info('演示功能')
}

const showLevelDemo = () => {
  ElMessage.info('演示功能')
}

const openCreate = () => {
  form.value = defaultForm()
  dialogVisible.value = true
}

const openEdit = (row) => {
  form.value = { ...row }
  dialogVisible.value = true
}

const toggleStatus = async (row, val) => {
  await changeMemberStatus(row.id, val ? 1 : 0)
  ElMessage.success(val ? '会员已启用' : '会员已禁用')
  loadData()
}

const handleDelete = async (row) => {
  await ElMessageBox.confirm(`确定删除会员「${row.nickname}」吗？`, '提示', { type: 'warning' })
  await deleteMember(row.id)
  ElMessage.success('删除成功')
  loadData()
}

const handleSubmit = async () => {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const payload = {
      username: form.value.username,
      nickname: form.value.nickname,
      phone: form.value.phone,
      avatar: form.value.avatar,
      level: form.value.level,
      points: form.value.points,
      status: form.value.status
    }
    if (form.value.id) {
      await updateMember(form.value.id, payload)
      ElMessage.success('修改成功')
    } else {
      await saveMember(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    submitting.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.member-page {
  padding-bottom: 8px;
}

.member-head-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.member-head-actions .el-button + .el-button {
  margin-left: 0;
}

/* ============ 通用小标题 ============ */
.member-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 14px;
}

.member-card-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.member-card-sub {
  font-size: 11px;
  color: var(--mall-muted);
}

/* ============ 左侧：概览 ============ */
.member-overview {
  margin-bottom: 16px;
  background: linear-gradient(135deg, #ffffff 0%, #f3f7ff 100%);
  border-color: #e2ebfb;
}

.member-overview-main {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.member-overview-num {
  font-size: 34px;
  font-weight: 800;
  line-height: 1.1;
  color: var(--mall-primary);
}

.member-overview-unit {
  font-size: 12px;
  color: var(--mall-sub-text);
}

.member-overview-sub {
  margin-top: 6px;
  font-size: 12px;
  color: var(--mall-muted);
}

.member-overview-split {
  display: flex;
  gap: 10px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed var(--mall-border);
}

.member-overview-cell {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.member-overview-label {
  font-size: 11px;
  color: var(--mall-muted);
}

.member-overview-cell b {
  font-size: 17px;
  font-weight: 700;
  color: var(--mall-text);
}

/* ============ 左侧：等级分布 ============ */
.member-level-card {
  margin-bottom: 16px;
}

.member-empty {
  padding: 20px 0;
  text-align: center;
  font-size: 12px;
  color: var(--mall-muted);
}

.member-level-list {
  display: flex;
  flex-direction: column;
  gap: 13px;
}

.member-level-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.member-level-name {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--mall-text);
}

.member-level-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}

.member-level-count {
  font-size: 11px;
  color: var(--mall-muted);
}

.member-level-bar {
  height: 6px;
  border-radius: 6px;
  background: #f0f3f9;
  overflow: hidden;
}

.member-level-bar-inner {
  height: 100%;
  border-radius: 6px;
  transition: width 0.4s ease;
}

.member-level-btn {
  width: 100%;
  margin-top: 16px;
}

/* ============ 左侧：邀请快捷卡 ============ */
.member-quick-card {
  position: relative;
  padding: 20px;
  border-radius: var(--radius);
  background: var(--grad-primary);
  color: #fff;
  overflow: hidden;
  box-shadow: 0 14px 28px rgba(47, 111, 235, 0.24);
}

.member-quick-card::after {
  content: '';
  position: absolute;
  width: 150px;
  height: 150px;
  right: -60px;
  top: -70px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.18);
}

.member-quick-icon {
  position: relative;
  z-index: 1;
  width: 44px;
  height: 44px;
  border-radius: 13px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, 0.2);
  border: 1px solid rgba(255, 255, 255, 0.28);
  margin-bottom: 12px;
}

.member-quick-title {
  position: relative;
  z-index: 1;
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 5px;
}

.member-quick-desc {
  position: relative;
  z-index: 1;
  font-size: 12px;
  line-height: 1.6;
  color: rgba(255, 255, 255, 0.82);
  margin-bottom: 14px;
}

.member-quick-card :deep(.el-button--primary) {
  position: relative;
  z-index: 1;
  background: #fff;
  border-color: #fff;
  color: var(--mall-primary);
  font-weight: 600;
  box-shadow: none;
}

/* ============ 右侧：筛选与表格 ============ */
.member-filter-card {
  margin-bottom: 16px;
}

.member-search-form :deep(.el-form-item) {
  margin-bottom: 6px;
}

.member-list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.member-list-title {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.list-total {
  margin-bottom: 10px;
}

.avatar-row {
  display: flex;
  justify-content: center;
  margin-bottom: 10px;
}

@media (max-width: 992px) {
  .member-level-card {
    margin-bottom: 16px;
  }

  .member-quick-card {
    margin-bottom: 16px;
  }
}

/* ============ 会员卡片视图 ============ */
.member-card-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 14px;
  min-height: 200px;
}

.member-card-item {
  background: var(--mall-card);
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  padding: 16px;
  display: flex;
  flex-direction: column;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.member-card-item:hover {
  transform: translateY(-4px);
  box-shadow: var(--shadow-lg);
}

.member-card-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.member-card-avatar {
  width: 56px;
  height: 56px;
}

.member-card-avatar-fallback {
  width: 56px;
  height: 56px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  font-weight: 700;
  color: #fff;
  background: var(--grad-primary);
}

.member-card-id {
  font-size: 11px;
  color: var(--mall-muted);
}

.member-card-name-row {
  margin-top: 10px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.member-card-nickname {
  font-size: 15px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.member-card-account {
  margin-top: 3px;
  font-size: 12px;
  color: var(--mall-sub-text);
}

.member-card-info {
  margin-top: 10px;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.member-card-info-item {
  font-size: 12px;
  color: var(--mall-text);
  display: flex;
  align-items: center;
  gap: 5px;
}

.member-card-info-item .el-icon {
  color: var(--mall-muted);
}

.member-card-status {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed var(--mall-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--mall-sub-text);
}

.member-card-actions {
  margin-top: 10px;
  display: flex;
  gap: 6px;
}

.member-card-actions .el-button {
  flex: 1;
}
</style>
