import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { mkdir, readFile } from 'node:fs/promises'

assert.equal(process.env.UIUX_TEST_DATABASE, 'isolated', 'Use an isolated backend')
const { chromium } = await import(process.env.PLAYWRIGHT_MODULE || 'playwright')
const base = process.env.UIUX_BASE_URL || 'http://127.0.0.1:18082'
const artifacts = '/tmp/post-bubi-format-sharing'
await mkdir(artifacts, { recursive: true })
async function api(path, value, method = 'POST') {
  const response = await fetch(`${base}/api${path}`, { method, headers: { 'Content-Type': 'application/json' }, body: value === undefined ? undefined : JSON.stringify(value) })
  assert.ok(response.ok, `${path}: ${await response.clone().text()}`)
  return response.status === 204 ? null : response.json()
}
const browser = await chromium.launch(process.env.CHROME_EXECUTABLE ? { executablePath: process.env.CHROME_EXECUTABLE } : {})
const checks = [], errors = [], created = []
let collection
try {
  const fixture = JSON.parse(await readFile(new URL('../../post-bubi-api/src/test/resources/grpc/fixed-width-z2401.json', import.meta.url), 'utf8'))
  const source = await api('/grpc/text-formats', { name: '電文格式分享驗收', description: '分享用格式', fields: fixture.fields.slice(1).map(({ value, ...field }) => field) })
  created.push(source.id)
  const label = await api('/grpc/fixed-width/label', undefined, 'GET')
  const fixedWidth = { enabled: true, layout: 'FSAP_LABEL_TEXT_V1', name: source.name, textFormatId: source.id, textFormatVersion: source.version,
    fields: [...label.fields, ...source.fields.map((field) => ({ ...field, value: field.key === 'NAME' ? '測試零壹' : '' }))] }
  collection = await api('/collections', { name: '電文格式分享測案' })
  const request = await api('/requests', { collectionId: collection.id, name: '分享來源測案', type: 'GRPC', payloadJson: JSON.stringify({ requestType: 'GRPC', grpcHost: '127.0.0.1', grpcPort: '1', grpcEncodePayloadDataBase64: true,
    grpcBody: '{"payload":{"charsets":"UTF8","format":"TEXT","data":""}}', grpcFixedWidth: fixedWidth }) })
  const page = await browser.newPage({ viewport: { width: 1440, height: 1000 }, reducedMotion: 'reduce' })
  let accept = true, imports = 0
  page.on('pageerror', (error) => errors.push(error.message))
  page.on('dialog', (dialog) => accept ? dialog.accept() : dialog.dismiss())
  page.on('request', (request) => { if (request.url() === `${base}/api/grpc/text-formats/import` && request.method() === 'POST') imports++ })
  const button = (name) => page.getByRole('button', { name, exact: true })
  const input = page.locator('input[aria-label="匯入 Text 格式檔案"]')
  const description = page.getByRole('textbox', { name: 'Text 格式說明', exact: true })
  const name = page.getByRole('textbox', { name: 'Text 格式名稱', exact: true })
  await page.goto(base)
  await button('分享來源測案').click()
  await button('電文格式').click()
  await page.getByRole('textbox', { name: '格式 key 1', exact: true }).waitFor()
  assert.equal(await button('組包格式').count(), 0)
  assert.ok(await button('匯入 Text 格式').isEnabled())
  assert.ok(await button('匯出 Text 格式').isEnabled())
  await description.fill('未儲存修改')
  assert.ok(await button('匯出 Text 格式').isDisabled())
  await button('還原格式編輯').click()
  checks.push('Renamed navigation and import/export icons; unsaved edits disable export instead of silently exporting stale schema')

  const downloaded = page.waitForEvent('download')
  await button('匯出 Text 格式').click()
  const download = await downloaded
  assert.equal(download.suggestedFilename(), `post-bubi-text-format-${source.id}.zip`)
  const path = `${artifacts}/text-format.zip`
  await download.saveAs(path)
  const archive = JSON.parse(execFileSync('unzip', ['-p', path, 'text-format.json'], { encoding: 'utf8' }))
  assert.equal(archive.archiveType, 'TEXT_FORMAT')
  assert.equal(archive.schemaVersion, 1)
  assert.deepEqual(archive.format.fields, source.fields)
  assert.deepEqual(Object.keys(archive.format).sort(), ['description', 'fields', 'name'])
  assert.ok(archive.format.fields.every((field) => !Object.hasOwn(field, 'value') && !field.key.startsWith('LABEL.')))
  checks.push('Actual browser ZIP download contains only portable ordered Text schema, no Label, values or source identifiers')

  await description.fill('保留草稿')
  accept = false
  const chooser = page.waitForEvent('filechooser')
  await button('匯入 Text 格式').click()
  await (await chooser).setFiles(path)
  assert.equal(await description.inputValue(), '保留草稿')
  assert.equal(imports, 0)
  assert.equal((await api('/grpc/text-formats', undefined, 'GET')).length, 1)
  checks.push('File picker import respects cancelled discard confirmation and preserves draft without posting')

  accept = true
  const importZip = async () => {
    const completed = page.waitForResponse((response) => response.url() === `${base}/api/grpc/text-formats/import` && response.request().method() === 'POST')
    await input.setInputFiles(path)
    const response = await completed
    assert.equal(response.status(), 201)
    const result = await response.json(); created.push(result.id)
    await page.getByRole('status').filter({ hasText: `Text 格式已匯入：${result.name}` }).waitFor()
    return result
  }
  const first = await importZip(), second = await importZip()
  assert.equal(first.name, `${source.name} 匯入 1`)
  assert.equal(second.name, `${source.name} 匯入 2`)
  assert.notEqual(first.id, source.id)
  assert.notEqual(first.id, second.id)
  assert.deepEqual(second.fields, source.fields)
  assert.equal(await name.inputValue(), second.name)
  await page.reload()
  await button(`${second.name} 38 欄`).click()
  assert.equal(await name.inputValue(), second.name)
  checks.push('Same ZIP can be repeatedly imported as independently persisted renamed copies, with automatic selection and reload')

  await description.fill('錯誤時也保留')
  await input.setInputFiles({ name: 'bad.zip', mimeType: 'application/zip', buffer: Buffer.from('not zip') })
  await page.getByRole('alert').filter({ hasText: 'TEXT_FORMAT_IMPORT_' }).waitFor()
  assert.equal(await description.inputValue(), '錯誤時也保留')
  assert.equal(await name.inputValue(), second.name)
  const posted = imports
  await input.setInputFiles({ name: 'large.zip', mimeType: 'application/zip', buffer: Buffer.alloc(2 * 1024 * 1024 + 1) })
  await page.getByRole('alert').filter({ hasText: '2 MiB' }).waitFor()
  assert.equal(imports, posted)
  assert.equal((await api('/grpc/text-formats', undefined, 'GET')).length, 3)
  checks.push('Malformed ZIP keeps selected draft; oversized file is rejected before upload and failed imports create no records')

  assert.equal((await api(`/requests/${request.id}`, undefined, 'GET')).payloadJson, request.payloadJson)
  await button('工作台').click()
  await button('分享來源測案').click()
  await page.getByRole('tablist', { name: 'Request 分頁' }).getByRole('tab', { name: 'Body', exact: true }).click()
  assert.equal(await page.getByLabel('測案 Text 格式', { exact: true }).inputValue(), String(source.id))
  await page.getByLabel('測案 Text 格式', { exact: true }).selectOption(String(second.id))
  assert.equal(await page.getByRole('textbox', { name: '定長值 NAME', exact: true }).inputValue(), '測試零壹')
  assert.equal((await api(`/requests/${request.id}`, undefined, 'GET')).payloadJson, request.payloadJson)
  checks.push('Import never modifies Request snapshot; imported format becomes selectable and compatible values survive explicit selection')

  await button('電文格式').click()
  await page.getByRole('textbox', { name: '格式 key 1', exact: true }).waitFor()
  for (const viewport of [{ width: 1440, height: 1000 }, { width: 768, height: 900 }, { width: 375, height: 668 }]) {
    await page.setViewportSize(viewport)
    for (const theme of ['light', 'dark']) {
      await page.evaluate((value) => { document.documentElement.dataset.theme = value }, theme)
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1))
      const actions = page.locator('.format-design-actions')
      const header = page.locator('.format-design-header')
      assert.ok(await actions.evaluate((node) => node.scrollWidth <= node.clientWidth + 1))
      assert.ok(await header.evaluate((node) => node.scrollWidth <= node.clientWidth + 1))
      await page.screenshot({ path: `${artifacts}/sharing-${theme}-${viewport.width}.png` })
    }
  }
  assert.deepEqual(errors, [])
  checks.push('Added toolbar controls fit desktop/tablet/mobile Light/Dark without horizontal overflow or browser errors')
  console.log(JSON.stringify({ checks, errors, artifacts }, null, 2))
} finally {
  await browser.close()
  if (collection) await api(`/collections/${collection.id}`, undefined, 'DELETE')
  for (const id of created) await api(`/grpc/text-formats/${id}`, undefined, 'DELETE')
}
