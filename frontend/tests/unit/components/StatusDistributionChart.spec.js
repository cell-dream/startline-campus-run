import { createApp, nextTick } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => {
  const handlers = {}
  const instance = {
    setOption: vi.fn(),
    resize: vi.fn(),
    dispose: vi.fn(),
    on: vi.fn((event, handler) => {
      handlers[event] = handler
    })
  }
  return { handlers, instance, init: vi.fn(() => instance), saveTextFile: vi.fn() }
})

vi.mock('echarts', () => ({ init: mocks.init }))
vi.mock('@/utils/download', () => ({
  saveTextFile: mocks.saveTextFile,
  saveBlobResponse: vi.fn()
}))

const { default: ElementPlus } = await import('element-plus')
const { default: StatusDistributionChart } = await import(
  '@/components/business/StatusDistributionChart.vue'
)

const DATA = {
  type: 'registrationStatus',
  categories: ['待审核', '已通过', '已驳回'],
  values: [1, 7, 1]
}

function flush() {
  return new Promise((resolve) => setTimeout(resolve, 0))
}

describe('StatusDistributionChart', () => {
  let app
  let container

  beforeEach(async () => {
    mocks.init.mockClear()
    mocks.instance.setOption.mockClear()
    mocks.instance.resize.mockClear()
    mocks.instance.dispose.mockClear()
    mocks.saveTextFile.mockClear()
    Object.keys(mocks.handlers).forEach((key) => delete mocks.handlers[key])

    globalThis.ResizeObserver = class {
      observe() {}
      unobserve() {}
      disconnect() {}
    }
    container = document.createElement('div')
    document.body.appendChild(container)
  })

  afterEach(() => {
    app?.unmount()
    app = null
    container?.remove()
  })

  async function mount(props = {}) {
    app = createApp(StatusDistributionChart, { data: DATA, ...props })
    app.use(ElementPlus)
    app.mount(container)
    await flush()
    await nextTick()
  }

  it('展示汇总指标与四类状态明细，并初始化环形图', async () => {
    await mount()

    const summary = container.querySelectorAll('.status-summary-card__value')
    expect(Array.from(summary).map((el) => el.textContent.trim())).toEqual([
      '9',
      '77.8%',
      '1',
      '1'
    ])

    const rows = container.querySelectorAll('.status-breakdown__row')
    expect(rows).toHaveLength(4)
    expect(rows[3].textContent).toContain('已退赛')
    expect(rows[3].textContent).toContain('0 条')
    expect(rows[3].textContent).toContain('0.0%')

    expect(mocks.init).toHaveBeenCalledTimes(1)
    const option = mocks.instance.setOption.mock.calls[0][0]
    expect(option.series[0].type).toBe('pie')
    expect(option.series[0].data.map((item) => item.value)).toEqual([1, 7, 1, 0])
  })

  it('切换条形图模式时更新 ECharts 配置并隐藏中心统计', async () => {
    await mount()
    const barButton = Array.from(container.querySelectorAll('.el-radio-button')).find((el) =>
      el.textContent.includes('条形图')
    )
    barButton.click()
    await flush()
    await nextTick()

    const lastOption = mocks.instance.setOption.mock.calls.at(-1)[0]
    expect(lastOption.series[0].type).toBe('bar')
    expect(container.querySelector('.status-distribution__center')).toBeNull()
  })

  it('点击状态明细时携带赛事维度抛出 select 事件', async () => {
    const onSelect = vi.fn()
    await mount({ clickable: true, eventId: 12, onSelect })

    container.querySelectorAll('.status-breakdown__row')[1].click()
    await nextTick()

    expect(onSelect).toHaveBeenCalledTimes(1)
    expect(onSelect.mock.calls[0][0]).toMatchObject({
      code: 1,
      name: '已通过',
      value: 7,
      percent: 77.8,
      eventId: 12
    })
  })

  it('切换赛事维度时抛出 update:eventId 并重新渲染', async () => {
    const onUpdateEventId = vi.fn()
    await mount({
      showEventFilter: true,
      events: [
        { id: 12, name: '春季路跑' },
        { id: 13, name: '秋季路跑' }
      ],
      'onUpdate:eventId': onUpdateEventId
    })

    container.querySelector('.el-select').click()
    await flush()
    await nextTick()
    const option = Array.from(document.querySelectorAll('.el-select-dropdown__item')).find((el) =>
      el.textContent.includes('秋季路跑')
    )
    option.click()
    await flush()
    await nextTick()

    expect(onUpdateEventId).toHaveBeenCalledWith(13)
    document.querySelectorAll('.el-overlay').forEach((el) => el.remove())
  })

  it('导出 CSV 时生成含全部状态的文本', async () => {
    await mount({ showExport: true, events: [{ id: 12, name: '春季路跑' }], eventId: 12 })
    const exportButton = Array.from(container.querySelectorAll('button')).find((el) =>
      el.textContent.includes('导出 CSV')
    )
    exportButton.click()
    await nextTick()

    expect(mocks.saveTextFile).toHaveBeenCalledTimes(1)
    const [csv, filename] = mocks.saveTextFile.mock.calls[0]
    expect(csv).toContain('春季路跑,已退赛,0,0.0%')
    expect(filename).toContain('报名状态分布_春季路跑_')
  })

  it('总数与概览不一致时给出校验提示', async () => {
    await mount({ expectedTotal: 10 })
    expect(container.querySelector('.status-distribution__warning').textContent).toContain('不一致')
  })

  it('无数据时展示空态且不创建图表实例', async () => {
    await mount({ data: null })
    expect(container.querySelector('.el-empty')).not.toBeNull()
    expect(mocks.init).not.toHaveBeenCalled()
  })
})
