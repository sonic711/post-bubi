<template>
  <section id="format-manager" class="format-manager" tabindex="-1" aria-label="電文格式管理">
    <aside class="format-catalog" aria-label="Text 格式清單">
      <div class="format-catalog-title"><h1>Text 格式</h1><div class="format-catalog-actions">
        <button class="icon-action-button" type="button" title="匯入 Text 格式" aria-label="匯入 Text 格式" :disabled="busy" @click="importInput?.click()"><Upload :size="17" /></button>
        <button class="icon-action-button" type="button" title="新增 Text 格式" aria-label="新增 Text 格式" :disabled="busy" @click="newDraft()"><Plus :size="17" /></button>
      </div></div>
      <input ref="importInput" type="file" accept=".zip,application/zip" aria-label="匯入 Text 格式檔案" hidden :disabled="busy" @change="importFormat" />
      <input v-model="search" type="search" aria-label="搜尋 Text 格式" placeholder="搜尋格式" />
      <div class="format-catalog-items">
        <button v-for="format in visibleFormats" :key="format.id" type="button" class="format-catalog-item" :class="{ active: selectedId === format.id }" :disabled="busy" @click="select(format)"><FileSliders :size="16" /><span>{{ format.name }}</span><small>{{ format.fields.length }} 欄</small></button>
        <p v-if="!busy && !formats.length" class="format-empty">尚無 Text 格式</p>
      </div>
      <details class="format-label-reference"><summary>固定 Label · 168 bytes</summary><dl><template v-for="field in label?.fields || []" :key="field.key"><dt>{{ field.key }}</dt><dd>{{ field.length + (field.decimal || 0) }} bytes</dd></template></dl></details>
    </aside>
    <div class="format-design">
      <header class="format-design-header">
        <div><h2>{{ selectedId ? '編輯 Text 格式' : '新增 Text 格式' }}<span v-if="dirty" class="format-dirty" aria-label="格式未儲存">未儲存</span></h2><span>{{ draft.version == null ? '草稿' : `版本 ${draft.version + 1}` }}</span></div>
        <div class="format-design-actions">
          <button class="icon-action-button" type="button" :title="dirty ? '先儲存變更後再匯出 Text 格式' : '匯出 Text 格式'" aria-label="匯出 Text 格式" :disabled="busy || dirty || !selectedId" @click="exportFormat"><Download :size="17" /></button>
          <button class="icon-action-button" type="button" title="建立格式副本" aria-label="建立格式副本" :disabled="busy" @click="copyDraft"><Copy :size="17" /></button>
          <button class="icon-danger-button" type="button" title="刪除 Text 格式" aria-label="刪除 Text 格式" :disabled="busy || !selectedId" @click="remove"><Trash2 :size="17" /></button>
          <button class="icon-action-button" type="button" title="還原格式編輯" aria-label="還原格式編輯" :disabled="busy || !dirty" @click="revert"><RotateCcw :size="17" /></button>
          <button class="primary-button compact-button" type="button" :disabled="busy || !dirty" @click="save"><LoaderCircle v-if="busy" :size="16" class="spin" /><Save v-else :size="16" />儲存</button>
        </div>
      </header>
      <p v-if="message" class="format-message" :class="{ error }" :role="error ? 'alert' : 'status'">{{ message }}</p>
      <fieldset class="format-design-fields" :disabled="busy">
        <label>格式名稱<input v-model="draft.name" aria-label="Text 格式名稱" maxlength="200" /></label>
        <label>說明<input v-model="draft.description" aria-label="Text 格式說明" maxlength="1000" /></label>
      </fieldset>
      <FixedWidthSchemaEditor :key="`${selectedId}-${generation}`" v-model="draft.fields" :readonly="busy" />
    </div>
  </section>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { Copy, Download, FileSliders, LoaderCircle, Plus, RotateCcw, Save, Trash2, Upload } from '@lucide/vue'
