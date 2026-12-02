<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex flex-wrap items-center gap-2">
          <el-select v-model="query.flag" placeholder="全部状态" clearable class="!w-32" @change="loadData">
            <el-option label="启用中" :value="1" />
            <el-option label="已停用" :value="0" />
          </el-select>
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
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="name" label="项目名称" min-width="180">
          <template #default="{ row }">
            <div class="font-semibold text-slate-800">{{ row.name }}</div>
            <div class="text-xs text-slate-400 truncate">{{ row.description || '暂无描述' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <el-tag :type="row.flag === 1 ? 'success' : 'info'" size="small">
              {{ row.flag === 1 ? '启用中' : '已停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="关联任务" width="110">
          <template #default="{ row }">
            <el-link type="primary" @click="router.push({ path: '/jobs', query: { projectId: row.id } })">
              {{ row.jobCount ?? 0 }} 个任务
            </el-link>
          </template>
        </el-table-column>
        <el-table-column prop="templateCount" label="模板数" width="85" />
        <el-table-column label="授权成员" width="100">
          <template #default="{ row }">
            <span class="text-slate-700 font-medium">{{ row.memberCount ?? 1 }} 人</span>
          </template>
        </el-table-column>
        <el-table-column prop="creatorName" label="创建人" width="100" />
        <el-table-column label="创建时间" width="165">
          <template #default="{ row }">
            <span class="text-xs font-mono text-slate-600">{{ formatDateTime(row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="270" fixed="right">
          <template #default="{ row }">
            <div class="flex items-center flex-nowrap gap-2.5 [&_.el-button]:!ml-0">
              <el-button
                v-if="row.flag === 1"
                link
                type="success"
                @click="router.push({ path: '/build/single', query: { projectId: row.id } })"
              >
                新建任务
              </el-button>
              <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
              <el-button link :type="row.flag === 1 ? 'warning' : 'success'" @click="toggleFlag(row)">
                {{ row.flag === 1 ? '停用' : '启用' }}
              </el-button>
              <el-popconfirm title="确认彻底删除该项目吗？（有关联任务时无法删除）" @confirm="handleDelete(row.id)">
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑项目' : '新建项目'" width="500px">
      <el-form :model="form" label-position="top">
        <el-form-item label="项目名称" required>
          <el-input v-model="form.name" placeholder="例如：核心交易数仓同步" />
        </el-form-item>
        <el-form-item label="项目描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="说明该项目负责的数据同步业务范围与归属团队" />
        </el-form-item>
        <el-form-item v-if="form.id" label="项目状态">
          <el-radio-group v-model="form.flag">
            <el-radio-button :value="1">启用中</el-radio-button>
            <el-radio-button :value="0">已停用</el-radio-button>
          </el-radio-group>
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
import { formatDateTime } from '@/utils/format'

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const tableData = ref<any[]>([])
const total = ref(0)
const query = reactive<{ page: number; size: number; keyword: string; flag?: number }>({
  page: 1,
  size: 15,
  keyword: '',
  flag: undefined
})

const dialogVisible = ref(false)
const form = reactive<{ id?: number; name: string; description: string; flag: number }>({
  id: undefined,
  name: '',
  description: '',
  flag: 1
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
  form.flag = row?.flag ?? 1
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

async function toggleFlag(row: any) {
  const nextFlag = row.flag === 1 ? 0 : 1
  await projectApi.update(row.id, { ...row, flag: nextFlag })
  ElMessage.success(nextFlag === 1 ? '项目已启用' : '项目已停用')
  loadData()
}

async function handleDelete(id: number) {
  await projectApi.delete(id)
  ElMessage.success('已删除项目')
  loadData()
}

onMounted(loadData)
</script>
