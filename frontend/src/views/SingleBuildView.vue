<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="flex items-center justify-between mb-4">
        <div>
          <div class="text-base font-semibold text-slate-900">单个构建 Addax Job JSON</div>
          <div class="text-xs text-slate-500 mt-0.5">
            支持 Oracle / PostgreSQL / MySQL 任意两两组合，自动校验各目标库支持的 writeMode
          </div>
        </div>
        <el-tag type="info" effect="plain">
          {{ readerTypeLabel }} → {{ writerTypeLabel }}
        </el-tag>
      </div>

      <el-steps :active="step" finish-status="success" align-center>
        <el-step title="1. Reader 源端配置" />
        <el-step title="2. Writer 目标端配置" />
        <el-step title="3. 引擎参数与模板" />
        <el-step title="4. JSON 预览与入库" />
      </el-steps>
    </el-card>

    <el-card shadow="never">
      <!-- Step 0: Reader -->
      <div v-show="step === 0" class="max-w-4xl mx-auto">
        <el-form :model="form" label-position="top" class="space-y-1">
          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-6">
            <el-form-item label="Reader 数据源" required>
              <el-select v-model="form.readerDatasourceId" placeholder="选择源端数据源" class="w-full" filterable @change="onReaderDsChange">
                <el-option
                  v-for="ds in datasources"
                  :key="ds.id"
                  :label="`[${ds.datasource.toUpperCase()}] ${ds.datasourceName}`"
                  :value="ds.id"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="读取模式">
              <el-radio-group v-model="readMode">
                <el-radio-button value="table">表字段模式</el-radio-button>
                <el-radio-button value="querySql">自定义 querySql</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </div>

          <template v-if="readMode === 'table'">
            <div :class="['grid grid-cols-1 gap-x-6', readerHasSchema ? 'md:grid-cols-2' : '']">
              <el-form-item v-if="readerHasSchema" label="源 Schema">
                <div class="flex gap-2 w-full">
                  <el-select
                    v-model="form.readerSchema"
                    placeholder="可自动探查或手工输入"
                    filterable
                    allow-create
                    default-first-option
                    clearable
                    class="flex-1"
                    @change="loadReaderTables"
                  >
                    <el-option v-for="s in readerSchemas" :key="s" :label="s" :value="s" />
                  </el-select>
                  <el-button :loading="loadingReaderMeta" @click="loadReaderSchemas">探查</el-button>
                </div>
              </el-form-item>

              <el-form-item label="源表名" required>
                <div class="flex gap-2 w-full">
                  <el-select
                    v-model="form.readerTable"
                    placeholder="选择或直接输入源表名"
                    filterable
                    allow-create
                    default-first-option
                    class="flex-1"
                    @change="loadReaderColumns"
                  >
                    <el-option v-for="t in readerTables" :key="t" :label="t" :value="t" />
                  </el-select>
                  <el-button v-if="!readerHasSchema" :loading="loadingReaderMeta" @click="loadReaderTables">探查表</el-button>
                </div>
              </el-form-item>
            </div>

            <el-form-item label="源表字段">
              <div class="flex items-center gap-2 w-full">
                <el-select
                  v-model="form.readerColumns"
                  multiple
                  filterable
                  allow-create
                  default-first-option
                  placeholder="留空则默认使用 *，或勾选/输入字段名"
                  class="flex-1"
                >
                  <el-option v-for="c in readerColumnOptions" :key="c.name" :label="`${c.name} (${c.typeName})`" :value="c.name" />
                </el-select>
                <el-button @click="selectAllReaderColumns">全选字段</el-button>
              </div>
            </el-form-item>

            <div class="grid grid-cols-1 md:grid-cols-3 gap-x-6">
              <el-form-item label="切分键 (splitPk)">
                <el-input v-model="form.splitPk" placeholder="例如：id（数值型主键）" />
              </el-form-item>
              <el-form-item label="每次拉取行数 (fetchSize)">
                <el-input-number v-model="form.fetchSize" :min="100" :max="50000" class="!w-full" />
              </el-form-item>
              <el-form-item label="自动主键切分 (autoPk)">
                <el-switch v-model="form.autoPk" active-text="开启" inactive-text="关闭" />
              </el-form-item>
            </div>

            <el-form-item label="Where 过滤条件">
              <el-input v-model="form.where" placeholder="可选，如 update_time >= '${inc_start_time}'（无需写 WHERE）" />
            </el-form-item>
          </template>

          <template v-else>
            <el-form-item label="自定义 querySql" required>
              <el-input
                v-model="form.querySql"
                type="textarea"
                :rows="5"
                placeholder="SELECT id, name, amount FROM orders WHERE status = 1"
              />
            </el-form-item>
          </template>

          <el-form-item label="Reader preSql（可选）">
            <el-input v-model="readerPreSqlText" type="textarea" :rows="2" placeholder="可选，多条 SQL 按换行分隔" />
          </el-form-item>
        </el-form>
      </div>

      <!-- Step 1: Writer -->
      <div v-show="step === 1" class="max-w-4xl mx-auto">
        <el-form :model="form" label-position="top" class="space-y-1">
          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-6">
            <el-form-item label="Writer 数据源" required>
              <el-select v-model="form.writerDatasourceId" placeholder="选择目标数据源" class="w-full" filterable @change="onWriterDsChange">
                <el-option
                  v-for="ds in datasources"
                  :key="ds.id"
                  :label="`[${ds.datasource.toUpperCase()}] ${ds.datasourceName}`"
                  :value="ds.id"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="写入模式 (writeMode)">
              <el-select
                v-model="form.writeMode"
                filterable
                allow-create
                default-first-option
                class="w-full"
                placeholder="支持自定义如 update(id)"
              >
                <el-option v-for="m in writeModeOptions" :key="m.value" :label="m.label" :value="m.value" />
              </el-select>
              <div class="text-xs text-slate-400 mt-1.5 leading-normal">
                当前目标库 ({{ writerTypeLabel }}) 支持：{{ writeModeHint }}，亦可直接输入 update(pk1,pk2)
              </div>
            </el-form-item>
          </div>

          <div :class="['grid grid-cols-1 gap-x-6', writerHasSchema ? 'md:grid-cols-2' : '']">
            <el-form-item v-if="writerHasSchema" label="目标 Schema">
              <div class="flex gap-2 w-full">
                <el-select
                  v-model="form.writerSchema"
                  placeholder="可自动探查或手工输入"
                  filterable
                  allow-create
                  default-first-option
                  clearable
                  class="flex-1"
                  @change="loadWriterTables"
                >
                  <el-option v-for="s in writerSchemas" :key="s" :label="s" :value="s" />
                </el-select>
                <el-button :loading="loadingWriterMeta" @click="loadWriterSchemas">探查</el-button>
              </div>
            </el-form-item>
            <el-form-item label="目标表名" required>
              <div class="flex gap-2 w-full">
                <el-select
                  v-model="form.writerTable"
                  placeholder="选择或输入目标表名"
                  filterable
                  allow-create
                  default-first-option
                  class="flex-1"
                  @change="loadWriterColumns"
                >
                  <el-option v-for="t in writerTables" :key="t" :label="t" :value="t" />
                </el-select>
                <el-button v-if="!writerHasSchema" :loading="loadingWriterMeta" @click="loadWriterTables">探查表</el-button>
              </div>
            </el-form-item>
          </div>

          <el-form-item label="目标表字段">
            <div class="flex items-center gap-2 w-full">
              <el-select
                v-model="form.writerColumns"
                multiple
                filterable
                allow-create
                default-first-option
                placeholder="留空则默认使用 *，或与源字段保持顺序一致"
                class="flex-1"
              >
                <el-option v-for="c in writerColumnOptions" :key="c.name" :label="`${c.name} (${c.typeName})`" :value="c.name" />
              </el-select>
              <el-button @click="copyReaderColsToWriter">复用源字段</el-button>
            </div>
          </el-form-item>

          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-6">
            <el-form-item label="Writer preSql（写入前执行）">
              <el-input v-model="writerPreSqlText" type="textarea" :rows="3" placeholder="例如：truncate table @table 或 delete from @table（按换行分隔）" />
            </el-form-item>
            <el-form-item label="Writer postSql（写入后执行）">
              <el-input v-model="writerPostSqlText" type="textarea" :rows="3" placeholder="同步完成后执行的 SQL（可选，按换行分隔）" />
            </el-form-item>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-3 gap-x-6">
            <el-form-item label="批量提交行数 (batchSize)">
              <el-input-number v-model="form.batchSize" :min="100" :max="20000" class="!w-full" />
            </el-form-item>
          </div>
        </el-form>
      </div>

      <!-- Step 2: Engine & Template -->
      <div v-show="step === 2" class="max-w-4xl mx-auto">
        <el-form :model="form" label-position="top" class="space-y-1">
          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-6">
            <el-form-item label="所属项目" required>
              <el-select v-model="form.projectId" placeholder="选择项目" class="w-full">
                <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="复用任务模板（可选）">
              <el-select v-model="form.templateId" placeholder="可选，自动填充模板参数" clearable class="w-full" @change="onTemplateChange">
                <el-option v-for="t in templates" :key="t.id" :label="t.jobDesc" :value="t.id" />
              </el-select>
            </el-form-item>
          </div>

          <el-form-item label="任务名称" required>
            <el-input v-model="form.jobDesc" placeholder="留空将自动生成，如 oracle_orders_to_postgresql_ods_orders" />
          </el-form-item>

          <div class="grid grid-cols-2 md:grid-cols-4 gap-x-5">
            <el-form-item label="并发通道数 (channel)">
              <el-input-number v-model="form.channel" :min="1" :max="64" class="!w-full" />
            </el-form-item>
            <el-form-item label="限速 (Byte/s, -1不限)">
              <el-input-number v-model="form.byteSpeed" :min="-1" class="!w-full" />
            </el-form-item>
            <el-form-item label="脏数据条数上限">
              <el-input-number v-model="form.errorRecordLimit" :min="0" class="!w-full" />
            </el-form-item>
            <el-form-item label="脏数据比例上限">
              <el-input-number v-model="form.errorPercentageLimit" :min="0" :max="1" :step="0.01" class="!w-full" />
            </el-form-item>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-6">
            <el-form-item label="JVM 参数 (-j)">
              <el-input v-model="form.jvmParam" placeholder="-Xms1G -Xmx2G" />
            </el-form-item>
            <el-form-item label="动态参数 (-p)">
              <el-input v-model="form.replaceParam" placeholder="例如：-DbizDate=2026-12-01" />
            </el-form-item>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-6">
            <el-form-item label="同步模式">
              <el-select v-model="form.incrementType" class="w-full">
                <el-option label="全量同步" :value="0" />
                <el-option label="主键自增同步" :value="1" />
                <el-option label="时间字段增量同步" :value="2" />
              </el-select>
            </el-form-item>
            <el-form-item label="参考 Cron（供 XXL-JOB 参考）">
              <el-input v-model="form.jobCron" placeholder="0 0 2 * * ?" />
            </el-form-item>
          </div>
        </el-form>
      </div>

      <!-- Step 3: Preview & Save -->
      <div v-show="step === 3" class="space-y-4">
        <JsonEditor
          v-model="generatedJson"
          height="460px"
          :title="`生成的 Addax job_json (${readerTypeLabel} → ${writerTypeLabel})`"
          :filename="`${form.readerTable || 'addax_job'}.json`"
        />
        <div v-if="savedJob" class="p-4 rounded-xl bg-emerald-50 border border-emerald-200 flex flex-wrap items-center justify-between gap-3">
          <div class="text-sm text-emerald-900">
            任务 <strong>#{{ savedJob.id }} {{ savedJob.jobDesc }}</strong> 已保存入库！XXL-JOB 参数可直接填写：
            <code class="px-2 py-0.5 rounded bg-white border border-emerald-200 font-mono text-xs">{{ savedJob.id }}</code>
          </div>
          <div class="flex items-center gap-2">
            <el-button type="success" size="small" :loading="testingRun" @click="runSavedJobNow">立即手动试运行</el-button>
            <el-button size="small" @click="router.push('/jobs')">前往任务列表</el-button>
          </div>
        </div>
        <div v-if="testRunLog" class="terminal-log rounded-lg p-3.5 max-h-64 overflow-y-auto">{{ testRunLog }}</div>
      </div>

      <!-- Footer Stepper Buttons -->
      <div class="mt-6 pt-4 border-t border-slate-100 flex items-center justify-between">
        <el-button :disabled="step === 0" @click="step--">上一步</el-button>
        <div class="flex items-center gap-2">
          <el-button v-if="step < 2" type="primary" @click="nextStep">下一步</el-button>
          <el-button v-if="step === 2" type="primary" :loading="previewing" @click="generatePreview">
            生成 Addax JSON 预览
          </el-button>
          <el-button v-if="step === 3" :loading="previewing" @click="generatePreview">重新生成</el-button>
          <el-button v-if="step === 3" type="primary" :loading="saving" @click="saveBuiltJob">
            保存到 Job JSON 管理
          </el-button>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { buildApi, datasourceApi, jobApi, projectApi, templateApi } from '@/api'
