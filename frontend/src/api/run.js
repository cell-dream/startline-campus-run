// 接口域：阳光长跑（任务 / 路线 / 打卡点 / 记录 / 审核 / 异常）。
import request from './request'

export function fetchRunTasks(params) {
  return request.get('/run/tasks', { params })
}

export function createRunRecord(data) {
  return request.post('/run/records', data)
}

export function fetchMyRunRecords(params) {
  return request.get('/run/records/my', { params })
}

export function fetchRunRoutes(params) {
  return request.get('/run/routes', { params })
}

export function fetchAdminRunTasks(params) {
  return request.get('/admin/run/tasks', { params })
}

export function saveRunTask(data) {
  return request.post('/admin/run/tasks/save', data)
}

export function updateRunTaskStatus(data) {
  return request.post('/admin/run/tasks/status', data)
}

export function fetchAdminRoutes(params) {
  return request.get('/admin/run/routes', { params })
}

export function saveRunRoute(data) {
  return request.post('/admin/run/routes/save', data)
}

export function saveCheckpoint(data) {
  return request.post('/admin/run/checkpoints/save', data)
}

export function fetchAdminRunRecords(params) {
  return request.get('/admin/run/records', { params })
}

export function reviewRunRecord(id, data) {
  return request.post(`/admin/run/records/${id}/review`, data)
}

export function fetchAnomalies(params) {
  return request.get('/admin/run/anomalies', { params })
}

export function handleAnomaly(id, data) {
  return request.post(`/admin/run/anomalies/${id}/handle`, data)
}
