<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <div class="shell">
    <Dock :active="dockActive" />

    <div class="wrap">
      <header class="cb-topbar">
        <button class="brand" type="button" @click="router.push('/dashboard')">
          <img class="brandmark" src="/logo-mark.png" alt="WPan" />
          <span class="brandtext"><b>WPan</b><small>WPan</small></span>
        </button>

        <PillTabs class="navtabs" :items="adminTabs" :model-value="tab" @update:model-value="onTab" />

        <div class="grow"></div>

        <template v-if="tab === 'users'">
          <button class="cb-btn cb-btn-sm" type="button" @click="openCreate"><UserPlus :size="14" :stroke-width="2.4" /><span>新建</span></button>
          <button class="cb-btn cb-btn-sm" type="button" @click="exportCsv"><Download :size="14" :stroke-width="2.4" /><span>导出</span></button>
        </template>
        <span class="meta">共 {{ total }} 人</span>
        <span class="mebox" :title="me?.displayName || me?.username">
          <span class="cb-av" :style="{ width: '36px', height: '36px' }">{{ avatarInitial }}</span>
        </span>
      </header>

      <main class="cb-main">
        <div class="cb-pagehead">
          <h1 class="risetitle">
            <span v-for="(ch, i) in titleChars" :key="i" class="cb-rise-char"><span :style="{ animationDelay: (i * 0.018) + 's' }">{{ ch }}</span></span>
          </h1>
          <p class="headsubl">{{ tabSubl }}</p>
          <div class="grow"></div>
          </div>

        <section v-if="tab !== 'monitor'" class="capcall cb-ocean cb-land" style="animation-delay: .04s">
          <header class="caphead">
            <Cloud :size="16" :stroke-width="2.2" />
            <b>云端容量</b>
            <span class="capgroup">group {{ cap.group || '-' }}</span>
            <div class="grow"></div>
            <button class="caprefresh" type="button" aria-label="刷新容量" @click="loadCapacity"><RefreshCw :size="13" :stroke-width="2.4" /></button>
          </header>
          <div class="capsplit">
            <div class="capcell">
              <span>企业空间</span>
              <b>{{ capUnlimited ? '无限制' : fmtSize(cap.corp.quota) }}</b>
              <small>已用 {{ fmtSize(cap.corp.usage) }}</small>
            </div>
            <span class="caparrow">→</span>
            <div class="capcell">
              <span>WPan占用</span>
              <b>{{ fmtSize(cap.projectUsed) }}</b>
              <small>{{ cap.userCount }} 用户 · 配额 {{ fmtSize(cap.quotaSum) }}</small>
            </div>
            <div class="capcell">
              <span>个人空间</span>
              <b>{{ fmtSize(cap.personal.total) }}</b>
              <small>已用 {{ fmtSize(cap.personal.used) }}</small>
            </div>
          </div>
          <div class="capmeter" role="img" :aria-label="'WPan占企业已用 ' + ratioPct.toFixed(2) + '%'"><i :style="{ width: Math.min(100, ratioPct) + '%' }"></i></div>
          <p class="capfoot">WPan占企业已用 <b>{{ ratioPct.toFixed(2) }}%</b></p>
        </section>

        <section class="kpis">
          <article class="cb-tile cb-sky kpi cb-land" style="animation-delay: .1s">
            <h2>用户</h2>
            <p class="bignum"><Count :value="total" :delay="180" /></p>
            <p class="ksub">{{ itemCount }} 人在本页 · {{ disabledCount }} 个禁用</p>
          </article>
          <article class="cb-tile cb-mint kpi cb-land" style="animation-delay: .16s">
            <h2>已用总量</h2>
            <p class="bignum">{{ fmtSize(usedSum) }}</p>
            <p class="ksub">本页 {{ itemCount }} 人合计</p>
          </article>
          <article class="cb-tile cb-lemon kpi cb-land" style="animation-delay: .22s">
            <h2>配额总和</h2>
            <p class="bignum">{{ fmtSize(cap.quotaSum) }}</p>
            <p class="ksub">企业占用 {{ capUnlimited ? '无限制' : fmtSize(cap.corp.quota) }}</p>
          </article>
          <article class="cb-tile cb-coral kpi cb-land" style="animation-delay: .28s">
            <h2>WPan占比</h2>
            <p class="bignum">{{ ratioPct.toFixed(2) }}<small>%</small></p>
            <p class="ksub">企业已用 {{ fmtSize(cap.corp.usage) }}</p>
          </article>
        </section>

        <template v-if="tab === 'users'">
          <div class="cb-pane tablepane cb-land" style="animation-delay: .3s">
            <header class="tablehead">
              <label class="searchwrap">
                <Search :size="15" :stroke-width="2.4" />
                <input class="cb-input" v-model="q" placeholder="搜索用户名 / 昵称" @keyup.enter="load(0)" />
              </label>
              <button class="cb-btn cb-btn-sm" type="button" @click="load(0)"><Search :size="14" :stroke-width="2.4" /><span>搜索</span></button>
              <div class="grow"></div>
              <label class="checkline"><input type="checkbox" :checked="allChecked" @change="toggleAll($event.target.checked)" /><span>全选本页</span></label>
            </header>

            <transition name="fade">
              <div v-if="selected.length" class="batchbar">
                <span class="bcount">已选 <b>{{ selected.length }}</b> 个</span>
                <div class="gbwrap">
                  <input class="cb-input" type="number" min="0" step="0.1" v-model.number="batchGb" />
                  <span>GB</span>
                </div>
                <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" :disabled="batchBusy" @click="applyBatch"><SlidersHorizontal :size="14" :stroke-width="2.4" /><span>分配</span></button>
                <button class="cb-btn cb-btn-sm" type="button" @click="batchSetEnabled(false)"><Ban :size="14" :stroke-width="2.4" /><span>禁用</span></button>
                <button class="cb-btn cb-btn-sm" type="button" @click="batchSetEnabled(true)"><CheckCircle2 :size="14" :stroke-width="2.4" /><span>启用</span></button>
                <button class="cb-btn cb-btn-sm cb-btn-danger" type="button" @click="batchDel"><Trash2 :size="14" :stroke-width="2.4" /><span>删除</span></button>
                <button class="cb-btn cb-btn-sm cb-btn-ghost" type="button" @click="clearSel">取消</button>
              </div>
            </transition>

            <p v-if="error" class="errline">{{ error }}</p>

            <div class="tablescroll">
              <table class="cb-table cb-row-hover">
                <thead>
                  <tr>
                    <th class="w40"><input type="checkbox" :checked="allChecked" @change="toggleAll($event.target.checked)" /></th>
                    <th class="w40">ID</th>
                    <th>用户</th>
                    <th>角色</th>
                    <th>会员</th>
                    <th>容量（GB，直接改）</th>
                    <th>已用</th>
                    <th>状态</th>
                    <th class="num">操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="u in items" :key="u.id" :class="{ picked: selected.includes(u.id) }">
                    <td><input type="checkbox" :value="u.id" :checked="selected.includes(u.id)" :disabled="u.id === me?.id" @change="toggleOne(u.id, $event.target.checked)" /></td>
                    <td class="mono">{{ u.id }}</td>
                    <td>
                      <div class="ucell">
                        <span class="cb-av" :style="{ '--h': String(180 + (u.id * 37) % 160), width: '32px', height: '32px' }">{{ (u.displayName || u.username || '?').charAt(0).toUpperCase() }}</span>
                        <span class="utext">
                          <b>{{ u.username }}<em v-if="u.id === me?.id" class="self">你</em></b>
                          <small>{{ u.displayName || '—' }}</small>
                        </span>
                      </div>
                    </td>
                    <td><span class="rolechip" :class="u.role === 'ADMIN' ? 'adm' : ''">{{ u.role === 'ADMIN' ? '管理员' : '普通用户' }}</span></td>
                    <td><button class="mchip" :class="(u.memberLevel || 'FREE').toLowerCase()" type="button" @click="openMember(u)">{{ mLbl(u) }}</button></td>
                    <td>
                      <div v-if="u.unlimited" class="qinf"><Infinity :size="14" :stroke-width="2.6" /><span>无限制</span></div>
                      <div v-else class="qedit">
                        <input type="number" min="0" step="0.1" :value="gbOf(u)" @change="onQuotaInput(u, $event)" @keyup.enter="onQuotaInput(u, $event)" @blur="onQuotaInput(u, $event)" />
                        <span>GB</span>
                        <em v-if="savedId === u.id" class="saved">已保存</em>
                      </div>
                    </td>
                    <td class="usecell">
                      <div class="cb-meter"><i :class="u.percent > 90 ? 'bad' : u.percent > 70 ? 'warn' : ''" :style="{ width: Math.min(u.percent, 100) + '%' }"></i></div>
                      <small class="mono">{{ fmtSize(u.usedBytes) }} · {{ u.percent }}%</small>
                    </td>
                    <td><span class="statepill" :class="u.enabled ? 'on' : 'off'">{{ u.enabled ? '启用' : '禁用' }}</span></td>
                    <td class="num">
                      <span class="rowacts">
                        <button class="iconbtn" type="button" :title="u.enabled ? '禁用' : '启用'" :disabled="u.id === me?.id" @click="toggleEnabled(u)"><Ban :size="14" :stroke-width="2.4" /></button>
                        <button class="iconbtn" type="button" :title="u.role === 'ADMIN' ? '降为普通用户' : '设为管理员'" :disabled="u.id === me?.id" @click="toggleRole(u)"><Crown :size="14" :stroke-width="2.4" /></button>
                        <button class="iconbtn" type="button" title="改密码" @click="resetPwd(u)"><ShieldCheck :size="14" :stroke-width="2.4" /></button>
                        <button class="iconbtn" type="button" title="看他的文件" @click="goFiles(u)"><Cloud :size="14" :stroke-width="2.4" /></button>
                        <button class="iconbtn del" type="button" title="删除" :disabled="u.id === me?.id" @click="del(u)"><Trash2 :size="14" :stroke-width="2.4" /></button>
                      </span>
                    </td>
                  </tr>
                  <tr v-if="!loading && items.length === 0">
                    <td colspan="9" class="empty">没有找到用户</td>
                  </tr>
                </tbody>
              </table>
            </div>

            <footer v-if="total > size" class="pager">
              <button class="cb-btn cb-btn-sm" type="button" :disabled="page === 0" @click="load(page - 1)"><ChevronLeft :size="14" :stroke-width="2.4" /><span>上一页</span></button>
              <span class="cb-faint">{{ page + 1 }} / {{ Math.ceil(total / size) }}</span>
              <button class="cb-btn cb-btn-sm" type="button" :disabled="(page + 1) * size >= total" @click="load(page + 1)"><span>下一页</span><ChevronRight :size="14" :stroke-width="2.4" /></button>
            </footer>
          </div>
        </template>

        <template v-if="tab === 'audit'">
          <div class="cb-pane tablepane cb-land" style="animation-delay: .3s">
            <header class="tablehead">
              <select class="cb-input sel" v-model="auditAction" @change="loadAudit(0)">
                <option value="">全部动作</option>
                <option v-for="a in auditKinds" :key="a.action" :value="a.action">{{ a.action }}（{{ a.cnt }}）</option>
              </select>
              <label class="searchwrap">
                <Search :size="15" :stroke-width="2.4" />
                <input class="cb-input" v-model="auditActor" placeholder="操作者 / 目标" @keyup.enter="loadAudit(0)" />
              </label>
              <button class="cb-btn cb-btn-sm" type="button" @click="loadAudit(0)"><Search :size="14" :stroke-width="2.4" /><span>搜索</span></button>
              <div class="grow"></div>
              <span class="meta">共 {{ auditTotal }} 条</span>
            </header>
            <div class="tablescroll">
              <table class="cb-table cb-row-hover">
                <thead>
                  <tr><th class="w40">ID</th><th>时间</th><th>操作者</th><th>动作</th><th>目标</th><th>详情</th><th>IP</th></tr>
                </thead>
                <tbody>
                  <tr v-for="r in audits" :key="r.id">
                    <td class="mono">{{ r.id }}</td>
                    <td class="mono nowrap">{{ fmtTime(r.createdAt) }}</td>
                    <td>{{ r.actorName || '-' }}</td>
                    <td><span class="actchip" :class="actClass(r.action)">{{ r.action }}</span></td>
                    <td class="cb-faint nowrap">{{ r.targetType }}<template v-if="r.targetId"> · {{ r.targetId }}</template></td>
                    <td class="detail">{{ r.detail }}</td>
                    <td class="mono nowrap">{{ r.ip }}</td>
                  </tr>
                  <tr v-if="audits.length === 0"><td colspan="7" class="empty">暂无日志</td></tr>
                </tbody>
              </table>
            </div>
            <footer v-if="auditTotal > auditSize" class="pager">
              <button class="cb-btn cb-btn-sm" type="button" :disabled="auditPage === 0" @click="loadAudit(auditPage - 1)"><ChevronLeft :size="14" :stroke-width="2.4" /><span>上一页</span></button>
              <span class="cb-faint">{{ auditPage + 1 }} / {{ Math.ceil(auditTotal / auditSize) }}</span>
              <button class="cb-btn cb-btn-sm" type="button" :disabled="(auditPage + 1) * auditSize >= auditTotal" @click="loadAudit(auditPage + 1)"><span>下一页</span><ChevronRight :size="14" :stroke-width="2.4" /></button>
            </footer>
          </div>
        </template>

        <template v-if="tab === 'settings'">
          <div class="setgrid cb-land" style="animation-delay: .3s">
            <section class="cb-pane setcard">
              <header class="sethead">
                <h2>访问与维护</h2>
                <p class="cb-faint">注册入口与全站开关</p>
              </header>
              <div class="setrow">
                <div class="setinfo"><b>开放注册</b><small>关闭后登录页隐藏注册入口，且后端拒绝注册请求</small></div>
                <button class="cb-switch" type="button" role="switch" :aria-checked="!!form.allow_register" @click="toggleSetting('allow_register')"><i></i></button>
              </div>
              <div class="setrow">
                <div class="setinfo"><b>普通用户可用 API Key</b><small>关闭后只有管理员能创建开放平台密钥，普通用户的开放平台改为只读</small></div>
                <button class="cb-switch" type="button" role="switch" :aria-checked="!!form.allow_user_apikey" @click="toggleSetting('allow_user_apikey')"><i></i></button>
              </div>
              <div class="setrow">
                <div class="setinfo"><b>维护模式</b><small>开启后普通用户被拦截</small></div>
                <button class="cb-switch" type="button" role="switch" :aria-checked="!!form.maintenance" @click="toggleSetting('maintenance')"><i></i></button>
              </div>
              <div class="setrow" v-if="form.maintenance">
                <div class="setinfo"><b>维护文案</b><small>展示给被拦截的用户</small></div>
                <input class="cb-input sinput wide" v-model="form.maintenance_msg" />
              </div>
              <div class="setrow">
                <div class="setinfo"><b>单文件上限</b><small>超过直接拒绝</small></div>
                <div class="unitwrap"><input class="cb-input sinput" type="number" min="1" v-model.number="form.max_upload_mb" /><span>MB</span></div>
              </div>
              <div class="setrow">
                <div class="setinfo"><b>站点名称</b><small>显示在登录页</small></div>
                <input class="cb-input sinput wide" v-model="form.site_name" />
              </div>
            </section>

            <section class="cb-pane setcard">
              <header class="sethead">
                <h2>配额策略</h2>
                <p class="cb-faint">按等级自动分配</p>
              </header>
              <div class="setrow">
                <div class="setinfo"><b>注册默认配额</b><small>新用户初始容量</small></div>
                <div class="unitwrap"><input class="cb-input sinput" type="number" min="0" v-model.number="form.register_quota_mb" /><span>MB</span></div>
              </div>
              <div class="setrow">
                <div class="setinfo"><b>FREE 配额</b><small>等级为 FREE 时自动分配</small></div>
                <div class="unitwrap"><input class="cb-input sinput" type="number" min="0" v-model.number="form.quota_free_mb" /><span>MB</span></div>
              </div>
              <div class="setrow">
                <div class="setinfo"><b>VIP 配额</b><small>等级为 VIP 时自动分配</small></div>
                <div class="unitwrap"><input class="cb-input sinput" type="number" min="0" v-model.number="form.quota_vip_mb" /><span>MB</span></div>
              </div>
              <div class="setrow">
                <div class="setinfo"><b>SVIP 配额</b><small>等级为 SVIP 时自动分配</small></div>
                <div class="unitwrap"><input class="cb-input sinput" type="number" min="0" v-model.number="form.quota_svip_mb" /><span>MB</span></div>
              </div>
              <div class="setfoot">
                <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" :disabled="setBusy" @click="saveSettings"><Save :size="14" :stroke-width="2.4" /><span>{{ setBusy ? '保存中…' : '保存设置' }}</span></button>
              </div>
            </section>
          </div>
        </template>

        <template v-if="tab === 'ann'">
          <div class="annheadline">
            <span class="meta">共 {{ anns.length }} 条公告</span>
            <div class="grow"></div>
            <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" @click="openAnn()"><Plus :size="14" :stroke-width="2.4" /><span>发布公告</span></button>
          </div>
          <p v-if="anns.length === 0" class="cb-pane emptypane cb-faint">还没有公告，点右上角发布</p>
          <div v-for="a in anns" :key="a.id" class="cb-pane anncard" :class="[a.level, { off: !a.enabled }]">
            <span class="annmark"><Info :size="15" :stroke-width="2.6" /></span>
            <div class="annbody">
              <div class="anntitle">
                <span v-if="a.pinned" class="pinb">置顶</span>
                <b>{{ a.title }}</b>
                <span v-if="!a.enabled" class="offb">已下线</span>
              </div>
              <p class="anncontent">{{ a.content }}</p>
              <div class="annmeta">
                <span>{{ a.createdBy }}</span>
                <span>{{ fmtTime(a.createdAt) }}</span>
                <span v-if="a.expireAt">到期 {{ fmtTime(a.expireAt) }}</span>
              </div>
            </div>
            <div class="annacts">
              <button class="cb-btn cb-btn-sm" type="button" @click="toggleAnn(a, 'enabled')"><Power :size="13" :stroke-width="2.4" /><span>{{ a.enabled ? '下线' : '上线' }}</span></button>
              <button class="cb-btn cb-btn-sm" type="button" @click="toggleAnn(a, 'pinned')"><Pin :size="13" :stroke-width="2.4" /><span>{{ a.pinned ? '取消置顶' : '置顶' }}</span></button>
              <button class="cb-btn cb-btn-sm" type="button" @click="openAnn(a)">编辑</button>
              <button class="cb-btn cb-btn-sm cb-btn-danger" type="button" @click="delAnn(a)">删除</button>
            </div>
          </div>
        </template>

        <template v-if="tab === 'monitor'">
          <section class="cb-ocean cb-land wpscard" style="animation-delay: .3s">
            <header class="caphead">
              <ShieldCheck :size="16" :stroke-width="2.2" />
              <b>云端凭据</b>
              <span class="wbadge" :class="wps.alive ? 'ok' : 'bad'">{{ wps.alive ? '正常' : '已失效' }}</span>
              <div class="grow"></div>
              <button class="capbtn" type="button" :disabled="wpsBusy" @click="probeWps">立即探活</button>
              <button class="capbtn" type="button" :disabled="wpsBusy" @click="reloadWps">热加载</button>
              <button class="capbtn solid" type="button" @click="openCred">更新凭据</button>
            </header>
            <div class="wpsgrid">
              <div><span>最后探活</span><b>{{ wps.lastKeepAliveAt || '从未' }}</b></div>
              <div><span>探活结果</span><b :class="wps.lastKeepAliveResult === 'ok' ? 'oktxt' : 'badtxt'">{{ wps.lastKeepAliveResult }}</b></div>
              <div><span>profile 更新于</span><b>{{ wps.profileMtime || '-' }}</b></div>
              <div><span>企业 ID</span><b>{{ wps.groupId || '-' }}</b></div>
            </div>
            <div v-if="!wps.alive" class="wwarn">
              <b>⚠ {{ wps.reason || 'cookie 已失效' }}</b>
              <span v-if="wps.deadSince">（{{ wps.deadSince }} 起）</span>
              <p>点「更新凭据」粘贴新 cookie，保存后立即生效。后台每 60 秒也会检查一次 profile 文件。</p>
            </div>
          </section>

          <section class="metrics cb-land" style="animation-delay: .36s">
            <article class="cb-pane metric"><span>云端延迟</span><b>{{ mon.health?.wps_latency_ms ?? '-' }} ms</b></article>
            <article class="cb-pane metric"><span>内存缓存</span><b>{{ mon.health?.mem_cache ?? '-' }} 条</b></article>
            <article class="cb-pane metric"><span>Redis</span><b>{{ mon.health?.redis ?? '-' }}</b></article>
            <article class="cb-pane metric"><span>磁盘缓存</span><b>{{ mon.health?.disk_cache ?? '-' }}</b></article>
          <article class="cb-pane metric"><span>Redis（原图 L2）</span><b>{{ redisText(mon.health?.redis) }}</b></article>
            <article class="cb-pane metric"><span>JVM 堆</span><b>{{ fmtSize(mon.jvm?.heapUsed) }} / {{ fmtSize(mon.jvm?.heapMax) }}</b></article>
            <article class="cb-pane metric"><span>运行时长</span><b>{{ uptimeText }}</b></article>
          </section>

          <div class="cb-pane setcard cb-land" style="animation-delay: .42s">
            <header class="sethead"><h2>上传与缓存</h2><div class="grow"></div><button class="cb-btn cb-btn-sm" type="button" @click="loadMonitor"><RefreshCw :size="14" :stroke-width="2.4" /><span>刷新</span></button></header>
            <div class="setrow"><div class="setinfo"><b>缓存策略</b></div><span class="monoval">{{ mon.health?.cache_policy || '-' }}</span></div>
            <div class="setrow"><div class="setinfo"><b>上传成功 / 失败</b></div><span class="monoval">{{ mon.health?.upload?.ok ?? 0 }} / {{ mon.health?.upload?.fail ?? 0 }}</span></div>
            <div class="setrow"><div class="setinfo"><b>上传字节</b></div><span class="monoval">{{ fmtSize(mon.health?.upload?.bytes) }}</span></div>
            <div class="setrow"><div class="setinfo"><b>最后错误</b></div><span class="monoval erro">{{ mon.health?.upload?.last_error || '无' }}</span></div>
          </div>
        </template>
      </main>
    </div>

    <teleport to="body">
      <transition name="fade">
        <div v-if="createOpen" class="cb-modal" @click.self="createOpen = false">
          <div class="cb-modal-box">
            <h3><UserPlus :size="18" :stroke-width="2.2" />新建用户</h3>
            <label class="cb-field"><span>用户名 *</span><input class="cb-input" v-model.trim="nf.username" placeholder="3~32 位" /></label>
            <label class="cb-field"><span>密码 *</span><input class="cb-input" type="password" v-model="nf.password" placeholder="至少 6 位" /></label>
            <label class="cb-field"><span>昵称</span><input class="cb-input" v-model.trim="nf.displayName" /></label>
            <label class="cb-field"><span>角色</span><select class="cb-input" v-model="nf.role"><option value="USER">普通用户</option><option value="ADMIN">管理员</option></select></label>
            <label class="cb-field"><span>容量（GB）</span><input class="cb-input" type="number" min="0" step="0.1" v-model.number="nf.quotaGb" /></label>
            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="createOpen = false">取消</button>
              <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" :disabled="!nf.username || !nf.password" @click="doCreate">创建</button>
            </div>
          </div>
        </div>
      </transition>

      <transition name="fade">
        <div v-if="annOpen" class="cb-modal" @click.self="annOpen = false">
          <div class="cb-modal-box">
            <h3><Megaphone :size="18" :stroke-width="2.2" />{{ af.id ? '编辑公告' : '发布公告' }}</h3>
            <label class="cb-field"><span>标题 *</span><input class="cb-input" v-model.trim="af.title" placeholder="一句话说明" /></label>
            <label class="cb-field"><span>内容 *</span><textarea class="cb-input" rows="5" v-model="af.content" placeholder="详细内容，支持换行"></textarea></label>
            <label class="cb-field"><span>级别</span>
              <select class="cb-input" v-model="af.level">
                <option value="info">通知</option>
                <option value="success">好消息</option>
                <option value="warning">注意</option>
                <option value="danger">重要</option>
              </select>
            </label>
            <label class="cb-field"><span>到期时间（留空为永久）</span><input class="cb-input" type="date" v-model="af.expireAt" /></label>
            <div class="chks">
              <label class="chk"><input type="checkbox" v-model="af.pinned" /><span>置顶</span></label>
              <label class="chk"><input type="checkbox" v-model="af.enabled" /><span>立即上线</span></label>
            </div>
            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="annOpen = false">取消</button>
              <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" :disabled="!af.title || !af.content" @click="saveAnn">保存</button>
            </div>
          </div>
        </div>
      </transition>

      <transition name="fade">
        <div v-if="credOpen" class="cb-modal" @click.self="credOpen = false">
          <div class="cb-modal-box wide">
            <h3><ShieldCheck :size="18" :stroke-width="2.2" />更新云端凭据</h3>
            <p class="cb-note">
              1. 浏览器打开 kdocs.cn 并登录<br />
              2. F12 → Network → 刷新页面 → 点任意请求<br />
              3. 在 Request Headers 里找到 <code>Cookie</code>，复制整行值
            </p>
            <label class="cb-field"><span>Cookie</span><textarea class="cb-input" rows="7" v-model.trim="cookieInput" placeholder="device_id=...; sid=V02...; csrf=..."></textarea></label>
            <label class="cb-field"><span>csrf（可留空，自动从 cookie 的 csrf= 提取）</span><input class="cb-input" v-model.trim="csrfInput" placeholder="RsA6m..." /></label>
            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="credOpen = false">取消</button>
              <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" :disabled="wpsBusy || !cookieInput" @click="saveCred">{{ wpsBusy ? '写入并探活中…' : '保存并探活' }}</button>
            </div>
          </div>
        </div>
      </transition>

      <transition name="fade">
        <div v-if="memberOpen" class="cb-modal" @click.self="memberOpen = false">
          <div class="cb-modal-box">
            <h3><Crown :size="18" :stroke-width="2.2" />设置会员</h3>
            <div class="cb-field"><span>用户</span><div class="oldname mono">{{ mTarget && mTarget.username }}</div></div>
            <div class="cb-field"><span>等级</span>
              <div class="lvrow">
                <button v-for="lv in LV" :key="lv" class="lvbtn" :class="[lv.toLowerCase(), { on: mForm.level === lv }]" type="button" @click="mForm.level = lv">{{ lv }}</button>
              </div>
            </div>
            <label class="cb-field"><span>到期时间（留空 = 永久）</span><input class="cb-input" type="date" v-model="mForm.expireAt" /></label>
            <p class="cb-note">保存后按等级自动重置配额。各级默认值可在「设置」里改。</p>
            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="memberOpen = false">取消</button>
              <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" @click="saveMember">保存</button>
            </div>
          </div>
        </div>
      </transition>
    </teleport>

    <div class="cb-toast-wrap"><div v-if="toast" class="cb-toast"><i><Check :size="14" :stroke-width="3" /></i>{{ toast }}</div></div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { api, getUser, fmtSize } from '../api'
