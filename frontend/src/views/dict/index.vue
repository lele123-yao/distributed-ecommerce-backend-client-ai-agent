<template>
  <div class="dict-page">
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">数据字典</h2>
        <p class="page-desc">
          字典项读取使用 Caffeine（5 分钟）+ Redis（30 分钟）两级缓存，并带空值占位防穿透
        </p>
      </div>
      <div class="page-actions">
        <el-button type="primary" :icon="Plus" @click="openTypeCreate">新增字典类型</el-button>
      </div>
    </div>

    <div class="dict-stats fade-up fade-up-1">
      <div class="stat-item">
        <div class="stat-icon stat-icon-blue"><el-icon><Collection /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ typeTotal }}</div>
          <div class="stat-label">字典类型</div>
        </div>
      </div>
      <div class="stat-item">
        <div class="stat-icon stat-icon-green"><el-icon><Files /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ itemStats.total }}</div>
          <div class="stat-label">当前类型字典项</div>
        </div>
      </div>
      <div class="stat-item">
        <div class="stat-icon stat-icon-orange"><el-icon><CircleCheck /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ itemStats.enabled }}</div>
          <div class="stat-label">当前页已启用</div>
        </div>
      </div>
      <div class="stat-item">
        <div class="stat-icon stat-icon-gray"><el-icon><CircleClose /></el-icon></div>
        <div class="stat-body">
          <div class="stat-value">{{ itemStats.disabled }}</div>
          <div class="stat-label">当前页已停用</div>
        </div>
      </div>
    </div>

    <el-row :gutter="16" class="fade-up fade-up-2">
      <!-- 字典类型 -->
      <el-col :xs="24" :md="9">
        <div class="mall-card type-card">
          <div class="card-head">
            <span class="card-title">字典类型</span>
            <div class="head-actions">
              <el-input
                v-model="typeKeyword"
                placeholder="搜索编码或名称"
                clearable
                size="small"
                style="width: 140px"
                :prefix-icon="Search"
                @keyup.enter="searchTypes"
                @clear="resetTypeFilter"
              />
              <el-button size="small" :icon="Plus" @click="openTypeCreate">新增</el-button>
            </div>
          </div>

          <FilterTags :tags="activeTypeTags" @remove="removeTypeTag" @clear="resetTypeFilter" />
          <div class="list-total text-muted">共 {{ typeTotal }} 条</div>

          <div v-loading="typeLoading" class="type-list">
            <div
              v-for="row in types"
              :key="row.id"
              class="type-item"
              :class="{ active: currentType?.id === row.id }"
              @click="handleTypeSelect(row)"
            >
              <div class="type-main">
                <div class="type-name">
                  {{ row.typeName }}
                  <span class="type-id">#{{ row.id }}</span>
                </div>
                <div class="type-code">{{ row.typeCode }}</div>
                <div v-if="row.remark" class="type-remark">{{ row.remark }}</div>
              </div>
              <div class="type-actions">
                <el-button link type="primary" size="small" @click.stop="openTypeEdit(row)">编辑</el-button>
                <el-button link type="danger" size="small" @click.stop="removeType(row)">删除</el-button>
              </div>
            </div>

            <el-empty v-if="!typeLoading && !types.length" description="暂无字典类型" :image-size="70" />
          </div>

          <div class="table-footer">
            <el-pagination
              v-model:current-page="typeQuery.pageNum"
              :page-size="typeQuery.pageSize"
              :total="typeTotal"
              layout="total, prev, pager, next"
              small
              background
              @current-change="handleTypePageChange"
            />
          </div>
        </div>
      </el-col>

      <!-- 字典项 -->
      <el-col :xs="24" :md="15">
        <div class="mall-card item-card">
          <div class="card-head">
            <div class="card-title-group">
              <span class="card-title">字典项</span>
              <el-tag v-if="currentType" size="small" effect="plain" class="ml8">
                {{ currentType.typeName }} · {{ currentType.typeCode }}
              </el-tag>
            </div>
            <div class="head-actions">
              <el-input
                v-model="itemKeyword"
                placeholder="搜索标签/值"
                clearable
                size="small"
                style="width: 150px"
                @keyup.enter="searchItems"
                @clear="resetItemFilter"
              />
              <el-button
                size="small"
                :icon="RefreshRight"
                :disabled="!currentType"
                @click="refreshCache"
              >
                刷新缓存
              </el-button>
              <el-button
                type="primary"
                size="small"
                :icon="Plus"
                :disabled="!currentType"
                @click="openItemCreate"
              >
                新增字典项
              </el-button>
            </div>
          </div>

          <!-- 右侧顶部统计小卡（基于现有数据计算，纯展示） -->
          <div class="dict-mini-stats">
            <div class="dict-mini-card dict-mini-blue">
              <div class="dict-mini-icon"><el-icon><Collection /></el-icon></div>
              <div class="dict-mini-body">
                <div class="dict-mini-value">{{ typeTotal }}</div>
                <div class="dict-mini-label">字典类型数</div>
              </div>
            </div>
            <div class="dict-mini-card dict-mini-green">
              <div class="dict-mini-icon"><el-icon><Files /></el-icon></div>
              <div class="dict-mini-body">
                <div class="dict-mini-value">{{ itemTotal }}</div>
                <div class="dict-mini-label">字典项总数</div>
              </div>
            </div>
          </div>

          <el-empty v-if="!currentType" description="请先在左侧选择一个字典类型" :image-size="90" />
          <template v-else>
            <div class="item-summary">
              <span>共 <b>{{ itemTotal }}</b> 条字典项</span>
              <span class="summary-sep">|</span>
              <span>启用 <b class="green">{{ itemStats.enabled }}</b></span>
              <span>停用 <b class="muted">{{ itemStats.disabled }}</b></span>
              <span class="summary-tip">
                <el-icon><InfoFilled /></el-icon>
                数据源：Caffeine + Redis 两级缓存
              </span>
            </div>

            <FilterTags :tags="activeItemTags" @remove="removeItemTag" @clear="resetItemFilter" />

            <el-table v-loading="itemLoading" :data="items" border size="small" height="430">
              <template #empty>
                <el-empty description="该字典类型下暂无字典项" :image-size="70" />
              </template>
              <el-table-column prop="itemLabel" label="显示名称" min-width="120" />
              <el-table-column prop="itemValue" label="字典值" width="110" />
              <el-table-column prop="sort" label="排序" width="70" />
              <el-table-column label="状态" width="80">
                <template #default="{ row }">
                  <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
                    {{ row.status === 1 ? '启用' : '停用' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
              <el-table-column label="操作" width="120" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" size="small" @click="openItemEdit(row)">编辑</el-button>
                  <el-button link type="danger" size="small" @click="removeItem(row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
            <div class="table-footer">
              <el-pagination
                v-model:current-page="itemQuery.pageNum"
                :page-size="itemQuery.pageSize"
                :total="itemTotal"
                layout="total, prev, pager, next"
                small
                background
                @current-change="handleItemPageChange"
              />
            </div>
          </template>
        </div>
      </el-col>
    </el-row>

    <!-- 字典类型弹窗 -->
    <el-dialog
      v-model="typeDialog"
      :title="typeForm.id ? '编辑字典类型' : '新增字典类型'"
      width="460px"
      destroy-on-close
    >
      <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="90px">
        <el-form-item label="字典编码" prop="typeCode">
          <el-input v-model="typeForm.typeCode" placeholder="如 order_status" maxlength="30" />
        </el-form-item>
        <el-form-item label="字典名称" prop="typeName">
          <el-input v-model="typeForm.typeName" placeholder="如 订单状态" maxlength="20" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="typeForm.remark" placeholder="用途说明" maxlength="100" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="typeForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitType">保存</el-button>
      </template>
    </el-dialog>

    <!-- 字典项弹窗 -->
    <el-dialog
      v-model="itemDialog"
      :title="itemForm.id ? '编辑字典项' : '新增字典项'"
      width="480px"
      destroy-on-close
    >
      <el-form ref="itemFormRef" :model="itemForm" :rules="itemRules" label-width="90px">
        <el-form-item label="所属编码">
          <el-input :model-value="itemForm.typeCode" disabled />
        </el-form-item>
        <el-form-item label="显示名称" prop="itemLabel">
          <el-input v-model="itemForm.itemLabel" placeholder="如 待支付" maxlength="20" />
        </el-form-item>
        <el-form-item label="字典值" prop="itemValue">
          <el-input v-model="itemForm.itemValue" placeholder="如 0" maxlength="20" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="itemForm.sort" :min="0" :max="999" controls-position="right" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="itemForm.remark" placeholder="备注信息" maxlength="100" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="itemForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitItem">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, RefreshRight, Search } from '@element-plus/icons-vue'
import FilterTags from '@/components/FilterTags.vue'
import { readFilterFromUrl, writeFilterToUrl } from '@/composables/useFilterUrl'
import {
  deleteDictItem,
  deleteDictType,
  getDictItemPage,
  getDictTypePage,
  refreshDictCache,
  saveDictItem,
  saveDictType,
  updateDictItem,
  updateDictType
} from '@/api'

const submitting = ref(false)

/* ============ 字典类型 ============ */
const typeLoading = ref(false)
const types = ref([])
const typeTotal = ref(0)
const typeKeyword = ref('')
const currentType = ref(null)
const typeDialog = ref(false)
const typeFormRef = ref()

const route = useRoute()
const router = useRouter()

const defaultTypeQuery = { pageNum: 1, pageSize: 8, keyword: '' }

const typeQuery = reactive({ ...defaultTypeQuery })

const typeForm = reactive({ id: null, typeCode: '', typeName: '', remark: '', status: 1 })

const typeRules = {
  typeCode: [{ required: true, message: '请输入字典编码', trigger: 'blur' }],
  typeName: [{ required: true, message: '请输入字典名称', trigger: 'blur' }]
}

const loadTypes = async () => {
  typeLoading.value = true
  try {
    const res = await getDictTypePage({ ...typeQuery })
    types.value = res.data.records || []
    typeTotal.value = res.data.total || 0
    // 默认选中第一个类型，便于直接查看字典项
    if (!currentType.value && types.value.length > 0) {
      handleTypeSelect(types.value[0])
    }
  } finally {
    typeLoading.value = false
  }
}

const searchTypes = () => {
  typeQuery.keyword = typeKeyword.value
  typeQuery.pageNum = 1
  syncUrl()
  loadTypes()
}

const handleTypeSelect = (row) => {
  if (!row) return
  currentType.value = row
  itemQuery.typeCode = row.typeCode
  itemQuery.pageNum = 1
  loadItems()
}

const openTypeCreate = () => {
  Object.assign(typeForm, { id: null, typeCode: '', typeName: '', remark: '', status: 1 })
  typeDialog.value = true
}

const openTypeEdit = (row) => {
  Object.assign(typeForm, { ...row })
  typeDialog.value = true
}

const submitType = async () => {
  const valid = await typeFormRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const payload = {
      typeCode: typeForm.typeCode,
      typeName: typeForm.typeName,
      remark: typeForm.remark,
      status: typeForm.status
    }
    if (typeForm.id) {
      await updateDictType(typeForm.id, payload)
      ElMessage.success('修改成功')
    } else {
      await saveDictType(payload)
      ElMessage.success('新增成功')
    }
    typeDialog.value = false
    loadTypes()
  } finally {
    submitting.value = false
  }
}

