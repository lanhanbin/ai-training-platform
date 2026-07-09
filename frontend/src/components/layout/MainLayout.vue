<template>
  <div class="main-layout">
    <!-- 侧边栏 -->
    <aside class="sidebar" :class="{ collapsed: sidebarCollapsed }">
      <div class="sidebar-header">
        <div class="logo">
          <span class="logo-icon">🧠</span>
          <span class="logo-text" v-show="!sidebarCollapsed">AI 通识实训</span>
        </div>
      </div>
      <nav class="sidebar-nav">
        <template v-for="item in menuItems" :key="item.path || item.label">
          <div v-if="item.type === 'divider'" class="nav-divider">
            <span v-show="!sidebarCollapsed">{{ item.label }}</span>
          </div>
          <router-link
            v-else
            :to="item.path"
            class="nav-item"
            :class="{ active: isActive(item.path) }"
          >
            <span class="nav-icon">{{ item.icon }}</span>
            <span class="nav-label" v-show="!sidebarCollapsed">{{ item.label }}</span>
          </router-link>
        </template>
      </nav>
      <div class="sidebar-footer">
        <button class="collapse-btn" @click="sidebarCollapsed = !sidebarCollapsed">
          {{ sidebarCollapsed ? '▶' : '◀' }}
        </button>
      </div>
    </aside>

    <!-- 主内容区 -->
    <div class="main-content">
      <!-- 顶栏 -->
      <header class="topbar">
        <div class="topbar-left">
          <span class="page-title">{{ currentTitle }}</span>
        </div>
        <div class="topbar-right">
          <!-- 角色切换 -->
          <el-dropdown trigger="click" @command="handleRoleSwitch">
            <span class="role-badge" :class="currentRoleClass">
              {{ roleLabel }}
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="student">🎓 学生端</el-dropdown-item>
                <el-dropdown-item command="teacher">👨‍🏫 教师端</el-dropdown-item>
                <el-dropdown-item command="admin">⚙️ 管理端</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <!-- 通知 -->
          <el-badge :value="3" class="notice-badge">
            <el-button :icon="Bell" circle size="small" />
          </el-badge>
          <!-- 用户 -->
          <el-dropdown trigger="click">
            <span class="user-info">
              <el-avatar :size="32" icon="UserFilled" />
              <span class="user-name">{{ userStore.user?.realName || '用户' }}</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item>个人设置</el-dropdown-item>
                <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <!-- 页面内容 -->
      <main class="page-content">
        <router-view />
      </main>
    </div>

    <!-- AI 助教浮窗 (学生端) -->
    <div v-if="currentRole === 'STUDENT'" class="ai-assistant-fab" @click="showAiPanel = true">
      <span>🎓</span>
    </div>

    <!-- AI 助教面板 -->
    <AiAssistantPanel
      :visible="showAiPanel"
      @close="showAiPanel = false"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { Bell } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import AiAssistantPanel from '@/components/ai/AiAssistantPanel.vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const sidebarCollapsed = ref(false)
const showAiPanel = ref(false)

// 根据当前角色获取菜单（后端角色为 STUDENT/TEACHER/SUPER_ADMIN/ADMIN）
const menuItems = computed(() => {
  const role = userStore.currentRole
  if (role === 'STUDENT') return studentMenu
  if (role === 'TEACHER') return teacherMenu
  if (role === 'SUPER_ADMIN' || role === 'ADMIN' || role === 'ACADEMIC_AFFAIRS') return adminMenu
  return []
})

const currentRole = computed(() => userStore.currentRole)
const currentTitle = computed(() => (route.meta.title as string) || '')

const roleLabel = computed(() => {
  const map: Record<string, string> = {
    STUDENT: '🎓 学生端',
    TEACHER: '👨‍🏫 教师端',
    SUPER_ADMIN: '⚙️ 管理端',
    ADMIN: '⚙️ 管理端',
    ACADEMIC_AFFAIRS: '⚙️ 管理端',
  }
  return map[currentRole.value || ''] || ''
})

