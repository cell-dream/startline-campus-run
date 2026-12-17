import { describe, expect, it } from 'vitest'
import { ERROR_CODE, ERROR_MESSAGE } from '@/constants/errorCodes'

describe('统一错误码', () => {
  it('与整合文档附录 C 的编码一致', () => {
    expect(ERROR_CODE).toEqual({
      SUCCESS: 0,
      INVALID_PARAM: 1001,
      UNAUTHORIZED: 1002,
      FORBIDDEN: 1003,
      BUSINESS_RULE_VIOLATION: 2001,
      STATE_CONFLICT: 2002,
      NOT_FOUND: 2003,
      FILE_INVALID: 3001,
      SYSTEM_ERROR: 5000
    })
  })

  it('每个非成功错误码都有默认提示', () => {
    Object.values(ERROR_CODE)
      .filter((code) => code !== ERROR_CODE.SUCCESS)
      .forEach((code) => {
        expect(ERROR_MESSAGE[code]).toBeTruthy()
      })
  })
})
