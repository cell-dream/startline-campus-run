import { defineStore } from 'pinia'
import { ROLE } from '@/constants/dictionary'

export const AUTH_STORAGE_KEY = 'startline.auth'

let storageSyncBound = false

function emptySession() {
  return {
    id: null,
    username: '',
    realName: '',
    role: null,
    avatar: '',
    accessToken: '',
    refreshToken: '',
    expireAt: 0
  }
}

function normalizeSession(input) {
  const session = { ...emptySession(), ...(input || {}) }
  if (session.role === null || session.role === undefined || session.role === '') {
    session.role = null
  } else {
    session.role = Number(session.role)
    if (Number.isNaN(session.role)) {
      session.role = null
    }
  }
  if (session.id !== null && session.id !== undefined && session.id !== '') {
    const id = Number(session.id)
    session.id = Number.isNaN(id) ? session.id : id
  }
  return session
}

function getStorage() {
  if (typeof window === 'undefined') {
    return null
  }

  try {
    return window.localStorage
  } catch {
    return null
  }
}

function readStoredSession() {
  const storage = getStorage()
  if (!storage) {
    return emptySession()
  }

  try {
    const raw = storage.getItem(AUTH_STORAGE_KEY)
    if (!raw) {
      return emptySession()
    }

    const parsed = JSON.parse(raw)
    if (!parsed || typeof parsed !== 'object') {
      return emptySession()
    }

    return normalizeSession(parsed)
  } catch {
    return emptySession()
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({ ...emptySession(), ...readStoredSession() }),
  getters: {
    isLogin: (state) => Boolean(state.accessToken),
    isAdmin: (state) => state.role === ROLE.ADMIN,
    isReferee: (state) => state.role === ROLE.REFEREE
  },
  actions: {
    persist() {
      const storage = getStorage()
      if (!storage) {
        return
      }

      const session = {
        id: this.id,
        username: this.username,
        realName: this.realName,
        role: this.role,
        avatar: this.avatar,
        accessToken: this.accessToken,
        refreshToken: this.refreshToken,
        expireAt: this.expireAt
      }
      storage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session))
    },
    setSession(session) {
      this.$patch(normalizeSession(session))
      this.persist()
    },
    patchProfile(fields) {
      this.$patch(fields || {})
      this.persist()
    },
    clearSession() {
      getStorage()?.removeItem(AUTH_STORAGE_KEY)
      this.$patch(emptySession())
    },
    syncFromStorage() {
      this.$patch(readStoredSession())
    },
    bindStorageSync() {
      if (storageSyncBound || typeof window === 'undefined') {
        return
      }

      storageSyncBound = true
      window.addEventListener('storage', (event) => {
        if (event.key === AUTH_STORAGE_KEY || event.key === null) {
          this.syncFromStorage()
        }
      })
    }
  }
})
