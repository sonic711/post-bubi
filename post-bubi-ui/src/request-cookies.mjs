const invalidCookieName = /[^!#$%&'*+.^_`|~0-9A-Za-z-]/
const invalidCookieValue = /[^\x21\x23-\x2B\x2D-\x3A\x3C-\x5B\x5D-\x7E]/

export function isCookieHeader(header) {
  return header.name.trim().toLowerCase() === 'cookie'
}

export function serializeCookieRows(rows) {
  return rows.map(normalizeCookieRow).filter(hasCookieInput)
}

export function activeCookieRows(rows) {
  return serializeCookieRows(rows).filter((row) => row.enabled)
}

function normalizeCookieRow(row) {
  return { name: row.name.trim(), value: row.value, enabled: row.enabled !== false }
}

function hasCookieInput(row) {
  return Boolean(row.name || row.value)
}

export function cookieRowError(row, allowTemplates = true) {
  const name = row.name.trim()
  if (row.enabled === false || (!name && !row.value)) return ''
  if (!name) return '請填寫 Cookie 名稱。'
  if (invalidCookieName.test(name)) return 'Cookie 名稱含有不允許的字元。'
  let value = allowTemplates ? row.value.replace(/{{[^{}\r\n]+}}/g, 'x') : row.value
  if (value.length >= 2 && value.startsWith('"') && value.endsWith('"')) value = value.slice(1, -1)
  return invalidCookieValue.test(value) ? 'Cookie 值含有不允許的字元，請先編碼或修正。' : ''
}

export function withRequestCookies(payload, rows, resolve) {
  const validate = (row, index, allowTemplates) => {
    const error = cookieRowError(row, allowTemplates)
    if (error) throw new Error(`第 ${index + 1} 筆 Cookie：${error}`)
  }
  const active = rows.flatMap((row, index) => {
    validate(row, index, true)
    const cookie = normalizeCookieRow(row)
    return cookie.enabled && hasCookieInput(cookie) ? [{ ...cookie, index }] : []
  })
  if (!active.length) return resolve ? resolve(payload) : payload

  const withoutCookie = (headers) => headers.filter((header) => !isCookieHeader(header))
  const draft = { ...payload, headers: withoutCookie(payload.headers), cookies: active }
  const { cookies, ...resolved } = resolve ? resolve(draft) : draft
  if (resolve) cookies.forEach((row) => validate(row, row.index, false))
  const value = cookies.map((row) => `${row.name}=${row.value}`).join('; ')
  return { ...resolved, headers: [...withoutCookie(resolved.headers), { name: 'Cookie', value, enabled: true }] }
}
