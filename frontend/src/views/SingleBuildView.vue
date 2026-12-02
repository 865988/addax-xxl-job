<template>
  <div class="space-y-4">
    <!-- Top Stepper Card -->
    <el-card shadow="never">
      <div class="flex flex-wrap items-center justify-between gap-2 mb-4">
        <div>
          <div class="text-base font-semibold text-slate-900">单个构建 Addax Job JSON</div>
          <div class="text-xs text-slate-500 mt-0.5">
            选择源端与目标端表字段 → 按勾选顺序完成字段映射 → 生成默认配置的 Addax JSON 预览修改并保存
          </div>
        </div>
        <el-tag type="info" effect="plain" class="font-mono">
          {{ readerTypeLabel }} → {{ writerTypeLabel }}
        </el-tag>
      </div>

      <el-steps :active="step" finish-status="success" align-center>
        <el-step title="步骤 1" description="构建 Reader" />
        <el-step title="步骤 2" description="构建 Writer" />
        <el-step title="步骤 3" description="字段映射" />
        <el-step title="步骤 4" description="构建与保存" />
      </el-steps>
    </el-card>

    <!-- Main Wizard Body -->
    <el-card shadow="never">
      <!-- ==================== STEP 1: READER ==================== -->
      <div v-show="step === 0" class="max-w-5xl mx-auto">
        <el-form :model="form" label-position="top" class="space-y-2">
          <!-- Mandatory Project Ownership Bar -->
          <div class="p-4 rounded-xl bg-blue-50/70 border border-blue-200/80 grid grid-cols-1 md:grid-cols-12 gap-x-5 items-center mb-2">
            <div class="md:col-span-5">
              <el-form-item label="归属项目（必选，决定该 job_json 的项目归属与可见权限）" required class="!mb-0">
                <el-select v-model="form.projectId" placeholder="请先选择任务所属项目" class="w-full" filterable>
                  <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
                </el-select>
              </el-form-item>
            </div>
            <div class="md:col-span-7 text-xs text-blue-900/80 leading-relaxed pt-2 md:pt-5">
              每个构建生成的 <code class="px-1 py-0.5 bg-white rounded border border-blue-200">job_json</code> 都必须归属于指定项目；保存后亦可在「Job JSON 管理」中随时调整项目归属。
            </div>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-3 gap-x-5">
            <el-form-item label="数据库源" required>
              <el-select
                v-model="form.readerDatasourceId"
                placeholder="请选择源数据源"
                class="w-full"
                filterable
                @change="onReaderDsChange"
              >
                <el-option
                  v-for="ds in datasources"
                  :key="ds.id"
                  :label="`[${ds.datasource.toUpperCase()}] ${ds.datasourceName}`"
                  :value="ds.id"
                />
              </el-select>
            </el-form-item>

            <el-form-item label="Schema">
              <div class="flex gap-2 w-full">
                <el-select
                  v-model="form.readerSchema"
                  :disabled="!readerHasSchema"
                  :placeholder="readerHasSchema ? '请选择或搜索 Schema' : '当前数据库无 Schema'"
                  filterable
                  allow-create
                  default-first-option
                  clearable
                  class="flex-1"
                  @change="loadReaderTables"
                >
                  <el-option v-for="s in readerSchemas" :key="s" :label="s" :value="s" />
                </el-select>
                <el-button v-if="readerHasSchema" :loading="loadingReaderMeta" @click="loadReaderSchemas">刷新</el-button>
              </div>
            </el-form-item>

            <el-form-item label="数据库表名" :required="!form.querySql?.trim()">
              <div class="flex gap-2 w-full">
                <el-select
                  v-model="form.readerTable"
                  placeholder="下拉选择或输入关键词搜索表名"
                  filterable
                  allow-create
                  default-first-option
                  clearable
                  class="flex-1"
                  @change="onReaderTableChange"
                >
                  <el-option v-for="t in readerTables" :key="t" :label="t" :value="t" />
                </el-select>
                <el-button :loading="loadingReaderMeta" @click="loadReaderTables">探查表</el-button>
              </div>
            </el-form-item>
          </div>

          <!-- Optional Custom SQL + Parse Columns -->
          <el-form-item label="SQL 语句（可选，多表关联查询时填写；填写后自动以 querySql 模式执行）">
            <div class="flex items-start gap-3 w-full">
              <el-input
                v-model="form.querySql"
                type="textarea"
                :rows="3"
                placeholder="sql 查询，一般用于多表关联查询时才用，例如：SELECT a.id, a.name FROM orders a JOIN users b ON a.uid = b.id"
                class="flex-1"
              />
              <el-button type="primary" :loading="parsingSql" @click="parseQuerySqlColumns">解析字段</el-button>
            </div>
          </el-form-item>

          <!-- Reader Fields Checkbox Area -->
          <div class="rounded-xl border border-slate-200 bg-slate-50/70 p-4 space-y-3">
            <div class="flex flex-wrap items-center justify-between gap-2">
              <div class="flex items-center gap-3">
                <span class="text-sm font-semibold text-slate-800">表所有字段</span>
                <el-checkbox
                  :model-value="readerAllChecked"
                  :indeterminate="readerIndeterminate"
                  :disabled="readerAvailableFields.length === 0"
                  @change="toggleReaderAll"
                >
                  全选（已选 {{ form.readerColumns.length }} / {{ readerAvailableFields.length }}）
                </el-checkbox>
              </div>
              <div class="flex items-center gap-2">
                <el-input v-model="readerFieldSearch" size="small" placeholder="筛选字段..." clearable class="!w-40" />
                <el-input
                  v-model="manualReaderField"
                  size="small"
                  placeholder="手工添加字段（逗号分隔）"
                  class="!w-48"
                  @keyup.enter="addManualReaderFields"
                />
                <el-button size="small" @click="addManualReaderFields">添加</el-button>
              </div>
            </div>

            <div v-if="filteredReaderFields.length > 0" class="max-h-52 overflow-y-auto pr-1">
              <el-checkbox-group v-model="form.readerColumns" class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-2">
                <el-checkbox
                  v-for="col in filteredReaderFields"
                  :key="col.name"
                  :value="col.name"
                  class="!mr-0 bg-white border border-slate-200 rounded-lg px-2.5 py-1.5 hover:border-blue-300"
                >
                  <span class="font-mono text-xs text-slate-800">{{ col.name }}</span>
                  <span v-if="col.primaryKey" class="ml-1 text-[10px] font-semibold text-amber-600">PK</span>
                </el-checkbox>
              </el-checkbox-group>
            </div>
            <div v-else class="text-xs text-slate-400 py-4 text-center">
              请选择源表（或填写 SQL 点击「解析字段」），下方将展示全部字段供勾选；如源库暂不可达，也可在右上角手工添加字段，或留空默认使用 <code>*</code>。
            </div>
          </div>

          <!-- Extra Rich Reader Parameters -->
          <div class="grid grid-cols-1 md:grid-cols-3 gap-x-5 pt-2">
            <el-form-item label="切分字段 (splitPk)">
              <el-input v-model="form.splitPk" placeholder="切分主键，如 id（数值型）" />
            </el-form-item>
            <el-form-item label="每次拉取行数 (fetchSize)">
              <el-input-number v-model="form.fetchSize" :min="100" :max="50000" class="!w-full" />
            </el-form-item>
            <el-form-item label="自动主键切分 (autoPk)">
              <el-switch v-model="form.autoPk" active-text="开启" inactive-text="关闭" />
            </el-form-item>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-5">
            <el-form-item label="where 条件（不需要加 WHERE 关键字）">
              <el-input
                v-model="form.where"
                type="textarea"
                :rows="2"
                placeholder="例如：update_time >= '${inc_start_time}' AND status = 1"
              />
            </el-form-item>
            <el-form-item label="Reader preSql（可选，多条按换行分隔）">
              <el-input v-model="readerPreSqlText" type="textarea" :rows="2" placeholder="读取前执行语句（可选）" />
            </el-form-item>
          </div>
        </el-form>
      </div>

      <!-- ==================== STEP 2: WRITER ==================== -->
      <div v-show="step === 1" class="max-w-5xl mx-auto">
        <el-form :model="form" label-position="top" class="space-y-2">
          <div class="grid grid-cols-1 md:grid-cols-3 gap-x-5">
            <el-form-item label="数据库源" required>
              <el-select
                v-model="form.writerDatasourceId"
                placeholder="请选择目标数据源"
                class="w-full"
                filterable
                @change="onWriterDsChange"
              >
                <el-option
                  v-for="ds in datasources"
                  :key="ds.id"
                  :label="`[${ds.datasource.toUpperCase()}] ${ds.datasourceName}`"
                  :value="ds.id"
                />
              </el-select>
            </el-form-item>

            <el-form-item label="Schema">
              <div class="flex gap-2 w-full">
                <el-select
                  v-model="form.writerSchema"
                  :disabled="!writerHasSchema"
                  :placeholder="writerHasSchema ? '请选择或搜索 Schema' : '当前数据库无 Schema'"
                  filterable
                  allow-create
                  default-first-option
                  clearable
                  class="flex-1"
                  @change="loadWriterTables"
                >
                  <el-option v-for="s in writerSchemas" :key="s" :label="s" :value="s" />
                </el-select>
                <el-button v-if="writerHasSchema" :loading="loadingWriterMeta" @click="loadWriterSchemas">刷新</el-button>
              </div>
            </el-form-item>

            <el-form-item label="数据库表名" required>
              <div class="flex gap-2 w-full">
                <el-select
                  v-model="form.writerTable"
                  placeholder="下拉选择或输入关键词搜索表名"
                  filterable
                  allow-create
                  default-first-option
                  clearable
                  class="flex-1"
                  @change="onWriterTableChange"
                >
                  <el-option v-for="t in writerTables" :key="t" :label="t" :value="t" />
                </el-select>
                <el-button :loading="loadingWriterMeta" @click="loadWriterTables">探查表</el-button>
              </div>
            </el-form-item>
          </div>

          <!-- Writer Fields Checkbox Area -->
          <div class="rounded-xl border border-slate-200 bg-slate-50/70 p-4 space-y-3">
            <div class="flex flex-wrap items-center justify-between gap-2">
              <div class="flex items-center gap-3">
                <span class="text-sm font-semibold text-slate-800">目标表字段</span>
                <el-checkbox
                  :model-value="writerAllChecked"
                  :indeterminate="writerIndeterminate"
                  :disabled="writerAvailableFields.length === 0"
                  @change="toggleWriterAll"
                >
                  全选（已选 {{ form.writerColumns.length }} / {{ writerAvailableFields.length }}）
                </el-checkbox>
              </div>
              <div class="flex flex-wrap items-center gap-2">
                <el-button size="small" plain @click="copyReaderFieldsToWriterPool">从源字段同步</el-button>
                <el-input v-model="writerFieldSearch" size="small" placeholder="筛选字段..." clearable class="!w-36" />
                <el-input
                  v-model="manualWriterField"
                  size="small"
                  placeholder="手工添加字段（逗号分隔）"
                  class="!w-48"
                  @keyup.enter="addManualWriterFields"
                />
                <el-button size="small" @click="addManualWriterFields">添加</el-button>
              </div>
            </div>

            <div v-if="filteredWriterFields.length > 0" class="max-h-52 overflow-y-auto pr-1">
              <el-checkbox-group v-model="form.writerColumns" class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-2">
                <el-checkbox
                  v-for="col in filteredWriterFields"
                  :key="col.name"
                  :value="col.name"
                  class="!mr-0 bg-white border border-slate-200 rounded-lg px-2.5 py-1.5 hover:border-emerald-300"
                >
                  <span class="font-mono text-xs text-slate-800">{{ col.name }}</span>
                  <span v-if="col.primaryKey" class="ml-1 text-[10px] font-semibold text-amber-600">PK</span>
                </el-checkbox>
              </el-checkbox-group>
            </div>
            <div v-else class="text-xs text-slate-400 py-4 text-center">
              请选择目标表，下方将展示目标表所有字段供勾选；也可点击「从源字段同步」或手工添加字段。
            </div>
          </div>

          <!-- Extra Rich Writer Parameters -->
          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-5 pt-2">
            <el-form-item label="写入模式 (writeMode)">
              <el-select
                v-model="form.writeMode"
                filterable
                allow-create
                default-first-option
                class="w-full"
                placeholder="支持自定义如 update(id)"
              >
                <el-option v-for="m in writeModeOptions" :key="m.value" :label="m.label" :value="m.value" />
              </el-select>
              <div class="text-xs text-slate-400 mt-1">
                当前目标库 ({{ writerTypeLabel }}) 支持：{{ writeModeHint }}，亦支持 update(pk1,pk2)
              </div>
            </el-form-item>

            <el-form-item label="批量提交行数 (batchSize)">
              <el-input-number v-model="form.batchSize" :min="100" :max="20000" class="!w-full" />
            </el-form-item>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-5">
            <el-form-item label="前置 SQL 语句 (preSql，在写入之前执行)">
              <el-input
                v-model="writerPreSqlText"
                type="textarea"
                :rows="3"
                placeholder="例如：truncate table @table 或 delete from @table（多条按换行或 ; 分隔）"
              />
            </el-form-item>
            <el-form-item label="后置 SQL 语句 (postSql，在写入之后执行)">
              <el-input
                v-model="writerPostSqlText"
                type="textarea"
                :rows="3"
                placeholder="多条按换行或 ; 分隔（可选）"
              />
            </el-form-item>
          </div>
        </el-form>
      </div>

      <!-- ==================== STEP 3: ORDERED FIELD MAPPING ==================== -->
      <div v-show="step === 2" class="max-w-5xl mx-auto space-y-5">
        <div class="flex flex-wrap items-center justify-between gap-3 bg-blue-50/70 border border-blue-200/80 rounded-xl px-4 py-3">
          <div class="text-xs text-blue-900 leading-relaxed">
            <strong>按勾选顺序匹配规则：</strong>
            源端第 <code class="px-1 bg-white rounded">1</code> 个勾选的字段将映射到目标端第 <code class="px-1 bg-white rounded">1</code> 个勾选的字段，以此类推。每个已选字段右侧的数字角标即为其映射序号。
          </div>
          <div class="flex items-center gap-2 shrink-0">
            <el-button size="small" type="primary" plain @click="autoMatchSameName">同名自动匹配</el-button>
            <el-button size="small" @click="clearMappingSelection">清空重选</el-button>
          </div>
        </div>

        <!-- Source Fields Ordered Selection -->
        <div class="rounded-xl border border-slate-200 p-4 space-y-3">
          <div class="flex items-center justify-between">
            <div class="flex items-center gap-3">
              <span class="text-sm font-semibold text-slate-800">源端字段</span>
              <el-checkbox
                :model-value="mapReaderAllChecked"
                :indeterminate="mapReaderIndeterminate"
                :disabled="mappingReaderPool.length === 0"
                @change="toggleMapReaderAll"
              >
                全选（已按序勾选 {{ mappedReaderCols.length }} / {{ mappingReaderPool.length }}）
              </el-checkbox>
            </div>
            <el-tag size="small" effect="plain">{{ readerTypeLabel }} · {{ form.readerTable || 'querySql' }}</el-tag>
          </div>

          <div v-if="mappingReaderPool.length > 0" class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-2 max-h-48 overflow-y-auto pr-1">
            <div
              v-for="col in mappingReaderPool"
              :key="col"
              :class="[
                'flex items-center justify-between px-2.5 py-1.5 rounded-lg border cursor-pointer select-none transition-colors',
                mappedReaderCols.includes(col)
                  ? 'bg-blue-50 border-blue-400 text-blue-900'
                  : 'bg-white border-slate-200 text-slate-600 hover:border-slate-300'
              ]"
              @click="toggleOrderedColumn(mappedReaderCols, col)"
            >
              <div class="flex items-center gap-2 min-w-0">
                <el-checkbox :model-value="mappedReaderCols.includes(col)" @click.stop @change="toggleOrderedColumn(mappedReaderCols, col)" />
                <span class="font-mono text-xs truncate">{{ col }}</span>
              </div>
              <span
                v-if="mappedReaderCols.includes(col)"
                class="ml-1.5 inline-flex items-center justify-center min-w-5 h-5 px-1 rounded-full bg-blue-600 text-white text-[11px] font-mono font-semibold"
              >
                {{ mappedReaderCols.indexOf(col) + 1 }}
              </span>
            </div>
          </div>
          <div v-else class="text-xs text-slate-400 py-3 text-center">
            未指定源端具体字段，构建时将使用默认通配符 <code>["*"]</code>。
          </div>
        </div>

        <!-- Target Fields Ordered Selection -->
        <div class="rounded-xl border border-slate-200 p-4 space-y-3">
          <div class="flex items-center justify-between">
            <div class="flex items-center gap-3">
              <span class="text-sm font-semibold text-slate-800">目标字段</span>
              <el-checkbox
                :model-value="mapWriterAllChecked"
                :indeterminate="mapWriterIndeterminate"
                :disabled="mappingWriterPool.length === 0"
                @change="toggleMapWriterAll"
              >
                全选（已按序勾选 {{ mappedWriterCols.length }} / {{ mappingWriterPool.length }}）
              </el-checkbox>
            </div>
            <el-tag size="small" type="success" effect="plain">{{ writerTypeLabel }} · {{ form.writerTable }}</el-tag>
          </div>

          <div v-if="mappingWriterPool.length > 0" class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-2 max-h-48 overflow-y-auto pr-1">
            <div
              v-for="col in mappingWriterPool"
              :key="col"
              :class="[
                'flex items-center justify-between px-2.5 py-1.5 rounded-lg border cursor-pointer select-none transition-colors',
                mappedWriterCols.includes(col)
                  ? 'bg-emerald-50 border-emerald-400 text-emerald-900'
                  : 'bg-white border-slate-200 text-slate-600 hover:border-slate-300'
              ]"
              @click="toggleOrderedColumn(mappedWriterCols, col)"
            >
              <div class="flex items-center gap-2 min-w-0">
                <el-checkbox :model-value="mappedWriterCols.includes(col)" @click.stop @change="toggleOrderedColumn(mappedWriterCols, col)" />
                <span class="font-mono text-xs truncate">{{ col }}</span>
              </div>
              <span
                v-if="mappedWriterCols.includes(col)"
                class="ml-1.5 inline-flex items-center justify-center min-w-5 h-5 px-1 rounded-full bg-emerald-600 text-white text-[11px] font-mono font-semibold"
              >
                {{ mappedWriterCols.indexOf(col) + 1 }}
              </span>
            </div>
          </div>
          <div v-else class="text-xs text-slate-400 py-3 text-center">
            未指定目标端具体字段，构建时将使用默认通配符 <code>["*"]</code>。
          </div>
        </div>

        <!-- Live Ordered Mapping Preview -->
        <div v-if="mappingPairs.length > 0" class="rounded-xl border border-slate-200 bg-slate-50/70 p-4 space-y-2.5">
          <div class="flex items-center justify-between">
            <span class="text-xs font-semibold text-slate-700">当前映射顺序预览（共 {{ mappingPairs.length }} 对）</span>
            <el-tag v-if="mappedReaderCols.length !== mappedWriterCols.length" type="danger" size="small">
              注意：源端({{ mappedReaderCols.length }}) 与目标端({{ mappedWriterCols.length }}) 字段数量不一致
            </el-tag>
            <el-tag v-else type="success" size="small">数量一致，一一对应</el-tag>
          </div>
          <div class="flex flex-wrap gap-2">
            <span
              v-for="pair in mappingPairs"
              :key="pair.index"
              :class="[
                'inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-mono border',
                pair.source && pair.target
                  ? 'bg-white border-slate-200 text-slate-800'
                  : 'bg-red-50 border-red-200 text-red-700'
              ]"
            >
              <span class="text-slate-400">#{{ pair.index }}</span>
              <span class="text-blue-700">{{ pair.source || '(缺失)' }}</span>
              <span class="text-slate-400">→</span>
              <span class="text-emerald-700">{{ pair.target || '(缺失)' }}</span>
            </span>
          </div>
        </div>
      </div>

      <!-- ==================== STEP 4: BUILD JSON & SAVE ==================== -->
      <div v-show="step === 3" class="space-y-4">
        <!-- Compact Action & Save Metadata Bar -->
        <div class="p-4 rounded-xl bg-slate-50 border border-slate-200 grid grid-cols-1 lg:grid-cols-12 gap-3 items-end">
          <div class="lg:col-span-3">
            <div class="text-xs font-medium text-slate-600 mb-1.5">所属项目 <span class="text-red-500">*</span></div>
            <el-select v-model="form.projectId" placeholder="选择所属项目" class="w-full">
              <el-option v-for="p in projects" :key="p.id" :label="p.name" :value="p.id" />
            </el-select>
          </div>
          <div class="lg:col-span-5">
            <div class="text-xs font-medium text-slate-600 mb-1.5">任务名称 <span class="text-red-500">*</span></div>
            <el-input v-model="form.jobDesc" placeholder="自动生成或自定义任务名称" />
          </div>
          <div class="lg:col-span-4 flex flex-wrap items-center justify-end gap-2">
            <el-button :loading="previewing" @click="generatePreview">重新构建 JSON</el-button>
            <el-button type="primary" :loading="saving" @click="saveBuiltJob">保存任务</el-button>
          </div>
        </div>

        <JsonEditor
          v-model="generatedJson"
          height="460px"
          :title="`Addax job_json 预览与编辑 (${readerTypeLabel} → ${writerTypeLabel} · 已使用默认 job.setting 参数)`"
          :filename="`${form.readerTable || 'addax_job'}.json`"
        />

        <div v-if="savedJob" class="p-4 rounded-xl bg-emerald-50 border border-emerald-200 flex flex-wrap items-center justify-between gap-3">
          <div class="text-sm text-emerald-900">
            任务 <strong>#{{ savedJob.id }} {{ savedJob.jobDesc }}</strong> 已保存入库！XXL-JOB 参数可直接填写：
            <code class="px-2 py-0.5 rounded bg-white border border-emerald-200 font-mono text-xs">{{ savedJob.id }}</code>
          </div>
          <div class="flex items-center gap-2">
            <el-button type="success" size="small" :loading="testingRun" @click="runSavedJobNow">立即手动试运行</el-button>
            <el-button size="small" @click="router.push('/jobs')">前往 Job JSON 管理</el-button>
          </div>
        </div>

        <div v-if="testRunLog" class="terminal-log rounded-lg p-3.5 max-h-64 overflow-y-auto">{{ testRunLog }}</div>
      </div>

      <!-- Footer Stepper Navigation -->
      <div class="mt-6 pt-4 border-t border-slate-100 flex items-center justify-between">
        <el-button :disabled="step === 0" @click="step--">上一步</el-button>
        <div class="flex items-center gap-2">
          <el-button v-if="step < 2" type="primary" @click="nextStep">下一步</el-button>
          <el-button v-if="step === 2" type="primary" :loading="previewing" @click="enterStep4AndBuild">
            下一步 · 构建 JSON
          </el-button>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { buildApi, datasourceApi, jobApi, projectApi } from '@/api'