import JsonEditor from '@/components/JsonEditor.vue'
import { hasSchemaSupport } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const step = ref(0)
const readMode = ref<'table' | 'querySql'>('table')
const datasources = ref<any[]>([])
const projects = ref<any[]>([])
const templates = ref<any[]>([])

const loadingReaderMeta = ref(false)
const readerSchemas = ref<string[]>([])
const readerTables = ref<string[]>([])
const readerColumnOptions = ref<any[]>([])

const loadingWriterMeta = ref(false)
const writerSchemas = ref<string[]>([])
const writerTables = ref<string[]>([])
const writerColumnOptions = ref<any[]>([])

const readerPreSqlText = ref('')
const writerPreSqlText = ref('truncate table @table')
const writerPostSqlText = ref('')

const previewing = ref(false)
const saving = ref(false)
const testingRun = ref(false)
const generatedJson = ref('')
const savedJob = ref<any>(null)
const testRunLog = ref('')

const form = reactive<any>({
  readerDatasourceId: undefined,
  readerSchema: '',
  readerTable: '',
  readerColumns: [] as string[],
  querySql: '',
  where: '',
  splitPk: '',
  autoPk: false,
  fetchSize: 2048,
  writerDatasourceId: undefined,
  writerSchema: '',
  writerTable: '',
  writerColumns: [] as string[],
  writeMode: 'insert',
  batchSize: 1024,
  channel: 3,
  byteSpeed: -1,
  errorRecordLimit: 0,
  errorPercentageLimit: 0.02,
  projectId: undefined,
  templateId: route.query.templateId ? Number(route.query.templateId) : undefined,
  jobDesc: '',
  jobCron: '0 0 2 * * ?',
  jvmParam: '-Xms1G -Xmx2G',
  replaceParam: '',
  incrementType: 0
})

