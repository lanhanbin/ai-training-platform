<template>
  <div class="data-backup">
    <div class="toolbar">
      <el-button type="primary" @click="showCreateDialog = true">手动备份</el-button>
      <el-select v-model="filterType" placeholder="备份类型" clearable style="width:140px;margin-left:12px" @change="loadBackups">
        <el-option label="全量备份" value="FULL" />
        <el-option label="增量备份" value="INCREMENTAL" />
        <el-option label="仅配置" value="CONFIG_ONLY" />
      </el-select>
      <el-select v-model="filterStatus" placeholder="状态" clearable style="width:120px;margin-left:12px" @change="loadBackups">
        <el-option label="运行中" value="RUNNING" />
        <el-option label="成功" value="SUCCESS" />
        <el-option label="失败" value="FAILED" />
      </el-select>
    </div>

    <el-card style="margin-top:16px">
      <el-table :data="backups" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="backupType" label="类型" width="100">
          <template #default="{ row }">
            <el-tag :type="row.backupType === 'FULL' ? '' : row.backupType === 'INCREMENTAL' ? 'success' : 'info'" size="small">
              {{ backupTypeLabel(row.backupType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="backupScope" label="范围" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ row.backupScope || '-' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="filePath" label="存储路径" min-width="250" show-overflow-tooltip />
        <el-table-column prop="fileSizeMb" label="大小(MB)" width="100" />
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'SUCCESS' ? 'success' : row.status === 'FAILED' ? 'danger' : 'warning'" size="small">
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="startedAt" label="开始时间" width="160">
          <template #default="{ row }">{{ formatTime(row.startedAt) }}</template>
        </el-table-column>
        <el-table-column prop="completedAt" label="完成时间" width="160">
          <template #default="{ row }">{{ formatTime(row.completedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="viewDetail(row)">详情</el-button>
            <el-button text type="danger" size="small" @click="deleteBackup(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="page"
        :page-size="20"
        :total="total"
        layout="total, prev, pager, next"
        style="margin-top:16px;justify-content:flex-end"
        @current-change="loadBackups"
      />
    </el-card>

    <!-- 手动备份对话框 -->
    <el-dialog v-model="showCreateDialog" title="手动备份" width="440px">
      <el-form label-width="100px">
        <el-form-item label="备份类型">
          <el-select v-model="backupForm.backupType" style="width:100%">
            <el-option label="全量备份" value="FULL" />
            <el-option label="增量备份" value="INCREMENTAL" />
            <el-option label="仅配置" value="CONFIG_ONLY" />
          </el-select>
        </el-form-item>
        <el-form-item label="备份范围">
          <el-select v-model="backupForm.backupScope" style="width:100%">
            <el-option label="全部数据" value="ALL" />
            <el-option label="数据库" value="DATABASE" />
            <el-option label="文件存储" value="FILES" />
            <el-option label="模型文件" value="MODELS" />
          </el-select>
        </el-form-item>
        <el-form-item label="存储路径">
          <el-input v-model="backupForm.filePath" placeholder="/data/backups/" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDialog = false">取消</el-button>
        <el-button type="primary" @click="submitBackup">开始备份</el-button>
      </template>
    </el-dialog>

    <!-- 详情对话框 -->
    <el-dialog v-model="showDetailDialog" title="备份详情" width="520px">
      <el-descriptions v-if="selectedBackup" :column="2" border>
        <el-descriptions-item label="ID">{{ selectedBackup.id }}</el-descriptions-item>
        <el-descriptions-item label="类型">{{ backupTypeLabel(selectedBackup.backupType) }}</el-descriptions-item>
        <el-descriptions-item label="范围">{{ selectedBackup.backupScope }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="selectedBackup.status === 'SUCCESS' ? 'success' : selectedBackup.status === 'FAILED' ? 'danger' : 'warning'" size="small">{{ statusLabel(selectedBackup.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="大小">{{ selectedBackup.fileSizeMb || '-' }} MB</el-descriptions-item>
        <el-descriptions-item label="路径" :span="2">{{ selectedBackup.filePath || '-' }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ formatTime(selectedBackup.startedAt) }}</el-descriptions-item>
        <el-descriptions-item label="完成时间">{{ formatTime(selectedBackup.completedAt) }}</el-descriptions-item>
        <el-descriptions-item v-if="selectedBackup.errorMessage" label="错误信息" :span="2">
          <span style="color:#F56C6C">{{ selectedBackup.errorMessage }}</span>
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/endpoints'

const backups = ref<any[]>([])
const loading = ref(false)
const page = ref(1)
const total = ref(0)
const filterType = ref('')
const filterStatus = ref('')

const showCreateDialog = ref(false)
const showDetailDialog = ref(false)
const selectedBackup = ref<any>(null)
const backupForm = reactive({ backupType: 'FULL', backupScope: 'ALL', filePath: '' })

function formatTime(t: string) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }
function backupTypeLabel(t: string) { const m: Record<string, string> = { FULL: '全量', INCREMENTAL: '增量', CONFIG_ONLY: '仅配置' }; return m[t] || t }
function statusLabel(s: string) { const m: Record<string, string> = { RUNNING: '运行中', SUCCESS: '成功', FAILED: '失败' }; return m[s] || s }

async function loadBackups() {
  loading.value = true
  try {
    const params: any = { page: page.value - 1, size: 20 }
    if (filterType.value) params.backupType = filterType.value
    if (filterStatus.value) params.status = filterStatus.value
    const res = await adminApi.listBackups(params)
    const data = res.data as any
    backups.value = data.content || []
    total.value = data.totalElements || 0
  } finally { loading.value = false }
}

async function submitBackup() {
  await adminApi.createBackup({ ...backupForm })
  ElMessage.success('备份已启动')
  showCreateDialog.value = false
  loadBackups()
}

function viewDetail(row: any) { selectedBackup.value = row; showDetailDialog.value = true }

async function deleteBackup(id: number) {
  await ElMessageBox.confirm('确定删除此备份记录？', '提示', { type: 'warning' })
  await adminApi.deleteBackup(id)
  ElMessage.success('已删除')
  loadBackups()
}

onMounted(() => loadBackups())
</script>

<style scoped>
.data-backup { padding: 20px; }
.toolbar { display: flex; align-items: center; }
</style>
