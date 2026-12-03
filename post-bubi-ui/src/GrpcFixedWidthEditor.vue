<template>
  <fieldset class="fixed-width-editor value-editor" :disabled="busy || loading">
    <div class="value-format-bar">
      <label>Text 格式<select :value="selection" aria-label="測案 Text 格式" @change="$emit('select-format', $event.target.value)">
        <option value="" disabled>選擇 Text 格式</option>
        <option v-if="selection === 'snapshot'" value="snapshot" disabled>{{ modelValue.name || '舊版配置' }} · 測案快照</option>
        <option v-for="format in formats" :key="format.id" :value="String(format.id)">{{ format.name }}</option>
      </select></label>
      <button class="icon-action-button" type="button" title="管理 Text 格式" aria-label="管理 Text 格式" @click="$emit('manage')"><Settings2 :size="17" /></button>
      <button class="icon-action-button" type="button" title="另存 Text 格式" aria-label="另存 Text 格式" :disabled="!modelValue.fields.length" @click="$emit('save-format')"><BookPlus :size="17" /></button>
      <span class="value-format-size">{{ total }} bytes</span>
      <button v-if="canMigrate" class="icon-action-button" type="button" title="拆分固定 Label" aria-label="拆分固定 Label" @click="$emit('migrate')"><Split :size="17" /></button>
      <div class="fixed-import-control">
        <select v-model="sourceEncoding" aria-label="Body 帶入來源編碼" title="僅影響從 Body 帶入的切欄編碼；送出仍使用 UTF-8"><option value="UTF8">UTF-8</option><option value="BUR">BUR</option></select>
        <button class="icon-action-button" type="button" title="從 Body 帶入" aria-label="從 Body 帶入定長欄位" @click="$emit('import-body', sourceEncoding)"><Import :size="17" /></button>
      </div>
      <button class="icon-action-button" type="button" title="預覽組包" aria-label="預覽定長組包" @click="$emit('preview')"><LoaderCircle v-if="loading" :size="17" class="spin" /><Eye v-else :size="17" /></button>
    </div>
    <p v-if="error" class="fixed-width-error" role="alert">{{ error }}</p>
    <div class="value-search"><Search :size="14" /><input v-model="search" type="search" placeholder="搜尋欄位" aria-label="搜尋定長欄位" /></div>
    <div class="fixed-width-scroll">
      <p v-if="!modelValue.fields.length" class="fixed-width-empty">尚未選擇 Text 格式</p>
      <details v-for="group in groups" :key="group.name" class="value-group" :open="group.name !== 'Label' || Boolean(search)">
        <summary><ChevronRight :size="14" /><LockKeyhole v-if="group.name === 'Label'" :size="13" /><strong>{{ group.name }}</strong><span>{{ group.rows.length }} 欄 · {{ group.width }} bytes</span></summary>
        <div v-for="{ field, index } in group.rows.filter(({ field }) => matches(field))" :key="field.key" class="value-field-row">
          <label :for="'fixed-value-' + index"><strong>{{ field.label || field.key }}</strong><span>{{ field.key }} · {{ ranges[index].start }}–{{ ranges[index].end }} bytes</span></label>
          <input :id="'fixed-value-' + index" :value="field.value" :aria-label="'定長值 ' + field.key" spellcheck="false" @input="edit(index, $event.target.value)" />
          <span class="value-field-width">{{ field.type }} · {{ ranges[index].width }} B</span>
        </div>
      </details>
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
import { BookPlus, ChevronRight, Eye, Import, LoaderCircle, LockKeyhole, Search, Settings2, Split, X } from '@lucide/vue'
import { fixedWidthRanges, LABEL_TEXT_LAYOUT, textFormatOption } from './fixed-width.mjs'
const props = defineProps({ modelValue: { type: Object, required: true }, formats: { type: Array, default: () => [] }, busy: Boolean, loading: Boolean, error: String, preview: Object })
const emit = defineEmits(['update:modelValue', 'select-format', 'manage', 'save-format', 'migrate', 'preview', 'import-body', 'close-preview'])
const search = ref(''), previewSection = ref(null), sourceEncoding = ref('UTF8')
const ranges = computed(() => fixedWidthRanges(props.modelValue.fields))
const total = computed(() => ranges.value.at(-1)?.end || 0)
const selection = computed(() => textFormatOption(props.modelValue, props.formats))
const canMigrate = computed(() => props.modelValue.layout !== LABEL_TEXT_LAYOUT && props.modelValue.fields[0]?.key === 'LABEL' && Number(props.modelValue.fields[0]?.length) === 168)
const groups = computed(() => {
  const rows = props.modelValue.fields.map((field, index) => ({ field, index }))
  if (props.modelValue.layout !== LABEL_TEXT_LAYOUT) return rows.length ? [{ name: '舊版配置', rows, width: total.value }] : []
  return ['Label', 'Text'].map((name) => {
    const included = rows.filter(({ field }) => field.key.startsWith('LABEL.') === (name === 'Label'))
    return { name, rows: included, width: included.reduce((n, { index }) => n + ranges.value[index].width, 0) }
  })
})
watch(() => props.modelValue.name, () => { search.value = '' })
watch(() => props.preview, async (value) => { if (value) { await nextTick(); previewSection.value?.scrollIntoView({ block: 'nearest' }) } })
function matches(field) { return String(field.key + ' ' + field.label).toLowerCase().includes(search.value.toLowerCase()) }
function edit(index, value) { emit('update:modelValue', { ...props.modelValue, fields: props.modelValue.fields.map((field, i) => i === index ? { ...field, value } : field) }) }
</script>
