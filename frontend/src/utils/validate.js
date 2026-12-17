export const PHONE_PATTERN = /^1[3-9]\d{9}$/
export const STUDENT_NO_PATTERN = /^[A-Za-z0-9]{4,20}$/

function isBlank(value) {
  return value === null || value === undefined || String(value).trim() === ''
}

export function isPhone(value) {
  return !isBlank(value) && PHONE_PATTERN.test(String(value).trim())
}

export function isStudentNo(value) {
  return !isBlank(value) && STUDENT_NO_PATTERN.test(String(value).trim())
}

function toCoordinate(value) {
  if (isBlank(value)) {
    return null
  }

  const number = Number(value)
  return Number.isFinite(number) ? number : null
}

export function isLongitude(value) {
  const number = toCoordinate(value)
  return number !== null && number >= -180 && number <= 180
}

export function isLatitude(value) {
  const number = toCoordinate(value)
  return number !== null && number >= -90 && number <= 90
}
