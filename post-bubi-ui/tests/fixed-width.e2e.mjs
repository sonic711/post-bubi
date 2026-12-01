import assert from 'node:assert/strict'
import { mkdir, readFile } from 'node:fs/promises'

assert.equal(process.env.UIUX_TEST_DATABASE, 'isolated', 'Use an isolated backend')
const { chromium } = await import(process.env.PLAYWRIGHT_MODULE || 'playwright')
const base = process.env.UIUX_BASE_URL || 'http://127.0.0.1:18082'
const screenshots = '/tmp/post-bubi-fixed-width-screenshots'
await mkdir(screenshots, { recursive: true })
async function api(path, value, method = 'POST') {
  const response = await fetch(`${base}/api${path}`, { method, headers: { 'Content-Type': 'application/json' },
    body: value === undefined ? undefined : JSON.stringify(value) })
  assert.ok(response.ok, `${path}: ${await response.clone().text()}`)
  return response.status === 204 ? null : response.json()
}
const browser = await chromium.launch(process.env.CHROME_EXECUTABLE ? { executablePath: process.env.CHROME_EXECUTABLE } : {})
let collection, environment, textFormat
const checks = [], errors = []
try {
  collection = await api('/collections', { name: 'Fixed Width 驗收' })
  environment = await api('/environments', { name: 'Fixed Width 環境', variables: [{ key: 'name', value: '測試零壹' }] })
  const fixture = JSON.parse(await readFile(new URL('../../post-bubi-api/src/test/resources/grpc/fixed-width-z2401.json', import.meta.url), 'utf8'))
  textFormat = await api('/grpc/text-formats', { name: 'Fixed Width 驗收 Text', description: '', fields: fixture.fields.slice(1).map(({ value, ...field }) => field) })
  const body = { payload: { charsets: 'UTF8', format: 'TEXT', data: ' '.repeat(678) } }
  const request = await api('/requests', { collectionId: collection.id, type: 'GRPC', name: '定長中文測案', payloadJson: JSON.stringify({
    requestType: 'GRPC', grpcHost: '127.0.0.1', grpcPort: '1', grpcServiceName: 'fixed.Service', grpcMethodName: 'Echo',
    grpcBody: JSON.stringify(body), grpcPlaintext: true, timeoutMillis: 1000,
    fieldRules: [{ id: 'seq', name: '序號', enabled: true, action: 'INCREMENT', color: '#AB005F', targetType: 'GRPC_PAYLOAD_DATA_RANGE', start: 8, end: 15 }],
  }) })
  await api('/requests', { collectionId: collection.id, type: 'GRPC', name: '一般 gRPC 測案', payloadJson: JSON.stringify({ requestType: 'GRPC', grpcBody: '{}' }) })
  const saved = async () => JSON.parse((await api(`/requests/${request.id}`, undefined, 'GET')).payloadJson)
  const page = await browser.newPage({ viewport: { width: 1440, height: 1000 }, reducedMotion: 'reduce' })
  page.on('pageerror', (error) => errors.push(error.message))
  page.on('dialog', (dialog) => dialog.accept())
  const select = (name) => page.getByRole('button', { name, exact: true }).click()
  const tabs = page.getByRole('tablist', { name: 'Request 分頁' })
  const search = page.getByRole('searchbox', { name: '搜尋定長欄位', exact: true })
  const setValue = async (key, value) => {
    await search.fill(key)
    await page.getByRole('textbox', { name: `定長值 ${key}`, exact: true }).fill(value)
  }
  await page.goto(base)
  await select('定長中文測案')
  await page.getByLabel('目前 Environment', { exact: true }).selectOption(String(environment.id))
  await tabs.getByRole('tab', { name: 'Settings', exact: true }).click()
  await page.getByLabel('UTF-8 定長欄位組包', { exact: true }).check()
  assert.ok(await page.getByLabel('將 payload.data 編碼為 Base64 後送出', { exact: true }).isChecked())
  assert.ok(await page.getByLabel('將 payload.data 編碼為 Base64 後送出', { exact: true }).isDisabled())
  await tabs.getByRole('tab', { name: 'Body', exact: true }).click()
  await page.getByLabel('測案 Text 格式', { exact: true }).selectOption(String(textFormat.id))
  await page.getByText('676 bytes', { exact: true }).waitFor()
  await select('從 Body 帶入定長欄位')
  await page.getByRole('alert').filter({ hasText: '實際 678 bytes' }).waitFor()
  assert.equal((await saved()).grpcFixedWidth, undefined)
  checks.push('Opt-in mode, Base64 enforcement, exact Z2401 layout and 678-byte import refusal without mutation')

  await setValue('LABEL.TXTNO', '9')
  await setValue('NAME', '{{name}}')
  await setValue('BRNO', '27')
  await setValue('COUPON', '1.25')
  await setValue('BTYPE', 'B')
  await select('預覽定長組包')
  const preview = page.getByRole('region', { name: '定長組包預覽', exact: true })
  await preview.waitFor()
  assert.match(await preview.textContent(), /676 bytes/)
  const generated = await preview.locator('.fixed-width-preview-data').textContent()
  assert.equal(Buffer.byteLength(generated), 676)
  assert.equal(Buffer.from(generated).subarray(175, 187).toString(), '測試零壹')
  assert.equal(Buffer.from(generated).subarray(269, 272).toString(), '027')
  assert.equal(Buffer.from(generated).subarray(423, 429).toString(), '012500')
  assert.equal(generated.slice(7, 15), '00000009')
  await select('關閉定長預覽')
  await setValue('NAME', '繁'.repeat(27))
  await select('預覽定長組包')
  await page.getByRole('alert').filter({ hasText: 'NAME' }).waitFor()
  await setValue('NAME', '{{name}}')
  checks.push('Server-backed preview shows exact Chinese bytes, numeric decimals and overflow; preview does not increment')

  const sending = page.waitForRequest((request) => request.url() === `${base}/api/grpc/execute`)
  const completed = page.waitForResponse((response) => response.url() === `${base}/api/grpc/execute`)
  await select('送出')
  const dispatched = (await sending).postDataJSON()
  assert.equal(dispatched.fixedWidth, null)
  assert.equal(dispatched.fieldRules[0].action, 'NONE')
  assert.equal(JSON.parse(dispatched.body).payload.data.slice(7, 15), '00000010')
  assert.equal(Buffer.byteLength(JSON.parse(dispatched.body).payload.data), 676)
  const unavailable = await (await completed).json()
  assert.ok(unavailable.code === 'GRPC_REFLECTION_FAILED' || unavailable.statusCode === 'UNAVAILABLE')
  // Deliberately unreachable local target; positive raw-byte transport lives in the Java fixture.
  const stored = await saved()
  assert.equal(stored.grpcFixedWidth.fields.find((field) => field.key === 'NAME').value, '{{name}}')
  assert.equal(stored.grpcFixedWidth.fields.find((field) => field.key === 'LABEL.TXTNO').value, '00000010')
  assert.equal(JSON.parse(stored.grpcBody).payload.data.length, 678)
  checks.push('Pre-send update/save reserves once, dispatch uses compiled snapshot and preserves unrelated templates and source Body')

  await page.reload()
  await select('定長中文測案')
  await tabs.getByRole('tab', { name: 'Body', exact: true }).click()
  await search.fill('LABEL.TXTNO')
  assert.equal(await page.getByRole('textbox', { name: '定長值 LABEL.TXTNO', exact: true }).inputValue(), '00000010')
  const start = page.waitForRequest((request) => request.url() === `${base}/api/grpc/batch-runs` && request.method() === 'POST')
  const started = page.waitForResponse((response) => response.url() === `${base}/api/grpc/batch-runs` && response.request().method() === 'POST')
  await select('gRPC 批次執行')
  await page.getByRole('dialog').getByLabel('總筆數', { exact: true }).fill('2')
  await select('開始批次')
  const batch = (await start).postDataJSON()
  assert.equal(batch.grpcRequest.fixedWidth.fields.find((field) => field.key === 'LABEL.TXTNO').value, '00000010')
  assert.equal((await saved()).grpcFixedWidth.fields.find((field) => field.key === 'LABEL.TXTNO').value, '00000012')
  const startedResponse = await started
  assert.ok(startedResponse.ok())
  const run = await startedResponse.json()
  for (let i = 0; i < 100; i++) {
    const status = await api(`/grpc/batch-runs/${run.id}`, undefined, 'GET')
    if (status.status !== 'RUNNING') break
    await new Promise((resolve) => setTimeout(resolve, 50))
  }
  checks.push('Reload and UI Batch reservation retain config snapshot; original N-item values are not overwritten')

  const snapshot = (await saved()).grpcFixedWidth
  const duplicate = await api(`/requests/${request.id}/duplicate`)
  assert.deepEqual(JSON.parse(duplicate.payloadJson).grpcFixedWidth, snapshot)
  await api(`/requests/${duplicate.id}`, undefined, 'DELETE')
  const archive = await fetch(`${base}/api/requests/${request.id}/export`)
  const form = new FormData()
  form.append('file', new Blob([await archive.arrayBuffer()]), 'fixed-width.zip')
  const imported = await fetch(`${base}/api/workspace/import?targetCollectionId=${collection.id}`, { method: 'POST', body: form })
  assert.ok(imported.ok)
  const importedId = (await imported.json()).importedRequestId
  assert.deepEqual(JSON.parse((await api(`/requests/${importedId}`, undefined, 'GET')).payloadJson).grpcFixedWidth, snapshot)
  await api(`/requests/${importedId}`, undefined, 'DELETE')
  checks.push('Request duplicate and ZIP roundtrip preserve field order, type, decimal, values, enabled state and Environment templates')

  await tabs.getByRole('tab', { name: 'Body', exact: true }).click()
  await select('一般 gRPC 測案')
  assert.equal(await search.count(), 0)
  await select('定長中文測案')
  await search.fill('')
  assert.equal(await page.getByRole('button', { name: '新增定長欄位', exact: true }).count(), 0)
  assert.equal(await page.getByRole('textbox', { name: '欄位 key 1', exact: true }).count(), 0)
  checks.push('Mode isolation; request only edits values, not immutable schema')

  for (const viewport of [{ width: 1440, height: 1000 }, { width: 768, height: 900 }, { width: 375, height: 668 }]) {
    await page.setViewportSize(viewport)
    for (const theme of ['light', 'dark']) {
      await page.evaluate((value) => { document.documentElement.dataset.theme = value }, theme)
      const scroll = page.locator('.fixed-width-scroll')
      assert.ok(await scroll.evaluate((element) => element.scrollHeight > element.clientHeight && element.scrollWidth <= element.clientWidth + 1))
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1))
      await page.getByRole('textbox', { name: '定長值 ACTNO', exact: true }).scrollIntoViewIfNeeded()
      assert.ok(await scroll.evaluate((element) => element.scrollTop > 0))
      await scroll.evaluate((element) => { element.scrollTop = 0 })
      await page.locator('.value-editor').evaluate((element) => { element.scrollTop = 0 })
      await page.screenshot({ path: `${screenshots}/fixed-${theme}-${viewport.width}.png` })
    }
  }
  assert.deepEqual(errors, [])
  checks.push('Long field list scrolls without pushing Response away across desktop/tablet/mobile Light/Dark')
  console.log(JSON.stringify({ checks, errors, screenshots }, null, 2))
} finally {
  await browser.close()
  if (collection) await api(`/collections/${collection.id}`, undefined, 'DELETE')
  if (environment) await api(`/environments/${environment.id}`, undefined, 'DELETE')
  if (textFormat) await api(`/grpc/text-formats/${textFormat.id}`, undefined, 'DELETE')
}