const readerDs = computed(() => datasources.value.find((d) => d.id === form.readerDatasourceId))
const writerDs = computed(() => datasources.value.find((d) => d.id === form.writerDatasourceId))
const readerHasSchema = computed(() => hasSchemaSupport(readerDs.value?.datasource))
const writerHasSchema = computed(() => hasSchemaSupport(writerDs.value?.datasource))
const readerTypeLabel = computed(() => (readerDs.value?.datasource || 'Reader').toUpperCase())
const writerTypeLabel = computed(() => (writerDs.value?.datasource || 'Writer').toUpperCase())

const writeModeOptions = computed(() => {
  const type = writerDs.value?.datasource
  if (type === 'mysql') {
    return [
      { label: 'insert (普通插入)', value: 'insert' },
      { label: 'replace (主键冲突替换)', value: 'replace' },
      { label: 'update (ON DUPLICATE KEY UPDATE)', value: 'update' }
    ]
  }
  if (type === 'postgresql') {
    return [
      { label: 'insert (标准插入)', value: 'insert' },
      { label: 'update (冲突更新)', value: 'update' },
      { label: 'copy (高速 COPY 写入)', value: 'copy' }
    ]
  }
  return [
    { label: 'insert (普通插入)', value: 'insert' },
    { label: 'update (MERGE INTO 更新)', value: 'update' }
  ]
})

