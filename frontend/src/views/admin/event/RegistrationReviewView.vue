<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import StatusTimeline from '@/components/business/StatusTimeline.vue'
import { fetchEvents } from '@/api/event'
import {
  fetchAdminRegistrations,
  fetchRegistrationDetail,
  recheckRegistrations,
  reviewRegistration
} from '@/api/registration'
import { useStatusChain } from '@/composables/useStatusChain'
import { useTable } from '@/composables/useTable'
import { REGISTRATION_STATUS } from '@/constants/dictionary'
import { statusOptions } from '@/constants/statusMeta'
import { compactParams, toList } from '@/utils/data'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'RegistrationReviewView' })

const route = useRoute()
const events = ref([])
const statusOptionsList = statusOptions('registrationStatus')
const statusFromQuery = statusOptionsList.some(
  (item) => String(item.value) === String(route.query.status)
)
  ? Number(route.query.status)
  : ''
const eventIdFromQuery = route.query.eventId || ''

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable((params) => fetchAdminRegistrations(compactParams(params)), {
    initialQuery: { eventId: eventIdFromQuery, status: statusFromQuery, keyword: '' }
  })

const rejectVisible = ref(false)
const rejecting = ref(false)
const rechecking = ref(false)
const rejectForm = reactive({ id: null, remark: '' })
const detailVisible = ref(false)
const detail = ref(null)
const { logs, loading: chainLoading, loadChain } = useStatusChain()

async function loadEvents() {
  try {
    events.value = toList(await fetchEvents({ page: 1, size: 100 }))
  } catch {
    events.value = []
  }
}

async function handleApprove(row) {
  const data = await reviewRegistration(row.id, { pass: true })
  const recheck = data?.recheck
  let text = '审核通过'
  if (recheck) {
    text +=
      recheck.passed === false
        ? `，但资格复核未通过${recheck.reason ? `：${recheck.reason}` : ''}`
        : '，资格复核通过'
  }
  ElMessage.success(text)
  await load()
}

function openReject(row) {
  rejectForm.id = row.id
  rejectForm.remark = ''
  rejectVisible.value = true
}

async function submitReject() {
  if (!rejectForm.remark.trim()) {
    ElMessage.warning('请填写驳回原因')
    return
  }
  rejecting.value = true
  try {
    await reviewRegistration(rejectForm.id, { pass: false, remark: rejectForm.remark.trim() })
    ElMessage.success('已驳回该报名')
    rejectVisible.value = false
    await load()
  } finally {
    rejecting.value = false
  }
}

async function openDetail(row) {
  detail.value = null
  detailVisible.value = true
  const [data] = await Promise.all([fetchRegistrationDetail(row.id, true), loadChain(row.id)])
  detail.value = data?.registration || null
}

async function handleRecheck() {
  if (!query.eventId) {
    ElMessage.warning('请先选择要复核的赛事')
    return
  }
  rechecking.value = true
  try {
    await recheckRegistrations({ eventId: query.eventId })
    ElMessage.success('批量资格复核完成')
    await load()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    rechecking.value = false
  }
}

onMounted(loadEvents)
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">报名审核</h2>
      <el-button type="warning" plain :loading="rechecking" @click="handleRecheck">
        批量资格复核
      </el-button>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-select v-model="query.eventId" placeholder="选择赛事" clearable style="width: 220px">
          <el-option v-for="item in events" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="query.status" placeholder="报名状态" clearable>
          <el-option
            v-for="item in statusOptionsList"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="姓名 / 学号 / 参赛号"
          clearable
          @keyup.enter="search"
        />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无报名记录">
        <el-table-column prop="eventName" label="赛事" min-width="150" />
        <el-table-column prop="realName" label="姓名" width="100" />
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="groupName" label="组别" min-width="120" />
        <el-table-column prop="bibNo" label="参赛号" width="90" />
        <el-table-column label="报名状态" width="110">
          <template #default="{ row }">
            <StatusTag type="registrationStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="复核结果" width="120">
          <template #default="{ row }">
            <StatusTag type="recheckStatus" :value="row.recheckStatus" />
          </template>
        </el-table-column>
        <el-table-column label="报名时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column prop="rejectReason" label="驳回原因" min-width="140" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="openDetail(row)">详情</el-button>
            <template v-if="row.status === REGISTRATION_STATUS.PENDING">
              <ConfirmButton
                type="success"
                size="small"
                plain
                button-text="通过"
                confirm-text="确定通过该报名吗？通过后将自动执行资格复核。"
                :action="() => handleApprove(row)"
              />
              <el-button size="small" type="danger" plain @click="openReject(row)">驳回</el-button>
            </template>
            <span v-else class="muted">已处理</span>
          </template>
        </el-table-column>
      </BaseTable>
      <div class="pager-wrap">
        <BasePagination
          :page="pagination.page"
          :size="pagination.size"
          :total="total"
          @update:page="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <el-dialog v-model="rejectVisible" title="驳回报名" width="460px">
      <el-form label-width="90px">
        <el-form-item label="驳回原因" required>
          <el-input
            v-model="rejectForm.remark"
            type="textarea"
            :rows="3"
            placeholder="请填写驳回原因（必填）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="submitReject">确认驳回</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="报名详情与状态变更记录" width="680px">
      <el-descriptions v-if="detail" :column="2" border size="small">
        <el-descriptions-item label="赛事">{{ detail.eventName }}</el-descriptions-item>
        <el-descriptions-item label="组别">{{ detail.groupName }}</el-descriptions-item>
        <el-descriptions-item label="姓名 / 学号">
          {{ detail.realName }} / {{ detail.studentNo }}
        </el-descriptions-item>
        <el-descriptions-item label="参赛号">{{ detail.bibNo }}</el-descriptions-item>
        <el-descriptions-item label="当前状态">
          <StatusTag type="registrationStatus" :value="detail.status" />
        </el-descriptions-item>
        <el-descriptions-item label="资格复核">
          <StatusTag type="recheckStatus" :value="detail.recheckStatus" />
        </el-descriptions-item>
        <el-descriptions-item label="报名时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="审核人">{{ detail.reviewerName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="审核时间">{{ formatDateTime(detail.reviewTime) }}</el-descriptions-item>
        <el-descriptions-item label="驳回/复核说明" :span="2">
          {{ detail.rejectReason || detail.recheckReason || '—' }}
        </el-descriptions-item>
      </el-descriptions>
      <el-divider content-position="left">状态变更时间线</el-divider>
      <StatusTimeline :logs="logs" :loading="chainLoading" />
    </el-dialog>
  </section>
</template>
