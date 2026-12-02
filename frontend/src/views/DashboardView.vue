<template>
  <div v-loading="loading" class="space-y-6">
    <!-- KPI Row -->
    <div class="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
      <div
        v-for="kpi in kpis"
        :key="kpi.label"
        class="bg-white rounded-xl border border-slate-200 p-5 flex items-center justify-between hover:border-blue-300 transition-colors cursor-pointer"
        @click="router.push(kpi.to)"
      >
        <div>
          <div class="text-xs font-medium text-slate-500 mb-1.5">{{ kpi.label }}</div>
          <div class="text-2xl font-semibold text-slate-900">{{ kpi.value }}</div>
          <div class="text-xs text-slate-400 mt-1">{{ kpi.sub }}</div>
        </div>
        <div :class="['w-11 h-11 rounded-xl flex items-center justify-center', kpi.bg]">
          <component :is="kpi.icon" :class="['w-5 h-5', kpi.color]" />
        </div>
      </div>
    </div>

    <!-- Quick Actions & Executor/Log Policy -->
    <div class="grid grid-cols-1 lg:grid-cols-3 gap-4">
      <el-card shadow="never" class="lg:col-span-2">
        <template #header>
          <div class="flex items-center justify-between">
            <span class="font-semibold text-slate-800">快速构建 Addax 任务</span>
            <span class="text-xs text-slate-500">支持 Oracle / PostgreSQL / MySQL 任意两两组合</span>
          </div>
        </template>
        <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div
            class="p-4 rounded-xl border border-slate-200 hover:border-blue-400 hover:bg-blue-50/30 transition-all cursor-pointer"
            @click="router.push('/build/single')"
          >
            <div class="flex items-center gap-2.5 mb-2">
              <Wand2 class="w-5 h-5 text-blue-600" />
              <span class="font-semibold text-slate-900">单个构建向导</span>
            </div>
            <p class="text-xs text-slate-600 leading-relaxed m-0">
              4 步完成 Reader/Writer 数据源选择、表列映射、writeMode 与会话参数配置，实时预览并手动试运行验证。
            </p>
          </div>
          <div
            class="p-4 rounded-xl border border-slate-200 hover:border-emerald-400 hover:bg-emerald-50/30 transition-all cursor-pointer"
            @click="router.push('/build/batch')"
          >
            <div class="flex items-center gap-2.5 mb-2">
              <Layers class="w-5 h-5 text-emerald-600" />
              <span class="font-semibold text-slate-900">批量构建工作台</span>
            </div>
            <p class="text-xs text-slate-600 leading-relaxed m-0">
              一次性为多张表批量生成 Addax job_json 并入库，自动套用默认引擎参数，支持表名大小写/前后缀批量映射。
            </p>
          </div>
        </div>

        <div class="mt-5 pt-4 border-t border-slate-100">
          <div class="text-xs font-medium text-slate-500 mb-3">数据源类型分布</div>
          <div class="grid grid-cols-3 gap-3">
            <div class="p-3 rounded-lg bg-slate-50 border border-slate-200/80 flex items-center justify-between">
              <span class="text-xs font-semibold text-orange-700">Oracle</span>
              <span class="text-sm font-bold text-slate-900">{{ overview.datasourceBreakdown?.oracle ?? 0 }}</span>
            </div>
            <div class="p-3 rounded-lg bg-slate-50 border border-slate-200/80 flex items-center justify-between">
              <span class="text-xs font-semibold text-sky-700">PostgreSQL</span>
              <span class="text-sm font-bold text-slate-900">{{ overview.datasourceBreakdown?.postgresql ?? 0 }}</span>
            </div>
            <div class="p-3 rounded-lg bg-slate-50 border border-slate-200/80 flex items-center justify-between">
              <span class="text-xs font-semibold text-teal-700">MySQL</span>
              <span class="text-sm font-bold text-slate-900">{{ overview.datasourceBreakdown?.mysql ?? 0 }}</span>
            </div>
          </div>
        </div>
      </el-card>

      <el-card shadow="never">
        <template #header>
          <div class="flex items-center justify-between">
            <span class="font-semibold text-slate-800">执行器与日志策略</span>
            <el-tag :type="overview.xxlJob?.enabled ? 'success' : 'info'" size="small">
              {{ overview.xxlJob?.enabled ? 'XXL-JOB 已启用' : '本地独立模式' }}
            </el-tag>
          </div>
        </template>
        <dl class="space-y-3 text-xs m-0">
          <div class="flex justify-between">
            <dt class="text-slate-500">执行器 AppName</dt>
            <dd class="font-mono font-medium text-slate-900 m-0">{{ overview.xxlJob?.appname || 'addax-executor' }}</dd>
          </div>
          <div class="flex justify-between">
            <dt class="text-slate-500">Bean Handler</dt>
            <dd class="font-mono font-medium text-blue-700 m-0">{{ overview.xxlJob?.handler || 'addaxJobHandler' }}</dd>
          </div>
          <div class="flex justify-between">
            <dt class="text-slate-500">执行器端口</dt>
            <dd class="font-mono text-slate-800 m-0">{{ overview.xxlJob?.port || 9999 }}</dd>
          </div>
          <div class="flex justify-between">
            <dt class="text-slate-500">调度规则归属</dt>
            <dd class="text-slate-800 m-0">外部 xxl-job-admin</dd>
          </div>
          <div class="pt-3 border-t border-slate-100 flex justify-between">
            <dt class="text-slate-500">日志保留周期</dt>
            <dd class="font-semibold text-emerald-700 m-0">{{ overview.logRetention?.retentionDays ?? 40 }} 天（程序报错 + 任务日志）</dd>
          </div>
          <div class="flex justify-between">
            <dt class="text-slate-500">执行日志总数</dt>
            <dd class="font-mono text-slate-800 m-0">{{ overview.logRetention?.totalDbLogs ?? 0 }} 条</dd>
          </div>
        </dl>
      </el-card>
    </div>

    <!-- Recent Execution Logs -->
    <el-card shadow="never">
      <template #header>
        <div class="flex items-center justify-between">
          <span class="font-semibold text-slate-800">最近任务执行记录</span>
          <el-button link type="primary" @click="router.push('/logs')">查看全部日志 →</el-button>
        </div>
      </template>
      <el-table :data="overview.recentLogs || []" size="small" stripe>
        <el-table-column prop="id" label="日志ID" width="80" />
        <el-table-column prop="jobId" label="任务ID" width="80" />
        <el-table-column prop="jobDesc" label="任务名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="executorAddress" label="触发来源" width="150">
          <template #default="{ row }">
            <el-tag size="small" :type="row.executorAddress?.startsWith('XXL-JOB') ? 'primary' : 'warning'">
              {{ row.executorAddress || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="触发时间" width="175">
          <template #default="{ row }">
            <span class="font-mono text-xs text-slate-600">{{ formatDateTime(row.triggerTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="handleCode" label="结果" width="90">
          <template #default="{ row }">
            <el-tag v-if="row.handleCode === 200" type="success" size="small">成功</el-tag>
            <el-tag v-else-if="row.handleCode === 500" type="danger" size="small">失败</el-tag>
            <el-tag v-else type="info" size="small">运行中</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { FolderKanban, Database, ListChecks, ScrollText, Wand2, Layers } from 'lucide-vue-next'
import { dashboardApi } from '@/api'
import { formatDateTime } from '@/utils/format'

const router = useRouter()
const loading = ref(false)
const overview = ref<any>({})

const kpis = computed(() => [
  {
    label: '项目管理',
    value: overview.value.projectCount ?? 0,
    sub: '业务同步项目空间',
    icon: FolderKanban,
    bg: 'bg-blue-50',
    color: 'text-blue-600',
    to: '/projects'
  },
  {
    label: '数据源总数',
    value: overview.value.datasourceCount ?? 0,
    sub: 'Oracle / PG / MySQL',
    icon: Database,
    bg: 'bg-emerald-50',
    color: 'text-emerald-600',
    to: '/datasources'
  },
  {
    label: 'Addax 任务数',
    value: overview.value.jobCount ?? 0,
    sub: `成功 ${overview.value.successJobs ?? 0} / 失败 ${overview.value.failedJobs ?? 0}`,
    icon: ListChecks,
    bg: 'bg-amber-50',
    color: 'text-amber-600',
    to: '/jobs'
  },
  {
    label: '执行日志',
    value: overview.value.logRetention?.totalDbLogs ?? 0,
    sub: '程序报错与任务日志保留 40 天',
    icon: ScrollText,
    bg: 'bg-slate-100',
    color: 'text-slate-700',
    to: '/logs'
  }
])

async function load() {
  loading.value = true
  try {
    const res = await dashboardApi.overview()
    overview.value = res.data || {}
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>
