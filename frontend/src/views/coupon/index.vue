<template>
  <div class="coupon-page">
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">优惠券管理</h2>
        <p class="page-desc">
          运营端维护优惠券并上下架；会员领取时使用 Redisson 防重锁 + 数据库原子扣减防止超发
        </p>
      </div>
      <div class="page-actions">
        <el-button :icon="Refresh" @click="loadData">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增优惠券</el-button>
      </div>
    </div>

    <!-- 概览统计 -->
    <div class="coupon-stats fade-up fade-up-1">
      <div class="stat-item">
        <div class="stat-icon stat-icon-blue"><el-icon><Tickets /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ stats.total }}</div>
          <div class="stat-label">优惠券总数</div>
        </div>
      </div>
      <div class="stat-item">
        <div class="stat-icon stat-icon-green"><el-icon><CircleCheck /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ stats.online }}</div>
          <div class="stat-label">当前页已上架</div>
        </div>
      </div>
      <div class="stat-item">
        <div class="stat-icon stat-icon-orange"><el-icon><Present /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ stats.received }}</div>
          <div class="stat-label">当前页已领取</div>
        </div>
      </div>
      <div class="stat-item">
        <div class="stat-icon stat-icon-red"><el-icon><Wallet /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ stats.stock }}</div>
          <div class="stat-label">当前页发放总量</div>
        </div>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="mall-card fade-up fade-up-2 coupon-tabs">
      <!-- 优惠券管理 -->
      <el-tab-pane label="优惠券列表" name="list">
        <div class="filter-card">
          <el-form :inline="true" :model="query" class="search-form">
            <el-form-item label="券名称">
              <el-input
                v-model="query.name"
                placeholder="请输入名称"
                clearable
                style="width: 170px"
                @keyup.enter="handleSearch"
              />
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
        </div>

        <FilterTags :tags="activeTags" @remove="removeTag" @clear="handleReset" />

        <div class="list-bar">
          <div class="list-total text-muted">共 {{ total }} 条</div>
          <div class="batch-actions">
            <ViewToggle v-model="viewMode" />
            <span class="selection-tip">已选 {{ selectedRows.length }} 项</span>
            <el-button
              size="small"
              type="success"
              plain
              :disabled="!selectedRows.length"
              @click="batchShelf(1)"
            >
              批量上架
            </el-button>
            <el-button
              size="small"
              type="warning"
              plain
              :disabled="!selectedRows.length"
              @click="batchShelf(2)"
            >
              批量下架
            </el-button>
          </div>
        </div>

        <div class="coupon-layout">
          <!-- 券面预览 -->
          <div class="coupon-preview">
            <div class="preview-head">
              <span class="preview-title">券面预览</span>
              <span class="text-muted">点击表格行可切换</span>
            </div>

            <div v-if="previewCoupon" class="coupon-ticket">
              <div class="ticket-top">
                <div class="ticket-amount">
                  <template v-if="previewCoupon.type === 1">
                    <span class="ticket-symbol">¥</span>
                    <span class="ticket-value">{{ formatMoney(previewCoupon.amount) }}</span>
                  </template>
                  <template v-else>
                    <span class="ticket-value">{{ (Number(previewCoupon.discount) * 10).toFixed(1) }}</span>
                    <span class="ticket-symbol">折</span>
                  </template>
                </div>
                <div class="ticket-threshold">
                  {{ Number(previewCoupon.threshold) > 0 ? '满 ¥' + formatMoney(previewCoupon.threshold) + ' 可用' : '无门槛使用' }}
                </div>
                <div class="ticket-name">{{ previewCoupon.name }}</div>
              </div>

              <div class="ticket-divider">
                <span class="notch notch-left"></span>
                <span class="dash-line"></span>
                <span class="notch notch-right"></span>
              </div>

              <div class="ticket-bottom">
                <div class="ticket-tags">
                  <span class="tag-soft">{{ previewCoupon.type === 1 ? '满减券' : '折扣券' }}</span>
                  <span class="tag-soft blue">{{ previewCoupon.targetType === 1 ? '指定会员' : '全员可领' }}</span>
                </div>
                <div class="ticket-progress-row">
                  <span class="text-muted">领取进度</span>
                  <span class="ticket-progress-text">{{ previewCoupon.received }}/{{ previewCoupon.total }}</span>
                </div>
                <el-progress
                  :percentage="percent(previewCoupon)"
                  :stroke-width="7"
                  :show-text="false"
                  :color="percent(previewCoupon) >= 100 ? '#f56c6c' : '#ff4d4f'"
                />
                <div class="ticket-valid">
                  有效期 {{ formatDate(previewCoupon.startTime) }} 至 {{ formatDate(previewCoupon.endTime) }}
                </div>
                <div class="ticket-status">
                  <el-tag :type="SHELF_STATUS[previewCoupon.status]?.type" size="small">
                    {{ SHELF_STATUS[previewCoupon.status]?.label }}
                  </el-tag>
                  <span class="ticket-id">ID：{{ previewCoupon.id }}</span>
                </div>
              </div>
            </div>

            <el-empty v-else description="当前页暂无优惠券" :image-size="70" />

            <div class="preview-tip">
              领取接口通过 Redisson 防重锁限制 3 秒内重复提交，并以
              <code>received &lt; total</code> 条件原子扣减库存。
            </div>
          </div>

          <!-- 券表格 / 券卡片 -->
          <div class="coupon-table-wrap">
            <div v-if="viewMode === 'card'" v-loading="loading" class="cp-card-grid">
              <el-empty
                v-if="!loading && !list.length"
                class="cp-grid-empty"
                description="暂无优惠券，点击右上角「新增优惠券」创建"
                :image-size="90"
              />
              <div
                v-for="row in list"
                :key="row.id"
                class="cp-card"
                @click="handlePreview(row)"
              >
                <div class="coupon-ticket">
                  <div class="ticket-top">
                    <div class="ticket-amount">
                      <template v-if="row.type === 1">
                        <span class="ticket-symbol">¥</span>
                        <span class="ticket-value">{{ formatMoney(row.amount) }}</span>
                      </template>
                      <template v-else>
                        <span class="ticket-value">{{ (Number(row.discount) * 10).toFixed(1) }}</span>
                        <span class="ticket-symbol">折</span>
                      </template>
                    </div>
                    <div class="ticket-threshold">
                      {{ Number(row.threshold) > 0 ? '满 ¥' + formatMoney(row.threshold) + ' 可用' : '无门槛使用' }}
                    </div>
                    <div class="ticket-name">{{ row.name }}</div>
                  </div>

                  <div class="ticket-divider">
                    <span class="notch notch-left"></span>
                    <span class="dash-line"></span>
                    <span class="notch notch-right"></span>
                  </div>

                  <div class="ticket-bottom">
                    <div class="ticket-tags">
                      <span class="tag-soft">{{ row.type === 1 ? '满减券' : '折扣券' }}</span>
                      <span class="tag-soft blue">{{ row.targetType === 1 ? '指定会员' : '全员可领' }}</span>
                    </div>
                    <div class="ticket-progress-row">
                      <span class="text-muted">领取进度</span>
                      <span class="ticket-progress-text">{{ row.received }}/{{ row.total }}</span>
                    </div>
                    <el-progress
                      :percentage="percent(row)"
                      :stroke-width="7"
                      :show-text="false"
                      :color="percent(row) >= 100 ? '#f56c6c' : '#ff4d4f'"
                    />
                    <div class="ticket-valid">
                      有效期 {{ formatDate(row.startTime) }} 至 {{ formatDate(row.endTime) }}
                    </div>
                    <div class="ticket-status">
                      <el-tag :type="SHELF_STATUS[row.status]?.type" size="small">
                        {{ SHELF_STATUS[row.status]?.label }}
                      </el-tag>
                      <span class="ticket-id">ID：{{ row.id }}</span>
                    </div>
                  </div>
                </div>

                <div class="cp-card-actions" @click.stop>
                  <el-button
                    link
                    :type="row.status === 1 ? 'warning' : 'success'"
                    @click="toggleStatus(row)"
                  >
                    {{ row.status === 1 ? '下架' : '上架' }}
                  </el-button>
                  <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
                  <el-button link type="success" @click="openReceive(row)">领取</el-button>
                  <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
                </div>
              </div>
            </div>

            <el-table
              v-else
              v-loading="loading"
              :data="list"
              border
              stripe
              @selection-change="handleSelectionChange"
              @row-click="handlePreview"
            >
              <template #empty>
                <el-empty description="暂无优惠券，点击右上角「新增优惠券」创建" :image-size="90" />
              </template>
              <el-table-column type="selection" width="46" />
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
                    @click.stop="toggleStatus(row)"
                  >
                    {{ row.status === 1 ? '下架' : '上架' }}
                  </el-button>
                  <el-button link type="primary" @click.stop="openEdit(row)">编辑</el-button>
                  <el-button link type="success" @click.stop="openReceive(row)">会员领取</el-button>
                  <el-button link type="danger" @click.stop="handleDelete(row)">删除</el-button>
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
                @size-change="handlePageChange"
                @current-change="handlePageChange"
              />
            </div>
          </div>
        </div>
      </el-tab-pane>

      <!-- 领取记录 -->
      <el-tab-pane label="领取记录" name="records">
        <div class="filter-card">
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

        <FilterTags :tags="activeRecordTags" @remove="removeRecordTag" @clear="resetRecords" />
        <div class="list-total text-muted">共 {{ recordTotal }} 条</div>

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
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import FilterTags from '@/components/FilterTags.vue'
import ViewToggle from '@/components/ViewToggle.vue'
import { readFilterFromUrl, writeFilterToUrl } from '@/composables/useFilterUrl'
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
import { formatDate, formatDateTime, formatMoney, SHELF_STATUS } from '@/utils/format'