const removeType = async (row) => {
  await ElMessageBox.confirm(
    `确定删除字典「${row.typeName}」及其下所有字典项吗？`,
    '提示',
    { type: 'warning' }
  )
  await deleteDictType(row.id)
  ElMessage.success('删除成功')
  if (currentType.value?.id === row.id) {
    currentType.value = null
    items.value = []
  }
  loadTypes()
}

/* ============ 字典项 ============ */
const itemLoading = ref(false)
const items = ref([])
const itemTotal = ref(0)
const itemKeyword = ref('')
const itemDialog = ref(false)
const itemFormRef = ref()

const defaultItemQuery = { pageNum: 1, pageSize: 10, typeCode: '', keyword: '' }

const itemQuery = reactive({ ...defaultItemQuery })

// 当前类型下字典项统计（按当前页汇总）
const itemStats = computed(() => ({
  total: itemTotal.value,
  enabled: items.value.filter((item) => item.status === 1).length,
  disabled: items.value.filter((item) => item.status !== 1).length
}))

// 地址栏只同步左右两套列表的搜索关键字（两边都叫 keyword，用独立键避免互相覆盖）
const urlDefaults = { typeKeyword: '', itemKeyword: '' }

// 刷新或从分享链接进入时，还原搜索关键字
const urlFilter = readFilterFromUrl(route.query, urlDefaults)
if (urlFilter.typeKeyword) {
  typeKeyword.value = urlFilter.typeKeyword
  typeQuery.keyword = urlFilter.typeKeyword
}
if (urlFilter.itemKeyword) {
  itemKeyword.value = urlFilter.itemKeyword
  itemQuery.keyword = urlFilter.itemKeyword
}

