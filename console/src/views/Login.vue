<template>
  <div class="wrap">
    <div class="blob b1"></div>
    <div class="blob b2"></div>
    <div class="blob b3"></div>

    <div class="card box">
      <div class="brand">
        <div class="logo">星</div>
        <h1>PanBed</h1>
        <p class="sub">PanBed · 对象存储</p>
      </div>

      <div class="tabs">
        <button :class="{ on: mode === 'login' }" @click="switchMode('login')">登录</button>
        <button :class="{ on: mode === 'register' }" @click="switchMode('register')">注册</button>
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
                 v-model="form.password2" autocomplete="new-password"
                 placeholder="再输入一次" @blur="touched.password2 = true" />
          <p v-if="touched.password2 && pwd2Err" class="tip err">{{ pwd2Err }}</p>
        </div>

        <!-- 记住我 -->
        <div class="row" v-if="mode === 'login'">
          <label class="check">
            <input type="checkbox" v-model="form.remember" />
            <span>记住用户名</span>
          </label>
          <button type="button" class="link" @click="tipForgot">忘记密码？</button>
        </div>

        <p v-if="error" class="tip err big">{{ error }}</p>
        <p v-if="okMsg" class="tip ok big">{{ okMsg }}</p>

        <button class="btn primary sub" type="submit" :disabled="busy || !canSubmit">
          {{ busy ? '请稍候…' : (mode === 'login' ? '进入PanBed' : '创建账号') }}
        </button>
      </form>

      <div class="foot">
        <span class="muted tiny">
          {{ mode === 'login' ? '还没有账号？' : '已有账号？' }}
        </span>
        <button class="link" @click="switchMode(mode === 'login' ? 'register' : 'login')">
          {{ mode === 'login' ? '立即注册' : '去登录' }}
        </button>
      </div>

      <p class="hint muted">默认管理员 admin / admin123</p>
    </div>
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

const form = reactive({ username: '', password: '', password2: '', displayName: '', remember: true })
const touched = reactive({ username: false, password: false, password2: false })

const REMEMBER_KEY = 'panbed_last_user'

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
  if (mode.value === 'login') return form.username && form.password
  return form.username && form.password && form.password2 && !userErr.value && !pwdErr.value && !pwd2Err.value
})

/* ---------- 行为 ---------- */
function switchMode(m) {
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
      : await api.register(form.username, form.password, form.displayName)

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

onMounted(() => {
  const last = localStorage.getItem(REMEMBER_KEY)
  if (last) { form.username = last; form.remember = true }
})
</script>

<style scoped>
.wrap {
  min-height: 100vh;
  display: flex; align-items: center; justify-content: center;
  padding: 24px; position: relative; overflow: hidden;
  background: transparent;
}

/* 背景光斑 */
.blob { position: absolute; border-radius: 50%; filter: blur(70px); opacity: .5; pointer-events: none; }
.b1 { width: 380px; height: 380px; background: #cfc4ff; top: -120px; left: -100px; }
.b2 { width: 300px; height: 300px; background: #ffd3e2; bottom: -90px; right: -70px; }
.b3 { width: 220px; height: 220px; background: #c6e4ff; top: 55%; left: 8%; }

.box {
  position: relative; z-index: 1;
  width: 100%; max-width: 400px;
  padding: 34px 30px 26px;
  border-radius: 26px;
  box-shadow: 0 22px 60px rgba(37, 99, 235, .16);
}

.brand { text-align: center; margin-bottom: 22px; }
.logo {
  width: 62px; height: 62px; margin: 0 auto 12px;
  border-radius: 20px;
  background: linear-gradient(140deg, var(--cb-pill), color-mix(in srgb, var(--cb-pill) 72%, var(--cb-primary-2)));
  display: flex; align-items: center; justify-content: center;
  font-size: 30px; font-weight: 800; color: #fff;
  box-shadow: 0 10px 24px rgba(154, 140, 248, .38);
  transform: rotate(-4deg);
}
.brand h1 { font-size: 25px; font-weight: 800; letter-spacing: 3px; color: #1e293b; }
.brand .sub { font-size: 12.5px; color: var(--dim); margin-top: 3px; letter-spacing: .8px; }

.tabs {
  display: flex; gap: 6px; margin-bottom: 22px;
  background: #f3f5fb; padding: 5px; border-radius: 15px;
}
.tabs button {
  flex: 1; padding: 9px; border-radius: 11px;
  color: var(--dim); font-size: 14px; font-weight: 700; transition: .2s;
}
.tabs button.on {
  background: #fff; color: var(--accent);
  box-shadow: 0 3px 10px rgba(37,99,235,.16);
}

.field { margin-bottom: 14px; }
.field label {
  display: block; font-size: 12.5px; font-weight: 700;
  color: var(--fg2); margin-bottom: 6px; padding-left: 3px;
}
.opt { color: var(--dim); font-weight: 500; font-size: 11px; }

.pwd { position: relative; }
.pwd .inp { padding-right: 46px; }
.eye {
  position: absolute; right: 6px; top: 50%; transform: translateY(-50%);
  width: 34px; height: 34px; border-radius: 10px; color: var(--dim);
  display: flex; align-items: center; justify-content: center;
}
.eye:hover { color: var(--accent); }
.eye:hover { background: #f3f5fb; }

/* 密码强度 */
.strength { display: flex; align-items: center; gap: 9px; margin-top: 8px; padding-left: 3px; }
.bars { display: flex; gap: 4px; }
.bars i { width: 34px; height: 5px; border-radius: 3px; background: #e9ecf4; transition: .25s; }
.bars i.on.lv1 { background: #0ea5e9; }
.bars i.on.lv2 { background: #ffb648; }
.bars i.on.lv3 { background: #34c98a; }
.s-txt { font-size: 11.5px; font-weight: 700; }
.s-txt.lv1 { color: #0ea5e9; } .s-txt.lv2 { color: #ffb648; } .s-txt.lv3 { color: #34c98a; }

.row { display: flex; align-items: center; justify-content: space-between; margin: 4px 0 16px; }
.check { display: flex; align-items: center; gap: 7px; font-size: 13px; color: var(--fg2); cursor: pointer; }
.check input { width: 16px; height: 16px; accent-color: var(--accent); cursor: pointer; }

.link { color: var(--accent); font-size: 13px; font-weight: 700; }
.link:hover { text-decoration: underline; }

.tip { font-size: 12px; font-weight: 600; margin-top: 6px; padding-left: 3px; }
.tip.err { color: var(--err); }
.tip.ok { color: var(--ok); }
.tip.big { font-size: 13px; margin: 10px 0 0; padding: 9px 12px; border-radius: 11px; }
.tip.err.big { background: var(--err-soft); }
.tip.ok.big { background: var(--ok-soft); }

.sub { width: 100%; margin-top: 18px; padding: 13px; border-radius: 14px; font-size: 15.5px; letter-spacing: 1px; }

.foot { display: flex; align-items: center; justify-content: center; gap: 6px; margin-top: 18px; }
.hint { font-size: 11.5px; text-align: center; margin-top: 14px; color: #b3bacd; }
</style>