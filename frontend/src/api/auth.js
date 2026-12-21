// 接口域：认证（register / login / refresh / logout / me / password）。
import request from './request'

export function fetchHealth() {
  return request.get('/health')
}

export function fetchPublicKey() {
  return request.get('/auth/public-key')
}

export function fetchCaptcha() {
  return request.get('/auth/captcha', { params: { t: Date.now() } })
}

export function registerStudent(data) {
  return request.post('/auth/register', data)
}

export function login(data) {
  return request.post('/auth/login', data)
}

export function refreshToken(data) {
  return request.post('/auth/refresh', data)
}

export function logout(data = {}) {
  return request.post('/auth/logout', data)
}

export function fetchMe() {
  return request.get('/auth/me')
}

export function updatePassword(data) {
  return request.put('/auth/password', data)
}

export function updateProfile(data) {
  return request.put('/auth/me', data)
}

export function uploadAvatar(file) {
  const form = new FormData()
  form.append('file', file)
  return request.post('/auth/avatar', form)
}
