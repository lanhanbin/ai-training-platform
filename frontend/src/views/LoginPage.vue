<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-header">
        <span class="login-logo">🧠</span>
        <h1>AI 通识实训平台</h1>
        <p>面向职业院校的人工智能通识教育平台</p>
      </div>
      <div class="login-roles">
        <div
          v-for="r in roles"
          :key="r.key"
          class="role-card"
          :class="{ active: selectedRole === r.key }"
          @click="selectRole(r.key)"
        >
          <span class="role-icon">{{ r.icon }}</span>
          <span class="role-key">{{ r.label }}</span>
        </div>
      </div>
      <el-form :model="form" class="login-form">
        <el-form-item>
          <el-input v-model="form.username" placeholder="用户名" size="large">
            <template #prefix><el-icon><User /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" type="password" placeholder="密码" size="large" @keyup.enter="handleLogin">
            <template #prefix><el-icon><Lock /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-button type="primary" size="large" class="login-btn" :loading="loading" @click="handleLogin">
          登 录
        </el-button>
      </el-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import type { LoginRole } from '@/types/auth'

const router = useRouter()
const userStore = useUserStore()

interface RoleOption { key: LoginRole; label: string; icon: string }

const roles: RoleOption[] = [
  { key: 'student', label: '学生端', icon: '🎓' },
  { key: 'teacher', label: '教师端', icon: '👨‍🏫' },
  { key: 'admin', label: '管理员', icon: '⚙️' },
]

const selectedRole = ref<LoginRole>('student')
const loading = ref(false)

const form = ref({ username: '', password: '' })

function selectRole(key: LoginRole) {
  selectedRole.value = key
  const presets: Record<string, { username: string; password: string }> = {
    student: { username: 'student001', password: 'student123' },
    teacher: { username: 'teacher001', password: 'teacher123' },
    admin: { username: 'admin', password: 'admin123' },
  }
  form.value = presets[key]
}

// 初始化预填
selectRole('student')

async function handleLogin() {
  if (!form.value.username || !form.value.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }

  loading.value = true
  try {
    await userStore.login(form.value.username, form.value.password, selectedRole.value)

    ElMessage.success('登录成功')

    const routeMap: Record<string, string> = {
      student: '/student/dashboard',
      teacher: '/teacher/dashboard',
      admin: '/admin/dashboard',
    }
    router.push(routeMap[selectedRole.value])
  } catch (error: any) {
    const msg = error?.response?.data?.message || error?.message || '登录失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #6c5ce7 0%, #a29bfe 50%, #dfe6e9 100%);
}
.login-card {
  width: 420px;
  background: white;
  border-radius: var(--radius-lg);
  padding: 40px;
  box-shadow: var(--shadow-lg);
}
.login-header {
  text-align: center;
  margin-bottom: 32px;
}
.login-logo { font-size: 48px; }
.login-header h1 { font-size: 24px; margin: 12px 0 4px; color: var(--text-primary); }
.login-header p { font-size: 14px; color: var(--text-secondary); }

.login-roles {
  display: flex;
  gap: 12px;
  margin-bottom: 28px;
}
.role-card {
  flex: 1;
  padding: 12px;
  text-align: center;
  border: 2px solid var(--border-color);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: var(--transition);
}
.role-card:hover { border-color: var(--primary-light); background: #f8f7ff; }
.role-card.active { border-color: var(--primary-color); background: #ede7f6; }
.role-icon { font-size: 28px; display: block; margin-bottom: 4px; }
.role-key { font-size: 13px; font-weight: 600; color: var(--text-secondary); }

.login-form { margin-top: 8px; }
.login-btn { width: 100%; }
</style>