import Dock from '../components/Dock.vue'
import PillTabs from '../components/PillTabs.vue'
import Count from '../components/Count.vue'
import { Search, RefreshCw, Ban, CheckCircle2, Trash2, SlidersHorizontal, Cloud,
         Users, ScrollText, Settings, Activity, UserPlus, Download, Save, Infinity, Megaphone, Plus, Pin, Power, Info, Crown, ShieldCheck, X, Check, ChevronLeft, ChevronRight } from 'lucide-vue-next'

const router = useRouter()
const me = ref(getUser())
const route = useRoute()
const tab = ref(String(route.query.tab || 'users'))
watch(() => route.query.tab, (v) => { if (v) tab.value = String(v) })
const toast = ref('')
const error = ref('')

/* 用户 */
const items = ref([])
const total = ref(0)
const page = ref(0)
const size = ref(20)
const q = ref('')
const loading = ref(false)
const selected = ref([])
const batchGb = ref(10)
const batchBusy = ref(false)
const savedId = ref(null)

/* 容量 */
const cap = reactive({ corp: {}, personal: {}, projectUsed: 0, userCount: 0, quotaSum: 0, group: '' })
const capUnlimited = computed(() => (cap.corp.quota ?? 0) < 0)
const ratioPct = computed(() => {
  const u = cap.corp.usage || 0
  return u <= 0 ? 0 : Math.min(100, (cap.projectUsed || 0) / u * 100)
})

