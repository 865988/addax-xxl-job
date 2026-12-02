<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex items-center gap-2">
          <el-input
            v-model="query.keyword"
            placeholder="搜索项目名称或描述..."
            clearable
            class="!w-64"
            @keyup.enter="loadData"
          />
          <el-button type="primary" @click="loadData">查询</el-button>
        </div>
        <el-button type="primary" @click="openDialog()">新建项目</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="tableData" stripe>
        <el-table-column prop="id" label="ID" width="75" />
        <el-table-column prop="name" label="项目名称" min-width="180">
          <template #default="{ row }">
            <span class="font-semibold text-slate-800">{{ row.name }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="项目描述" min-width="240" show-overflow-tooltip />
        <el-table-column prop="jobCount" label="关联任务" width="110">
          <template #default="{ row }">
            <el-link type="primary" @click="router.push({ path: '/jobs', query: { projectId: row.id } })">
              {{ row.jobCount ?? 0 }} 个任务
            </el-link>
          </template>
        </el-table-column>
        <el-table-column prop="templateCount" label="关联模板" width="100">
          <template #default="{ row }">
            <span>{{ row.templateCount ?? 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="creatorName" label="创建人" width="110" />
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-popconfirm title="确认停用并删除该项目吗？" @confirm="handleDelete(row.id)">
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑项目' : '新建项目'" width="480px">
      <el-form :model="form" label-width="88px">
        <el-form-item label="项目名称" required>
          <el-input v-model="form.name" placeholder="例如：核心交易数仓同步" />
        </el-form-item>
        <el-form-item label="项目描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="说明该项目负责的数据同步业务范围" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { projectApi } from '@/api'

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const tableData = ref<any[]>([])
const total = ref(0)
const query = reactive({ page: 1, size: 15, keyword: '' })

const dialogVisible = ref(false)
const form = reactive<{ id?: number; name: string; description: string }>({
  id: undefined,
  name: '',
  description: ''
})

async function loadData() {
  loading.value = true
  try {
    const res = await projectApi.page(query)
    tableData.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  form.id = row?.id
  form.name = row?.name || ''
  form.description = row?.description || ''
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写项目名称')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await projectApi.update(form.id, form)
      ElMessage.success('项目已更新')
    } else {
      await projectApi.create(form)
      ElMessage.success('项目创建成功')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await projectApi.delete(id)
  ElMessage.success('已删除项目')
  loadData()
}

onMounted(loadData)
</script>
