<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex items-center gap-2">
          <el-input v-model="query.keyword" placeholder="搜索用户名..." clearable class="!w-64" @keyup.enter="loadData" />
          <el-button type="primary" @click="loadData">查询</el-button>
        </div>
        <el-button type="primary" @click="openDialog()">新建用户</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="tableData" stripe>
        <el-table-column prop="id" label="ID" width="75" />
        <el-table-column prop="username" label="账号" min-width="150">
          <template #default="{ row }">
            <span class="font-semibold text-slate-800">{{ row.username }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="role" label="角色" width="160">
          <template #default="{ row }">
            <el-tag :type="row.role === 'ROLE_ADMIN' ? 'danger' : 'info'" size="small">
              {{ row.role === 'ROLE_ADMIN' ? '系统管理员 (ADMIN)' : '普通用户 (USER)' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="可见项目权限" min-width="280">
          <template #default="{ row }">
            <el-tag v-if="row.role === 'ROLE_ADMIN'" type="success" size="small" effect="plain">
              全部项目（管理员全量可见）
            </el-tag>
            <div v-else class="flex flex-wrap gap-1.5">
              <el-tag
                v-for="name in resolveProjectNames(row.permission)"
                :key="name"
                size="small"
                effect="light"
              >
                {{ name }}
              </el-tag>
              <span v-if="resolveProjectNames(row.permission).length === 0" class="text-xs text-slate-400">未分配项目</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <div class="flex items-center flex-nowrap gap-2.5 [&_.el-button]:!ml-0">
              <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
              <el-button link type="warning" @click="openResetPwd(row)">重置密码</el-button>
              <el-popconfirm title="确认删除该用户吗？" @confirm="handleDelete(row.id)">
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

    <!-- Create / Edit User Dialog -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑用户与项目权限' : '新建用户'" width="520px">
      <el-form :model="form" label-position="top">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-x-4">
          <el-form-item label="用户名" required>
            <el-input v-model="form.username" placeholder="登录账号" />
          </el-form-item>
          <el-form-item label="角色" required>
            <el-select v-model="form.role" class="w-full">
              <el-option label="普通用户 (ROLE_USER)" value="ROLE_USER" />
              <el-option label="系统管理员 (ROLE_ADMIN)" value="ROLE_ADMIN" />
            </el-select>
          </el-form-item>
        </div>

        <el-form-item v-if="!form.id" label="初始密码" required>
          <el-input v-model="form.password" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>

        <el-form-item
          v-if="form.role !== 'ROLE_ADMIN'"
          label="授权项目（可多选，至少选择 1 个项目）"
          required
        >
          <el-select
            v-model="selectedProjectIds"
            multiple
            filterable
            placeholder="请选择该用户可查看与管理的项目"
            class="w-full"
          >
            <el-option v-for="p in projects" :key="p.id" :label="`${p.name} (#${p.id})`" :value="p.id" />
          </el-select>
        </el-form-item>

        <el-alert
          v-else
          type="success"
          show-icon
          :closable="false"
          title="系统管理员默认拥有全部项目及其下所有 Addax 任务的完整管理权限。"
        />
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- Reset Password Dialog -->
    <el-dialog v-model="resetDialog" :title="`重置密码 · ${resetTarget?.username || ''}`" width="420px">
      <el-form label-position="top">
        <el-form-item label="新密码" required>
          <el-input v-model="resetNewPwd" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="confirmResetPwd">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { projectApi, userApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const tableData = ref<any[]>([])
const projects = ref<any[]>([])
const total = ref(0)
const query = reactive({ page: 1, size: 15, keyword: '' })

const dialogVisible = ref(false)
const selectedProjectIds = ref<number[]>([])
const form = reactive<any>({
  id: undefined,
  username: '',
  password: '',
  role: 'ROLE_USER',
  permission: ''
})

const resetDialog = ref(false)
const resetTarget = ref<any>(null)
const resetNewPwd = ref('')

function parsePermIds(perm?: string): number[] {
  if (!perm) return []
  return perm
    .split(/[,;\s]+/)
    .map((s) => Number(s.trim()))
    .filter((n) => Number.isFinite(n) && n > 0)
}

function resolveProjectNames(perm?: string): string[] {
  const ids = parsePermIds(perm)
  return ids.map((id) => {
    const found = projects.value.find((p) => p.id === id)
    return found ? found.name : `项目#${id}`
  })
}

async function loadData() {
  loading.value = true
  try {
    const res = await userApi.page(query)
    tableData.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  if (row) {
    Object.assign(form, { ...row, password: '' })
    selectedProjectIds.value = parsePermIds(row.permission)
  } else {
    Object.assign(form, { id: undefined, username: '', password: '', role: 'ROLE_USER', permission: '' })
    selectedProjectIds.value = projects.value.length > 0 ? [projects.value[0].id] : []
  }
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.username) return ElMessage.warning('请填写用户名')
  if (!form.id && (!form.password || form.password.length < 6)) {
    return ElMessage.warning('初始密码不能少于 6 位')
  }
  if (form.role !== 'ROLE_ADMIN' && selectedProjectIds.value.length === 0) {
    return ElMessage.warning('普通用户必须至少选择 1 个授权项目')
  }
  const payload = {
    ...form,
    permission: form.role === 'ROLE_ADMIN' ? null : selectedProjectIds.value.join(',')
  }
  saving.value = true
  try {
    if (form.id) {
      await userApi.update(form.id, payload)
      ElMessage.success('用户已更新')
    } else {
      await userApi.create(payload)
      ElMessage.success('用户已创建')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

function openResetPwd(row: any) {
  resetTarget.value = row
  resetNewPwd.value = ''
  resetDialog.value = true
}

async function confirmResetPwd() {
  if (resetNewPwd.value.length < 6) return ElMessage.warning('新密码至少 6 位')
  saving.value = true
  try {
    await userApi.resetPassword(resetTarget.value.id, resetNewPwd.value)
    ElMessage.success('密码重置成功')
    resetDialog.value = false
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await userApi.delete(id)
  ElMessage.success('用户已删除')
  loadData()
}

onMounted(async () => {
  const projRes = await projectApi.all()
  projects.value = projRes.data || []
  await loadData()
})
</script>
