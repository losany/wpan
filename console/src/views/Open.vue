<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <div class="layout">
    <Dock active="open" />
    <div class="page">
      <div class="topbar">
        <span class="ttl">开放平台</span>
        <span class="ver">v1</span>
        <div class="tabs">
          <button :class="{ on: view === 'doc' }" @click="view = 'doc'"><BookOpen :size="14" /><span>接口文档</span></button>
          <button :class="{ on: view === 'keys' }" @click="view = 'keys'"><KeyRound :size="14" /><span>我的密钥</span></button>
        </div>
        <div class="spacer"></div>
        <span class="base mono">{{ base }}</span>
      </div>

      <!-- ============ 文档 ============ -->
      <div v-if="view === 'doc'" class="docwrap">
        <aside class="docnav">
          <div v-for="g in nav" :key="g.group" class="nvg">
            <div class="nvg-t">{{ g.group }}</div>
            <a v-for="it in g.items" :key="it.id" class="nvi" :class="{ on: activeSec === it.id }"
               @click.prevent="jump(it.id)">{{ it.name }}</a>
          </div>
        </aside>

        <main class="docmain">
          <!-- 简介 -->
          <section id="intro" class="sec">
            <h1>WPan开放平台 <span class="tagline">API v1</span></h1>
            <p class="lead">把WPan当成一个对象存储来用。上传、列举、删除、取直链，全部通过 HTTP 完成。</p>
            <div class="note">
              <span class="ni">💡</span>
              <div>底层是云端文档服务，单文件上限 20 MB（可调）。直链永久有效，可嵌入网页或 Markdown。</div>
            </div>
            <h2>它能做什么</h2>
            <ul class="feat">
              <li><b>任意文件</b> — 图片、文档、压缩包，不限类型</li>
              <li><b>永久直链</b> — 拿到的 URL 不过期，可直接嵌 <code>&lt;img&gt;</code></li>
              <li><b>多租户隔离</b> — 每个 Key 绑定一个账号，只能操作自己的空间</li>
              <li><b>配额控制</b> — 上传前可查剩余空间，超出会被拒绝</li>
            </ul>
          </section>

          <!-- 获取 Key -->
          <section id="getkey" class="sec">
            <h2>获取 API Key</h2>
            <p>切到 <a class="lnk" @click.prevent="view = 'keys'">我的密钥</a> 标签，点右上角「生成 API Key」。</p>
            <div v-if="!allowUserKey" class="warn"><span class="wi">🔒</span><div>
              管理员已收回普通用户的 API Key 权限。文档和接口说明仍然可以查看，
              但创建新 Key 会被拒绝；需要的话请联系管理员在「设置」里重新放开。
            </div></div>
            <div v-else class="warn"><span class="wi">⚠️</span><div>Key 只在生成时显示一次。关闭弹窗后无法再次查看，只能重新生成。请立即保存到密码管理器或环境变量。</div></div>
            <p>建议把它放进环境变量，避免硬编码到代码里：</p>
            <pre class="code mono">{{ envTabs }}</pre>
          </section>

          <!-- 鉴权 -->
          <section id="auth" class="sec">
            <h2>鉴权方式</h2>
            <p>所有 <code>/api/open/*</code> 请求都要带 Key，两种方式任选其一：</p>
            <h3>方式一：X-API-Key 头（推荐）</h3>
            <pre class="code mono">{{ authTabs1 }}</pre>
            <h3>方式二：Authorization Bearer</h3>
            <pre class="code mono">{{ authTabs2 }}</pre>
            <div class="note"><span class="ni">💡</span><div>Key 以 <code>sk_</code> 开头，共 43 位。服务端只存哈希，明文不落库。</div></div>
          </section>

          <!-- 账号信息 -->
          <section id="ep-me" class="sec">
            <div class="eph"><span class="mth get">GET</span><code class="path">/api/open/me</code></div>
            <h2>账号信息</h2>
            <p>返回当前 Key 所属账号的基本信息和存储配额。</p>
            <h3>返回字段</h3>
            <table class="ptable">
              <thead><tr><th>字段</th><th>类型</th><th>说明</th></tr></thead>
              <tbody>
                <tr><td><code>id</code></td><td>number</td><td>用户 ID</td></tr>
                <tr><td><code>username</code></td><td>string</td><td>登录名</td></tr>
                <tr><td><code>displayName</code></td><td>string</td><td>显示名</td></tr>
                <tr><td><code>role</code></td><td>string</td><td><code>ADMIN</code> 或 <code>USER</code></td></tr>
                <tr><td><code>quotaBytes</code></td><td>number</td><td>配额字节数，管理员为 -1</td></tr>
                <tr><td><code>usedBytes</code></td><td>number</td><td>已用字节数</td></tr>
                <tr><td><code>unlimited</code></td><td>bool</td><td>是否不限量（管理员恒为 true）</td></tr>
              </tbody>
            </table>
            <h3>响应示例</h3>
            <pre class="code mono">{{ meResp }}</pre>
            <h3>请求示例</h3>
            <pre class="code mono">{{ meReq }}</pre>
          </section>

          <!-- 配额 -->
          <section id="ep-quota" class="sec">
            <div class="eph"><span class="mth get">GET</span><code class="path">/api/open/quota</code></div>
            <h2>配额查询</h2>
            <p>只返回容量相关字段，比 <code>/me</code> 更轻量。上传前可以先查一次。</p>
            <table class="ptable">
              <thead><tr><th>字段</th><th>说明</th></tr></thead>
              <tbody>
                <tr><td><code>unlimited</code></td><td>true 时下面三个字段无意义</td></tr>
                <tr><td><code>quotaBytes</code></td><td>总配额</td></tr>
                <tr><td><code>usedBytes</code></td><td>已用</td></tr>
                <tr><td><code>freeBytes</code></td><td>剩余可用</td></tr>
              </tbody>
            </table>
            <pre class="code mono">{{ quotaReq }}</pre>
          </section>

          <!-- 文件列表 -->
          <section id="ep-files" class="sec">
            <div class="eph"><span class="mth get">GET</span><code class="path">/api/open/files?path=</code></div>
            <h2>文件列表</h2>
            <p>列出指定目录下的文件和子目录。不传 <code>path</code> 则列根目录。</p>
            <table class="ptable">
              <thead><tr><th>参数</th><th>位置</th><th>必填</th><th>说明</th></tr></thead>
              <tbody>
                <tr><td><code>path</code></td><td>query</td><td>否</td><td>相对路径，如 <code>相册/2026</code>，多层用 <code>/</code> 分隔</td></tr>
              </tbody>
            </table>
            <h3>返回的每项</h3>
            <table class="ptable">
              <thead><tr><th>字段</th><th>说明</th></tr></thead>
              <tbody>
                <tr><td><code>id</code></td><td>文件 ID，取直链时用不到，但可用于排查</td></tr>
                <tr><td><code>name</code></td><td>文件名或目录名</td></tr>
                <tr><td><code>size</code></td><td>字节数，目录为 0</td></tr>
                <tr><td><code>dir</code></td><td>是否为目录</td></tr>
                <tr><td><code>mtime</code></td><td>修改时间戳（秒）</td></tr>
              </tbody>
            </table>
            <pre class="code mono">{{ filesReq }}</pre>
          </section>

          <!-- 上传 -->
          <section id="ep-upload" class="sec">
            <div class="eph"><span class="mth post">POST</span><code class="path">/api/open/upload</code></div>
            <h2>上传文件</h2>
            <p><code>multipart/form-data</code> 格式，文件字段名固定为 <code>file</code>。</p>
            <table class="ptable">
              <thead><tr><th>参数</th><th>位置</th><th>必填</th><th>说明</th></tr></thead>
              <tbody>
                <tr><td><code>file</code></td><td>form-data</td><td>是</td><td>文件二进制</td></tr>
                <tr><td><code>path</code></td><td>query</td><td>否</td><td>目标目录，不存在会自动创建</td></tr>
              </tbody>
            </table>
            <div class="warn"><span class="wi">⚠️</span><div>同名文件会覆盖（不是追加）。配额不足时返回 <code>413</code>。单文件上限由管理员在「系统设置」里配置，默认 20 MB。</div></div>
            <pre class="code mono">{{ uploadReq }}</pre>
          </section>

          <!-- 删除 -->
          <section id="ep-delete" class="sec">
            <div class="eph"><span class="mth delete">DELETE</span><code class="path">/api/open/files?path=&amp;name=</code></div>
            <h2>删除文件</h2>
            <p>删除后不可恢复，同时释放对应配额。</p>
            <table class="ptable">
              <thead><tr><th>参数</th><th>位置</th><th>必填</th><th>说明</th></tr></thead>
              <tbody>
                <tr><td><code>path</code></td><td>query</td><td>是</td><td>文件所在目录，根目录传空</td></tr>
                <tr><td><code>name</code></td><td>query</td><td>是</td><td>文件名</td></tr>
              </tbody>
            </table>
            <p>返回 <code>{"ok": true, "freed": 120254}</code>，<code>freed</code> 是释放的字节数。</p>
            <pre class="code mono">{{ deleteReq }}</pre>
          </section>

          <!-- 直链 -->
          <section id="ep-link" class="sec">
            <div class="eph"><span class="mth get">GET</span><code class="path">/api/open/link?dir=&amp;name=</code></div>
            <h2>获取直链</h2>
            <p>返回一个永久有效的 URL，不带任何鉴权参数，可以直接分享或嵌入。</p>
            <table class="ptable">
              <thead><tr><th>参数</th><th>位置</th><th>必填</th><th>说明</th></tr></thead>
              <tbody>
                <tr><td><code>dir</code></td><td>query</td><td>是</td><td>文件所在目录，根目录传空</td></tr>
                <tr><td><code>name</code></td><td>query</td><td>是</td><td>文件名</td></tr>
              </tbody>
            </table>
            <div class="note"><span class="ni">💡</span><div>直链由云端 CDN 直接提供，不经过本服务。图片可以嵌 <code>&lt;img src="..."&gt;</code>；直接浏览器打开会因为 CDN 返回 <code>Content-Disposition: attachment</code> 而触发下载。</div></div>
            <pre class="code mono">{{ linkReq }}</pre>
            <h3>响应</h3>
            <pre class="code mono">{{ linkResp }}</pre>
            <h3>嵌入网页</h3>
            <pre class="code mono">{{ htmlSnippet }}</pre>
            <h3>响应</h3>
            <pre class="code mono">{{ linkResp }}</pre>
            <h3>嵌入网页</h3>
            <pre class="code mono">{{ htmlSnippet }}</pre>
          </section>

          <!-- 错误码 -->
          <section id="errors" class="sec">
            <h2>错误码</h2>
            <p>所有错误都返回 JSON：<code>{"ok": false, "detail": "说明"}</code></p>
            <table class="ptable">
              <thead><tr><th>状态码</th><th>含义</th><th>处理方式</th></tr></thead>
              <tbody>
                <tr><td><span class="sc">200</span></td><td>成功</td><td>—</td></tr>
                <tr><td><span class="sc">400</span></td><td>参数错误</td><td>检查 path、name 是否为空</td></tr>
                <tr><td><span class="sc s4">401</span></td><td>Key 无效或已禁用</td><td>重新生成 Key</td></tr>
                <tr><td><span class="sc s4">403</span></td><td>账号被禁用</td><td>联系管理员</td></tr>
                <tr><td><span class="sc s4">404</span></td><td>文件或目录不存在</td><td>先调列表接口确认</td></tr>
                <tr><td><span class="sc s4">413</span></td><td>超出配额或超出单文件上限</td><td>查 <code>/quota</code> 后清理</td></tr>
                <tr><td><span class="sc s5">500</span></td><td>服务内部错误</td><td>看 <code>detail</code> 字段</td></tr>
              </tbody>
            </table>
          </section>

          <!-- FAQ -->
          <section id="faq" class="sec">
            <h2>常见问题</h2>
            <h3>直链会不会过期？</h3>
            <p>不会。直链的签名有效期被固定到 2100 年，实际上等同于永久。</p>
            <h3>为什么浏览器打开直链是下载而不是预览？</h3>
            <p>CDN 返回 <code>Content-Disposition: attachment</code>，浏览器会触发下载。但如果用 <code>&lt;img src="..."&gt;</code> 嵌入，浏览器会忽略这个头并正常渲染。</p>
            <h3>能不能拿到别人空间的直链？</h3>
            <p>不能。每个 Key 绑定一个账号，所有路径都会加上该账号的前缀，跨用户请求会 404。</p>
            <h3>文件被同名覆盖会怎样？</h3>
            <p>旧文件被替换，配额按差值计算（大小相同则不扣）。</p>
            <h3>会不会限流？</h3>
            <p>当前没有硬性限流。但底层走云端 API，建议控制在 10 QPS 以内，高频场景请加本地缓存。</p>
            <h3>支持删除目录吗？</h3>
            <p>暂不支持递归删除。需要先列目录再逐个删除文件。</p>
          </section>

          <div class="docfoot">
            <span>WPan · Open API v1</span>
            <span class="dot">·</span>
            <a class="lnk" @click.prevent="view = 'keys'">管理我的密钥 →</a>
          </div>
        </main>

        <aside class="doctoc">
          <div class="toc-t">本页内容</div>
          <a v-for="it in flatNav" :key="it.id" class="toc-i" :class="{ on: activeSec === it.id }"
             @click.prevent="jump(it.id)">{{ it.name }}</a>
        </aside>
      </div>

      <!-- ============ 密钥 ============ -->
      <div v-else class="keywrap">
        <div class="stats">
          <div class="stat"><div class="k">总调用</div><div class="v">{{ st.total || 0 }}</div></div>
          <div class="stat"><div class="k">今日</div><div class="v">{{ st.today || 0 }}</div></div>
          <div class="stat"><div class="k">成功</div><div class="v ok">{{ st.success || 0 }}</div></div>
          <div class="stat"><div class="k">失败</div><div class="v err">{{ st.failed || 0 }}</div></div>
        </div>

        <div class="card sect">
          <div class="shead">
            <KeyRound :size="16" /><span>API Keys</span><span class="cnt">{{ ks.length }}</span>
            <div class="spacer"></div>
            <button class="btn primary" @click="openCreate"><Plus :size="14" /><span>生成</span></button>
          </div>
          <div v-if="ks.length === 0" class="empty">还没有 Key，点右上角生成一个</div>
          <div v-for="k in ks" :key="k.id" class="krow" :class="{ off: !k.enabled }">
            <div class="kicon"><Key :size="15" /></div>
            <div class="kbody">
              <div class="kname">{{ k.name }}<span v-if="!k.enabled" class="offb">已禁用</span></div>
              <div class="kpre mono">{{ k.prefix }}••••••••••••••••••••</div>
              <div class="kmeta">
                <span>调用 {{ k.callCount || 0 }} 次</span>
                <span>创建 {{ fmtTime(k.createdAt) }}</span>
                <span v-if="k.lastUsedAt">最后 {{ fmtTime(k.lastUsedAt) }}</span>
              </div>
            </div>
            <div class="kacts">
              <button class="mini" @click="toggleKey(k)">{{ k.enabled ? '禁用' : '启用' }}</button>
              <button class="mini del" @click="delKey(k)">删除</button>
            </div>
          </div>
        </div>

        <div class="card sect">
          <div class="shead"><History :size="16" /><span>最近调用</span>
            <div class="spacer"></div>
            <button class="mini" @click="loadStats"><RefreshCw :size="12" /></button>
          </div>
          <table class="ltable">
            <thead><tr><th class="cw">方法</th><th>路径</th><th class="cw">状态</th><th class="cw">IP</th><th>时间</th></tr></thead>
            <tbody>
              <tr v-for="(r, i) in recent" :key="i">
                <td class="cw"><span class="mth sm" :class="(r.method||'').toLowerCase()">{{ r.method }}</span></td>
                <td class="mono tiny">{{ r.path }}</td>
                <td class="cw"><span :class="r.status < 400 ? 'sok' : 'serr'">{{ r.status }}</span></td>
                <td class="cw mono tiny">{{ r.ip }}</td>
                <td class="tiny muted">{{ fmtTime(r.createdAt) }}</td>
              </tr>
              <tr v-if="recent.length === 0"><td colspan="5" class="empty">暂无记录</td></tr>
            </tbody>
          </table>
        </div>
      </div>

      <div v-if="toast" class="toast">{{ toast }}</div>

      <div v-if="createOpen" class="modal" @click.self="createOpen = false">
        <div class="mbox card">
          <div class="mhead"><Key :size="18" /><span>生成 API Key</span></div>
          <template v-if="!newKey">
            <div class="mbody">
              <label>名称（便于区分用途）</label>
              <input class="inp" v-model.trim="keyName" placeholder="例如：我的博客" />
            </div>
            <div class="mfoot">
              <button class="btn" @click="createOpen = false">取消</button>
              <button class="btn primary" @click="doCreate" :disabled="busy">{{ busy ? '生成中…' : '生成' }}</button>
            </div>
          </template>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { api } from '../api'
import Dock from '../components/Dock.vue'
import { BookOpen, KeyRound, Key, Plus, History, RefreshCw } from 'lucide-vue-next'

const view = ref('doc')
const base = location.origin
const activeSec = ref('intro')

const nav = [
  { group: '快速开始', items: [
    { id: 'intro', name: '简介' },
    { id: 'getkey', name: '获取 API Key' },
    { id: 'auth', name: '鉴权方式' }
  ] },
  { group: '接口', items: [
    { id: 'ep-me', name: '账号信息' },
    { id: 'ep-quota', name: '配额查询' },
    { id: 'ep-files', name: '文件列表' },
    { id: 'ep-upload', name: '上传文件' },
    { id: 'ep-delete', name: '删除文件' },
    { id: 'ep-link', name: '获取直链' }
  ] },
  { group: '参考', items: [
    { id: 'errors', name: '错误码' },
    { id: 'faq', name: '常见问题' }
  ] }
]

const flatNav = computed(() => nav.flatMap(g => g.items))

function jump(id) {
  activeSec.value = id
  const el = document.getElementById(id)
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

const KEY_SAMPLE = 'sk_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx'
const HOST = 'https://your-host'

const envTabs = 'export WPAN_KEY="' + KEY_SAMPLE + '"'

const authTabs1 = 'curl -H "X-API-Key: ' + KEY_SAMPLE + '" ' + HOST + '/api/open/me'

const authTabs2 = 'curl -H "Authorization: Bearer ' + KEY_SAMPLE + '" ' + HOST + '/api/open/me'

const meReq = 'curl -H "X-API-Key: ' + KEY_SAMPLE + '" ' + HOST + '/api/open/me'

const quotaReq = 'curl -H "X-API-Key: ' + KEY_SAMPLE + '" ' + HOST + '/api/open/quota'

const filesReq = 'curl -H "X-API-Key: ' + KEY_SAMPLE + '" "' + HOST + '/api/open/files?path=相册"'

const uploadReq = 'curl -X POST -H "X-API-Key: ' + KEY_SAMPLE + '" -F "file=@./demo.jpg" "' + HOST + '/api/open/upload?path=相册"'

const deleteReq = 'curl -X DELETE -H "X-API-Key: ' + KEY_SAMPLE + '" "' + HOST + '/api/open/files?path=相册&name=demo.jpg"'

const linkReq = 'curl -H "X-API-Key: ' + KEY_SAMPLE + '" "' + HOST + '/api/open/link?dir=相册&name=demo.jpg"'

const meResp = '{\n  "id": 1,\n  "username": "admin",\n  "displayName": "管理员",\n  "role": "ADMIN",\n  "quotaBytes": -1,\n  "usedBytes": 483016,\n  "unlimited": true,\n  "rootDir": "users/admin"\n}'

const quotaResp = '{\n  "unlimited": false,\n  "quotaBytes": 1073741824,\n  "usedBytes": 483016,\n  "freeBytes": 1073258808\n}'

const filesResp = '{\n  "path": "相册",\n  "count": 2,\n  "items": [\n    { "id": "594942916113", "name": "a.jpg", "size": 120254, "dir": false, "mtime": 1796347334 },\n    { "id": "594942916114", "name": "2026", "size": 0, "dir": true, "mtime": 1796347334 }\n  ]\n}'

const uploadResp = '{\n  "ok": true,\n  "name": "demo.jpg",\n  "size": 120254,\n  "fileId": "594942916113"\n}'

const deleteResp = '{\n  "ok": true,\n  "freed": 120254\n}'

const linkResp = '{\n  "name": "demo.jpg",\n  "size": 120254,\n  "objectPath": "users/admin/相册/demo.jpg",\n  "url": "https://ksc-bj.ag.kdocs.cn/api/object/2_xxx/compatible?..."\n}'

const htmlSnippet = '<img src="https://ksc-bj.ag.kdocs.cn/api/object/2_xxx/compatible?" />'

const ks = ref([])
const st = reactive({ total: 0, today: 0, success: 0, failed: 0 })
const recent = ref([])
const toast = ref('')
const allowUserKey = ref(true)
const busy = ref(false)
const createOpen = ref(false)
const keyName = ref('')
const newKey = ref('')

function say(m) { toast.value = m; setTimeout(() => { if (toast.value === m) toast.value = '' }, 2400) }
function fmtTime(t) { return t ? String(t).replace('T', ' ').substring(0, 19) : '-' }

async function loadKeys() {
  try { const r = await api.apiKeys(); ks.value = r.items || [] } catch (e) { say(e.message) }
}

async function loadStats() {
  try {
    const r = await api.apiKeyStats()
    Object.assign(st, r.stats || {})
    recent.value = r.recent || []
  } catch (e) { /* 忽略 */ }
}

