<template>
  <div class="flex h-screen w-screen overflow-hidden bg-slate-50">
    <!-- Sidebar -->
    <aside
      :class="[
        'flex flex-col bg-slate-900 text-slate-200 transition-all duration-200 shrink-0 border-r border-slate-800',
        collapsed ? 'w-16' : 'w-60'
      ]"
    >
      <div class="h-14 flex items-center gap-2.5 px-4 border-b border-slate-800">
        <div class="w-8 h-8 rounded-lg bg-blue-600 flex items-center justify-center shrink-0">
          <Workflow class="w-4 h-4 text-white" />
        </div>
        <div v-if="!collapsed" class="overflow-hidden">
          <div class="text-sm font-semibold text-white tracking-tight truncate">Addax Flow</div>
          <div class="text-[11px] text-slate-400 truncate">XXL-JOB 执行器控制台</div>
        </div>
      </div>

      <nav class="flex-1 overflow-y-auto py-3 px-2 space-y-1">
        <router-link
          v-for="item in visibleMenus"
          :key="item.path"
          :to="item.path"
          :class="[
            'flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-colors',
            route.path === item.path
              ? 'bg-blue-600 text-white'
              : 'text-slate-300 hover:bg-slate-800 hover:text-white'
          ]"
        >
          <component :is="item.icon" class="w-4 h-4 shrink-0" />
          <span v-if="!collapsed" class="truncate">{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="p-3 border-t border-slate-800">
        <button
          class="w-full flex items-center justify-center gap-2 py-2 rounded-lg text-xs text-slate-400 hover:text-white hover:bg-slate-800 transition-colors cursor-pointer"
          @click="collapsed = !collapsed"
        >
          <PanelLeftClose v-if="!collapsed" class="w-4 h-4" />
          <PanelLeftOpen v-else class="w-4 h-4" />
          <span v-if="!collapsed">收起导航栏</span>
        </button>
      </div>
    </aside>

    <!-- Main Container -->
    <div class="flex-1 flex flex-col min-w-0 overflow-hidden">
      <header class="h-14 bg-white border-b border-slate-200 px-6 flex items-center justify-between shrink-0">
        <div class="flex items-center gap-3">
          <h1 class="text-base font-semibold text-slate-900 m-0">{{ route.meta.title || '控制台' }}</h1>
          <span class="hidden sm:inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-medium bg-slate-100 text-slate-600 border border-slate-200">
            Handler: addaxJobHandler · 日志保留 40 天
          </span>
        </div>

        <div class="flex items-center gap-3">
          <el-dropdown trigger="click" @command="handleUserCommand">
            <div class="flex items-center gap-2 px-2.5 py-1.5 rounded-lg hover:bg-slate-100 cursor-pointer transition-colors">
              <div class="w-7 h-7 rounded-full bg-blue-100 text-blue-700 font-semibold text-xs flex items-center justify-center">
                {{ (auth.user?.username || 'A').slice(0, 1).toUpperCase() }}
              </div>
              <div class="text-left leading-tight">
                <div class="text-xs font-semibold text-slate-800">{{ auth.user?.username }}</div>
                <div class="text-[11px] text-slate-500">{{ auth.isAdmin ? '管理员' : '普通用户' }}</div>
              </div>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password">修改密码</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="flex-1 overflow-y-auto p-6">
        <router-view />
      </main>
    </div>

    <!-- Change Password Dialog -->
    <el-dialog v-model="pwdDialogVisible" title="修改当前账号密码" width="420px">
      <el-form :model="pwdForm" label-width="88px">
        <el-form-item label="原密码" required>
          <el-input v-model="pwdForm.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码" required>
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSubmitting" @click="submitChangePassword">保存修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  LayoutDashboard,
  FolderKanban,
  Database,
  FileCode2,
  ListChecks,
  Wand2,
  Layers,
  ScrollText,
  Users,
  Workflow,
  PanelLeftClose,
  PanelLeftOpen
} from 'lucide-vue-next'
import { useAuthStore } from '@/stores/auth'
import { authApi } from '@/api'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const collapsed = ref(false)

const menus = [
  { path: '/dashboard', label: '总览仪表盘', icon: LayoutDashboard },
  { path: '/projects', label: '项目管理', icon: FolderKanban },
  { path: '/datasources', label: '数据源管理', icon: Database },
  { path: '/templates', label: '任务模板', icon: FileCode2 },
  { path: '/jobs', label: 'Job JSON 管理', icon: ListChecks },
  { path: '/build/single', label: '单个构建', icon: Wand2 },
  { path: '/build/batch', label: '批量构建', icon: Layers },
  { path: '/logs', label: '执行日志管理', icon: ScrollText },
  { path: '/users', label: '用户管理', icon: Users, adminOnly: true }
]

const visibleMenus = computed(() => menus.filter((m) => !m.adminOnly || auth.isAdmin))

const pwdDialogVisible = ref(false)
const pwdSubmitting = ref(false)
const pwdForm = reactive({ oldPassword: '', newPassword: '' })

function handleUserCommand(cmd: string) {
  if (cmd === 'password') {
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdDialogVisible.value = true
  } else if (cmd === 'logout') {
    auth.logout()
    router.replace('/login')
  }
}

async function submitChangePassword() {
  if (!pwdForm.oldPassword || pwdForm.newPassword.length < 6) {
    ElMessage.warning('请输入原密码及至少 6 位新密码')
    return
  }
  pwdSubmitting.value = true
  try {
    await authApi.changePassword(pwdForm)
    ElMessage.success('密码修改成功，请重新登录')
    pwdDialogVisible.value = false
    auth.logout()
    router.replace('/login')
  } finally {
    pwdSubmitting.value = false
  }
}
</script>
