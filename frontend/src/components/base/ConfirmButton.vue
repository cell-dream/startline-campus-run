<script setup>
import { ref } from 'vue'
import { ElMessageBox } from 'element-plus'

defineOptions({ name: 'ConfirmButton' })

const props = defineProps({
  confirmText: { type: String, default: '确定执行该操作吗？' },
  title: { type: String, default: '操作确认' },
  buttonText: { type: String, default: '' },
  type: { type: String, default: 'primary' },
  size: { type: String, default: 'default' },
  plain: { type: Boolean, default: false },
  link: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
  action: { type: Function, default: null }
})

const emit = defineEmits(['done'])
const loading = ref(false)

async function handleClick() {
  if (!props.action) {
    return
  }
  try {
    await ElMessageBox.confirm(props.confirmText, props.title, {
      type: 'warning',
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  loading.value = true
  try {
    await props.action()
    emit('done')
  } catch {
    // 业务错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <el-button
    :type="type"
    :size="size"
    :plain="plain"
    :link="link"
    :disabled="disabled"
    :loading="loading"
    @click="handleClick"
  >
    <slot>{{ buttonText }}</slot>
  </el-button>
</template>