function openCreate() { keyName.value = ''; newKey.value = ''; createOpen.value = true }

async function doCreate() {
  busy.value = true
  try {
    const r = await api.apiKeyCreate(keyName.value || '默认')
    newKey.value = r.key
    loadKeys()
  } catch (e) { say(e.message) } finally { busy.value = false }
}

function closeNew() { createOpen.value = false; newKey.value = ''; say('已生成') }

async function copyKey() {
  try { await navigator.clipboard.writeText(newKey.value); say('已复制') }
  catch (e) { say('复制失败，请手动选择') }
}

async function toggleKey(k) {
  try { await api.apiKeyPatch(k.id, { enabled: !k.enabled }); say(k.enabled ? '已禁用' : '已启用'); loadKeys() }
  catch (e) { say(e.message) }
}

async function delKey(k) {
  if (!confirm('删除 Key「' + k.name + '」？使用它的程序将立即失效')) return
  try { await api.apiKeyDelete(k.id); say('已删除'); loadKeys() } catch (e) { say(e.message) }
}

async function loadPublicConfig() {
  try {
    const r = await fetch('/api/public/config')
    if (!r.ok) return
    const d = await r.json()
    if (d && typeof d.allowUserApikey === 'boolean') allowUserKey.value = d.allowUserApikey
  } catch (e) { /* 拿不到就当可用 */ }
}