import JsonEditor from '@/components/JsonEditor.vue'
import { hasSchemaSupport } from '@/utils/format'

interface FieldItem {
  name: string
  typeName?: string
  primaryKey?: boolean
}

const route = useRoute()
const router = useRouter()

const step = ref(0)
const datasources = ref<any[]>([])
const projects = ref<any[]>([])

// Reader metadata state
const loadingReaderMeta = ref(false)
const parsingSql = ref(false)
const readerSchemas = ref<string[]>([])
const readerTables = ref<string[]>([])
const readerAvailableFields = ref<FieldItem[]>([])
const readerFieldSearch = ref('')
const manualReaderField = ref('')

// Writer metadata state
const loadingWriterMeta = ref(false)
const writerSchemas = ref<string[]>([])
const writerTables = ref<string[]>([])
const writerAvailableFields = ref<FieldItem[]>([])
const writerFieldSearch = ref('')
const manualWriterField = ref('')

// Ordered mapping state in Step 3
const mappedReaderCols = ref<string[]>([])
const mappedWriterCols = ref<string[]>([])

const readerPreSqlText = ref('')
const writerPreSqlText = ref('')
const writerPostSqlText = ref('')

const previewing = ref(false)
const saving = ref(false)
const testingRun = ref(false)
const generatedJson = ref('')
const savedJob = ref<any>(null)
const testRunLog = ref('')

