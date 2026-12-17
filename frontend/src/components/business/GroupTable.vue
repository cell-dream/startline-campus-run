<script setup>
import { computed } from 'vue'
import { statusLabel } from '@/constants/statusMeta'

defineOptions({ name: 'GroupTable' })

const props = defineProps({
  groups: { type: Array, default: () => [] },
  selectedId: { type: [Number, String], default: null },
  selectable: { type: Boolean, default: true }
})

const emit = defineEmits(['select'])

const rows = computed(() =>
  props.groups.map((group) => {
    const quota = Number(group.quota || 0)
    const signedCount = Number(group.signedCount || 0)
    const remaining = Math.max(0, quota - signedCount)
    const stopped = Number(group.status) === 0
    const full = remaining <= 0
    const selected = Number(props.selectedId) === Number(group.id)
    let actionText = '选择'
    if (stopped) {
      actionText = '已停用'
    } else if (full) {
      actionText = '名额已满'
    } else if (selected) {
      actionText = '已选择'
    }
    return {
      ...group,
      remaining,
      disabled: !props.selectable || stopped || full,
      selected,
      actionText
    }
  })
)

function handleSelect(row) {
  if (row.disabled) {
    return
  }
  emit('select', row)
}
</script>

<template>
  <el-table :data="rows" border stripe empty-text="暂无可报名组别" style="width: 100%">
    <el-table-column prop="name" label="组别" min-width="130" />
    <el-table-column prop="distanceKm" label="距离(km)" width="100" align="right" />
    <el-table-column prop="quota" label="名额" width="80" align="right" />
    <el-table-column prop="signedCount" label="已报" width="80" align="right" />
    <el-table-column prop="remaining" label="剩余" width="80" align="right" />
    <el-table-column label="费用(元)" width="100" align="right">
      <template #default="{ row }">{{ Number(row.fee || 0).toFixed(2) }}</template>
    </el-table-column>
    <el-table-column label="性别限制" width="100">
      <template #default="{ row }">{{ statusLabel('genderLimit', row.genderLimit) }}</template>
    </el-table-column>
    <el-table-column label="操作" width="110" align="center">
      <template #default="{ row }">
        <el-button
          size="small"
          :type="row.selected ? 'primary' : 'default'"
          :disabled="row.disabled"
          @click="handleSelect(row)"
        >
          {{ row.actionText }}
        </el-button>
      </template>
    </el-table-column>
  </el-table>
</template>
