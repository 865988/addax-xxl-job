<template>
  <div class="min-h-screen grid grid-cols-1 lg:grid-cols-12 bg-slate-50">
    <!-- Left Brand Panel -->
    <div class="hidden lg:flex lg:col-span-7 bg-slate-900 text-white p-12 flex-col justify-between relative overflow-hidden">
      <div class="relative z-10">
        <div class="inline-flex items-center gap-3 mb-10">
          <div class="w-10 h-10 rounded-xl bg-blue-600 flex items-center justify-center">
            <Workflow class="w-5 h-5 text-white" />
          </div>
          <div>
            <div class="text-lg font-semibold tracking-tight">Addax Flow</div>
            <div class="text-xs text-slate-400">Spring Boot 4.2 · XXL-JOB Executor · Vue 3</div>
          </div>
        </div>

        <h1 class="text-3xl font-semibold leading-tight tracking-tight max-w-xl mb-5">
          统一管理 Oracle / PostgreSQL / MySQL 异构数据同步任务
        </h1>
        <p class="text-slate-300 text-sm leading-relaxed max-w-lg mb-10">
          作为标准 XXL-JOB 执行器无缝接入调度中心，提供数据源连通性探查、单个/批量 Addax job_json 可视化构建、手动试运行校验与 40 天全链路日志留存。
        </p>

        <div class="grid grid-cols-2 gap-4 max-w-lg">
          <div class="p-4 rounded-xl bg-slate-800/70 border border-slate-700/80">
            <div class="text-sm font-medium text-white mb-1">3×3 异构互通构建</div>
            <div class="text-xs text-slate-400">Oracle / PostgreSQL / MySQL 任意两两组合，自动适配 writeMode 与会话参数</div>
          </div>
          <div class="p-4 rounded-xl bg-slate-800/70 border border-slate-700/80">
            <div class="text-sm font-medium text-white mb-1">标准 XXL-JOB 执行器</div>
            <div class="text-xs text-slate-400">调度规则由 XXL-JOB 负责，本平台专注连通性测试、手动验证与 40 天日志管理</div>
          </div>
        </div>
      </div>

      <div class="text-xs text-slate-500 relative z-10">
        Compatible with datax-web schema · Addax &amp; XXL-JOB 3.5
      </div>
    </div>

    <!-- Right Login Form -->
    <div class="lg:col-span-5 flex items-center justify-center p-8">
      <div class="w-full max-w-md bg-white p-8 rounded-2xl border border-slate-200 shadow-sm">
        <div class="mb-7">
          <h2 class="text-2xl font-semibold text-slate-900 mb-1.5">登录控制台</h2>
          <p class="text-sm text-slate-500">请输入您的账号凭证以进入数据同步管理平台</p>
        </div>

        <el-form :model="form" label-position="top" @submit.prevent="handleLogin">
          <el-form-item label="用户名">
            <el-input v-model="form.username" size="large" placeholder="请输入用户名" autocomplete="username" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              size="large"
              type="password"
              show-password
              placeholder="请输入密码"
              autocomplete="current-password"
              @keyup.enter="handleLogin"
            />
          </el-form-item>

          <el-button
            type="primary"
            size="large"
            class="w-full mt-2"
            :loading="loading"
            @click="handleLogin"
          >
            登录系统
          </el-button>
        </el-form>

        <div class="mt-6 pt-5 border-t border-slate-100 text-xs text-slate-500 flex items-center justify-between">
          <span>默认管理员账号</span>
          <code class="px-2 py-0.5 rounded bg-slate-100 text-slate-700 font-mono">admin / 123456</code>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Workflow } from 'lucide-vue-next'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)

const form = reactive({
  username: 'admin',
  password: ''
})

async function handleLogin() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    await auth.login(form.username, form.password)
    ElMessage.success('登录成功')
    router.replace('/dashboard')
  } finally {
    loading.value = false
  }
}
</script>