// Default job.setting applied automatically without requiring an extra step
const form = reactive<any>({
  readerDatasourceId: undefined,
  readerSchema: '',
  readerTable: '',
  readerColumns: [] as string[],
  querySql: '',
  where: '',
  splitPk: '',
  autoPk: false,
  fetchSize: 2048,
  writerDatasourceId: undefined,
  writerSchema: '',
  writerTable: '',
  writerColumns: [] as string[],
  writeMode: 'insert',
  batchSize: 1024,
  channel: 3,
  byteSpeed: -1,
  errorRecordLimit: 0,
  errorPercentageLimit: 0.02,
  projectId: undefined,
  jobDesc: '',
  jvmParam: '-Xms1G -Xmx2G'
})

const readerDs = computed(() => datasources.value.find((d) => d.id === form.readerDatasourceId))
const writerDs = computed(() => datasources.value.find((d) => d.id === form.writerDatasourceId))
const readerHasSchema = computed(() => hasSchemaSupport(readerDs.value?.datasource))
const writerHasSchema = computed(() => hasSchemaSupport(writerDs.value?.datasource))
const readerTypeLabel = computed(() => (readerDs.value?.datasource || 'Reader').toUpperCase())
const writerTypeLabel = computed(() => (writerDs.value?.datasource || 'Writer').toUpperCase())

