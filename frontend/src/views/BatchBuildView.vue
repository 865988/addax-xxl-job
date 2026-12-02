<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="mb-4">
        <div class="text-base font-semibold text-slate-900">批量构建 Addax Job JSON 工作台</div>
        <div class="text-xs text-slate-500 mt-0.5">
          选择源端与目标端数据源、关联项目与任务模板，一键为多张表批量生成并保存 Addax 同步任务
        </div>
      </div>

      <el-form :model="form" label-position="top" class="space-y-2">
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-x-5">
          <el-form-item label="所属项目" required>
            <el-select v-model="form.projectId" class="w-full" placeholder="选择项目">
              <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="任务模板（可选）">
            <el-select v-model="form.templateId" class="w-full" clearable placeholder="可选模板">
              <el-option v-for="t in templates" :key="t.id" :label="t.jobDesc" :value="t.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="任务名前缀">
            <el-input v-model="form.jobDescPrefix" placeholder="如 ODS_SYNC" />
          </el-form-item>
          <el-form-item label="并发通道数 (channel)">
            <el-input-number v-model="form.channel" :min="1" :max="64" class="!w-full" />
          </el-form-item>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-2 gap-5 pt-2 border-t border-slate-100">
          <!-- Reader side -->
          <div class="p-4 rounded-xl bg-slate-50 border border-slate-200/80 space-y-2">
            <div class="text-xs font-semibold text-slate-700 uppercase tracking-wide mb-1">Reader 源端配置</div>
            <el-form-item label="源数据源" required class="!mb-2">
              <div class="flex gap-2 w-full">
                <el-select v-model="form.readerDatasourceId" class="flex-1" filterable placeholder="Oracle / PG / MySQL" @change="onReaderDsChange">
                  <el-option
                    v-for="ds in datasources"
                    :key="ds.id"
                    :label="`[${ds.datasource.toUpperCase()}] ${ds.datasourceName}`"
                    :value="ds.id"
                  />
                </el-select>
                <el-button :loading="fetchingTables" @click="fetchSourceTables">探查源表</el-button>
              </div>
            </el-form-item>
            <el-form-item label="源 Schema" class="!mb-0">
              <el-input
                v-model="form.readerSchema"
                :disabled="!readerHasSchema"
                :placeholder="readerHasSchema ? '可选，例如：public / ERP' : '当前数据库无 Schema'"
              />
            </el-form-item>
          </div>

          <!-- Writer side -->
          <div class="p-4 rounded-xl bg-slate-50 border border-slate-200/80 space-y-2">
            <div class="text-xs font-semibold text-slate-700 uppercase tracking-wide mb-1">Writer 目标端配置</div>
            <el-form-item label="目标数据源" required class="!mb-2">
              <el-select v-model="form.writerDatasourceId" class="w-full" filterable placeholder="Oracle / PG / MySQL" @change="onWriterDsChange">
                <el-option
                  v-for="ds in datasources"
                  :key="ds.id"
                  :label="`[${ds.datasource.toUpperCase()}] ${ds.datasourceName}`"
                  :value="ds.id"
                />
              </el-select>
            </el-form-item>
            <div class="grid grid-cols-2 gap-3">
              <el-form-item label="目标 Schema" class="!mb-0">
                <el-input
                  v-model="form.writerSchema"
                  :disabled="!writerHasSchema"
                  :placeholder="writerHasSchema ? '可选，例如：ods' : '当前数据库无 Schema'"
                />
              </el-form-item>
              <el-form-item label="写入模式 (writeMode)" class="!mb-0">
                <el-select v-model="form.writeMode" filterable allow-create default-first-option class="w-full">
                  <el-option v-for="m in writeModes" :key="m" :label="m" :value="m" />
                </el-select>
              </el-form-item>
            </div>
          </div>
        </div>

        <div class="grid grid-cols-1 md:grid-cols-3 gap-x-5 pt-2">
          <el-form-item label="Writer preSql 模板">
            <el-input v-model="form.preSqlTemplate" placeholder="例如：truncate table @table" />
          </el-form-item>
          <el-form-item label="JVM 参数 (-j)">
            <el-input v-model="form.jvmParam" placeholder="-Xms1G -Xmx2G" />
          </el-form-item>
          <el-form-item label="自动探查列">
            <el-switch v-model="form.autoFetchColumns" active-text="开启（失败退回 *）" />
          </el-form-item>
        </div>
      </el-form>
    </el-card>

    <!-- Table Mapping Section -->
    <el-card shadow="never">
      <template #header>
        <div class="flex flex-wrap items-center justify-between gap-2">
          <span class="font-semibold text-slate-800">表映射清单 ({{ form.tableMappings.length }} 张表)</span>
          <div class="flex flex-wrap items-center gap-2">
            <el-select v-model="caseRule" size="small" class="!w-32">
              <el-option label="目标名原样" value="keep" />
              <el-option label="目标名小写" value="lower" />
              <el-option label="目标名大写" value="upper" />
            </el-select>
            <el-input v-model="targetPrefix" size="small" placeholder="目标前缀 如 ods_" class="!w-36" />
            <el-button size="small" @click="applyNamingRule">批量应用命名规则</el-button>
            <el-button size="small" type="primary" plain @click="pasteDialog = true">批量粘贴表名</el-button>
            <el-button size="small" type="primary" @click="addRow">添加一行</el-button>
          </div>
        </div>
      </template>

      <div v-if="discoveredTables.length > 0" class="mb-4 p-3 rounded-lg bg-blue-50/60 border border-blue-200/80">
        <div class="flex items-center justify-between mb-2">
          <span class="text-xs font-medium text-blue-900">已从源库探查到 {{ discoveredTables.length }} 张表，勾选加入映射：</span>
          <el-button size="small" type="primary" @click="addSelectedDiscoveredTables">加入选中表</el-button>
        </div>
        <el-select v-model="selectedDiscovered" multiple filterable collapse-tags collapse-tags-tooltip class="w-full" placeholder="勾选需要批量构建的表">
          <el-option v-for="t in discoveredTables" :key="t" :label="t" :value="t" />
        </el-select>
      </div>

      <el-table :data="form.tableMappings" border size="small">
        <el-table-column type="index" width="48" label="#" />
        <el-table-column label="Reader 源表" min-width="180">
          <template #default="{ row }">
            <el-input v-model="row.readerTable" size="small" placeholder="源表名" />
          </template>
        </el-table-column>
        <el-table-column label="Writer 目标表" min-width="180">
          <template #default="{ row }">
            <el-input v-model="row.writerTable" size="small" placeholder="留空默认同源表" />
          </template>
        </el-table-column>
        <el-table-column label="splitPk (可选)" width="130">
          <template #default="{ row }">
            <el-input v-model="row.splitPk" size="small" placeholder="如 id" />
          </template>
        </el-table-column>
        <el-table-column label="Where 条件 (可选)" min-width="170">
          <template #default="{ row }">
            <el-input v-model="row.where" size="small" placeholder="过滤条件" />
          </template>
        </el-table-column>
        <el-table-column label="任务名称 (可选)" min-width="170">
          <template #default="{ row }">
            <el-input v-model="row.jobDesc" size="small" placeholder="留空自动命名" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70">
          <template #default="{ $index }">
            <el-button link type="danger" size="small" @click="form.tableMappings.splice($index, 1)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="mt-4 flex justify-end gap-2">
        <el-button :loading="submitting" @click="runBatch(false)">预览批量 JSON</el-button>
        <el-button type="primary" :loading="submitting" @click="runBatch(true)">一键批量构建并入库</el-button>
      </div>
    </el-card>

    <!-- Batch Result Report -->
    <el-card v-if="batchResult" shadow="never">
      <template #header>
        <div class="flex items-center justify-between">
          <span class="font-semibold text-slate-800">
            构建结果：共 {{ batchResult.total }} 张表 · 成功 {{ batchResult.successCount }} · 失败 {{ batchResult.failCount }}
          </span>
          <el-button v-if="batchPersisted" type="primary" link @click="router.push('/jobs')">前往 Job JSON 管理查看 →</el-button>
        </div>
      </template>

      <el-table :data="batchResult.items" size="small" stripe>
        <el-table-column prop="jobId" label="JobID" width="80">
          <template #default="{ row }">{{ row.jobId || '预览' }}</template>
        </el-table-column>
        <el-table-column prop="jobDesc" label="任务名称" min-width="200" />
        <el-table-column prop="readerTable" label="源表" width="150" />
        <el-table-column prop="writerTable" label="目标表" width="150" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.success ? 'success' : 'danger'" size="small">{{ row.success ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="message" label="说明" min-width="180" />
        <el-table-column label="JSON" width="90">
          <template #default="{ row }">
            <el-button v-if="row.jobJson" link type="primary" @click="previewItemJson(row)">查看 JSON</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- Paste Tables Dialog -->
    <el-dialog v-model="pasteDialog" title="批量粘贴表名（每行一张表）" width="460px">
      <el-input v-model="pasteText" type="textarea" :rows="8" placeholder="t_orders&#10;t_order_items&#10;t_customers" />
      <template #footer>
        <el-button @click="pasteDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmPasteTables">解析并加入列表</el-button>
      </template>
    </el-dialog>

    <!-- Sample JSON Drawer -->
    <el-drawer v-model="jsonDrawer" :title="`JSON 预览 · ${activeItem?.jobDesc || ''}`" size="720px">
      <JsonEditor v-if="activeItem" :model-value="activeItem.jobJson" readonly height="560px" :filename="`${activeItem.readerTable}.json`" />
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { buildApi, datasourceApi, projectApi, templateApi } from '@/api'
import JsonEditor from '@/components/JsonEditor.vue'
import { hasSchemaSupport } from '@/utils/format'

