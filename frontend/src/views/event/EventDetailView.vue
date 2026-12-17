<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import GroupTable from '@/components/business/GroupTable.vue'
import { fetchEventDetail } from '@/api/event'
import { createRegistration } from '@/api/registration'
import { statusLabel } from '@/constants/statusMeta'
import { formatDateTime } from '@/utils/format'
import { isPhone } from '@/utils/validate'

defineOptions({ name: 'EventDetailView' })

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const submitting = ref(false)
const eventInfo = ref(null)
const groups = ref([])
const selectedGroupId = ref(null)
const formRef = ref()

const form = reactive({
  emergencyName: '',
  emergencyPhone: '',
  clothesSize: 'M',
  agree: false
})

function validatePhone(rule, value, callback) {
  if (!isPhone(value)) {
    callback(new Error('手机号格式不正确'))
    return
  }
  callback()
}

function validateAgree(rule, value, callback) {
  if (!value) {
    callback(new Error('请阅读并同意《参赛免责声明》'))
    return
  }
  callback()
}

const rules = {
  emergencyName: [{ required: true, message: '请输入紧急联系人姓名', trigger: 'blur' }],
  emergencyPhone: [
    { required: true, message: '请输入紧急联系人手机号', trigger: 'blur' },
    { validator: validatePhone, trigger: 'blur' }
  ],
  clothesSize: [{ required: true, message: '请选择服装尺码', trigger: 'change' }],
  agree: [{ validator: validateAgree, trigger: 'change' }]
}

const selectedGroup = computed(
  () => groups.value.find((group) => Number(group.id) === Number(selectedGroupId.value)) || null
)
const canRegister = computed(() => Number(eventInfo.value?.status) === 1)

async function loadDetail() {
  loading.value = true
  try {
    const data = await fetchEventDetail(route.params.id)
    const info = data?.event || data || {}
    eventInfo.value = info
    groups.value = data?.groups || info.groups || []
  } catch {
    eventInfo.value = null
    groups.value = []
  } finally {
    loading.value = false
  }
}

function handleSelect(group) {
  selectedGroupId.value = group.id
}

async function submit() {
  if (!selectedGroupId.value) {
    ElMessage.warning('请先选择报名组别')
    return
  }
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  submitting.value = true
  try {
    const data = await createRegistration({
      eventId: Number(route.params.id),
      groupId: Number(selectedGroupId.value),
      emergencyName: form.emergencyName.trim(),
      emergencyPhone: form.emergencyPhone.trim(),
      clothesSize: form.clothesSize
    })
    const bibText = data?.bibNo ? `，参赛号 ${data.bibNo}` : ''
    ElMessage.success(`报名已提交${bibText}，请等待审核`)
    formRef.value.resetFields()
    selectedGroupId.value = null
    await loadDetail()
  } finally {
    submitting.value = false
  }
}

onMounted(loadDetail)
</script>

<template>
  <section v-loading="loading" class="page">
    <div class="page-header">
      <h2 class="page-title">{{ eventInfo?.name || '赛事详情' }}</h2>
      <div class="page-toolbar">
        <el-button @click="router.back()">返回</el-button>
      </div>
    </div>

    <el-empty v-if="!loading && !eventInfo" description="赛事不存在或已下架" />

    <template v-if="eventInfo">
      <el-card shadow="never">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="赛事类型">
            {{ statusLabel('eventType', eventInfo.type) }}
          </el-descriptions-item>
          <el-descriptions-item label="赛事状态">
            {{ statusLabel('eventStatus', eventInfo.status) }}
          </el-descriptions-item>
          <el-descriptions-item label="比赛地点">
            {{ eventInfo.location || '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="比赛日期">
            {{ eventInfo.eventDate || '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="报名开始">
            {{ formatDateTime(eventInfo.signStart) }}
          </el-descriptions-item>
          <el-descriptions-item label="报名截止">
            {{ formatDateTime(eventInfo.signEnd) }}
          </el-descriptions-item>
          <el-descriptions-item label="赛事说明" :span="2">
            {{ eventInfo.description || '暂无说明' }}
          </el-descriptions-item>
        </el-descriptions>
      </el-card>

      <el-card shadow="never">
        <template #header>报名组别</template>
        <GroupTable
          :groups="groups"
          :selected-id="selectedGroupId"
          :selectable="canRegister"
          @select="handleSelect"
        />
      </el-card>

      <el-card shadow="never">
        <template #header>报名信息</template>
        <el-alert
          v-if="!canRegister"
          type="warning"
          :closable="false"
          show-icon
          title="当前赛事不在报名中状态，提交可能被后端拒绝。"
          style="margin-bottom: 12px"
        />
        <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
          <el-form-item label="报名组别">
            <span v-if="selectedGroup">{{ selectedGroup.name }}</span>
            <span v-else class="muted">请先在上方组别表中选择组别</span>
          </el-form-item>
          <el-form-item label="紧急联系人" prop="emergencyName">
            <el-input v-model="form.emergencyName" placeholder="请输入紧急联系人姓名" clearable />
          </el-form-item>
          <el-form-item label="联系电话" prop="emergencyPhone">
            <el-input
              v-model="form.emergencyPhone"
              maxlength="11"
              placeholder="请输入紧急联系人手机号"
              clearable
            />
          </el-form-item>
          <el-form-item label="服装尺码" prop="clothesSize">
            <el-select v-model="form.clothesSize" style="width: 160px">
              <el-option label="S" value="S" />
              <el-option label="M" value="M" />
              <el-option label="L" value="L" />
              <el-option label="XL" value="XL" />
            </el-select>
          </el-form-item>
          <el-form-item prop="agree">
            <el-checkbox v-model="form.agree">我已阅读并同意《参赛免责声明》</el-checkbox>
          </el-form-item>
          <div class="form-actions" style="justify-content: flex-start">
            <el-button
              type="primary"
              :loading="submitting"
              :disabled="!selectedGroupId"
              @click="submit"
            >
              提交报名
            </el-button>
            <el-button @click="router.push('/events')">返回列表</el-button>
          </div>
        </el-form>
      </el-card>
    </template>
  </section>
</template>
