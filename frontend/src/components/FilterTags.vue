<template>
  <!-- 已筛选条件回显条：无筛选条件时不渲染任何 DOM -->
  <div v-if="tags.length" class="filter-tags">
    <span class="filter-tags__label">已筛选</span>
    <div class="filter-tags__list">
      <el-tag
        v-for="tag in tags"
        :key="tag.key"
        size="small"
        type="info"
        closable
        @close="emit('remove', tag.key)"
      >
        {{ tag.label }}
      </el-tag>
    </div>
    <el-button link type="primary" @click="emit('clear')">清空全部</el-button>
  </div>
</template>

<script setup>
// 通用「已筛选条件」回显条：展示当前生效的筛选条件，支持单个移除与一键清空
defineProps({
  tags: {
    type: Array,
    default: () => []
  }
})

const emit = defineEmits(['remove', 'clear'])
</script>

<style scoped>
.filter-tags {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 10px;
  padding: 10px 14px;
  margin-bottom: 14px;
}

.filter-tags__label {
  flex-shrink: 0;
  font-size: 12px;
  color: #8a94a6;
}

.filter-tags__list {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  flex: 1;
}
</style>
