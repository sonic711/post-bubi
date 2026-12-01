import { applyEdits, modify } from 'jsonc-parser'
import { jsonSourceTree } from './json-source.mjs'

export function emptyFixedWidth() {
  return { enabled: false, name: '', fields: [] }
}

export function restoreFixedWidth(value) {
  if (!value || typeof value !== 'object') return emptyFixedWidth()
  return { enabled: value.enabled === true, name: typeof value.name === 'string' ? value.name : '',
    fields: Array.isArray(value.fields) ? value.fields.map((field) => ({
      key: field?.key ?? '', label: field?.label ?? '', type: field?.type ?? 'CHAR',
      length: field?.length ?? 1, decimal: field?.decimal ?? 0, value: field?.value ?? '',
    })) : [] }
}

export function fixedWidthRanges(fields) {
  let offset = 0
  return fields.map((field) => {
    const width = Number(field.length) + Number(field.decimal || 0)
    const range = { start: offset + 1, end: offset + width, width }
    offset += width
    return range
  })
}

export function fixedWidthSourceBody(body, initialize = false) {
  if (jsonSourceTree(body)?.type !== 'object') return body
  if (!initialize) return applyEdits(body, modify(body, ['payload', 'data'], '', {}))
  const parsed = JSON.parse(body)
  if (parsed.payload !== undefined && (!parsed.payload || typeof parsed.payload !== 'object' || Array.isArray(parsed.payload))) return body
  for (const [key, value] of Object.entries({ charsets: 'UTF8', format: 'TEXT', data: '' })) {
    if (parsed.payload?.[key] === undefined) body = applyEdits(body, modify(body, ['payload', key], value, {}))
  }
  return body
}

export function mergePreparedFixedWidth(source, prepared, rules) {
  if (!prepared?.fields || prepared.fields.length !== source.fields.length) throw new Error('未取得完整定長欄位準備結果。')
  const changing = rules.filter((rule) => rule?.enabled && rule.action !== 'NONE')
  const ranges = fixedWidthRanges(source.fields)
  return { ...source, fields: source.fields.map((field, index) => {
    if (field.key !== prepared.fields[index].key) throw new Error('定長欄位順序在準備期間已變更。')
    const affected = changing.some((rule) => Number(rule.start) <= ranges[index].end && Number(rule.end) >= ranges[index].start)
    return affected ? { ...field, value: prepared.fields[index].value } : { ...field }
  }) }
}
