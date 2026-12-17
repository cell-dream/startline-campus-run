// 接口域：成绩（我的成绩 / 成绩榜 / 导出）。
import request from './request'

export function fetchMyResults(params) {
  return request.get('/results/my', { params })
}

export function fetchResults(params) {
  return request.get('/results', { params })
}

export function exportResults(params) {
  return request.get('/results/export', { params, responseType: 'blob' })
}
