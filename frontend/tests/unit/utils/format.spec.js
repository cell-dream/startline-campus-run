import { describe, expect, it } from 'vitest'
import {
  formatDateTime,
  formatPace,
  formatRaceTime,
  formatTerm,
  parseRaceTime
} from '@/utils/format'

describe('formatDateTime', () => {
  it('格式化 ISO 日期时间并默认精确到分钟', () => {
    expect(formatDateTime('2026-12-15T09:05:30')).toBe('2026-12-15 09:05')
  })

  it('可以保留秒', () => {
    expect(formatDateTime('2026-12-15T09:05:30', true)).toBe('2026-12-15 09:05:30')
  })

  it('空值与非法输入返回占位符', () => {
    expect(formatDateTime('')).toBe('—')
    expect(formatDateTime('not-a-date')).toBe('—')
  })
})

describe('formatPace', () => {
  it.each([
    [300, '5\'00"'],
    [330, '5\'30"'],
    [59.6, '1\'00"']
  ])('将 %s 秒转换为 %s', (seconds, expected) => {
    expect(formatPace(seconds)).toBe(expected)
  })

  it('非法值返回占位符', () => {
    expect(formatPace(-1)).toBe('—')
    expect(formatPace('abc')).toBe('—')
  })
})

describe('formatRaceTime', () => {
  it.each([
    [0, '0\'00.00"'],
    [59.99, '0\'59.99"'],
    [60, '1\'00.00"'],
    [3600, '60\'00.00"']
  ])('在边界值 %s 秒输出 %s', (seconds, expected) => {
    expect(formatRaceTime(seconds)).toBe(expected)
  })
})

describe('parseRaceTime', () => {
  it.each([
    ['1\'05.23"', 65.23],
    ['1:05.23', 65.23],
    ['2\'5"', 125],
    ['1\'05.5"', 65.5]
  ])('将 %s 解析为 %s 秒', (text, expected) => {
    expect(parseRaceTime(text)).toBe(expected)
  })

  it('拒绝非法格式与越界秒数', () => {
    expect(parseRaceTime('1\'60"')).toBeNull()
    expect(parseRaceTime('invalid')).toBeNull()
    expect(parseRaceTime(null)).toBeNull()
  })
})

describe('formatTerm', () => {
  it('格式化标准学期', () => {
    expect(formatTerm('2026-2027-1')).toBe('2026-2027 学年第 1 学期')
    expect(formatTerm('2026-2027-2')).toBe('2026-2027 学年第 2 学期')
  })

  it('空值返回占位符，非标准值原样返回', () => {
    expect(formatTerm('')).toBe('—')
    expect(formatTerm('2026')).toBe('2026')
  })
})
