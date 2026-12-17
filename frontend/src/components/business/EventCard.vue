<script setup>
import { computed } from 'vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { statusLabel } from '@/constants/statusMeta'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'EventCard' })

const props = defineProps({
  event: { type: Object, required: true }
})

const emit = defineEmits(['view'])

const typeText = computed(() => statusLabel('eventType', props.event.type))
const signRange = computed(() => {
  const start = formatDateTime(props.event.signStart)
  const end = formatDateTime(props.event.signEnd)
  return `${start} ~ ${end}`
})
</script>

<template>
  <article class="event-card">
    <header class="event-card__head">
      <h3 class="event-card__title">{{ event.name }}</h3>
      <StatusTag type="eventStatus" :value="event.status" />
    </header>
    <p class="event-card__desc">{{ event.description || '暂无赛事说明' }}</p>
    <dl class="event-card__meta">
      <div>
        <dt>类型</dt>
        <dd>{{ typeText }}</dd>
      </div>
      <div>
        <dt>地点</dt>
        <dd>{{ event.location || '—' }}</dd>
      </div>
      <div>
        <dt>比赛日期</dt>
        <dd>{{ event.eventDate || '—' }}</dd>
      </div>
      <div>
        <dt>报名时间</dt>
        <dd>{{ signRange }}</dd>
      </div>
    </dl>
    <footer class="event-card__foot">
      <el-button type="primary" size="small" @click="emit('view', event)">查看详情</el-button>
    </footer>
  </article>
</template>
