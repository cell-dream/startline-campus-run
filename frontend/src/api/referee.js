// 接口域：裁判（签到 / 签到名单 / 路跑成绩录入）。
import request from './request'

export function checkin(data) {
  return request.post('/referee/checkin', data)
}

export function fetchCheckins(params) {
  return request.get('/referee/checkins', { params })
}

export function saveResult(data) {
  return request.post('/referee/results', data)
}