const writeModeHint = computed(() => {
  const type = writerDs.value?.datasource
  if (type === 'mysql') return 'insert / replace / update'
  if (type === 'postgresql') return 'insert / update / copy'
  return 'insert / update'
})

function splitLines(text: string): string[] {
  return text
    .split('\n')
    .map((s) => s.trim())
    .filter(Boolean)
}

function buildPayload() {
  return {
    ...form,
    querySql: readMode.value === 'querySql' ? form.querySql : '',
    readerPreSql: splitLines(readerPreSqlText.value),
    writerPreSql: splitLines(writerPreSqlText.value),
    writerPostSql: splitLines(writerPostSqlText.value)
  }
}

function nextStep() {
  if (step.value === 0) {
    if (!form.readerDatasourceId) return ElMessage.warning('请选择 Reader 数据源')
    if (readMode.value === 'table' && !form.readerTable) return ElMessage.warning('请填写或选择源表名')
    if (readMode.value === 'querySql' && !form.querySql) return ElMessage.warning('请填写自定义 querySql')
  }
  if (step.value === 1) {
    if (!form.writerDatasourceId) return ElMessage.warning('请选择 Writer 数据源')
    if (!form.writerTable) return ElMessage.warning('请填写或选择目标表名')
  }
  step.value++
}

