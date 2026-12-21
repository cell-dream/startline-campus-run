export const ROLE = Object.freeze({
  STUDENT: 0,
  ADMIN: 1,
  REFEREE: 2
})

export const USER_STATUS = Object.freeze({
  DISABLED: 0,
  NORMAL: 1
})

export const EVENT_TYPE = Object.freeze({
  ROAD_RACE: 1,
  SPORTS_MEET: 2,
  RUN: 3,
  FITNESS: 4
})

export const EVENT_STATUS = Object.freeze({
  DRAFT: 0,
  PUBLISHED: 1,
  FINISHED: 2,
  OFFLINE: 3
})

export const REGISTRATION_STATUS = Object.freeze({
  PENDING: 0,
  APPROVED: 1,
  REJECTED: 2,
  WITHDRAWN: 3
})

export const RECHECK_STATUS = Object.freeze({
  UNCHECKED: 0,
  PASSED: 1,
  FAILED: 2
})

export const PAYMENT_STATUS = Object.freeze({
  UNPAID: 0,
  PAID: 1,
  REFUNDED: 2
})

export const CHECKIN_STATUS = Object.freeze({
  NOT_CHECKED_IN: 0,
  CHECKED_IN: 1
})

export const RESULT_STATUS = Object.freeze({
  DNF: 0,
  FINISHED: 1,
  DNS: 2
})

export const MEET_ITEM_TYPE = Object.freeze({
  TRACK: 0,
  FIELD: 1
})

export const SCHEDULE_STATUS = Object.freeze({
  PENDING: 0,
  SCHEDULED: 1,
  IN_PROGRESS: 2,
  FINISHED: 3
})

export const RUN_RECORD_STATUS = Object.freeze({
  PENDING: 0,
  APPROVED: 1,
  REJECTED: 2,
  ANOMALY: 3
})

export const ANOMALY_TYPE = Object.freeze({
  NONE: 0,
  PACE_OUT_OF_RANGE: 1,
  CHECKPOINT_MISMATCH: 2,
  DISTANCE_OUT_OF_RANGE: 3,
  TIME_WINDOW_INVALID: 4
})

export const ANOMALY_HANDLE_STATUS = Object.freeze({
  PENDING: 0,
  INVALIDATED: 1,
  RESTORED: 2
})

export const FITNESS_RECORD_STATUS = Object.freeze({
  VALID: 1,
  RETAKE_PENDING: 2,
  EXEMPT: 3
})

export const FITNESS_ELIGIBILITY_STATUS = Object.freeze({
  NOT_APPLIED: 0,
  PENDING: 1,
  APPROVED: 2,
  REJECTED: 3
})

export const NOTICE_STATUS = Object.freeze({
  DRAFT: 0,
  PUBLISHED: 1,
  OFFLINE: 2
})

export const FEEDBACK_STATUS = Object.freeze({
  PENDING: 0,
  REPLIED: 1,
  CLOSED: 2
})
