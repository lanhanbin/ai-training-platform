<template>
  <div class="content-audit">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="待审核" name="pending">
        <el-card style="margin-top:12px">
          <el-table :data="pendingItems" stripe>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="type" label="类型" width="100">
              <template #default="{ row }">
                <el-tag size="small">{{ typeLabel(row.type) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
            <el-table-column prop="author" label="提交者" width="100" />
            <el-table-column prop="submitTime" label="提交时间" width="160">
              <template #default="{ row }">{{ formatTime(row.submitTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="200">
              <template #default="{ row }">
                <el-button text type="success" size="small" @click="approveItem(row)">通过</el-button>
                <el-button text type="danger" size="small" @click="rejectItem(row)">驳回</el-button>
                <el-button text type="primary" size="small" @click="viewItem(row)">查看</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="已审核" name="done">
        <el-card style="margin-top:12px">
          <el-table :data="doneItems" stripe>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="type" label="类型" width="100">
              <template #default="{ row }">
                <el-tag size="small">{{ typeLabel(row.type) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
            <el-table-column prop="author" label="提交者" width="100" />
            <el-table-column prop="result" label="结果" width="80">
              <template #default="{ row }">
                <el-tag :type="row.result === 'approved' ? 'success' : 'danger'" size="small">
                  {{ row.result === 'approved' ? '通过' : '驳回' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="reviewer" label="审核人" width="100" />
            <el-table-column prop="reviewTime" label="审核时间" width="160">
              <template #default="{ row }">{{ formatTime(row.reviewTime) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="举报管理" name="reports">
        <el-card style="margin-top:12px">
          <el-table :data="reportItems" stripe>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="reason" label="举报原因" width="120">
              <template #default="{ row }">
                <el-tag :type="row.reason === '违规内容' ? 'danger' : row.reason === '抄袭' ? 'warning' : ''" size="small">{{ row.reason }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="targetType" label="目标类型" width="100" />
            <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
            <el-table-column prop="reporter" label="举报人" width="100" />
            <el-table-column prop="reportTime" label="举报时间" width="160">
              <template #default="{ row }">{{ formatTime(row.reportTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <el-button text type="danger" size="small" @click="handleReport(row, 'remove')">移除内容</el-button>
                <el-button text type="primary" size="small" @click="handleReport(row, 'dismiss')">驳回举报</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'

const activeTab = ref('pending')

interface ContentItem {
  id: number
  type?: string
  title?: string
  author?: string
  submitTime?: string
  result?: string
  reviewer?: string
  reviewTime?: string
  reason?: string
  targetType?: string
  description?: string
  reporter?: string
  reportTime?: string
}

const pendingItems = ref<ContentItem[]>([
  { id: 1, type: 'course', title: '深度学习实战手册 v2.0', author: 'teacher001', submitTime: '2026-07-09 10:30' },
  { id: 2, type: 'experiment', title: '图像分类实验-高级版', author: 'teacher002', submitTime: '2026-07-09 09:15' },
  { id: 3, type: 'dataset', title: '医学影像数据集-胸部X光', author: 'teacher001', submitTime: '2026-07-08 16:45' },
  { id: 4, type: 'report', title: 'NLP情感分析实验报告', author: 'student015', submitTime: '2026-07-08 14:20' },
])

const doneItems = ref<ContentItem[]>([
  { id: 1, type: 'course', title: 'Python 基础入门', author: 'teacher001', result: 'approved', reviewer: 'admin', reviewTime: '2026-07-08 11:00' },
  { id: 2, type: 'dataset', title: 'CIFAR-100 数据集', author: 'teacher002', result: 'approved', reviewer: 'admin', reviewTime: '2026-07-07 15:30' },
  { id: 3, type: 'experiment', title: '目标检测实验 v1', author: 'teacher001', result: 'rejected', reviewer: 'admin', reviewTime: '2026-07-07 10:00' },
])

const reportItems = ref<ContentItem[]>([
  { id: 1, reason: '违规内容', targetType: '实验报告', description: '包含不当言论', reporter: 'student003', reportTime: '2026-07-09 08:00' },
  { id: 2, reason: '抄袭', targetType: '课程作业', description: '与同学提交内容高度相似', reporter: 'teacher002', reportTime: '2026-07-08 17:00' },
])

function formatTime(t: string) { return t || '-' }
function typeLabel(t: string) { const m: Record<string, string> = { course: '课程', experiment: '实验', dataset: '数据集', report: '报告' }; return m[t] || t }

function approveItem(row: ContentItem) {
  pendingItems.value = pendingItems.value.filter(i => i.id !== row.id)
  doneItems.value.unshift({ ...row, result: 'approved', reviewer: 'admin', reviewTime: new Date().toLocaleString('zh-CN') })
  ElMessage.success(`"${row.title}" 已通过审核`)
}

function rejectItem(row: ContentItem) {
  pendingItems.value = pendingItems.value.filter(i => i.id !== row.id)
  doneItems.value.unshift({ ...row, result: 'rejected', reviewer: 'admin', reviewTime: new Date().toLocaleString('zh-CN') })
  ElMessage.warning(`"${row.title}" 已驳回`)
}

function viewItem(row: ContentItem) { ElMessage.info(`查看: ${row.title}`) }

function handleReport(row: ContentItem, action: string) {
  reportItems.value = reportItems.value.filter(i => i.id !== row.id)
  ElMessage.success(action === 'remove' ? '内容已移除' : '举报已驳回')
}
</script>

<style scoped>
.content-audit { padding: 20px; }
</style>