const activeTab = ref('list')
// 视图模式：卡片 / 表格
const viewMode = ref('card')
const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref()
const members = ref([])
// 当前预览的优惠券（点击表格行切换）
const previewCoupon = ref(null)
// 表格勾选行（用于批量上下架）
const selectedRows = ref([])

const route = useRoute()
const router = useRouter()

const defaultQuery = { pageNum: 1, pageSize: 10, name: '', type: null, status: null }

const query = reactive({ ...defaultQuery })

// 刷新或从分享链接进入时，用地址栏参数还原筛选条件
Object.assign(query, readFilterFromUrl(route.query, defaultQuery))

// 概览统计（券总数为后端总数，其余为当前页汇总）
const stats = computed(() => ({
  total: total.value,
  online: list.value.filter((row) => row.status === 1).length,
  received: list.value.reduce((sum, row) => sum + Number(row.received || 0), 0),
  stock: list.value.reduce((sum, row) => sum + Number(row.total || 0), 0)
}))

// 当前生效的筛选条件（用于 FilterTags 回显）
const activeTags = computed(() => {
  const tags = []
  if (query.name) tags.push({ key: 'name', label: `券名称：${query.name}` })
  if (query.type !== null && query.type !== '') {
    tags.push({ key: 'type', label: `类型：${query.type === 1 ? '满减券' : '折扣券'}` })
  }
  if (query.status !== null && query.status !== '') {
    tags.push({ key: 'status', label: `状态：${SHELF_STATUS[query.status]?.label || query.status}` })
  }
  return tags
})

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

