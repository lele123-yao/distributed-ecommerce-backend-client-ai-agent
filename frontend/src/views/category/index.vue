<template>
  <div class="category-page">
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">分类与品牌</h2>
        <p class="page-desc">商品分类树与品牌库，分类树数据走 Caffeine + Redis 两级缓存</p>
      </div>
      <div class="page-actions">
        <el-tag type="info" effect="plain" class="cache-tag">
          <el-icon><Coin /></el-icon>
          缓存 Key：mall:cache:category:tree
        </el-tag>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="mall-card fade-up fade-up-1 category-tabs">
      <!-- ============ 商品分类 ============ -->
      <el-tab-pane label="商品分类" name="category">
        <div class="category-layout">
          <!-- 左：分类树 -->
          <div class="tree-panel">
            <div class="panel-head">
              <div class="panel-title">
                分类树
                <span class="count-pill">{{ categoryCount }}</span>
              </div>
              <el-button size="small" type="primary" :icon="Plus" @click="openCategoryCreate(null)">
                一级分类
              </el-button>
            </div>

            <el-input
              v-model="categoryKeyword"
              placeholder="搜索分类名称"
              clearable
              :prefix-icon="Search"
              class="tree-search"
            />

            <div class="tree-tools">
              <span class="text-muted">点击节点查看并管理子分类</span>
              <el-button link type="primary" :icon="Sort" @click="toggleExpand">
                {{ expandAll ? '折叠全部' : '展开全部' }}
              </el-button>
            </div>

            <div v-loading="categoryLoading" class="tree-body">
              <el-tree
                ref="categoryTreeRef"
                :key="tableKey"
                :data="categoryTree"
                node-key="id"
                :props="{ label: 'name', children: 'children' }"
                :filter-node-method="filterCategoryNode"
                :default-expand-all="expandAll"
                :expand-on-click-node="false"
                highlight-current
                @node-click="handleCategorySelect"
              >
                <template #default="{ data }">
                  <div class="tree-node">
                    <span class="tree-node-name">{{ data.name }}</span>
                    <span class="tree-node-meta">
                      <span v-if="data.children?.length" class="child-count">{{ data.children.length }}</span>
                      <span class="status-dot" :class="{ off: data.status !== 1 }"></span>
                    </span>
                  </div>
                </template>
              </el-tree>

              <el-empty
                v-if="!categoryLoading && !categoryTree.length"
                description="暂无分类数据"
                :image-size="70"
              />
            </div>

            <div class="tree-tip">
              <el-icon><InfoFilled /></el-icon>
              树结构变更后会自动刷新两级缓存
            </div>
          </div>

          <!-- 右：选中分类详情 + 子分类表格 -->
          <div class="detail-panel">
            <!-- 分类占比可视化（纯展示，基于现有分类树） -->
            <div class="cat-share">
              <div class="cat-share-head">
                <span class="cat-share-title">分类占比</span>
                <span class="text-muted">按一级分类下子类目数量统计</span>
              </div>
              <div v-if="categoryShare.total" class="cat-share-bar">
                <span
                  v-for="(r, idx) in categoryShare.rows"
                  :key="r.id"
                  class="cat-share-seg"
                  :style="{ width: r.percent + '%', background: shareColor(idx) }"
                  :title="`${r.name}：${r.count} 个子类目（${r.percent}%）`"
                ></span>
              </div>
              <div v-else class="cat-share-empty text-muted">暂无分类数据</div>
              <div class="cat-share-legend">
                <div
                  v-for="(r, idx) in categoryShare.rows"
                  :key="r.id"
                  class="cat-share-legend-item"
                >
                  <span class="cat-share-dot" :style="{ background: shareColor(idx) }"></span>
                  <span class="cat-share-name" :title="r.name">{{ r.name }}</span>
                  <span class="cat-share-num">{{ r.count }}</span>
                  <span class="cat-share-percent">{{ r.percent }}%</span>
                </div>
              </div>
            </div>

            <template v-if="selectedCategory">
              <div class="selected-head">
                <div class="selected-info">
                  <div class="selected-name">
                    {{ selectedCategory.name }}
                    <el-tag :type="selectedCategory.status === 1 ? 'success' : 'info'" size="small">
                      {{ selectedCategory.status === 1 ? '启用' : '停用' }}
                    </el-tag>
                  </div>
                  <div class="selected-meta">
                    ID：{{ selectedCategory.id }}
                    <span class="dot">·</span>
                    排序：{{ selectedCategory.sort }}
                    <span class="dot">·</span>
                    创建于 {{ formatDateTime(selectedCategory.createTime) }}
                  </div>
                </div>
                <div class="selected-actions">
                  <el-button
                    v-if="selectedCategory.parentId === 0"
                    size="small"
                    type="primary"
                    :icon="Plus"
                    @click="openCategoryCreate(selectedCategory)"
                  >
                    新增子分类
                  </el-button>
                  <el-button size="small" :icon="Edit" @click="openCategoryEdit(selectedCategory)">
                    编辑
                  </el-button>
                  <el-button size="small" type="danger" plain @click="removeCategory(selectedCategory)">
                    删除
                  </el-button>
                </div>
              </div>

              <div class="mini-stats">
                <div class="mini-stat">
                  <span class="mini-value">{{ selectedStats.total }}</span>
                  <span class="mini-label">子分类</span>
                </div>
                <div class="mini-stat">
                  <span class="mini-value mini-green">{{ selectedStats.enabled }}</span>
                  <span class="mini-label">已启用</span>
                </div>
                <div class="mini-stat">
                  <span class="mini-value mini-muted">{{ selectedStats.disabled }}</span>
                  <span class="mini-label">已停用</span>
                </div>
                <div class="mini-stat">
                  <span class="mini-value">{{ selectedCategory.parentId === 0 ? '一级分类' : '二级分类' }}</span>
                  <span class="mini-label">当前层级</span>
                </div>
              </div>

              <div class="sub-head">
                <span class="sub-title">子分类列表</span>
                <span class="text-muted">共 {{ selectedChildren.length }} 条</span>
              </div>

              <el-table :data="selectedChildren" border stripe>
                <template #empty>
                  <el-empty description="该分类下暂无子分类" :image-size="80" />
                </template>
                <el-table-column prop="name" label="分类名称" min-width="200" />
                <el-table-column prop="id" label="ID" width="80" />
                <el-table-column prop="sort" label="排序" width="90" />
                <el-table-column label="状态" width="100">
                  <template #default="{ row }">
                    <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
                      {{ row.status === 1 ? '启用' : '停用' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="创建时间" width="180">
                  <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
                </el-table-column>
                <el-table-column label="操作" width="150" fixed="right">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="openCategoryEdit(row)">编辑</el-button>
                    <el-button link type="danger" @click="removeCategory(row)">删除</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </template>

            <el-empty v-else description="请从左侧选择一个分类" :image-size="100" />
          </div>
        </div>
      </el-tab-pane>

      <!-- ============ 品牌管理 ============ -->
      <el-tab-pane label="品牌管理" name="brand">
        <div class="filter-card">
          <el-form :inline="true" :model="brandQuery" class="search-form">
            <el-form-item label="品牌名称">
              <el-input
                v-model="brandQuery.name"
                placeholder="请输入品牌名称"
                clearable
                style="width: 180px"
                @keyup.enter="searchBrand"
              />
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
          <div class="brand-create">
            <el-button type="primary" :icon="Plus" @click="openBrandCreate">新增品牌</el-button>
          </div>
        </div>

        <FilterTags :tags="activeBrandTags" @remove="removeBrandTag" @clear="resetBrand" />
        <div class="list-total text-muted">共 {{ brandTotal }} 条</div>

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
            @size-change="handleBrandPageChange"
            @current-change="handleBrandPageChange"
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
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Edit, Plus, Refresh, Search, Sort } from '@element-plus/icons-vue'
import ImageUpload from '@/components/ImageUpload.vue'
import FilterTags from '@/components/FilterTags.vue'
import { readFilterFromUrl, writeFilterToUrl } from '@/composables/useFilterUrl'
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
const categoryTreeRef = ref()
const categoryKeyword = ref('')
// 当前在右侧展示的分类节点
const selectedCategory = ref(null)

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

// 右侧子分类列表
const selectedChildren = computed(() => selectedCategory.value?.children || [])

// 右侧子分类统计
const selectedStats = computed(() => {
  const children = selectedChildren.value
  return {
    total: children.length,
    enabled: children.filter((n) => n.status === 1).length,
    disabled: children.filter((n) => n.status !== 1).length
  }
})

/* ============ 分类占比可视化（基于现有分类树数据，纯展示） ============ */
// 递归统计一个节点下所有后代子分类数量
const countDescendants = (node) => {
  let count = 0
  const walk = (n) => {
    if (!n.children?.length) return
    n.children.forEach((c) => {
      count++
      walk(c)
    })
  }
  walk(node)
  return count
}

const SHARE_COLORS = [
  '#2f6feb',
  '#ff4d4f',
  '#13a8a8',
  '#fa8c16',
  '#7a5cff',
  '#389e0d',
  '#eb2f96',
  '#13c2c2'
]
const shareColor = (i) => SHARE_COLORS[i % SHARE_COLORS.length]

// 一级分类下子类目数量占比
const categoryShare = computed(() => {
  const roots = categoryTree.value || []
  const rows = roots.map((r) => ({
    id: r.id,
    name: r.name,
    count: countDescendants(r)
  }))
  const total = rows.reduce((s, r) => s + r.count, 0)
  return {
    total,
    rows: rows.map((r) => ({
      ...r,
      percent: total > 0 ? Math.round((r.count / total) * 100) : 0
    }))
  }
})

// 在整棵树中按 id 查找节点
const findNode = (nodes, id) => {
  for (const node of nodes) {
    if (node.id === id) return node
    if (node.children?.length) {
      const found = findNode(node.children, id)
      if (found) return found
    }
  }
  return null
}

const loadCategories = async () => {
  categoryLoading.value = true
  try {
    const res = await getCategoryTree()
    categoryTree.value = res.data || []
    // 刷新后保持选中项，失效时回退到第一个一级分类
    const current = selectedCategory.value
      ? findNode(categoryTree.value, selectedCategory.value.id)
      : null
    selectedCategory.value = current || categoryTree.value[0] || null
    nextTick(() => {
      if (selectedCategory.value && categoryTreeRef.value) {
        categoryTreeRef.value.setCurrentKey(selectedCategory.value.id)
      }
    })
  } finally {
    categoryLoading.value = false
  }
}

// 树节点点击：切换右侧展示内容
const handleCategorySelect = (data) => {
  if (!data) return
  selectedCategory.value = data
}

// 分类名称过滤
const filterCategoryNode = (value, data) => {
  if (!value) return true
  return String(data.name || '').includes(value)
}

watch(categoryKeyword, (value) => {
  categoryTreeRef.value?.filter(value)
})

const toggleExpand = () => {
  expandAll.value = !expandAll.value
  tableKey.value++
  nextTick(() => {
    if (selectedCategory.value && categoryTreeRef.value) {
      categoryTreeRef.value.setCurrentKey(selectedCategory.value.id)
    }
  })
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

const route = useRoute()
const router = useRouter()

const defaultBrandQuery = { pageNum: 1, pageSize: 10, name: '', status: null }

const brandQuery = reactive({ ...defaultBrandQuery })

// 刷新或从分享链接进入时，用地址栏参数还原品牌筛选条件
Object.assign(brandQuery, readFilterFromUrl(route.query, defaultBrandQuery))

// 当前生效的品牌筛选条件（用于 FilterTags 回显）
const activeBrandTags = computed(() => {
  const tags = []
  if (brandQuery.name) tags.push({ key: 'name', label: `品牌名称：${brandQuery.name}` })
  if (brandQuery.status === 0 || brandQuery.status === 1) {
    tags.push({ key: 'status', label: `状态：${brandQuery.status === 1 ? '启用' : '停用'}` })
  }
  return tags
})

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
  writeFilterToUrl(router, brandQuery, defaultBrandQuery)
  loadBrands()
}

const resetBrand = () => {
  Object.assign(brandQuery, defaultBrandQuery)
  writeFilterToUrl(router, brandQuery, defaultBrandQuery)
  loadBrands()
}

// 分页变化：页码不写入地址栏，但保持筛选条件同步
const handleBrandPageChange = () => {
  writeFilterToUrl(router, brandQuery, defaultBrandQuery)
  loadBrands()
}

// 移除单个品牌筛选条件：重置为默认值后重新查询
const removeBrandTag = (key) => {
  brandQuery[key] = defaultBrandQuery[key]
  searchBrand()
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
.category-page .page-head {
  margin-bottom: 16px;
}

.cache-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 30px;
}

.category-tabs :deep(.el-tabs__header) {
  margin-bottom: 18px;
}

/* 两栏布局 */
.category-layout {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.tree-panel {
  width: 320px;
  flex-shrink: 0;
  background: #fbfcff;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 14px;
  display: flex;
  flex-direction: column;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.panel-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.panel-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: var(--grad-primary);
}

.count-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 22px;
  height: 18px;
  padding: 0 6px;
  border-radius: 999px;
  background: #eaf1fd;
  color: var(--mall-primary);
  font-size: 11px;
  font-weight: 600;
}

.tree-search {
  margin-bottom: 10px;
}

.tree-tools {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-bottom: 10px;
  margin-bottom: 6px;
  border-bottom: 1px dashed #eef1f6;
}

.tree-body {
  max-height: 470px;
  overflow: auto;
  min-height: 200px;
}

.tree-body :deep(.el-tree) {
  background: transparent;
  --el-tree-node-hover-bg-color: #f2f6ff;
}

.tree-body :deep(.el-tree-node__content) {
  height: 34px;
  border-radius: 8px;
}

.tree-body :deep(.el-tree-node__content.is-current) {
  background: #eaf1fd;
  color: var(--mall-primary);
}

.tree-node {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-right: 8px;
}

.tree-node-name {
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.tree-node-meta {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.child-count {
  font-size: 10px;
  color: var(--mall-muted);
  background: #f0f3f9;
  border-radius: 999px;
  padding: 0 6px;
  line-height: 16px;
}

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #52c41a;
}

.status-dot.off {
  background: #c6ced9;
}

.tree-tip {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed #eef1f6;
  font-size: 11px;
  color: var(--mall-muted);
}

/* 右侧详情 */
.detail-panel {
  flex: 1;
  min-width: 0;
  background: #fff;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 16px;
}

.selected-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px dashed #eef1f6;
}

.selected-info {
  min-width: 0;
}

.selected-name {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 18px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.selected-meta {
  margin-top: 6px;
  font-size: 12px;
  color: var(--mall-muted);
}

.selected-meta .dot {
  margin: 0 6px;
  color: #c3ccd9;
}

.selected-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.mini-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin: 14px 0 16px;
}

.mini-stat {
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 10px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.mini-value {
  font-size: 16px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.mini-green {
  color: #389e0d;
}

.mini-muted {
  color: var(--mall-muted);
}

.mini-label {
  font-size: 11px;
  color: var(--mall-muted);
}

.sub-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.sub-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--mall-text-strong);
}

/* 品牌筛选 */
.filter-card {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 14px 16px 4px;
  margin-bottom: 14px;
}

.filter-card :deep(.el-form-item) {
  margin-bottom: 10px;
}

.brand-create {
  padding-bottom: 10px;
  flex-shrink: 0;
}

.list-total {
  margin-bottom: 10px;
}

@media (max-width: 1100px) {
  .category-layout {
    flex-direction: column;
  }

  .tree-panel {
    width: 100%;
  }

  .mini-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

/* 分类占比可视化 */
.cat-share {
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 12px;
  padding: 14px 16px;
  margin-bottom: 14px;
}

.cat-share-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.cat-share-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 700;
  color: var(--mall-text-strong);
}

.cat-share-title::before {
  content: '';
  width: 3px;
  height: 13px;
  border-radius: 3px;
  background: var(--grad-primary);
}

.cat-share-bar {
  display: flex;
  width: 100%;
  height: 14px;
  border-radius: 999px;
  overflow: hidden;
  background: #eef1f6;
}

.cat-share-seg {
  display: block;
  height: 100%;
  transition: width 0.3s ease;
}

.cat-share-empty {
  text-align: center;
  padding: 8px 0;
}

.cat-share-legend {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 8px 14px;
  margin-top: 12px;
}

.cat-share-legend-item {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
  color: var(--mall-sub-text);
}

.cat-share-dot {
  width: 10px;
  height: 10px;
  border-radius: 3px;
  flex-shrink: 0;
}

.cat-share-name {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cat-share-num {
  font-weight: 700;
  color: var(--mall-text-strong);
}

.cat-share-percent {
  color: var(--mall-muted);
  font-variant-numeric: tabular-nums;
}
</style>