/* 审计 */
const audits = ref([])
const auditTotal = ref(0)
const auditPage = ref(0)
const auditSize = ref(30)
const auditAction = ref('')
const auditActor = ref('')
const auditKinds = ref([])

/* 设置 */
const form = reactive({ allow_register: true, allow_user_apikey: true, maintenance: false, maintenance_msg: '', max_upload_mb: 20, register_quota_mb: 512, quota_free_mb: 512, quota_vip_mb: 10240, quota_svip_mb: 102400, site_name: '' })
const setBusy = ref(false)

/* 监控 */
function redisText(v) {
  if (v === 'on') return '已连接'
  if (v === 'off') return '连接失败'
  if (v === 'disabled') return '未启用'
  return v || '-'
}

const mon = reactive({ health: {}, jvm: {} })

/* 公告 */
const anns = ref([])

/* WPS 凭据 */
const wps = reactive({ alive: true, state: 'ok', reason: '', deadSince: '', lastKeepAliveAt: '', lastKeepAliveResult: 'never', profileMtime: '', groupId: 0 })
const wpsBusy = ref(false)
const credOpen = ref(false)
const cookieInput = ref('')
const csrfInput = ref('')

/* member */
const memberOpen = ref(false)
const mTarget = ref(null)
const LV = ["FREE", "VIP", "SVIP"]
const mForm = reactive({ level: "FREE", expireAt: "" })
const annOpen = ref(false)
const af = reactive({ id: null, title: '', content: '', level: 'info', pinned: false, enabled: true, expireAt: '' })
const uptimeText = computed(() => {
  const ms = mon.jvm?.uptimeMs || 0
  const s = Math.floor(ms / 1000)
  const h = Math.floor(s / 3600)
  const m = Math.floor((s % 3600) / 60)
  return h > 0 ? h + 'h ' + m + 'm' : m + 'm ' + (s % 60) + 's'
})

