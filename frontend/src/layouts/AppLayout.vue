<template>
  <div class="layout" :class="{ collapsed }">
    <div v-if="mobileOpen" class="mask" @click="mobileOpen = false"></div>
    <aside class="sidebar" :class="{ open: mobileOpen }">
      <div class="logo" @click="router.push(auth.isPlatform ? '/platform/dashboard' : '/dashboard')">
        <div class="logo-mark">G</div>
        <div v-show="!collapsed || mobileOpen" class="logo-text">
          <div class="logo-title">GlowDesk</div>
          <div class="logo-sub">美业云管家</div>
        </div>
      </div>
      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="route.path"
          :collapse="collapsed && !mobileOpen"
          :collapse-transition="false"
          router
          class="side-menu"
          background-color="transparent"
          text-color="#a7adc9"
          active-text-color="#ffffff"
          @select="onMenuSelect"
        >
          <template v-for="m in auth.menus" :key="m.id">
            <el-sub-menu v-if="m.children && m.children.length" :index="String(m.id)">
              <template #title>
                <el-icon><component :is="m.icon || 'Menu'" /></el-icon>
                <span>{{ m.name }}</span>
              </template>
              <el-menu-item v-for="c in m.children" :key="c.id" :index="c.path">
                <el-icon><component :is="c.icon || 'Document'" /></el-icon>
                <template #title>{{ c.name }}</template>
              </el-menu-item>
            </el-sub-menu>
            <el-menu-item v-else :index="m.path">
              <el-icon><component :is="m.icon || 'Menu'" /></el-icon>
              <template #title>{{ m.name }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>
      <div v-show="!collapsed || mobileOpen" class="sidebar-foot">
        <div class="plan-chip" v-if="auth.isPlatform">平台运营端</div>
        <div class="plan-chip" v-else>{{ auth.tenantName }}</div>
      </div>
    </aside>

    <div class="main">
      <header class="topbar">
        <div class="left">
          <el-button text circle class="collapse-btn" @click="toggleCollapse">
            <el-icon size="18"><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
          </el-button>
          <div class="crumb">
            <span class="crumb-title">{{ route.meta.title || '工作台' }}</span>
          </div>
        </div>
        <div class="right">
          <el-select
            v-if="!auth.isPlatform && auth.stores.length > 1"
            :model-value="auth.currentStoreId"
            class="store-select"
            size="default"
            @change="onStoreChange"
          >
            <el-option v-for="s in auth.stores" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
          <el-popover placement="bottom-end" :width="330" trigger="click" @show="loadNotifications">
            <template #reference>
              <el-badge :value="unread" :hidden="!unread" class="bell">
                <el-button text circle><el-icon size="18"><Bell /></el-icon></el-button>
              </el-badge>
            </template>
            <div class="notif">
              <div class="notif-head">
                <b>站内通知</b>
                <el-button link type="primary" size="small" @click="readAll">全部已读</el-button>
              </div>
              <div v-if="!notifications.length" class="notif-empty">暂无通知</div>
              <div v-for="n in notifications" :key="n.id" class="notif-item" :class="{ unread: !n.readFlag }" @click="readOne(n)">
                <div class="notif-title">{{ n.title }}</div>
                <div class="notif-content">{{ n.content }}</div>
                <div class="notif-time">{{ fmtTime(n.createdAt) }}</div>
              </div>
            </div>
          </el-popover>
          <el-dropdown @command="onUserCommand">
            <div class="user-chip">
              <div class="avatar">{{ auth.displayName.slice(0, 1) }}</div>
              <div class="user-meta">
                <div class="user-name">{{ auth.displayName }}</div>
                <div class="user-role">{{ auth.isPlatform ? '平台管理员' : roleLabel }}</div>
              </div>
              <el-icon class="muted"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="password">修改密码</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" :key="route.fullPath" />
          </transition>
        </router-view>
      </main>
    </div>

    <el-dialog v-model="profileVisible" title="个人中心" width="460px">
      <el-form :model="profileForm" label-width="80px">
        <el-form-item label="用户名"><el-input :model-value="auth.user?.username" disabled /></el-form-item>
        <el-form-item label="昵称"><el-input v-model="profileForm.nickname" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="profileForm.phone" /></el-form-item>
        <el-form-item label="邮箱"><el-input v-model="profileForm.email" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="profileVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveProfile">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="pwdVisible" title="修改密码" width="440px">
      <el-form :model="pwdForm" label-width="90px">
        <el-form-item label="原密码"><el-input v-model="pwdForm.oldPassword" type="password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="pwdForm.newPassword" type="password" show-password /></el-form-item>
        <el-form-item label="确认密码"><el-input v-model="pwdForm.confirm" type="password" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePassword">确认修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { http } from '@/api/http'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const collapsed = ref(false)
