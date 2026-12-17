<script setup>
import { useRouter } from 'vue-router'
import EventCard from '@/components/business/EventCard.vue'
import BasePagination from '@/components/base/BasePagination.vue'
import { fetchEvents } from '@/api/event'
import { useTable } from '@/composables/useTable'
import { statusOptions } from '@/constants/statusMeta'
import { compactParams } from '@/utils/data'

defineOptions({ name: 'EventListView' })

const router = useRouter()
const typeOptions = statusOptions('eventType')
const statusOptionsList = statusOptions('eventStatus')

const { loading, list, total, pagination, query, search, reset, handlePageChange, handleSizeChange } =
  useTable((params) => fetchEvents(compactParams(params)), {
    initialQuery: { keyword: '', type: '', status: '' }
  })

function goDetail(event) {
  router.push(`/events/${event.id}`)
}
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">赛事中心</h2>
      <span class="page-sub">共 {{ total }} 场赛事</span>
    </div>
    <el-card shadow="never">
      <div class="filter-bar">
        <el-input
          v-model="query.keyword"
          placeholder="搜索赛事名称"
          clearable
          @keyup.enter="search"
        />
        <el-select v-model="query.type" placeholder="赛事类型" clearable>
          <el-option
            v-for="item in typeOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="query.status" placeholder="赛事状态" clearable>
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
      <div v-loading="loading" class="event-grid">
        <EventCard v-for="event in list" :key="event.id" :event="event" @view="goDetail" />
      </div>
      <el-empty v-if="!loading && list.length === 0" description="暂无赛事" />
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
