<template>
  <div class="image-upload">
    <el-upload
      class="uploader"
      :show-file-list="false"
      :http-request="handleUpload"
      :before-upload="beforeUpload"
      accept="image/png,image/jpeg,image/gif,image/webp"
      drag
    >
      <div class="upload-box" :style="{ width: width + 'px', height: height + 'px' }">
        <img v-if="modelValue" :src="modelValue" class="preview" alt="preview" />
        <div v-else class="placeholder">
          <el-icon :size="22"><Plus /></el-icon>
          <span v-if="tip" class="tip">{{ tip }}</span>
        </div>
        <div v-if="uploading" class="mask">
          <el-icon class="is-loading" :size="22"><Loading /></el-icon>
        </div>
      </div>
    </el-upload>
    <div v-if="showClear && modelValue" class="clear-btn" @click.stop="clear">
      移除图片
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { uploadFile } from '@/api'

const props = defineProps({
  modelValue: { type: String, default: '' },
  dir: { type: String, default: 'common' },
  size: { type: Number, default: 100 },
  width: { type: Number, default: 0 },
  tip: { type: String, default: '上传图片' },
  showClear: { type: Boolean, default: true }
})

const emit = defineEmits(['update:modelValue'])

const uploading = ref(false)
const width = computed(() => props.width || props.size)
const height = computed(() => props.size)

const beforeUpload = (file) => {
  const isImage = file.type.startsWith('image/')
  if (!isImage) {
    ElMessage.error('只能上传图片文件')
    return false
  }
  if (file.size / 1024 / 1024 > 10) {
    ElMessage.error('图片大小不能超过 10MB')
    return false
  }
  return true
}

// 自定义上传：走统一 Axios 实例（自动携带 JWT）
const handleUpload = async ({ file }) => {
  uploading.value = true
  try {
    const res = await uploadFile(file, props.dir)
    emit('update:modelValue', res.data.url)
    ElMessage.success('上传成功')
  } catch (e) {
    // 错误提示已在请求拦截器中统一处理
  } finally {
    uploading.value = false
  }
}

const clear = () => emit('update:modelValue', '')
</script>

<style scoped>
.uploader :deep(.el-upload-dragger) {
  padding: 0;
  border: 1px dashed #d6dee9;
  border-radius: 10px;
  overflow: hidden;
  background: #fafbfe;
}

.uploader :deep(.el-upload-dragger:hover) {
  border-color: var(--el-color-primary);
}

.upload-box {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}

.preview {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: #98a4b3;
}

.tip {
  font-size: 12px;
}

.mask {
  position: absolute;
  inset: 0;
  background: rgba(255, 255, 255, 0.7);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--el-color-primary);
}

.clear-btn {
  margin-top: 6px;
  font-size: 12px;
  color: #9aa5b4;
  cursor: pointer;
  text-align: center;
}

.clear-btn:hover {
  color: #f56c6c;
}
</style>
