<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <div class="wrap">
    <div class="bg">
      <span class="blob b1"></span>
      <span class="blob b2"></span>
      <span class="blob b3"></span>
      <span class="dots"></span>
      <span class="spark s1"></span>
      <span class="spark s2"></span>
      <span class="spark s3"></span>
      <span class="spark s4"></span>
      <span class="spark s5"></span>
    </div>

    <main class="stage">
      <!-- 左：品牌 -->
      <aside class="pitch">
        <div class="plogo">
          <img src="/logo-mark.png" alt="WPan" />
        </div>
        <h1>{{ siteName }}<span class="vbadge">V1.0</span></h1>
        <p class="ptag">把 WPS 云空间变成你自己的图床</p>
        <p class="psub">不用买对象存储，不用配 CDN。文件就在你自己的网盘里。</p>

        <ul class="plist">
          <li><i>1</i><span><b>单 jar 部署</b>只要一个 MySQL，不用装一堆中间件</span></li>
          <li><i>2</i><span><b>缩略图不卡</b>服务端按宽度缓存，几千张图也顺</span></li>
          <li><i>3</i><span><b>数据自己拿</b>文件在你账号下，随时用 WPS 打开</span></li>
        </ul>

        <div class="pawards">
          <span class="aw"><em>⚡</em>单 jar</span>
          <span class="aw"><em>☁</em>云盘存储</span>
          <span class="aw"><em>✓</em>数据自持</span>
          <span class="aw" title="AGPLNC-3.0-Strict：禁止 Anthropic/Claude（非 MIT 协议）"><em>⚖</em>AGPLNC-3.0-Strict</span>
        </div>
      </aside>

      <!-- 右：表单 -->
      <div class="card box">
        <div class="brand">
          <img class="logo" src="/logo-mark.png" alt="WPan" />
          <h2>{{ siteName }}</h2>
          <p class="sub">WPS 云盘图床 · 自建对象存储</p>
        </div>

        <div class="tabs" :class="{ solo: !allowRegister }">
          <button :class="{ on: mode === 'login' }" @click="switchMode('login')">登录</button>
          <button v-if="allowRegister" :class="{ on: mode === 'register' }" @click="switchMode('register')">注册</button>
        </div>

        <form @submit.prevent="submit">
          <!-- 用户名 -->
          <div class="field">
            <label>用户名</label>
            <input class="inp" :class="userCls" v-model.trim="form.username"
                   autocomplete="username" placeholder="3~32 位，字母数字 _ . -" @blur="touched.username = true" />
            <p v-if="touched.username && userErr" class="tip err">{{ userErr }}</p>
          </div>

          <!-- 昵称 -->
          <div class="field" v-if="mode === 'register'">
            <label>昵称 <span class="opt">可选</span></label>
            <input class="inp" v-model.trim="form.displayName" placeholder="显示名称" />
          </div>

          <!-- 邮箱（启用邮箱验证的部署才有） -->
          <div class="field" v-if="mode === 'register' && needEmail">
            <label>邮箱</label>
            <input class="inp" v-model.trim="form.email" type="email" autocomplete="email"
                   placeholder="用于接收验证码" />
          </div>

          <!-- 验证码 -->
          <div class="field" v-if="mode === 'register' && needEmail">
            <label>验证码</label>
            <div class="coderow">
              <input class="inp" v-model.trim="form.code" inputmode="numeric" maxlength="6"
                     placeholder="6 位数字" autocomplete="one-time-code" />
              <button class="codebtn" type="button" :disabled="codeBusy || countdown > 0" @click="sendCode">
                {{ countdown > 0 ? countdown + ' 秒' : (codeBusy ? '发送中…' : '获取验证码') }}
              </button>
            </div>
          </div>

          <!-- 密码 -->
          <div class="field">
            <label>密码</label>
            <div class="pwd">
              <input class="inp" :class="pwdCls" :type="showPwd ? 'text' : 'password'"
                     v-model="form.password" autocomplete="current-password"
                     placeholder="至少 6 位" @blur="touched.password = true" />
              <button type="button" class="eye" @click="showPwd = !showPwd" tabindex="-1">
                <EyeOff v-if="showPwd" :size="17" :stroke-width="2.2" />
                <Eye v-else :size="17" :stroke-width="2.2" />
              </button>
            </div>
            <div v-if="mode === 'register' && form.password" class="strength">
              <div class="bars">
                <i :class="strength >= 1 ? 'on lv1' : ''"></i>
                <i :class="strength >= 2 ? 'on lv2' : ''"></i>
                <i :class="strength >= 3 ? 'on lv3' : ''"></i>
              </div>
              <span class="s-txt" :class="'lv' + strength">{{ strengthText }}</span>
            </div>
            <p v-if="touched.password && pwdErr" class="tip err">{{ pwdErr }}</p>
          </div>

          <!-- 确认密码 -->
          <div class="field" v-if="mode === 'register'">
            <label>确认密码</label>
            <input class="inp" :class="pwd2Cls" :type="showPwd ? 'text' : 'password'"
                   v-model="form.password2" autocomplete="new-password" placeholder="再输一次" />
            <p v-if="form.password2 && form.password2 !== form.password" class="tip err">两次输入不一致</p>
          </div>

          <div class="row">
            <label class="chk">
              <input type="checkbox" v-model="remember" />
              <span>记住用户名</span>
            </label>
            <button type="button" class="link" @click="tipForgot">忘记密码？</button>
          </div>

          <p v-if="error" class="tip err big">{{ error }}</p>
          <p v-if="okMsg" class="tip ok big">{{ okMsg }}</p>

          <button class="btn primary sub" type="submit" :disabled="busy || !canSubmit">
            {{ busy ? '请稍候…' : (mode === 'login' ? '登录' : '创建账号') }}
          </button>
        </form>

        <div class="foot">
          <template v-if="allowRegister">
            <span class="muted tiny">
              {{ mode === 'login' ? '还没有账号？' : '已有账号？' }}
            </span>
            <button class="link" @click="switchMode(mode === 'login' ? 'register' : 'login')">
              {{ mode === 'login' ? '立即注册' : '去登录' }}
            </button>
          </template>
          <span v-else class="muted tiny">注册暂未开放，需要账号请联系管理员</span>
        </div>

      </div>
    </main>

    <footer class="lfoot">
      <a class="aw" href="https://github.com/losany" target="_blank" rel="noopener">
        <em>✦</em>Made by losany
      </a>
      <a class="aw" href="https://github.com/losany/wpan" target="_blank" rel="noopener">
        <em>◈</em>GitHub
      </a>
      <span class="aw"><em>◍</em>QQ 群 1136671491</span>
    </footer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { api, saveAuth } from '../api'
