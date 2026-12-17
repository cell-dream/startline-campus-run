<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import BasePagination from '@/components/base/BasePagination.vue'
import BaseTable from '@/components/base/BaseTable.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchFeedback, replyFeedback } from '@/api/meet'
import { useTable } from '@/composables/useTable'
import { FEEDBACK_STATUS } from '@/constants/dictionary'
import { statusOptions } from '@/constants/statusMeta'
import { compactParams } from '@/utils/data'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'FeedbackListView' })

const statusOptionsList = statusOptions('feedbackStatus')

const { loading, list, total, pagination, query, search, reset, load, handlePageChange, handleSizeChange } =
  useTable((params) => fetchFeedback(compactParams(params)), {
    initialQuery: { status: '', keyword: '' }
  })

const replyVisible = ref(false)
const replying = ref(false)
const replyForm = reactive({ id: null, reply: '' })

function openReply(row) {
  replyForm.id = row.id
  replyForm.reply = row.reply || ''
  replyVisible.value = true
}

async function submitReply() {
  if (!replyForm.reply.trim()) {
    ElMessage.warning('请填写回复内容')
    return
  }
  replying.value = true
  try {
    await replyFeedback(replyForm.id, { reply: replyForm.reply.trim() })
    ElMessage.success('回复已提交')
    replyVisible.value = false
    await load()
  } finally {
    replying.value = false
  }
}
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">反馈信息</h2>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-select v-model="query.status" placeholder="处理状态" clearable>
          <el-option
            v-for="item in statusOptionsList"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="搜索反馈内容"
          clearable
          @keyup.enter="search"
        />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <BaseTable :data="list" :loading="loading" empty-text="暂无反馈信息">
        <el-table-column label="反馈人" width="110">
          <template #default="{ row }">{{ row.realName || row.userName || '—' }}</template>
        </el-table-column>
        <el-table-column prop="content" label="反馈内容" min-width="200" />
        <el-table-column label="联系方式" width="130">
          <template #default="{ row }">{{ row.contact || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <StatusTag type="feedbackStatus" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="回复内容" min-width="200">
          <template #default="{ row }">{{ row.reply || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="Number(row.status) !== FEEDBACK_STATUS.CLOSED"
              size="small"
              type="primary"
              plain
              @click="openReply(row)"
            >
              回复
            </el-button>
            <span v-else class="muted">已关闭</span>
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

    <el-dialog v-model="replyVisible" title="回复反馈" width="480px">
      <el-form label-width="80px">
        <el-form-item label="回复内容" required>
          <el-input
            v-model="replyForm.reply"
            type="textarea"
            :rows="4"
            placeholder="请输入回复内容"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" :loading="replying" @click="submitReply">提交回复</el-button>
      </template>
    </el-dialog>
  </section>
</template>