// 点击表格行切换左侧券面预览
const handlePreview = (row) => {
  previewCoupon.value = row
}

const handleSelectionChange = (rows) => {
  selectedRows.value = rows
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getCouponPage({ ...query })
    list.value = res.data.records || []
    total.value = res.data.total || 0
    // 保持预览项有效：当前预览不在本页时回退到第一条
    if (!list.value.some((row) => row.id === previewCoupon.value?.id)) {
      previewCoupon.value = list.value[0] || null
    }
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

// 批量上下架：复用单条状态变更接口，仅处理状态不一致的券
const batchShelf = async (status) => {
  const rows = selectedRows.value.filter((row) => row.status !== status)
  if (!rows.length) {
    ElMessage.info(`所选优惠券均已${status === 1 ? '上架' : '下架'}`)
    return
  }
  await ElMessageBox.confirm(
    `确定将选中的 ${rows.length} 张优惠券${status === 1 ? '上架' : '下架'}吗？`,
    '提示',
    { type: 'warning' }
  )
  await Promise.all(rows.map((row) => changeCouponStatus(row.id, status)))
  ElMessage.success(`已${status === 1 ? '上架' : '下架'} ${rows.length} 张优惠券`)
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
const defaultRecordQuery = { pageNum: 1, pageSize: 10, memberId: null, status: null }
const recordQuery = reactive({ ...defaultRecordQuery })

// 领取记录的已选条件回显（记录页与券列表同处一个路由，不写入地址栏以免与券列表的 status 冲突）
const activeRecordTags = computed(() => {
  const tags = []
  if (recordQuery.memberId !== null && recordQuery.memberId !== '') {
    const member = members.value.find((m) => String(m.id) === String(recordQuery.memberId))
    tags.push({ key: 'memberId', label: `会员：${member ? member.nickname : recordQuery.memberId}` })
  }
  if (recordQuery.status === 0 || recordQuery.status === 1) {
    tags.push({ key: 'status', label: `使用状态：${recordQuery.status === 1 ? '已使用' : '未使用'}` })
  }
  return tags
})

// 移除单个领取记录筛选条件：重置为默认值后重新查询
const removeRecordTag = (key) => {
  recordQuery[key] = defaultRecordQuery[key]
  searchRecords()
}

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
  Object.assign(recordQuery, defaultRecordQuery)
  loadRecords()
}

onMounted(async () => {
  const res = await getMemberOptions()
  members.value = res.data || []
  await Promise.all([loadData(), loadRecords()])
})
</script>

<style scoped>
.coupon-page .page-head {
  margin-bottom: 16px;
}

.page-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

/* 概览统计 */
.coupon-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.stat-item {
  display: flex;
  align-items: center;
  gap: 14px;
  background: var(--mall-card);
  border: 1px solid var(--mall-border);
  border-radius: var(--radius);
  padding: 16px 18px;
  box-shadow: var(--shadow-sm);
}

.stat-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 21px;
  flex-shrink: 0;
}