import { Eye, EyeOff } from 'lucide-vue-next'

const router = useRouter()
const mode = ref('login')
const busy = ref(false)
const error = ref('')
const okMsg = ref('')
const showPwd = ref(false)
const needEmail = ref(false)
const codeBusy = ref(false)
const countdown = ref(0)
let cdTimer = null

const form = reactive({
  email: '',
  code: '', username: '', password: '', password2: '', displayName: '', remember: true })

// 站点公开配置：allow_register 由超管在后台「设置」里控制
const allowRegister = ref(true)
const siteName = ref('WPan')
const touched = reactive({ username: false, password: false, password2: false })

const REMEMBER_KEY = 'wpan_last_user'

/* ---------- 校验 ---------- */
const userErr = computed(() => {
  const u = form.username
  if (!u) return '请输入用户名'
  if (u.length < 3) return '至少 3 个字符'
  if (u.length > 32) return '最多 32 个字符'
  if (!/^[A-Za-z0-9_.-]+$/.test(u)) return '只能用字母、数字和 _ . -'
  return ''
})
const userCls = computed(() => touched.username && userErr.value ? 'bad' : (form.username && !userErr.value ? 'good' : ''))

const pwdErr = computed(() => {
  if (!form.password) return '请输入密码'
  if (form.password.length < 6) return '至少 6 位'
  return ''
})
const pwdCls = computed(() => touched.password && pwdErr.value ? 'bad' : '')

