// 接口域：赛事与组别（列表 / 详情 / 管理端赛事与组别）。
import request from './request'

export function fetchEvents(params) {
  return request.get('/events', { params })
}

export function fetchEventDetail(id) {
  return request.get(`/events/${id}`)
}

export function saveEvent(data) {
  return request.post('/admin/events/save', data)
}

export function updateEventStatus(data) {
  return request.post('/admin/events/status', data)
}

export function fetchGroups(eventId) {
  return request.get('/admin/groups', { params: { eventId } })
}

export function saveGroup(data) {
  return request.post('/admin/groups/save', data)
}

export function deleteGroup(id) {
  return request.post('/admin/groups/delete', { id })
}
