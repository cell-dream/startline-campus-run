import { createApp, h, nextTick, reactive, ref } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import SliderCaptcha from '@/components/business/SliderCaptcha.vue'

const BG = 'data:image/png;base64,bg'
const PIECE = 'data:image/png;base64,piece'

function pointerEvent(type, { clientX = 0, pointerId = 1 } = {}) {
  const event = new Event(type, { bubbles: true, cancelable: true })
  Object.defineProperty(event, 'clientX', { value: clientX })
  Object.defineProperty(event, 'pointerId', { value: pointerId })
  Object.defineProperty(event, 'pointerType', { value: 'mouse' })
  Object.defineProperty(event, 'button', { value: 0 })
  return event
}

function flush() {
  return new Promise((resolve) => setTimeout(resolve, 0))
}

describe('SliderCaptcha', () => {
  let app
  let container
  let originalRect

  beforeEach(() => {
    container = document.createElement('div')
    document.body.appendChild(container)
    originalRect = HTMLElement.prototype.getBoundingClientRect
    HTMLElement.prototype.getBoundingClientRect = function getBoundingClientRect() {
      if (this.classList?.contains('slider-captcha__track')) {
        return { width: 300, height: 44, top: 0, left: 0, right: 300, bottom: 44, x: 0, y: 0, toJSON() {} }
      }
      return { width: 0, height: 0, top: 0, left: 0, right: 0, bottom: 0, x: 0, y: 0, toJSON() {} }
    }
  })

  afterEach(() => {
    app?.unmount()
    app = null
    HTMLElement.prototype.getBoundingClientRect = originalRect
    container?.remove()
  })

  function mountSlider(initial = {}) {
    const state = reactive({
      captchaKey: 'k1',
      bgImage: BG,
      pieceImage: PIECE,
      bgWidth: 300,
      bgHeight: 160,
      pieceSize: 46,
      pieceY: 72,
      loading: false,
      ...initial
    })
    const onConfirm = vi.fn()
    const onRefresh = vi.fn()
    const sliderRef = ref(null)
    app = createApp({
      render: () =>
        h(SliderCaptcha, {
          ref: sliderRef,
          ...state,
          onConfirm,
          onRefresh
        })
    })
    app.mount(container)
    return { state, onConfirm, onRefresh, sliderRef }
  }

  it('拖动滑块按比例移动拼图块并在松手后提交整数逻辑坐标', async () => {
    const { onConfirm, onRefresh } = mountSlider()
    await nextTick()
    const knob = container.querySelector('.slider-captcha__knob')
    const piece = container.querySelector('.slider-captcha__piece')
    expect(piece.style.left).toBe('0%')

    knob.setPointerCapture = vi.fn()
    knob.releasePointerCapture = vi.fn()
    knob.hasPointerCapture = vi.fn(() => true)

    knob.dispatchEvent(pointerEvent('pointerdown', { clientX: 10 }))
    expect(knob.setPointerCapture).toHaveBeenCalledWith(1)
    knob.dispatchEvent(pointerEvent('pointermove', { clientX: 110 }))
    await nextTick()

    expect(knob.style.left).toBe('104px')
    const expectedLeft = `${((100 / 252) * 254 / 300) * 100}%`
    expect(piece.style.left).toBe(expectedLeft)

    knob.dispatchEvent(pointerEvent('pointerup', { clientX: 110 }))
    await nextTick()
    expect(onConfirm).toHaveBeenCalledTimes(1)
    expect(onConfirm).toHaveBeenCalledWith(101)
    expect(knob.releasePointerCapture).toHaveBeenCalledWith(1)
    expect(onRefresh).not.toHaveBeenCalled()
  })

  it('拖动不会越出轨道左右边界', async () => {
    const { onConfirm } = mountSlider()
    await nextTick()
    const knob = container.querySelector('.slider-captcha__knob')

    knob.dispatchEvent(pointerEvent('pointerdown', { clientX: 50 }))
    knob.dispatchEvent(pointerEvent('pointermove', { clientX: -400 }))
    await nextTick()
    expect(knob.style.left).toBe('4px')
    knob.dispatchEvent(pointerEvent('pointermove', { clientX: 900 }))
    await nextTick()
    expect(knob.style.left).toBe('256px')
    knob.dispatchEvent(pointerEvent('pointerup', { clientX: 900 }))
    await nextTick()
    expect(onConfirm).toHaveBeenCalledWith(254)
  })

  it('captchaKey 变化时自动复位滑块与拼图块', async () => {
    const { state, sliderRef } = mountSlider()
    await nextTick()
    const knob = container.querySelector('.slider-captcha__knob')
    const piece = container.querySelector('.slider-captcha__piece')

    knob.dispatchEvent(pointerEvent('pointerdown', { clientX: 10 }))
    knob.dispatchEvent(pointerEvent('pointermove', { clientX: 150 }))
    await nextTick()
    expect(knob.style.left).not.toBe('4px')
    expect(piece.style.left).not.toBe('0%')

    state.captchaKey = 'k2'
    await nextTick()
    await flush()
    expect(knob.style.left).toBe('4px')
    expect(piece.style.left).toBe('0%')

    knob.dispatchEvent(pointerEvent('pointerdown', { clientX: 10 }))
    knob.dispatchEvent(pointerEvent('pointermove', { clientX: 60 }))
    await nextTick()
    expect(knob.style.left).not.toBe('4px')
    sliderRef.value.reset()
    await nextTick()
    expect(knob.style.left).toBe('4px')
    expect(piece.style.left).toBe('0%')
  })

  it('加载中禁用滑块，加载失败显示重试并触发 refresh', async () => {
    const { state, onRefresh } = mountSlider({ loading: true })
    await nextTick()
    let knob = container.querySelector('.slider-captcha__knob')
    expect(knob.disabled).toBe(true)
    expect(container.textContent).toContain('验证码加载中')

    state.loading = false
    state.bgImage = ''
    state.pieceImage = ''
    await nextTick()
    knob = container.querySelector('.slider-captcha__knob')
    expect(knob.disabled).toBe(true)
    const retry = container.querySelector('.slider-captcha__retry')
    expect(retry).toBeTruthy()
    expect(retry.textContent).toContain('验证码加载失败，点击重试')
    retry.click()
    expect(onRefresh).toHaveBeenCalledTimes(1)
  })

  it('未拖动仅点击滑块松手不会触发 confirm', async () => {
    const { onConfirm } = mountSlider()
    await nextTick()
    const knob = container.querySelector('.slider-captcha__knob')
    knob.dispatchEvent(pointerEvent('pointerdown', { clientX: 20 }))
    knob.dispatchEvent(pointerEvent('pointerup', { clientX: 20 }))
    await nextTick()
    expect(onConfirm).not.toHaveBeenCalled()
  })
})
