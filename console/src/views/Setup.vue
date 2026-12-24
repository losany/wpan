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
    <div class="blob b1"></div>
    <div class="blob b2"></div>
    <div class="blob b3"></div>

    <div class="card box">
      <div class="brand">
        <img class="logo" src="/logo-mark.png" alt="WPan" />
        <h1>初始化 WPan</h1>
        <p class="sub">第一次启动，先设置管理员和云盘凭据</p>
      </div>

      <div v-if="loading" class="cb-faint" style="padding:18px 0;text-align:center">检查环境…</div>

      <template v-else-if="!needed">
        <p class="cb-note">系统已经初始化过了，直接登录即可。</p>
        <button class="cb-btn cb-btn-ink wide" type="button" @click="router.replace('/login')">去登录</button>
      </template>

      <template v-else>
        <!-- 一、环境 -->
        <section class="blk">
          <h2><span class="num">1</span>运行环境</h2>
          <ul class="checks">
            <li :class="status.dbOk ? 'ok' : 'bad'">
              数据库 <b>{{ status.dbOk ? '已连接' : '连接失败' }}</b>
              <span v-if="!status.dbOk" class="cb-faint">{{ status.dbError }}</span>
            </li>
            <li :class="status.wpsReady ? 'ok' : 'warn'">
              云盘凭据 <b>{{ status.wpsReady ? '已就绪' : '未配置' }}</b>
              <span v-if="status.wpsReady" class="cb-faint">空间 {{ status.groupId }}</span>
            </li>
          </ul>
          <p class="cb-faint tip">
            数据库和 Redis 地址由 <code>application-local.yml</code> 或环境变量决定，能打开这个页面说明库已连通。
            需要改地址请改配置后重启。
          </p>
        </section>

        <!-- 二、云盘凭据 -->
        <section class="blk">
          <h2><span class="num">2</span>WPS 云盘凭据</h2>
          <p class="cb-note">跳过也可以，之后在后台「设置 → 云端凭据」里补。</p>

          <label class="cb-field">
            <span>Cookie</span>
            <textarea class="cb-input ta" v-model="form.wpsCookie" rows="3"
                      placeholder="浏览器 F12 → Network → 任意请求的 Cookie 整行粘贴"></textarea>
          </label>
          <div class="row2">
            <label class="cb-field">
              <span>CSRF Token</span>
              <input class="cb-input" v-model="form.wpsCsrf" placeholder="32 位字符串" />
            </label>
            <label class="cb-field">
              <span>空间 ID（可留空）</span>
              <input class="cb-input" v-model="form.groupId" placeholder="例如 3218302228" />
            </label>
          </div>
        </section>

        <!-- 三、管理员 -->
        <section class="blk">
          <h2><span class="num">3</span>超级管理员</h2>
          <label class="cb-field">
            <span>用户名</span>
            <input class="cb-input" v-model="form.adminUsername" placeholder="3~32 位，字母数字和 _ . -" autocomplete="username" />
          </label>
          <div class="row2">
            <label class="cb-field">
              <span>密码</span>
              <input class="cb-input" type="password" v-model="form.adminPassword" placeholder="至少 6 位" autocomplete="new-password" />
            </label>
            <label class="cb-field">
              <span>确认密码</span>
              <input class="cb-input" type="password" v-model="form.adminPassword2" placeholder="再输一次" autocomplete="new-password" />
            </label>
          </div>
        </section>

        <p v-if="err" class="errline">{{ err }}</p>

        <button class="cb-btn cb-btn-ink wide" type="button" :disabled="busy || !canSubmit" @click="submit">
          {{ busy ? '正在初始化…' : '完成初始化' }}
        </button>
        <p class="cb-faint foot">初始化只能执行一次，完成后会跳转到登录页。</p>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'

const router = useRouter()
const loading = ref(true)
const busy = ref(false)
const err = ref('')
const needed = ref(false)
const status = reactive({ dbOk: false, dbError: '', users: 0, wpsReady: false, groupId: '' })

