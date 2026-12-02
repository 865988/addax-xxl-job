<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex flex-wrap items-center gap-2">
          <el-select v-model="query.projectId" placeholder="全部项目" clearable class="!w-48" @change="loadData">
            <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
          <el-input v-model="query.keyword" placeholder="搜索模板名称..." clearable class="!w-64" @keyup.enter="loadData" />
          <el-button type="primary" @click="loadData">查询</el-button>
        </div>
        <el-button type="primary" @click="openDialog()">新建任务模板</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="tableData" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="jobDesc" label="模板名称" min-width="200">
          <template #default="{ row }">
            <span class="font-semibold text-slate-800">{{ row.jobDesc }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="projectName" label="所属项目" width="160" />
        <el-table-column prop="jvmParam" label="默认 JVM 参数" width="170">
          <template #default="{ row }">
            <code class="text-xs bg-slate-100 px-2 py-0.5 rounded">{{ row.jvmParam || '-' }}</code>
          </template>
        </el-table-column>
        <el-table-column prop="executorTimeout" label="超时(分钟)" width="100" />
        <el-table-column prop="executorFailRetryCount" label="重试次数" width="90" />
        <el-table-column prop="jobCron" label="参考 CRON" width="140">
          <template #default="{ row }">
            <span class="font-mono text-xs text-slate-600">{{ row.jobCron }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" @click="router.push({ path: '/build/single', query: { templateId: row.id } })">
              使用构建
            </el-button>
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-popconfirm title="确认删除该模板吗？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button link type="danger">删除</el-button>
              </template>
            </el-popconfirm>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑任务模板' : '新建任务模板'" width="760px">
      <el-form :model="form" label-width="110px">
        <div class="grid grid-cols-2 gap-3">
          <el-form-item label="模板名称" required>
            <el-input v-model="form.jobDesc" placeholder="例如：核心大表全量同步模板(6通道)" />
          </el-form-item>
          <el-form-item label="所属项目">
            <el-select v-model="form.projectId" placeholder="选择项目" class="w-full" clearable>
              <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
            </el-select>
          </el-form-item>
        </div>

        <div class="grid grid-cols-2 gap-3">
          <el-form-item label="默认 JVM 参数">
            <el-input v-model="form.jvmParam" placeholder="-Xms1G -Xmx2G" />
          </el-form-item>
          <el-form-item label="参考 CRON">
            <el-input v-model="form.jobCron" placeholder="0 0 2 * * ? (调度由XXL-JOB负责)" />
          </el-form-item>
        </div>

        <div class="grid grid-cols-3 gap-3">
          <el-form-item label="超时(分钟)">
            <el-input-number v-model="form.executorTimeout" :min="0" :max="1440" class="!w-full" />
          </el-form-item>
          <el-form-item label="失败重试">
            <el-input-number v-model="form.executorFailRetryCount" :min="0" :max="10" class="!w-full" />
          </el-form-item>
          <el-form-item label="报警邮箱">
            <el-input v-model="form.alarmEmail" placeholder="可选" />
          </el-form-item>
        </div>

        <el-form-item label="默认 Setting JSON">
          <div class="w-full">
            <JsonEditor v-model="form.jobJson" height="240px" title="Addax Setting 模板" filename="template_setting.json" />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存模板</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { projectApi, templateApi } from '@/api'
import JsonEditor from '@/components/JsonEditor.vue'

const DEFAULT_SETTING = JSON.stringify(
  {
    job: {
      setting: {
        speed: { channel: 3, byte: -1 },
        errorLimit: { record: 0, percentage: 0.02 }
      }
    }
  },
  null,
  2
)

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const projects = ref<any[]>([])
const tableData = ref<any[]>([])
const total = ref(0)
const query = reactive<{ page: number; size: number; projectId?: number; keyword: string }>({
  page: 1,
  size: 15,
  projectId: undefined,
  keyword: ''
})

const dialogVisible = ref(false)
const form = reactive<any>({
  id: undefined,
  jobDesc: '',
  projectId: undefined,
  jobCron: '0 0 2 * * ?',
  jvmParam: '-Xms1G -Xmx2G',
  executorTimeout: 30,
  executorFailRetryCount: 1,
  alarmEmail: '',
  jobJson: DEFAULT_SETTING
})

async function loadData() {
  loading.value = true
  try {
    const res = await templateApi.page(query)
    tableData.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  if (row) {
    Object.assign(form, { ...row, jobJson: row.jobJson || DEFAULT_SETTING })
  } else {
    Object.assign(form, {
      id: undefined,
      jobDesc: '',
      projectId: projects.value[0]?.id,
      jobCron: '0 0 2 * * ?',
      jvmParam: '-Xms1G -Xmx2G',
      executorTimeout: 30,
      executorFailRetryCount: 1,
      alarmEmail: '',
      jobJson: DEFAULT_SETTING
    })
  }
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.jobDesc.trim()) {
    ElMessage.warning('请填写模板名称')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await templateApi.update(form.id, form)
      ElMessage.success('模板已更新')
    } else {
      await templateApi.create(form)
      ElMessage.success('模板创建成功')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await templateApi.delete(id)
  ElMessage.success('模板已删除')
  loadData()
}

onMounted(async () => {
  const res = await projectApi.all()
  projects.value = res.data || []
  await loadData()
})
</script>