onMounted(() => { loadKeys(); loadStats(); loadPublicConfig() })
</script>

<style scoped>
.layout{display:flex;min-height:100vh;padding-left:90px}
.page{flex:1;min-height:100vh;display:flex;flex-direction:column;min-width:0}
.topbar{display:flex;align-items:center;gap:12px;padding:20px 26px 14px;border-bottom:0;background:transparent;position:relative;z-index:20;flex-wrap:wrap}
.ttl{font-size:28px;font-weight:600;letter-spacing:-.03em;color:var(--cb-text)}
.ver{font-size:9.5px;font-weight:800;padding:2px 7px;border-radius:5px;background:#eef4ff;color:#3b82f6;letter-spacing:.5px}
.tabs{display:flex;gap:4px;background:#f3f5fb;padding:4px;border-radius:12px}
.tabs button{display:inline-flex;align-items:center;gap:5px;padding:7px 13px;border-radius:9px;color:var(--dim);font-size:13px;font-weight:700;transition:.16s}
.tabs button:hover{color:var(--accent)}
.tabs button.on{background:#fff;color:var(--accent);box-shadow:0 2px 8px rgba(37,99,235,.16)}
.base{font-size:11px;color:var(--dim);background:#f7f8fd;padding:4px 10px;border-radius:8px}

.docwrap{flex:1;display:flex;align-items:flex-start;min-height:0}

.docnav{width:212px;flex-shrink:0;position:sticky;top:57px;align-self:flex-start;max-height:calc(100vh - 57px);overflow-y:auto;padding:22px 12px 40px 22px;border-right:1.5px solid var(--line)}
.nvg{margin-bottom:20px}
.nvg-t{font-size:10.5px;font-weight:800;color:#b3bacd;letter-spacing:1.2px;margin-bottom:7px;text-transform:uppercase}
.nvi{display:block;font-size:13px;color:var(--fg2);padding:5px 10px;border-radius:8px;cursor:pointer;transition:.14s;font-weight:600;text-decoration:none}
.nvi:hover{background:#f5f6fc;color:var(--accent)}
.nvi.on{background:var(--accent-soft);color:var(--accent);font-weight:700}

.doctoc{width:196px;flex-shrink:0;position:sticky;top:57px;align-self:flex-start;max-height:calc(100vh - 57px);overflow-y:auto;padding:22px 20px 40px 8px}
.toc-t{font-size:10.5px;font-weight:800;color:#b3bacd;letter-spacing:1.2px;margin-bottom:9px}
.toc-i{display:block;font-size:12px;color:var(--dim);padding:4px 9px;border-left:2px solid transparent;cursor:pointer;transition:.14s;text-decoration:none}
.toc-i:hover{color:var(--accent)}
.toc-i.on{color:var(--accent);border-left-color:var(--accent);font-weight:700}

.docmain{flex:1;min-width:0;padding:28px 44px 90px;max-width:840px}
.sec{margin-bottom:46px;scroll-margin-top:70px}
h1{font-size:27px;font-weight:800;color:#1e293b;letter-spacing:-.5px;margin-bottom:10px;line-height:1.35}
h1 .tagline{font-size:11px;font-weight:800;color:#2563eb;background:#eff6ff;padding:3px 9px;border-radius:7px;vertical-align:middle;margin-left:9px;letter-spacing:.5px}
.lead{font-size:15px;color:var(--fg2);line-height:1.75;margin-bottom:16px}
h2{font-size:19px;font-weight:800;color:#1e293b;margin:34px 0 12px;padding-bottom:8px;border-bottom:1.5px solid var(--line);letter-spacing:-.2px}
h3{font-size:14px;font-weight:800;color:#334155;margin:22px 0 9px}
.sec p{font-size:13.5px;color:var(--fg2);line-height:1.8;margin-bottom:12px}
.sec ul{margin:0 0 14px;padding-left:0;list-style:none}
.sec li{font-size:13.5px;color:var(--fg2);line-height:1.9;padding-left:18px;position:relative}
.sec li:before{content:"";position:absolute;left:3px;top:10px;width:5px;height:5px;border-radius:50%;background:#93c5fd}
.sec code{font-family:ui-monospace,Consolas,monospace;font-size:12px;background:#f5f4fd;color:#1d4ed8;padding:2px 6px;border-radius:5px;letter-spacing:0}
.code{background:#1e2233;color:#c8d3f5;font-size:12px;padding:15px 18px;border-radius:12px;overflow-x:auto;line-height:1.75;white-space:pre;margin-bottom:14px;font-family:ui-monospace,Consolas,monospace}

.eph{display:flex;align-items:center;gap:10px;padding:9px 13px;background:#f8f9ff;border:1.5px solid #dbeafe;border-radius:11px;margin-bottom:14px}
.mth{font-size:9.5px;font-weight:800;padding:2px 8px;border-radius:5px;letter-spacing:.4px}
.mth.get{background:#e0f2ff;color:#0284c7}
.mth.post{background:#dcfce7;color:#16a34a}
.mth.delete{background:#fee2e2;color:#dc2626}
.mth.sm{font-size:9px;padding:1px 6px}
.eph .path{font-family:ui-monospace,Consolas,monospace;font-size:13px;color:#334155;font-weight:700}

.ptable{width:100%;border-collapse:collapse;font-size:12.5px;margin-bottom:16px;border:1.5px solid var(--line);border-radius:10px;overflow:hidden}
.ptable th{text-align:left;padding:9px 12px;background:#fafbfe;border-bottom:1.5px solid var(--line);font-size:11px;color:var(--dim);font-weight:700}
.ptable td{padding:8px 12px;border-bottom:1px solid #f2f4fa;color:var(--fg2)}
.ptable tr:last-child td{border-bottom:none}
.sc{font-family:ui-monospace,monospace;font-size:11px;font-weight:700;padding:1px 7px;border-radius:5px;background:#e8f8ef;color:#2fbf71}
.sc.s4{background:#eef4ff;color:#3b82f6}
.sc.s5{background:#ffeff2;color:#ff5d73}

.note,.warn{display:flex;gap:10px;padding:12px 15px;border-radius:11px;margin-bottom:14px;font-size:12.5px;line-height:1.7}
.note{background:#f8f9ff;border:1.5px solid #dbeafe;color:#1e293b}
.warn{background:#fffbeb;border:1.5px solid #fde68a;color:#92400e}
.ni,.wi{flex-shrink:0;font-size:14px;line-height:1.5}
.lnk{color:var(--accent);cursor:pointer;font-weight:700;text-decoration:none}
.lnk:hover{text-decoration:underline}
.docfoot{display:flex;align-items:center;gap:8px;font-size:12px;color:var(--dim);padding-top:20px;border-top:1.5px solid var(--line)}
.docfoot .dot{color:#d0d6e6}

.keywrap{flex:1;padding:22px 28px 70px;overflow-y:auto}
.stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(120px,1fr));gap:12px;margin-bottom:18px}
.stat{background:#fff;border:1.5px solid var(--line);border-radius:16px;padding:13px 16px;box-shadow:var(--sh)}
.stat .k{font-size:11px;color:var(--dim);font-weight:600;margin-bottom:3px}
.stat .v{font-size:19px;font-weight:800;color:#1e293b}
.stat .v.ok{color:var(--ok)}
.stat .v.err{color:var(--err)}
.sect{padding:16px 20px;margin-bottom:16px;border-radius:20px}
.shead{display:flex;align-items:center;gap:8px;font-size:13.5px;font-weight:800;color:#1e293b;margin-bottom:14px}
.cnt{font-size:10.5px;padding:1px 7px;border-radius:99px;background:#f0f2f8;color:var(--dim);font-weight:700}
.empty{text-align:center;padding:32px;color:var(--dim);font-size:13px}
.krow{display:flex;align-items:flex-start;gap:12px;padding:13px 14px;border-radius:14px;border:1.5px solid var(--line);margin-bottom:9px;transition:.18s}
.krow:hover{border-color:#bfdbfe;box-shadow:0 4px 14px rgba(37,99,235,.08)}
.krow.off{opacity:.55}
.kicon{width:28px;height:28px;border-radius:9px;background:linear-gradient(135deg,#dbeafe,#e0f2fe);color:#2563eb;display:flex;align-items:center;justify-content:center;flex-shrink:0}
.kbody{flex:1;min-width:0}
.kname{font-size:13.5px;font-weight:800;color:#334155;display:flex;align-items:center;gap:6px}
.offb{font-size:9.5px;padding:1px 6px;border-radius:5px;background:#e5e8f0;color:#9099b0;font-weight:700}
.kpre{font-size:12px;color:var(--accent);margin-top:3px;letter-spacing:.5px}
.kmeta{display:flex;gap:14px;font-size:11px;color:var(--dim);margin-top:5px;flex-wrap:wrap}
.kacts{display:flex;gap:4px;flex-shrink:0}
.ltable{width:100%;border-collapse:collapse;font-size:12px}
.ltable th{text-align:left;padding:8px;border-bottom:1.5px solid var(--line);font-size:10.5px;color:var(--dim);font-weight:700}
.ltable td{padding:7px 8px;border-bottom:1px solid #f2f4fa}
.ltable tr:last-child td{border-bottom:none}
.cw{width:52px;text-align:center}
.sok{color:var(--ok);font-weight:700}
.serr{color:var(--err);font-weight:700}

.mini{display:inline-flex;align-items:center;gap:3px;font-size:10.5px;padding:4px 9px;border-radius:8px;background:#f5f6fc;border:1.5px solid var(--line);color:var(--fg2);font-weight:700;transition:.15s}
.mini:hover{background:#fff;border-color:var(--accent);color:var(--accent)}
.mini.del{color:var(--err)}
.mini.del:hover{background:var(--err-soft);border-color:var(--err)}

.toast{position:fixed;bottom:26px;left:50%;transform:translateX(-50%);background:#34c98a;color:#fff;padding:10px 22px;border-radius:12px;font-size:13.5px;font-weight:700;z-index:300;box-shadow:0 8px 24px rgba(52,201,138,.35)}
.modal{position:fixed;inset:0;background:rgba(15,23,42,.28);display:flex;align-items:center;justify-content:center;z-index:200;padding:20px}
.mbox{width:100%;max-width:420px;padding:24px;border-radius:22px;box-shadow:0 24px 60px rgba(30,64,175,.25)}
.mhead{display:flex;align-items:center;gap:8px;font-size:15px;font-weight:800;color:#1e293b;margin-bottom:16px}
.mbody{display:flex;flex-direction:column;gap:5px}
.mbody label{font-size:12px;font-weight:700;color:var(--fg2);margin-top:6px}
.mfoot{display:flex;justify-content:flex-end;gap:8px;margin-top:20px}
.keybox{font-size:12px;background:#f8f9ff;border:1.5px solid #bfdbfe;border-radius:11px;padding:13px;word-break:break-all;color:#1e40af;line-height:1.7}

/* ===== Corbel 外壳适配 ===== */
@media (max-width:1023px){ .layout{padding-left:0;padding-bottom:96px} }
.topbar .ver{display:inline-flex;align-items:center;height:22px;padding:0 9px;border-radius:999px;background:var(--cb-primary-soft);color:var(--cb-primary-ink);font-size:11px;font-weight:700}
.topbar .tabs{display:flex;gap:2px;padding:4px;border-radius:999px;background:var(--cb-glass);box-shadow:inset 0 0 0 1px var(--cb-rim),var(--cb-shadow)}
.topbar .tabs button{display:inline-flex;align-items:center;gap:6px;padding:8px 15px;border-radius:999px;font-size:13px;font-weight:600;color:var(--cb-muted);transition:background-color .3s,color .2s}
.topbar .tabs button:hover{background:var(--cb-well);color:var(--cb-text)}
.topbar .tabs button.on{background:var(--cb-pill);color:var(--cb-on-pill)}
.topbar .base{font-size:11.5px;padding:5px 11px;border-radius:999px;background:var(--cb-glass-2);box-shadow:inset 0 0 0 1px var(--cb-line);color:var(--cb-muted)}
.docnav{background:var(--cb-glass);box-shadow:inset 0 0 0 1px var(--cb-rim),var(--cb-shadow);border-radius:22px;border-right:0}
.docwrap{background:transparent}
</style>