/* 新建 */
const createOpen = ref(false)
const nf = reactive({ username: '', password: '', displayName: '', role: 'USER', quotaGb: 0.5 })


/* ── Corbel shell ─────────────────────────────────────────── */
const adminTabs = [
  { id: 'users', label: '用户', icon: Users },
  { id: 'audit', label: '审计', icon: ScrollText },
  { id: 'settings', label: '设置', icon: Settings },
  { id: 'ann', label: '公告', icon: Megaphone },
  { id: 'monitor', label: '监控', icon: Activity }
]
const TAB_SUB = {
  users: '账号、配额与会员等级',
  audit: '谁在什么时候动了什么',
  settings: '注册、维护与配额策略',
  ann: '登录页与顶栏的通知',
  monitor: '云端凭据、缓存与 JVM'
}
const tabSubl = computed(() => TAB_SUB[tab.value] || '')
const titleChars = computed(() => [...'后台管理'].map(c => (c === ' ' ? '\u00A0' : c)))
const avatarInitial = computed(() => String(me.value?.displayName || me.value?.username || '?').charAt(0).toUpperCase())
const dockActive = computed(() => tab.value)
const itemCount = computed(() => items.value.length)
const disabledCount = computed(() => items.value.filter(u => !u.enabled).length)
const usedSum = computed(() => items.value.reduce((s, u) => s + (u.usedBytes || 0), 0))
function onTab(id) { tab.value = id }
watch(tab, (v) => {
  if (String(route.query.tab || '') !== v) router.replace({ path: '/admin', query: { ...route.query, tab: v } })
})
const GB = 1073741824
const allChecked = computed(() => items.value.length > 0 && items.value.filter(u => u.id !== me.value?.id).every(u => selected.value.includes(u.id)))