// 同步两个搜索关键字到地址栏
const syncUrl = () => {
  writeFilterToUrl(
    router,
    { typeKeyword: typeQuery.keyword, itemKeyword: itemQuery.keyword },
    urlDefaults
  )
}

// 当前生效的筛选条件（用于 FilterTags 回显）
const activeTypeTags = computed(() =>
  typeQuery.keyword ? [{ key: 'typeKeyword', label: `搜索：${typeQuery.keyword}` }] : []
)
const activeItemTags = computed(() =>
  itemQuery.keyword ? [{ key: 'itemKeyword', label: `搜索：${itemQuery.keyword}` }] : []
)

// 移除/清空字典类型筛选
const removeTypeTag = () => {
  typeKeyword.value = ''
  typeQuery.keyword = ''
  typeQuery.pageNum = 1
  syncUrl()
  loadTypes()
}

const resetTypeFilter = () => {
  typeKeyword.value = ''
  Object.assign(typeQuery, defaultTypeQuery)
  syncUrl()
  loadTypes()
}

// 字典类型分页变化：页码不写入地址栏，但保持搜索词同步
const handleTypePageChange = () => {
  syncUrl()
  loadTypes()
}

const itemForm = reactive({
  id: null,
  typeCode: '',
  itemLabel: '',
  itemValue: '',
  sort: 0,
  status: 1,
  remark: ''
})

