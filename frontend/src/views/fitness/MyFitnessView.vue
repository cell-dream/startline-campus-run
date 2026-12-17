<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import StatusTag from '@/components/base/StatusTag.vue'
import QrCodeDialog from '@/components/business/QrCodeDialog.vue'
import { fetchFitnessQr, fetchMyFitness } from '@/api/fitness'
import { statusLabel } from '@/constants/statusMeta'
import { compactParams, pickValue } from '@/utils/data'
import { formatTerm } from '@/utils/format'

defineOptions({ name: 'MyFitnessView' })

const term = ref('2026-2027-1')
const loading = ref(false)
const detail = ref({})

const qrVisible = ref(false)
const qrLoading = ref(false)
const qrUrl = ref('')

const items = computed(() => {
  const source = detail.value || {}
  if (Array.isArray(source.items)) {
    return source.items
  }
  if (Array.isArray(source.records)) {
    return source.records
  }
  if (Array.isArray(source.list)) {
    return source.list
  }
  return []
})

const totalScore = computed(() => pickValue(detail.value, ['totalScore', 'score', 'total']))

const eligibilityStatus = computed(() => {
  const eligibility = detail.value?.eligibility
  if (eligibility === null || eligibility === undefined) {
    return pickValue(detail.value, ['eligibilityStatus'])
  }
  if (typeof eligibility === 'object') {
    return eligibility.status
  }
  return eligibility
})

const hasEligibility = computed(
  () => eligibilityStatus.value !== null && eligibilityStatus.value !== undefined
)

async function load() {
  loading.value = true
  try {
    const data = await fetchMyFitness(compactParams({ term: term.value.trim() }))
    detail.value = data || {}
  } catch {
    detail.value = {}
  } finally {
    loading.value = false
  }
}

async function openQr() {
  qrVisible.value = true
  qrLoading.value = true
  try {
    const response = await fetchFitnessQr(compactParams({ term: term.value.trim() }))
    if (qrUrl.value) {
      URL.revokeObjectURL(qrUrl.value)
    }
    qrUrl.value = URL.createObjectURL(response.data)
  } catch {
    qrUrl.value = ''
  } finally {
    qrLoading.value = false
  }
}

onBeforeUnmount(() => {
  if (qrUrl.value) {
    URL.revokeObjectURL(qrUrl.value)
  }
})

onMounted(load)
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">我的体测成绩</h2>
      <div class="page-toolbar">
        <el-input
          v-model="term"
          placeholder="学期，如 2026-2027-1"
          style="width: 180px"
          clearable
        />
        <el-button type="primary" :loading="loading" @click="load">查询</el-button>
        <el-button type="success" plain :loading="qrLoading" @click="openQr">
          出示体测二维码
        </el-button>
      </div>
    </div>

    <el-card v-loading="loading" shadow="never">
      <div class="page-header" style="margin-bottom: 10px">
        <span class="page-sub">{{ formatTerm(term) }}</span>
        <span class="page-sub">
          总分：<strong style="font-size: 20px; color: var(--sl-color-primary)">{{ totalScore ?? '—' }}</strong>
        </span>
      </div>
      <el-alert
        v-if="hasEligibility"
        type="warning"
        :closable="false"
        show-icon
        :title="`补测资格：${statusLabel('eligibilityStatus', eligibilityStatus)}`"
        style="margin-bottom: 12px"
      />
      <div v-if="items.length > 0" class="fitness-grid">
        <div v-for="(item, index) in items" :key="item.id ?? index" class="fitness-card">
          <div class="fitness-card__name">
            {{ item.projectName || item.itemName || item.name || '体测项目' }}
          </div>
          <div class="fitness-card__value">
            {{ item.rawValue ?? item.value ?? '—' }}
            <span class="muted">{{ item.unit || '' }}</span>
          </div>
          <div class="fitness-card__row">
            <span>得分</span>
            <span>{{ item.score ?? '—' }}</span>
          </div>
          <div class="fitness-card__row">
            <span>等级</span>
            <span>{{ item.grade || '—' }}</span>
          </div>
          <div class="fitness-card__row">
            <span>状态</span>
            <StatusTag type="fitnessRecordStatus" :value="item.status" />
          </div>
        </div>
      </div>
      <el-empty v-else-if="!loading" description="暂无体测成绩" />
      <p class="muted" style="margin-top: 12px">
        成绩由后端按评分标准计算并聚合缓存；如标准调整，成绩会随重算更新。
      </p>
    </el-card>

    <QrCodeDialog v-model="qrVisible" :src="qrUrl" />
  </section>
</template>