const filteredReaderFields = computed(() => {
  const kw = readerFieldSearch.value.trim().toLowerCase()
  return kw ? readerAvailableFields.value.filter((f) => f.name.toLowerCase().includes(kw)) : readerAvailableFields.value
})

const filteredWriterFields = computed(() => {
  const kw = writerFieldSearch.value.trim().toLowerCase()
  return kw ? writerAvailableFields.value.filter((f) => f.name.toLowerCase().includes(kw)) : writerAvailableFields.value
})

const readerAllChecked = computed(
  () => readerAvailableFields.value.length > 0 && form.readerColumns.length === readerAvailableFields.value.length
)
const readerIndeterminate = computed(
  () => form.readerColumns.length > 0 && form.readerColumns.length < readerAvailableFields.value.length
)

const writerAllChecked = computed(
  () => writerAvailableFields.value.length > 0 && form.writerColumns.length === writerAvailableFields.value.length
)
const writerIndeterminate = computed(
  () => form.writerColumns.length > 0 && form.writerColumns.length < writerAvailableFields.value.length
)

// Pools displayed in Step 3
const mappingReaderPool = computed(() =>
  form.readerColumns.length > 0 ? form.readerColumns : readerAvailableFields.value.map((f) => f.name)
)
const mappingWriterPool = computed(() =>
  form.writerColumns.length > 0 ? form.writerColumns : writerAvailableFields.value.map((f) => f.name)
)

