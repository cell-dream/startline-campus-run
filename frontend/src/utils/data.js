export function toList(data) {
  if (Array.isArray(data)) {
    return data
  }
  if (data && Array.isArray(data.list)) {
    return data.list
  }
  return []
}

export function compactParams(params) {
  const result = {}
  if (!params) {
    return result
  }
  Object.entries(params).forEach(([key, value]) => {
    if (value === '' || value === null || value === undefined) {
      return
    }
    result[key] = value
  })
  return result
}

export function pickValue(source, keys) {
  if (!source) {
    return undefined
  }
  for (let index = 0; index < keys.length; index += 1) {
    const value = source[keys[index]]
    if (value !== undefined && value !== null) {
      return value
    }
  }
  return undefined
}
