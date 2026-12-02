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
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="username" label="账号" min-width="160">
          <template #default="{ row }">
            <span class="font-semibold text-slate-800">{{ row.username }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="role" label="角色" width="140">
          <template #default="{ row }">
            <el-tag :type="row.role === 'ROLE_ADMIN' ? 'danger' : 'info'" size="small">
              {{ row.role === 'ROLE_ADMIN' ? '管理员 (ADMIN)' : '普通用户 (USER)' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="permission" label="权限范围 (项目/执行器ID)" min-width="200">
          <template #default="{ row }">{{ row.permission || '全部' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-button link type="warning" @click="openResetPwd(row)">重置密码</el-button>
            <el-popconfirm title="确认删除该用户吗？" @confirm="handleDelete(row.id)">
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

    <!-- Create / Edit User Dialog -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑用户' : '新建用户'" width="460px">
      <el-form :model="form" label-width="95px">
        <el-form-item label="用户名" required>
          <el-input v-model="form.username" placeholder="登录账号" />
        </el-form-item>
        <el-form-item v-if="!form.id" label="初始密码" required>
          <el-input v-model="form.password" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>
        <el-form-item label="角色" required>
          <el-select v-model="form.role" class="w-full">
            <el-option label="普通用户 (ROLE_USER)" value="ROLE_USER" />
            <el-option label="系统管理员 (ROLE_ADMIN)" value="ROLE_ADMIN" />
          </el-select>
        </el-form-item>
        <el-form-item label="权限范围">
          <el-input v-model="form.permission" placeholder="可选，逗号分隔的项目/执行器 ID" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- Reset Password Dialog -->
    <el-dialog v-model="resetDialog" :title="`重置密码 · ${resetTarget?.username || ''}`" width="400px">
      <el-form label-width="80px">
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
import { userApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const tableData = ref<any[]>([])
const total = ref(0)
const query = reactive({ page: 1, size: 15, keyword: '' })

const dialogVisible = ref(false)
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
  } else {
    Object.assign(form, { id: undefined, username: '', password: '', role: 'ROLE_USER', permission: '' })
  }
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.username) return ElMessage.warning('请填写用户名')
  if (!form.id && (!form.password || form.password.length < 6)) {
    return ElMessage.warning('初始密码不能少于 6 位')
  }
  saving.value = true
  try {
    if (form.id) {
      await userApi.update(form.id, form)
      ElMessage.success('用户已更新')
    } else {
      await userApi.create(form)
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

onMounted(loadData)
</script>
