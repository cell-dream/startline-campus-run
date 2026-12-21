import { describe, expect, it } from 'vitest'
import {
  calcCaptchaX,
  calcMaxKnobX,
  calcMaxPieceX,
  calcRatio,
  clamp,
  normalizeCaptchaImage
} from '@/utils/sliderCaptcha'

describe('滑块拼图坐标换算', () => {
  const maxPieceX = calcMaxPieceX(300, 46)
  const maxKnobX = calcMaxKnobX(300, 44)

  it('计算最大横坐标与滑块最大位移', () => {
    expect(maxPieceX).toBe(254)
    expect(maxKnobX).toBe(256)
    expect(calcMaxKnobX(20, 44)).toBe(0)
    expect(calcMaxPieceX(30, 46)).toBe(0)
  })

  it('滑块在最左、中间、最右时换算结果正确', () => {
    expect(calcCaptchaX(0, maxKnobX, maxPieceX)).toBe(0)
    expect(calcCaptchaX(maxKnobX, maxKnobX, maxPieceX)).toBe(254)
    expect(calcCaptchaX(maxKnobX / 2, maxKnobX, maxPieceX)).toBe(127)
  })

  it('超出轨道边界时结果被限制在合法范围内', () => {
    expect(calcCaptchaX(-80, maxKnobX, maxPieceX)).toBe(0)
    expect(calcCaptchaX(maxKnobX + 120, maxKnobX, maxPieceX)).toBe(254)
    expect(calcCaptchaX(10, 0, maxPieceX)).toBe(0)
    expect(calcRatio(-1, maxKnobX)).toBe(0)
    expect(calcRatio(maxKnobX + 10, maxKnobX)).toBe(1)
    expect(clamp(6, 0, 5)).toBe(5)
  })

  it('为纯 base64 图片补齐 data 前缀', () => {
    expect(normalizeCaptchaImage('abc123')).toBe('data:image/png;base64,abc123')
    expect(normalizeCaptchaImage('data:image/png;base64,abc123')).toBe('data:image/png;base64,abc123')
    expect(normalizeCaptchaImage('')).toBe('')
    expect(normalizeCaptchaImage(null)).toBe('')
  })
})
