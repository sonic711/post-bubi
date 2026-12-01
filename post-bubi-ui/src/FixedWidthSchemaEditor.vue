<template>
  <section class="schema-editor" aria-label="Text 欄位設計">
    <div class="schema-toolbar">
      <input v-model="search" type="search" aria-label="搜尋格式欄位" placeholder="搜尋欄位" />
      <span>{{ modelValue.length }} 欄 · {{ total }} bytes</span>
      <button class="icon-action-button" type="button" title="新增格式欄位" aria-label="新增格式欄位" :disabled="readonly || modelValue.length >= 200" @click="add"><Plus :size="16" /></button>
    </div>
    <div class="schema-scroll">
      <p v-if="!modelValue.length" class="format-empty">尚未設定 Text 欄位</p>
      <section v-for="{ field, index } in visible" :key="index" class="schema-row" :aria-label="`格式欄位 ${index + 1}`">
        <label>Key<input :value="field.key" :disabled="readonly" :aria-label="`格式 key ${index + 1}`" @input="edit(index, 'key', $event.target.value)" /></label>
        <label>名稱<input :value="field.label" :disabled="readonly" :aria-label="`格式名稱 ${index + 1}`" @input="edit(index, 'label', $event.target.value)" /></label>
        <label>型態<select :value="field.type" :disabled="readonly" :aria-label="`格式型態 ${index + 1}`" @change="edit(index, 'type', $event.target.value)"><option>CHAR</option><option>NUMBER</option></select></label>
        <label>{{ field.type === 'NUMBER' ? '整數位' : 'Bytes' }}<input :value="field.length" type="number" min="1" max="65536" :disabled="readonly" :aria-label="`格式長度 ${index + 1}`" @input="edit(index, 'length', $event.target.valueAsNumber)" /></label>
        <label>小數位<input :value="field.decimal" type="number" min="0" max="18" :disabled="readonly || field.type !== 'NUMBER'" :aria-label="`格式小數位 ${index + 1}`" @input="edit(index, 'decimal', $event.target.valueAsNumber)" /></label>
        <span class="schema-range">{{ ranges[index].start + 168 }}–{{ ranges[index].end + 168 }}</span>
        <div class="schema-actions">
          <button class="icon-action-button" type="button" :title="`上移格式欄位 ${index + 1}`" :aria-label="`上移格式欄位 ${index + 1}`" :disabled="readonly || index === 0" @click="move(index, -1)"><ArrowUp :size="15" /></button>
          <button class="icon-action-button" type="button" :title="`下移格式欄位 ${index + 1}`" :aria-label="`下移格式欄位 ${index + 1}`" :disabled="readonly || index === modelValue.length - 1" @click="move(index, 1)"><ArrowDown :size="15" /></button>
          <button class="icon-danger-button" type="button" :title="`刪除格式欄位 ${index + 1}`" :aria-label="`刪除格式欄位 ${index + 1}`" :disabled="readonly" @click="update(modelValue.filter((_, i) => i !== index))"><Trash2 :size="15" /></button>
        </div>
      </section>
    </div>
  </section>
</template>
<script setup>
import { computed, ref } from 'vue'
import { ArrowDown, ArrowUp, Plus, Trash2 } from '@lucide/vue'
import { fixedWidthRanges } from './fixed-width.mjs'
const props = defineProps({ modelValue: { type: Array, required: true }, readonly: Boolean })
const emit = defineEmits(['update:modelValue'])
const search = ref('')
const visible = computed(() => props.modelValue.map((field, index) => ({ field, index })).filter(({ field }) => `${field.key} ${field.label}`.toLowerCase().includes(search.value.toLowerCase())))
const ranges = computed(() => fixedWidthRanges(props.modelValue))
const total = computed(() => ranges.value.at(-1)?.end || 0)
function update(fields) { emit('update:modelValue', fields) }
function edit(index, key, value) { update(props.modelValue.map((field, i) => i === index ? { ...field, [key]: value, ...(key === 'type' && value === 'CHAR' ? { decimal: 0 } : {}) } : field)) }
function add() {
  search.value = ''
  let n = props.modelValue.length + 1
  while (props.modelValue.some((field) => field.key === `FIELD_${n}`)) n++
  update([...props.modelValue, { key: `FIELD_${n}`, label: '', type: 'CHAR', length: 1, decimal: 0 }])
}
function move(index, delta) { const fields = [...props.modelValue]; const [field] = fields.splice(index, 1); fields.splice(index + delta, 0, field); update(fields) }
</script>
