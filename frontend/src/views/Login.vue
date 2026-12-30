<template>
  <div class="login-page">
    <div class="bg-orb orb-1"></div>
    <div class="bg-orb orb-2"></div>
    <div class="bg-orb orb-3"></div>

    <div class="login-shell">
      <section class="brand">
        <div class="brand-top">
          <div class="logo-mark">G</div>
          <div>
            <div class="brand-name">GlowDesk</div>
            <div class="brand-sub">美业云管家 · 多租户 SaaS</div>
          </div>
        </div>
        <h1>让每一家美业门店<br />都拥有自己的数字店长</h1>
        <p class="brand-desc">客户档案、预约排班、收银开单、会员储值与次卡、营销优惠券、业绩提成、库存与财务报表、AI 客户流失预警 —— 一套系统完整经营。</p>
        <div class="feature-grid">
          <div class="feat" v-for="f in features" :key="f.title">
            <div class="feat-icon"><el-icon size="18"><component :is="f.icon" /></el-icon></div>
            <div>
              <div class="feat-title">{{ f.title }}</div>
              <div class="feat-sub">{{ f.sub }}</div>
            </div>
          </div>
        </div>
        <div class="stats">
          <div><b>15+</b><span>业务模块</span></div>
          <div><b>300+</b><span>接口能力</span></div>
          <div><b>多租户</b><span>数据强隔离</span></div>
        </div>
      </section>

      <section class="form-card">
        <div class="form-head">
          <h2>欢迎回来</h2>
          <p>登录你的 GlowDesk 工作台</p>
        </div>
        <el-form :model="form" @submit.prevent>
          <el-form-item>
            <el-input v-model="form.username" size="large" placeholder="请输入账号" autocomplete="username">
              <template #prefix><el-icon><User /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.password" size="large" type="password" show-password placeholder="请输入密码" @keyup.enter="submit">
              <template #prefix><el-icon><Lock /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">登 录</el-button>
        </el-form>
        <div class="quick">
          <div class="quick-title">演示账号（点击快速填入）</div>
          <div class="quick-list">
            <button type="button" class="quick-btn" @click="fill('platform_admin', 'Admin@123456')">
              <span class="dot plat"></span>
              <div>
                <b>平台管理员</b>
                <small>platform_admin / Admin@123456</small>
              </div>
            </button>
            <button type="button" class="quick-btn" @click="fill('demo_admin', 'Glow@123456')">
              <span class="dot demo"></span>
              <div>
                <b>演示门店管理员</b>
                <small>demo_admin / Glow@123456</small>
              </div>
            </button>
          </div>
        </div>
        <div class="foot">© 2026 GlowDesk · 美业门店数智经营平台</div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

const features = [
  { icon: 'Odometer', title: '经营驾驶舱', sub: '实时营收与趋势' },
  { icon: 'Calendar', title: '预约排班', sub: '冲突自动校验' },
  { icon: 'Money', title: '收银会员', sub: '储值/次卡/积分' },
  { icon: 'TrendCharts', title: '业绩财务', sub: '提成结算与日结' },
  { icon: 'MagicStick', title: 'AI 经营助手', sub: '流失预警与诊断' },
  { icon: 'Lock', title: '权限隔离', sub: '角色/菜单/数据范围' },
]

function fill(u: string, p: string) {
  form.username = u
  form.password = p
}