function gbOf(u) { return Math.round((u.quotaBytes / GB) * 10) / 10 }
function say(m) { toast.value = m; setTimeout(() => { if (toast.value === m) toast.value = '' }, 2400) }
function fmtTime(t) { return t ? String(t).replace('T', ' ').substring(0, 19) : '-' }
function actClass(a) {
  if (!a) return ''
  if (a.includes('DELETE')) return 'danger'
  if (a.includes('CREATE') || a.includes('ENABLE')) return 'ok'
  if (a.includes('DISABLE') || a.includes('SETTING')) return 'warn'
  return ''
 }

async function load(p) {
  page.value = p ?? page.value
  loading.value = true
  error.value = ''
  try {
    const r = await api.adminUsers(q.value, page.value, size.value)
    items.value = r.items || []
    total.value = r.total || 0
    selected.value = selected.value.filter(id => items.value.some(u => u.id === id))
    loadCapacity()
  } catch (e) {
    error.value = e.message
    if (/403|管理员/.test(e.message)) router.push('/dashboard')
  } finally { loading.value = false }
}

async function loadCapacity() {
  try { const r = await api.adminCapacity(); Object.assign(cap, r) } catch (e) {}
}

async function onQuotaInput(u, ev) {
  const gb = parseFloat(ev.target.value)
  if (isNaN(gb) || gb < 0) { ev.target.value = gbOf(u); return }
  const bytes = Math.round(gb * GB)
  if (bytes === u.quotaBytes) return
  try {
    const r = await api.adminPatch(u.id, { quotaBytes: bytes })
    u.quotaBytes = r.quotaBytes
    u.percent = r.percent
    savedId.value = u.id
    setTimeout(() => { if (savedId.value === u.id) savedId.value = null }, 1600)
    loadCapacity()
  } catch (e) { error.value = e.message; ev.target.value = gbOf(u) }
}

function toggleOne(id, on) {
  if (on) { if (!selected.value.includes(id)) selected.value.push(id) }
  else selected.value = selected.value.filter(x => x !== id)
}
function toggleAll(on) {
  selected.value = on ? items.value.filter(u => u.id !== me.value?.id).map(u => u.id) : []
}
function clearSel() { selected.value = [] }

async function applyBatch() {
  const gb = parseFloat(batchGb.value)
  if (isNaN(gb) || gb < 0) { error.value = '请输入有效容量'; return }
  if (!confirm('把 ' + selected.value.length + ' 个用户容量设为 ' + gb + ' GB ?')) return
  batchBusy.value = true
  try {
    const r = await api.adminBatchQuota(selected.value, Math.round(gb * GB))
    say('已更新 ' + r.updated + ' 个'); clearSel(); load(); loadCapacity()
  } catch (e) { error.value = e.message } finally { batchBusy.value = false }
}

async function batchSetEnabled(on) {
  if (!confirm((on ? '启用' : '禁用') + ' ' + selected.value.length + ' 个用户 ?')) return
  try { const r = await api.adminBatchDisable(selected.value, on); say('已更新 ' + r.updated + ' 个'); clearSel(); load() }
  catch (e) { error.value = e.message }
}

async function batchDel() {
  if (!confirm('删除 ' + selected.value.length + ' 个用户？云端上的目录会保留')) return
  try { const r = await api.adminBatchDelete(selected.value); say('已删除 ' + r.deleted + ' 个'); clearSel(); load(); loadCapacity() }
  catch (e) { error.value = e.message }
}

async function loadAudit(p) {
  auditPage.value = p
  try {
    const r = await api.adminAudit(auditAction.value, auditActor.value, auditPage.value, auditSize.value)
    audits.value = r.items || []
    auditTotal.value = r.total || 0
    const s = await api.adminAuditSummary()
    auditKinds.value = (s.actions || []).map(x => ({ action: x.ACTION, cnt: x.CNT }))
  } catch (e) { error.value = e.message }
}

