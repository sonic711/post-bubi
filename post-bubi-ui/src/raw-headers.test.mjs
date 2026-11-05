import assert from 'node:assert/strict'
import test from 'node:test'
import { combineRawHeaders, parseRawHeaders } from './raw-headers.mjs'

for (const newline of ['\n', '\r\n', '\r']) {
  test(`Raw headers preserve values and order with ${JSON.stringify(newline)}`, () => {
    const parsed = parseRawHeaders(['\uFEFFPOST /api?x=1 HTTP/1.1', '', 'Accept: application/json',
      'Cookie: sid=a=b; token=c:d', 'Authorization: Bearer abc==', 'Referer: https://example.test:8443/a:b',
      'X-Empty:', 'X-Test: \t{{value}} : next\t ', 'X-Test: second', 'Sec-CH-UA: "Brand";v="1", "Other:Browser";v="2"'].join(newline))
    assert.deepEqual(parsed.errors, [])
    assert.equal(parsed.ignored.length, 1)
    assert.deepEqual(parsed.headers.map(({ name, value }) => [name, value]), [
      ['Accept', 'application/json'], ['Cookie', 'sid=a=b; token=c:d'], ['Authorization', 'Bearer abc=='],
      ['Referer', 'https://example.test:8443/a:b'], ['X-Empty', ''], ['X-Test', '{{value}} : next'], ['X-Test', 'second'],
      ['Sec-CH-UA', '"Brand";v="1", "Other:Browser";v="2"'],
    ])
    assert.ok(parsed.headers.every((row) => row.enabled))
  })
}

test('pseudo headers and transport/browser compression fields are visible skips, not normal headers', () => {
  const parsed = parseRawHeaders(':method: POST\n:scheme: https\n:authority: example.test:8443\n:path: /api\n'
    + 'Host: example.test\nCONTENT-LENGTH: 10\nConnection: keep-alive\nProxy-Connection: keep-alive\n'
    + 'Keep-Alive: timeout=5\nTransfer-Encoding: chunked\nTE: trailers\nTrailer: x-checksum\nUpgrade: h2c\n'
    + 'Accept-Encoding: gzip, br, zstd\nOrigin: https://example.test\nUser-Agent: browser\nSec-Fetch-Site: same-origin')
  assert.deepEqual(parsed.errors, [])
  assert.equal(parsed.ignored.length, 14)
  assert.deepEqual(parsed.headers.map((row) => row.name), ['Origin', 'User-Agent', 'Sec-Fetch-Site'])
  assert.equal(parsed.ignored[3].line, 4)
})

test('invalid lines report exact numbers without echoing credentials or dropping the error', () => {
  const parsed = parseRawHeaders('\nValid: yes\ninvalid bearer-secret\n: bad\nBad Name: secret\n'
    + 'X-Bad: secret\u0000\n folded: secret\nHTTP/1.1 200 OK\nGET /second HTTP/1.1')
  assert.deepEqual(parsed.errors.map((error) => error.line), [3, 4, 5, 6, 7, 8, 9])
  assert.equal(parsed.headers.length, 1)
  assert.ok(!JSON.stringify(parsed.errors).includes('secret'))
  for (const control of ['\u000B', '\u001F', '\u007F']) {
    assert.equal(parseRawHeaders(`X: ${control}`).errors.length, 1)
  }
  assert.equal(parseRawHeaders('X-Test: a\tb').headers[0].value, 'a\tb')
})

test('all token punctuation, empty values and Unicode values remain intact', () => {
  const parsed = parseRawHeaders("!#$%&'*+-.^_`|~: \nX-Note: 繁體中文")
  assert.deepEqual(parsed.errors, [])
  assert.equal(parsed.headers[0].value, '')
  assert.equal(parsed.headers[1].value, '繁體中文')
  for (const input of ['', ' \t\n', null, undefined]) {
    assert.deepEqual(parseRawHeaders(input), { headers: [], ignored: [], errors: [] })
  }
})

test('merge replaces all case-insensitive old duplicates, retains other drafts and preserves pasted duplicates', () => {
  const existing = [{ id: 'keep', name: 'X-Keep', value: 'one', enabled: false },
    { id: 'old', name: 'ACCEPT', value: 'old', enabled: true }, { id: 'duplicate', name: 'accept', value: 'older' },
    { id: 'blank', name: '', value: '' }, { id: 'draft', name: '', value: 'draft' }]
  const incoming = parseRawHeaders('accept: new\nX-Multi: first\nX-Multi: second').headers
  const before = JSON.stringify({ existing, incoming })
  const merged = combineRawHeaders(existing, incoming)
  assert.deepEqual(merged.map((row) => row.name), ['X-Keep', '', 'accept', 'X-Multi', 'X-Multi'])
  assert.equal(merged[0].enabled, false)
  assert.equal(merged[1].value, 'draft')
  assert.deepEqual(combineRawHeaders(existing, incoming, 'replace'), incoming)
  assert.equal(JSON.stringify({ existing, incoming }), before)
  assert.throws(() => combineRawHeaders(existing, incoming, 'unknown'))
})

test('hundreds of headers are retained without truncation', () => {
  const parsed = parseRawHeaders(Array.from({ length: 500 }, (_, index) => `X-${index}: ${index}:value`).join('\n'))
  assert.equal(parsed.headers.length, 500)
  assert.deepEqual(parsed.errors, [])
  assert.equal(parsed.headers.at(-1).value, '499:value')
})