const itemRules = {
  itemLabel: [{ required: true, message: '请输入显示名称', trigger: 'blur' }],
  itemValue: [{ required: true, message: '请输入字典值', trigger: 'blur' }]
}

const loadItems = async () => {
  if (!itemQuery.typeCode) return
  itemLoading.value = true
  try {
    const res = await getDictItemPage({ ...itemQuery })
    items.value = res.data.records || []
    itemTotal.value = res.data.total || 0
  } finally {
    itemLoading.value = false
  }
}

// 字典项搜索：把输入框关键字带入查询条件后重新加载
const searchItems = () => {
  itemQuery.keyword = itemKeyword.value
  itemQuery.pageNum = 1
  syncUrl()
  loadItems()
}

// 移除/清空字典项筛选（保留当前选中的字典类型）
const removeItemTag = () => {
  itemKeyword.value = ''
  itemQuery.keyword = ''
  itemQuery.pageNum = 1
  syncUrl()
  loadItems()
}

const resetItemFilter = () => {
  itemKeyword.value = ''
  itemQuery.keyword = ''
  itemQuery.pageNum = 1
  syncUrl()
  loadItems()
}

// 字典项分页变化：页码不写入地址栏，但保持搜索词同步
const handleItemPageChange = () => {
  syncUrl()
  loadItems()
}

const refreshCache = async () => {
  await refreshDictCache(currentType.value.typeCode)
  ElMessage.success('缓存已清除，下次查询将重新回源数据库')
}

const openItemCreate = () => {
  Object.assign(itemForm, {
    id: null,
    typeCode: currentType.value.typeCode,
    itemLabel: '',
    itemValue: '',
    sort: 0,
    status: 1,
    remark: ''
  })
  itemDialog.value = true
}

const openItemEdit = (row) => {
  Object.assign(itemForm, { ...row })
  itemDialog.value = true
}

const submitItem = async () => {
  const valid = await itemFormRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const payload = {
      typeCode: itemForm.typeCode,
      itemLabel: itemForm.itemLabel,
      itemValue: itemForm.itemValue,
      sort: itemForm.sort,
      status: itemForm.status,
      remark: itemForm.remark
    }
    if (itemForm.id) {
      await updateDictItem(itemForm.id, payload)
      ElMessage.success('修改成功')
    } else {
      await saveDictItem(payload)
      ElMessage.success('新增成功')
    }
    itemDialog.value = false
    loadItems()
  } finally {
    submitting.value = false
  }
}

