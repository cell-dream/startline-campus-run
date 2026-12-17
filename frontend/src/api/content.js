// 接口域：内容运营（公告 / 问卷）。
import request from './request'

export function fetchNotices(params) {
  return request.get('/notices', { params })
}

export function saveNotice(data) {
  return request.post('/admin/notices/save', data)
}

export function updateNoticeStatus(data) {
  return request.post('/admin/notices/status', data)
}

export function fetchSurveys(params) {
  return request.get('/surveys', { params })
}

export function fetchSurveyDetail(id) {
  return request.get(`/surveys/${id}`)
}

export function submitSurveyAnswers(id, data) {
  return request.post(`/surveys/${id}/answers`, data)
}

export function fetchAdminSurveys(params) {
  return request.get('/admin/surveys', { params })
}

export function fetchSurveyStats(id) {
  return request.get(`/admin/surveys/${id}/stats`)
}
