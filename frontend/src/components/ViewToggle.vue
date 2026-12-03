<template>
  <el-radio-group
    :model-value="modelValue"
    size="small"
    @update:model-value="(v) => $emit('update:modelValue', v)"
  >
    <el-radio-button value="card">
      <el-icon style="margin-right: 3px"><Grid /></el-icon>卡片
    </el-radio-button>
    <el-radio-button value="table">
      <el-icon style="margin-right: 3px"><List /></el-icon>表格
    </el-radio-button>
  </el-radio-group>
</template>

<script setup>
import { Grid, List } from '@element-plus/icons-vue'

defineProps({
  modelValue: {
    type: String,
    default: 'card'
  }
})
defineEmits(['update:modelValue'])
</script>
