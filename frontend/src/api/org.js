// 接口域：组织架构（学院 / 专业）。
import request from './request'

export function fetchColleges(params = {}, config = {}) {
  return request.get('/admin/colleges', { params, ...config })
}

export function fetchPublicColleges(params = {}, config = {}) {
  return request.get('/org/colleges', { params, ...config })
}

export function fetchPublicMajors(params = {}, config = {}) {
  return request.get('/org/majors', { params, ...config })
}

export function saveCollege(data) {
  return request.post('/admin/colleges/save', data)
}

export function fetchMajors(params = {}, config = {}) {
  return request.get('/admin/majors', { params, ...config })
}

export function saveMajor(data) {
  return request.post('/admin/majors/save', data)
}