const router = useRouter()

const projects = ref<any[]>([])
const templates = ref<any[]>([])
const datasources = ref<any[]>([])

const fetchingTables = ref(false)
const discoveredTables = ref<string[]>([])
const selectedDiscovered = ref<string[]>([])

const caseRule = ref<'keep' | 'lower' | 'upper'>('keep')
const targetPrefix = ref('')
const pasteDialog = ref(false)
const pasteText = ref('')

const submitting = ref(false)
const batchResult = ref<any>(null)
const batchPersisted = ref(false)
const jsonDrawer = ref(false)
const activeItem = ref<any>(null)

const form = reactive<any>({
  projectId: undefined,
  templateId: undefined,
  readerDatasourceId: undefined,
  readerSchema: '',
  writerDatasourceId: undefined,
  writerSchema: '',
  writeMode: 'insert',
  preSqlTemplate: 'truncate table @table',
  postSqlTemplate: '',
  batchSize: 1024,
  fetchSize: 2048,
  channel: 3,
  jvmParam: '-Xms1G -Xmx2G',
  jobDescPrefix: '',
  autoFetchColumns: true,
  tableMappings: [{ readerTable: '', writerTable: '', splitPk: '', where: '', jobDesc: '' }]
})

const readerDs = computed(() => datasources.value.find((d) => d.id === form.readerDatasourceId))
const writerDs = computed(() => datasources.value.find((d) => d.id === form.writerDatasourceId))
const readerHasSchema = computed(() => hasSchemaSupport(readerDs.value?.datasource))
const writerHasSchema = computed(() => hasSchemaSupport(writerDs.value?.datasource))
const writeModes = computed(() => {
  const type = writerDs.value?.datasource
  if (type === 'mysql') return ['insert', 'replace', 'update']
  if (type === 'postgresql') return ['insert', 'update', 'copy']
  return ['insert', 'update']
})

