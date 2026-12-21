// 滑块拼图验证码：坐标换算与图片地址规范化工具。

export function clamp(value, min, max) {
  const number = Number(value)
  if (Number.isNaN(number)) {
    return min
  }
  return Math.min(Math.max(number, min), max)
}

export function calcMaxPieceX(bgWidth, pieceSize) {
  return Math.max(0, Math.floor((Number(bgWidth) || 0) - (Number(pieceSize) || 0)))
}

export function calcMaxKnobX(trackWidth, knobWidth) {
  return Math.max(0, Math.floor((Number(trackWidth) || 0) - (Number(knobWidth) || 0)))
}

export function calcRatio(knobX, maxKnobX) {
  const max = Number(maxKnobX) || 0
  if (max <= 0) {
    return 0
  }
  return clamp((Number(knobX) || 0) / max, 0, 1)
}

export function calcCaptchaX(knobX, maxKnobX, maxPieceX) {
  const limit = Math.max(0, Math.floor(Number(maxPieceX) || 0))
  const ratio = calcRatio(knobX, maxKnobX)
  return clamp(Math.round(ratio * limit), 0, limit)
}

export function normalizeCaptchaImage(raw) {
  const text = raw == null ? '' : String(raw).trim()
  if (!text) {
    return ''
  }
  if (text.startsWith('data:') || text.startsWith('http') || text.startsWith('blob:')) {
    return text
  }
  return `data:image/png;base64,${text}`
}
