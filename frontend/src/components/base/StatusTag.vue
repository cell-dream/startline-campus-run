<script setup>
import { computed } from 'vue'
import { statusMeta } from '@/constants/statusMeta'

defineOptions({ name: 'StatusTag' })

const props = defineProps({
  type: { type: String, required: true },
  value: { type: [Number, String, Boolean], default: null }
})

const meta = computed(() => statusMeta(props.type, props.value))
</script>

<template>
  <el-tag :type="meta.tone" size="small" effect="light" disable-transitions>{{ meta.label }}</el-tag>
</template>
