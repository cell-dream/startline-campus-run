import { reactive, ref } from 'vue'

function normalizeQuery(query) {
  return { ...query }
}

export function useTable(fetcher, options = {}) {
  const { immediate = true, initialQuery = {}, pageSize = 10 } = options

  const loading = ref(false)
  const list = ref([])
  const total = ref(0)
  const pagination = reactive({ page: 1, size: pageSize })
  const query = reactive(normalizeQuery(initialQuery))

  async function load() {
    loading.value = true
    try {
      const data = await fetcher({ ...query, page: pagination.page, size: pagination.size })
      const rows = Array.isArray(data?.list)
        ? data.list
        : Array.isArray(data?.records)
          ? data.records
          : Array.isArray(data?.rows)
            ? data.rows
            : Array.isArray(data?.items)
              ? data.items
              : []
      list.value = rows
      total.value = Number(data?.total ?? data?.totalCount ?? rows.length) || 0
      return data
    } catch {
      return null
    } finally {
      loading.value = false
    }
  }

  function search() {
    pagination.page = 1
    return load()
  }

  function reset() {
    Object.assign(query, normalizeQuery(initialQuery))
    pagination.page = 1
    return load()
  }

  function handlePageChange(page) {
    pagination.page = page
    return load()
  }

  function handleSizeChange(size) {
    pagination.size = size
    pagination.page = 1
    return load()
  }

  if (immediate) {
    load()
  }

  return {
    loading,
    list,
    total,
    pagination,
    query,
    load,
    search,
    reset,
    handlePageChange,
    handleSizeChange
  }
}
