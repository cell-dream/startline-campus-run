<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchEligibility, reviewEligibility } from '@/api/fitness'
import { useTable } from '@/composables/useTable'
import { FITNESS_ELIGIBILITY_STATUS } from '@/constants/dictionary'
import { statusOptions } from '@/constants/statusMeta'
import { compactParams } from '@/utils/data'
import { formatTerm } from '@/utils/format'

defineOptions({ name: 'EligibilityReviewView' })

const statusOptionsList = statusOptions('eligibilityStatus')

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable((params) => fetchEligibility(compactParams(params)), {
    initialQuery: { term: '', status: '' }
  })

const rejectVisible = ref(false)
const rejecting = ref(false)
const rejectForm = reactive({ id: null, remark: '' })

async function handleApprove(row) {
  await reviewEligibility({ id: row.id, pass: true })
  ElMessage.success('补测资格已通过')
  await load()
}

function openReject(row) {
  rejectForm.id = row.id
  rejectForm.remark = ''
  rejectVisible.value = true
}

async function submitReject() {
  if (!rejectForm.remark.trim()) {
    ElMessage.warning('请填写审核意见')
    return
  }
  rejecting.value = true
  try {
    await reviewEligibility({ id: rejectForm.id, pass: false, remark: rejectForm.remark.trim() })
    ElMessage.success('补测资格已驳回')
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
      <h2 class="page-title">补测资格审核</h2>
      <span class="page-sub">不合格名单由体测评分自动生成，审核后可安排补测</span>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-input v-model="query.term" placeholder="学期，如 2026-2027-1" clearable />
        <el-select v-model="query.status" placeholder="审核状态" clearable>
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
      <BaseTable :data="list" :loading="loading" empty-text="暂无补测资格记录">
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="realName" label="姓名" width="110" />
        <el-table-column label="学期" width="180">
          <template #default="{ row }">{{ formatTerm(row.term) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="180" />
        <el-table-column label="审核状态" width="110">
          <template #default="{ row }">
            <StatusTag type="eligibilityStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" align="center" fixed="right">
          <template #default="{ row }">
            <template v-if="Number(row.status) === FITNESS_ELIGIBILITY_STATUS.PENDING">
              <ConfirmButton
                type="success"
                size="small"
                plain
                button-text="通过"
                confirm-text="确定通过该补测资格申请吗？"
                :action="() => handleApprove(row)"
              />
              <el-button size="small" type="danger" plain @click="openReject(row)">不通过</el-button>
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

    <el-dialog v-model="rejectVisible" title="补测资格不通过" width="440px">
      <el-form label-width="90px">
        <el-form-item label="审核意见" required>
          <el-input
            v-model="rejectForm.remark"
            type="textarea"
            :rows="3"
            placeholder="请填写不通过原因（必填）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="submitReject">确认不通过</el-button>
      </template>
    </el-dialog>
  </section>
</template>
