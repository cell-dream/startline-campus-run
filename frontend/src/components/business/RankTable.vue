<script setup>
import { formatPace, formatRaceTime } from '@/utils/format'

defineOptions({ name: 'RankTable' })

defineProps({
  rows: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  kind: { type: String, default: 'road' }
})
</script>

<template>
  <div class="rank-table">
    <el-table
      v-if="kind === 'road'"
      v-loading="loading"
      :data="rows"
      border
      stripe
      empty-text="暂无成绩数据"
      style="width: 100%"
    >
      <el-table-column label="总排名" width="90" align="center">
        <template #default="{ row, $index }">{{ row.rankOverall ?? $index + 1 }}</template>
      </el-table-column>
      <el-table-column prop="bibNo" label="参赛号" width="100" />
      <el-table-column prop="realName" label="姓名" width="110" />
      <el-table-column prop="groupName" label="组别" min-width="120" />
      <el-table-column label="芯片成绩" width="120" align="right">
        <template #default="{ row }">{{ formatRaceTime(row.chipTime) }}</template>
      </el-table-column>
      <el-table-column label="枪声成绩" width="120" align="right">
        <template #default="{ row }">{{ formatRaceTime(row.gunTime) }}</template>
      </el-table-column>
      <el-table-column label="配速" width="100" align="right">
        <template #default="{ row }">{{ formatPace(row.paceSeconds) }}</template>
      </el-table-column>
      <el-table-column label="组别排名" width="100" align="center">
        <template #default="{ row }">{{ row.rankGroup ?? '—' }}</template>
      </el-table-column>
    </el-table>
    <el-table
      v-else
      v-loading="loading"
      :data="rows"
      border
      stripe
      empty-text="暂无公示数据"
      style="width: 100%"
    >
      <el-table-column label="名次" width="80" align="center">
        <template #default="{ row, $index }">{{ row.rank ?? $index + 1 }}</template>
      </el-table-column>
      <el-table-column prop="realName" label="姓名" width="110" />
      <el-table-column prop="studentNo" label="学号" width="120" />
      <el-table-column prop="itemName" label="项目" min-width="130" />
      <el-table-column label="成绩" width="140" align="right">
        <template #default="{ row }">{{ row.scoreText ?? row.score ?? '—' }}</template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="120" />
    </el-table>
  </div>
</template>
