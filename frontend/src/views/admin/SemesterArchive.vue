<template>
  <div class="semester-archive">
    <div class="toolbar">
      <el-button type="primary" @click="showArchiveDialog = true">手动归档</el-button>
      <el-select v-model="filterSemester" placeholder="按学期筛选" clearable style="width:200px;margin-left:12px" @change="loadArchives">
        <el-option label="2025-2026 第一学期" :value="1" />
        <el-option label="2025-2026 第二学期" :value="2" />
        <el-option label="2026-2027 第一学期" :value="3" />
      </el-select>
    </div>

    <!-- 归档列表 -->
    <el-card style="margin-top:16px">
      <el-table :data="archives" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="semesterId" label="学期" width="140">
          <template #default="{ row }">第 {{ row.semesterId }} 学期</template>
        </el-table-column>
        <el-table-column prop="courseId" label="课程ID" width="90" />
        <el-table-column prop="classId" label="班级ID" width="90" />
        <el-table-column prop="dataSizeMb" label="大小(MB)" width="100" />
        <el-table-column prop="storagePath" label="存储路径" min-width="200" show-overflow-tooltip />
        <el-table-column prop="archivedBy" label="操作人" width="80" />
        <el-table-column prop="createdAt" label="归档时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="viewArchive(row)">查看</el-button>
            <el-button text type="primary" size="small" @click="downloadArchive(row)">下载</el-button>
            <el-button text type="danger" size="small" @click="deleteArchive(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="page"
        :page-size="20"
        :total="total"
        layout="total, prev, pager, next"
        style="margin-top:16px;justify-content:flex-end"
        @current-change="loadArchives"
      />
    </el-card>

    <!-- 手动归档对话框 -->
    <el-dialog v-model="showArchiveDialog" title="手动归档" width="480px">
      <el-form label-width="100px">
        <el-form-item label="学期">
          <el-select v-model="archiveForm.semesterId" placeholder="选择学期" style="width:100%">
            <el-option label="2025-2026 第一学期" :value="1" />
            <el-option label="2025-2026 第二学期" :value="2" />
            <el-option label="2026-2027 第一学期" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="课程">
          <el-input-number v-model="archiveForm.courseId" :min="1" placeholder="可选，不填则全部" style="width:100%" />
        </el-form-item>
        <el-form-item label="班级">
          <el-input-number v-model="archiveForm.classId" :min="1" placeholder="可选，不填则全部" style="width:100%" />
        </el-form-item>
        <el-form-item label="存储路径">
          <el-input v-model="archiveForm.storagePath" placeholder="/data/archives/2026-1/" />
        </el-form-item>
        <el-form-item label="归档数据">
          <el-input v-model="archiveForm.archiveData" type="textarea" :rows="4" placeholder='{"courses": [...], "grades": [...], "reports": [...]}' />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showArchiveDialog = false">取消</el-button>
        <el-button type="primary" @click="submitArchive">确认归档</el-button>
      </template>
    </el-dialog>

    <!-- 归档详情对话框 -->
    <el-dialog v-model="showDetailDialog" title="归档详情" width="640px">
      <pre v-if="selectedArchive" style="max-height:400px;overflow:auto;background:#f5f7fa;padding:16px;border-radius:4px;font-size:13px">{{ JSON.stringify(JSON.parse(selectedArchive.archiveData || '{}'), null, 2) }}</pre>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/endpoints'

const archives = ref<any[]>([])
const loading = ref(false)
const page = ref(1)
const total = ref(0)
const filterSemester = ref<number | null>(null)

const showArchiveDialog = ref(false)
const showDetailDialog = ref(false)
const selectedArchive = ref<any>(null)

const archiveForm = reactive({ semesterId: 1, courseId: undefined as number | undefined, classId: undefined as number | undefined, storagePath: '', archiveData: '{}' })

function formatTime(t: string) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN')
}

async function loadArchives() {
  loading.value = true
  try {
    const params: any = { page: page.value - 1, size: 20 }
    if (filterSemester.value) params.semesterId = filterSemester.value
    const res = await adminApi.listArchives(params)
    const data = res.data as any
    archives.value = data.content || []
    total.value = data.totalElements || 0
  } finally {
    loading.value = false
  }
}

async function submitArchive() {
  try {
    await adminApi.createArchive({
      semesterId: archiveForm.semesterId,
      courseId: archiveForm.courseId || null,
      classId: archiveForm.classId || null,
      storagePath: archiveForm.storagePath,
      archiveData: archiveForm.archiveData,
      dataSizeMb: null,
    })
    ElMessage.success('归档已创建')
    showArchiveDialog.value = false
    loadArchives()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '归档失败')
  }
}

function viewArchive(row: any) {
  selectedArchive.value = row
  showDetailDialog.value = true
}

function downloadArchive(row: any) {
  ElMessage.info(`模拟下载归档 #${row.id} (存储路径: ${row.storagePath || '未指定'})`)
}

async function deleteArchive(id: number) {
  await ElMessageBox.confirm('确定删除此归档记录？', '提示', { type: 'warning' })
  await adminApi.deleteArchive(id)
  ElMessage.success('归档已删除')
  loadArchives()
}

onMounted(() => loadArchives())
</script>

<style scoped>
.semester-archive { padding: 20px; }
.toolbar { display: flex; align-items: center; }
</style>
