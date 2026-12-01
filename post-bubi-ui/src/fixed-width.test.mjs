import assert from 'node:assert/strict'
import test from 'node:test'
import { emptyFixedWidth, fixedWidthRanges, fixedWidthSourceBody, mergePreparedFixedWidth, restoreFixedWidth } from './fixed-width.mjs'
import { prepareFieldRuleDispatch } from './request-preparation.mjs'

const source = { enabled: true, name: 'fixture', fields: [
  { key: 'NAME', label: '名稱', type: 'CHAR', length: 12, decimal: 0, value: '{{name}}' },
  { key: 'SEQ', label: '序號', type: 'NUMBER', length: 4, decimal: 0, value: '{{seq}}' },
] }
const rule = { id: 'seq', name: '序號', enabled: true, action: 'INCREMENT', targetType: 'GRPC_PAYLOAD_DATA_RANGE', start: 13, end: 16 }

test('disabled or absent configuration restores safely, with independent request snapshots', () => {
  assert.deepEqual(restoreFixedWidth(null), emptyFixedWidth())
  const restored = restoreFixedWidth(source)
  restored.fields[0].value = 'new'
  assert.equal(source.fields[0].value, '{{name}}')
})

test('ranges count integer and fractional bytes with one-based inclusive positions', () => {
  assert.deepEqual(fixedWidthRanges([{ length: 80, decimal: 0 }, { length: 2, decimal: 4 }]),
    [{ start: 1, end: 80, width: 80 }, { start: 81, end: 86, width: 6 }])
})

test('execution clears ignored data without rewriting envelope formatting, templates or large integers', () => {
  const body = '{ "large":9007199254740993, "payload":{"data":"{{unused}}","charsets":"UTF8","format":"TEXT"}, "token":"{{secret}}" }\n'
  assert.equal(fixedWidthSourceBody(body), body.replace('{{unused}}', ''))
  const initialized = fixedWidthSourceBody('{"payload":{"data":"original"}}', true)
  assert.deepEqual(JSON.parse(initialized), { payload: { data: 'original', charsets: 'UTF8', format: 'TEXT' } })
  assert.equal(fixedWidthSourceBody('{{body}}'), '{{body}}')
})

test('prepared rules update only affected field values, retaining unrelated Environment templates', () => {
  const response = { ...source, fields: source.fields.map((field, index) => ({ ...field, value: index === 0 ? 'resolved-secret' : '10' })) }
  const merged = mergePreparedFixedWidth(source, response, [rule])
  assert.equal(merged.fields[0].value, '{{name}}')
  assert.equal(merged.fields[1].value, '10')
  assert.equal(source.fields[1].value, '{{seq}}')
  assert.throws(() => mergePreparedFixedWidth(source, { fields: [] }, [rule]), /完整/)
})

test('fixed-width prepares even without rules and dispatches compiled data without recomposing', async () => {
  const payload = { fixedWidth: { ...source, fields: source.fields.map((field) => ({ ...field, value: 'resolved' })) }, fieldRules: [], encodePayloadDataBase64: true }
  const result = await prepareFieldRuleDispatch({ type: 'GRPC', payload, sourceFixedWidth: source,
    prepare: async (path) => {
      assert.equal(path, '/api/grpc/prepare')
      return { body: '{"payload":{"data":"測試零壹0009"}}', fixedWidth: payload.fixedWidth }
    } })
  assert.equal(result.changed, false)
  assert.equal(result.payload, payload)
  assert.equal(result.executionPayload.fixedWidth, null)
  assert.equal(result.executionPayload.encodePayloadDataBase64, true)
  assert.equal(result.fixedWidth.fields[0].value, '{{name}}')
})

test('fixed-width Batch reserves N in config while retaining the original per-item snapshot', async () => {
  const payload = { fixedWidth: source, fieldRules: [rule], encodePayloadDataBase64: true }
  const result = await prepareFieldRuleDispatch({ type: 'GRPC', payload, sourceFixedWidth: source, increment: 3,
    prepare: async (_, request) => {
      assert.equal(request.fieldRuleIncrement, 3)
      return { body: '{"payload":{"data":"測試零壹0012"}}', fixedWidth: { ...source,
        fields: source.fields.map((field) => ({ ...field, value: field.key === 'SEQ' ? '12' : '測試零壹' })) } }
    } })
  assert.equal(result.changed, true)
  assert.equal(result.fixedWidth.fields[1].value, '12')
  assert.equal(result.payload.fixedWidth.fields[1].value, '{{seq}}')
  assert.equal(result.executionPayload.fieldRules[0].action, 'NONE')
})
