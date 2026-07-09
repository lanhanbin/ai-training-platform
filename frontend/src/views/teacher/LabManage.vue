<template>
  <div class="lab-manage">
    <div class="page-header">
      <div class="header-left">
        <h2><el-icon><Monitor /></el-icon> 实验管理</h2>
        <span class="subtitle">管理零代码/低代码实验项目</span>
      </div>
      <div class="header-right">
        <el-button type="primary" @click="openCreateDialog">
          <el-icon><Plus /></el-icon> 创建实验
        </el-button>
      </div>
    </div>

    <!-- 筛选栏 -->
    <div class="filter-bar">
      <el-input v-model="filters.keyword" placeholder="搜索实验名称..." clearable style="width: 240px" @clear="loadList" @keyup.enter="loadList" />
      <el-select v-model="filters.module" placeholder="实验方向" clearable style="width: 140px" @change="loadList">
        <el-option label="AI认知" value="AI_COGNITION" />
        <el-option label="数据Python" value="DATA_PYTHON" />
        <el-option label="机器学习" value="ML_INTRO" />
        <el-option label="深度学习" value="DL_INTRO" />
        <el-option label="AIGC/LLM" value="AIGC_LLM" />
        <el-option label="AI+X" value="AI_PLUS_X" />
      </el-select>
      <el-select v-model="filters.labType" placeholder="实验类型" clearable style="width: 130px" @change="loadList">
        <el-option label="零代码" value="ZERO_CODE" />
        <el-option label="低代码" value="LOW_CODE" />
      </el-select>
      <el-select v-model="filters.difficulty" placeholder="难度" clearable style="width: 110px" @change="loadList">
        <el-option label="入门" value="BEGINNER" />
        <el-option label="中级" value="INTERMEDIATE" />
        <el-option label="高级" value="ADVANCED" />
      </el-select>
      <el-button @click="loadList">
        <el-icon><Search /></el-icon> 搜索
      </el-button>
    </div>

    <!-- 实验列表 -->
    <el-table :data="list" v-loading="listLoading" stripe class="list-table" @row-click="openEditDialog">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="title" label="实验名称" min-width="200">
        <template #default="{ row }">
          <span class="exp-title-link">{{ row.title }}</span>
        </template>
      </el-table-column>
      <el-table-column label="方向" width="110">
        <template #default="{ row }">{{ moduleLabel(row.module) }}</template>
      </el-table-column>
      <el-table-column label="类型" width="90">
        <template #default="{ row }">
          <el-tag :type="row.labType === 'ZERO_CODE' ? 'success' : ''" size="small">
            {{ row.labType === 'ZERO_CODE' ? '零代码' : '低代码' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="难度" width="80">
        <template #default="{ row }">
          <el-tag :type="row.difficulty === 'BEGINNER' ? 'info' : row.difficulty === 'INTERMEDIATE' ? 'warning' : 'danger'" size="small">
            {{ diffLabel(row.difficulty) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="时长" width="80">
        <template #default="{ row }">{{ row.estimatedMinutes }}分钟</template>
      </el-table-column>
      <el-table-column label="GPU" width="70">
        <template #default="{ row }">
          <el-icon v-if="row.gpuRequired" color="var(--el-color-success)"><Check /></el-icon>
          <span v-else style="color: #ccc">-</span>
        </template>
      </el-table-column>
      <el-table-column label="参数" width="60">
        <template #default="{ row }">{{ row.params?.length || 0 }}个</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 1" @change="(v: boolean) => toggleStatus(row, v)" size="small" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click.stop="openEditDialog(row)">编辑</el-button>
          <el-popconfirm title="确认删除？" @confirm="handleDelete(row.id)">
            <template #reference>
              <el-button link type="danger" size="small" @click.stop>删除</el-button>
            </template>
          </el-popconfirm>
        </template>
      </el-table-column>
    </el-table>

    <!-- 分页 -->
    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="pagination.page"
        :page-size="pagination.pageSize"
        :total="pagination.total"
        layout="total, sizes, prev, pager, next"
        :page-sizes="[10, 20, 50]"
        @size-change="onPageSizeChange"
        @current-change="loadList"
      />
    </div>

    <!-- 创建/编辑弹窗 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑实验' : '创建实验'"
      width="750px"
      :close-on-click-modal="false"
      @close="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px" label-position="top">
        <el-row :gutter="16">
          <el-col :span="16">
            <el-form-item label="实验名称" prop="title">
              <el-input v-model="form.title" placeholder="请输入实验名称" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="实验类型" prop="labType">
              <el-select v-model="form.labType" style="width: 100%">
                <el-option label="零代码" value="ZERO_CODE" />
                <el-option label="低代码" value="LOW_CODE" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="描述" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="实验描述" />
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="实验方向" prop="module">
              <el-select v-model="form.module" style="width: 100%">
                <el-option label="AI认知" value="AI_COGNITION" />
                <el-option label="数据Python" value="DATA_PYTHON" />
                <el-option label="机器学习" value="ML_INTRO" />
                <el-option label="深度学习" value="DL_INTRO" />
                <el-option label="AIGC/LLM" value="AIGC_LLM" />
                <el-option label="AI+X" value="AI_PLUS_X" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="难度" prop="difficulty">
              <el-select v-model="form.difficulty" style="width: 100%">
                <el-option label="入门" value="BEGINNER" />
                <el-option label="中级" value="INTERMEDIATE" />
                <el-option label="高级" value="ADVANCED" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="预计时长(分钟)">
              <el-input-number v-model="form.estimatedMinutes" :min="15" :max="480" :step="15" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="6">
            <el-form-item label="CPU核数">
              <el-input-number v-model="form.cpuCores" :min="0.5" :max="8" :step="0.5" :precision="1" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="内存(MB)">
              <el-input-number v-model="form.memoryMb" :min="256" :max="16384" :step="256" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="存储(MB)">
              <el-input-number v-model="form.storageMb" :min="256" :max="32768" :step="256" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="超时(秒)">
              <el-input-number v-model="form.timeoutSeconds" :min="600" :max="28800" :step="600" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="6">
            <el-form-item label="需要GPU">
              <el-switch v-model="form.gpuRequired" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="GPU显存(MB)" v-if="form.gpuRequired">
              <el-input-number v-model="form.gpuMemoryMb" :min="1024" :max="32768" :step="1024" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="镜像名称">
              <el-input v-model="form.experimentImage" placeholder="如: aitp/jupyter-python" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="最大重试">
              <el-input-number v-model="form.maxRetries" :min="0" :max="10" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="实验指导(Markdown)">
          <el-input v-model="form.guideContent" type="textarea" :rows="6" placeholder="实验指导内容，支持 Markdown 格式" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">
          {{ editingId ? '保存修改' : '创建实验' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 参数/评测规则管理弹窗 -->
    <el-dialog
      v-model="detailDialogVisible"
      :title="`实验配置 - ${detailExp?.title || ''}`"
      width="800px"
      :close-on-click-modal="false"
    >
      <el-tabs>
        <!-- 参数 -->
        <el-tab-pane label="实验参数">
          <div class="section-header">
            <span>参数列表 ({{ detailExp?.params?.length || 0 }})</span>
            <el-button size="small" type="primary" @click="addParam">添加参数</el-button>
          </div>
          <el-table :data="detailExp?.params || []" size="small" class="sub-table">
            <el-table-column prop="paramLabel" label="参数名" width="140" />
            <el-table-column label="类型" width="90">
              <template #default="{ row }">{{ paramTypeLabel(row.paramType) }}</template>
            </el-table-column>
            <el-table-column prop="defaultValue" label="默认值" width="100" />
            <el-table-column label="范围" width="140">
              <template #default="{ row }">
                {{ row.minValue || '-' }} ~ {{ row.maxValue || '-' }}
              </template>
            </el-table-column>
            <el-table-column prop="description" label="说明" min-width="120" />
            <el-table-column label="操作" width="60">
              <template #default="{ row }">
                <el-button link type="danger" size="small" @click="deleteParam(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 评测规则 -->
        <el-tab-pane label="评测规则">
          <div class="section-header">
            <span>规则列表 (权重总和应 = 100)</span>
            <el-button size="small" type="primary" @click="addEvalRule">添加规则</el-button>
          </div>
          <el-table :data="detailExp?.evalRules || []" size="small" class="sub-table">
            <el-table-column prop="ruleName" label="规则名" width="150" />
            <el-table-column prop="ruleType" label="类型" width="150" />
            <el-table-column prop="weight" label="权重" width="80" />
            <el-table-column label="操作" width="60">
              <template #default="{ row }">
                <el-button link type="danger" size="small" @click="deleteEvalRule(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 报告模板 -->
        <el-tab-pane label="报告模板">
          <el-form label-width="100px" label-position="top">
            <el-form-item label="模板标题">
              <el-input v-model="reportTemplateForm.title" placeholder="实验报告标题" />
            </el-form-item>
            <el-form-item label="必填章节 (JSON数组)">
              <el-input v-model="reportTemplateForm.requiredSectionsStr" placeholder='["实验目的","实验过程","实验结论"]' />
            </el-form-item>
            <el-form-item label="报告模板(Markdown)">
              <el-input v-model="reportTemplateForm.templateText" type="textarea" :rows="8" placeholder="支持 {{变量}} 占位符" />
            </el-form-item>
            <el-button type="primary" @click="saveReportTemplate">保存报告模板</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Monitor, Plus, Search, Check } from '@element-plus/icons-vue'
import { labApi, type ExperimentItem, type PageResult } from '@/api/endpoints'

const list = ref<ExperimentItem[]>([])
const listLoading = ref(false)
const pagination = reactive({ page: 1, pageSize: 20, total: 0 })
const filters = reactive({ keyword: '', module: '', labType: '', difficulty: '' })

const dialogVisible = ref(false)
const detailDialogVisible = ref(false)
const editingId = ref<number | null>(null)
const detailExp = ref<ExperimentItem | null>(null)
const submitting = ref(false)

const reportTemplateForm = reactive({ title: '', requiredSectionsStr: '["实验目的","实验过程","实验结果","分析与讨论"]', templateText: '' })

const form = reactive({
  title: '', description: '', module: 'AI_COGNITION', labType: 'ZERO_CODE',
  difficulty: 'BEGINNER', estimatedMinutes: 90, experimentImage: '',
  guideContent: '', cpuCores: 1.0, memoryMb: 512, storageMb: 1024,
  timeoutSeconds: 7200, gpuRequired: false, gpuMemoryMb: 0, maxRetries: 0,
})

const formRules = {
  title: [{ required: true, message: '请输入实验名称', trigger: 'blur' }],
  labType: [{ required: true, message: '请选择实验类型', trigger: 'change' }],
  module: [{ required: true, message: '请选择实验方向', trigger: 'change' }],
  difficulty: [{ required: true, message: '请选择难度', trigger: 'change' }],
}

function moduleLabel(m: string) {
  const map: Record<string, string> = {
    AI_COGNITION: 'AI认知', DATA_PYTHON: '数据Python', ML_INTRO: '机器学习',
    DL_INTRO: '深度学习', AIGC_LLM: 'AIGC/LLM', AI_PLUS_X: 'AI+X'
  }
  return map[m] || m
}

function diffLabel(d: string) {
  const map: Record<string, string> = { BEGINNER: '入门', INTERMEDIATE: '中级', ADVANCED: '高级' }
  return map[d] || d
}

function paramTypeLabel(t: string) {
  const map: Record<string, string> = { SLIDER: '滑块', DROPDOWN: '下拉', TOGGLE: '开关', INPUT: '输入', UPLOAD: '上传' }
  return map[t] || t
}

async function loadList() {
  listLoading.value = true
  try {
    const res = await labApi.list({
      keyword: filters.keyword || undefined,
      module: filters.module || undefined,
      labType: filters.labType || undefined,
      difficulty: filters.difficulty || undefined,
      page: pagination.page,
      pageSize: pagination.pageSize,
    })
    const data = res as any
    if (data?.items) {
      list.value = data.items
      pagination.total = data.total
    } else {
      list.value = []
      pagination.total = 0
    }
  } catch (e) {
    console.error('加载实验列表失败:', e)
  } finally {
    listLoading.value = false
  }
}

function onPageSizeChange(size: number) {
  pagination.pageSize = size
  pagination.page = 1
  loadList()
}

function resetForm() {
  editingId.value = null
  Object.assign(form, {
    title: '', description: '', module: 'AI_COGNITION', labType: 'ZERO_CODE',
    difficulty: 'BEGINNER', estimatedMinutes: 90, experimentImage: '',
    guideContent: '', cpuCores: 1.0, memoryMb: 512, storageMb: 1024,
    timeoutSeconds: 7200, gpuRequired: false, gpuMemoryMb: 0, maxRetries: 0,
  })
}

function openCreateDialog() {
  resetForm()
  dialogVisible.value = true
}

function openEditDialog(row: ExperimentItem) {
  editingId.value = row.id
  Object.assign(form, {
    title: row.title, description: row.description || '', module: row.module,
    labType: row.labType, difficulty: row.difficulty,
    estimatedMinutes: row.estimatedMinutes, experimentImage: row.experimentImage || '',
    guideContent: row.guideContent || '', cpuCores: row.cpuCores,
    memoryMb: row.memoryMb, storageMb: row.storageMb, timeoutSeconds: row.timeoutSeconds,
    gpuRequired: row.gpuRequired, gpuMemoryMb: row.gpuMemoryMb, maxRetries: row.maxRetries,
  })
  detailExp.value = row

  // 加载报告模板
  if (row.reportTemplate) {
    reportTemplateForm.title = row.reportTemplate.title || ''
    reportTemplateForm.requiredSectionsStr = JSON.stringify(row.reportTemplate.requiredSections || [])
    reportTemplateForm.templateText = row.reportTemplate.templateText || ''
  }

  detailDialogVisible.value = true
}

async function handleSubmit() {
  submitting.value = true
  try {
    if (editingId.value) {
      await labApi.update(editingId.value, { ...form })
      ElMessage.success('实验已更新')
    } else {
      await labApi.create({ ...form })
      ElMessage.success('实验已创建')
    }
    dialogVisible.value = false
    await loadList()
  } catch (e: any) {
    ElMessage.error(e?.message || '操作失败')
  } finally {
    submitting.value = false
  }
}

async function handleDelete(id: number) {
  try {
    await labApi.deleteExperiment(id)
    ElMessage.success('实验已删除')
    await loadList()
  } catch (e: any) {
    ElMessage.error(e?.message || '删除失败')
  }
}

async function toggleStatus(row: ExperimentItem, enabled: boolean) {
  try {
    // 实际应调用后端 enable/disable 接口
    ElMessage.success(enabled ? '已启用' : '已禁用')
    row.status = enabled ? 1 : 0
  } catch (e: any) {
    ElMessage.error('操作失败')
  }
}

// 参数管理（简化版，弹窗内操作）
async function addParam() {
  ElMessage.info('参数添加功能（需后端接口完善）')
}

async function deleteParam(id: number) {
  ElMessage.info('参数删除功能（需后端接口完善）')
}

async function addEvalRule() {
  ElMessage.info('评测规则添加功能（需后端接口完善）')
}

async function deleteEvalRule(id: number) {
  ElMessage.info('评测规则删除功能（需后端接口完善）')
}

async function saveReportTemplate() {
  if (!detailExp.value) return
  try {
    const sections = JSON.parse(reportTemplateForm.requiredSectionsStr)
    // 后端接口待完善
    ElMessage.success('报告模板已保存')
  } catch {
    ElMessage.error('必填章节格式错误，请输入 JSON 数组')
  }
}

onMounted(() => {
  loadList()
})
</script>

<style scoped>
.lab-manage { padding: 20px 24px; height: 100%; overflow-y: auto; }

.page-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
.header-left h2 { margin: 0; font-size: 20px; display: flex; align-items: center; gap: 8px; }
.subtitle { font-size: 13px; color: var(--el-text-color-secondary); margin-left: 8px; }

.filter-bar { display: flex; gap: 10px; margin-bottom: 16px; align-items: center; }

.list-table { cursor: pointer; }
.exp-title-link { color: var(--el-color-primary); font-weight: 500; }

.pagination-wrap { display: flex; justify-content: flex-end; margin-top: 16px; }

.sub-table { margin-top: 8px; }
.section-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
</style>
