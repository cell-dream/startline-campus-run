<script setup>
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchAnomalies, handleAnomaly } from '@/api/run'
import { useTable } from '@/composables/useTable'
import { statusOptions } from '@/constants/statusMeta'
import { compactParams } from '@/utils/data'
import { formatDateTime, formatPace } from '@/utils/format'

defineOptions({ name: 'AnomalyListView' })

const typeOptions = statusOptions('anomalyType')
const handleStatusOptions = statusOptions('anomalyHandleStatus')

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable((params) => fetchAnomalies(compactParams(params)), {
    initialQuery: { type: '', status: '' }
  })

function anomalyId(row) {
  return row.anomalyId ?? row.id
}

function anomalyTypeOf(row) {
  return row.anomalyType ?? row.type
}

function handleStatusOf(row) {
  return row.handleStatus ?? row.status
}

function distanceText(row) {
  if (row.distanceKm !== null && row.distanceKm !== undefined) {
    return `${Number(row.distanceKm).toFixed(2)} km`
  }
  if (row.distanceM !== null && row.distanceM !== undefined) {
    return `${(Number(row.distanceM) / 1000).toFixed(2)} km`
  }
  return '—'
}

async function handleRow(row, status) {
  await handleAnomaly(anomalyId(row), { status })
  ElMessage.success(status === 1 ? '已判定无效' : '已恢复待审核')
  await load()
}
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">异常记录检测</h2>
      <span class="page-sub">异常由后端按配速 / 打卡顺序 / 里程 / 时间窗四类规则自动检测</span>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-select v-model="query.type" placeholder="异常类型" clearable>
          <el-option
            v-for="item in typeOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="query.status" placeholder="处理状态" clearable>
          <el-option
            v-for="item in handleStatusOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无异常记录">
        <el-table-column prop="realName" label="学生" width="100" />
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column label="记录日期" width="120">
          <template #default="{ row }">{{ row.runDate || formatDateTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="里程" width="100" align="right">
          <template #default="{ row }">{{ distanceText(row) }}</template>
        </el-table-column>
        <el-table-column label="配速" width="100" align="right">
          <template #default="{ row }">
            {{ formatPace(row.avgPaceS ?? row.paceSeconds) }}
          </template>
        </el-table-column>
        <el-table-column label="异常类型" width="120">
          <template #default="{ row }">
            <StatusTag type="anomalyType" :value="anomalyTypeOf(row)" />
          </template>
        </el-table-column>
        <el-table-column label="处理状态" width="130">
          <template #default="{ row }">
            <StatusTag type="anomalyHandleStatus" :value="handleStatusOf(row)" />
          </template>
        </el-table-column>
        <el-table-column label="异常说明" min-width="180">
          <template #default="{ row }">{{ row.detail || row.remark || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" align="center" fixed="right">
          <template #default="{ row }">
            <ConfirmButton
              v-if="Number(handleStatusOf(row)) === 0"
              type="danger"
              size="small"
              plain
              button-text="判定无效"
              confirm-text="确定判定该记录无效吗？判定后不计入完成进度。"
              :action="() => handleRow(row, 1)"
            />
            <el-button
              v-else-if="Number(handleStatusOf(row)) === 1"
              size="small"
              type="success"
              plain
              @click="handleRow(row, 2)"
            >
              恢复待审核
            </el-button>
            <span v-else class="muted">已恢复</span>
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
  </section>
</template>
