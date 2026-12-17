<script setup>
defineOptions({ name: 'BaseTable' })

defineProps({
  data: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  rowKey: { type: String, default: '' },
  emptyText: { type: String, default: '暂无数据' }
})
</script>

<template>
  <el-table
    v-loading="loading"
    :data="data"
    :row-key="rowKey || undefined"
    :empty-text="emptyText"
    border
    stripe
    style="width: 100%"
  >
    <slot />
  </el-table>
</template>
