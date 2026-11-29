<template>
  <div>
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">优惠券管理</h2>
        <p class="page-desc">
          运营端维护优惠券并上下架；会员领取时使用 Redisson 防重锁 + 数据库原子扣减防止超发
        </p>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="mall-card fade-up fade-up-1">
      <!-- 优惠券管理 -->
      <el-tab-pane label="优惠券列表" name="list">
        <div class="toolbar">
          <el-form :inline="true" :model="query" class="search-form">
            <el-form-item label="券名称">
              <el-input v-model="query.name" placeholder="请输入名称" clearable style="width: 170px" />
            </el-form-item>
            <el-form-item label="类型">
              <el-select v-model="query.type" clearable placeholder="全部" style="width: 120px">
                <el-option label="满减券" :value="1" />
                <el-option label="折扣券" :value="2" />
              </el-select>
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
                <el-option label="待上架" :value="0" />
                <el-option label="已上架" :value="1" />
                <el-option label="已下架" :value="2" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
              <el-button :icon="Refresh" @click="handleReset">重置</el-button>
            </el-form-item>
          </el-form>
          <div class="spacer"></div>
          <el-button type="primary" :icon="Plus" @click="openCreate">新增优惠券</el-button>
        </div>

        <el-table v-loading="loading" :data="list" border stripe>
          <template #empty>
            <el-empty description="暂无优惠券，点击右上角「新增优惠券」创建" :image-size="90" />
          </template>
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="name" label="券名称" min-width="170" show-overflow-tooltip />
          <el-table-column label="类型" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.type === 1 ? 'danger' : 'warning'" effect="plain">
                {{ row.type === 1 ? '满减券' : '折扣券' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="优惠力度" width="110">
            <template #default="{ row }">
              <span class="money">
                {{ row.type === 1 ? '¥' + formatMoney(row.amount) : (Number(row.discount) * 10).toFixed(1) + ' 折' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="使用门槛" width="110">
            <template #default="{ row }">
              {{ Number(row.threshold) > 0 ? '满 ¥' + formatMoney(row.threshold) : '无门槛' }}
            </template>
          </el-table-column>
          <el-table-column label="适用范围" width="120">
            <template #default="{ row }">
              <el-tag :type="row.targetType === 1 ? 'danger' : 'success'" size="small" effect="plain">
                {{ row.targetType === 1 ? '指定会员' : '全员可领' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="发放进度" width="170">
            <template #default="{ row }">
              <div class="progress-box">
                <el-progress
                  :percentage="percent(row)"
                  :stroke-width="8"
                  :show-text="false"
                  :color="percent(row) >= 100 ? '#f56c6c' : '#2f6feb'"
                />
                <span class="progress-text">{{ row.received }}/{{ row.total }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="有效期" width="210">
            <template #default="{ row }">
              <div class="time-cell">{{ formatDate(row.startTime) }} ~ {{ formatDate(row.endTime) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="SHELF_STATUS[row.status]?.type" size="small">
                {{ SHELF_STATUS[row.status]?.label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button
                link
                :type="row.status === 1 ? 'warning' : 'success'"
                @click="toggleStatus(row)"
              >
                {{ row.status === 1 ? '下架' : '上架' }}
              </el-button>
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="success" @click="openReceive(row)">会员领取</el-button>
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
            layout="total, sizes, prev, pager, next"
            background
            @size-change="loadData"
            @current-change="loadData"
          />
        </div>
      </el-tab-pane>

      <!-- 领取记录 -->
      <el-tab-pane label="领取记录" name="records">
        <div class="toolbar">
          <el-form :inline="true" :model="recordQuery" class="search-form">
            <el-form-item label="会员">
              <el-select v-model="recordQuery.memberId" clearable placeholder="全部会员" style="width: 180px">
                <el-option
                  v-for="m in members"
                  :key="m.id"
                  :label="`${m.nickname}（ID:${m.id}）`"
                  :value="m.id"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="使用状态">
              <el-select v-model="recordQuery.status" clearable placeholder="全部" style="width: 120px">
                <el-option label="未使用" :value="0" />
                <el-option label="已使用" :value="1" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Search" @click="searchRecords">查询</el-button>
              <el-button :icon="Refresh" @click="resetRecords">重置</el-button>
            </el-form-item>
          </el-form>
        </div>

        <el-table v-loading="recordLoading" :data="records" border stripe>
          <template #empty>
            <el-empty description="暂无领取记录" :image-size="80" />
          </template>
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="memberId" label="会员ID" width="90" />
          <el-table-column prop="couponName" label="优惠券" min-width="180" />
          <el-table-column label="面额" width="110">
            <template #default="{ row }">
              <span class="money">¥{{ formatMoney(row.amount) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="门槛" width="110">
            <template #default="{ row }">
              {{ Number(row.threshold) > 0 ? '满 ¥' + formatMoney(row.threshold) : '无门槛' }}
            </template>
          </el-table-column>
          <el-table-column label="使用状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
                {{ row.status === 1 ? '已使用' : '未使用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="领取时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.receiveTime) }}</template>
          </el-table-column>
          <el-table-column label="使用时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.useTime) }}</template>
          </el-table-column>
        </el-table>

        <div class="table-footer">
          <el-pagination
            v-model:current-page="recordQuery.pageNum"
            v-model:page-size="recordQuery.pageSize"
            :page-sizes="[10, 20, 50]"
            :total="recordTotal"
            layout="total, sizes, prev, pager, next"
            background
            @size-change="loadRecords"
            @current-change="loadRecords"
          />
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 新增/编辑优惠券 -->
    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑优惠券' : '新增优惠券'"
      width="640px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="券名称" prop="name">
          <el-input v-model="form.name" placeholder="如 新人专享 20 元券" maxlength="40" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="券类型" prop="type">
              <el-radio-group v-model="form.type">
                <el-radio :value="1">满减券</el-radio>
                <el-radio :value="2">折扣券</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="form.type === 1" label="减免金额" prop="amount">
              <el-input-number
                v-model="form.amount"
                :min="1"
                :precision="2"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
            <el-form-item v-else label="折扣率" prop="discount">
              <el-input-number
                v-model="form.discount"
                :min="0.1"
                :max="0.99"
                :step="0.05"
                :precision="2"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="使用门槛">
              <el-input-number
                v-model="form.threshold"
                :min="0"
                :precision="2"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="发放总量" prop="total">
              <el-input-number
                v-model="form.total"
                :min="1"
                :step="100"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="每人限领">
              <el-input-number v-model="form.perLimit" :min="1" :max="10" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="上架状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">立即上架</el-radio>
                <el-radio :value="0">暂存</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="有效期" prop="range">
              <el-date-picker
                v-model="form.range"
                type="datetimerange"
                range-separator="至"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
                value-format="YYYY-MM-DDTHH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="适用范围">
              <el-radio-group v-model="form.targetType">
                <el-radio :value="0">全员可领</el-radio>
                <el-radio :value="1">指定会员</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="form.targetType === 1" :span="24">
            <el-form-item label="指定会员">
              <el-select
                v-model="form.targetMemberIds"
                multiple
                filterable
                placeholder="选择可领取该券的会员"
                style="width: 100%"
              >
                <el-option
                  v-for="m in members"
                  :key="m.id"
                  :label="`${m.nickname}（ID:${m.id}）`"
                  :value="m.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="使用说明">
              <el-input
                v-model="form.description"
                type="textarea"
                :rows="2"
                maxlength="200"
                show-word-limit
                placeholder="优惠券使用说明"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 会员领取 -->
    <el-dialog v-model="receiveVisible" title="模拟会员领取" width="440px" destroy-on-close>
      <el-alert
        :title="`优惠券：${receiveCoupon?.name || ''}`"
        type="info"
        :closable="false"
        show-icon
        class="mb16"
      />
      <el-form label-width="80px">
        <el-form-item label="领取会员">
          <el-select v-model="receiveMemberId" placeholder="请选择会员" style="width: 100%">
            <el-option
              v-for="m in members"
              :key="m.id"
              :label="`${m.nickname}（ID:${m.id}）`"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <div class="receive-tip">
          领取请求会经过 Redisson 防重锁（3 秒内不可重复提交），库存通过
          <code>UPDATE ... WHERE received &lt; total</code> 原子扣减。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="receiveVisible = false">取消</el-button>
        <el-button type="primary" :loading="receiving" @click="submitReceive">确认领取</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  changeCouponStatus,
  deleteCoupon,
  getCouponPage,
  getMemberOptions,
  getUserCouponPage,
  receiveCoupon as receiveCouponApi,
  saveCoupon,
  updateCoupon
} from '@/api'
import { formatDate, formatDateTime, formatMoney, ORDER_STATUS, SHELF_STATUS } from '@/utils/format'

const activeTab = ref('list')
const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref()
const members = ref([])

const query = reactive({ pageNum: 1, pageSize: 10, name: '', type: null, status: null })

const defaultForm = () => ({
  id: null,
  name: '',
  type: 1,
  amount: 10,
  discount: 0.9,
  threshold: 0,
  total: 1000,
  perLimit: 1,
  status: 1,
  targetType: 0,
  targetMemberIds: [],
  range: [],
  description: ''
})

const form = ref(defaultForm())

const rules = {
  name: [{ required: true, message: '请输入券名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择券类型', trigger: 'change' }],
  amount: [{ required: true, message: '请输入减免金额', trigger: 'blur' }],
  total: [{ required: true, message: '请输入发放总量', trigger: 'blur' }],
  range: [{ required: true, message: '请选择有效期', trigger: 'change' }]
}

const percent = (row) => {
  if (!row.total) return 0
  return Math.min(100, Math.round((Number(row.received || 0) / Number(row.total)) * 100))
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getCouponPage({ ...query })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.pageNum = 1
  loadData()
}

const handleReset = () => {
  Object.assign(query, { pageNum: 1, pageSize: 10, name: '', type: null, status: null })
  loadData()
}

const openCreate = () => {
  form.value = defaultForm()
  dialogVisible.value = true
}

const openEdit = (row) => {
  form.value = {
    ...row,
    targetType: row.targetType ?? 0,
    targetMemberIds: row.targetMemberIds
      ? String(row.targetMemberIds).split(',').filter(Boolean).map((id) => Number(id))
      : [],
    range: row.startTime && row.endTime ? [row.startTime, row.endTime] : []
  }
  dialogVisible.value = true
}

const toggleStatus = async (row) => {
  const next = row.status === 1 ? 2 : 1
  await changeCouponStatus(row.id, next)
  ElMessage.success(next === 1 ? '优惠券已上架' : '优惠券已下架')
  loadData()
}

const handleDelete = async (row) => {
  await ElMessageBox.confirm(`确定删除优惠券「${row.name}」吗？`, '提示', { type: 'warning' })
  await deleteCoupon(row.id)
  ElMessage.success('删除成功')
  loadData()
}

const handleSubmit = async () => {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (!form.value.range || form.value.range.length !== 2) {
    ElMessage.warning('请选择优惠券有效期')
    return
  }
  if (form.value.targetType === 1 && (!form.value.targetMemberIds || !form.value.targetMemberIds.length)) {
    ElMessage.warning('指定会员券请至少选择一个会员')
    return
  }
  submitting.value = true
  try {
    const payload = {
      name: form.value.name,
      type: form.value.type,
      amount: form.value.amount,
      discount: form.value.type === 2 ? form.value.discount : null,
      threshold: form.value.threshold,
      total: form.value.total,
      perLimit: form.value.perLimit,
      status: form.value.status,
      targetType: form.value.targetType,
      targetMemberIds:
        form.value.targetType === 1 ? form.value.targetMemberIds.join(',') : null,
      startTime: form.value.range[0],
      endTime: form.value.range[1],
      description: form.value.description
    }
    if (form.value.id) {
      await updateCoupon(form.value.id, payload)
      ElMessage.success('修改成功')
    } else {
      await saveCoupon(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    submitting.value = false
  }
}

/* ============ 会员领取 ============ */
const receiveVisible = ref(false)
const receiving = ref(false)
const receiveCoupon = ref(null)
const receiveMemberId = ref(null)

const openReceive = async (row) => {
  receiveCoupon.value = row
  receiveMemberId.value = members.value[0]?.id || null
  receiveVisible.value = true
}

const submitReceive = async () => {
  if (!receiveMemberId.value) {
    ElMessage.warning('请选择领取会员')
    return
  }
  receiving.value = true
  try {
    await receiveCouponApi(receiveCoupon.value.id, receiveMemberId.value)
    ElMessage.success('领取成功，可在「领取记录」查看')
    receiveVisible.value = false
    loadData()
    loadRecords()
  } finally {
    receiving.value = false
  }
}

/* ============ 领取记录 ============ */
const recordLoading = ref(false)
const records = ref([])
const recordTotal = ref(0)
const recordQuery = reactive({ pageNum: 1, pageSize: 10, memberId: null, status: null })

const loadRecords = async () => {
  recordLoading.value = true
  try {
    const res = await getUserCouponPage({ ...recordQuery })
    records.value = res.data.records || []
    recordTotal.value = res.data.total || 0
  } finally {
    recordLoading.value = false
  }
}

const searchRecords = () => {
  recordQuery.pageNum = 1
  loadRecords()
}

const resetRecords = () => {
  Object.assign(recordQuery, { pageNum: 1, pageSize: 10, memberId: null, status: null })
  loadRecords()
}

onMounted(async () => {
  const res = await getMemberOptions()
  members.value = res.data || []
  await Promise.all([loadData(), loadRecords()])
})
</script>

<style scoped>
.page-head {
  margin-bottom: 16px;
}

.toolbar {
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 14px 16px 4px;
}

.search-form :deep(.el-form-item) {
  margin-bottom: 10px;
}

.table-footer {
  margin-top: 18px;
}

.progress-box {
  display: flex;
  align-items: center;
  gap: 8px;
}

.progress-box :deep(.el-progress) {
  flex: 1;
}

.progress-text {
  font-size: 12px;
  color: #7b8794;
  white-space: nowrap;
}

.time-cell {
  font-size: 12px;
  color: #7b8794;
}

.mb16 {
  margin-bottom: 16px;
}

.receive-tip {
  font-size: 12px;
  color: #8a94a6;
  line-height: 1.8;
  background: #f7f9fd;
  border-radius: 8px;
  padding: 10px 12px;
}

.receive-tip code {
  color: #2f6feb;
}
</style>