const removeItem = async (row) => {
  await ElMessageBox.confirm(`确定删除字典项「${row.itemLabel}」吗？`, '提示', { type: 'warning' })
  await deleteDictItem(row.id)
  ElMessage.success('删除成功')
  loadItems()
}

onMounted(() => {
  loadTypes()
})
</script>

<style scoped>
.dict-page .page-head {
  margin-bottom: 16px;
}

.page-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

/* 概览统计 */
.dict-stats {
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

.stat-icon-gray {
  background: #f2f5f9;
  color: #8a94a6;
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

/* 卡片头 */
.type-card,
.item-card {
  height: 100%;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 14px;
  padding-bottom: 12px;
  border-bottom: 1px dashed #eef1f6;
  flex-wrap: wrap;
}

.card-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 700;
}

.card-title::before {
  content: '';
  width: 3px;
  height: 14px;
  border-radius: 3px;
  background: var(--grad-primary);
}

.card-title-group {
  display: flex;
  align-items: center;
  min-width: 0;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

/* 字典类型列表 */
.type-list {
  height: 430px;
  overflow: auto;
  padding-right: 2px;
}

.type-item {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  padding: 12px 14px;
  border: 1px solid #eef1f6;
  border-radius: 10px;
  background: #fbfcff;
  margin-bottom: 10px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.type-item:hover {
  border-color: #cfe0fb;
  background: #f5f9ff;
}

.type-item.active {
  border-color: var(--mall-primary);
  background: #eef4ff;
  box-shadow: 0 4px 12px rgba(47, 111, 235, 0.12);
}

.type-main {
  min-width: 0;
}

.type-name {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  font-weight: 600;
  color: var(--mall-text-strong);
}

.type-item.active .type-name {
  color: var(--mall-primary);
}

.type-id {
  font-size: 11px;
  font-weight: 400;
  color: var(--mall-muted);
}

.type-code {
  margin-top: 4px;
  font-size: 12px;
  color: var(--mall-sub-text);
  font-family: Consolas, Monaco, monospace;
  word-break: break-all;
}

.type-remark {
  margin-top: 4px;
  font-size: 11px;
  color: var(--mall-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.type-actions {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
}

/* 字典项汇总条 */
.item-summary {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 12px;
  color: var(--mall-sub-text);
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 10px;
  padding: 9px 12px;
  margin-bottom: 12px;
}

.item-summary b {
  color: var(--mall-text-strong);
  font-size: 13px;
}

.item-summary .green {
  color: #389e0d;
}

.item-summary .muted {
  color: var(--mall-muted);
}

.summary-sep {
  color: #dbe2ec;
}

.summary-tip {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  color: var(--mall-muted);
}

.list-total {
  margin-bottom: 10px;
}

.ml8 {
  margin-left: 8px;
}

@media (max-width: 1200px) {
  .dict-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

/* 右侧顶部统计小卡 */
.dict-mini-stats {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 14px;
}

.dict-mini-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 12px;
  background: #fbfcff;
  border: 1px solid #eef1f6;
  position: relative;
  overflow: hidden;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.dict-mini-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow);
}

.dict-mini-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 4px;
}

.dict-mini-blue::before {
  background: var(--grad-primary);
}

.dict-mini-green::before {
  background: linear-gradient(135deg, #389e0d 0%, #52c41a 100%);
}

.dict-mini-icon {
  width: 40px;
  height: 40px;
  border-radius: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  flex-shrink: 0;
}

.dict-mini-blue .dict-mini-icon {
  background: #eaf1fd;
  color: var(--mall-primary);
}

.dict-mini-green .dict-mini-icon {
  background: #f0fbf2;
  color: #389e0d;
}

.dict-mini-body {
  min-width: 0;
}

.dict-mini-value {
  font-size: 22px;
  font-weight: 800;
  color: var(--mall-text-strong);
  line-height: 1.2;
  font-variant-numeric: tabular-nums;
}

.dict-mini-label {
  font-size: 12px;
  color: var(--mall-muted);
  margin-top: 2px;
}
</style>