async function loadSettings() {
  try { const r = await api.adminSettings(); Object.assign(form, r) } catch (e) { error.value = e.message }
}

async function saveSettings() {
  setBusy.value = true
  try { await api.adminSaveSettings({ ...form }); say('设置已保存') }
  catch (e) { error.value = e.message } finally { setBusy.value = false }
}

// 开关类设置点击即存，不用再点「保存设置」；失败自动回滚
async function toggleSetting(key) {
  const next = !form[key]
  form[key] = next
  try {
    await api.adminSaveSettings({ [key]: next })
    if (key === 'allow_register') say(next ? '已开放注册' : '已关闭注册，仅管理员可建号')
  if (key === 'allow_user_apikey') say(next ? '普通用户可创建 API Key' : '已收回普通用户的 API Key 权限')
    else say(next ? '已开启维护模式' : '已关闭维护模式')
  } catch (e) {
    form[key] = !next
    error.value = e.message
  }
}

async function loadMonitor() {
  try { const r = await api.adminMonitor(); Object.assign(mon, r) } catch (e) { error.value = e.message }
}

function openCreate() {
  nf.username = ''; nf.password = ''; nf.displayName = ''; nf.role = 'USER'; nf.quotaGb = 0.5
  createOpen.value = true
}

async function doCreate() {
  try {
    const r = await api.adminCreateUser({
      username: nf.username, password: nf.password, displayName: nf.displayName,
      role: nf.role, quotaBytes: Math.round(Number(nf.quotaGb || 0) * GB)
    })
    createOpen.value = false
    say('已创建 ' + (r.user?.username || nf.username))
    load(); loadCapacity()
  } catch (e) { error.value = e.message }
}

async function exportCsv() {
  try {
    const blob = await api.adminExportUsers()
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = 'users_' + Date.now() + '.csv'
    a.click()
    URL.revokeObjectURL(a.href)
    say('已导出')
  } catch (e) { error.value = e.message }
}

async function toggleEnabled(u) {
  try { await api.adminPatch(u.id, { enabled: !u.enabled }); say(u.enabled ? '已禁用' : '已启用'); load() }
  catch (e) { error.value = e.message }
}
async function toggleRole(u) {
  const next = u.role === 'ADMIN' ? 'USER' : 'ADMIN'
  if (!confirm('把 ' + u.username + ' 改为 ' + next + ' ?')) return
  try { await api.adminPatch(u.id, { role: next }); say('角色已更新'); load() }
  catch (e) { error.value = e.message }
}
async function resetPwd(u) {
  const p = prompt('给 ' + u.username + ' 设置新密码（至少 6 位）')
  if (!p) return
  try { await api.adminResetPassword(u.id, p); say('密码已重置') }
  catch (e) { error.value = e.message }
}
async function del(u) {
  if (!confirm('删除用户 ' + u.username + ' ？云端的 users/' + u.username + '/ 目录会保留')) return
  try { await api.adminDelete(u.id); say('已删除'); load(); loadCapacity() }
  catch (e) { error.value = e.message }
}

function goFiles(u) { router.push({ path: '/dashboard', query: { as: u.username } }) }


function mLbl(u) {
  const lv = (u.memberLevel || 'FREE').toUpperCase()
  if (lv === 'FREE') return '免费'
  const exp = u.memberExpireAt
  return lv + (exp ? ' ' + String(exp).substring(0, 10) : ' 永久')
}

function openMember(u) {
  mTarget.value = u
  mForm.level = (u.memberLevel || 'FREE').toUpperCase()
  mForm.expireAt = u.memberExpireAt ? String(u.memberExpireAt).substring(0, 10) : ''
  memberOpen.value = true
}

async function saveMember() {
  if (!mTarget.value) return
  try {
    const r = await api.adminSetMember(mTarget.value.id, mForm.level, mForm.expireAt || null)
    memberOpen.value = false
    say('已设为 ' + r.level + '，配额自动调整为 ' + r.quotaMb + ' MB')
    load(); loadCapacity()
  } catch (e) { error.value = e.message }
}

function openCred() { cookieInput.value = ""; csrfInput.value = ""; credOpen.value = true }

async function loadWps() {
  try { Object.assign(wps, await api.wpsStatus()) } catch (e) { /* 非管理员忽略 */ }
}

async function probeWps() {
  wpsBusy.value = true
  try {
    const r = await api.wpsKeepalive()
    say(r.ok ? "探活成功 " + r.ms + "ms" : "探活失败")
    loadWps()
  } catch (e) { error.value = e.message } finally { wpsBusy.value = false }
}

async function reloadWps() {
  wpsBusy.value = true
  try {
    await api.wpsReload()
    say("已重新加载 profile")
    loadWps(); loadMonitor()
  } catch (e) { error.value = e.message } finally { wpsBusy.value = false }
}

async function saveCred() {
  if (!cookieInput.value) return
  wpsBusy.value = true
  try {
    const r = await api.wpsProfile(cookieInput.value, csrfInput.value)
    credOpen.value = false
    if (r.alive) say("凭据已更新，探活成功 " + ((r.probe && r.probe.ms) || 0) + "ms")
    else say(r.warn || "凭据已写入，但探活失败")
    loadWps(); loadMonitor()
  } catch (e) { error.value = e.message } finally { wpsBusy.value = false }
}

async function loadAnns() {
  try { const r = await api.adminAnnouncements(); anns.value = r.items || [] }
  catch (e) { error.value = e.message }
}

function openAnn(a) {
  if (a) {
    Object.assign(af, {
      id: a.id, title: a.title, content: a.content, level: a.level,
      pinned: !!a.pinned, enabled: !!a.enabled,
      expireAt: (a.expireAt || '').substring(0, 10)
    })
  } else {
    Object.assign(af, { id: null, title: '', content: '', level: 'info', pinned: false, enabled: true, expireAt: '' })
  }
  annOpen.value = true
}

async function saveAnn() {
  try {
    const body = {
      title: af.title, content: af.content, level: af.level,
      pinned: af.pinned, enabled: af.enabled,
      expireAt: af.expireAt || null
    }
    if (af.id) await api.adminUpdateAnn(af.id, body)
    else await api.adminCreateAnn(body)
    annOpen.value = false
    say(af.id ? '已更新' : '已发布')
    loadAnns()
  } catch (e) { error.value = e.message }
}

async function toggleAnn(a, field) {
  try { await api.adminUpdateAnn(a.id, { [field]: !a[field] }); loadAnns() }
  catch (e) { error.value = e.message }
}

async function delAnn(a) {
  if (!confirm('删除公告「' + a.title + '」？')) return
  try { await api.adminDeleteAnn(a.id); say('已删除'); loadAnns() }
  catch (e) { error.value = e.message }
}

onMounted(() => { load(0); loadAudit(0); loadSettings(); loadMonitor(); loadAnns(); loadWps() })
</script>

