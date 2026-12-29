import { describe, expect, it } from 'vitest'
import {
  buildDistributionSummary,
  buildStatusDistribution,
  findStatusItem,
  formatCount,
  toDistributionCsv
} from '@/utils/statusDistribution'

describe('buildStatusDistribution', () => {
  it('兼容后端 { categories, values } 格式并补齐 0 值状态', () => {
    const result = buildStatusDistribution({
      type: 'registrationStatus',
      categories: ['待审核', '已通过', '已驳回'],
      values: [1, 7, 1]
    })

    expect(result.total).toBe(9)
    expect(result.hasData).toBe(true)
    expect(result.items.map((item) => item.name)).toEqual(['待审核', '已通过', '已驳回', '已退赛'])
    expect(result.items.map((item) => item.value)).toEqual([1, 7, 1, 0])
    expect(result.items.map((item) => item.percent)).toEqual([11.1, 77.8, 11.1, 0])
    expect(result.items.reduce((sum, item) => sum + item.percent, 0)).toBeCloseTo(100, 1)
    expect(result.seriesData[1]).toMatchObject({
      name: '已通过',
      value: 7,
      percent: 77.8,
      itemStyle: { color: '#16a34a' }
    })
  })

  it('兼容状态代码、行数组与重复类别，并归拢未知状态', () => {
    const result = buildStatusDistribution([
      { status: 0, count: 2 },
      { name: '待审核', value: 1 },
      { key: '1', total: 3 },
      { label: '其他', value: 1 },
      { name: '', value: 99 }
    ])

    expect(result.total).toBe(7)
    expect(result.items.map((item) => [item.name, item.value])).toEqual([
      ['待审核', 3],
      ['已通过', 3],
      ['已驳回', 0],
      ['已退赛', 0],
      ['其他', 1]
    ])
    expect(result.items[4].code).toBeNull()
    expect(result.items[4].percent).toBe(14.3)
  })

  it('支持 list/items 包裹结构与非法数值', () => {
    const result = buildStatusDistribution({
      list: [
        { name: '已通过', value: '4' },
        { name: '已驳回', value: -3 },
        { name: '已退赛', value: 'abc' }
      ]
    })

    expect(result.total).toBe(4)
    expect(result.items.map((item) => item.value)).toEqual([0, 4, 0, 0])
    expect(findStatusItem(result, '已通过').percent).toBe(100)
    expect(findStatusItem(result, '不存在')).toBeNull()
  })

  it('空数据或总数 0 时返回完整 0 值状态且不进入图表渲染', () => {
    const empty = buildStatusDistribution(null)
    expect(empty.hasData).toBe(false)
    expect(empty.total).toBe(0)
    expect(empty.items).toHaveLength(4)
    expect(empty.items.every((item) => item.percent === 0)).toBe(true)

    const zero = buildStatusDistribution({ categories: ['待审核'], values: [0] })
    expect(zero.hasData).toBe(false)
    expect(zero.items.every((item) => item.percent === 0)).toBe(true)
  })

  it('三等分占比使用最大余数法保证合计 100.0%', () => {
    const result = buildStatusDistribution({
      categories: ['待审核', '已通过', '已驳回'],
      values: [1, 1, 1]
    })

    expect(result.items.slice(0, 3).map((item) => item.percent)).toEqual([33.4, 33.3, 33.3])
    expect(result.items[3].percent).toBe(0)
    expect(result.items.reduce((sum, item) => sum + item.percent, 0)).toBeCloseTo(100, 1)
  })
})

describe('buildDistributionSummary', () => {
  it('按状态代码汇总通过率、待审核与异常数量', () => {
    const distribution = buildStatusDistribution({
      categories: ['待审核', '已通过', '已驳回', '已退赛'],
      values: [1, 7, 1, 1]
    })
    expect(buildDistributionSummary(distribution)).toMatchObject({
      total: 10,
      approvedRate: 70,
      pendingCount: 1,
      pendingPercent: 10,
      approvedCount: 7,
      rejectedCount: 1,
      withdrawnCount: 1,
      abnormalCount: 2
    })
  })

  it('空数据时通过率为 0', () => {
    expect(buildDistributionSummary(buildStatusDistribution(null)).approvedRate).toBe(0)
  })
})

describe('toDistributionCsv', () => {
  it('导出带 BOM 的状态分布并转义含逗号的赛事名', () => {
    const csv = toDistributionCsv(
      buildStatusDistribution({ categories: ['待审核', '已通过'], values: [1, 1] }),
      { scope: '春季,路跑赛' }
    )
    expect(csv.startsWith('\uFEFF')).toBe(true)
    expect(csv).toContain('"春季,路跑赛",待审核,1,50.0%')
    expect(csv).toContain('"春季,路跑赛",已通过,1,50.0%')
    expect(csv).toContain('"春季,路跑赛",已退赛,0,0.0%')
    expect(csv).toContain('"春季,路跑赛",合计,2,100.0%')
  })
})

describe('formatCount', () => {
  it('千分位格式化并兜底非法值', () => {
    expect(formatCount(12345)).toBe('12,345')
    expect(formatCount('7')).toBe('7')
    expect(formatCount('abc')).toBe('0')
  })
})
