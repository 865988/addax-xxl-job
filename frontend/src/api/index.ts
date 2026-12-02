import request, { type ApiResponse, type PageResult } from '@/utils/request'

export const authApi = {
  login: (data: { username: string; password: string }) =>
    request.post<any, ApiResponse<any>>('/auth/login', data),
  me: () => request.get<any, ApiResponse<any>>('/auth/me'),
  changePassword: (data: { oldPassword: string; newPassword: string }) =>
    request.post<any, ApiResponse<void>>('/auth/change-password', data)
}

export const dashboardApi = {
  overview: () => request.get<any, ApiResponse<any>>('/dashboard/overview')
}

export const projectApi = {
  page: (params: any) => request.get<any, ApiResponse<PageResult>>('/projects', { params }),
  all: () => request.get<any, ApiResponse<any[]>>('/projects/all'),
  create: (data: any) => request.post<any, ApiResponse<any>>('/projects', data),
  update: (id: number, data: any) => request.put<any, ApiResponse<any>>(`/projects/${id}`, data),
  delete: (id: number) => request.delete<any, ApiResponse<void>>(`/projects/${id}`)
}

export const datasourceApi = {
  page: (params: any) => request.get<any, ApiResponse<PageResult>>('/datasources', { params }),
  all: (datasource?: string) =>
    request.get<any, ApiResponse<any[]>>('/datasources/all', { params: datasource ? { datasource } : {} }),
  create: (data: any) => request.post<any, ApiResponse<any>>('/datasources', data),
  update: (id: number, data: any) => request.put<any, ApiResponse<any>>(`/datasources/${id}`, data),
  delete: (id: number) => request.delete<any, ApiResponse<void>>(`/datasources/${id}`),
  test: (data: any) => request.post<any, ApiResponse<any>>('/datasources/test', data),
  testById: (id: number) => request.post<any, ApiResponse<any>>(`/datasources/${id}/test`),
  schemas: (id: number) => request.get<any, ApiResponse<string[]>>(`/datasources/${id}/schemas`),
  tables: (id: number, schema?: string) =>
    request.get<any, ApiResponse<string[]>>(`/datasources/${id}/tables`, { params: { schema } }),
  columns: (id: number, schema: string | undefined, table: string) =>
    request.get<any, ApiResponse<any[]>>(`/datasources/${id}/columns`, { params: { schema, table } }),
  parseSqlColumns: (id: number, querySql: string) =>
    request.post<any, ApiResponse<any[]>>(`/datasources/${id}/parse-sql-columns`, { querySql })
}

export const templateApi = {
  page: (params: any) => request.get<any, ApiResponse<PageResult>>('/templates', { params }),
  all: (projectId?: number) =>
    request.get<any, ApiResponse<any[]>>('/templates/all', { params: projectId ? { projectId } : {} }),
  create: (data: any) => request.post<any, ApiResponse<any>>('/templates', data),
  update: (id: number, data: any) => request.put<any, ApiResponse<any>>(`/templates/${id}`, data),
  delete: (id: number) => request.delete<any, ApiResponse<void>>(`/templates/${id}`)
}

export const jobApi = {
  page: (params: any) => request.get<any, ApiResponse<PageResult>>('/jobs', { params }),
  get: (id: number) => request.get<any, ApiResponse<any>>(`/jobs/${id}`),
  create: (data: any) => request.post<any, ApiResponse<any>>('/jobs', data),
  update: (id: number, data: any) => request.put<any, ApiResponse<any>>(`/jobs/${id}`, data),
  clone: (id: number) => request.post<any, ApiResponse<any>>(`/jobs/${id}/clone`),
  delete: (id: number) => request.delete<any, ApiResponse<void>>(`/jobs/${id}`),
  batchDelete: (ids: number[]) => request.post<any, ApiResponse<void>>('/jobs/batch-delete', ids),
  batchChangeProject: (jobIds: number[], projectId: number) =>
    request.post<any, ApiResponse<{ updated: number }>>('/jobs/batch-project', { jobIds, projectId }),
  validateJson: (jobJson: string) =>
    request.post<any, ApiResponse<string>>('/jobs/validate-json', { jobJson }),
  manualRun: (id: number, data?: { replaceParam?: string; jvmParam?: string }) =>
    request.post<any, ApiResponse<any>>(`/jobs/${id}/run`, data || {}),
  logs: (id: number, params?: any) =>
    request.get<any, ApiResponse<PageResult>>(`/jobs/${id}/logs`, { params }),
  xxlJobGuide: (id: number) => request.get<any, ApiResponse<any>>(`/jobs/${id}/xxl-job-guide`)
}

export const buildApi = {
  previewSingle: (data: any) => request.post<any, ApiResponse<string>>('/build/preview-single', data),
  buildSingle: (data: any) => request.post<any, ApiResponse<any>>('/build/single', data),
  previewBatch: (data: any) => request.post<any, ApiResponse<any>>('/build/preview-batch', data),
  buildBatch: (data: any) => request.post<any, ApiResponse<any>>('/build/batch', data)
}

export const logApi = {
  page: (params: any) => request.get<any, ApiResponse<PageResult>>('/logs', { params }),
  detail: (id: number) => request.get<any, ApiResponse<any>>(`/logs/${id}`),
  retention: () => request.get<any, ApiResponse<any>>('/logs/retention'),
  cleanup: (days?: number) =>
    request.post<any, ApiResponse<any>>('/logs/cleanup', null, { params: days ? { days } : {} })
}

export const userApi = {
  page: (params: any) => request.get<any, ApiResponse<PageResult>>('/users', { params }),
  create: (data: any) => request.post<any, ApiResponse<any>>('/users', data),
  update: (id: number, data: any) => request.put<any, ApiResponse<any>>(`/users/${id}`, data),
  resetPassword: (id: number, password: string) =>
    request.post<any, ApiResponse<void>>(`/users/${id}/reset-password`, { password }),
  delete: (id: number) => request.delete<any, ApiResponse<void>>(`/users/${id}`)
}