<style scoped>
.shell { min-height: 100vh; }
.wrap { padding-left: 90px; }
.grow { flex: 1; }
.brand { display: inline-flex; align-items: center; gap: 10px; padding: 0; border: 0; background: none; }
.brandmark { width: 38px; height: 38px; border-radius: 13px; object-fit: contain; }
.brandtext { display: grid; line-height: 1.15; text-align: left; }
.brandtext b { font-size: 16px; font-weight: 700; letter-spacing: -.02em; }
.brandtext small { font-size: 10.5px; color: var(--cb-faint); letter-spacing: .1em; text-transform: uppercase; }
.navtabs { margin-left: 6px; }
.meta { font-size: 12px; color: var(--cb-faint); white-space: nowrap; }
.mebox { display: inline-grid; place-items: center; }
.headsubl { font-size: 13px; color: var(--cb-faint); }

/* 容量 callout */
.capcall { padding: 18px 22px 16px; margin-bottom: 16px; }
.caphead { display: flex; align-items: center; gap: 8px; font-size: 13px; font-weight: 600; margin-bottom: 16px; }
.capgroup { font-size: 11px; font-weight: 600; padding: 2px 8px; border-radius: 999px; background: rgba(255, 255, 255, .16); }
.caprefresh { display: grid; place-items: center; width: 28px; height: 28px; border-radius: 50%; color: inherit; opacity: .8; transition: background-color .18s, opacity .18s; }
.caprefresh:hover { opacity: 1; background: rgba(255, 255, 255, .16); }
.capsplit { display: grid; grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr) minmax(0, 1fr); align-items: end; gap: 14px; }
.capcell { display: grid; gap: 3px; min-width: 0; }
.capcell span { font-size: 11.5px; opacity: .78; }
.capcell b { font-size: 24px; font-weight: 600; letter-spacing: -.03em; white-space: nowrap; }
.capcell small { font-size: 11.5px; opacity: .72; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.caparrow { font-size: 18px; opacity: .6; padding-bottom: 20px; }
.capmeter { margin-top: 16px; height: 7px; border-radius: 999px; background: rgba(255, 255, 255, .18); overflow: hidden; }
.capmeter i { display: block; height: 100%; border-radius: 999px; background: linear-gradient(90deg, var(--cb-oc-1), var(--cb-oc-2)); transition: width .7s cubic-bezier(.16, 1, .3, 1); }
.capfoot { margin-top: 8px; font-size: 11.5px; opacity: .78; }
.capfoot b { opacity: 1; }

/* KPI */
.kpis { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px; margin-bottom: 16px; }
.kpi { padding: 15px 18px; display: grid; gap: 4px; min-height: 112px; align-content: start; transition: transform .4s cubic-bezier(.22, 1, .36, 1); }
.kpi:hover { transform: translateY(-3px); }
.kpi h2 { font-size: 12.5px; font-weight: 600; }
.bignum { font-size: 25px; font-weight: 600; letter-spacing: -.03em; line-height: 1.15; white-space: nowrap; }
.bignum small { font-size: 14px; font-weight: 600; }
.ksub { font-size: 11.5px; line-height: 1.3; }

/* 表格面板 */
.tablepane { padding: 14px 16px 16px; overflow: hidden; }
.tablehead { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-bottom: 12px; }
.searchwrap { position: relative; display: inline-flex; align-items: center; gap: 8px; padding-left: 12px; border-radius: 13px; background: var(--cb-glass-2); box-shadow: inset 0 0 0 1px var(--cb-line-2); color: var(--cb-faint); }
.searchwrap .cb-input { box-shadow: none; background: transparent; width: 200px; padding-left: 0; }
.searchwrap:focus-within { box-shadow: inset 0 0 0 1.5px var(--cb-text); }
.sel { width: auto; min-width: 150px; }
.checkline { display: inline-flex; align-items: center; gap: 6px; font-size: 12.5px; font-weight: 600; color: var(--cb-muted); }
.batchbar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; padding: 9px 12px; margin-bottom: 12px; border-radius: 14px; background: var(--cb-primary-soft); }
.bcount { font-size: 12.5px; color: var(--cb-primary-ink); }
.gbwrap { display: inline-flex; align-items: center; gap: 5px; font-size: 12px; color: var(--cb-muted); }
.gbwrap .cb-input { width: 70px; height: 30px; }
.tablescroll { overflow-x: auto; border-radius: 14px; }
.tablescroll table { min-width: 1040px; }
.w40 { width: 42px; }
.num { text-align: right; }
.nowrap { white-space: nowrap; }
.detail { max-width: 380px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--cb-faint); font-size: 12px; }
.empty { text-align: center; padding: 26px; color: var(--cb-faint); font-size: 12.5px; }
tr.picked { background: var(--cb-primary-soft); }
.ucell { display: flex; align-items: center; gap: 9px; min-width: 0; }
.utext { display: grid; line-height: 1.25; min-width: 0; }
.utext b { font-size: 12.5px; font-weight: 600; display: inline-flex; align-items: center; gap: 6px; }
.utext small { font-size: 11px; color: var(--cb-faint); }
.self { font-style: normal; font-size: 10px; font-weight: 700; padding: 1px 6px; border-radius: 999px; background: var(--cb-well); color: var(--cb-muted); }
.rolechip { display: inline-block; padding: 3px 9px; border-radius: 999px; font-size: 11.5px; font-weight: 600; background: var(--cb-well); color: var(--cb-muted); white-space: nowrap; }
.rolechip.adm { background: var(--cb-coral); color: #14202a; }
.mchip { padding: 3px 9px; border-radius: 999px; font-size: 11.5px; font-weight: 700; white-space: nowrap; }
.mchip.free { background: var(--cb-well); color: var(--cb-muted); }
.mchip.vip { background: var(--cb-lemon); color: #14202a; }
.mchip.svip { background: var(--cb-mint); color: #14202a; }
.qedit { display: inline-flex; align-items: center; gap: 4px; font-size: 11.5px; color: var(--cb-faint); }
.qedit input { width: 58px; height: 28px; padding: 0 7px; border: 0; border-radius: 9px; background: var(--cb-well); box-shadow: inset 0 0 0 1px var(--cb-line-2); font-size: 12px; font-weight: 600; color: var(--cb-text); }
.qedit input:focus { outline: none; box-shadow: inset 0 0 0 1.5px var(--cb-text); }
.saved { font-style: normal; color: var(--cb-up); font-weight: 700; }
.qinf { display: inline-flex; align-items: center; gap: 4px; font-size: 11.5px; font-weight: 600; color: var(--cb-primary-ink); white-space: nowrap; }
.usecell { min-width: 120px; }
.usecell .cb-meter { margin-bottom: 4px; width: 96px; }
.usecell small { color: var(--cb-faint); }
.statepill { display: inline-flex; align-items: center; gap: 5px; font-size: 11.5px; font-weight: 600; }
.statepill::before { content: ''; width: 7px; height: 7px; border-radius: 50%; background: currentColor; }
.statepill.on { color: var(--cb-up); }
.statepill.off { color: var(--cb-down); }
.rowacts { display: inline-flex; align-items: center; gap: 2px; justify-content: flex-end; }
.iconbtn { display: inline-grid; place-items: center; width: 28px; height: 28px; border-radius: 9px; color: var(--cb-muted); transition: background-color .16s, color .16s; }
.iconbtn:hover:not(:disabled) { background: var(--cb-well); color: var(--cb-text); }
.iconbtn:disabled { opacity: .35; cursor: not-allowed; }
.iconbtn.del:hover:not(:disabled) { background: var(--cb-down-soft); color: var(--cb-down); }
.pager { display: flex; align-items: center; justify-content: center; gap: 10px; padding-top: 14px; font-size: 12px; }
.errline { color: var(--cb-down); font-size: 12.5px; font-weight: 600; margin: 0 0 10px; }
.actchip { display: inline-block; padding: 2px 8px; border-radius: 999px; font-size: 11px; font-weight: 600; background: var(--cb-well); color: var(--cb-muted); white-space: nowrap; }
.actchip.danger { background: var(--cb-down-soft); color: var(--cb-down); }
.actchip.ok { background: var(--cb-up-soft); color: var(--cb-up); }
.actchip.warn { background: var(--cb-warn-soft); color: var(--cb-warn); }

/* 设置 */
.setgrid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; align-items: start; }
.setcard { padding: 18px 20px; display: grid; gap: 4px; }
.sethead { display: flex; align-items: baseline; gap: 10px; margin-bottom: 8px; }
.sethead h2 { font-size: 15px; font-weight: 600; letter-spacing: -.01em; }
.sethead p { font-size: 12px; }
.setrow { display: flex; align-items: center; gap: 14px; padding: 12px 0; border-bottom: 1px solid var(--cb-line); flex-wrap: wrap; }
.setrow:last-of-type { border-bottom: 0; }
.setinfo { flex: 1 1 220px; min-width: 0; display: grid; gap: 2px; }
.setinfo b { font-size: 13px; font-weight: 600; }
.setinfo small { font-size: 11.5px; color: var(--cb-faint); }
.sinput { width: 148px; }
.sinput.wide { width: 240px; }
.unitwrap { display: inline-flex; align-items: center; gap: 6px; font-size: 12px; color: var(--cb-faint); }
.setfoot { display: flex; justify-content: flex-end; padding-top: 12px; }
.cb-switch { position: relative; display: inline-flex; align-items: center; width: 46px; height: 27px; padding: 3px; border-radius: 999px; background: var(--cb-well); box-shadow: inset 0 0 0 1px var(--cb-line-2); transition: background-color .3s, box-shadow .3s; }
.cb-switch i { display: block; width: 21px; height: 21px; border-radius: 50%; background: #fff; box-shadow: 0 1px 3px rgba(0, 0, 0, .2); transition: transform .4s cubic-bezier(.22, 1, .36, 1); }
.cb-switch[aria-checked="true"] { background: var(--cb-pill); box-shadow: none; }
.cb-switch[aria-checked="true"] i { transform: translateX(19px); background: var(--cb-on-pill); }

/* 公告 */
.annheadline { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.emptypane { padding: 30px; text-align: center; font-size: 13px; }
.anncard { display: flex; align-items: flex-start; gap: 12px; padding: 15px 18px; margin-bottom: 10px; border-left: 3px solid var(--cb-primary); }
.anncard.success { border-left-color: var(--cb-up); }
.anncard.warning { border-left-color: var(--cb-warn); }
.anncard.danger { border-left-color: var(--cb-down); }
.anncard.off { opacity: .62; }
.annmark { display: grid; place-items: center; width: 28px; height: 28px; flex: none; border-radius: 9px; background: var(--cb-well); color: var(--cb-primary-ink); }
.annbody { flex: 1; min-width: 0; display: grid; gap: 4px; }
.anntitle { display: flex; align-items: center; gap: 7px; flex-wrap: wrap; }
.anntitle b { font-size: 14px; font-weight: 600; }
.pinb { font-size: 10.5px; font-weight: 700; padding: 1px 7px; border-radius: 999px; background: var(--cb-pill); color: var(--cb-on-pill); }
.offb { font-size: 10.5px; font-weight: 700; padding: 1px 7px; border-radius: 999px; background: var(--cb-well); color: var(--cb-faint); }
.anncontent { font-size: 12.5px; color: var(--cb-muted); margin: 0; white-space: pre-wrap; line-height: 1.55; }
.annmeta { display: flex; gap: 12px; flex-wrap: wrap; font-size: 11px; color: var(--cb-faint); }
.annacts { display: flex; gap: 6px; flex-wrap: wrap; justify-content: flex-end; }

/* 监控 */
.wpscard { padding: 18px 22px; margin-bottom: 16px; }
.wbadge { font-size: 11px; font-weight: 700; padding: 2px 8px; border-radius: 999px; background: rgba(255, 255, 255, .18); }
.wbadge.ok { background: var(--cb-up-soft); color: var(--cb-up); }
.wbadge.bad { background: rgba(255, 120, 100, .22); color: #ffd9d1; }
.capbtn { height: 30px; padding: 0 12px; border-radius: 999px; font-size: 12px; font-weight: 600; background: rgba(255, 255, 255, .14); color: inherit; transition: background-color .18s; }
.capbtn:hover { background: rgba(255, 255, 255, .24); }
.capbtn.solid { background: var(--cb-text); color: var(--cb-ocean); }
.wpsgrid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px; }
.wpsgrid > div { display: grid; gap: 3px; }
.wpsgrid span { font-size: 11.5px; opacity: .74; }
.wpsgrid b { font-size: 13px; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.oktxt { color: var(--cb-up); }
.badtxt { color: #ffb3a1; }
.wwarn { margin-top: 14px; padding: 11px 14px; border-radius: 12px; background: rgba(255, 255, 255, .12); font-size: 12.5px; display: grid; gap: 3px; }
.wwarn p { margin: 0; opacity: .8; font-size: 11.5px; }
.metrics { display: grid; grid-template-columns: repeat(6, minmax(0, 1fr)); gap: 12px; margin-bottom: 16px; }
.metric { padding: 13px 15px; display: grid; gap: 4px; }
.metric span { font-size: 11.5px; color: var(--cb-faint); }
.metric b { font-size: 15px; font-weight: 600; letter-spacing: -.02em; white-space: nowrap; }
.monoval { font-size: 12.5px; font-weight: 600; }
.erro { color: var(--cb-down); max-width: 320px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

/* 弹窗 */
.wide { max-width: 620px; }
.chks { display: flex; gap: 16px; }
.chk { display: inline-flex; align-items: center; gap: 6px; font-size: 12.5px; font-weight: 600; color: var(--cb-muted); }
.lvrow { display: flex; gap: 8px; }
.lvbtn { flex: 1; height: 34px; border-radius: 12px; font-size: 12.5px; font-weight: 700; background: var(--cb-well); color: var(--cb-muted); box-shadow: inset 0 0 0 1px var(--cb-line); transition: background-color .2s, color .2s; }
.lvbtn.on { background: var(--cb-pill); color: var(--cb-on-pill); box-shadow: none; }
.oldname { padding: 9px 12px; border-radius: 12px; background: var(--cb-well); font-size: 12.5px; }
.fade-enter-active, .fade-leave-active { transition: opacity .25s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

@media (max-width: 1279px) {
  .kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .setgrid { grid-template-columns: 1fr; }
  .metrics { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .wpsgrid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .capsplit { grid-template-columns: 1fr 1fr; }
  .caparrow { display: none; }
}
@media (max-width: 1023px) {
  .wrap { padding-left: 0; }
  .navtabs { display: none; }
  .searchwrap .cb-input { width: 140px; }
}
@media (max-width: 640px) {
  .kpis { grid-template-columns: 1fr; }
  .metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .capsplit { grid-template-columns: 1fr; }
}
</style>