function onReaderDsChange() {
  if (!readerHasSchema.value) form.readerSchema = ''
}

function onWriterDsChange() {
  if (!writerHasSchema.value) form.writerSchema = ''
  if (!writeModes.value.includes(form.writeMode) && !String(form.writeMode).startsWith('update(')) {
    form.writeMode = 'insert'
  }
}

function transformName(name: string): string {
  let target = name
  if (caseRule.value === 'lower') target = target.toLowerCase()
  if (caseRule.value === 'upper') target = target.toUpperCase()
  return (targetPrefix.value || '') + target
}

function addRow() {
  form.tableMappings.push({ readerTable: '', writerTable: '', splitPk: '', where: '', jobDesc: '' })
}

function applyNamingRule() {
  form.tableMappings.forEach((m: any) => {
    if (m.readerTable) {
      m.writerTable = transformName(m.readerTable)
    }
  })
  ElMessage.success('已按命名规则刷新所有目标表名')
}

async function fetchSourceTables() {
  if (!form.readerDatasourceId) return ElMessage.warning('请先选择源数据源')
  fetchingTables.value = true
  try {
    const res = await datasourceApi.tables(form.readerDatasourceId, form.readerSchema)
    discoveredTables.value = res.data || []
    selectedDiscovered.value = []
    ElMessage.success(`探查成功，发现 ${discoveredTables.value.length} 张表`)
  } finally {
    fetchingTables.value = false
  }
}

