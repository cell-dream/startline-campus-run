<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import StatusTimeline from '@/components/business/StatusTimeline.vue'
import { cancelRegistration, fetchMyRegistrations, fetchRegistrationDetail } from '@/api/registration'
import { useStatusChain } from '@/composables/useStatusChain'
import { useTable } from '@/composables/useTable'
import { REGISTRATION_STATUS } from '@/constants/dictionary'
import { statusOptions } from '@/constants/statusMeta'
import { compactParams } from '@/utils/data'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'MyRegistrationView' })

const statusOptionsList = statusOptions('registrationStatus')
const detailVisible = ref(false)
const detail = ref(null)
const { logs, loading: chainLoading, loadChain } = useStatusChain()

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable((params) => fetchMyRegistrations(compactParams(params)), {
    initialQuery: { keyword: '', status: '' }
  })

function canCancel(row) {
  return row.status === REGISTRATION_STATUS.PENDING || row.status === REGISTRATION_STATUS.APPROVED
}

async function handleCancel(row) {
  await cancelRegistration(row.id)
  ElMessage.success('报名已取消')
  await load()
}

async function openDetail(row) {
  detail.value = null
  detailVisible.value = true
  const [data] = await Promise.all([fetchRegistrationDetail(row.id), loadChain(row.id)])
  detail.value = data?.registration || null
}
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">我的报名</h2>
      <span class="page-sub">共 {{ total }} 条报名记录</span>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-input
          v-model="query.keyword"
          placeholder="搜索赛事名称 / 参赛号"
          clearable
          @keyup.enter="search"
        />
        <el-select v-model="query.status" placeholder="报名状态" clearable>
          <el-option
            v-for="item in statusOptionsList"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无报名记录">
        <el-table-column prop="eventName" label="赛事" min-width="160" />
        <el-table-column prop="groupName" label="组别" min-width="120" />
        <el-table-column prop="bibNo" label="参赛号" width="100" />
        <el-table-column label="报名状态" width="110">
          <template #default="{ row }">
            <StatusTag type="registrationStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="复核结果" width="110">
          <template #default="{ row }">
            <StatusTag type="recheckStatus" :value="row.recheckStatus" />
          </template>
        </el-table-column>
        <el-table-column label="报名时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column prop="rejectReason" label="驳回原因" min-width="140" />
        <el-table-column label="操作" width="190" align="center">
          <template #default="{ row }">
            <el-button size="small" @click="openDetail(row)">详情</el-button>
            <ConfirmButton
              v-if="canCancel(row)"
              type="danger"
              size="small"
              plain
              button-text="取消报名"
              confirm-text="确定取消该报名吗？取消后名额将被释放。"
              :action="() => handleCancel(row)"
            />
            <span v-else-if="!canCancel(row)" class="muted">—</span>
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

    <el-dialog v-model="detailVisible" title="报名详情与状态变更记录" width="680px">
      <el-descriptions v-if="detail" :column="2" border size="small">
        <el-descriptions-item label="赛事">{{ detail.eventName }}</el-descriptions-item>
        <el-descriptions-item label="组别">{{ detail.groupName }}</el-descriptions-item>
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