async function onReaderDsChange() {
  readerSchemas.value = []
  readerTables.value = []
  readerColumnOptions.value = []
  form.readerSchema = ''
  form.readerTable = ''
  form.readerColumns = []
}

async function onWriterDsChange() {
  writerSchemas.value = []
  writerTables.value = []
  writerColumnOptions.value = []
  form.writerSchema = ''
  form.writerTable = ''
  form.writerColumns = []
  if (!writeModeOptions.value.some((o) => o.value === form.writeMode) && !String(form.writeMode).startsWith('update(')) {
    form.writeMode = 'insert'
  }
}

async function loadReaderSchemas() {
  if (!form.readerDatasourceId) return ElMessage.warning('请先选择 Reader 数据源')
  loadingReaderMeta.value = true
  try {
    const res = await datasourceApi.schemas(form.readerDatasourceId)
    readerSchemas.value = res.data || []
    if (readerSchemas.value.length > 0 && !form.readerSchema) {
      form.readerSchema = readerSchemas.value[0]
      await loadReaderTables()
    }
  } finally {
    loadingReaderMeta.value = false
  }
}

async function loadReaderTables() {
  if (!form.readerDatasourceId) return
  loadingReaderMeta.value = true
  try {
    const res = await datasourceApi.tables(form.readerDatasourceId, form.readerSchema)
    readerTables.value = res.data || []
  } finally {
    loadingReaderMeta.value = false
  }
}

async function loadReaderColumns() {
  if (!form.readerDatasourceId || !form.readerTable) return
  if (!form.writerTable) form.writerTable = form.readerTable
  try {
    const res = await datasourceApi.columns(form.readerDatasourceId, form.readerSchema, form.readerTable)
    readerColumnOptions.value = res.data || []
    if (readerColumnOptions.value.length > 0) {
      form.readerColumns = readerColumnOptions.value.map((c: any) => c.name)
      const pk = readerColumnOptions.value.find((c: any) => c.primaryKey)
      if (pk && !form.splitPk) form.splitPk = pk.name
    }
  } catch {
    // Allow manual input when remote DB is offline
  }
}

