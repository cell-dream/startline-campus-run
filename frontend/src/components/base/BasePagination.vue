<script setup>
defineOptions({ name: 'BasePagination' })

defineProps({
  page: { type: Number, default: 1 },
  size: { type: Number, default: 10 },
  total: { type: Number, default: 0 },
  pageSizes: { type: Array, default: () => [10, 20, 50] },
  layout: { type: String, default: 'total, sizes, prev, pager, next, jumper' }
})

const emit = defineEmits(['update:page', 'update:size', 'page-change', 'size-change'])

function handlePage(value) {
  emit('update:page', value)
  emit('page-change', value)
}

function handleSize(value) {
  emit('update:size', value)
  emit('size-change', value)
}
</script>

<template>
  <div class="base-pagination">
    <el-pagination
      :current-page="page"
      :page-size="size"
      :page-sizes="pageSizes"
      :total="total"
      :layout="layout"
      background
      @update:current-page="handlePage"
      @update:page-size="handleSize"
    />
  </div>
</template>
