import { describe, expect, it } from 'vitest'
import { isLatitude, isLongitude, isPhone, isStudentNo } from '@/utils/validate'

describe('isPhone', () => {
  it.each(['13800138000', '19912345678', ' 13800138000 '])('接受合法手机号 %s', (value) => {
    expect(isPhone(value)).toBe(true)
  })

  it.each(['12800138000', '1380013800', '138001380000', 'abc', '', null])(
    '拒绝非法手机号 %s',
    (value) => {
      expect(isPhone(value)).toBe(false)
    }
  )
})

describe('isStudentNo', () => {
  it.each(['20260001', 'S2026001'])('接受合法学号 %s', (value) => {
    expect(isStudentNo(value)).toBe(true)
  })

  it.each(['123', '2026-001', '学号2026', '', undefined])('拒绝非法学号 %s', (value) => {
    expect(isStudentNo(value)).toBe(false)
  })
})

describe('经纬度校验', () => {
  it.each([0, 180, -180, '120.123'])('经度 %s 合法', (value) => {
    expect(isLongitude(value)).toBe(true)
  })

  it.each([180.01, -180.01, '', null, 'abc'])('经度 %s 非法', (value) => {
    expect(isLongitude(value)).toBe(false)
  })

  it.each([0, 90, -90, '27.9'])('纬度 %s 合法', (value) => {
    expect(isLatitude(value)).toBe(true)
  })

  it.each([90.01, -90.01, '', null, 'abc'])('纬度 %s 非法', (value) => {
    expect(isLatitude(value)).toBe(false)
  })
})