const mapReaderAllChecked = computed(
  () => mappingReaderPool.value.length > 0 && mappedReaderCols.value.length === mappingReaderPool.value.length
)
const mapReaderIndeterminate = computed(
  () => mappedReaderCols.value.length > 0 && mappedReaderCols.value.length < mappingReaderPool.value.length
)
const mapWriterAllChecked = computed(
  () => mappingWriterPool.value.length > 0 && mappedWriterCols.value.length === mappingWriterPool.value.length
)
const mapWriterIndeterminate = computed(
  () => mappedWriterCols.value.length > 0 && mappedWriterCols.value.length < mappingWriterPool.value.length
)

const mappingPairs = computed(() => {
  const len = Math.max(mappedReaderCols.value.length, mappedWriterCols.value.length)
  return Array.from({ length: len }, (_, idx) => ({
    index: idx + 1,
    source: mappedReaderCols.value[idx] || '',
    target: mappedWriterCols.value[idx] || ''
  }))
})

const writeModeOptions = computed(() => {
  const type = writerDs.value?.datasource
  if (type === 'mysql') {
    return [
      { label: 'insert (普通插入)', value: 'insert' },
      { label: 'replace (主键冲突替换)', value: 'replace' },
      { label: 'update (ON DUPLICATE KEY UPDATE)', value: 'update' }
    ]
  }
  if (type === 'postgresql') {
    return [
      { label: 'insert (标准插入)', value: 'insert' },
      { label: 'update (冲突更新)', value: 'update' },
      { label: 'copy (高速 COPY 写入)', value: 'copy' }
    ]
  }
  return [
    { label: 'insert (普通插入)', value: 'insert' },
    { label: 'update (MERGE INTO 更新)', value: 'update' }
  ]
})

