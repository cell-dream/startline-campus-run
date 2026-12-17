<script setup>
import { computed } from 'vue'

defineOptions({ name: 'QrCodeDialog' })

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  src: { type: String, default: '' },
  title: { type: String, default: '我的体测二维码' },
  tip: { type: String, default: '二维码由服务端生成并缓存，体测检录时向老师出示即可。' }
})

const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})
</script>

<template>
  <el-dialog v-model="visible" :title="title" width="360px" align-center>
    <div class="qr-dialog">
      <img v-if="src" class="qr-dialog__image" :src="src" alt="体测二维码" />
      <el-empty v-else description="暂无二维码" :image-size="72" />
      <p class="qr-dialog__tip">{{ tip }}</p>
    </div>
  </el-dialog>
</template>
