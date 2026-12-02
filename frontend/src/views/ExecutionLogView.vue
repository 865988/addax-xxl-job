<template>
  <div class="space-y-4">
    <!-- 40-Day Log Governance Banner -->
    <div class="bg-white rounded-xl border border-slate-200 p-4 flex flex-wrap items-center justify-between gap-4">
      <div class="space-y-1">
        <div class="flex items-center gap-2">
          <span class="text-sm font-semibold text-slate-900">全链路日志留存策略</span>
          <el-tag type="success" size="small">默认保留 {{ policy.retentionDays ?? 40 }} 天</el-tag>
        </div>
        <div class="text-xs text-slate-500">
          程序全量/报错日志 (Logback)、XXL-JOB 执行器日志、Addax 磁盘任务日志及数据库 job_log 均统一按 {{ policy.retentionDays ?? 40 }} 天自动清理。
          当前数据库共 <strong>{{ policy.totalDbLogs ?? 0 }}</strong> 条，待清理过期日志 <strong>{{ policy.expiredDbLogs ?? 0 }}</strong> 条。
        </div>
      </div>

      <div v-if="auth.isAdmin" class="flex items-center gap-2">
        <el-popconfirm
          :title="`确认立即清理超过 ${policy.retentionDays ?? 40} 天的历史任务日志及磁盘日志文件吗？`"
          @confirm="handleManualCleanup"
        >
          <template #reference>
            <el-button type="warning" plain :loading="cleaning">手动清理过期日志</el-button>
          </template>
        </el-popconfirm>
      </div>
    </div>

    <!-- Filter Bar -->
    <el-card shadow="never">
      <div class="flex flex-wrap items-center gap-2">
        <el-input-number v-model="query.jobId" :min="1" placeholder="按 JobID 筛选" controls-position="right" class="!w-36" />
        <el-select v-model="query.source" placeholder="触发来源" clearable class="!w-40" @change="loadData">
          <el-option label="手动试运行 (MANUAL)" value="MANUAL" />
          <el-option label="XXL-JOB 调度" value="XXL-JOB" />
        </el-select>
        <el-select v-model="query.handleCode" placeholder="执行结果" clearable class="!w-36" @change="loadData">
          <el-option label="成功 (200)" :value="200" />
          <el-option label="失败 (500)" :value="500" />
          <el-option label="运行中 (0)" :value="0" />
        </el-select>
        <el-button type="primary" @click="loadData">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </div>
    </el-card>

    <!-- Log Table -->
    <el-card shadow="never">
      <el-table v-loading="loading" :data="tableData" stripe>
        <el-table-column prop="id" label="日志ID" width="85" />
        <el-table-column prop="jobId" label="JobID" width="80" />
        <el-table-column prop="jobDesc" label="任务名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="executorAddress" label="触发来源" width="150">
          <template #default="{ row }">
            <el-tag size="small" :type="row.executorAddress?.startsWith('XXL-JOB') ? 'primary' : 'warning'">
              {{ row.executorAddress || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="processId" label="进程 PID" width="120" />
        <el-table-column label="开始时间" width="165">
          <template #default="{ row }">
            <span class="text-xs font-mono text-slate-600">{{ formatDateTime(row.triggerTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="结束时间" width="165">
          <template #default="{ row }">
            <span class="text-xs font-mono text-slate-600">{{ formatDateTime(row.handleTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="handleCode" label="结果" width="90">
          <template #default="{ row }">
            <el-tag v-if="row.handleCode === 200" type="success" size="small">成功</el-tag>
            <el-tag v-else-if="row.handleCode === 500" type="danger" size="small">失败</el-tag>
            <el-tag v-else type="info" size="small">运行中</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">查看详情</el-button>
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

    <!-- Terminal Detail Drawer -->
    <el-drawer v-model="detailDrawer" :title="`执行日志详情 #${activeLog?.id || ''}`" size="820px">
      <div v-if="activeLog" class="space-y-4">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="任务名称" label-class-name="!whitespace-nowrap !w-28">
            #{{ activeLog.jobId }} {{ activeLog.jobDesc }}
          </el-descriptions-item>
          <el-descriptions-item label="触发来源" label-class-name="!whitespace-nowrap !w-28">
            {{ activeLog.executorAddress }}
          </el-descriptions-item>
          <el-descriptions-item label="开始时间" label-class-name="!whitespace-nowrap !w-28">
            <span class="font-mono">{{ formatDateTime(activeLog.triggerTime) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="结束时间" label-class-name="!whitespace-nowrap !w-28">
            <span class="font-mono">{{ formatDateTime(activeLog.handleTime) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="进程 PID" label-class-name="!whitespace-nowrap !w-28">
            <span class="font-mono">{{ activeLog.processId || '-' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="执行状态" label-class-name="!whitespace-nowrap !w-28">
            <el-tag :type="activeLog.handleCode === 200 ? 'success' : activeLog.handleCode === 500 ? 'danger' : 'info'" size="small">
              {{ activeLog.handleCode === 200 ? '成功 (200)' : activeLog.handleCode === 500 ? '失败 (500)' : '运行中' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="命令摘要" :span="2" label-class-name="!whitespace-nowrap !w-28">
            <pre class="m-0 text-xs font-mono whitespace-pre-wrap break-all text-slate-700">{{ activeLog.triggerMsg }}</pre>
          </el-descriptions-item>
        </el-descriptions>

        <div>
          <div class="text-xs font-semibold text-slate-700 mb-2">Addax 标准输出与报错日志：</div>
          <div class="terminal-log rounded-lg p-4 max-h-[520px] overflow-y-auto">
            {{ activeLog.handleMsg || '(暂无输出)' }}
          </div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { logApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/format'

const auth = useAuthStore()
const loading = ref(false)
const cleaning = ref(false)
const tableData = ref<any[]>([])
const total = ref(0)
const policy = ref<any>({})

const query = reactive<{ page: number; size: number; jobId?: number; handleCode?: number; source: string }>({
  page: 1,
  size: 20,
  jobId: undefined,
  handleCode: undefined,
  source: ''
})

const detailDrawer = ref(false)
const activeLog = ref<any>(null)

async function loadData() {
  loading.value = true
  try {
    const [logsRes, polRes] = await Promise.all([logApi.page(query), logApi.retention()])
    tableData.value = logsRes.data.records
    total.value = logsRes.data.total
    policy.value = polRes.data || {}
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.jobId = undefined
  query.handleCode = undefined
  query.source = ''
  query.page = 1
  loadData()
}

async function openDetail(row: any) {
  const res = await logApi.detail(row.id)
  activeLog.value = res.data || row
  detailDrawer.value = true
}

async function handleManualCleanup() {
  cleaning.value = true
  try {
    const res = await logApi.cleanup()
    ElMessage.success(
      `清理完成：删除过期数据库日志 ${res.data.deletedDbLogs} 条，磁盘日志文件 ${res.data.deletedFiles} 个`
    )
    loadData()
  } finally {
    cleaning.value = false
  }
}

onMounted(loadData)
</script>