const writeModeHint = computed(() => {
  const type = writerDs.value?.datasource
  if (type === 'mysql') return 'insert / replace / update'
  if (type === 'postgresql') return 'insert / update / copy'
  return 'insert / update'
})

function splitSqlStatements(text: string): string[] {
  return text
    .split(/[\n;]+/)
    .map((s) => s.trim())
    .filter(Boolean)
}

function toggleReaderAll(checked: any) {
  form.readerColumns = checked ? readerAvailableFields.value.map((f) => f.name) : []
}

function toggleWriterAll(checked: any) {
  form.writerColumns = checked ? writerAvailableFields.value.map((f) => f.name) : []
}

function addManualReaderFields() {
  const names = manualReaderField.value
    .split(/[,，\s]+/)
    .map((s) => s.trim())
    .filter(Boolean)
  if (names.length === 0) return
  for (const name of names) {
    if (!readerAvailableFields.value.some((f) => f.name === name)) {
      readerAvailableFields.value.push({ name })
    }
    if (!form.readerColumns.includes(name)) {
      form.readerColumns.push(name)
    }
  }
  manualReaderField.value = ''
}

function addManualWriterFields() {
  const names = manualWriterField.value
    .split(/[,，\s]+/)
    .map((s) => s.trim())
    .filter(Boolean)
  if (names.length === 0) return
  for (const name of names) {
    if (!writerAvailableFields.value.some((f) => f.name === name)) {
      writerAvailableFields.value.push({ name })
    }
    if (!form.writerColumns.includes(name)) {
      form.writerColumns.push(name)
    }
  }
  manualWriterField.value = ''
}

function copyReaderFieldsToWriterPool() {
  const src = form.readerColumns.length > 0 ? form.readerColumns : readerAvailableFields.value.map((f) => f.name)
  if (src.length === 0) {
    ElMessage.warning('步骤 1 尚未勾选任何源端字段')
    return
  }
  writerAvailableFields.value = src.map((name: string) => ({ name }))
  form.writerColumns = [...src]
  ElMessage.success(`已同步 ${src.length} 个源字段到目标字段列表`)
}

// Step 3 ordered toggle
function toggleOrderedColumn(list: string[], col: string) {
  const idx = list.indexOf(col)
  if (idx >= 0) {
    list.splice(idx, 1)
  } else {
    list.push(col)
  }
}

function toggleMapReaderAll(checked: any) {
  mappedReaderCols.value = checked ? [...mappingReaderPool.value] : []
}

function toggleMapWriterAll(checked: any) {
  mappedWriterCols.value = checked ? [...mappingWriterPool.value] : []
}