import FixedWidthSchemaEditor from './FixedWidthSchemaEditor.vue'
const props = defineProps({ seed: Object })
const emit = defineEmits(['changed'])
const formats = ref([]), label = ref(null), selectedId = ref(null), search = ref(''), busy = ref(false)
const generation = ref(0), message = ref(''), error = ref(false)
const importInput = ref(null)
const draft = ref({ name: '', description: '', fields: [] })
const saved = ref(JSON.stringify(draft.value))
const dirty = computed(() => JSON.stringify(draft.value) !== saved.value)
const visibleFormats = computed(() => formats.value.filter((format) => format.name.toLowerCase().includes(search.value.toLowerCase())))
async function api(path, value, method = 'GET') {
  const response = await fetch(`/api/grpc/${path}`, { method, headers: { 'Content-Type': 'application/json' }, body: value === undefined ? undefined : JSON.stringify(value) })
  return jsonResponse(response)
}
async function jsonResponse(response) {
  if (response.status === 204) return null
  const result = await response.json()
  if (!response.ok) throw new Error(`${result.code || response.status}: ${result.message || '操作失敗'}`)
  return result
}
function canLeave() { return !busy.value && (!dirty.value || window.confirm('Text 格式尚未儲存，確定捨棄變更？')) }
defineExpose({ canLeave, dirty })
function load(format) {
  selectedId.value = format.id ?? null
  draft.value = { name: format.name, description: format.description || '', ...(format.version != null ? { version: format.version } : {}), fields: JSON.parse(JSON.stringify(format.fields)) }
  saved.value = JSON.stringify(draft.value)
  generation.value++
  message.value = ''; error.value = false
}
function select(format) { if (canLeave()) load(format) }
function newDraft(seed) {
  if (!canLeave()) return
  load({ name: '', description: '', fields: [] })
  if (seed) draft.value = { name: seed.name, description: '', fields: JSON.parse(JSON.stringify(seed.fields)) }
}
function copyDraft() {
  if (busy.value) return
  const copy = JSON.parse(JSON.stringify(draft.value))
  load({ name: '', fields: [] })
  draft.value = { name: `${copy.name} 副本`, description: copy.description, fields: copy.fields }
}
function revert() { if (canLeave()) { draft.value = JSON.parse(saved.value); message.value = ''; error.value = false } }
async function save() {
  busy.value = true; message.value = ''; error.value = false
  try {
    const result = await api(selectedId.value ? `text-formats/${selectedId.value}` : 'text-formats', draft.value, selectedId.value ? 'PUT' : 'POST')
    formats.value = await api('text-formats')
    load(result); message.value = 'Text 格式已儲存'; emit('changed')
  } catch (exception) { message.value = exception.message; error.value = true }
  finally { busy.value = false }
}
async function remove() {
  if (!canLeave() || !window.confirm(`刪除 Text 格式「${draft.value.name}」？已保存測案的快照仍會保留。`)) return
  busy.value = true
  try { await api(`text-formats/${selectedId.value}`, undefined, 'DELETE'); formats.value = await api('text-formats'); load(formats.value[0] || { name: '', fields: [] }); message.value = '格式已刪除，測案快照不變'; emit('changed') }
  catch (exception) { message.value = exception.message; error.value = true }
  finally { busy.value = false }
}
async function exportFormat() {
  if (busy.value || dirty.value || !selectedId.value) return
  busy.value = true; message.value = ''; error.value = false
  try {
    const response = await fetch(`/api/grpc/text-formats/${selectedId.value}/export`)
    if (!response.ok) await jsonResponse(response)
    const url = URL.createObjectURL(await response.blob())
    const link = document.createElement('a')
    link.href = url; link.download = `post-bubi-text-format-${selectedId.value}.zip`
    link.click(); URL.revokeObjectURL(url)
    message.value = 'Text 格式已匯出'
  } catch (exception) { message.value = exception.message; error.value = true }
  finally { busy.value = false }
}
async function importFormat(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file || busy.value) return
  if (file.size > 2 * 1024 * 1024) { message.value = 'ZIP 檔不可超過 2 MiB。'; error.value = true; return }
  if (!canLeave()) return
  busy.value = true; message.value = ''; error.value = false
  try {
    const form = new FormData(); form.append('file', file)
    const result = await jsonResponse(await fetch('/api/grpc/text-formats/import', { method: 'POST', body: form }))
    formats.value = await api('text-formats')
    load(result); search.value = ''; message.value = `Text 格式已匯入：${result.name}`; emit('changed')
  } catch (exception) { message.value = exception.message; error.value = true }
  finally { busy.value = false }
}
onMounted(async () => {
  busy.value = true
  try {
    formats.value = await api('text-formats')
    label.value = await api('fixed-width/label')
    if (props.seed) { load({ name: '', fields: [] }); draft.value = { name: props.seed.name, description: '', fields: JSON.parse(JSON.stringify(props.seed.fields)) } }
    else load(formats.value[0] || { name: '', fields: [] })
  } catch (exception) { message.value = exception.message; error.value = true }
  finally { busy.value = false }
})
</script>
