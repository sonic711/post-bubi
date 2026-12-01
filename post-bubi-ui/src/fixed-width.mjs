import { applyEdits, modify } from 'jsonc-parser'
import { jsonSourceTree } from './json-source.mjs'

export function emptyFixedWidth() {
  return { enabled: false, name: '', fields: [] }
}

export function restoreFixedWidth(value) {
  if (!value || typeof value !== 'object') return emptyFixedWidth()
  return { enabled: value.enabled === true, name: typeof value.name === 'string' ? value.name : '',
    ...(value.layout !== undefined ? { layout: value.layout } : {}),
    ...(value.textFormatId !== undefined ? { textFormatId: value.textFormatId, textFormatVersion: value.textFormatVersion } : {}),
    fields: Array.isArray(value.fields) ? value.fields.map((field) => ({
      key: field?.key ?? '', label: field?.label ?? '', type: field?.type ?? 'CHAR',
      length: field?.length ?? 1, decimal: field?.decimal ?? 0, value: field?.value ?? '',
    })) : [] }
}

export const LABEL_TEXT_LAYOUT = 'FSAP_LABEL_TEXT_V1'

export function textDefinitions(config) {
  let fields = config.fields || []
  if (config.layout === LABEL_TEXT_LAYOUT) fields = fields.filter((field) => !field.key.startsWith('LABEL.'))
  else if (fields[0]?.key === 'LABEL' && fields[0].type === 'CHAR' && Number(fields[0].length) === 168) fields = fields.slice(1)
  return fields.map(({ key, label, type, length, decimal }) => ({ key, label, type, length, decimal: decimal || 0 }))
}

export function applyTextFormat(label, format, source) {
  const old = new Map((source.fields || []).map((field) => [field.key, field]))
  const preserve = (field) => {
    const previous = old.get(field.key)
    const compatible = previous && previous.type === field.type && Number(previous.length) === Number(field.length)
      && Number(previous.decimal || 0) === Number(field.decimal || 0)
    return { ...field, value: compatible ? previous.value : '' }
  }
  return { enabled: true, name: format.name, layout: LABEL_TEXT_LAYOUT,
    textFormatId: typeof format.id === 'number' ? format.id : null, textFormatVersion: format.version ?? null,
    fields: [...label.fields.map(preserve), ...format.fields.map(preserve)] }
}

export function textFormatOption(config, formats) {
  if (!config.fields?.length) return ''
  const schema = JSON.stringify(textDefinitions(config))
  const matching = formats.find((format) => config.name === format.name && schema === JSON.stringify(format.fields)
    && config.textFormatId != null && format.id === config.textFormatId && format.version === config.textFormatVersion)
  return matching ? String(matching.id) : 'snapshot'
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
