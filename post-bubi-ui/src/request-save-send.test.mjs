import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import test from 'node:test'
import vm from 'node:vm'

const source = await readFile(new URL('./App.vue', import.meta.url), 'utf8')

// Exercise the actual editor workflow with API responses controlled by each test.
function editor(options = {}) {
  const calls = []
  const context = {
    saving: { value: false }, sending: { value: false },
    preparingRequest: { value: false }, batchStarting: { value: false },
    selectedCollectionId: { value: 2 }, selectedFolderId: { value: 3 },
    selectedRequestId: { value: options.requestId ?? 7 },
    requestName: { value: '測試' }, requestType: { value: options.type || 'HTTP' },
    activeResponseTab: { value: 'headers' },
    errorText: { value: '' }, cancellationText: { value: '已取消' },
    workspaceStatus: { value: '' }, savedEditorState: { value: '' },
    collections: { value: [{ id: 2, requests: [{ id: 7, sortOrder: 9 }] }] },
    payload: { body: '{{message}}', headers: [{ name: 'X-Test', value: 'saved' }] },
    fieldRuleValidationMessage: () => options.validationError || '',
    cookieValidationMessage: () => options.cookieError || '',
    readableError: (error) => error.message,
    cacheCurrentResponse: () => {},
    nextTick: async () => {},
    async prepareCurrentFieldRules() {
      if (options.prepareError) throw new Error(options.prepareError)
      if (options.onPrepare) await options.onPrepare(context)
      return { executionPayload: { ...context.payload } }
    },
    applyPreparedFieldRules() { if (options.applyPrepared) options.applyPrepared(context) },
    async apiJson(path, request) {
      calls.push({ path, ...request })
      if (options.saveError) throw new Error(options.saveError)
      if (options.onSave) await options.onSave(context)
      return { id: 11 }
    },
    async loadCollections() {},
    async sendHttpRequest(payload) { calls.push({ execute: 'HTTP', requestId: context.selectedRequestId.value, payload }); if (options.executeError) throw new Error(options.executeError) },
    async sendGrpcRequest(payload) { calls.push({ execute: 'GRPC', payload }); if (options.executeError) throw new Error(options.executeError) },
    async sendGrpcBurRequest(payload) { calls.push({ execute: 'GRPC_BUR', payload }); if (options.executeError) throw new Error(options.executeError) },
  }
  Object.defineProperty(context, 'hasUnsavedChanges', {
    get: () => ({ value: context.savedEditorState.value !== context.snapshotEditorState() }),
  })
  context.editorPayload = () => context.payload
  vm.createContext(context)
  for (const name of ['snapshotEditorState', 'saveRequest', 'sendCurrentRequest']) {
    const start = source.search(new RegExp(`^(?:async )?function ${name}\\(`, 'm'))
    assert.ok(start >= 0, `${name} must exist`)
    const remaining = source.slice(start)
    const end = remaining.slice(1).search(/^(?:async )?function \w+\(/m)
    assert.ok(end >= 0)
    vm.runInContext(remaining.slice(0, end + 1), context)
  }
  return { context, calls }
}

for (const type of ['HTTP', 'GRPC', 'GRPC_BUR']) {
  test(`${type} saves current content before execution and keeps request ordering`, async () => {
    const { context, calls } = editor({ type })
    await context.sendCurrentRequest()
    assert.equal(calls[0].method, 'PUT')
    assert.equal(calls[0].path, '/api/requests/7')
    const saved = JSON.parse(calls[0].body)
    assert.equal(saved.sortOrder, 9)
    assert.equal(JSON.parse(saved.payloadJson).body, '{{message}}')
    assert.equal(calls[1].execute, type)
    assert.equal(context.hasUnsavedChanges.value, false)
    assert.equal(context.activeResponseTab.value, 'body')
    assert.equal(context.cancellationText.value, '')
  })
}

test('new request is created in selected collection/folder before HTTP execution', async () => {
  const { context, calls } = editor({ requestId: 0 })
  await context.sendCurrentRequest()
  assert.equal(calls[0].path, '/api/requests')
  const saved = JSON.parse(calls[0].body)
  assert.equal(saved.collectionId, 2)
  assert.equal(saved.folderId, 3)
  assert.equal(calls[1].requestId, 11)
  assert.equal(context.hasUnsavedChanges.value, false)
})

test('save failures prevent execution and retain dirty input', async () => {
  const { context, calls } = editor({ saveError: 'database unavailable' })
  await context.sendCurrentRequest()
  assert.equal(calls.length, 1)
  assert.match(context.errorText.value, /database unavailable/)
  assert.equal(context.hasUnsavedChanges.value, true)
  assert.equal(context.saving.value, false)
})

test('invalid enabled field rules prevent both saving and sending', async () => {
  const { context, calls } = editor({ validationError: '欄位規則範圍不可重疊' })
  await context.sendCurrentRequest()
  assert.equal(calls.length, 0)
  assert.match(context.errorText.value, /欄位規則範圍不可重疊/)
  assert.equal(context.hasUnsavedChanges.value, true)
})

test('invalid enabled cookies prevent both saving and sending', async () => {
  const { context, calls } = editor({ cookieError: '第 2 筆 Cookie：請填寫 Cookie 名稱。' })
  await context.sendCurrentRequest()
  assert.equal(calls.length, 0)
  assert.match(context.errorText.value, /第 2 筆 Cookie/)
  assert.equal(context.hasUnsavedChanges.value, true)
})

test('missing collection and blank request name prevent saving and sending', async () => {
  for (const options of [{ noCollection: true }, { blankName: true }]) {
    const { context, calls } = editor(options)
    if (options.noCollection) context.selectedCollectionId.value = null
    if (options.blankName) context.requestName.value = '  '
    await context.sendCurrentRequest()
    assert.equal(calls.length, 0)
    assert.match(context.errorText.value, /Request 未儲存/)
  }
})

test('edits made while saving remain dirty and prevent unsaved execution', async () => {
  const { context, calls } = editor({ onSave: async (state) => { state.payload.body = 'new edit' } })
  await context.sendCurrentRequest()
  assert.equal(calls.length, 1)
  assert.equal(context.hasUnsavedChanges.value, true)
  assert.match(context.errorText.value, /內容已變更/)
})

test('repeated Send during pending save produces one save and one execution', async () => {
  let completeSave
  const pending = new Promise((resolve) => { completeSave = resolve })
  const { context, calls } = editor({ onSave: () => pending })
  const first = context.sendCurrentRequest()
  await context.sendCurrentRequest()
  await new Promise((resolve) => setImmediate(resolve))
  assert.equal(calls.length, 1)
  completeSave()
  await first
  assert.equal(calls.length, 2)
})

for (const type of ['HTTP', 'GRPC', 'GRPC_BUR']) {
  test(`${type} updates UI before saving/dispatch and keeps the reserved value on target errors`, async () => {
    const { context, calls } = editor({ type, applyPrepared: (state) => { state.payload.body = '0010' },
      onSave: async (state) => assert.equal(state.payload.body, '0010'), executeError: 'target unavailable' })
    await context.sendCurrentRequest()
    assert.equal(JSON.parse(JSON.parse(calls[0].body).payloadJson).body, '0010')
    assert.equal(context.payload.body, '0010')
    assert.match(context.errorText.value, /target unavailable/)
    assert.equal(context.preparingRequest.value, false)
  })
}

test('prepare errors do not update/save/send; repeated Send while preparing is blocked', async () => {
  const failed = editor({ prepareError: 'overflow' })
  await failed.context.sendCurrentRequest()
  assert.equal(failed.calls.length, 0)
  assert.equal(failed.context.payload.body, '{{message}}')
  let finish
  const pending = new Promise((resolve) => { finish = resolve })
  let count = 0
  const { context, calls } = editor({ onPrepare: async () => { count++; await pending } })
  const send = context.sendCurrentRequest()
  await context.sendCurrentRequest()
  assert.equal(count, 1)
  assert.equal(calls.length, 0)
  finish()
  await send
  assert.equal(calls.length, 2)
})

test('failed saving after reserving a new value prevents dispatch and keeps the new UI value dirty', async () => {
  const { context, calls } = editor({ applyPrepared: (state) => { state.payload.body = '0010' }, saveError: 'database unavailable' })
  await context.sendCurrentRequest()
  assert.equal(calls.length, 1)
  assert.equal(context.payload.body, '0010')
  assert.equal(context.hasUnsavedChanges.value, true)
})
