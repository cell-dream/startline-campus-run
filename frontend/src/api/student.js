// 接口域：学生管理（列表 / 保存 / 状态 / 导入 / 模板下载）。
import request from './request'

export function fetchStudents(params) {
  return request.get('/admin/students', { params })
}

export function saveStudent(data) {
  return request.post('/admin/students/save', data)
}

export function updateStudentStatus(data) {
  return request.post('/admin/students/status', data)
}

export function importStudents(file) {
  const form = new FormData()
  form.append('file', file)
  return request.post('/admin/students/import', form)
}

export function fetchStudentTemplate() {
  return request.get('/admin/students/import/template', { responseType: 'blob' })
}