.stat-icon-blue {
  background: #eaf1fd;
  color: var(--mall-primary);
}

.stat-icon-green {
  background: #f0fbf2;
  color: #389e0d;
}

.stat-icon-orange {
  background: #fff7e8;
  color: #fa8c16;
}

.stat-icon-red {
  background: #fff1f0;
  color: var(--mall-brand);
}

.stat-value {
  font-size: 22px;
  font-weight: 700;
  color: var(--mall-text-strong);
  line-height: 1.2;
}

.stat-label {
  font-size: 12px;
  color: var(--mall-muted);
  margin-top: 3px;
}

.coupon-tabs :deep(.el-tabs__header) {
  margin-bottom: 18px;
}

/* 筛选卡片 */
.filter-card {
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 14px 16px 4px;
  margin-bottom: 14px;
}

.filter-card :deep(.el-form-item) {
  margin-bottom: 10px;
}

.list-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.list-total {
  margin-bottom: 0;
}

.batch-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.selection-tip {
  font-size: 12px;
  color: var(--mall-muted);
}

/* 左预览 + 右表格 */
.coupon-layout {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.coupon-preview {
  width: 300px;
  flex-shrink: 0;
  background: #fbfcff;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 14px;
}

.preview-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.preview-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
  display: inline-flex;
  align-items: center;
  gap: 7px;
}