function autoMatchSameName() {
  const rPool = mappingReaderPool.value
  const wPool = mappingWriterPool.value
  const wLowerMap = new Map<string, string>()
  wPool.forEach((w: string) => wLowerMap.set(w.toLowerCase(), w))

  const matchedR: string[] = []
  const matchedW: string[] = []
  for (const r of rPool) {
    const target = wLowerMap.get(r.toLowerCase())
    if (target && !matchedW.includes(target)) {
      matchedR.push(r)
      matchedW.push(target)
    }
  }
  if (matchedR.length === 0) {
    ElMessage.warning('未找到同名字段（已忽略大小写），请按需手动勾选')
    return
  }
  mappedReaderCols.value = matchedR
  mappedWriterCols.value = matchedW
  ElMessage.success(`已按同名规则自动匹配 ${matchedR.length} 对字段`)
}

function clearMappingSelection() {
  mappedReaderCols.value = []
  mappedWriterCols.value = []
}

// Reader metadata loaders
async function onReaderDsChange() {
  readerSchemas.value = []
  readerTables.value = []
  readerAvailableFields.value = []
  form.readerSchema = ''
  form.readerTable = ''
  form.readerColumns = []
  if (!form.readerDatasourceId) return
  if (readerHasSchema.value) {
    await loadReaderSchemas(true)
  } else {
    await loadReaderTables(true)
  }
}

async function loadReaderSchemas(silent = false) {
  if (!form.readerDatasourceId || !readerHasSchema.value) return
  loadingReaderMeta.value = true
  try {
    const res = await datasourceApi.schemas(form.readerDatasourceId)
    readerSchemas.value = res.data || []
    if (readerSchemas.value.length > 0 && !form.readerSchema) {
      form.readerSchema = readerSchemas.value[0]
      await loadReaderTables(silent)
    }
  } catch {
    if (!silent) ElMessage.warning('Schema 探查失败，可手工输入 Schema 或表名')
  } finally {
    loadingReaderMeta.value = false
  }
}

async function loadReaderTables(silent = false) {
  if (!form.readerDatasourceId) return
  loadingReaderMeta.value = true
  try {
    const res = await datasourceApi.tables(form.readerDatasourceId, readerHasSchema.value ? form.readerSchema : undefined)
    readerTables.value = res.data || []
  } catch {
    if (!silent) ElMessage.warning('表列表探查失败，可直接输入表名')
  } finally {
    loadingReaderMeta.value = false
  }
}

async function onReaderTableChange() {
  if (!form.readerDatasourceId || !form.readerTable) return
  if (!form.writerTable) form.writerTable = form.readerTable
  loadingReaderMeta.value = true
  try {
    const res = await datasourceApi.columns(
      form.readerDatasourceId,
      readerHasSchema.value ? form.readerSchema : undefined,
      form.readerTable
    )
    const cols: FieldItem[] = res.data || []
    if (cols.length > 0) {
      readerAvailableFields.value = cols
      form.readerColumns = cols.map((c) => c.name)
      const pk = cols.find((c) => c.primaryKey)
      if (pk && !form.splitPk) form.splitPk = pk.name
    }
  } catch {
    // Offline fallback: keep manual field addition available
  } finally {
    loadingReaderMeta.value = false
  }
}

async function parseQuerySqlColumns() {
  if (!form.readerDatasourceId) return ElMessage.warning('请先选择数据库源')
  if (!form.querySql || !form.querySql.trim()) return ElMessage.warning('请先输入 SQL 语句')
  parsingSql.value = true
  try {
    const res = await datasourceApi.parseSqlColumns(form.readerDatasourceId, form.querySql)
    const cols: FieldItem[] = res.data || []
    if (cols.length === 0) {
      ElMessage.warning('未解析到具体字段，请检查 SQL 或手工添加字段')
      return
    }
    readerAvailableFields.value = cols
    form.readerColumns = cols.map((c) => c.name)
    ElMessage.success(`成功解析 ${cols.length} 个 SQL 字段`)
  } finally {
    parsingSql.value = false
  }
}

// Writer metadata loaders
async function onWriterDsChange() {
  writerSchemas.value = []
  writerTables.value = []
  writerAvailableFields.value = []
  form.writerSchema = ''
  form.writerTable = ''
  form.writerColumns = []
  if (!writeModeOptions.value.some((o) => o.value === form.writeMode) && !String(form.writeMode).startsWith('update(')) {
    form.writeMode = 'insert'
  }
  if (!form.writerDatasourceId) return
  if (writerHasSchema.value) {
    await loadWriterSchemas(true)
  } else {
    await loadWriterTables(true)
  }
}

async function loadWriterSchemas(silent = false) {
  if (!form.writerDatasourceId || !writerHasSchema.value) return
  loadingWriterMeta.value = true
  try {
    const res = await datasourceApi.schemas(form.writerDatasourceId)
    writerSchemas.value = res.data || []
    if (writerSchemas.value.length > 0 && !form.writerSchema) {
      form.writerSchema = writerSchemas.value[0]
      await loadWriterTables(silent)
    }
  } catch {
    if (!silent) ElMessage.warning('目标 Schema 探查失败，可手工输入')
  } finally {
    loadingWriterMeta.value = false
  }
}