function addSelectedDiscoveredTables() {
  if (selectedDiscovered.value.length === 0) return ElMessage.warning('请先勾选表')
  if (form.tableMappings.length === 1 && !form.tableMappings[0].readerTable) {
    form.tableMappings = []
  }
  const existing = new Set(form.tableMappings.map((m: any) => m.readerTable))
  for (const t of selectedDiscovered.value) {
    if (!existing.has(t)) {
      form.tableMappings.push({
        readerTable: t,
        writerTable: transformName(t),
        splitPk: '',
        where: '',
        jobDesc: ''
      })
    }
  }
  selectedDiscovered.value = []
}

function confirmPasteTables() {
  const names = pasteText.value
    .split(/[\r\n,;]+/)
    .map((s) => s.trim())
    .filter(Boolean)
  if (names.length === 0) return ElMessage.warning('未检测到有效表名')
  if (form.tableMappings.length === 1 && !form.tableMappings[0].readerTable) {
    form.tableMappings = []
  }
  for (const t of names) {
    form.tableMappings.push({
      readerTable: t,
      writerTable: transformName(t),
      splitPk: '',
      where: '',
      jobDesc: ''
    })
  }
  pasteText.value = ''
  pasteDialog.value = false
}

async function runBatch(persist: boolean) {
  if (!form.projectId || !form.readerDatasourceId || !form.writerDatasourceId) {
    return ElMessage.warning('请完整选择所属项目、源数据源与目标数据源')
  }
  const validRows = form.tableMappings.filter((m: any) => m.readerTable && m.readerTable.trim())
  if (validRows.length === 0) {
    return ElMessage.warning('请至少填写一张需要构建的源表')
  }
  submitting.value = true
  try {
    const payload = { ...form, tableMappings: validRows }
    const res = persist ? await buildApi.buildBatch(payload) : await buildApi.previewBatch(payload)
    batchResult.value = res.data
    batchPersisted.value = persist
    ElMessage.success(persist ? `批量入库完成：成功 ${res.data.successCount} 张表` : `预览生成完成：共 ${res.data.total} 张表`)
  } finally {
    submitting.value = false
  }
}

function previewItemJson(row: any) {
  activeItem.value = row
  jsonDrawer.value = true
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
  if (projects.value.length > 0) form.projectId = projects.value[0].id
  if (templates.value.length > 0) form.templateId = templates.value[0].id
})
</script>
