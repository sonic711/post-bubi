import assert from 'node:assert/strict'
import test from 'node:test'
import { applyTextFormat, LABEL_TEXT_LAYOUT, restoreFixedWidth, textDefinitions, textFormatOption } from './fixed-width.mjs'
const label = { fields: [{ key: 'LABEL.KINBR', label: '分行', type: 'NUMBER', length: 3, decimal: 0, value: '' }] }
const format = { id: 3, version: 1, name: 'Text A', fields: [{ key: 'NAME', label: '名稱', type: 'CHAR', length: 80, decimal: 0 }] }
test('format definitions never include request values or Environment templates', () => {
  const fields = [...label.fields, { ...format.fields[0], value: '{{secret}}' }]
  assert.deepEqual(textDefinitions({ layout: LABEL_TEXT_LAYOUT, fields }), format.fields)
  assert.deepEqual(textDefinitions({ fields: [{ key: 'LABEL', type: 'CHAR', length: 168, value: 'secret' }, fields[1]] }), format.fields)
})
test('selecting a schema copies a complete snapshot while preserving only compatible values', () => {
  const before = { fields: [label.fields[0], { ...format.fields[0], value: '{{name}}' }] }
  const selected = applyTextFormat(label, format, before)
  assert.equal(selected.layout, LABEL_TEXT_LAYOUT)
  assert.equal(selected.fields[1].value, '{{name}}')
  format.fields[0].length = 40
  assert.equal(selected.fields[1].length, 80)
  assert.equal(applyTextFormat(label, format, selected).fields[1].value, '')
  format.fields[0].length = 80
  assert.equal(restoreFixedWidth(selected).textFormatVersion, 1)
})
test('remote id collisions, edited schemas or changed versions do not rebind imported snapshots', () => {
  const selected = applyTextFormat(label, format, { fields: [] })
  assert.equal(textFormatOption(selected, [format]), '3')
  assert.equal(textFormatOption(selected, [{ ...format, name: 'other machine' }]), 'snapshot')
  assert.equal(textFormatOption(selected, [{ ...format, version: 2 }]), 'snapshot')
  assert.equal(textFormatOption(selected, []), 'snapshot')
  assert.equal(textFormatOption({ ...selected, textFormatId: null, textFormatVersion: null }, [format]), 'snapshot')
})
