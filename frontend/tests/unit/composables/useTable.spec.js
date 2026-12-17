import { describe, expect, it, vi } from 'vitest'
import { useTable } from '@/composables/useTable'

describe('useTable', () => {
  it('加载列表并同步 loading、list 与 total', async () => {
    const fetcher = vi.fn().mockResolvedValue({ list: [{ id: 1 }], total: 1 })
    const table = useTable(fetcher, { immediate: false, initialQuery: { keyword: '跑' } })

    const pending = table.load()
    expect(table.loading.value).toBe(true)
    await pending

    expect(fetcher).toHaveBeenCalledWith({ keyword: '跑', page: 1, size: 10 })
    expect(table.loading.value).toBe(false)
    expect(table.list.value).toEqual([{ id: 1 }])
    expect(table.total.value).toBe(1)
  })

  it('翻页、切换每页条数与重新查询时同步分页参数', async () => {
    const fetcher = vi.fn().mockResolvedValue({ list: [], total: 0 })
    const table = useTable(fetcher, { immediate: false })

    await table.handlePageChange(3)
    expect(fetcher).toHaveBeenLastCalledWith({ page: 3, size: 10 })

    await table.handleSizeChange(20)
    expect(fetcher).toHaveBeenLastCalledWith({ page: 1, size: 20 })

    table.pagination.page = 2
    table.query.keyword = '长跑'
    await table.search()
    expect(fetcher).toHaveBeenLastCalledWith({ keyword: '长跑', page: 1, size: 20 })
  })

  it('重置查询条件并回到第一页', async () => {
    const fetcher = vi.fn().mockResolvedValue({ list: [], total: 0 })
    const table = useTable(fetcher, { immediate: false, initialQuery: { keyword: '' } })

    table.query.keyword = '体测'
    table.pagination.page = 4
    await table.reset()

    expect(table.query.keyword).toBe('')
    expect(table.pagination.page).toBe(1)
    expect(fetcher).toHaveBeenLastCalledWith({ keyword: '', page: 1, size: 10 })
  })

  it('请求失败时结束加载态并返回 null', async () => {
    const fetcher = vi.fn().mockRejectedValue(new Error('网络异常'))
    const table = useTable(fetcher, { immediate: false })

    await expect(table.load()).resolves.toBeNull()
    expect(table.loading.value).toBe(false)
  })
})
