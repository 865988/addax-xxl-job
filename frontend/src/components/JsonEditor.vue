<template>
  <div class="border border-slate-200 rounded-lg overflow-hidden bg-slate-950">
    <div class="flex items-center justify-between px-3 py-2 bg-slate-900 border-b border-slate-800 text-xs text-slate-300">
      <span class="font-mono font-medium">{{ title || 'Addax job_json' }}</span>
      <div class="flex items-center gap-2">
        <el-button v-if="!readonly" size="small" text class="!text-slate-300 hover:!text-white" @click="formatJson">
          格式化
        </el-button>
        <el-button size="small" text class="!text-slate-300 hover:!text-white" @click="copyContent">
          复制
        </el-button>
        <el-button size="small" text class="!text-slate-300 hover:!text-white" @click="downloadContent">
          下载 .json
        </el-button>
      </div>
    </div>
    <div ref="containerRef" :style="{ height: height }" class="w-full" />
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as monaco from 'monaco-editor'
import { ElMessage } from 'element-plus'

const props = withDefaults(
  defineProps<{
    modelValue: string
    readonly?: boolean
    height?: string
    title?: string
    filename?: string
  }>(),
  {
    readonly: false,
    height: '420px',
    title: 'Addax job_json',
    filename: 'addax_job.json'
  }
)

const emit = defineEmits<{
  (e: 'update:modelValue', val: string): void
}>()

const containerRef = ref<HTMLElement>()
let editor: monaco.editor.IStandaloneCodeEditor | null = null
let syncing = false

onMounted(() => {
  if (!containerRef.value) return
  editor = monaco.editor.create(containerRef.value, {
    value: props.modelValue || '',
    language: 'json',
    theme: 'vs-dark',
    readOnly: props.readonly,
    automaticLayout: true,
    minimap: { enabled: false },
    scrollBeyondLastLine: false,
    fontSize: 13,
    tabSize: 2,
    wordWrap: 'on',
    padding: { top: 12, bottom: 12 }
  })

  editor.onDidChangeModelContent(() => {
    if (syncing || !editor) return
    emit('update:modelValue', editor.getValue())
  })
})

watch(
  () => props.modelValue,
  (nextVal) => {
    if (!editor) return
    if (editor.getValue() !== (nextVal || '')) {
      syncing = true
      editor.setValue(nextVal || '')
      syncing = false
    }
  }
)

watch(
  () => props.readonly,
  (val) => {
    editor?.updateOptions({ readOnly: val })
  }
)

onBeforeUnmount(() => {
  editor?.dispose()
  editor = null
})

function formatJson() {
  if (!editor) return
  try {
    const parsed = JSON.parse(editor.getValue())
    const formatted = JSON.stringify(parsed, null, 2)
    editor.setValue(formatted)
    emit('update:modelValue', formatted)
    ElMessage.success('JSON 格式化成功')
  } catch (e: any) {
    ElMessage.error('JSON 语法错误: ' + e.message)
  }
}

async function copyContent() {
  const val = editor ? editor.getValue() : props.modelValue
  try {
    await navigator.clipboard.writeText(val)
    ElMessage.success('已复制到剪贴板')
  } catch {
    ElMessage.warning('复制失败，请手动选中复制')
  }
}

function downloadContent() {
  const val = editor ? editor.getValue() : props.modelValue
  const blob = new Blob([val], { type: 'application/json;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = props.filename || 'addax_job.json'
  a.click()
  URL.revokeObjectURL(url)
}
</script>
