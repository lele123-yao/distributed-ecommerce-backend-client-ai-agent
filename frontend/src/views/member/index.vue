<template>
  <div>
    <div class="page-head fade-up">
      <div>
        <h2 class="page-title">会员管理</h2>
        <p class="page-desc">维护会员资料、等级与状态，会员 ID 同时作为订单分库分表的分片键</p>
      </div>
    </div>

    <div class="mall-card fade-up fade-up-1">
      <div class="toolbar">
        <el-form :inline="true" :model="query" class="search-form">
          <el-form-item label="关键字">
            <el-input
              v-model="query.keyword"
              placeholder="账号 / 昵称 / 手机号"
              clearable
              style="width: 200px"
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
        <div class="spacer"></div>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增会员</el-button>
      </div>

      <el-table v-loading="loading" :data="list" border stripe>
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
          @size-change="loadData"
          @current-change="loadData"
        />
      </div>
    </div>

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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import ImageUpload from '@/components/ImageUpload.vue'
import {
  changeMemberStatus,
  deleteMember,
  getMemberPage,
  saveMember,
  updateMember
} from '@/api'
import { formatDateTime, MEMBER_LEVEL } from '@/utils/format'

const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref()

const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', level: null, status: null })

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
  loadData()
}

const handleReset = () => {
  Object.assign(query, { pageNum: 1, pageSize: 10, keyword: '', level: null, status: null })
  loadData()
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

.avatar-row {
  display: flex;
  justify-content: center;
  margin-bottom: 10px;
}
</style>
