<!--
  【代码分类】前端界面与交互实现（兜底视图）—— 成员 4 负责
  【核心功能】404 未知路由兜底页，根据登录状态智能引导返回工作台或登录页。
-->
<script setup>
import { computed } from 'vue'
import { ArrowLeft, House } from '@element-plus/icons-vue'

import BrandMark from '@/components/BrandMark.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

const target = computed(() => (auth.token ? { name: 'dashboard' } : { name: 'login' }))
const targetLabel = computed(() => (auth.token ? '返回工作台' : '返回登录页'))
</script>

<template>
  <main class="not-found-page">
    <div class="not-found-card">
      <div class="brand-line">
        <BrandMark :size="42" />
        <div>
          <strong>DormCare</strong>
          <span>学生宿舍报修系统</span>
        </div>
      </div>

      <p class="code">404</p>
      <h1>走错宿舍楼了？</h1>
      <p class="desc">你访问的页面不存在，可能已经搬走，或者地址输入有误。</p>

      <router-link :to="target" class="back-link">
        <el-icon><component :is="auth.token ? House : ArrowLeft" /></el-icon>
        {{ targetLabel }}
      </router-link>
    </div>
  </main>
</template>

<style scoped>
.not-found-page {
  display: grid;
  min-height: 100vh;
  padding: 24px;
  background:
    radial-gradient(circle at 82% 12%, rgba(242, 180, 90, 0.18) 0%, transparent 32%),
    radial-gradient(circle at 8% 88%, rgba(20, 122, 110, 0.1) 0%, transparent 34%),
    var(--paper);
  place-items: center;
}

.not-found-card {
  width: 100%;
  max-width: 520px;
  padding: 40px;
  text-align: center;
  background: #fff;
  border: 1px solid rgba(12, 42, 52, 0.07);
  border-radius: 26px;
  box-shadow: 0 28px 70px rgba(12, 42, 52, 0.09);
}

.brand-line {
  display: inline-flex;
  align-items: center;
  gap: 11px;
  margin-bottom: 18px;
  text-align: left;
}

.brand-line strong {
  display: block;
  font-size: 17px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--ink-900);
}

.brand-line span {
  display: block;
  margin-top: 3px;
  font-size: 11px;
  letter-spacing: 0.08em;
  color: #87989b;
}

.code {
  margin: 0;
  font-family: var(--font-mono);
  font-size: clamp(4.5rem, 14vw, 6.5rem);
  font-weight: 700;
  line-height: 1;
  letter-spacing: -0.06em;
  color: var(--amber-500);
}

.not-found-card h1 {
  margin: 18px 0 10px;
  font-size: 25px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--ink-900);
}

.desc {
  max-width: 340px;
  margin: 0 auto;
  font-size: 14px;
  line-height: 1.8;
  color: #70858a;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 11px 20px;
  margin-top: 26px;
  font-size: 13.5px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(135deg, #157c70 0%, #0f655c 100%);
  border-radius: 12px;
  box-shadow: 0 12px 24px rgba(15, 101, 92, 0.18);
  transition:
    transform 0.2s ease,
    box-shadow 0.2s ease;
}

.back-link:hover {
  box-shadow: 0 15px 28px rgba(15, 101, 92, 0.24);
  transform: translateY(-1px);
}

@media (max-width: 480px) {
  .not-found-card {
    padding: 30px 22px;
    border-radius: 22px;
  }
}
</style>