const pwd2Err = computed(() => {
  if (mode.value !== 'register') return ''
  if (!form.password2) return '请再输入一次密码'
  if (form.password2 !== form.password) return '两次输入不一致'
  return ''
})
const pwd2Cls = computed(() => touched.password2 && pwd2Err.value ? 'bad' : (form.password2 && !pwd2Err.value ? 'good' : ''))

const strength = computed(() => {
  const p = form.password
  if (!p) return 0
  let s = 0
  if (p.length >= 6) s++
  if (p.length >= 10) s++
  if (/[A-Z]/.test(p) && /[a-z]/.test(p)) s++
  if (/\d/.test(p)) s++
  if (/[^A-Za-z0-9]/.test(p)) s++
  return Math.min(3, Math.max(1, s <= 2 ? 1 : s <= 3 ? 2 : 3))
})
const strengthText = computed(() => ['', '偏弱', '一般', '很强'][strength.value])

const canSubmit = computed(() => {
  if (mode.value === 'login') return !!form.username && !!form.password
  // 注册模式：启用邮箱验证时，邮箱和 6 位验证码都必须填
  const mailOk = !needEmail.value
    || (/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(form.email) && form.code.length === 6)
  return mailOk && !!form.username && !!form.password && !!form.password2
    && !userErr.value && !pwdErr.value && !pwd2Err.value
})

/* ---------- 行为 ---------- */
function switchMode(m) {
  if (m === 'register' && !allowRegister.value) {
    error.value = '管理员已关闭注册'
    okMsg.value = ''
    return
  }
  mode.value = m
  error.value = ''
  okMsg.value = ''
  form.password = ''
  form.password2 = ''
  touched.username = touched.password = touched.password2 = false
}

function tipForgot() {
  okMsg.value = '请联系管理员重置密码'
  setTimeout(() => { okMsg.value = '' }, 3000)
}

async function submit() {
  error.value = ''
  okMsg.value = ''
  touched.username = touched.password = touched.password2 = true
  if (!canSubmit.value) return

  busy.value = true
  try {
    const r = mode.value === 'login'
      ? await api.login(form.username, form.password)
      : await api.register(form.username, form.password, form.displayName, form.email, form.code)

    if (form.remember) localStorage.setItem(REMEMBER_KEY, form.username)
    else localStorage.removeItem(REMEMBER_KEY)

    saveAuth(r.token, r.user)
    router.push('/dashboard')
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}

onMounted(async () => {
  // 看后端有没有配 SMTP，决定注册表单要不要显示邮箱那几行
  try {
    const c = await api.registerConfig()
    needEmail.value = !!c.requireEmail
  } catch (e) { /* 拿不到就当不需要 */ }
})

async function sendCode() {
  error.value = ''
  okMsg.value = ''
  const em = (form.email || '').trim()
  if (!em) { error.value = '先填一下邮箱'; return }
  codeBusy.value = true
  try {
    const r = await api.sendCode(em)
    countdown.value = Number(r.retryAfter) || 60
    if (cdTimer) clearInterval(cdTimer)
    cdTimer = setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0) { clearInterval(cdTimer); cdTimer = null }
    }, 1000)
    okMsg.value = '验证码已发到 ' + (r.email || em)
  } catch (e) {
    error.value = e.message || '发送失败'
  } finally {
    codeBusy.value = false
  }
}

onMounted(async () => { try { const s = await api.setupStatus(); if (s.needed) { router.replace('/setup'); return } } catch (e) {} })

