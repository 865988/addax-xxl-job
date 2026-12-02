<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex flex-wrap items-center gap-2">
          <el-select v-model="query.datasource" placeholder="全部数据库" clearable class="!w-40" @change="loadData">
            <el-option label="Oracle" value="oracle" />
            <el-option label="PostgreSQL" value="postgresql" />
            <el-option label="MySQL" value="mysql" />
          </el-select>
          <el-input
            v-model="query.keyword"
            placeholder="搜索数据源名称、分组或 JDBC URL..."
            clearable
            class="!w-72"
            @keyup.enter="loadData"
          />
          <el-button type="primary" @click="loadData">查询</el-button>
        </div>
        <el-button type="primary" @click="openDialog()">新增数据源</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="tableData" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="datasourceName" label="数据源名称" min-width="160">
          <template #default="{ row }">
            <div class="font-semibold text-slate-800">{{ row.datasourceName }}</div>
            <div class="text-xs text-slate-400">{{ row.datasourceGroup }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="datasource" label="类型" width="120">
          <template #default="{ row }">
            <el-tag :type="dbTagType(row.datasource)" effect="light" size="small">
              {{ row.datasource?.toUpperCase() }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="jdbcUrl" label="JDBC URL" min-width="280" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="font-mono text-xs text-slate-700">{{ row.jdbcUrl }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="jdbcUsername" label="用户名" width="120" />
        <el-table-column prop="comments" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" :loading="testingId === row.id" @click="testSaved(row)">测试连接</el-button>
            <el-button link type="primary" @click="openMetadata(row)">元数据</el-button>
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-popconfirm title="确认删除该数据源吗？" @confirm="handleDelete(row.id)">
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

    <!-- Create / Edit Datasource Dialog -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑数据源' : '新增数据源'" width="660px">
      <el-form :model="form" label-position="top" class="space-y-1">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-5">
          <el-form-item label="数据源类型" required>
            <el-radio-group v-model="form.datasource" @change="onDbTypeChange">
              <el-radio-button value="oracle">Oracle</el-radio-button>
              <el-radio-button value="postgresql">PostgreSQL</el-radio-button>
              <el-radio-button value="mysql">MySQL</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="数据源名称" required>
            <el-input v-model="form.datasourceName" placeholder="例如：核心ERP_Oracle生产只读库" />
          </el-form-item>
        </div>

        <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-5">
          <el-form-item label="所属分组">
            <el-input v-model="form.datasourceGroup" placeholder="Default" />
          </el-form-item>
          <el-form-item v-if="hasSchemaSupport(form.datasource)" label="默认 Schema（可选）">
            <el-input v-model="form.databaseName" placeholder="例如：public / ERP" />
          </el-form-item>
        </div>

        <el-form-item label="JDBC URL" required>
          <el-input v-model="form.jdbcUrl" placeholder="jdbc:..." />
        </el-form-item>

        <el-form-item label="JDBC 驱动类">
          <el-input v-model="form.jdbcDriverClass" />
        </el-form-item>

        <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-5">
          <el-form-item label="用户名">
            <el-input v-model="form.jdbcUsername" placeholder="数据库账号" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.jdbcPassword"
              type="password"
              show-password
              :placeholder="form.id ? '留空或保持 ****** 不修改' : '采用 AES-256-GCM 加密存储'"
            />
          </el-form-item>
        </div>

        <el-form-item label="备注说明">
          <el-input v-model="form.comments" type="textarea" :rows="2" placeholder="可选，说明该数据源的业务用途" />
        </el-form-item>

        <div v-if="testBanner" class="pt-1">
          <el-alert
            :type="testBanner.success ? 'success' : 'error'"
            :title="testBanner.message"
            :description="testBanner.databaseProductName ? `${testBanner.databaseProductName} · ${testBanner.databaseProductVersion}` : ''"
            show-icon
            :closable="false"
          />
        </div>
      </el-form>
      <template #footer>
        <div class="flex items-center justify-between w-full">
          <el-button type="success" plain :loading="formTesting" @click="testFormConnection">测试连通性</el-button>
          <div class="flex items-center gap-2">
            <el-button @click="dialogVisible = false">取消</el-button>
            <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
          </div>
        </div>
      </template>
    </el-dialog>

    <!-- Metadata Inspector Drawer -->
    <el-drawer v-model="metaDrawer" :title="`元数据探查 · ${metaDs?.datasourceName || ''}`" size="640px">
      <div class="space-y-4">
        <div class="flex items-center gap-2">
          <el-select
            v-if="hasSchemaSupport(metaDs?.datasource)"
            v-model="metaSchema"
            placeholder="选择 Schema"
            filterable
            allow-create
            class="!w-48"
            @change="loadMetaTables"
          >
            <el-option v-for="s in metaSchemas" :key="s" :label="s" :value="s" />
          </el-select>
          <el-select
            v-model="metaTable"
            placeholder="选择数据表"
            filterable
            class="flex-1"
            @change="loadMetaColumns"
          >
            <el-option v-for="t in metaTables" :key="t" :label="t" :value="t" />
          </el-select>
          <el-button :loading="metaLoading" @click="loadMetaSchemas">刷新</el-button>
        </div>

        <el-table v-loading="metaLoading" :data="metaColumns" size="small" border max-height="560">
          <el-table-column prop="name" label="字段名" min-width="150">
            <template #default="{ row }">
              <span class="font-mono font-medium">{{ row.name }}</span>
              <el-tag v-if="row.primaryKey" size="small" type="warning" class="ml-1.5">PK</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="typeName" label="数据类型" width="130" />
          <el-table-column prop="columnSize" label="长度" width="80" />
          <el-table-column prop="nullable" label="可空" width="70">
            <template #default="{ row }">{{ row.nullable ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column prop="remarks" label="注释" show-overflow-tooltip />
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { datasourceApi } from '@/api'
import { hasSchemaSupport } from '@/utils/format'

const DB_DEFAULTS: Record<string, { driver: string; url: string }> = {
  oracle: {
    driver: 'oracle.jdbc.OracleDriver',
    url: 'jdbc:oracle:thin:@127.0.0.1:1521/ORCL'
  },
  postgresql: {
    driver: 'org.postgresql.Driver',
    url: 'jdbc:postgresql://127.0.0.1:5432/postgres'
  },
  mysql: {
    driver: 'com.mysql.cj.jdbc.Driver',
    url: 'jdbc:mysql://127.0.0.1:3306/test?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true'
  }
}

const loading = ref(false)
const saving = ref(false)
const testingId = ref<number | null>(null)
const formTesting = ref(false)
const testBanner = ref<any>(null)
const tableData = ref<any[]>([])
const total = ref(0)
const query = reactive({ page: 1, size: 15, keyword: '', datasource: '' })

const dialogVisible = ref(false)
const form = reactive<any>({
  id: undefined,
  datasource: 'mysql',
  datasourceName: '',
  datasourceGroup: 'Default',
  databaseName: '',
  jdbcUrl: DB_DEFAULTS.mysql.url,
  jdbcDriverClass: DB_DEFAULTS.mysql.driver,
  jdbcUsername: '',
  jdbcPassword: '',
  comments: ''
})

// Metadata drawer state
const metaDrawer = ref(false)
const metaLoading = ref(false)
const metaDs = ref<any>(null)
const metaSchemas = ref<string[]>([])
const metaSchema = ref('')
const metaTables = ref<string[]>([])
const metaTable = ref('')
const metaColumns = ref<any[]>([])

function dbTagType(type: string) {
  if (type === 'oracle') return 'warning'
  if (type === 'postgresql') return 'primary'
  return 'success'
}

async function loadData() {
  loading.value = true
  try {
    const res = await datasourceApi.page(query)
    tableData.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  testBanner.value = null
  if (row) {
    Object.assign(form, { ...row })
  } else {
    Object.assign(form, {
      id: undefined,
      datasource: 'mysql',
      datasourceName: '',
      datasourceGroup: 'Default',
      databaseName: '',
      jdbcUrl: DB_DEFAULTS.mysql.url,
      jdbcDriverClass: DB_DEFAULTS.mysql.driver,
      jdbcUsername: '',
      jdbcPassword: '',
      comments: ''
    })
  }
  dialogVisible.value = true
}

function onDbTypeChange(val: string | number | boolean | undefined) {
  const key = String(val || 'mysql')
  const def = DB_DEFAULTS[key]
  if (!hasSchemaSupport(key)) {
    form.databaseName = ''
  }
  if (def && !form.id) {
    form.jdbcDriverClass = def.driver
    form.jdbcUrl = def.url
  } else if (def) {
    form.jdbcDriverClass = def.driver
  }
}

async function testFormConnection() {
  formTesting.value = true
  testBanner.value = null
  try {
    const res = await datasourceApi.test(form)
    testBanner.value = res.data
  } finally {
    formTesting.value = false
  }
}

async function testSaved(row: any) {
  testingId.value = row.id
  try {
    const res = await datasourceApi.testById(row.id)
    if (res.data.success) {
      ElMessage.success(`${row.datasourceName}: ${res.data.message} (${res.data.databaseProductName || ''})`)
    } else {
      ElMessage.error(`${row.datasourceName}: ${res.data.message}`)
    }
  } finally {
    testingId.value = null
  }
}

async function handleSave() {
  if (!form.datasourceName || !form.jdbcUrl) {
    ElMessage.warning('请填写数据源名称与 JDBC URL')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await datasourceApi.update(form.id, form)
      ElMessage.success('数据源已更新')
    } else {
      await datasourceApi.create(form)
      ElMessage.success('数据源已创建')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await datasourceApi.delete(id)
  ElMessage.success('数据源已删除')
  loadData()
}

async function openMetadata(row: any) {
  metaDs.value = row
  metaSchemas.value = []
  metaSchema.value = ''
  metaTables.value = []
  metaTable.value = ''
  metaColumns.value = []
  metaDrawer.value = true
  await loadMetaSchemas()
}

async function loadMetaSchemas() {
  if (!metaDs.value) return
  if (!hasSchemaSupport(metaDs.value.datasource)) {
    metaSchemas.value = []
    metaSchema.value = ''
    await loadMetaTables()
    return
  }
  metaLoading.value = true
  try {
    const res = await datasourceApi.schemas(metaDs.value.id)
    metaSchemas.value = res.data || []
    if (metaSchemas.value.length > 0 && !metaSchema.value) {
      metaSchema.value = metaSchemas.value[0]
      await loadMetaTables()
    }
  } finally {
    metaLoading.value = false
  }
}

async function loadMetaTables() {
  if (!metaDs.value) return
  metaLoading.value = true
  try {
    const res = await datasourceApi.tables(metaDs.value.id, metaSchema.value)
    metaTables.value = res.data || []
    metaTable.value = ''
    metaColumns.value = []
  } finally {
    metaLoading.value = false
  }
}

async function loadMetaColumns() {
  if (!metaDs.value || !metaTable.value) return
  metaLoading.value = true
  try {
    const res = await datasourceApi.columns(metaDs.value.id, metaSchema.value, metaTable.value)
    metaColumns.value = res.data || []
  } finally {
    metaLoading.value = false
  }
}

onMounted(loadData)
</script>
