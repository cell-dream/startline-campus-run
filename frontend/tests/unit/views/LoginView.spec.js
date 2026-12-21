import { createApp, nextTick } from 'vue'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const { fetchCaptcha, fetchPublicKey, login } = vi.hoisted(() => ({
  fetchCaptcha: vi.fn(),
  fetchPublicKey: vi.fn(),
  login: vi.fn()
}))

vi.mock('@/api/auth', () => ({
  fetchCaptcha,
  fetchPublicKey,
  login
}))

vi.mock('@/utils/passwordCrypto', () => ({
  encryptPassword: vi.fn(async (plain) => `ENC:${plain}`)
}))

const { default: router } = await import('@/router')
const { default: ElementPlus } = await import('element-plus')
const { default: LoginView } = await import('@/views/auth/LoginView.vue')

const CAPTCHA = {
  captchaKey: 'captcha-key-1',
  bgImage: 'data:image/png;base64,bg',
  pieceImage: 'data:image/png;base64,piece',
  bgWidth: 300,
  bgHeight: 160,
  pieceSize: 46,
  pieceY: 72
}

function flush() {
  return new Promise((resolve) => setTimeout(resolve, 0))
}

function pointerEvent(type, { clientX = 0, pointerId = 1 } = {}) {
  const event = new Event(type, { bubbles: true, cancelable: true })
  Object.defineProperty(event, 'clientX', { value: clientX })
  Object.defineProperty(event, 'pointerId', { value: pointerId })
  Object.defineProperty(event, 'pointerType', { value: 'mouse' })
  Object.defineProperty(event, 'button', { value: 0 })
  return event
}

function setInput(input, value) {
  input.value = value
  input.dispatchEvent(new Event('input', { bubbles: true }))
}

describe('LoginView 滑块验证码', () => {
  let app
  let container
  let originalRect
  let originalResizeObserver

  beforeEach(async () => {
    fetchCaptcha.mockReset()
    fetchPublicKey.mockReset()
    login.mockReset()
    fetchCaptcha.mockResolvedValue(CAPTCHA)
    fetchPublicKey.mockResolvedValue({ publicKey: 'test-public-key', algorithm: 'RSA-OAEP-256' })

    originalResizeObserver = globalThis.ResizeObserver
    globalThis.ResizeObserver = class {
      observe() {}
      unobserve() {}
      disconnect() {}
    }
    originalRect = HTMLElement.prototype.getBoundingClientRect
    HTMLElement.prototype.getBoundingClientRect = function getBoundingClientRect() {
      if (this.classList?.contains('slider-captcha__track')) {
        return { width: 300, height: 44, top: 0, left: 0, right: 300, bottom: 44, x: 0, y: 0, toJSON() {} }
      }
      return { width: 0, height: 0, top: 0, left: 0, right: 0, bottom: 0, x: 0, y: 0, toJSON() {} }
    }

    const pinia = createPinia()
    setActivePinia(pinia)
    window.localStorage.clear()
    await router.replace('/login')
    container = document.createElement('div')
    document.body.appendChild(container)
    app = createApp(LoginView)
    app.use(pinia)
    app.use(router)
    app.use(ElementPlus)
    app.mount(container)
    await flush()
    await nextTick()
  })

  afterEach(() => {
    app?.unmount()
    app = null
    container?.remove()
    document.querySelectorAll('.el-overlay').forEach((el) => el.remove())
    HTMLElement.prototype.getBoundingClientRect = originalRect
    globalThis.ResizeObserver = originalResizeObserver
  })

  async function fillAndOpenDialog() {
    setInput(container.querySelectorAll('input')[0], 'admin')
    setInput(container.querySelectorAll('input')[1], '123456')
    await nextTick()
    container.querySelector('.auth-form__submit').click()
    await flush()
    await flush()
    await nextTick()
  }

  it('页面打开不加载验证码，填写账密点击登录后弹出验证码窗口', async () => {
    expect(fetchCaptcha).not.toHaveBeenCalled()
    expect(document.querySelector('.slider-captcha')).toBeNull()

    await fillAndOpenDialog()

    expect(fetchCaptcha).toHaveBeenCalledTimes(1)
    expect(document.body.textContent).toContain('安全验证')
    const bg = document.querySelector('.slider-captcha__bg')
    const piece = document.querySelector('.slider-captcha__piece')
    expect(bg.getAttribute('src')).toBe(CAPTCHA.bgImage)
    expect(piece.getAttribute('src')).toBe(CAPTCHA.pieceImage)
    expect(login).not.toHaveBeenCalled()
  })

  it('弹窗内拖动滑块松手后提交 captchaX 并在登录失败后重置并刷新验证码', async () => {
    login.mockRejectedValueOnce(new Error('登录失败'))
    await fillAndOpenDialog()

    const knob = document.querySelector('.slider-captcha__knob')
    knob.dispatchEvent(pointerEvent('pointerdown', { clientX: 10 }))
    knob.dispatchEvent(pointerEvent('pointermove', { clientX: 266 }))
    await nextTick()
    knob.dispatchEvent(pointerEvent('pointerup', { clientX: 266 }))
    await flush()
    await flush()
    await nextTick()

    expect(login).toHaveBeenCalledTimes(1)
    expect(login).toHaveBeenCalledWith({
      username: 'admin',
      encryptedPassword: 'ENC:123456',
      captchaKey: CAPTCHA.captchaKey,
      captchaX: 254
    })
    expect(login.mock.calls[0][0]).not.toHaveProperty('captchaCode')
    expect(login.mock.calls[0][0]).not.toHaveProperty('password')
    expect(fetchCaptcha).toHaveBeenCalledTimes(2)
    expect(document.querySelector('.slider-captcha__knob').style.left).toBe('4px')
  })
})