const currentRoleClass = computed(() => ({
  'role-student': currentRole.value === 'STUDENT',
  'role-teacher': currentRole.value === 'TEACHER',
  'role-admin': currentRole.value === 'SUPER_ADMIN' || currentRole.value === 'ADMIN' || currentRole.value === 'ACADEMIC_AFFAIRS',
}))

/** 前端角色标识 (用于 UI 展示和路由跳转) */
const frontendRole = computed(() => {
  if (currentRole.value === 'STUDENT') return 'student'
  if (currentRole.value === 'TEACHER') return 'teacher'
  return 'admin'
})

function isActive(path: string): boolean {
  return route.path.startsWith(path)
}

function handleRoleSwitch(frontendKey: string) {
  // 实际系统中角色由后端决定，切换角色需重新登录
  userStore.logout()
  router.push('/login')
}

async function handleLogout() {
  await userStore.logout()
}
</script>

<style scoped>
.main-layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
}

/* ===== 侧边栏 ===== */
.sidebar {
  width: var(--sidebar-width);
  min-width: var(--sidebar-width);
  background: var(--sidebar-bg);
  color: var(--sidebar-text);
  display: flex;
  flex-direction: column;
  transition: var(--transition);
  z-index: 100;
}
.sidebar.collapsed {
  width: var(--sidebar-collapsed-width);
  min-width: var(--sidebar-collapsed-width);
}
.sidebar-header {
  height: 64px;
  padding: 0 16px;
  display: flex;
  align-items: center;
}
.logo {
  display: flex;
  align-items: center;
  gap: 10px;
}
.logo-icon { font-size: 24px; }
.logo-text {
  font-size: 16px;
  font-weight: 700;
  color: var(--sidebar-text-active);
  white-space: nowrap;
}

/* ===== 导航 ===== */
.sidebar-nav {
  flex: 1;
  overflow-y: auto;
  padding: 8px;
}
.nav-divider {
  padding: 12px 12px 4px;
  font-size: 11px;
  text-transform: uppercase;
  letter-spacing: 1px;
  opacity: 0.5;
}
.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  color: var(--sidebar-text);
  text-decoration: none;
  transition: var(--transition);
  margin-bottom: 2px;
  cursor: pointer;
}
.nav-item:hover { background: var(--sidebar-hover); color: var(--sidebar-text-active); }
.nav-item.active { background: var(--sidebar-active); color: var(--sidebar-text-active); font-weight: 600; }
.nav-icon { font-size: 18px; width: 24px; text-align: center; }
.nav-label { white-space: nowrap; }

.sidebar-footer {
  padding: 12px;
  border-top: 1px solid rgba(255,255,255,0.1);
}
.collapse-btn {
  width: 100%;
  padding: 6px;
  background: transparent;
  border: none;
  color: var(--sidebar-text);
  cursor: pointer;
  font-size: 14px;
  border-radius: var(--radius-sm);
  transition: var(--transition);
}
.collapse-btn:hover { background: var(--sidebar-hover); }

/* ===== 主内容区 ===== */
.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