async function loadPublicConfig() {
  try {
    const c = await api.publicConfig()
    allowRegister.value = c.allow_register !== false
    if (c.site_name) siteName.value = c.site_name
    if (!allowRegister.value && mode.value === 'register') switchMode('login')
  } catch (e) { /* 拉不到就按默认放开，不阻断登录 */ }
}

onMounted(loadPublicConfig)

onMounted(() => {
  const last = localStorage.getItem(REMEMBER_KEY)
  if (last) { form.username = last; form.remember = true }
})
</script>

<style scoped>
/* ============ 布局 ============ */
.wrap {
  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--cb-page, #f4f6fa);
  overflow: hidden;
}

/* 背景装饰 */
.bg { position: absolute; inset: 0; pointer-events: none; overflow: hidden; }
.blob {
  position: absolute; border-radius: 50%; filter: blur(72px); opacity: .55;
  will-change: transform;
  transform: translate3d(0, 0, 0);
  backface-visibility: hidden;
}
.b1 {
  width: 460px; height: 460px; background: #a5b4fc; top: -140px; left: -110px;
  animation: drift1 18s ease-in-out infinite;
}
.b2 {
  width: 380px; height: 380px; background: #7dd3fc; bottom: -130px; right: 8%;
  animation: drift2 23s ease-in-out infinite;
}
.b3 {
  width: 320px; height: 320px; background: #f9a8d4; top: 42%; left: 34%; opacity: .3;
  animation: drift3 27s ease-in-out infinite;
}

/* 三个球各走一条不规则的闭环，避免看起来像在机械平移 */
@keyframes drift1 {
  0%, 100% { transform: translate3d(0, 0, 0) scale(1); }
  28%      { transform: translate3d(64px, 46px, 0) scale(1.10); }
  55%      { transform: translate3d(24px, 92px, 0) scale(0.96); }
  78%      { transform: translate3d(-38px, 40px, 0) scale(1.05); }
}
@keyframes drift2 {
  0%, 100% { transform: translate3d(0, 0, 0) scale(1); }
  30%      { transform: translate3d(-72px, -38px, 0) scale(1.08); }
  62%      { transform: translate3d(-30px, -86px, 0) scale(0.94); }
  84%      { transform: translate3d(44px, -30px, 0) scale(1.03); }
}
@keyframes drift3 {
  0%, 100% { transform: translate3d(0, 0, 0) scale(1); }
  35%      { transform: translate3d(56px, -44px, 0) scale(1.14); }
  68%      { transform: translate3d(-46px, -70px, 0) scale(0.92); }
}

/* 缓慢上浮的小光点：让画面"活"，但不会抢注意力 */
.spark {
  position: absolute; width: 5px; height: 5px; border-radius: 50%;
  background: rgba(255, 255, 255, .95);
  box-shadow: 0 0 12px 3px rgba(255, 255, 255, .55);
  opacity: 0;
  will-change: transform, opacity;
  animation: sparkle 11s ease-in-out infinite;
}
.s1 { left: 18%; bottom: 26%; animation-delay: 0s; }
.s2 { left: 34%; bottom: 14%; animation-delay: 2.4s; animation-duration: 13s; }
.s3 { left: 62%; top: 22%; animation-delay: 4.8s; animation-duration: 15s; }
.s4 { left: 78%; bottom: 30%; animation-delay: 1.2s; animation-duration: 12s; }
.s5 { left: 48%; top: 58%; animation-delay: 6.5s; animation-duration: 16s; }
@keyframes sparkle {
  0%   { opacity: 0; transform: translate3d(0, 0, 0) scale(.5); }
  25%  { opacity: .85; transform: translate3d(6px, -26px, 0) scale(1); }
  55%  { opacity: .5; transform: translate3d(-8px, -62px, 0) scale(.85); }
  80%  { opacity: .15; transform: translate3d(4px, -92px, 0) scale(.6); }
  100% { opacity: 0; transform: translate3d(0, -110px, 0) scale(.4); }
}