function selectAllReaderColumns() {
  form.readerColumns = readerColumnOptions.value.map((c: any) => c.name)
}

async function loadWriterSchemas() {
  if (!form.writerDatasourceId) return ElMessage.warning('请先选择 Writer 数据源')
  loadingWriterMeta.value = true
  try {
    const res = await datasourceApi.schemas(form.writerDatasourceId)
    writerSchemas.value = res.data || []
    if (writerSchemas.value.length > 0 && !form.writerSchema) {
      form.writerSchema = writerSchemas.value[0]
      await loadWriterTables()
    }
  } finally {
    loadingWriterMeta.value = false
  }
}

async function loadWriterTables() {
  if (!form.writerDatasourceId) return
  loadingWriterMeta.value = true
  try {
    const res = await datasourceApi.tables(form.writerDatasourceId, form.writerSchema)
    writerTables.value = res.data || []
  } finally {
    loadingWriterMeta.value = false
  }
}

async function loadWriterColumns() {
  if (!form.writerDatasourceId || !form.writerTable) return
  try {
    const res = await datasourceApi.columns(form.writerDatasourceId, form.writerSchema, form.writerTable)
    writerColumnOptions.value = res.data || []
    if (writerColumnOptions.value.length > 0 && form.writerColumns.length === 0) {
      form.writerColumns = writerColumnOptions.value.map((c: any) => c.name)
    }
  } catch {
    // Allow manual input
  }
}

function copyReaderColsToWriter() {
  form.writerColumns = [...form.readerColumns]
}

function onTemplateChange(tplId: number) {
  const tpl = templates.value.find((t) => t.id === tplId)
  if (!tpl) return
  if (tpl.jvmParam) form.jvmParam = tpl.jvmParam
  if (tpl.jobCron) form.jobCron = tpl.jobCron
  if (tpl.projectId && !form.projectId) form.projectId = tpl.projectId
  try {
    const parsed = JSON.parse(tpl.jobJson || '{}')
    const speed = parsed?.job?.setting?.speed
    if (speed?.channel) form.channel = speed.channel
    if (typeof speed?.byte === 'number') form.byteSpeed = speed.byte
  } catch {
    // ignore
  }
}

async function generatePreview() {
  previewing.value = true
  try {
    const res = await buildApi.previewSingle(buildPayload())
    generatedJson.value = res.data
    savedJob.value = null
    testRunLog.value = ''
    step.value = 3
  } finally {
    previewing.value = false
  }
}

async function saveBuiltJob() {
  if (!form.projectId) {
    ElMessage.warning('请先在第 3 步选择所属项目')
    return
  }
  saving.value = true
  try {
    const payload = { ...buildPayload(), customJobJson: generatedJson.value }
    const res = await buildApi.buildSingle(payload)
    savedJob.value = res.data
    ElMessage.success('Addax 任务已保存入库')
  } finally {
    saving.value = false
  }
}

async function runSavedJobNow() {
  if (!savedJob.value?.id) return
  testingRun.value = true
  try {
    const res = await jobApi.manualRun(savedJob.value.id)
    testRunLog.value = res.data.handleMsg || ''
    if (res.data.handleCode === 200) {
      ElMessage.success('手动试运行通过')
    } else {
      ElMessage.error('手动试运行失败，请检查下方输出')
    }
  } finally {
    testingRun.value = false
  }
}

onMounted(async () => {
  const [dsRes, projRes, tplRes] = await Promise.all([
    datasourceApi.all(),
    projectApi.all(),
    templateApi.all()
  ])
  datasources.value = dsRes.data || []
  projects.value = projRes.data || []
  templates.value = tplRes.data || []
  if (projects.value.length > 0 && !form.projectId) {
    form.projectId = projects.value[0].id
  }
  if (form.templateId) {
    onTemplateChange(form.templateId)
  }
})
</script>
