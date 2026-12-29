import { statusOptions } from '@/constants/statusMeta'

// 与状态字典 tone 对齐：待审核=橙、已通过=绿、已驳回=红、已退赛=灰
export const STATUS_DISTRIBUTION_COLORS = {
  0: '#e6a23c',
  1: '#16a34a',
  2: '#dc2626',
  3: '#94a3b8'
}

const UNKNOWN_STATUS_COLOR = '#64748b'

export function formatCount(value) {
  const num = Number(value)
  return Number.isFinite(num) ? Math.round(num).toLocaleString('zh-CN') : '0'
}

function toPairs(data) {
  if (!data) {
    return []
  }
  if (Array.isArray(data.categories) && Array.isArray(data.values)) {
    const length = Math.max(data.categories.length, data.values.length)
    return Array.from({ length }, (_, index) => ({
      key: data.categories[index],
      value: data.values[index]
    }))
  }
  const rows = Array.isArray(data)
    ? data
    : [data.list, data.items, data.rows].find((item) => Array.isArray(item)) || []
  return rows.map((row) => ({
    key: row?.name ?? row?.label ?? row?.key ?? row?.status ?? '',
    value: row?.value ?? row?.count ?? row?.total ?? 0
  }))
}

function resolveCode(key, canonical) {
  const raw = String(key ?? '').trim()
  if (!raw) {
    return null
  }
  const matched = canonical.find((option) => String(option.value) === raw || option.label === raw)
  return matched ? matched.value : raw
}

function toCount(value) {
  const num = Number(value)
  return Number.isFinite(num) && num > 0 ? Math.round(num) : 0
}

// 最大余数法：占比保留 1 位小数，且非零项占比之和恰好为 100.0%
function calculatePercents(values) {
  const total = values.reduce((sum, value) => sum + value, 0)
  if (total <= 0) {
    return values.map(() => 0)
  }
  const scaled = values.map((value) => (value / total) * 1000)
  const tenths = scaled.map((value, index) => (values[index] > 0 ? Math.floor(value) : 0))
  let remainder = 1000 - tenths.reduce((sum, value) => sum + value, 0)
  const candidates = scaled
    .map((value, index) => ({
      index,
      fraction: values[index] > 0 ? value - Math.floor(value) : -1
    }))
    .filter((entry) => entry.fraction > 0)
    .sort((a, b) => b.fraction - a.fraction || a.index - b.index)
  for (let i = 0; remainder > 0 && i < candidates.length; i += 1) {
    tenths[candidates[i % candidates.length].index] += 1
    remainder -= 1
  }
  return tenths.map((value) => value / 10)
}

/**
 * 将 /api/admin/stats?type=registrationStatus 等接口数据归一化为完整的分布结构。
 * 兼容 { categories, values }、{ list/items/rows: [{ name/label/key/status, value/count/total }] }
 * 及直接数组；始终按状态字典顺序补齐 0 值状态，避免遗漏占比为 0 的类别。
 */
export function buildStatusDistribution(data, options = {}) {
  const { type = 'registrationStatus' } = options
  const canonical = statusOptions(type)
  const buckets = new Map(canonical.map((option) => [option.value, 0]))
  const extras = new Map()

  for (const pair of toPairs(data)) {
    const code = resolveCode(pair.key, canonical)
    if (code === null) {
      continue
    }
    const value = toCount(pair.value)
    if (buckets.has(code)) {
      buckets.set(code, buckets.get(code) + value)
    } else {
      extras.set(code, (extras.get(code) || 0) + value)
    }
  }

  const rawItems = [
    ...canonical.map((option) => ({
      code: option.value,
      name: option.label,
      value: buckets.get(option.value),
      color: STATUS_DISTRIBUTION_COLORS[option.value] || UNKNOWN_STATUS_COLOR
    })),
    ...Array.from(extras.entries()).map(([name, value]) => ({
      code: null,
      name: String(name),
      value,
      color: UNKNOWN_STATUS_COLOR
    }))
  ]
  const percents = calculatePercents(rawItems.map((item) => item.value))
  const items = rawItems.map((item, index) => ({ ...item, percent: percents[index] }))
  const total = items.reduce((sum, item) => sum + item.value, 0)

  return {
    items,
    total,
    hasData: total > 0,
    seriesData: items.map((item) => ({
      name: item.name,
      value: item.value,
      code: item.code,
      percent: item.percent,
      itemStyle: { color: item.color }
    }))
  }
}

export function findStatusItem(distribution, name) {
  return distribution?.items?.find((item) => item.name === name) || null
}

function itemByCode(distribution, code) {
  return distribution?.items?.find((item) => item.code === code) || null
}

export function buildDistributionSummary(distribution) {
  const total = distribution?.total || 0
  const pending = itemByCode(distribution, 0) || { value: 0, percent: 0 }
  const approved = itemByCode(distribution, 1) || { value: 0, percent: 0 }
  const rejected = itemByCode(distribution, 2) || { value: 0, percent: 0 }
  const withdrawn = itemByCode(distribution, 3) || { value: 0, percent: 0 }
  return {
    total,
    approvedRate: total > 0 ? Number(((approved.value / total) * 100).toFixed(1)) : 0,
    pendingCount: pending.value,
    pendingPercent: pending.percent,
    approvedCount: approved.value,
    rejectedCount: rejected.value,
    withdrawnCount: withdrawn.value,
    abnormalCount: rejected.value + withdrawn.value
  }
}

function escapeCsvCell(value) {
  const text = String(value ?? '')
  return /[",\r\n]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text
}

export function toDistributionCsv(distribution, options = {}) {
  const { scope = '全部赛事' } = options
  const rows = [['统计范围', '报名状态', '数量', '占比']]
  for (const item of distribution?.items || []) {
    rows.push([scope, item.name, item.value, `${item.percent.toFixed(1)}%`])
  }
  rows.push([scope, '合计', distribution?.total || 0, '100.0%'])
  return `\uFEFF${rows.map((row) => row.map(escapeCsvCell).join(',')).join('\r\n')}\r\n`
}
