// 接口域：体测（项目 / 标准 / 录入 / 重算 / 补测 / 二维码）。
import request from './request'

export function fetchFitnessProjects(params) {
  return request.get('/admin/fitness/projects', { params })
}

export function saveFitnessProject(data) {
  return request.post('/admin/fitness/projects/save', data)
}

export function fetchFitnessStandards(params) {
  return request.get('/admin/fitness/standards', { params })
}

export function saveFitnessStandard(data) {
  return request.post('/admin/fitness/standards/save', data)
}

export function createFitnessRecord(data) {
  return request.post('/admin/fitness/records', data)
}

export function importFitnessRecords(formData) {
  return request.post('/admin/fitness/records/import', formData)
}

export function recalculateFitnessRecords(data) {
  return request.post('/admin/fitness/records/recalculate', data)
}

export function fetchFitnessRecords(params) {
  return request.get('/admin/fitness/records', { params })
}

export function fetchEligibility(params) {
  return request.get('/admin/fitness/eligibility', { params })
}

export function reviewEligibility(data) {
  return request.post('/admin/fitness/eligibility/review', data)
}

export function fetchMyFitness(params) {
  return request.get('/fitness/my', { params })
}

export function fetchFitnessQr(params) {
  return request.get('/fitness/qr', { params, responseType: 'blob' })
}