/* ===== 顶栏 ===== */
.topbar {
  height: var(--topbar-height);
  background: var(--bg-card);
  border-bottom: 1px solid var(--border-color);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  box-shadow: var(--shadow-sm);
  z-index: 50;
}
.topbar-left { display: flex; align-items: center; gap: 16px; }
.page-title { font-size: 18px; font-weight: 600; }
.topbar-right { display: flex; align-items: center; gap: 16px; }
.role-badge {
  padding: 4px 12px;
  border-radius: 20px;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.role-student { background: #e8f5e9; color: #2e7d32; }
.role-teacher { background: #ede7f6; color: #4527a0; }
.role-admin { background: #fce4ec; color: #c62828; }
.user-info { display: flex; align-items: center; gap: 8px; cursor: pointer; }
.user-name { font-size: 14px; }

/* ===== 页面内容 ===== */
.page-content {
  flex: 1;
  overflow-y: auto;
  padding: 24px;
  background: var(--bg-primary);
}

/* ===== AI 助教浮窗 ===== */
.ai-assistant-fab {
  position: fixed;
  bottom: 32px;
  right: 32px;
  width: 56px;
  height: 56px;
  background: var(--primary-color);
  color: white;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  cursor: pointer;
  box-shadow: var(--shadow-lg);
  z-index: 200;
  transition: var(--transition);
}
.ai-assistant-fab:hover { transform: scale(1.1); background: var(--primary-dark); }
</style>

<!-- ===== 菜单配置 ===== -->
<script lang="ts">
interface MenuItem { label: string; icon: string; path: string; type?: string }

const studentMenu: MenuItem[] = [
  { label: '学习首页', icon: '📊', path: '/student/dashboard' },
  { label: '课程中心', icon: '📚', path: '/student/courses' },
  { label: '教学实验', icon: '🔬', path: '/student/courses', type: 'divider' },
  { label: '游乐场实验', icon: '🎮', path: '/student/lab/playground' },
  { label: '零代码实验', icon: '🧩', path: '/student/lab/zero-code' },
  { label: '低代码实验', icon: '💻', path: '/student/lab/low-code' },
  { label: 'AI 对话', icon: '🤖', path: '/student/ai-chat' },
  { label: '多模型对比', icon: '⚖️', path: '/student/model-compare' },
  { label: '学习成果', icon: '📋', path: '/student/assignments', type: 'divider' },
  { label: '我的作业', icon: '📝', path: '/student/assignments' },
  { label: '成绩进度', icon: '📈', path: '/student/grades' },
]

const teacherMenu: MenuItem[] = [
  { label: '教学首页', icon: '📊', path: '/teacher/dashboard' },
  { label: '课程建设', icon: '📚', path: '/teacher/courses' },
  { label: '课程模板', icon: '🗂️', path: '/teacher/templates' },
  { label: '教学资源', icon: '📁', path: '/teacher/resources' },
  { label: '教学实施', icon: '🎯', path: '/teacher/classes', type: 'divider' },
  { label: '班级管理', icon: '👥', path: '/teacher/classes' },
  { label: '课堂监控', icon: '📡', path: '/teacher/monitor' },
  { label: '实验管理', icon: '🔬', path: '/teacher/labs' },
  { label: '教学评估', icon: '📋', path: '/teacher/review', type: 'divider' },
  { label: '作业批改', icon: '✍️', path: '/teacher/review' },
  { label: '考试管理', icon: '📄', path: '/teacher/exams' },
  { label: '成绩分析', icon: '📈', path: '/teacher/analysis' },
  { label: '课程迭代', icon: '🔄', path: '/teacher/iteration' },
]

const adminMenu: MenuItem[] = [
  { label: '运维总览', icon: '📊', path: '/admin/dashboard' },
  { label: '资源管理', icon: '🖥️', path: '/admin/gpu' },
  { label: '模型管理', icon: '🤖', path: '/admin/models' },
  { label: '部署向导', icon: '🚀', path: '/admin/deploy' },
  { label: '系统管理', icon: '⚙️', path: '/admin/config' },
  { label: '用户管理', icon: '👥', path: '/admin/users' },
  { label: '运营管理', icon: '🗄️', path: '/admin/archive', type: 'divider' },
  { label: '学期归档', icon: '📦', path: '/admin/archive' },
  { label: '内容审核', icon: '✅', path: '/admin/content' },
  { label: '安全审计', icon: '🔒', path: '/admin/security' },
  { label: '系统升级', icon: '⬆️', path: '/admin/upgrade' },
  { label: '数据备份', icon: '💾', path: '/admin/backup' },
]
</script>
