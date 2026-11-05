const TOKEN = /^[!#$%&'*+.^_`|~0-9A-Za-z-]+$/
const MANAGED_HEADERS = new Set(['host', 'content-length', 'connection', 'proxy-connection', 'keep-alive',
  'transfer-encoding', 'te', 'trailer', 'upgrade', 'accept-encoding'])

export function parseRawHeaders(input) {
  const result = { headers: [], ignored: [], errors: [] }
  const lines = String(input ?? '').replace(/^\uFEFF/, '').split(/\r\n|\n|\r/)
  let firstContentLine = true
  lines.forEach((raw, index) => {
    const line = index + 1
    if (/^[ \t]*$/.test(raw)) return
    const first = firstContentLine
    firstContentLine = false
    if (first && /^[!#$%&'*+.^_`|~0-9A-Za-z-]+ [^\s]+ HTTP\/\d(?:\.\d)?$/.test(raw)) {
      result.ignored.push({ line, name: 'HTTP Request Line', reason: '保留目前 Method 與 URL' })
      return
    }
    if (/^[ \t]/.test(raw)) {
      result.errors.push({ line, message: '欄位名稱前不可有空白，不支援多行延續' })
      return
    }
    const delimiter = raw.indexOf(':', raw.startsWith(':') ? 1 : 0)
    if (delimiter < 0) {
      result.errors.push({ line, message: '缺少 name: value 分隔冒號' })
      return
    }
    const name = raw.slice(0, delimiter).replace(/[ \t]+$/, '')
    const value = raw.slice(delimiter + 1).replace(/^[ \t]+|[ \t]+$/g, '')
    const pseudo = name.startsWith(':') && TOKEN.test(name.slice(1))
    if (!TOKEN.test(name) && !pseudo) {
      result.errors.push({ line, message: 'Header 名稱空白或包含非法字元' })
      return
    }
    if (/[\x00-\x08\x0B-\x1F\x7F]/.test(value)) {
      result.errors.push({ line, message: 'Header 值包含非法控制字元' })
      return
    }
    if (pseudo || MANAGED_HEADERS.has(name.toLowerCase())) {
      result.ignored.push({ line, name, reason: pseudo ? 'HTTP 協定偽標頭' : '由 HTTP client 管理' })
      return
    }
    result.headers.push({ name, value, enabled: true })
  })
  return result
}

export function combineRawHeaders(existing, incoming, mode = 'merge') {
  if (mode === 'replace') return [...incoming]
  if (mode !== 'merge') throw new Error('不支援的 Header 匯入方式')
  const names = new Set(incoming.map((header) => header.name.trim().toLowerCase()))
  return [...existing.filter((header) => (header.name || header.value)
    && !names.has(String(header.name || '').trim().toLowerCase())), ...incoming]
}