const form = reactive({
  wpsCookie: '',
  wpsCsrf: '',
  groupId: '',
  adminUsername: '',
  adminPassword: '',
  adminPassword2: ''
})

const canSubmit = computed(() =>
  form.adminUsername.length >= 3 &&
  form.adminPassword.length >= 6 &&
  form.adminPassword === form.adminPassword2 &&
  (form.wpsCookie === '' || (form.wpsCookie !== '' && form.wpsCsrf !== ''))
)

async function load() {
  loading.value = true
  try {
    const s = await api.setupStatus()
    Object.assign(status, s)
    needed.value = !!s.needed
    if (s.groupId) form.groupId = s.groupId
  } catch (e) {
    err.value = e.message || '无法连接服务'
  } finally {
    loading.value = false
  }
}

async function submit() {
  err.value = ''
  if (form.adminPassword !== form.adminPassword2) {
    err.value = '两次输入的密码不一致'
    return
  }
  busy.value = true
  try {
    const r = await api.setupInit({
      adminUsername: form.adminUsername,
      adminPassword: form.adminPassword,
      wpsCookie: form.wpsCookie,
      wpsCsrf: form.wpsCsrf,
      groupId: form.groupId
    })
    if (r.token) {
      localStorage.setItem('wpan_token', r.token)
      localStorage.setItem('wpan_user', JSON.stringify(r.user))
      router.replace('/dashboard')
    } else {
      router.replace('/login')
    }
  } catch (e) {
    err.value = e.message || '初始化失败'
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.wrap { min-height: 100vh; display: grid; place-items: center; padding: 32px 18px; position: relative; overflow: hidden; background: var(--cb-page, #f6f7f9); }
.blob { position: absolute; border-radius: 50%; filter: blur(70px); opacity: .5; }
.b1 { width: 420px; height: 420px; background: #a5b4fc; top: -120px; left: -80px; }
.b2 { width: 360px; height: 360px; background: #7dd3fc; bottom: -100px; right: -60px; }
.b3 { width: 300px; height: 300px; background: #f9a8d4; top: 40%; right: 18%; opacity: .35; }
.card { position: relative; width: 100%; max-width: 620px; padding: 34px 34px 28px; border-radius: 26px;
  background: var(--cb-surface, #fff); box-shadow: 0 24px 60px rgba(15, 23, 42, .12), inset 0 0 0 1px var(--cb-rim, #eef1f5); }
.brand { text-align: center; margin-bottom: 18px; }
.logo { width: 64px; height: 64px; object-fit: contain; }
h1 { margin: 8px 0 4px; font-size: 22px; }
.sub { margin: 0; font-size: 12.5px; color: var(--cb-faint, #8a93a6); }
.blk { margin: 20px 0 4px; }
h2 { display: flex; align-items: center; gap: 8px; margin: 0 0 10px; font-size: 14px; font-weight: 700; }
.num { display: grid; place-items: center; width: 20px; height: 20px; border-radius: 7px;
  background: var(--cb-pill, #1f2937); color: var(--cb-on-pill, #fff); font-size: 11.5px; }
.checks { list-style: none; margin: 0; padding: 0; display: grid; gap: 6px; }
.checks li { display: flex; align-items: center; gap: 8px; font-size: 12.5px; padding: 7px 10px;
  border-radius: 10px; background: var(--cb-well, #f4f6f9); }
.checks li::before { content: '·'; font-weight: 900; }
.checks li.ok::before { content: '✓'; color: #16a34a; }
.checks li.bad::before { content: '×'; color: #dc2626; }
.checks li.warn::before { content: '!'; color: #d97706; }
.tip { margin: 8px 0 0; font-size: 11.5px; line-height: 1.6; }
.tip code { font-family: ui-monospace, Consolas, monospace; }
.row2 { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.ta { min-height: 62px; resize: vertical; font-family: ui-monospace, Consolas, monospace; font-size: 11.5px; }
.wide { width: 100%; margin-top: 18px; }
.foot { text-align: center; margin: 10px 0 0; font-size: 11px; }
@media (max-width: 560px) { .row2 { grid-template-columns: 1fr; } .card { padding: 24px 20px; } }
</style>
