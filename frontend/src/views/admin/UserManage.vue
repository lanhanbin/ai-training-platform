<template>
  <div class="user-manage">
    <!-- 顶部操作栏 -->
    <div class="toolbar">
      <div class="toolbar-left">
        <el-input v-model="searchText" placeholder="搜索用户名" clearable style="width:220px" @clear="loadUsers" @keyup.enter="loadUsers" />
        <el-select v-model="filterRole" placeholder="角色筛选" clearable style="width:140px;margin-left:12px" @change="loadUsers">
          <el-option label="超级管理员" value="SUPER_ADMIN" />
          <el-option label="管理员" value="ADMIN" />
          <el-option label="教师" value="TEACHER" />
          <el-option label="学生" value="STUDENT" />
          <el-option label="教务" value="ACADEMIC_AFFAIRS" />
        </el-select>
        <el-select v-model="filterStatus" placeholder="状态" clearable style="width:120px;margin-left:12px" @change="loadUsers">
          <el-option label="正常" :value="1" />
          <el-option label="停用" :value="0" />
          <el-option label="锁定" :value="-1" />
        </el-select>
      </div>
      <el-button type="primary" @click="showCreateDialog = true">新建用户</el-button>
    </div>

    <!-- 用户表格 -->
    <el-card style="margin-top:16px">
      <el-table :data="userList" v-loading="loading" stripe>
        <el-table-column prop="username" label="用户名" width="120" />
        <el-table-column prop="realName" label="姓名" width="100" />
        <el-table-column prop="role" label="角色" width="120">
          <template #default="{ row }">
            <el-tag :type="roleTagType(row.role)" size="small">{{ roleLabel(row.role) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : row.status === -1 ? 'danger' : 'info'" size="small">
              {{ row.status === 1 ? '正常' : row.status === -1 ? '锁定' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="studentNo" label="学号" width="110" />
        <el-table-column prop="teacherNo" label="工号" width="110" />
        <el-table-column prop="className" label="班级" width="120" show-overflow-tooltip />
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
        <el-table-column prop="lastLoginAt" label="最后登录" width="160">
          <template #default="{ row }">{{ formatTime(row.lastLoginAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="editUser(row)">编辑</el-button>
            <el-dropdown trigger="click" @command="(cmd: string) => handleUserAction(cmd, row)">
              <el-button text type="primary" size="small">更多<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="role">修改角色</el-dropdown-item>
                  <el-dropdown-item command="status">切换状态</el-dropdown-item>
                  <el-dropdown-item command="password">重置密码</el-dropdown-item>
                  <el-dropdown-item command="delete" divided>删除用户</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </el-table>

      <div style="margin-top:16px;display:flex;justify-content:flex-end">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @size-change="loadUsers"
          @current-change="loadUsers"
        />
      </div>
    </el-card>

    <!-- 创建/编辑对话框 -->
    <el-dialog v-model="showCreateDialog" :title="editingUser ? '编辑用户' : '新建用户'" width="560px" @closed="resetForm">
      <el-form ref="formRef" :model="form" label-width="90px">
        <el-form-item label="用户名" required>
          <el-input v-model="form.username" :disabled="!!editingUser" />
        </el-form-item>
        <el-form-item label="密码" required>
          <el-input v-model="form.password" type="password" show-password />
        </el-form-item>
        <el-form-item label="真实姓名" required>
          <el-input v-model="form.realName" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.role">
            <el-option label="学生" value="STUDENT" />
            <el-option label="教师" value="TEACHER" />
            <el-option label="管理员" value="ADMIN" />
            <el-option label="教务" value="ACADEMIC_AFFAIRS" />
          </el-select>
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="学号/工号">
          <el-input v-model="form.studentNo" placeholder="学号 (学生填写)" style="width:48%" />
          <el-input v-model="form.teacherNo" placeholder="工号 (教师填写)" style="width:48%;margin-left:4%" />
        </el-form-item>
        <el-form-item label="班级">
          <el-input v-model="form.className" />
        </el-form-item>
        <el-form-item label="年级">
          <el-input v-model="form.grade" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDialog = false">取消</el-button>
        <el-button type="primary" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <!-- 修改角色对话框 -->
    <el-dialog v-model="showRoleDialog" title="修改角色" width="400px">
      <el-form label-width="70px">
        <el-form-item label="用户">{{ targetUser?.username }}</el-form-item>
        <el-form-item label="新角色">
          <el-select v-model="newRole">
            <el-option label="学生" value="STUDENT" />
            <el-option label="教师" value="TEACHER" />
            <el-option label="管理员" value="ADMIN" />
            <el-option label="教务" value="ACADEMIC_AFFAIRS" />
            <el-option label="超级管理员" value="SUPER_ADMIN" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showRoleDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmRoleChange">确定</el-button>
      </template>
    </el-dialog>

    <!-- 重置密码对话框 -->
    <el-dialog v-model="showPasswordDialog" title="重置密码" width="400px">
      <el-form label-width="70px">
        <el-form-item label="用户">{{ targetUser?.username }}</el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="newPassword" type="password" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showPasswordDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmPasswordReset">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowDown } from '@element-plus/icons-vue'
import { adminApi, type AdminUser } from '@/api/endpoints'

const userList = ref<AdminUser[]>([])
const loading = ref(false)
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)

const searchText = ref('')
const filterRole = ref('')
const filterStatus = ref<number | null>(null)

const showCreateDialog = ref(false)
const showRoleDialog = ref(false)
const showPasswordDialog = ref(false)
const editingUser = ref<AdminUser | null>(null)
const targetUser = ref<AdminUser | null>(null)
const newRole = ref('STUDENT')
const newPassword = ref('')

const form = ref({
  username: '',
  password: '',
  realName: '',
  role: 'STUDENT',
  email: '',
  phone: '',
  studentNo: '',
  teacherNo: '',
  className: '',
  grade: '',
})

function formatTime(t: string) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN')
}

function roleLabel(r: string) {
  const m: Record<string, string> = { SUPER_ADMIN: '超级管理员', ADMIN: '管理员', TEACHER: '教师', STUDENT: '学生', ACADEMIC_AFFAIRS: '教务' }
  return m[r] || r
}

function roleTagType(r: string) {
  const m: Record<string, string> = { SUPER_ADMIN: 'danger', ADMIN: 'warning', TEACHER: 'success', STUDENT: '', ACADEMIC_AFFAIRS: 'info' }
  return m[r] || ''
}

async function loadUsers() {
  loading.value = true
  try {
    // If searching, use search API; otherwise list
    if (searchText.value) {
      const res = await adminApi.searchUser(searchText.value)
      const user = (res.data as any).data || res.data
      userList.value = user ? [user] : []
      total.value = user ? 1 : 0
    } else {
      const res = await adminApi.listUsers({
        page: currentPage.value - 1,
        size: pageSize.value,
        sortBy: 'createdAt',
        sortDir: 'desc',
      })
      const d = res.data as any
      userList.value = (d.data || d).content || d.content || []
      total.value = (d.data || d).totalElements || d.totalElements || 0
    }
  } catch (e) {
    ElMessage.error('加载用户列表失败')
  } finally {
    loading.value = false
  }
}

function editUser(user: AdminUser) {
  editingUser.value = user
  form.value = {
    username: user.username,
    password: '',
    realName: user.realName,
    role: user.role,
    email: user.email || '',
    phone: user.phone || '',
    studentNo: user.studentNo || '',
    teacherNo: user.teacherNo || '',
    className: user.className || '',
    grade: user.grade || '',
  }
  showCreateDialog.value = true
}

function resetForm() {
  editingUser.value = null
  form.value = { username: '', password: '', realName: '', role: 'STUDENT', email: '', phone: '', studentNo: '', teacherNo: '', className: '', grade: '' }
}

async function submitForm() {
  try {
    if (editingUser.value) {
      await adminApi.updateUser(editingUser.value.id, {
        realName: form.value.realName,
        email: form.value.email,
        phone: form.value.phone,
        studentNo: form.value.studentNo,
        teacherNo: form.value.teacherNo,
        className: form.value.className,
        grade: form.value.grade,
      })
      ElMessage.success('用户信息已更新')
    } else {
      await adminApi.createUser({
        username: form.value.username,
        passwordHash: form.value.password,
        realName: form.value.realName,
        role: form.value.role,
        email: form.value.email || undefined,
        phone: form.value.phone || undefined,
        studentNo: form.value.studentNo || undefined,
        teacherNo: form.value.teacherNo || undefined,
        className: form.value.className || undefined,
        grade: form.value.grade || undefined,
      } as any)
      ElMessage.success('用户已创建')
    }
    showCreateDialog.value = false
    loadUsers()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  }
}

function handleUserAction(cmd: string, row: AdminUser) {
  targetUser.value = row
  switch (cmd) {
    case 'role':
      newRole.value = row.role
      showRoleDialog.value = true
      break
    case 'status': {
      const newStatus = row.status === 1 ? 0 : 1
      const label = newStatus === 1 ? '启用' : '停用'
      ElMessageBox.confirm(`确定要${label}用户 "${row.username}" 吗？`, '提示', { type: 'warning' }).then(async () => {
        await adminApi.updateUserStatus(row.id, newStatus)
        ElMessage.success(`用户已${label}`)
        loadUsers()
      }).catch(() => {})
      break
    }
    case 'password':
      newPassword.value = ''
      showPasswordDialog.value = true
      break
    case 'delete':
      ElMessageBox.confirm(`确定要删除用户 "${row.username}" 吗？此操作不可恢复。`, '危险操作', { type: 'error' }).then(async () => {
        await adminApi.deleteUser(row.id)
        ElMessage.success('用户已删除')
        loadUsers()
      }).catch(() => {})
      break
  }
}

async function confirmRoleChange() {
  if (!targetUser.value) return
  await adminApi.updateUserRole(targetUser.value.id, newRole.value)
  ElMessage.success('角色已更新')
  showRoleDialog.value = false
  loadUsers()
}

async function confirmPasswordReset() {
  if (!targetUser.value) return
  await adminApi.resetPassword(targetUser.value.id, newPassword.value)
  ElMessage.success('密码已重置')
  showPasswordDialog.value = false
}

onMounted(() => loadUsers())
</script>

<style scoped>
.user-manage { padding: 20px; }
.toolbar { display: flex; justify-content: space-between; align-items: center; }
.toolbar-left { display: flex; align-items: center; }
</style>
