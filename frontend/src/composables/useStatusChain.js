import { ref } from 'vue'
import { fetchStatusLogs } from '@/api/statusLog'

const CHAIN_TYPES = ['REGISTRATION', 'CHECKIN', 'RESULT']

export function useStatusChain() {
  const logs = ref([])
  const loading = ref(false)

  async function loadChain(bizId) {
    loading.value = true
    try {
      const results = await Promise.all(
        CHAIN_TYPES.map((type) => fetchStatusLogs(type, bizId).catch(() => ({ list: [] })))
      )
      logs.value = results
        .flatMap((result) => result?.list || [])
        .sort(
          (a, b) =>
            String(b.operateTime || '').localeCompare(String(a.operateTime || '')) ||
            Number(b.id || 0) - Number(a.id || 0)
        )
    } finally {
      loading.value = false
    }
  }

  return { logs, loading, loadChain }
}
