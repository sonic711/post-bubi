import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { mkdir } from 'node:fs/promises'
import { execFile } from 'node:child_process'
import { promisify } from 'node:util'

assert.equal(process.env.UIUX_TEST_DATABASE, 'isolated', 'Use an isolated backend')
const { chromium } = await import(process.env.PLAYWRIGHT_MODULE || 'playwright')
const base = process.env.UIUX_BASE_URL || 'http://127.0.0.1:18082'
const output = '/tmp/post-bubi-raw-headers-screenshots'
await mkdir(output, { recursive: true })
const received = []
const receiver = createServer(async (request, response) => {
  for await (const chunk of request) { /* consume the request body */ }
  received.push({ headers: request.headers, raw: request.rawHeaders })
  response.setHeader('Content-Type', 'application/json')
  response.end(JSON.stringify({ accepted: true }))
})
await new Promise((resolve) => receiver.listen(0, '127.0.0.1', resolve))
async function api(path, data, method = 'POST') {
  const response = await fetch(`${base}/api${path}`, { method, headers: { 'Content-Type': 'application/json' },
    body: data === undefined ? undefined : JSON.stringify(data) })
  assert.ok(response.ok, `${path}: ${await response.clone().text()}`)
  return response.status === 204 ? null : response.json()
}
const browser = await chromium.launch(process.env.CHROME_EXECUTABLE ? { executablePath: process.env.CHROME_EXECUTABLE } : {})
let collection, environment
const errors = [], checks = []
try {
  collection = await api('/collections', { name: 'Raw Headers 驗收' })
  environment = await api('/environments', { name: 'Raw Headers 變數', variables: [{ key: 'headerValue', value: 'resolved:value' }] })
  const request = await api('/requests', { collectionId: collection.id, type: 'HTTP', name: 'Raw Headers 測案',
    payloadJson: JSON.stringify({ requestType: 'HTTP', method: 'POST', url: `http://127.0.0.1:${receiver.address().port}/verify`,
      bodyType: 'json', body: '{"test":true}', headers: [
        { name: 'X-Keep', value: 'keep', enabled: true }, { name: 'ACCEPT', value: 'old', enabled: true },
        { name: 'X-Disabled', value: 'do-not-send', enabled: false },
      ] }) })
  const saved = async () => JSON.parse((await api(`/requests/${request.id}`, undefined, 'GET')).payloadJson)
  const page = await browser.newPage({ viewport: { width: 1440, height: 1000 } })
  await page.emulateMedia({ reducedMotion: 'reduce' })
  page.on('pageerror', (error) => errors.push(error.message))
  page.on('dialog', (dialog) => dialog.accept())
  await page.context().grantPermissions(['clipboard-read', 'clipboard-write'], { origin: base })
  await page.goto(base)
  await page.getByRole('button', { name: 'Raw Headers 測案', exact: true }).click()
  await page.getByLabel('目前 Environment', { exact: true }).selectOption(String(environment.id))
  const headersTab = () => page.getByRole('tablist', { name: 'Request 分頁' }).getByRole('tab', { name: /^Headers(?: \d+)?$/ }).click()
  await headersTab()
  await page.getByRole('button', { name: '收合 Headers', exact: true }).click()
  const trigger = page.getByRole('button', { name: '匯入 Raw Headers', exact: true })
  await trigger.click()
  const dialog = page.getByRole('dialog')
  const input = page.getByLabel('Raw Headers', { exact: true })
  await input.waitFor()
  assert.equal(await input.evaluate((element) => document.activeElement === element), true)
  await input.fill('X-Good: yes\nbad-secret-line\nX-Invalid: \u0000')
  assert.match(await dialog.getByRole('alert').textContent(), /第 2 列/)
  assert.equal(await dialog.getByRole('button', { name: '匯入 1 筆', exact: true }).isDisabled(), true)
  assert.ok(!JSON.stringify(await saved()).includes('X-Good'))
  await dialog.press('Escape')
  assert.equal(await trigger.evaluate((element) => document.activeElement === element), true)
  await trigger.click()
  assert.equal(await input.inputValue(), '')
  checks.push('Collapsed Headers entry, autofocus, invalid-line blocking, no partial save, Escape and draft clearing')

  const raw = ['POST /not-the-current-url HTTP/1.1', ':method: POST', ':scheme: http', ':authority: old.example', ':path: /old',
    'Host: old.example', 'Content-Length: 99999', 'Accept-Encoding: br, zstd',
    'Accept: application/json', 'Cookie: sid=a=b; token=c:d', 'Authorization: Bearer example-only-token',
    'X-Multi: first', 'X-Multi: second', 'X-Blank:', 'X-Env: {{headerValue}}'].join('\r\n')
  await page.evaluate((text) => navigator.clipboard.writeText(text), raw)
  await input.focus()
  await input.press('ControlOrMeta+V')
  await dialog.getByText('有效 7', { exact: true }).waitFor()
  assert.ok((await dialog.locator('.raw-headers-counts').textContent()).includes('略過 8'))
  await dialog.locator('.raw-headers-skipped summary').click()
  assert.match(await dialog.locator('.raw-headers-skipped').textContent(), /Content-Length/)
  await dialog.getByRole('button', { name: '匯入 7 筆', exact: true }).click()
  const rows = page.locator('.key-value-row')
  assert.equal(await rows.count(), 9)
  assert.deepEqual(await rows.getByLabel('Header key', { exact: true }).evaluateAll((elements) => elements.map((element) => element.value)),
    ['X-Keep', 'X-Disabled', 'Accept', 'Cookie', 'Authorization', 'X-Multi', 'X-Multi', 'X-Blank', 'X-Env'])
  assert.equal(await rows.nth(1).getByLabel('啟用 Header', { exact: true }).isChecked(), false)
  assert.equal(await page.getByLabel('未儲存變更', { exact: true }).count(), 1)
  assert.equal((await saved()).headers.length, 3)
  assert.ok(!(await page.evaluate(() => JSON.stringify(localStorage))).includes('example-only-token'))
  checks.push('Native browser paste, preview/skips, case-insensitive merge, duplicate/empty values, disabled row and unsaved state')

  await rows.nth(2).getByLabel('拖曳排序 Header', { exact: true }).dragTo(rows.first())
  assert.equal(await rows.first().getByLabel('Header key', { exact: true }).inputValue(), 'Accept')
  await page.getByRole('button', { name: '送出', exact: true }).click()
  await page.locator('.response-summary.ok').waitFor()
  const assertReceived = (item) => {
    assert.equal(item.headers.cookie, 'sid=a=b; token=c:d')
    assert.equal(item.headers.authorization, 'Bearer example-only-token')
    assert.equal(item.headers['x-env'], 'resolved:value')
    assert.equal(item.headers['x-blank'], '')
    assert.equal(item.headers['x-disabled'], undefined)
    const pairs = []
    for (let index = 0; index < item.raw.length; index += 2) {
      if (item.raw[index].toLowerCase() === 'x-multi') pairs.push(item.raw[index + 1])
    }
    assert.deepEqual(pairs, ['first', 'second'])
    assert.ok(item.raw.findIndex((value) => value === 'Accept') < item.raw.findIndex((value) => value === 'X-Keep'))
    assert.notEqual(item.headers.host, 'old.example')
    assert.notEqual(item.headers['content-length'], '99999')
  }
  assert.equal(received.length, 1)
  assertReceived(received[0])
  const stored = await saved()
  assert.equal(stored.headers.length, 9)
  assert.equal(stored.headers.find((header) => header.name === 'X-Env').value, '{{headerValue}}')
  await page.reload()
  await page.getByRole('button', { name: 'Raw Headers 測案', exact: true }).click()
  await headersTab()
  assert.equal(await rows.first().getByLabel('Header key', { exact: true }).inputValue(), 'Accept')
  checks.push('Drag sorting, autosave/reload and actual HTTP transmission preserve duplicates, Cookie, Bearer and Environment')

  await page.getByRole('button', { name: '產生 cURL', exact: true }).click()
  await page.getByLabel('套用目前 Environment', { exact: true }).check()
  await promisify(execFile)('bash', ['-c', await page.locator('.curl-command-output').textContent()])
  assertReceived(received.at(-1))
  await dialog.press('Escape')
  await page.getByRole('button', { name: 'HTTP 批次執行', exact: true }).click()
  await dialog.getByLabel('總筆數', { exact: true }).fill('2')
  await dialog.getByRole('button', { name: '開始批次', exact: true }).click()
  await page.locator('.batch-results-head .batch-status-completed').waitFor()
  assert.equal(received.length, 4)
  received.slice(-2).forEach(assertReceived)
  checks.push('Actual UI-generated Bash cURL and two-item Batch use the same imported Header values/order')

  const archive = await fetch(`${base}/api/requests/${request.id}/export`)
  const form = new FormData()
  form.append('file', new Blob([await archive.arrayBuffer()]), 'raw-headers.zip')
  const imported = await fetch(`${base}/api/workspace/import?targetCollectionId=${collection.id}`, { method: 'POST', body: form })
  assert.ok(imported.ok)
  const result = await imported.json()
  assert.deepEqual(JSON.parse((await api(`/requests/${result.importedRequestId}`, undefined, 'GET')).payloadJson).headers, stored.headers)
  checks.push('Request ZIP roundtrip preserves all imported rows, duplicate order, templates and enabled flags')

  await trigger.click()
  await input.fill('X-Replaced: yes')
  await dialog.getByRole('radio', { name: '取代全部', exact: true }).check()
  assert.match(await dialog.locator('.raw-headers-replace-warning').textContent(), /9/)
  await dialog.getByRole('button', { name: '取消', exact: true }).click()
  assert.equal(await rows.count(), 9)
  await trigger.click()
  await input.fill('X-Replaced: yes')
  const box = await input.boundingBox()
  await page.mouse.move(box.x + 20, box.y + 20)
  await page.mouse.down()
  await page.mouse.move(5, 5)
  await page.mouse.up()
  assert.equal(await dialog.count(), 1)
  await page.mouse.click(5, 5)
  assert.equal(await dialog.count(), 0)
  assert.equal(await rows.count(), 9)
  await trigger.click()
  await input.fill('X-Replaced: yes')
  await dialog.getByRole('radio', { name: '取代全部', exact: true }).check()
  await dialog.getByRole('button', { name: '取代全部 1 筆', exact: true }).click()
  assert.equal(await rows.count(), 1)
  assert.equal(await rows.first().getByLabel('Header key', { exact: true }).inputValue(), 'X-Replaced')
  assert.equal((await saved()).headers.length, 9)
  checks.push('Replace-all is explicit and unsaved; cancel/drag-release/backdrop do not change existing rows')

  await trigger.click()
  await input.fill(Array.from({ length: 120 }, (_, index) => `X-Long-${index}: ${'long-value:'.repeat(15)}`).join('\n'))
  for (const viewport of [{ width: 1440, height: 1000 }, { width: 390, height: 844 }, { width: 375, height: 568 }]) {
    await page.setViewportSize(viewport)
    for (const theme of ['Light', 'Dark']) {
      await page.evaluate((value) => { document.documentElement.dataset.theme = value.toLowerCase() }, theme)
      assert.ok(await dialog.evaluate((element) => element.scrollWidth <= element.clientWidth + 1))
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1))
      const footer = dialog.getByRole('button', { name: '匯入 120 筆', exact: true })
      const footerBox = await footer.boundingBox()
      assert.ok(footerBox.y >= 0 && footerBox.y + footerBox.height <= viewport.height)
      await page.screenshot({ path: `${output}/raw-${theme.toLowerCase()}-${viewport.width}.png` })
    }
  }
  await dialog.press('Escape')
  assert.deepEqual(errors, [])
  checks.push('Long input/preview stays inside desktop/mobile Light/Dark dialog with reachable footer and no horizontal overflow')
  console.log(JSON.stringify({ checks, errors, screenshots: output }, null, 2))
} finally {
  await browser.close()
  await new Promise((resolve) => receiver.close(resolve))
  if (collection) await api(`/collections/${collection.id}`, undefined, 'DELETE')
  if (environment) await api(`/environments/${environment.id}`, undefined, 'DELETE')
}
