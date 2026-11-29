<template>
  <div>
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">分类与品牌</h2>
        <p class="page-desc">商品分类树与品牌库，分类树数据走 Caffeine + Redis 两级缓存</p>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="mall-card fade-up fade-up-1">
      <!-- ============ 商品分类 ============ -->
      <el-tab-pane label="商品分类" name="category">
        <div class="toolbar">
          <el-button type="primary" :icon="Plus" @click="openCategoryCreate(null)">新增一级分类</el-button>
          <el-button :icon="Sort" @click="toggleExpand">{{ expandAll ? '折叠全部' : '展开全部' }}</el-button>
          <div class="spacer"></div>
          <el-tag type="info" effect="plain">共 {{ categoryCount }} 个分类 · 缓存 Key：mall:cache:category:tree</el-tag>
        </div>

        <el-table
          :key="tableKey"
          v-loading="categoryLoading"
          :data="categoryTree"
          row-key="id"
          :tree-props="{ children: 'children' }"
          :default-expand-all="expandAll"
          border
        >
          <template #empty>
            <el-empty description="暂无分类数据，点击左上角「新增一级分类」创建" :image-size="90" />
          </template>
          <el-table-column prop="name" label="分类名称" min-width="220" />
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="sort" label="排序" width="90" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
                {{ row.status === 1 ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="row.parentId === 0"
                link
                type="primary"
                @click="openCategoryCreate(row)"
              >
                新增子分类
              </el-button>
              <el-button link type="primary" @click="openCategoryEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="removeCategory(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ============ 品牌管理 ============ -->
      <el-tab-pane label="品牌管理" name="brand">
        <div class="toolbar">
          <el-form :inline="true" :model="brandQuery" class="search-form">
            <el-form-item label="品牌名称">
              <el-input v-model="brandQuery.name" placeholder="请输入品牌名称" clearable style="width: 180px" />
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="brandQuery.status" clearable placeholder="全部" style="width: 120px">
                <el-option label="启用" :value="1" />
                <el-option label="停用" :value="0" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Search" @click="searchBrand">查询</el-button>
              <el-button :icon="Refresh" @click="resetBrand">重置</el-button>
            </el-form-item>
          </el-form>
          <div class="spacer"></div>
          <el-button type="primary" :icon="Plus" @click="openBrandCreate">新增品牌</el-button>
        </div>

        <el-table v-loading="brandLoading" :data="brandList" border stripe>
          <template #empty>
            <el-empty description="暂无品牌数据，点击右上角「新增品牌」添加" :image-size="90" />
          </template>
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column label="LOGO" width="90">
            <template #default="{ row }">
              <el-avatar v-if="row.logo" :src="row.logo" :size="40" shape="square" />
              <el-avatar v-else :size="40" shape="square">{{ row.name?.slice(0, 1) }}</el-avatar>
            </template>
          </el-table-column>
          <el-table-column prop="name" label="品牌名称" width="160" />
          <el-table-column prop="description" label="品牌介绍" min-width="240" show-overflow-tooltip />
          <el-table-column prop="sort" label="排序" width="90" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
                {{ row.status === 1 ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="170">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openBrandEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="removeBrand(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="table-footer">
          <el-pagination
            v-model:current-page="brandQuery.pageNum"
            v-model:page-size="brandQuery.pageSize"
            :page-sizes="[10, 20, 50]"
            :total="brandTotal"
            layout="total, sizes, prev, pager, next"
            background
            @size-change="loadBrands"
            @current-change="loadBrands"
          />
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 分类弹窗 -->
    <el-dialog
      v-model="categoryDialog"
      :title="categoryForm.id ? '编辑分类' : '新增分类'"
      width="480px"
      destroy-on-close
    >
      <el-form ref="categoryFormRef" :model="categoryForm" :rules="categoryRules" label-width="90px">
        <el-form-item label="上级分类">
          <el-input :model-value="parentName" disabled />
        </el-form-item>
        <el-form-item label="分类名称" prop="name">
          <el-input v-model="categoryForm.name" placeholder="请输入分类名称" maxlength="20" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="categoryForm.sort" :min="0" :max="999" controls-position="right" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="categoryForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="categoryDialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCategory">保存</el-button>
      </template>
    </el-dialog>

    <!-- 品牌弹窗 -->
    <el-dialog
      v-model="brandDialog"
      :title="brandForm.id ? '编辑品牌' : '新增品牌'"
      width="520px"
      destroy-on-close
    >
      <el-form ref="brandFormRef" :model="brandForm" :rules="brandRules" label-width="90px">
        <el-form-item label="品牌名称" prop="name">
          <el-input v-model="brandForm.name" placeholder="请输入品牌名称" maxlength="20" />
        </el-form-item>
        <el-form-item label="品牌LOGO">
          <ImageUpload v-model="brandForm.logo" dir="brand" :size="100" tip="上传LOGO" />
        </el-form-item>
        <el-form-item label="品牌介绍">
          <el-input
            v-model="brandForm.description"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="brandForm.sort" :min="0" :max="999" controls-position="right" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="brandForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="brandDialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitBrand">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search, Sort } from '@element-plus/icons-vue'
import ImageUpload from '@/components/ImageUpload.vue'
import {
  deleteBrand,
  deleteCategory,
  getBrandPage,
  getCategoryTree,
  saveBrand,
  saveCategory,
  updateBrand,
  updateCategory
} from '@/api'
import { formatDateTime } from '@/utils/format'

const activeTab = ref('category')
const submitting = ref(false)

/* ================= 分类 ================= */
const categoryLoading = ref(false)
const categoryTree = ref([])
const expandAll = ref(true)
const tableKey = ref(0)
const categoryDialog = ref(false)
const categoryFormRef = ref()
const parentName = ref('顶级分类')

const categoryForm = reactive({
  id: null,
  parentId: 0,
  name: '',
  sort: 0,
  status: 1
})

const categoryRules = {
  name: [{ required: true, message: '请输入分类名称', trigger: 'blur' }]
}

const categoryCount = computed(() => {
  let count = 0
  const walk = (nodes) => {
    nodes.forEach((n) => {
      count++
      if (n.children?.length) walk(n.children)
    })
  }
  walk(categoryTree.value)
  return count
})

const loadCategories = async () => {
  categoryLoading.value = true
  try {
    const res = await getCategoryTree()
    categoryTree.value = res.data || []
  } finally {
    categoryLoading.value = false
  }
}

const toggleExpand = () => {
  expandAll.value = !expandAll.value
  tableKey.value++
}

const openCategoryCreate = (parent) => {
  Object.assign(categoryForm, { id: null, parentId: parent ? parent.id : 0, name: '', sort: 0, status: 1 })
  parentName.value = parent ? parent.name : '顶级分类'
  categoryDialog.value = true
}

const openCategoryEdit = (row) => {
  Object.assign(categoryForm, { ...row })
  parentName.value = row.parentId === 0 ? '顶级分类' : '上级分类 ID：' + row.parentId
  categoryDialog.value = true
}

const submitCategory = async () => {
  const valid = await categoryFormRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const payload = {
      parentId: categoryForm.parentId,
      name: categoryForm.name,
      sort: categoryForm.sort,
      status: categoryForm.status
    }
    if (categoryForm.id) {
      await updateCategory(categoryForm.id, payload)
      ElMessage.success('修改成功')
    } else {
      await saveCategory(payload)
      ElMessage.success('新增成功')
    }
    categoryDialog.value = false
    loadCategories()
  } finally {
    submitting.value = false
  }
}

const removeCategory = async (row) => {
  await ElMessageBox.confirm(`确定删除分类「${row.name}」吗？`, '提示', { type: 'warning' })
  await deleteCategory(row.id)
  ElMessage.success('删除成功')
  loadCategories()
}

/* ================= 品牌 ================= */
const brandLoading = ref(false)
const brandList = ref([])
const brandTotal = ref(0)
const brandDialog = ref(false)
const brandFormRef = ref()

const brandQuery = reactive({ pageNum: 1, pageSize: 10, name: '', status: null })

const brandForm = reactive({
  id: null,
  name: '',
  logo: '',
  description: '',
  sort: 0,
  status: 1
})

const brandRules = {
  name: [{ required: true, message: '请输入品牌名称', trigger: 'blur' }]
}

const loadBrands = async () => {
  brandLoading.value = true
  try {
    const res = await getBrandPage({ ...brandQuery })
    brandList.value = res.data.records || []
    brandTotal.value = res.data.total || 0
  } finally {
    brandLoading.value = false
  }
}

const searchBrand = () => {
  brandQuery.pageNum = 1
  loadBrands()
}

const resetBrand = () => {
  Object.assign(brandQuery, { pageNum: 1, pageSize: 10, name: '', status: null })
  loadBrands()
}

const openBrandCreate = () => {
  Object.assign(brandForm, { id: null, name: '', logo: '', description: '', sort: 0, status: 1 })
  brandDialog.value = true
}

const openBrandEdit = (row) => {
  Object.assign(brandForm, { ...row })
  brandDialog.value = true
}

const submitBrand = async () => {
  const valid = await brandFormRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const payload = {
      name: brandForm.name,
      logo: brandForm.logo,
      description: brandForm.description,
      sort: brandForm.sort,
      status: brandForm.status
    }
    if (brandForm.id) {
      await updateBrand(brandForm.id, payload)
      ElMessage.success('修改成功')
    } else {
      await saveBrand(payload)
      ElMessage.success('新增成功')
    }
    brandDialog.value = false
    loadBrands()
  } finally {
    submitting.value = false
  }
}

const removeBrand = async (row) => {
  await ElMessageBox.confirm(`确定删除品牌「${row.name}」吗？`, '提示', { type: 'warning' })
  await deleteBrand(row.id)
  ElMessage.success('删除成功')
  loadBrands()
}

onMounted(async () => {
  await Promise.all([loadCategories(), loadBrands()])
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
</style>
