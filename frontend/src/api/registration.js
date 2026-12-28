// 接口域：报名（报名 / 我的报名 / 审核 / 复核）。
import request from './request'

export function createRegistration(data) {
  return request.post('/registrations', data)
}

export function fetchRegistrationDetail(id, admin = false) {
  return request.get(admin ? `/admin/registrations/${id}` : `/registrations/${id}`)
}

export function fetchMyRegistrations(params) {
  return request.get('/registrations/my', { params })
}

export function cancelRegistration(id) {
  return request.post(`/registrations/${id}/cancel`)
}

export function fetchAdminRegistrations(params) {
  return request.get('/admin/registrations', { params })
}

export function reviewRegistration(id, data) {
  return request.post(`/admin/registrations/${id}/review`, data)
}

export function recheckRegistrations(data) {
  return request.post('/admin/registrations/recheck', data)
}