/* 细网格点，给玻璃卡片一点"底" */
.dots {
  position: absolute; inset: 0;
  background-image: radial-gradient(currentColor 1px, transparent 1px);
  background-size: 26px 26px;
  color: rgba(120, 140, 180, .22);
  mask-image: radial-gradient(ellipse 70% 60% at 30% 40%, #000 30%, transparent 75%);
  -webkit-mask-image: radial-gradient(ellipse 70% 60% at 30% 40%, #000 30%, transparent 75%);
  animation: dotsBreath 14s ease-in-out infinite;
}
@keyframes dotsBreath {
  0%, 100% { opacity: .85; }
  50%      { opacity: .45; }
}

.stage {
  position: relative; z-index: 1; flex: 1;
  width: 100%; max-width: 1120px; margin: 0 auto;
  padding: 48px 26px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 424px);
  gap: 64px;
  align-items: center;
}

/* ============ 左：品牌 ============ */
.pitch { max-width: 440px; }
.plogo {
  width: 76px; height: 76px; border-radius: 22px;
  display: grid; place-items: center;
  background: rgba(255, 255, 255, .72);
  box-shadow: 0 10px 30px rgba(15, 23, 42, .10), inset 0 0 0 1px rgba(255, 255, 255, .9);
  backdrop-filter: blur(10px);
}
.plogo img { width: 60px; height: 60px; object-fit: contain; }
.pitch h1 {
  font-size: 42px; font-weight: 800; letter-spacing: -.5px;
  margin: 22px 0 10px; line-height: 1.15;
  background: linear-gradient(120deg, #1e293b 20%, #4f6df5 120%);
  -webkit-background-clip: text; background-clip: text; color: transparent;
}
.ptag { font-size: 17px; font-weight: 600; color: #334155; margin-bottom: 8px; }
.psub { font-size: 13.5px; color: #64748b; line-height: 1.75; margin-bottom: 28px; }

.plist { list-style: none; display: grid; gap: 14px; }
.plist li { display: flex; gap: 12px; align-items: flex-start; }
.plist i {
  flex: none; width: 22px; height: 22px; margin-top: 2px; border-radius: 7px;
  display: grid; place-items: center;
  font-size: 11px; font-weight: 700; font-style: normal;
  color: #4f6df5; background: rgba(79, 109, 245, .10);
  box-shadow: inset 0 0 0 1px rgba(79, 109, 245, .18);
}
.plist span { font-size: 13px; color: #64748b; line-height: 1.65; }
.plist b { display: block; font-size: 13.5px; color: #1e293b; margin-bottom: 1px; }

.pawards { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 30px; }
.aw {
  display: inline-flex; align-items: center; gap: 6px;
  padding: 6px 12px 6px 10px; border-radius: 999px;
  font-size: 12px; color: #64748b;
  background: rgba(255, 255, 255, .78);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .95),
              inset 0 0 0 1px rgba(201, 210, 226, .6),
              0 2px 6px rgba(15, 23, 42, .04);
}
.aw em { font-style: normal; color: #b9954e; font-size: 12.5px; }

/* ============ 右：卡片 ============ */
.card {
  width: 100%;
  padding: 30px 30px 24px;
  border-radius: 26px;
  background: rgba(255, 255, 255, .82);
  backdrop-filter: blur(22px) saturate(150%);
  -webkit-backdrop-filter: blur(22px) saturate(150%);
  box-shadow:
    0 26px 64px rgba(15, 23, 42, .13),
    inset 0 1px 0 rgba(255, 255, 255, .9),
    inset 0 0 0 1px rgba(255, 255, 255, .7);
}

.brand { text-align: center; margin-bottom: 18px; }
.logo { width: 60px; height: 60px; object-fit: contain; }
.brand h2 { font-size: 21px; font-weight: 800; letter-spacing: 2px; margin: 10px 0 4px; color: #1e293b; }
.sub { margin: 0; font-size: 12px; color: #94a3b8; letter-spacing: .3px; }

/* tabs */
.tabs {
  display: grid; grid-template-columns: 1fr 1fr; gap: 4px;
  padding: 4px; margin-bottom: 18px;
  background: rgba(241, 245, 249, .9);
  border-radius: 12px;
}
.tabs button {
  padding: 9px 0; border: 0; border-radius: 9px; cursor: pointer;
  font-size: 13.5px; font-weight: 600; color: #64748b;
  background: transparent; transition: all .16s ease;
}
.tabs button.on {
  color: #1e293b; background: #fff;
  box-shadow: 0 2px 8px rgba(15, 23, 42, .08);
}
.tabs.solo { grid-template-columns: 1fr; }

/* 表单 */
.field { margin-bottom: 14px; }
.field label {
  display: block; font-size: 12.5px; font-weight: 600;
  color: #475569; margin-bottom: 6px;
}
.opt { font-weight: 400; color: #94a3b8; font-size: 11.5px; }
.inp {
  width: 100%; height: 44px; padding: 0 14px;
  border-radius: 11px; font-size: 14px; color: #1e293b;
  background: rgba(255, 255, 255, .9);
  border: 1px solid rgba(203, 213, 225, .9);
  outline: none; transition: border-color .15s ease, box-shadow .15s ease;
}
.inp::placeholder { color: #b6c0cd; }
.inp:focus {
  border-color: #4f6df5;
  box-shadow: 0 0 0 3px rgba(79, 109, 245, .13);
}
.inp.bad { border-color: #ef4444; }
.inp.bad:focus { box-shadow: 0 0 0 3px rgba(239, 68, 68, .12); }
.inp.good { border-color: #22c55e; }

.pwd { position: relative; }
.pwd .inp { padding-right: 44px; }
.eye {
  position: absolute; right: 6px; top: 50%; transform: translateY(-50%);
  width: 34px; height: 34px; border: 0; border-radius: 9px;
  display: grid; place-items: center; cursor: pointer;
  color: #94a3b8; background: transparent;
}
.eye:hover { color: #475569; background: rgba(148, 163, 184, .12); }

/* 密码强度 */
.strength { display: flex; align-items: center; gap: 8px; margin-top: 7px; }
.bars { display: flex; gap: 4px; flex: 1; }
.bars i {
  flex: 1; height: 3px; border-radius: 2px;
  background: rgba(203, 213, 225, .8); transition: background .2s ease;
}
.bars i.on.lv1 { background: #ef4444; }
.bars i.on.lv2 { background: #f59e0b; }
.bars i.on.lv3 { background: #22c55e; }
.s-txt { font-size: 11px; color: #94a3b8; min-width: 42px; text-align: right; }
.s-txt.lv3 { color: #16a34a; }

.row { display: flex; align-items: center; justify-content: space-between; margin: 4px 0 16px; }
.chk { display: inline-flex; align-items: center; gap: 6px; cursor: pointer; }
.chk input { width: 14px; height: 14px; accent-color: #4f6df5; cursor: pointer; }
.chk span { font-size: 12.5px; color: #64748b; }

.link {
  border: 0; background: none; padding: 0; cursor: pointer;
  font-size: 12.5px; color: #4f6df5; font-weight: 500;
}
.link:hover { text-decoration: underline; }

.tip { font-size: 12px; margin-top: 6px; }
.tip.err { color: #dc2626; }
.tip.ok { color: #16a34a; }
.tip.big { margin: 4px 0 12px; font-size: 12.5px; }

.btn.primary {
  width: 100%; height: 46px; border: 0; border-radius: 12px;
  font-size: 14.5px; font-weight: 600; color: #fff; cursor: pointer;
  background: linear-gradient(135deg, #4f6df5, #6d5ef0);
  box-shadow: 0 8px 22px rgba(79, 109, 245, .28);
  transition: transform .14s ease, box-shadow .14s ease, opacity .14s ease;
}
.btn.primary:hover:not(:disabled) { transform: translateY(-1px); box-shadow: 0 12px 28px rgba(79, 109, 245, .34); }
.btn.primary:active:not(:disabled) { transform: translateY(0); }
.btn.primary:disabled { opacity: .55; cursor: not-allowed; box-shadow: none; }

.foot { display: flex; align-items: center; justify-content: center; gap: 6px; margin-top: 18px; }
.muted { color: #94a3b8; }
.tiny { font-size: 12px; }

/* ============ 页脚 ============ */
.lfoot {
  position: relative; z-index: 1;
  padding: 18px 20px 26px;
  display: flex; flex-wrap: wrap; align-items: center; justify-content: center; gap: 9px;
}
/* 页脚链接套用和上方同样的勋章外观，只是可点 */
a.aw {
  text-decoration: none; cursor: pointer;
  transition: transform .14s ease, box-shadow .14s ease, color .14s ease;
}
a.aw:hover {
  transform: translateY(-1px);
  color: #4f6df5;
  box-shadow: inset 0 1px 0 rgba(255,255,255,.95),
              inset 0 0 0 1px rgba(79,109,245,.4),
              0 4px 12px rgba(15,23,42,.08);
}
html[data-cb-theme="dark"] a.aw:hover {
  color: #7d94ff;
  box-shadow: inset 0 1px 0 rgba(255,255,255,.07),
              inset 0 0 0 1px rgba(125,148,255,.45),
              0 4px 14px rgba(0,0,0,.4);
}

/* ============ 响应式 ============ */
@media (max-width: 960px) {
  .stage {
    grid-template-columns: 1fr;
    gap: 0; padding: 28px 20px 20px;
    max-width: 460px;
  }
  .pitch { display: none; }
  .card { padding: 26px 22px 20px; border-radius: 22px; }
}

/* ============ 深色 ============ */
html[data-cb-theme="dark"] .wrap { background: #0f1218; }

/* 深色下的主按钮：用更亮的蓝紫，避免看着像禁用 */
html[data-cb-theme="dark"] .btn.primary {
  background: linear-gradient(135deg, #5b7cff, #8b7bff);
  box-shadow: 0 8px 26px rgba(91, 124, 255, .38);
}
html[data-cb-theme="dark"] .btn.primary:hover:not(:disabled) {
  box-shadow: 0 12px 32px rgba(91, 124, 255, .48);
}
html[data-cb-theme="dark"] .b1 { background: #4a5bb0; opacity: .55; }
html[data-cb-theme="dark"] .b2 { background: #1f5b78; opacity: .5; }
html[data-cb-theme="dark"] .b3 { background: #6d3a5c; opacity: .38; }
html[data-cb-theme="dark"] .dots { color: rgba(130, 150, 200, .16); }

html[data-cb-theme="dark"] .plogo { background: rgba(30, 36, 46, .8); box-shadow: 0 10px 30px rgba(0, 0, 0, .4), inset 0 0 0 1px rgba(255, 255, 255, .07); }
html[data-cb-theme="dark"] .pitch h1 { background: linear-gradient(120deg, #e8ecf3 20%, #7d94ff 120%); -webkit-background-clip: text; background-clip: text; }
html[data-cb-theme="dark"] .ptag { color: #cbd5e1; }
html[data-cb-theme="dark"] .psub,
html[data-cb-theme="dark"] .plist span { color: #8b93a3; }
html[data-cb-theme="dark"] .plist b { color: #e8ecf3; }
html[data-cb-theme="dark"] .plist i { color: #7d94ff; background: rgba(125, 148, 255, .12); box-shadow: inset 0 0 0 1px rgba(125, 148, 255, .2); }

html[data-cb-theme="dark"] .aw {
  color: #8b93a3; background: rgba(30, 36, 46, .8);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .06), inset 0 0 0 1px rgba(96, 108, 130, .35);
}
html[data-cb-theme="dark"] .aw em { color: #d4b877; }

html[data-cb-theme="dark"] .card {
  background: rgba(22, 27, 35, .82);
  box-shadow: 0 26px 64px rgba(0, 0, 0, .5), inset 0 1px 0 rgba(255, 255, 255, .06), inset 0 0 0 1px rgba(255, 255, 255, .07);
}
html[data-cb-theme="dark"] .brand h2 { color: #e8ecf3; }
html[data-cb-theme="dark"] .sub { color: #6b7383; }
html[data-cb-theme="dark"] .tabs { background: rgba(31, 38, 48, .9); }
html[data-cb-theme="dark"] .tabs button { color: #8b93a3; }
html[data-cb-theme="dark"] .tabs button.on { color: #e8ecf3; background: #232a35; box-shadow: 0 2px 8px rgba(0, 0, 0, .3); }
html[data-cb-theme="dark"] .field label { color: #a8b1c1; }
html[data-cb-theme="dark"] .inp {
  color: #e8ecf3; background: rgba(31, 38, 48, .8);
  border-color: rgba(70, 82, 100, .8);
}
html[data-cb-theme="dark"] .inp::placeholder { color: #5d6675; }
html[data-cb-theme="dark"] .chk span { color: #8b93a3; }
html[data-cb-theme="dark"] .memory,
html[data-cb-theme="dark"] .muted { color: #6b7383; }
html[data-cb-theme="dark"] .eye { color: #6b7383; }
html[data-cb-theme="dark"] .eye:hover { color: #cbd5e1; background: rgba(148, 163, 184, .1); }
html[data-cb-theme="dark"] .bars i { background: rgba(70, 82, 100, .8); }
html[data-cb-theme="dark"] .lfoot { color: #6b7383; }
html[data-cb-theme="dark"] .lfoot a { color: #8b93a3; }

.vbadge {
  display: inline-block; vertical-align: super;
  margin-left: 10px; padding: 3px 9px;
  border-radius: 999px; font-size: 12px; font-weight: 700;
  letter-spacing: .5px; color: #4f6df5;
  background: rgba(79, 109, 245, .1);
  box-shadow: inset 0 0 0 1px rgba(79, 109, 245, .2);
}
html[data-cb-theme="dark"] .vbadge {
  color: #7d94ff; background: rgba(125, 148, 255, .14);
  box-shadow: inset 0 0 0 1px rgba(125, 148, 255, .25);
}

/* 系统开了「减少动态效果」就全部停掉 */
@media (prefers-reduced-motion: reduce) {
  .blob, .spark, .dots { animation: none !important; }
  .spark { opacity: 0; }
}

.coderow { display: flex; gap: 8px; }
.coderow .inp { flex: 1; min-width: 0; letter-spacing: 2px; }
.codebtn {
  flex: none; padding: 0 14px; height: 44px;
  border: 0; border-radius: 11px; cursor: pointer;
  font-size: 12.5px; font-weight: 600; white-space: nowrap;
  color: #4f6df5; background: rgba(79, 109, 245, .1);
  box-shadow: inset 0 0 0 1px rgba(79, 109, 245, .2);
  transition: background .14s ease, color .14s ease;
}
.codebtn:hover:not(:disabled) { background: rgba(79, 109, 245, .16); }
.codebtn:disabled { color: #94a3b8; background: #f1f5f9; box-shadow: none; cursor: not-allowed; }
html[data-cb-theme="dark"] .codebtn {
  color: #7d94ff; background: rgba(125, 148, 255, .14);
  box-shadow: inset 0 0 0 1px rgba(125, 148, 255, .22);
}
html[data-cb-theme="dark"] .codebtn:disabled { color: #6b7383; background: #232a35; box-shadow: none; }
</style>
