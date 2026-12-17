// 接口域：数据统计（看板 / 图表数据）。
import request from './request'

export function fetchStatsOverview() {
  return request.get('/admin/stats/overview')
}

export function fetchStatsData(params) {
  return request.get('/admin/stats', { params })
}
