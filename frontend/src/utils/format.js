const EMPTY_TEXT = '—'
const pad2 = (value) => String(value).padStart(2, '0')

export function formatDateTime(value, withSeconds = false) {
  if (!value) {
    return EMPTY_TEXT
  }

  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) {
    return EMPTY_TEXT
  }

  const datePart = `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`
  const timePart = `${pad2(date.getHours())}:${pad2(date.getMinutes())}`
  return withSeconds
    ? `${datePart} ${timePart}:${pad2(date.getSeconds())}`
    : `${datePart} ${timePart}`
}

export function formatPace(seconds) {
  const value = Number(seconds)
  if (!Number.isFinite(value) || value < 0) {
    return EMPTY_TEXT
  }

  const rounded = Math.round(value)
  return `${Math.floor(rounded / 60)}'${pad2(rounded % 60)}"`
}

export function formatRaceTime(seconds) {
  const value = Number(seconds)
  if (!Number.isFinite(value) || value < 0) {
    return EMPTY_TEXT
  }

  const totalHundredths = Math.round(value * 100)
  const minutes = Math.floor(totalHundredths / 6000)
  const secondsPart = ((totalHundredths % 6000) / 100).toFixed(2)
  return `${minutes}'${secondsPart.padStart(5, '0')}"`
}

export function parseRaceTime(text) {
  if (typeof text !== 'string') {
    return null
  }

  const normalized = text.trim().replace(/["”″]/g, '').replace(/[′’]/g, "'")
  const match = /^(\d+)[':](\d{1,2})(?:\.(\d{1,2}))?$/.exec(normalized)
  if (!match) {
    return null
  }

  const minutes = Number(match[1])
  const seconds = Number(match[2])
  if (seconds >= 60) {
    return null
  }

  const fraction = match[3] ?? ''
  const hundredths = fraction ? Number(fraction.padEnd(2, '0')) : 0
  return Number((minutes * 60 + seconds + hundredths / 100).toFixed(2))
}

export function formatDuration(seconds) {
  const value = Number(seconds)
  if (!Number.isFinite(value) || value < 0) {
    return EMPTY_TEXT
  }

  const total = Math.round(value)
  const minutes = Math.floor(total / 60)
  const rest = total % 60
  return `${minutes}分${String(rest).padStart(2, '0')}秒`
}

export function formatTerm(term) {
  if (!term) {
    return EMPTY_TEXT
  }

  const match = /^(\d{4})-(\d{4})-([12])$/.exec(String(term))
  if (!match) {
    return String(term)
  }

  return `${match[1]}-${match[2]} 学年第 ${match[3]} 学期`
}