.preview-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: var(--grad-brand);
}

/* 券面可视化 */
.coupon-ticket {
  position: relative;
  background: var(--grad-brand);
  border-radius: 14px;
  color: #fff;
  box-shadow: var(--shadow-brand);
  overflow: hidden;
}

.coupon-ticket::after {
  content: '';
  position: absolute;
  right: -34px;
  top: -34px;
  width: 110px;
  height: 110px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.12);
}

.ticket-top {
  padding: 20px 20px 18px;
  position: relative;
  z-index: 1;
}

.ticket-amount {
  display: flex;
  align-items: baseline;
  gap: 2px;
}

.ticket-symbol {
  font-size: 18px;
  font-weight: 600;
}

.ticket-value {
  font-size: 40px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: -1px;
}

.ticket-threshold {
  font-size: 12px;
  opacity: 0.9;
  margin-top: 8px;
}

.ticket-name {
  margin-top: 6px;
  font-size: 15px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ticket-divider {
  position: relative;
  display: flex;
  align-items: center;
  height: 14px;
}

.dash-line {
  flex: 1;
  border-top: 1px dashed rgba(255, 255, 255, 0.55);
}

.notch {
  position: absolute;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: #fbfcff;
}

.notch-left {
  left: -7px;
}

.notch-right {
  right: -7px;
}

.ticket-bottom {
  padding: 16px 20px 18px;
}

.ticket-tags {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.ticket-tags .tag-soft {
  background: rgba(255, 255, 255, 0.18);
  color: #fff;
  border-color: rgba(255, 255, 255, 0.4);
}

.ticket-progress-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 5px;
}

.ticket-progress-row .text-muted {
  color: rgba(255, 255, 255, 0.78);
}

.ticket-progress-text {
  font-size: 12px;
  font-weight: 600;
}

.ticket-bottom :deep(.el-progress-bar__outer) {
  background: rgba(255, 255, 255, 0.3);
}

.ticket-valid {
  font-size: 11px;
  opacity: 0.85;
  margin-top: 12px;
}

.ticket-status {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
}

.ticket-id {
  font-size: 11px;
  opacity: 0.8;
}

.preview-tip {
  margin-top: 14px;
  font-size: 11px;
  line-height: 1.8;
  color: var(--mall-muted);
  background: #fff;
  border: 1px dashed #e3e9f2;
  border-radius: 8px;
  padding: 9px 11px;
}

.preview-tip code {
  color: var(--mall-brand);
}

.coupon-table-wrap {
  flex: 1;
  min-width: 0;
}

.coupon-table-wrap :deep(.el-table) {
  cursor: pointer;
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

.table-footer {
  margin-top: 18px;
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

@media (max-width: 1200px) {
  .coupon-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .coupon-layout {
    flex-direction: column;
  }

  .coupon-preview {
    width: 100%;
  }
}

/* 卡片视图：票根券卡 */
.cp-card-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 14px;
  min-height: 120px;
}

.cp-grid-empty {
  grid-column: 1 / -1;
  padding: 20px 0;
}

.cp-card {
  background: var(--mall-card);
  border: 1px solid var(--mall-border);
  border-radius: 14px;
  overflow: hidden;
  box-shadow: var(--shadow-sm);
  cursor: pointer;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
  display: flex;
  flex-direction: column;
}

.cp-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-lg);
}

.cp-card .coupon-ticket {
  border-radius: 0;
  box-shadow: none;
}

.cp-card-actions {
  display: flex;
  align-items: center;
  justify-content: space-around;
  padding: 8px 4px;
  border-top: 1px dashed #eef1f6;
  background: #fff;
}

.cp-card-actions :deep(.el-button + .el-button) {
  margin-left: 4px;
}
</style>
