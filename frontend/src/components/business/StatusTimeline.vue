<script setup>
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'StatusTimeline' })

defineProps({
  logs: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})
</script>

<template>
  <el-timeline v-loading="loading" class="status-timeline">
    <el-timeline-item
      v-for="(log, index) in logs"
      :key="`${log.bizType}-${log.id}`"
      :timestamp="formatDateTime(log.operateTime)"
      placement="top"
      :type="index === 0 ? 'primary' : 'info'"
      :hollow="index !== 0"
    >
      <div class="status-timeline__head">
        <span class="status-timeline__biz">{{ log.bizLabel }}</span>
        <strong>{{ log.fromLabel }} → {{ log.toLabel }}</strong>
        <span class="status-timeline__operator">操作人：{{ log.operatorName || log.operatorUsername || '—' }}</span>
      </div>
      <div v-if="log.reason" class="status-timeline__reason">{{ log.reason }}</div>
    </el-timeline-item>
    <el-empty v-if="!loading && !logs.length" description="暂无状态变更记录" :image-size="60" />
  </el-timeline>
</template>

<style scoped lang="scss">
.status-timeline {
  padding-top: 8px;
}

.status-timeline__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.status-timeline__biz {
  padding: 1px 6px;
  border-radius: 3px;
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
  font-size: 12px;
}

.status-timeline__operator {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.status-timeline__reason {
  margin-top: 4px;
  color: var(--el-text-color-regular);
  font-size: 12px;
}
</style>
