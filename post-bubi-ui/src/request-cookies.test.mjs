import assert from 'node:assert/strict'
import test from 'node:test'
import { buildCurlCommand } from './curl-command.mjs'
import { cookieRowError, serializeCookieRows, withRequestCookies } from './request-cookies.mjs'

const row = (name, value, enabled = true) => ({ name, value, enabled })
const payload = { method: 'GET', url: 'http://localhost', headers: [row('cOoKiE', 'legacy={{missing}}'), row('Accept', 'application/json')] }

test('serializes each configured row including disabled rows, omitting placeholders and UI ids', () => {
  const rows = [{ id: 1, ...row(' sid ', 'x=y') }, row('off', 'secret', false), row('', ''), row('empty', '')]
  assert.deepEqual(serializeCookieRows(rows), [row('sid', 'x=y'), row('off', 'secret', false), row('empty', '')])
})

test('combines active cookies in row order without modifying manual headers or disabled rows', () => {
  const rows = [row(' sid ', 'a=b=='), row('sid', 'second'), row('off', '{{missing}}', false), row('empty', ''), row('quoted', '"x:y"')]
  const result = withRequestCookies(payload, rows, (draft) => {
    assert.ok(!JSON.stringify(draft).includes('missing'))
    return draft
  })
  assert.deepEqual(result, { ...payload, headers: [payload.headers[1], row('Cookie', 'sid=a=b==; sid=second; empty=; quoted="x:y"')] })
  assert.equal(payload.headers[0].value, 'legacy={{missing}}')
  assert.equal(rows[0].name, ' sid ')
})

test('no active cookies preserves existing headers and uses the standard Environment resolver', () => {
  const rows = [row('', ''), row('sid', '{{missing}}', false)]
  assert.equal(withRequestCookies(payload, rows), payload)
  const resolved = { ...payload, headers: [row('Cookie', 'legacy=value')] }
  assert.equal(withRequestCookies(payload, rows, (draft) => {
    assert.equal(draft, payload)
    return resolved
  }), resolved)
})

test('checks literal syntax and resolved values, with row-specific errors that omit the value', () => {
  for (const value of ['tag;hidden=secret', 'with space', 'tail\n', '\r', 'a\tb', 'a,b', 'a\\b', '"unterminated', '繁體']) {
    assert.ok(cookieRowError(row('sid', value)), JSON.stringify(value))
  }
  assert.equal(cookieRowError(row('sid', '"{{ sessionId }}"')), '')
  assert.equal(cookieRowError(row('sid', '')), '')
  assert.equal(cookieRowError(row('sid', 'a=%20')), '')
  assert.match(cookieRowError(row('', 'value')), /填寫/)
  assert.match(cookieRowError(row('bad=name', 'value')), /名稱/)
  assert.throws(() => withRequestCookies(payload, [row('', ''), row('sid', '{{sessionId}}')], (draft) => ({ ...draft,
    cookies: draft.cookies.map((cookie) => ({ ...cookie, value: 'secret;unexpected=1' })),
  })), (error) => /第 2 筆 Cookie/.test(error.message) && !error.message.includes('secret'))
})

test('cURL formats the Cookie header for both shells, preserving unexpanded templates', () => {
  const result = withRequestCookies(payload, [row('sid', '{{ sessionId }}'), row('empty', '')])
  for (const shell of ['bash', 'powershell']) {
    const command = buildCurlCommand(result, shell)
    assert.match(command, /--header 'Cookie: sid=\{\{ sessionId \}\}; empty='/)
    assert.doesNotMatch(command, /legacy=/)
  }
})
