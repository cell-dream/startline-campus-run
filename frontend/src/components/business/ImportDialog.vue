<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import UploadFile from '@/components/base/UploadFile.vue'
import { saveBlobResponse } from '@/utils/download'

defineOptions({ name: 'ImportDialog' })

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '批量导入' },
  templateName: { type: String, default: '导入模板.xlsx' },
  downloadTemplate: { type: Function, default: null },
  submitImport: { type: Function, required: true },
  tip: { type: String, default: '仅支持 .xlsx 文件，大小不超过 5MB' }
})

const emit = defineEmits(['update:modelValue', 'imported'])

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const file = ref(null)
const importing = ref(false)
const receipt = ref(null)

watch(
  () => props.modelValue,
  (isVisible) => {
    if (isVisible) {
      file.value = null
      receipt.value = null
    }
  }
)

function handleSelect(raw) {
  file.value = raw
  receipt.value = null
}

async function handleDownload() {
  if (!props.downloadTemplate) {
    return
  }
  try {
    const response = await props.downloadTemplate()
    saveBlobResponse(response, props.templateName)
  } catch {
    ElMessage.error('模板下载失败，请稍后重试')
  }
}

function normalizeReceipt(data) {
  const failures = Array.isArray(data?.failures) ? data.failures : []
  return {
    total: Number(data?.total ?? 0),
    success: Number(data?.success ?? 0),
    failures
  }
}

async function handleImport() {
  if (!file.value) {
    ElMessage.warning('请先选择要导入的文件')
    return
  }
  importing.value = true
  try {
    const data = await props.submitImport(file.value)
    receipt.value = normalizeReceipt(data)
    ElMessage.success('导入处理完成')
    emit('imported', receipt.value)
  } catch {
    // 业务错误提示由请求拦截器统一处理
  } finally {
    importing.value = false
  }
}
</script>

<template>
  <el-dialog v-model="visible" :title="title" width="640px" destroy-on-close>
    <div class="import-dialog">
      <p class="import-dialog__tip">{{ tip }}</p>
      <div class="import-dialog__actions">
        <el-button v-if="downloadTemplate" plain @click="handleDownload">下载模板</el-button>
        <UploadFile
          accept=".xlsx,.xls"
          :max-size="5 * 1024 * 1024"
          button-text="选择 Excel 文件"
          @select="handleSelect"
        />
      </div>
      <div v-if="receipt" class="import-dialog__receipt">
        <el-alert
          :type="receipt.failures.length > 0 ? 'warning' : 'success'"
          :closable="false"
          show-icon
          :title="`共 ${receipt.total} 条，成功 ${receipt.success} 条，失败 ${receipt.failures.length} 条`"
        />
        <el-table
          v-if="receipt.failures.length > 0"
          :data="receipt.failures"
          border
          size="small"
          max-height="220"
          style="margin-top: 10px; width: 100%"
        >
          <el-table-column prop="row" label="行号" width="80" />
          <el-table-column prop="reason" label="失败原因" min-width="200" />
        </el-table>
      </div>
    </div>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
      <el-button type="primary" :loading="importing" @click="handleImport">开始导入</el-button>
    </template>
  </el-dialog>
</template>
