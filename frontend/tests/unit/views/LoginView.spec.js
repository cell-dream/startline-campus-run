import { createApp, nextTick } from 'vue'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const { fetchCaptcha, login } = vi.hoisted(() => ({
  fetchCaptcha: vi.fn(),
  login: vi.fn()
}))

vi.mock('@/api/auth', () => ({
  fetchCaptcha,
  login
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
    login.mockReset()
    fetchCaptcha.mockResolvedValue(CAPTCHA)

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
    HTMLElement.prototype.getBoundingClientRect = originalRect
    globalThis.ResizeObserver = originalResizeObserver
  })

  it('页面打开即加载滑块验证码且未拖动时不会调用登录接口', async () => {
    expect(fetchCaptcha).toHaveBeenCalledTimes(1)
    const bg = container.querySelector('.slider-captcha__bg')
    const piece = container.querySelector('.slider-captcha__piece')
    expect(bg.getAttribute('src')).toBe(CAPTCHA.bgImage)
    expect(piece.getAttribute('src')).toBe(CAPTCHA.pieceImage)

    setInput(container.querySelectorAll('input')[0], 'admin')
    setInput(container.querySelectorAll('input')[1], '123456')
    await nextTick()
    container.querySelector('.auth-form__submit').click()
    await flush()

    expect(login).not.toHaveBeenCalled()
  })

  it('拖动滑块松手后提交 captchaX 并在登录失败后重置并刷新验证码', async () => {
    login.mockRejectedValueOnce(new Error('登录失败'))
    setInput(container.querySelectorAll('input')[0], 'admin')
    setInput(container.querySelectorAll('input')[1], '123456')
    await nextTick()

    const knob = container.querySelector('.slider-captcha__knob')
    knob.dispatchEvent(pointerEvent('pointerdown', { clientX: 10 }))
    knob.dispatchEvent(pointerEvent('pointermove', { clientX: 266 }))
    await nextTick()
    knob.dispatchEvent(pointerEvent('pointerup', { clientX: 266 }))
    await flush()
    await flush()

    expect(login).toHaveBeenCalledTimes(1)
    expect(login).toHaveBeenCalledWith({
      username: 'admin',
      password: '123456',
      captchaKey: CAPTCHA.captchaKey,
      captchaX: 254
    })
    expect(login.mock.calls[0][0]).not.toHaveProperty('captchaCode')
    expect(fetchCaptcha).toHaveBeenCalledTimes(2)
    expect(container.querySelector('.slider-captcha__knob').style.left).toBe('4px')
  })
})
