import { afterEach } from 'vitest'

class MemoryStorage {
  #items = new Map()

  get length() {
    return this.#items.size
  }

  clear() {
    this.#items.clear()
  }

  getItem(key) {
    const normalizedKey = String(key)
    return this.#items.has(normalizedKey) ? this.#items.get(normalizedKey) : null
  }

  setItem(key, value) {
    this.#items.set(String(key), String(value))
  }

  removeItem(key) {
    this.#items.delete(String(key))
  }

  key(index) {
    return [...this.#items.keys()][index] ?? null
  }
}

const storage = new MemoryStorage()

Object.defineProperty(window, 'localStorage', {
  value: storage,
  configurable: true
})

if (globalThis !== window) {
  Object.defineProperty(globalThis, 'localStorage', {
    value: storage,
    configurable: true
  })
}

window.scrollTo = () => {}

afterEach(() => {
  storage.clear()
  document.body.innerHTML = ''
})
