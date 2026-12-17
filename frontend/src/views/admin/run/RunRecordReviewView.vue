<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchAdminRunRecords, reviewRunRecord } from '@/api/run'
import { useTable } from '@/composables/useTable'
import { RUN_RECORD_STATUS } from '@/constants/dictionary'
import { statusOptions } from '@/constants/statusMeta'
import { compactParams } from '@/utils/data'
import { formatDateTime, formatDuration, formatPace } from '@/utils/format'

defineOptions({ name: 'RunRecordReviewView' })

const statusOptionsList = statusOptions('runRecordStatus')

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable((params) => fetchAdminRunRecords(compactParams(params)), {
    initialQuery: { status: RUN_RECORD_STATUS.PENDING, keyword: '' }
  })

const detailVisible = ref(false)
const detailRow = ref(null)

const rejectVisible = ref(false)
const rejecting = ref(false)
const rejectForm = reactive({ id: null, remark: '' })

function distanceText(row) {
  if (row.distanceKm !== null && row.distanceKm !== undefined) {
    return `${Number(row.distanceKm).toFixed(2)} km`
  }
  if (row.distanceM !== null && row.distanceM !== undefined) {
    return `${(Number(row.distanceM) / 1000).toFixed(2)} km`
  }
  return '—'
}

function durationText(row) {
  if (row.durationSeconds !== null && row.durationSeconds !== undefined) {
    return formatDuration(row.durationSeconds)
  }
  if (row.startTime && row.endTime) {
    const ms = new Date(row.endTime).getTime() - new Date(row.startTime).getTime()
    if (Number.isFinite(ms) && ms >= 0) {
      return formatDuration(ms / 1000)
    }
  }
  return '—'
}

function paceText(row) {
  return formatPace(row.avgPaceS ?? row.paceSeconds)
}

function openDetail(row) {
  detailRow.value = row
  detailVisible.value = true
}

async function handleApprove(row) {
  await reviewRunRecord(row.id, { pass: true })
  ElMessage.success('记录已通过，计入完成进度')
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
    await reviewRunRecord(rejectForm.id, { pass: false, remark: rejectForm.remark.trim() })
    ElMessage.success('记录已驳回')
    rejectVisible.value = false
    await load()
  } finally {
    rejecting.value = false
  }
}
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">跑步记录审核</h2>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-select v-model="query.status" placeholder="审核状态" clearable>
          <el-option
            v-for="item in statusOptionsList"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="姓名 / 学号"
          clearable
          @keyup.enter="search"
        />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无跑步记录">
        <el-table-column prop="realName" label="姓名" width="100" />
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="routeName" label="路线 / 任务" min-width="140" />
        <el-table-column label="里程" width="100" align="right">
          <template #default="{ row }">{{ distanceText(row) }}</template>
        </el-table-column>
        <el-table-column label="时长" width="110" align="right">
          <template #default="{ row }">{{ durationText(row) }}</template>
        </el-table-column>
        <el-table-column label="配速" width="100" align="right">
          <template #default="{ row }">{{ paceText(row) }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.startTime || row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <StatusTag type="runRecordStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button size="small" plain @click="openDetail(row)">明细</el-button>
            <template v-if="Number(row.status) === RUN_RECORD_STATUS.PENDING">
              <ConfirmButton
                type="success"
                size="small"
                plain
                button-text="通过"
                confirm-text="确定通过该跑步记录吗？"
                :action="() => handleApprove(row)"
              />
              <el-button size="small" type="danger" plain @click="openReject(row)">驳回</el-button>
            </template>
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

    <el-drawer v-model="detailVisible" title="跑步记录明细" size="420px">
      <el-descriptions v-if="detailRow" :column="1" border>
        <el-descriptions-item label="学生">
          {{ detailRow.realName || '—' }}（{{ detailRow.studentNo || '—' }}）
        </el-descriptions-item>
        <el-descriptions-item label="里程">{{ distanceText(detailRow) }}</el-descriptions-item>
        <el-descriptions-item label="时长">{{ durationText(detailRow) }}</el-descriptions-item>
        <el-descriptions-item label="配速">{{ paceText(detailRow) }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">
          {{ formatDateTime(detailRow.startTime, true) }}
        </el-descriptions-item>
        <el-descriptions-item label="结束时间">
          {{ formatDateTime(detailRow.endTime, true) }}
        </el-descriptions-item>
        <el-descriptions-item label="打卡序列">
          {{ detailRow.checkpointSeq || detailRow.checkpointIds || '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="状态">
          <StatusTag type="runRecordStatus" :value="detailRow.status" />
        </el-descriptions-item>
        <el-descriptions-item label="驳回/异常说明">
          {{ detailRow.rejectReason || detailRow.remark || '—' }}
        </el-descriptions-item>
      </el-descriptions>
    </el-drawer>

    <el-dialog v-model="rejectVisible" title="驳回跑步记录" width="440px">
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
  </section>
</template>
