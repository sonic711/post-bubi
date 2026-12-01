<template>
  <fieldset class="fixed-width-editor" :disabled="busy || loading">
    <div class="fixed-width-tools">
      <input v-model="search" type="search" placeholder="搜尋欄位" aria-label="搜尋定長欄位" />
      <select aria-label="載入定長配置" value="" @change="loadPreset($event)">
        <option value="" disabled>載入配置</option>
        <option value="z2401">Z2401..I</option>
      </select>
      <span class="fixed-width-total">{{ modelValue.fields.length }} 欄 · {{ total }} bytes</span>
      <button class="icon-action-button" type="button" title="從 Body 帶入" aria-label="從 Body 帶入定長欄位" @click="$emit('import-body')"><Import :size="16" /></button>
      <button class="icon-action-button" type="button" title="預覽組包" aria-label="預覽定長組包" @click="$emit('preview')"><LoaderCircle v-if="loading" :size="16" class="spin" /><Eye v-else :size="16" /></button>
      <button class="icon-action-button" type="button" title="新增定長欄位" aria-label="新增定長欄位" :disabled="modelValue.fields.length >= 256" @click="add"><Plus :size="16" /></button>
    </div>
    <p v-if="error" class="fixed-width-error" role="alert">{{ error }}</p>
    <div class="fixed-width-scroll">
      <p v-if="!modelValue.fields.length" class="fixed-width-empty">尚未設定定長欄位</p>
      <template v-for="(field, index) in modelValue.fields" :key="index">
        <section v-if="matches(field)" class="fixed-width-row" :aria-label="`定長欄位 ${field.key || index + 1}`">
          <div class="fixed-width-identity">
            <input :value="field.key" :aria-label="`欄位 key ${index + 1}`" placeholder="KEY" @input="edit(index, 'key', $event.target.value)" />
            <input :value="field.label" :aria-label="`欄位名稱 ${index + 1}`" placeholder="名稱" @input="edit(index, 'label', $event.target.value)" />
            <span>{{ ranges[index].start }}–{{ ranges[index].end }} bytes</span>
          </div>
          <label>型態<select :value="field.type" :aria-label="`欄位型態 ${index + 1}`" @change="edit(index, 'type', $event.target.value)"><option>CHAR</option><option>NUMBER</option></select></label>
          <label>{{ field.type === 'NUMBER' ? '整數位' : 'Bytes' }}<input :value="field.length" type="number" min="1" max="65536" :aria-label="`欄位長度 ${index + 1}`" @input="edit(index, 'length', $event.target.valueAsNumber)" /></label>
          <label>小數位<input :value="field.decimal" type="number" min="0" max="18" :disabled="field.type !== 'NUMBER'" :aria-label="`欄位小數位 ${index + 1}`" @input="edit(index, 'decimal', $event.target.valueAsNumber)" /></label>
          <label class="fixed-width-value">值<input :value="field.value" :aria-label="`定長值 ${field.key || index + 1}`" spellcheck="false" @input="edit(index, 'value', $event.target.value)" /></label>
          <div class="fixed-width-row-actions">
            <button class="icon-action-button" type="button" :disabled="index === 0" :title="`上移 ${field.key}`" :aria-label="`上移 ${field.key}`" @click="move(index, -1)"><ArrowUp :size="15" /></button>
            <button class="icon-action-button" type="button" :disabled="index === modelValue.fields.length - 1" :title="`下移 ${field.key}`" :aria-label="`下移 ${field.key}`" @click="move(index, 1)"><ArrowDown :size="15" /></button>
            <button class="icon-danger-button" type="button" :title="`刪除 ${field.key}`" :aria-label="`刪除定長欄位 ${field.key}`" @click="remove(index)"><Trash2 :size="15" /></button>
          </div>
        </section>
      </template>
      <section v-if="preview" ref="previewSection" class="fixed-width-preview" aria-label="定長組包預覽">
        <div class="fixed-width-preview-heading"><strong>{{ preview.byteLength }} bytes</strong><button class="icon-action-button" type="button" title="關閉預覽" aria-label="關閉定長預覽" @click="$emit('close-preview')"><X :size="16" /></button></div>
        <div class="fixed-width-preview-table"><table><thead><tr><th>Key</th><th>Byte 範圍</th><th>使用 / 補值</th><th>組包值</th></tr></thead><tbody><tr v-for="field in preview.fields" :key="field.key"><td>{{ field.key }}</td><td>{{ field.start }}–{{ field.end }}</td><td>{{ field.usedBytes }} / {{ field.paddingBytes }}</td><td><pre>{{ field.value.replaceAll(' ', '·') }}</pre></td></tr></tbody></table></div>
        <pre class="fixed-width-preview-data">{{ preview.data }}</pre>
      </section>
    </div>
  </fieldset>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { ArrowDown, ArrowUp, Eye, Import, LoaderCircle, Plus, Trash2, X } from '@lucide/vue'
import { fixedWidthRanges } from './fixed-width.mjs'
const props = defineProps({ modelValue: { type: Object, required: true }, busy: Boolean, loading: Boolean, error: String, preview: Object })
const emit = defineEmits(['update:modelValue', 'preset', 'preview', 'import-body', 'close-preview'])
const search = ref('')
const previewSection = ref(null)
const ranges = computed(() => fixedWidthRanges(props.modelValue.fields))
const total = computed(() => ranges.value.at(-1)?.end || 0)
watch(() => props.modelValue.name, () => { search.value = '' })
watch(() => props.preview, async (value) => { if (value) { await nextTick(); previewSection.value?.scrollIntoView({ block: 'nearest' }) } })
function matches(field) { return `${field.key} ${field.label}`.toLowerCase().includes(search.value.toLowerCase()) }
function update(fields) { emit('update:modelValue', { ...props.modelValue, fields }) }
function edit(index, key, value) {
  update(props.modelValue.fields.map((field, i) => i === index ? { ...field, [key]: value, ...(key === 'type' && value === 'CHAR' ? { decimal: 0 } : {}) } : field))
}
function add() {
  search.value = ''
  let number = props.modelValue.fields.length + 1
  const keys = new Set(props.modelValue.fields.map((field) => field.key))
  while (keys.has(`FIELD_${number}`)) number++
  update([...props.modelValue.fields, { key: `FIELD_${number}`, label: '', type: 'CHAR', length: 1, decimal: 0, value: '' }])
}
function remove(index) { update(props.modelValue.fields.filter((_, i) => i !== index)) }
function move(index, delta) {
  const fields = [...props.modelValue.fields]
  const [field] = fields.splice(index, 1)
  fields.splice(index + delta, 0, field)
  update(fields)
}
function loadPreset(event) { emit('preset', event.target.value); event.target.value = '' }
</script>
