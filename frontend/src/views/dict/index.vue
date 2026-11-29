<template>
  <div>
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">数据字典</h2>
        <p class="page-desc">
          字典项读取使用 Caffeine（5 分钟）+ Redis（30 分钟）两级缓存，并带空值占位防穿透
        </p>
      </div>
    </div>

    <el-row :gutter="16">
      <!-- 字典类型 -->
      <el-col :xs="24" :md="9">
        <div class="mall-card fade-up fade-up-1">
          <div class="card-head">
            <span class="card-title">字典类型</span>
            <el-button type="primary" size="small" :icon="Plus" @click="openTypeCreate">新增</el-button>
          </div>
          <el-input
            v-model="typeKeyword"
            placeholder="搜索编码或名称"
            clearable
            :prefix-icon="Search"
            class="mb12"
            @change="searchTypes"
          />
          <el-table
            v-loading="typeLoading"
            :data="types"
            highlight-current-row
            size="small"
            height="430"
            @current-change="handleTypeSelect"
          >
            <template #empty>
              <el-empty description="暂无字典类型" :image-size="70" />
            </template>
            <el-table-column prop="typeCode" label="字典编码" width="120" />
            <el-table-column prop="typeName" label="字典名称" min-width="100" />
            <el-table-column label="操作" width="110">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click.stop="openTypeEdit(row)">编辑</el-button>
                <el-button link type="danger" size="small" @click.stop="removeType(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="table-footer">
            <el-pagination
              v-model:current-page="typeQuery.pageNum"
              :page-size="typeQuery.pageSize"
              :total="typeTotal"
              layout="total, prev, pager, next"
              small
              background
              @current-change="loadTypes"
            />
          </div>
        </div>
      </el-col>

      <!-- 字典项 -->
      <el-col :xs="24" :md="15">
        <div class="mall-card fade-up fade-up-2">
          <div class="card-head">
            <div>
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
                @change="loadItems"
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

          <el-empty v-if="!currentType" description="请先在左侧选择一个字典类型" />
          <template v-else>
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
                @current-change="loadItems"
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, RefreshRight, Search } from '@element-plus/icons-vue'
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

const typeQuery = reactive({ pageNum: 1, pageSize: 8, keyword: '' })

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

const itemQuery = reactive({ pageNum: 1, pageSize: 10, typeCode: '', keyword: '' })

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
.page-head {
  margin-bottom: 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  padding-bottom: 12px;
  border-bottom: 1px dashed #eef1f6;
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

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.mb12 {
  margin-bottom: 12px;
}

.ml8 {
  margin-left: 8px;
}
</style>
