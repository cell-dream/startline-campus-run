// 接口域：运动会（项目 / 编排 / 秩序册 / 晋级 / 成绩 / 公示 / 反馈）。
import request from './request'

export function fetchMeetItems(params) {
  return request.get('/admin/meet/items', { params })
}

export function saveMeetItem(data) {
  return request.post('/admin/meet/items/save', data)
}

export function deleteMeetItem(id) {
  return request.post('/admin/meet/items/delete', { id })
}

export function fetchSchedule(params) {
  return request.get('/admin/meet/schedule', { params })
}

export function generateSchedule(data) {
  return request.post('/admin/meet/schedule/generate', data)
}

export function saveSchedule(data) {
  return request.post('/admin/meet/schedule/save', data)
}

export function fetchOrderbook(params) {
  return request.get('/admin/meet/orderbook', { params })
}

export function convertUnits(data) {
  return request.post('/meet/units/convert', data)
}

export function generateAdvancements(data) {
  return request.post('/admin/meet/advancements/generate', data)
}

export function importAdvancements(formData) {
  return request.post('/admin/meet/advancements/import', formData)
}

export function fetchAdvancements(params) {
  return request.get('/admin/meet/advancements', { params })
}

export function saveMeetResult(data) {
  return request.post('/referee/meet/results', data)
}

export function fetchMeetResults(params) {
  return request.get('/meet/results', { params })
}

export function fetchAwards(params) {
  return request.get('/meet/results/awards', { params })
}

export function fetchMyMeetResults(params) {
  return request.get('/meet/results/my', { params })
}

export function fetchFeedback(params) {
  return request.get('/meet/feedback', { params })
}

export function submitFeedback(data) {
  return request.post('/meet/feedback', data)
}

export function replyFeedback(id, data) {
  return request.post(`/admin/meet/feedback/${id}/reply`, data)
}
