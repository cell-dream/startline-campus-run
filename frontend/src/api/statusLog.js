// 接口域：状态变更记录（状态链演示与三方一致核对）。
import request from './request'

export function fetchStatusLogs(bizType, bizId) {
  return request.get('/status-logs', { params: { bizType, bizId } })
}
