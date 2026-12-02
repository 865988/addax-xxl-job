<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex flex-wrap items-center gap-2">
          <el-select v-model="query.projectId" placeholder="全部项目" clearable class="!w-44" @change="loadData">
            <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
          <el-select v-model="query.lastHandleCode" placeholder="最近执行状态" clearable class="!w-36" @change="loadData">
            <el-option label="成功 (200)" :value="200" />
            <el-option label="失败 (500)" :value="500" />
            <el-option label="未执行" :value="0" />
          </el-select>
          <el-input v-model="query.keyword" placeholder="搜索任务名称或源表..." clearable class="!w-60" @keyup.enter="loadData" />
          <el-button type="primary" @click="loadData">查询</el-button>
        </div>

        <div class="flex items-center gap-2">
          <el-button
            v-if="selectedIds.length > 0"
            type="warning"
            plain
            @click="openChangeProjectDialog(selectedIds)"
          >
            调整项目 ({{ selectedIds.length }})
          </el-button>
          <el-popconfirm
            v-if="selectedIds.length > 0"
            :title="`确认批量删除选中的 ${selectedIds.length} 个任务吗？`"
            @confirm="handleBatchDelete"
          >
            <template #reference>
              <el-button type="danger" plain>批量删除 ({{ selectedIds.length }})</el-button>
            </template>
          </el-popconfirm>
          <el-button @click="openEditDrawer()">直接录入 JSON</el-button>
          <el-button type="primary" @click="router.push('/build/single')">单个构建</el-button>
          <el-button type="success" @click="router.push('/build/batch')">批量构建</el-button>
        </div>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="tableData" stripe @selection-change="onSelectionChange">
        <el-table-column type="selection" width="46" />
        <el-table-column prop="id" label="JobID" width="70" />
        <el-table-column prop="jobDesc" label="任务名称" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="font-semibold text-slate-800 truncate">{{ row.jobDesc }}</div>
            <div class="text-xs text-slate-400 truncate">{{ row.readerTable || 'custom querySql' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="归属项目" width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag size="small" type="info" effect="plain" class="cursor-pointer" @click="openChangeProjectDialog([row.id], row.projectId)">
              {{ row.projectName || '未分配' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="同步通道 (Reader → Writer)" width="285">
          <template #default="{ row }">
            <div class="flex items-center gap-1.5 font-mono text-xs whitespace-nowrap">
              <el-tag size="small" effect="plain">{{ row.readerPlugin || '?' }}</el-tag>
              <span class="text-slate-400">→</span>
              <el-tag size="small" type="success" effect="plain">{{ row.writerPlugin || '?' }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="lastHandleCode" label="最近校验" width="95">
          <template #default="{ row }">
            <el-tag v-if="row.lastHandleCode === 200" type="success" size="small">通过</el-tag>
            <el-tag v-else-if="row.lastHandleCode === 500" type="danger" size="small">失败</el-tag>
            <el-tag v-else type="info" size="small">未试运行</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="160">
          <template #default="{ row }">
            <span class="text-xs font-mono text-slate-600">{{ formatDateTime(row.updateTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="385" fixed="right">
          <template #default="{ row }">
            <div class="flex items-center flex-nowrap gap-2 [&_.el-button]:!ml-0">
              <el-button link type="success" @click="openManualRun(row)">手动执行</el-button>
              <el-button link type="primary" @click="openEditDrawer(row)">编辑</el-button>
              <el-button link type="primary" @click="openChangeProjectDialog([row.id], row.projectId)">改项目</el-button>
              <el-button link type="primary" @click="openXxlGuide(row)">XXL-JOB</el-button>
              <el-button link type="info" @click="openJobLogs(row)">日志</el-button>
              <el-button link type="warning" @click="handleClone(row.id)">克隆</el-button>
              <el-popconfirm title="确认删除该任务吗？" @confirm="handleDelete(row.id)">
                <template #reference>
                  <el-button link type="danger">删除</el-button>
                </template>
              </el-popconfirm>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="mt-4 flex justify-end">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadData"
        />
      </div>
    </el-card>

    <!-- Edit / Create Job JSON Drawer -->
    <el-drawer v-model="editDrawer" :title="editForm.id ? `编辑任务 #${editForm.id}` : '直接录入 Addax Job JSON'" size="800px">
      <el-form :model="editForm" label-position="top" class="space-y-1">
        <div class="grid grid-cols-2 gap-x-5">
          <el-form-item label="任务名称" required>
            <el-input v-model="editForm.jobDesc" />
          </el-form-item>
          <el-form-item label="所属项目" required>
            <el-select v-model="editForm.projectId" class="w-full">
              <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
            </el-select>
          </el-form-item>
        </div>

        <div class="grid grid-cols-2 gap-x-5">
          <el-form-item label="动态参数 (-p)">
            <el-input v-model="editForm.replaceParam" placeholder="例如：-DbizDate=2026-12-01" />
          </el-form-item>
          <el-form-item label="JVM 参数 (-j)">
            <el-input v-model="editForm.jvmParam" placeholder="-Xms1G -Xmx2G" />
          </el-form-item>
        </div>

        <div class="grid grid-cols-3 gap-x-5">
          <el-form-item label="源表名">
            <el-input v-model="editForm.readerTable" placeholder="可选" />
          </el-form-item>
          <el-form-item label="超时时间 (分钟)">
            <el-input-number v-model="editForm.executorTimeout" :min="0" :max="1440" class="!w-full" />
          </el-form-item>
          <el-form-item label="参考 Cron">
            <el-input v-model="editForm.jobCron" />
          </el-form-item>
        </div>

        <div class="pt-1">
          <JsonEditor
            v-model="editForm.jobJson"
            height="440px"
            :title="`Job JSON · ${editForm.jobDesc || '新建'}`"
            :filename="`job_${editForm.id || 'new'}.json`"
          />
        </div>
      </el-form>
      <template #footer>
        <div class="flex items-center justify-between w-full">
          <el-button @click="validateCurrentJson">校验并格式化</el-button>
          <div class="flex items-center gap-2">
            <el-button @click="editDrawer = false">取消</el-button>
            <el-button type="primary" :loading="saving" @click="handleSaveEdit">保存任务</el-button>
          </div>
        </div>
      </template>
    </el-drawer>

    <!-- Manual Run Verification Dialog -->
    <el-dialog v-model="runDialog" :title="`手动试运行校验 · #${runTarget?.id} ${runTarget?.jobDesc || ''}`" width="720px">
      <el-alert
        type="info"
        show-icon
        :closable="false"
        class="!mb-4"
        title="手动试运行仅用于即时验证 Addax job_json 与数据库连接是否正确；正式定时调度请在 XXL-JOB 调度中心配置。"
      />
      <el-form :model="runForm" label-position="top">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-5">
          <el-form-item label="覆盖动态参数 (-p)">
            <el-input v-model="runForm.replaceParam" placeholder="留空则使用任务默认 replaceParam" />
          </el-form-item>
          <el-form-item label="覆盖 JVM 参数 (-j)">
            <el-input v-model="runForm.jvmParam" placeholder="留空则使用任务默认 jvmParam" />
          </el-form-item>
        </div>
      </el-form>

      <div v-if="runResult" class="mt-4 space-y-2">
        <div class="flex items-center justify-between">
          <span class="text-xs font-semibold text-slate-700">执行输出日志 (Log ID: {{ runResult.id }})</span>
          <el-tag :type="runResult.handleCode === 200 ? 'success' : 'danger'" size="small">
            {{ runResult.handleCode === 200 ? '执行成功 (200)' : '执行失败 (500)' }}
          </el-tag>
        </div>
        <div class="terminal-log rounded-lg p-3.5 max-h-72 overflow-y-auto">{{ runResult.handleMsg }}</div>
      </div>

      <template #footer>
        <el-button @click="runDialog = false">关闭</el-button>
        <el-button type="success" :loading="running" @click="executeManualRun">立即执行验证</el-button>
      </template>
    </el-dialog>

    <!-- XXL-JOB Integration Guide Dialog -->
    <el-dialog v-model="guideDialog" title="XXL-JOB 调度中心接入参数指引" width="580px">
      <div v-if="guideData" class="space-y-3 text-sm">
        <el-alert
          type="success"
          :closable="false"
          show-icon
          title="在外部 xxl-job-admin 中新建定时任务时，按下方参数填写即可由本执行器运行 Addax"
        />
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="执行器 AppName">
            <span class="font-mono font-semibold">{{ guideData.executorAppName }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="运行模式">
            <el-tag size="small">BEAN</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="JobHandler">
            <div class="flex items-center justify-between">
              <code class="font-mono text-blue-700 font-semibold">{{ guideData.executorHandler }}</code>
              <el-button link type="primary" size="small" @click="copyText(guideData.executorHandler)">复制</el-button>
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="任务参数 (极简模式)">
            <div class="flex items-center justify-between">
              <code class="font-mono">{{ guideData.simpleParam }}</code>
              <el-button link type="primary" size="small" @click="copyText(guideData.simpleParam)">复制</el-button>
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="任务参数 (JSON模式)">
            <div class="flex items-center justify-between gap-2">
              <code class="font-mono text-xs break-all">{{ guideData.jsonParam }}</code>
              <el-button link type="primary" size="small" @click="copyText(guideData.jsonParam)">复制</el-button>
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="参考 Cron">
            <span class="font-mono">{{ guideData.suggestedCron }}</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>
    </el-dialog>

    <!-- Per-Job Execution Logs Drawer -->
    <el-drawer v-model="logDrawer" :title="`历史执行日志 · #${logTarget?.id} ${logTarget?.jobDesc || ''}`" size="760px">
      <el-table v-loading="logsLoading" :data="jobLogs" size="small" stripe>
        <el-table-column prop="id" label="日志ID" width="80" />
        <el-table-column prop="executorAddress" label="来源" width="140" />
        <el-table-column prop="triggerTime" label="触发时间" width="165" />
        <el-table-column prop="handleCode" label="状态" width="85">
          <template #default="{ row }">
            <el-tag :type="row.handleCode === 200 ? 'success' : row.handleCode === 500 ? 'danger' : 'info'" size="small">
              {{ row.handleCode === 200 ? '成功' : row.handleCode === 500 ? '失败' : '运行中' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="详情" width="90">
          <template #default="{ row }">
            <el-button link type="primary" @click="selectedLog = row">查看输出</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="selectedLog" class="mt-4 space-y-2">
        <div class="text-xs font-semibold text-slate-700">日志 #{{ selectedLog.id }} 输出内容：</div>
        <div class="terminal-log rounded-lg p-3.5 max-h-96 overflow-y-auto">{{ selectedLog.handleMsg || '(无输出)' }}</div>
      </div>
    </el-drawer>

    <!-- Change Project Ownership Dialog -->
    <el-dialog v-model="changeProjectDialog" title="修改任务归属项目" width="460px">
      <el-form label-position="top">
        <div class="text-xs text-slate-500 mb-3">
          当前已选择 <strong>{{ changeProjectJobIds.length }}</strong> 个任务，迁移后对应项目的授权成员即可查看与运维。
        </div>
        <el-form-item label="目标归属项目" required>
          <el-select v-model="changeProjectTargetId" placeholder="请选择目标项目" class="w-full" filterable>
            <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="changeProjectDialog = false">取消</el-button>
        <el-button type="primary" :loading="changingProject" @click="confirmChangeProject">确认调整</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { jobApi, projectApi } from '@/api'
import JsonEditor from '@/components/JsonEditor.vue'
import { formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const saving = ref(false)
const projects = ref<any[]>([])
const tableData = ref<any[]>([])
const total = ref(0)
const selectedIds = ref<number[]>([])

const query = reactive<{
  page: number
  size: number
  projectId?: number
  keyword: string
  lastHandleCode?: number
}>({
  page: 1,
  size: 15,
  projectId: route.query.projectId ? Number(route.query.projectId) : undefined,
  keyword: '',
  lastHandleCode: undefined
})

const editDrawer = ref(false)
const editForm = reactive<any>({
  id: undefined,
  jobDesc: '',
  projectId: undefined,
  replaceParam: '',
  jvmParam: '-Xms1G -Xmx2G',
  readerTable: '',
  executorTimeout: 30,
  jobCron: '0 0 2 * * ?',
  jobJson: ''
})

const runDialog = ref(false)
const running = ref(false)
const runTarget = ref<any>(null)
const runForm = reactive({ replaceParam: '', jvmParam: '' })
const runResult = ref<any>(null)

const guideDialog = ref(false)
const guideData = ref<any>(null)

const logDrawer = ref(false)
const logsLoading = ref(false)
const logTarget = ref<any>(null)
const jobLogs = ref<any[]>([])
const selectedLog = ref<any>(null)

const changeProjectDialog = ref(false)
const changingProject = ref(false)
const changeProjectJobIds = ref<number[]>([])
const changeProjectTargetId = ref<number | undefined>(undefined)

function openChangeProjectDialog(ids: number[], currentProjectId?: number) {
  changeProjectJobIds.value = [...ids]
  changeProjectTargetId.value = currentProjectId || projects.value[0]?.id
  changeProjectDialog.value = true
}

async function confirmChangeProject() {
  if (!changeProjectTargetId.value) {
    ElMessage.warning('请选择目标归属项目')
    return
  }
  changingProject.value = true
  try {
    await jobApi.batchChangeProject(changeProjectJobIds.value, changeProjectTargetId.value)
    ElMessage.success('任务归属项目已更新')
    changeProjectDialog.value = false
    selectedIds.value = []
    loadData()
  } finally {
    changingProject.value = false
  }
}

async function loadData() {
  loading.value = true
  try {
    const res = await jobApi.page(query)
    tableData.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function onSelectionChange(rows: any[]) {
  selectedIds.value = rows.map((r) => r.id)
}

function openEditDrawer(row?: any) {
  if (row) {
    Object.assign(editForm, { ...row })
  } else {
    Object.assign(editForm, {
      id: undefined,
      jobDesc: '',
      projectId: projects.value[0]?.id,
      replaceParam: '',
      jvmParam: '-Xms1G -Xmx2G',
      readerTable: '',
      executorTimeout: 30,
      jobCron: '0 0 2 * * ?',
      jobJson: JSON.stringify(
        {
          job: {
            setting: { speed: { channel: 3, byte: -1 } },
            content: {
              reader: { name: 'mysqlreader', parameter: {} },
              writer: { name: 'postgresqlwriter', parameter: {} }
            }
          }
        },
        null,
        2
      )
    })
  }
  editDrawer.value = true
}

async function validateCurrentJson() {
  const res = await jobApi.validateJson(editForm.jobJson)
  editForm.jobJson = res.data
  ElMessage.success('Addax JSON 结构校验通过并已格式化')
}

async function handleSaveEdit() {
  if (!editForm.jobDesc || !editForm.jobJson) {
    ElMessage.warning('请填写任务名称和 Addax job_json')
    return
  }
  saving.value = true
  try {
    if (editForm.id) {
      await jobApi.update(editForm.id, editForm)
      ElMessage.success('任务更新成功')
    } else {
      await jobApi.create(editForm)
      ElMessage.success('任务创建成功')
    }
    editDrawer.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

function openManualRun(row: any) {
  runTarget.value = row
  runForm.replaceParam = row.replaceParam || ''
  runForm.jvmParam = row.jvmParam || ''
  runResult.value = null
  runDialog.value = true
}

async function executeManualRun() {
  if (!runTarget.value) return
  running.value = true
  try {
    const res = await jobApi.manualRun(runTarget.value.id, runForm)
    runResult.value = res.data
    if (res.data.handleCode === 200) {
      ElMessage.success('手动试运行成功')
    } else {
      ElMessage.error('手动试运行失败，请查看下方日志')
    }
    loadData()
  } finally {
    running.value = false
  }
}

async function openXxlGuide(row: any) {
  const res = await jobApi.xxlJobGuide(row.id)
  guideData.value = res.data
  guideDialog.value = true
}

async function openJobLogs(row: any) {
  logTarget.value = row
  selectedLog.value = null
  logDrawer.value = true
  logsLoading.value = true
  try {
    const res = await jobApi.logs(row.id, { page: 1, size: 20 })
    jobLogs.value = res.data.records || []
    if (jobLogs.value.length > 0) {
      selectedLog.value = jobLogs.value[0]
    }
  } finally {
    logsLoading.value = false
  }
}

async function handleClone(id: number) {
  await jobApi.clone(id)
  ElMessage.success('任务已克隆')
  loadData()
}

async function handleDelete(id: number) {
  await jobApi.delete(id)
  ElMessage.success('任务已删除')
  loadData()
}

async function handleBatchDelete() {
  await jobApi.batchDelete(selectedIds.value)
  ElMessage.success('批量删除成功')
  selectedIds.value = []
  loadData()
}

async function copyText(text: string) {
  await navigator.clipboard.writeText(text)
  ElMessage.success('已复制到剪贴板')
}

onMounted(async () => {
  const res = await projectApi.all()
  projects.value = res.data || []
  await loadData()
})
</script>
