<template>
  <div class="system-upgrade">
    <div class="toolbar">
      <el-button type="primary" @click="showCreateDialog = true">新建升级</el-button>
    </div>

    <el-card style="margin-top:16px">
      <el-table :data="upgrades" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="isMajor" label="级别" width="80">
          <template #default="{ row }">
            <el-tag :type="row.isMajor ? 'danger' : ''" size="small">{{ row.isMajor ? '大版本' : '小版本' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="fromVersion" label="原版本" width="100" />
        <el-table-column prop="toVersion" label="目标版本" width="100" />
        <el-table-column prop="description" label="描述" min-width="250" show-overflow-tooltip />
        <el-table-column prop="durationMinutes" label="耗时(分)" width="90" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="240">
          <template #default="{ row }">
            <el-button v-if="row.status === 'PENDING'" text type="success" size="small" @click="startUpgrade(row.id)">开始</el-button>
            <el-button v-if="row.status === 'RUNNING'" text type="primary" size="small" @click="completeUpgrade(row.id)">完成</el-button>
            <el-button v-if="row.status === 'RUNNING'" text type="danger" size="small" @click="rollbackUpgrade(row.id)">回滚</el-button>
            <el-button text type="danger" size="small" @click="deleteUpgrade(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="page"
        :page-size="20"
        :total="total"
        layout="total, prev, pager, next"
        style="margin-top:16px;justify-content:flex-end"
        @current-change="loadUpgrades"
      />
    </el-card>

    <!-- 新建升级对话框 -->
    <el-dialog v-model="showCreateDialog" title="新建升级记录" width="480px">
      <el-form label-width="100px">
        <el-form-item label="原版本" required>
          <el-input v-model="upgradeForm.fromVersion" placeholder="v1.2.0" />
        </el-form-item>
        <el-form-item label="目标版本" required>
          <el-input v-model="upgradeForm.toVersion" placeholder="v1.3.0" />
        </el-form-item>
        <el-form-item label="大版本升级">
          <el-switch v-model="upgradeForm.isMajor" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="upgradeForm.description" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="变更日志">
          <el-input v-model="upgradeForm.changelog" type="textarea" :rows="4" placeholder='["新增功能A", "修复Bug B", "优化性能C"]' />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDialog = false">取消</el-button>
        <el-button type="primary" @click="submitUpgrade">确定</el-button>
      </template>
    </el-dialog>

    <!-- 完成升级对话框 -->
    <el-dialog v-model="showCompleteDialog" title="完成升级" width="360px">
      <el-form label-width="80px">
        <el-form-item label="耗时(分钟)">
          <el-input-number v-model="durationMinutes" :min="0" :max="1440" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCompleteDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmComplete">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/endpoints'

const upgrades = ref<any[]>([])
const loading = ref(false)
const page = ref(1)
const total = ref(0)

const showCreateDialog = ref(false)
const showCompleteDialog = ref(false)
const completingId = ref<number | null>(null)
const durationMinutes = ref(5)

const upgradeForm = reactive({ fromVersion: '', toVersion: '', isMajor: false, description: '', changelog: '[]' })

function formatTime(t: string) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }
function statusLabel(s: string) { const m: Record<string, string> = { PENDING: '待执行', RUNNING: '运行中', SUCCESS: '成功', ROLLED_BACK: '已回滚' }; return m[s] || s }
function statusType(s: string) { const m: Record<string, string> = { PENDING: 'info', RUNNING: 'warning', SUCCESS: 'success', ROLLED_BACK: 'danger' }; return m[s] || '' }

async function loadUpgrades() {
  loading.value = true
  try {
    const res = await adminApi.listUpgrades({ page: page.value - 1, size: 20 })
    const data = res.data as any
    upgrades.value = data.content || []
    total.value = data.totalElements || 0
  } finally { loading.value = false }
}

async function submitUpgrade() {
  await adminApi.createUpgrade({
    fromVersion: upgradeForm.fromVersion,
    toVersion: upgradeForm.toVersion,
    isMajor: upgradeForm.isMajor,
    description: upgradeForm.description,
    changelog: upgradeForm.changelog,
  })
  ElMessage.success('升级记录已创建')
  showCreateDialog.value = false
  loadUpgrades()
}

async function startUpgrade(id: number) {
  await adminApi.startUpgrade(id)
  ElMessage.success('升级已启动')
  loadUpgrades()
}

function completeUpgrade(id: number) {
  completingId.value = id
  durationMinutes.value = 5
  showCompleteDialog.value = true
}

async function confirmComplete() {
  if (completingId.value) {
    await adminApi.completeUpgrade(completingId.value, durationMinutes.value)
    ElMessage.success('升级已完成')
    showCompleteDialog.value = false
    loadUpgrades()
  }
}

async function rollbackUpgrade(id: number) {
  await ElMessageBox.confirm('确定回滚此升级？将恢复到原版本。', '危险操作', { type: 'error' })
  await adminApi.rollbackUpgrade(id)
  ElMessage.success('升级已回滚')
  loadUpgrades()
}

async function deleteUpgrade(id: number) {
  await ElMessageBox.confirm('确定删除此升级记录？', '提示', { type: 'warning' })
  await adminApi.deleteUpgrade(id)
  ElMessage.success('已删除')
  loadUpgrades()
}

onMounted(() => loadUpgrades())
</script>

<style scoped>
.system-upgrade { padding: 20px; }
.toolbar { display: flex; align-items: center; }
</style>
