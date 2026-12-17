<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'

defineOptions({ name: 'UploadFile' })

const props = defineProps({
  accept: { type: String, default: '.png,.jpg,.jpeg' },
  maxSize: { type: Number, default: 2 * 1024 * 1024 },
  buttonText: { type: String, default: '选择文件' },
  tip: { type: String, default: '' },
  disabled: { type: Boolean, default: false }
})

const emit = defineEmits(['select'])
const fileName = ref('')

function handleChange(uploadFile) {
  const raw = uploadFile?.raw
  if (!raw) {
    return
  }
  const acceptList = props.accept
    .split(',')
    .map((item) => item.trim().toLowerCase())
    .filter(Boolean)
  const name = raw.name.toLowerCase()
  const matched =
    acceptList.length === 0 ||
    acceptList.some((ext) => (ext.startsWith('.') ? name.endsWith(ext) : raw.type === ext))
  if (!matched) {
    ElMessage.error(`文件类型不合规，仅支持：${props.accept}`)
    return
  }
  if (raw.size > props.maxSize) {
    const limitMb = Math.round((props.maxSize / 1024 / 1024) * 10) / 10
    ElMessage.error(`文件大小不能超过 ${limitMb}MB`)
    return
  }
  fileName.value = raw.name
  emit('select', raw)
}
</script>

<template>
  <div class="upload-file">
    <el-upload
      :accept="accept"
      :auto-upload="false"
      :show-file-list="false"
      :disabled="disabled"
      :on-change="handleChange"
    >
      <el-button type="primary" plain :disabled="disabled">{{ buttonText }}</el-button>
    </el-upload>
    <span v-if="fileName" class="upload-file__name">{{ fileName }}</span>
    <span v-if="tip" class="upload-file__tip">{{ tip }}</span>
  </div>
</template>
