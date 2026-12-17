<script setup>
defineOptions({ name: 'ScheduleEditor' })

const rows = defineModel({ type: Array, default: () => [] })
</script>

<template>
  <el-table :data="rows" border stripe empty-text="暂无赛程，请先自动编排" style="width: 100%">
    <el-table-column prop="itemName" label="比赛项目" min-width="140" />
    <el-table-column label="轮次" width="90">
      <template #default="{ row }">{{ Number(row.round) === 1 ? '决赛' : '预赛' }}</template>
    </el-table-column>
    <el-table-column label="组次" width="110">
      <template #default="{ row }">
        <el-input-number v-model="row.heat" :min="1" size="small" controls-position="right" />
      </template>
    </el-table-column>
    <el-table-column label="道次" width="110">
      <template #default="{ row }">
        <el-input-number v-model="row.lane" :min="1" size="small" controls-position="right" />
      </template>
    </el-table-column>
    <el-table-column label="场地" width="150">
      <template #default="{ row }">
        <el-input v-model="row.place" size="small" />
      </template>
    </el-table-column>
    <el-table-column label="比赛时间" width="220">
      <template #default="{ row }">
        <el-date-picker
          v-model="row.startTime"
          type="datetime"
          value-format="YYYY-MM-DDTHH:mm:ss"
          size="small"
          style="width: 100%"
        />
      </template>
    </el-table-column>
  </el-table>
</template>