const mobileOpen = ref(false)
const profileVisible = ref(false)
const pwdVisible = ref(false)
const saving = ref(false)
const profileForm = reactive({ nickname: '', phone: '', email: '' })
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const notifications = ref<any[]>([])
const unread = ref(0)

const roleLabel = computed(() => {
  if (auth.permissions.includes('order:cashier') && !auth.permissions.includes('system:user:list')) return '门店员工'
  return '管理员'
})

function toggleCollapse() {
  if (window.innerWidth <= 860) {
    mobileOpen.value = !mobileOpen.value
  } else {
    collapsed.value = !collapsed.value
  }
}
function onMenuSelect() {
  mobileOpen.value = false
}
async function onStoreChange(id: number) {
  await auth.switchStore(id)
  ElMessage.success('已切换门店')
  window.location.reload()
}
function onUserCommand(cmd: string) {
  if (cmd === 'logout') {
    auth.logout().then(() => router.replace('/login'))
  } else if (cmd === 'profile') {
    profileForm.nickname = auth.user?.nickname || ''
    profileForm.phone = auth.user?.phone || ''
    profileForm.email = auth.user?.email || ''
    profileVisible.value = true
  } else if (cmd === 'password') {
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdForm.confirm = ''
    pwdVisible.value = true
  }
}
async function saveProfile() {
  saving.value = true
  try {
    await http.put('/auth/profile', { ...profileForm })
    await auth.fetchMe()
    ElMessage.success('资料已更新')
    profileVisible.value = false
  } finally {
    saving.value = false
  }
}
async function savePassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) {
    ElMessage.warning('请填写完整')
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  saving.value = true
  try {
    await http.put('/auth/password', { oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    ElMessage.success('密码修改成功，请重新登录')
    pwdVisible.value = false
    await auth.logout()
    router.replace('/login')
  } finally {
    saving.value = false
  }
}
async function loadNotifications() {
  try {
    const data: any = await http.get('/system/notifications')
    notifications.value = data.list || data.records || (Array.isArray(data) ? data : [])
    unread.value = data.unreadCount ?? data.unread ?? notifications.value.filter((n: any) => !n.readFlag).length
  } catch {
    notifications.value = []
  }
}
async function readOne(n: any) {
  if (!n.readFlag) {
    await http.post(`/system/notifications/${n.id}/read`)
    n.readFlag = true
    unread.value = Math.max(0, unread.value - 1)
  }
}
async function readAll() {
  await http.post('/system/notifications/read-all')
  notifications.value.forEach((n: any) => (n.readFlag = true))
  unread.value = 0
}
function fmtTime(v: string) {
  return v ? v.replace('T', ' ').slice(0, 16) : ''
}
onMounted(() => {
  if (window.innerWidth <= 860) collapsed.value = true
})
</script>

<style scoped lang="scss">
.layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
  background: var(--gd-bg);
}
.sidebar {
  width: 226px;
  flex-shrink: 0;
  background: linear-gradient(180deg, #201f3f 0%, #191a33 55%, #15162b 100%);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease;
  z-index: 30;
  .logo {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 18px 18px 12px;
    cursor: pointer;
    .logo-mark {
      width: 36px;
      height: 36px;
      border-radius: 10px;
      background: linear-gradient(135deg, #7c6cf0, #f26b9a);
      display: flex;
      align-items: center;
      justify-content: center;
      color: #fff;
      font-weight: 800;
      font-size: 19px;
      flex-shrink: 0;
    }
    .logo-title {
      color: #fff;
      font-weight: 700;
      font-size: 17px;
      letter-spacing: 0.4px;
      line-height: 1.1;
    }
    .logo-sub {
      color: #8f96b8;
      font-size: 11px;
      margin-top: 3px;
      letter-spacing: 1px;
    }
  }
  .menu-scroll {
    flex: 1;
    min-height: 0;
  }
  .side-menu {
    border-right: none;
    padding: 6px 8px;
    :deep(.el-menu-item),
    :deep(.el-sub-menu__title) {
      height: 44px;
      line-height: 44px;
      border-radius: 10px;
      margin: 2px 0;
      font-size: 14px;
    }
    :deep(.el-menu-item.is-active) {
      background: linear-gradient(90deg, rgba(124, 108, 240, 0.95), rgba(242, 107, 154, 0.75));
      font-weight: 600;
      box-shadow: 0 6px 16px rgba(109, 94, 252, 0.35);
    }
    :deep(.el-menu-item:hover),
    :deep(.el-sub-menu__title:hover) {
      background: rgba(255, 255, 255, 0.06);
      color: #fff;
    }
    :deep(.el-sub-menu .el-menu-item) {
      min-width: 0;
      padding-left: 42px !important;
    }
  }
  .sidebar-foot {
    padding: 12px 16px 18px;
    .plan-chip {
      font-size: 12px;
      color: #b6bade;
      background: rgba(255, 255, 255, 0.07);
      border-radius: 8px;
      padding: 8px 10px;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
  }
}
.layout.collapsed .sidebar {
  width: 72px;
  .logo {
    padding: 18px 18px 12px;
  }
  .side-menu :deep(.el-sub-menu .el-menu-item) {
    padding-left: 20px !important;
  }
}
.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.topbar {
  height: 62px;
  flex-shrink: 0;
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid var(--gd-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px 0 12px;
  .left {
    display: flex;
    align-items: center;
    gap: 6px;
  }
  .crumb-title {
    font-size: 16px;
    font-weight: 600;
  }
  .right {
    display: flex;
    align-items: center;
    gap: 10px;
  }
  .store-select {
    width: 170px;
  }
}
.user-chip {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 5px 10px 5px 6px;
  border-radius: 12px;
  cursor: pointer;
  transition: background 0.15s;
  &:hover {
    background: #f1f2fa;
  }
  .avatar {
    width: 34px;
    height: 34px;
    border-radius: 10px;
    background: linear-gradient(135deg, #7c6cf0, #f26b9a);
    color: #fff;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
  }
  .user-name {
    font-size: 13px;
    font-weight: 600;
    line-height: 1.2;
  }
  .user-role {
    font-size: 11px;
    color: var(--gd-ink-3);
    margin-top: 2px;
  }
}
.content {
  flex: 1;
  overflow: auto;
  padding: 18px 20px 28px;
}
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.12s ease;
}
.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
.notif-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.notif-empty {
  color: var(--gd-ink-3);
  text-align: center;
  padding: 18px 0;
}
.notif-item {
  padding: 9px 10px;
  border-radius: 10px;
  cursor: pointer;
  margin-bottom: 4px;
  &:hover {
    background: #f6f7fc;
  }
  &.unread {
    background: #f2f1ff;
    .notif-title::after {
      content: '';
      display: inline-block;
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: #f26b9a;
      margin-left: 6px;
      vertical-align: middle;
    }
  }
  .notif-title {
    font-size: 13px;
    font-weight: 600;
  }
  .notif-content {
    font-size: 12px;
    color: var(--gd-ink-2);
    margin: 3px 0;
    line-height: 1.5;
  }
  .notif-time {
    font-size: 11px;
    color: var(--gd-ink-3);
  }
}
.mask {
  display: none;
}
@media (max-width: 860px) {
  .sidebar {
    position: fixed;
    left: 0;
    top: 0;
    bottom: 0;
    transform: translateX(-100%);
    transition: transform 0.2s ease;
    &.open {
      transform: translateX(0);
    }
  }
  .mask {
    display: block;
    position: fixed;
    inset: 0;
    background: rgba(15, 17, 30, 0.45);
    z-index: 25;
  }
  .content {
    padding: 14px 12px 24px;
  }
  .topbar {
    padding: 0 10px 0 6px;
    .store-select {
      width: 130px;
    }
  }
  .user-meta {
    display: none;
  }
}
</style>
