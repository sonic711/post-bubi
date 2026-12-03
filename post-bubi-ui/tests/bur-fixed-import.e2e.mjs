import assert from 'node:assert/strict'
import { mkdir } from 'node:fs/promises'
assert.equal(process.env.UIUX_TEST_DATABASE, 'isolated', 'Use an isolated backend')
const { chromium } = await import(process.env.PLAYWRIGHT_MODULE || 'playwright')
const base = process.env.UIUX_BASE_URL || 'http://127.0.0.1:18082'
const screenshots = '/tmp/post-bubi-bur-import-screenshots'
await mkdir(screenshots, { recursive: true })
async function api(path, body, method = 'POST') {
  const response = await fetch(`${base}/api${path}`, { method, headers: { 'Content-Type': 'application/json' }, body: body === undefined ? undefined : JSON.stringify(body) })
  assert.ok(response.ok, `${path}: ${await response.clone().text()}`)
  return response.status === 204 ? null : response.json()
}
const browser = await chromium.launch(process.env.CHROME_EXECUTABLE ? { executablePath: process.env.CHROME_EXECUTABLE } : {})
let collection, format
try {
  format = await api('/grpc/text-formats', { name: 'BUR 來源驗收', fields: [{ key: 'NAME', label: '名稱', type: 'CHAR', length: 10, decimal: 0 }] })
  collection = await api('/collections', { name: 'BUR 來源驗收' })
  const body = { payload: { charsets: 'UTF8', format: 'TEXT', data: '0'.repeat(168) + '測試戶名' } }
  const request = await api('/requests', { collectionId: collection.id, name: 'BUR 來源測案', type: 'GRPC', payloadJson: JSON.stringify({ requestType: 'GRPC', grpcHost: '127.0.0.1', grpcPort: '1', grpcBody: JSON.stringify(body), grpcEncodePayloadDataBase64: true, grpcFixedWidth: { enabled: true, name: '', fields: [] } }) })
  const page = await browser.newPage({ viewport: { width: 1440, height: 1000 }, reducedMotion: 'reduce' })
  const errors = []
  page.on('pageerror', (error) => errors.push(error.message))
  page.on('dialog', (dialog) => dialog.accept())
  const button = (name) => page.getByRole('button', { name, exact: true })
  await page.goto(base)
  await button('BUR 來源測案').click()
  await page.getByRole('tablist', { name: 'Request 分頁' }).getByRole('tab', { name: 'Body', exact: true }).click()
  await page.getByLabel('測案 Text 格式', { exact: true }).selectOption(String(format.id))
  const select = page.getByLabel('Body 帶入來源編碼', { exact: true })
  assert.equal(await select.inputValue(), 'UTF8')
  await button('從 Body 帶入定長欄位').click()
  await page.getByRole('alert').filter({ hasText: '預期 178 bytes，實際 180 bytes' }).waitFor()
  assert.equal(await page.getByRole('textbox', { name: '定長值 NAME', exact: true }).inputValue(), '')
  await select.selectOption('BUR')
  const response = page.waitForResponse((item) => item.url().endsWith('/api/grpc/fixed-width/import-body?sourceEncoding=BUR'))
  await button('從 Body 帶入定長欄位').click()
  assert.ok((await response).ok())
  assert.equal(await page.getByRole('textbox', { name: '定長值 NAME', exact: true }).inputValue(), '測試戶名')
  assert.equal(JSON.parse((await api(`/requests/${request.id}`, undefined, 'GET')).payloadJson).grpcFixedWidth.fields.length, 0)
  await button('預覽定長組包').click()
  await page.getByRole('alert').filter({ hasText: 'NAME' }).waitFor()
  for (const viewport of [{ width: 1440, height: 1000 }, { width: 375, height: 668 }]) {
    await page.setViewportSize(viewport)
    for (const theme of ['light', 'dark']) {
      await page.evaluate((value) => { document.documentElement.dataset.theme = value }, theme)
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1))
      await page.locator('.value-editor').evaluate((element) => { element.scrollTop = 0 })
      await page.screenshot({ path: `${screenshots}/${theme}-${viewport.width}.png` })
    }
  }
  assert.deepEqual(errors, [])
  console.log(JSON.stringify({ checks: ['UTF-8 default and failure preserve draft', 'BUR selection imports exact source bytes and leaves persisted Request unchanged', 'UTF-8 preview rejects oversized imported field', 'desktop/mobile Light/Dark'], screenshots }))
} finally {
  await browser.close()
  if (collection) await api(`/collections/${collection.id}`, undefined, 'DELETE')
  if (format) await api(`/grpc/text-formats/${format.id}`, undefined, 'DELETE')
}