async function loadWriterTables(silent = false) {
  if (!form.writerDatasourceId) return
  loadingWriterMeta.value = true
  try {
    const res = await datasourceApi.tables(form.writerDatasourceId, writerHasSchema.value ? form.writerSchema : undefined)
    writerTables.value = res.data || []
  } catch {
    if (!silent) ElMessage.warning('目标表列表探查失败，可直接输入表名')
  } finally {
    loadingWriterMeta.value = false
  }
}

async function onWriterTableChange() {
  if (!form.writerDatasourceId || !form.writerTable) return
  loadingWriterMeta.value = true
  try {
    const res = await datasourceApi.columns(
      form.writerDatasourceId,
      writerHasSchema.value ? form.writerSchema : undefined,
      form.writerTable
    )
    const cols: FieldItem[] = res.data || []
    if (cols.length > 0) {
      writerAvailableFields.value = cols
      form.writerColumns = cols.map((c) => c.name)
    }
  } catch {
    // Allow manual input when DB is offline
  } finally {
    loadingWriterMeta.value = false
  }
}

// Stepper transitions
function nextStep() {
  if (step.value === 0) {
    if (!form.projectId) return ElMessage.warning('请先选择任务归属项目')
    if (!form.readerDatasourceId) return ElMessage.warning('请选择 Reader 数据库源')
    if (!form.readerTable && !form.querySql?.trim()) return ElMessage.warning('请选择数据库表名或填写 SQL 语句')
    step.value = 1
    return
  }
  if (step.value === 1) {
    if (!form.writerDatasourceId) return ElMessage.warning('请选择 Writer 数据库源')
    if (!form.writerTable) return ElMessage.warning('请选择或输入目标表名')
    // Initialize Step 3 ordered mapping pools preserving user's Step 1/2 selections
    mappedReaderCols.value = mappedReaderCols.value.filter((c) => mappingReaderPool.value.includes(c))
    mappedWriterCols.value = mappedWriterCols.value.filter((c) => mappingWriterPool.value.includes(c))
    if (mappedReaderCols.value.length === 0 && mappingReaderPool.value.length > 0) {
      mappedReaderCols.value = [...mappingReaderPool.value]
    }
    if (mappedWriterCols.value.length === 0 && mappingWriterPool.value.length > 0) {
      mappedWriterCols.value = [...mappingWriterPool.value]
    }
    step.value = 2
  }
}

function buildPayload() {
  const finalReaderCols = mappedReaderCols.value.length > 0 ? mappedReaderCols.value : form.readerColumns
  const finalWriterCols = mappedWriterCols.value.length > 0 ? mappedWriterCols.value : form.writerColumns
  return {
    ...form,
    readerSchema: readerHasSchema.value ? form.readerSchema : '',
    writerSchema: writerHasSchema.value ? form.writerSchema : '',
    readerColumns: finalReaderCols,
    writerColumns: finalWriterCols,
    readerPreSql: splitSqlStatements(readerPreSqlText.value),
    writerPreSql: splitSqlStatements(writerPreSqlText.value),
    writerPostSql: splitSqlStatements(writerPostSqlText.value)
  }
}

async function enterStep4AndBuild() {
  if (
    mappedReaderCols.value.length > 0 &&
    mappedWriterCols.value.length > 0 &&
    mappedReaderCols.value.length !== mappedWriterCols.value.length
  ) {
    ElMessage.warning(
      `源端已勾选 ${mappedReaderCols.value.length} 个字段，目标端已勾选 ${mappedWriterCols.value.length} 个字段，请保持数量一致`
    )
    return
  }
  if (!form.jobDesc?.trim()) {
    form.jobDesc = `${readerDs.value?.datasource || 'src'}_${form.readerTable || 'sql'}_to_${writerDs.value?.datasource || 'dst'}_${form.writerTable}`
  }
  await generatePreview()
}

async function generatePreview() {
  previewing.value = true
  try {
    const res = await buildApi.previewSingle(buildPayload())
    generatedJson.value = res.data
    savedJob.value = null
    testRunLog.value = ''
    step.value = 3
  } finally {
    previewing.value = false
  }
}

async function saveBuiltJob() {
  if (!form.projectId) return ElMessage.warning('请选择所属项目')
  if (!form.jobDesc?.trim()) return ElMessage.warning('请填写任务名称')
  saving.value = true
  try {
    const payload = { ...buildPayload(), customJobJson: generatedJson.value }
    const res = await buildApi.buildSingle(payload)
    savedJob.value = res.data
    ElMessage.success('Addax 任务已保存入库')
  } finally {
    saving.value = false
  }
}

async function runSavedJobNow() {
  if (!savedJob.value?.id) return
  testingRun.value = true
  try {
    const res = await jobApi.manualRun(savedJob.value.id)
    testRunLog.value = res.data.handleMsg || ''
    if (res.data.handleCode === 200) {
      ElMessage.success('手动试运行通过')
    } else {
      ElMessage.error('手动试运行失败，请检查下方输出')
    }
  } finally {
    testingRun.value = false
  }
}

onMounted(async () => {
  const [dsRes, projRes] = await Promise.all([datasourceApi.all(), projectApi.all()])
  datasources.value = dsRes.data || []
  projects.value = projRes.data || []
  const qProj = route.query.projectId ? Number(route.query.projectId) : undefined
  if (qProj && projects.value.some((p) => p.id === qProj)) {
    form.projectId = qProj
  } else if (projects.value.length > 0 && !form.projectId) {
    form.projectId = projects.value[0].id
  }
})
</script>