async function submit() {
  if (!form.username.trim() || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    await auth.login(form.username.trim(), form.password)
    ElMessage.success('登录成功，欢迎回来')
    const redirect = route.query.redirect as string
    if (redirect && redirect !== '/login') {
      router.replace(redirect)
    } else {
      router.replace(auth.isPlatform ? '/platform/dashboard' : '/dashboard')
    }
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
.login-page {
  position: relative;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 28px 18px;
  background: radial-gradient(circle at 15% 20%, #2c2a5e 0%, #1b1b3a 45%, #14152b 100%);
  overflow: hidden;
}
.bg-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(10px);
  opacity: 0.55;
  pointer-events: none;
}
.orb-1 {
  width: 460px;
  height: 460px;
  left: -120px;
  top: -140px;
  background: radial-gradient(circle, #7c6cf0, transparent 65%);
}
.orb-2 {
  width: 520px;
  height: 520px;
  right: -160px;
  bottom: -200px;
  background: radial-gradient(circle, #f26b9a, transparent 65%);
}
.orb-3 {
  width: 300px;
  height: 300px;
  right: 22%;
  top: -120px;
  background: radial-gradient(circle, #2dbfa0, transparent 65%);
  opacity: 0.35;
}
.login-shell {
  position: relative;
  z-index: 2;
  width: 100%;
  max-width: 1080px;
  display: grid;
  grid-template-columns: 1.15fr 0.85fr;
  gap: 34px;
  align-items: center;
}
.brand {
  color: #fff;
  padding: 8px 6px;
  .brand-top {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 34px;
  }
  .logo-mark {
    width: 46px;
    height: 46px;
    border-radius: 14px;
    background: linear-gradient(135deg, #7c6cf0, #f26b9a);
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 24px;
    font-weight: 800;
    box-shadow: 0 10px 26px rgba(124, 108, 240, 0.45);
  }
  .brand-name {
    font-size: 22px;
    font-weight: 700;
    letter-spacing: 0.5px;
  }
  .brand-sub {
    font-size: 12px;
    color: #a9aed2;
    margin-top: 2px;
    letter-spacing: 1.5px;
  }
  h1 {
    font-size: 36px;
    line-height: 1.35;
    margin: 0 0 16px;
    font-weight: 700;
    letter-spacing: 0.5px;
  }
  .brand-desc {
    color: #b9bddb;
    line-height: 1.8;
    font-size: 14px;
    margin: 0 0 26px;
    max-width: 520px;
  }
  .feature-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px;
    max-width: 540px;
  }
  .feat {
    display: flex;
    align-items: center;
    gap: 10px;
    background: rgba(255, 255, 255, 0.06);
    border: 1px solid rgba(255, 255, 255, 0.08);
    border-radius: 12px;
    padding: 10px 12px;
    backdrop-filter: blur(6px);
  }
  .feat-icon {
    width: 34px;
    height: 34px;
    border-radius: 10px;
    background: rgba(124, 108, 240, 0.28);
    display: flex;
    align-items: center;
    justify-content: center;
    color: #cfc8ff;
    flex-shrink: 0;
  }
  .feat-title {
    font-size: 13px;
    font-weight: 600;
  }
  .feat-sub {
    font-size: 11px;
    color: #9ea3c7;
    margin-top: 2px;
  }
  .stats {
    display: flex;
    gap: 34px;
    margin-top: 30px;
    b {
      font-size: 22px;
      display: block;
    }
    span {
      font-size: 12px;
      color: #9ea3c7;
    }
  }
}
.form-card {
  background: rgba(255, 255, 255, 0.97);
  border-radius: 22px;
  padding: 30px 28px 22px;
  box-shadow: 0 30px 70px rgba(8, 9, 24, 0.45);
  .form-head {
    margin-bottom: 22px;
    h2 {
      margin: 0 0 6px;
      font-size: 24px;
      font-weight: 700;
    }
    p {
      margin: 0;
      color: var(--gd-ink-3);
      font-size: 13px;
    }
  }
  .submit {
    width: 100%;
    height: 46px;
    font-size: 15px;
    font-weight: 600;
    border-radius: 12px;
    background: linear-gradient(90deg, #6d5efc, #8f6bf5);
    border: none;
    margin-top: 4px;
  }
  .quick {
    margin-top: 22px;
    .quick-title {
      font-size: 12px;
      color: var(--gd-ink-3);
      margin-bottom: 8px;
    }
    .quick-list {
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    .quick-btn {
      display: flex;
      align-items: center;
      gap: 10px;
      width: 100%;
      text-align: left;
      background: #f7f7fd;
      border: 1px solid #ececf8;
      border-radius: 12px;
      padding: 9px 12px;
      cursor: pointer;
      transition: all 0.15s;
      font-family: inherit;
      b {
        font-size: 13px;
        color: var(--gd-ink);
        display: block;
      }
      small {
        font-size: 11px;
        color: var(--gd-ink-3);
      }
      &:hover {
        border-color: #bdb5ff;
        background: #f1efff;
        transform: translateY(-1px);
      }
    }
    .dot {
      width: 10px;
      height: 10px;
      border-radius: 50%;
      flex-shrink: 0;
      &.plat {
        background: #6d5efc;
      }
      &.demo {
        background: #f26b9a;
      }
    }
  }
  .foot {
    margin-top: 20px;
    text-align: center;
    color: #a3a7bd;
    font-size: 11px;
  }
}
@media (max-width: 900px) {
  .login-shell {
    grid-template-columns: 1fr;
    max-width: 460px;
  }
  .brand {
    display: none;
  }
}
</style>
