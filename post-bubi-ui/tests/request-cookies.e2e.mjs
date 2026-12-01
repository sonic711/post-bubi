import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { mkdir } from 'node:fs/promises'
import { execFile } from 'node:child_process'
import { promisify } from 'node:util'

assert.equal(process.env.UIUX_TEST_DATABASE, 'isolated', 'Use an isolated backend')
const { chromium } = await import(process.env.PLAYWRIGHT_MODULE || 'playwright')
const base = process.env.UIUX_BASE_URL || 'http://127.0.0.1:18082'
const output = '/tmp/post-bubi-request-cookies-screenshots'
await mkdir(output, { recursive: true })
const hits = []
const listen = async (handler) => {
  const server = createServer(handler)
  await new Promise((resolve, reject) => server.once('error', reject).listen(0, '127.0.0.1', resolve))
  return server
}
function record(request) {
  hits.push({ path: request.url, value: request.headers.cookie,
    count: request.rawHeaders.filter((_, index) => index % 2 === 0 && request.rawHeaders[index].toLowerCase() === 'cookie').length })
}
const other = await listen((request, response) => { record(request); response.end('other') })
const receiver = await listen((request, response) => {
  record(request)
  if (request.url === '/same' || request.url === '/cross') {
    response.writeHead(302, { Location: request.url === '/same' ? '/echo' : `http://127.0.0.1:${other.address().port}/outside` })
  } else {
    response.setHeader('Content-Type', 'application/json')
  }
  response.end('{"ok":true}')
})
const target = `http://127.0.0.1:${receiver.address().port}`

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
  collection = await api('/collections', { name: 'Cookies 驗收' })
  environment = await api('/environments', { name: 'Cookies 驗收', variables: [{ key: 'sessionId', value: 'test=a=b' }] })
  const create = (name, type, payload) => api('/requests', { collectionId: collection.id, type, name,
    payloadJson: JSON.stringify({ requestType: type, method: 'GET', url: `${target}/echo`, bodyType: 'none', ...payload }) })
  const manual = [{ name: 'cOoKiE', value: 'legacy=manual', enabled: true }]
  const request = await create('專屬 Cookies 測案', 'HTTP', { followRedirects: true, headers: manual })
  await create('既有 Cookie 測案', 'HTTP', { headers: manual })
  await create('gRPC 不顯示 Cookies', 'GRPC', {})
  await create('長 Cookies 清單', 'HTTP', { cookies: Array.from({ length: 35 }, (_, index) => ({
    name: `long_session_cookie_${index + 1}`, value: `masked${'long'.repeat(22)}`, enabled: index % 2 === 0,
  })) })
  const saved = async (id = request.id) => JSON.parse((await api(`/requests/${id}`, undefined, 'GET')).payloadJson)
  const page = await browser.newPage({ viewport: { width: 1440, height: 1000 }, reducedMotion: 'reduce' })
  page.on('pageerror', (error) => errors.push(error.message))
  page.on('dialog', (dialog) => dialog.accept())
  const select = async (name) => page.getByRole('button', { name, exact: true }).click()
  const requestTabs = page.getByRole('tablist', { name: 'Request 分頁' })
  const cookiesTab = requestTabs.getByRole('tab', { name: /^Cookies(?: \d+)?$/ })
  const headersTab = requestTabs.getByRole('tab', { name: /^Headers(?: \d+)?$/ })
  const enabled = (index) => page.getByLabel(`啟用 Cookie ${index}`, { exact: true })
  const name = (index) => page.getByLabel(`Cookie 名稱 ${index}`, { exact: true })
  const value = (index) => page.getByLabel(`Cookie 值 ${index}`, { exact: true })
  const reveal = page.getByRole('button', { name: '顯示 Cookie 值', exact: true })
  const add = async (index, key, content) => {
    await select('新增 Cookie')
    assert.ok(await name(index).evaluate((input) => input === document.activeElement))
    await name(index).fill(key)
    await value(index).fill(content)
  }
  const send = async () => {
    const response = page.waitForResponse((response) => response.url() === `${base}/api/http/execute`)
    await select('送出')
    assert.ok((await response).ok())
    await page.locator('.response-summary.ok').waitFor()
  }
  const expected = 'sid=test=a=b; empty='

  await page.goto(base)
  await select('專屬 Cookies 測案')
  await page.getByLabel('目前 Environment', { exact: true }).selectOption(String(environment.id))
  await cookiesTab.click()
  await page.getByText('尚未設定 Cookie').waitFor()
  await add(1, 'sid', '{{sessionId}}')
  await add(2, 'empty', '')
  await add(3, 'ignored', '{{undefinedSecret}}')
  await enabled(3).uncheck()
  assert.equal(await value(1).getAttribute('type'), 'password')
  await reveal.click()
  assert.equal(await value(1).getAttribute('type'), 'text')
  await headersTab.click()
  await page.getByText('Cookie header 以 Cookies 分頁為準。').waitFor()
  assert.equal(await page.getByLabel('Header value', { exact: true }).inputValue(), 'legacy=manual')
  await cookiesTab.click()
  assert.equal(await value(1).getAttribute('type'), 'password')
  assert.equal(await page.getByLabel('未儲存變更', { exact: true }).count(), 1)
  await add(4, '', 'secret;unexpected=1')
  await page.getByText('請填寫 Cookie 名稱。', { exact: true }).waitFor()
  await name(4).fill('malformed')
  await page.getByText(/Cookie 值含有不允許/).waitFor()
  await select('送出')
  await page.getByText(/Request 未儲存，無法送出/).waitFor()
  assert.equal(hits.length, 0)
  assert.equal((await saved()).cookies, undefined)
  await select('刪除 Cookie 4')
  checks.push('HTTP editor add, disable, delete, focus, masking and inline validation / unsaved handling')

  await send()
  assert.deepEqual(hits.at(-1), { path: '/echo', value: expected, count: 1 })
  const snapshot = await saved()
  assert.deepEqual(snapshot.headers, manual)
  assert.deepEqual(snapshot.cookies, [{ name: 'sid', value: '{{sessionId}}', enabled: true },
    { name: 'empty', value: '', enabled: true }, { name: 'ignored', value: '{{undefinedSecret}}', enabled: false }])
  await page.reload()
  await select('專屬 Cookies 測案')
  await cookiesTab.click()
  assert.equal(await value(1).inputValue(), '{{sessionId}}')
  assert.equal(await enabled(3).isChecked(), false)
  checks.push('Actual HTTP and autosave / reload: environment resolution, header priority, disabled rows, empty value')

  await select('產生 cURL')
  const curl = page.locator('.curl-command-output')
  assert.match(await curl.textContent(), /sid=\{\{sessionId\}\}; empty=/)
  await page.getByLabel('套用目前 Environment', { exact: true }).check()
  await promisify(execFile)('bash', ['-c', await curl.textContent()])
  assert.deepEqual(hits.at(-1), { path: '/echo', value: expected, count: 1 })
  await page.getByRole('dialog').press('Escape')
  await select('HTTP 批次執行')
  await page.getByRole('dialog').getByLabel('總筆數', { exact: true }).fill('2')
  const beforeBatch = hits.length
  await select('開始批次')
  await page.locator('.batch-results-head .batch-status-completed').waitFor()
  assert.deepEqual(hits.slice(beforeBatch).map((hit) => hit.value), [expected, expected])
  checks.push('Actual Bash cURL and two-item Batch deliver identical cookies')

  const duplicate = await api(`/requests/${request.id}/duplicate`)
  assert.deepEqual((await saved(duplicate.id)).cookies, snapshot.cookies)
  await api(`/requests/${duplicate.id}`, undefined, 'DELETE')
  const archive = await fetch(`${base}/api/requests/${request.id}/export`)
  assert.ok(archive.ok)
  const form = new FormData()
  form.append('file', new Blob([await archive.arrayBuffer()]), 'cookies.zip')
  const imported = await fetch(`${base}/api/workspace/import?targetCollectionId=${collection.id}`, { method: 'POST', body: form })
  assert.ok(imported.ok)
  const importedId = (await imported.json()).importedRequestId
  assert.deepEqual((await saved(importedId)).cookies, snapshot.cookies)
  await api(`/requests/${importedId}`, undefined, 'DELETE')
  checks.push('Duplicate and ZIP roundtrip preserve template, empty value, order, and disabled state')

  const url = page.getByRole('textbox', { name: 'URL', exact: true })
  for (const [redirect, destination, cookie] of [['/same', '/echo', expected], ['/cross', '/outside', undefined]]) {
    await url.fill(`${target}${redirect}`)
    await send()
    assert.deepEqual(hits.slice(-2).map(({ path, value }) => [path, value]), [[redirect, expected], [destination, cookie]])
    await select('產生 cURL')
    await page.getByLabel('套用目前 Environment', { exact: true }).check()
    await promisify(execFile)('bash', ['-c', await curl.textContent()])
    assert.deepEqual(hits.slice(-2).map(({ path, value }) => [path, value]), [[redirect, expected], [destination, cookie]])
    await page.getByRole('dialog').press('Escape')
  }
  checks.push('Same-origin redirect keeps Cookie and cross-origin redirect strips it in HTTP and Bash cURL')

  await cookiesTab.click()
  await reveal.click()
  await select('gRPC 不顯示 Cookies')
  assert.equal(await cookiesTab.count(), 0)
  await select('既有 Cookie 測案')
  await cookiesTab.click()
  await page.getByText('尚未設定 Cookie').waitFor()
  await send()
  assert.deepEqual(hits.at(-1), { path: '/echo', value: 'legacy=manual', count: 1 })
  await select('專屬 Cookies 測案')
  await cookiesTab.click()
  assert.equal(await value(1).getAttribute('type'), 'password')
  checks.push('Switching requests isolates cookie settings, hides non-HTTP tab and remasks values; legacy header still works')

  await select('長 Cookies 清單')
  await cookiesTab.click()
  for (const viewport of [{ width: 1440, height: 1000 }, { width: 375, height: 668 }]) {
    await page.setViewportSize(viewport)
    for (const theme of ['light', 'dark']) {
      await page.evaluate((value) => { document.documentElement.dataset.theme = value }, theme)
      const list = page.locator('.cookie-scroll')
      assert.ok(await list.evaluate((element) => element.scrollWidth <= element.clientWidth + 1 && element.scrollHeight > element.clientHeight))
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1))
      await name(35).scrollIntoViewIfNeeded()
      assert.ok(await list.evaluate((element) => element.scrollTop > 0))
      await list.evaluate((element) => { element.scrollTop = 0 })
      await page.screenshot({ path: `${output}/cookies-${theme}-${viewport.width}.png` })
    }
  }
  assert.deepEqual(errors, [])
  checks.push('Long cookie list scrolls independently in desktop and narrow layouts, Light and Dark')
  console.log(JSON.stringify({ checks, errors, screenshots: output }, null, 2))
} finally {
  await browser.close()
  await new Promise((resolve) => receiver.close(resolve))
  await new Promise((resolve) => other.close(resolve))
  if (collection) await api(`/collections/${collection.id}`, undefined, 'DELETE')
  if (environment) await api(`/environments/${environment.id}`, undefined, 'DELETE')
}
