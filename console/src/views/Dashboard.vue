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
    <Dock :active="view === 'recent' ? 'recent' : 'files'" :update="updateInfo" />

    <div class="wrap">
      <header class="cb-topbar">
        <button class="brand" type="button" @click="router.push('/dashboard')">
          <img class="brandmark" src="/logo-mark.png" alt="WPan" />
          <span class="brandtext"><b>WPan</b><small>WPS 云盘图床</small></span>
        </button>

        <PillTabs class="navtabs" :items="navTabs" :model-value="tabKey" @update:model-value="onTab" />

        <div class="grow"></div>

        <span
          v-if="!wps.alive"
          class="livechip bad"
          :title="wps.reason || '云端凭据失效'"
        >
          <i class="cb-ping"></i>
          云端离线
        </span>

        <select v-if="isAdmin && otherUsers.length" class="cb-input usersel" v-model="asUser" @change="switchOwner">
          <option value="">我自己（{{ user?.username }}）</option>
          <option v-for="u in allUsers" :key="u.id" :value="u.username">
            {{ u.displayName || u.username }}（{{ fmtSize(u.usedBytes) }}）
          </option>
        </select>

        <div class="quotachip">
          <svg class="qring" viewBox="0 0 36 36" aria-hidden="true">
            <circle cx="18" cy="18" r="15" fill="none" :stroke="'var(--cb-well)'" stroke-width="4" />
            <circle
              cx="18" cy="18" r="15" fill="none" stroke-width="4" stroke-linecap="round"
              :stroke="ringColor"
              :stroke-dasharray="ringDash" transform="rotate(-90 18 18)"
            />
          </svg>
          <span class="qtext">
            <b>{{ wpsQuota ? fmtSize(wpsQuota.total) : (q.unlimited ? '无限制' : q.percent + '%') }}</b>
            <small v-if="wpsQuota">{{ wpsQuota.label }} · 已用 {{ fmtSize(wpsQuota.used) }}</small>
            <small v-else>{{ fmtSize(q.usedBytes) }}<template v-if="!q.unlimited"> / {{ fmtSize(q.quotaBytes) }}</template></small>
          </span>
        </div>

        <button class="mebox" type="button" title="账号设置" @click="acctOpen = true">
          <img v-if="user?.avatar" class="cb-av-img" :src="user.avatar" alt="头像" />
          <span v-else class="cb-av" :style="{ width: '36px', height: '36px' }">{{ initial }}</span>
        </button>
      </header>

      <main class="cb-main">
        <div class="cb-pagehead">
          <h1 class="risetitle">
            <span v-for="(ch, i) in titleChars" :key="i" class="cb-rise-char"><span :style="{ animationDelay: (i * 0.018) + 's' }">{{ ch }}</span></span>
          </h1>
          <p class="headsubl">{{ subtitle }}</p>
          <div class="grow"></div>
          <div class="headactions">
            <button class="cb-btn cb-btn-sm" type="button" :disabled="loading" @click="refresh">
              <RefreshCw :size="14" :stroke-width="2.4" :class="{ spin: loading }" /><span>刷新</span>
            </button>
            <button class="cb-btn cb-btn-sm" type="button" @click="newFolder">
              <FolderPlus :size="14" :stroke-width="2.4" /><span>新建文件夹</span>
            </button>
            <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" @click="pick">
              <UploadCloud :size="15" :stroke-width="2" /><span>上传文件</span>
            </button>
            <div class="cb-seg viewseg">
              <button type="button" :class="{ on: layout === 'grid' }" aria-label="网格" @click="setLayout('grid')">
                <LayoutGrid :size="14" :stroke-width="2.4" />
              </button>
              <button type="button" :class="{ on: layout === 'list' }" aria-label="列表" @click="setLayout('list')">
                <List :size="14" :stroke-width="2.4" />
              </button>
            </div>
          </div>
        </div>

        <AnnounceBar />

        <section v-if="view === 'recent'" class="kpis">
          <article class="cb-tile cb-sky kpi cb-land" style="animation-delay: .04s">
            <h2>文件</h2>
            <p class="bignum"><Count :value="fileCount" :duration="1200" :delay="160" /></p>
            <p class="ksub">{{ dirCount }} 个文件夹 · {{ view === 'recent' ? '共' : '当前目录' }} {{ totalCount }} 项</p>
            <span class="minibars" aria-hidden="true">
              <i v-for="(v, i) in catMini" :key="'mb' + chartsKey + '-' + i" :style="{ '--h': v + '%', animationDelay: (i * 55) + 'ms' }"></i>
            </span>
          </article>

          <article class="cb-tile cb-mint kpi cb-land" style="animation-delay: .1s">
            <h2>已用容量</h2>
            <p class="bignum">{{ fmtSize(q.usedBytes) }}</p>
            <p class="ksub">{{ q.unlimited ? '无限制配额' : '共 ' + fmtSize(q.quotaBytes) + ' · 剩 ' + fmtSize(Math.max(0, q.quotaBytes - q.usedBytes)) }}</p>
            <span class="miniring" aria-hidden="true">
              <svg viewBox="0 0 44 44">
                <circle cx="22" cy="22" r="17" fill="none" stroke="rgba(20,32,42,.14)" stroke-width="5" />
                <circle cx="22" cy="22" r="17" fill="none" stroke="var(--cb-c3)" stroke-width="5" stroke-linecap="round"
                        :key="'mr' + chartsKey" :style="{ '--d': miniRing + ' 100' }" transform="rotate(-90 22 22)" />
              </svg>
            </span>
          </article>

          <article class="cb-tile cb-lemon kpi cb-land" style="animation-delay: .16s">
            <h2>本月新增</h2>
            <p class="bignum"><Count :value="monthCount" :duration="1100" :delay="220" /></p>
            <p class="ksub">{{ monthSize }} · 最近 30 天 {{ recent30 }} 个</p>
            <span class="minibars thin" aria-hidden="true">
              <i v-for="(v, i) in monthMini" :key="'mn' + chartsKey + '-' + i" :style="{ '--h': v + '%', animationDelay: (i * 65) + 'ms' }"></i>
            </span>
          </article>

          <article class="cb-tile cb-coral kpi cb-land" style="animation-delay: .22s">
            <h2>最大文件</h2>
            <p class="bignum small">{{ biggest ? fmtSize(biggest.size) : '—' }}</p>
            <p class="ksub ell" :title="biggest ? biggest.name : ''">{{ biggest ? biggest.name : '目录里还没有文件' }}</p>
            <span class="eqbars" aria-hidden="true">
              <i v-for="(v, i) in eqMini" :key="'eq' + chartsKey + '-' + i" :style="{ '--h': v + '%', animationDelay: (i * 45) + 'ms' }"></i>
            </span>
          </article>
        </section>

        <section v-if="view === 'recent'" class="cb-grid-12 charts">
          <div class="cb-pane cb-col-8 pane-pad cb-land" style="animation-delay: .24s">
            <header class="pane-head">
              <h2>上传活动</h2>
              <span class="cb-faint">最近 12 个月 · 按文件数</span>
              <div class="grow"></div>
              <span class="pill-note">共 <b>{{ totalCount }}</b> 项</span>
            </header>
            <div class="bars" role="img" :aria-label="'最近 12 个月上传文件数'">
              <div v-for="(m, i) in months" :key="m.key" class="barcol" :title="m.label + '：' + m.count + ' 个 · ' + fmtSize(m.size)">
                <span class="barwrap" :class="{ hollow: !m.count }">
                  <i
                    :key="'bar' + chartsKey + m.key"
                    :style="{ '--h': barH(m) + '%', animationDelay: (i * 38) + 'ms' }"
                    :class="{ mid: m.isCurrent }"
                  ></i>
                </span>
                <span class="btip">{{ m.label }} · {{ m.count }} 个<em>{{ fmtSize(m.size) }}</em></span>
                <em>{{ m.label }}</em>
              </div>
            </div>
            <p class="cb-faint avgline">峰值 {{ peakLabel }} · 合计 {{ fmtSize(months.reduce((s, m) => s + m.size, 0)) }}</p>
          </div>

          <div class="cb-pane cb-col-4 pane-pad cb-land" style="animation-delay: .3s">
            <header class="pane-head"><h2>存储构成</h2></header>
            <div class="donutwrap">
              <div class="donut">
                <svg viewBox="0 0 160 160" role="img" aria-label="按类型的存储构成">
                  <circle cx="80" cy="80" r="62" fill="none" :stroke="'var(--cb-well)'" stroke-width="20" />
                  <circle
                    v-for="(s, i) in donutSegs" :key="'arc' + chartsKey + s.id"
                    cx="80" cy="80" r="62" fill="none" stroke-width="20"
                    :stroke="'var(--cb-c' + ((i % 5) + 1) + ')'"
                    class="arc"
                    :class="{ on: hoverSeg === i, dim: hoverSeg >= 0 && hoverSeg !== i }"
                    :style="{ '--d': Math.max(0, s.len - 1.4) + ' ' + (100 - Math.max(0, s.len - 1.4)) }"
                    :stroke-dashoffset="25 - s.start"
                    stroke-linecap="butt"
                    @mouseenter="hoverSeg = i"
                    @mouseleave="hoverSeg = -1"
                  />
                </svg>
                <div class="donutcenter">
                  <b>{{ fmtSize(donutTotal || q.usedBytes) }}</b>
                  <small>{{ view === 'recent' ? '总计' : '当前目录' }}</small>
                </div>
              </div>
              <ul class="legend">
                <li v-for="(s, i) in donutSegs" :key="s.id" :class="{ on: hoverSeg === i, dim: hoverSeg >= 0 && hoverSeg !== i }" @mouseenter="hoverSeg = i" @mouseleave="hoverSeg = -1">
                  <i :style="{ background: 'var(--cb-c' + ((i % 5) + 1) + ')' }"></i>
                  <span>{{ s.name }}</span>
                  <b>{{ fmtSize(s.value) }}</b>
                  <em>{{ s.pct }}%</em>
                </li>
                <li v-if="!donutSegs.length" class="cb-faint">目录里还没有文件</li>
              </ul>
            </div>
          </div>
        </section>

        <section
          class="cb-pane files cb-land"
          style="animation-delay: .34s"
          @dragenter.prevent="dragging = true"
          @dragover.prevent="dragging = true"
          @dragleave.prevent="onDragLeave"
          @drop.prevent="onDrop"
        >
          <div v-if="uploading" class="progbar"><i :style="{ width: progress + '%' }"></i></div>

          <Transition :name="dirTransition" mode="out-in">
            <div :key="dataKey" class="filebody" :class="{ 'is-loading': loading }">            <header class="files-head">
            <div class="crumbs">
              <button class="cbtn" type="button" @click="go('')">根目录</button>
              <template v-for="(seg, i) in segments" :key="i">
                <span class="sep">/</span>
                <button class="cbtn" type="button" @click="go(segments.slice(0, i + 1).join('/'))">{{ seg }}</button>
              </template>
            </div>
            <div class="grow"></div>
            <div class="cb-seg cats">
              <button v-for="c in CATS" :key="c.id" type="button" :class="{ on: cat === c.id }" @click="cat = c.id">
                {{ c.name }}<em v-if="catCount(c.id)">{{ catCount(c.id) }}</em>
              </button>
            </div>
          </header>

          <section v-if="dirItems.length && cat === 'all'" class="folders" aria-label="文件夹">
            <div
              v-for="(d, i) in dirItems"
              :key="'w-' + d.id"
              class="folderwrap"
              :class="{ over: dropTarget === d.name }"
              @dragover.prevent="selDragOver(d.name)"
              @dragleave="selDragLeave(d.name)"
              @drop.prevent="selDropTo(d.name)"
              @contextmenu.prevent="openCtx($event, d, 'folder')"
            >
            <GlassFolder
              :label="d.name"
              :meta="folderLabel(d)"
              :art="presetForName(d.name)"
              :seed="hashString(d.name) % 997"
              :files="folderFiles[d.name] || []"
              action="more"
              click-action="activate"
              :menu="[
                { id: 'upload', label: '上传到此处' },
                { id: 'rename', label: '重命名' },
                { id: 'delete', label: '删除', danger: true }
              ]"
              :width="276"
              :appear-delay="i * 110"
              :open="openFolder === d.name"
              @update:open="v => toggleFolder(d, v)"
              @activate="go(childPath(d.name))"
              @file-select="p => onFolderPick(d, p)"
              @menu="m => onFolderMenu(d, m)"
            />
            </div>
          </section>
          <p v-if="error" class="errline">{{ error }}</p>
          <p v-if="loading && !items.length" class="cb-faint emptytip">读取中…</p>

          <div v-else-if="!fileItems.length && !dirItems.length" class="emptybox" @click="pick">
            <UploadCloud :size="26" :stroke-width="1.6" />
            <b>把文件拖进来，或点这里选择</b>
            <small>存入云端 · WPan/users/{{ asUser || user?.username }}{{ path ? '/' + path : '' }}</small>
          </div>

          <div v-if="fileItems.length && layout === 'grid'" class="fgrid">
            <article
              v-for="it in gridItems"
              :key="it.id"
              class="fcard"
              :class="{ on: isSel(it) }"
              draggable="true"
              @contextmenu.prevent="openCtx($event, it, 'file')"
              @dragstart="selDragStart(it, $event)"
              @dragend="selDragEnd"
            >
              <button
                class="fpick"
                :class="{ on: isSel(it) }"
                type="button"
                :aria-label="isSel(it) ? '取消选择' : '选择'"
                @click.stop="toggleSelect(it, $event.shiftKey)"
              >
                <Check v-if="isSel(it)" :size="12" :stroke-width="3.4" />
              </button>
              <div class="fcover" :class="{ zoomable: isImage(it.name) }" @click="onCoverClick(it, $event)">
                <template v-if="isImage(it.name)">
                  <img class="fblur" :src="thumb(it.view, 160)" aria-hidden="true" loading="lazy" decoding="async" alt="" />
                  <img class="fmain" :src="thumb(it.view, 560)" referrerpolicy="no-referrer" loading="lazy" decoding="async" alt="" @error="onImgError" />
                </template>
                <div v-else class="fdoc" :class="docTone(it.name)">
                  <component :is="docIcon(it.name)" :size="54" :stroke-width="1.25" />
                </div>
                <span class="ftag">{{ extLabel(it.name) }}</span>
                <div class="fveil">
                  <b :title="it.name">{{ it.name }}</b>
                  <small>{{ fmtSize(it.size) }}<template v-if="it.mtime"> · {{ fmtTime(it.mtime) }}</template></small>
                </div>
              </div>
              <div class="frow">
                <button class="fkey" type="button" aria-label="下载" title="下载" @click="download(it)">
                  <Download :size="15" :stroke-width="2.3" />
                </button>
                <button class="fkey" type="button" aria-label="分享" title="分享页面" @click="shareFile(it)">
                  <Share2 :size="15" :stroke-width="2.3" />
                </button>
                <button class="fkey" type="button" aria-label="复制直链" title="复制直链" @click="copyWps(it)">
                  <Link2 :size="15" :stroke-width="2.3" />
                </button>
                <button class="fkey" type="button" aria-label="重命名" title="重命名" @click="openRename(it)">
                  <Pencil :size="15" :stroke-width="2.3" />
                </button>
                <span class="grow"></span>
                <button class="fkey danger" type="button" aria-label="删除" title="删除" @click="del(it)">
                  <Trash2 :size="15" :stroke-width="2.3" />
                </button>
              </div>
            </article>
          </div>

          <div v-if="layout === 'grid' && hasMore" ref="sentinel" class="gmore" @click="renderLimit += 16">
            <span>还有 {{ fileItems.length - renderLimit }} 个文件</span>
            <b>继续向下滚动，或点这里加载</b>
          </div>
          <div v-if="fileItems.length && layout === 'list'" class="flist cb-row-hover">
            <table class="cb-table">
              <thead>
                <tr><th>名称</th><th>大小</th><th>修改时间</th><th class="num">操作</th></tr>
              </thead>
              <tbody>
                <tr v-for="it in fileItems" :key="it.id" @contextmenu.prevent="openCtx($event, it, it.dir ? 'folder' : 'file')">
                  <td>
                    <div class="lname" @click="it.dir ? go(it.path) : null">
                      <span class="lthumb" :class="{ fold: it.dir }">
                        <Folder v-if="it.dir" :size="16" :stroke-width="1.8" />
                        <component v-else-if="!isImage(it.name)" :is="docIcon(it.name)" :size="16" :stroke-width="1.9" :class="docTone(it.name)" />
                        <img v-else :src="thumb(it.view, 120)" referrerpolicy="no-referrer" loading="lazy" decoding="async" alt="" />
                      </span>
                      <b :title="it.name">{{ it.name }}</b>
                    </div>
                  </td>
                  <td class="mono">{{ it.dir ? '—' : fmtSize(it.size) }}</td>
                  <td class="mono">{{ it.mtime ? fmtTime(it.mtime) : '—' }}</td>
                  <td class="num">
                    <span class="rowacts">
                      <button v-if="it.dir" class="cb-btn cb-btn-sm cb-btn-ghost" type="button" @click="go(it.path)">打开</button>
                      <template v-else>
                        <button class="iconbtn" type="button" title="下载" @click="download(it)"><Download :size="14" :stroke-width="2.4" /></button>
                        <button class="iconbtn" type="button" title="分享页面" @click="shareFile(it)"><Share2 :size="14" :stroke-width="2.4" /></button>
                        <button class="iconbtn" type="button" title="复制直链" @click="copyWps(it)"><Link2 :size="14" :stroke-width="2.4" /></button>
                        <button class="iconbtn" type="button" title="重命名" @click="openRename(it)"><Pencil :size="14" :stroke-width="2.4" /></button>
                      </template>
                      <button class="iconbtn del" type="button" title="删除" @click="del(it)"><Trash2 :size="14" :stroke-width="2.4" /></button>
                    </span>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

            </div>
          </Transition>

          <transition name="fade">
            <div v-if="dragging" class="dragveil">
              <UploadCloud :size="26" :stroke-width="1.6" />
              <b>松手即上传到「{{ path || '根目录' }}」</b>
            </div>
          </transition>
        </section>
      </main>

      <footer class="sysfoot">
        <div class="sfawards">
          <span class="award"><Zap :size="13" :stroke-width="2.4" />单 jar 部署</span>
          <span class="award"><Cloud :size="13" :stroke-width="2.4" />WPS 云盘存储</span>
          <span class="award"><ShieldCheck :size="13" :stroke-width="2.4" />数据自己拿</span>
          <span class="award"><Scale :size="13" :stroke-width="2.4" />非商业协议</span>
        </div>
        <p class="sfnote">
          <img class="sfmark" src="/logo-mark.png" alt="" />
          <span>WPan · 把 WPS 云空间变成你的图床</span>
          <a href="https://github.com/losany/wpan" target="_blank" rel="noopener">GitHub</a>
        </p>
      </footer>
    </div>

    <input type="file" ref="fi" multiple hidden @change="onPick" />

    <teleport to="body">
      <transition name="sheet">
        <div v-if="renameOpen">
          <div class="cb-scrim" @click="renameOpen = false"></div>
          <div class="cb-sheet">
            <div class="cb-sheet-head">
              <h2>重命名</h2>
              <div class="grow"></div>
              <button class="iconbtn" type="button" @click="renameOpen = false"><X :size="16" :stroke-width="2.4" /></button>
            </div>
            <div class="cb-sheet-body">
              <label class="cb-field"><span>当前名称</span><div class="oldname mono">{{ renameTarget && renameTarget.name }}</div></label>
              <label class="cb-field"><span>新名称</span><input class="cb-input" v-model.trim="newName" @keyup.enter="doRename" placeholder="输入新文件名" /></label>
              <p class="cb-note">云端无重命名接口，重命名等价于「下载 → 重传 → 删除旧文件」，大文件需要几秒。</p>
            </div>
            <div class="cb-sheet-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="renameOpen = false">取消</button>
              <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" :disabled="!newName || !renameTarget || newName === renameTarget.name || renaming" @click="doRename">
                {{ renaming ? '处理中…' : '确定' }}
              </button>
            </div>
          </div>
        </div>
      </transition>
    </teleport>

    <ImageViewer
      :open="viewer.open"
      :items="viewerItems"
      :index="viewer.index"
      @close="viewer.open = false"
      @update:index="viewer.index = $event"
      @copy-link="copyWps"
      @share="shareFile"
    />

    <ContextMenu
      :open="ctx.open"
      :x="ctx.x"
      :y="ctx.y"
      :items="ctx.items"
      @pick="onCtxPick"
      @close="ctx.open = false"
    />

    <teleport to="body">
      <transition name="fade">
        <div v-if="mkOpen" class="cb-modal" @click.self="mkOpen = false">
          <div class="cb-modal-box">
            <h3><FolderPlus :size="18" :stroke-width="2.2" />新建文件夹</h3>
            <p class="cb-note">将在「{{ path || '根目录' }}」下创建</p>
            <label class="cb-field">
              <span>文件夹名称</span>
              <input
                ref="mkInput"
                v-model="mkName"
                class="cb-input"
                placeholder="例如：项目资料"
                maxlength="60"
                autocomplete="off"
                autofocus
                @keydown.enter.prevent="createFolder"
                @keydown.esc.prevent="mkOpen = false"
              />
            </label>
            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="mkOpen = false">取消</button>
              <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" :disabled="!mkName.trim() || mkBusy" @click="createFolder">
                {{ mkBusy ? '创建中…' : '创建' }}
              </button>
            </div>
          </div>
        </div>
      </transition>

      <transition name="fade">
        <div v-if="delTarget" class="cb-modal" @click.self="delTarget = null">
          <div class="cb-modal-box">
            <h3><Trash2 :size="18" :stroke-width="2.2" />删除{{ delTarget.dir ? '文件夹' : '文件' }}</h3>
            <p class="cb-note">
              确定要删除「<b>{{ delTarget.name }}</b>」吗？<template v-if="!delTarget.dir">（{{ fmtSize(delTarget.size) }}）</template><br />
              删除后无法从WPan恢复。
            </p>
            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="delTarget = null">取消</button>
              <button class="cb-btn cb-btn-sm cb-btn-danger" type="button" :disabled="delBusy" @click="doDelete">
                {{ delBusy ? '删除中…' : '删除' }}
              </button>
            </div>
          </div>
        </div>
      </transition>

      <transition name="fade">
        <div v-if="acctOpen" class="cb-modal" @click.self="closeAcct">
          <div class="cb-modal-box">
            <h3><ShieldCheck :size="18" :stroke-width="2.2" />账号设置</h3>

            <div class="avrow">
              <button class="avbox" type="button" :disabled="avBusy" @click="pickAvatar">
                <img v-if="user?.avatar" :src="user.avatar" alt="头像预览" />
                <span v-else class="avph">{{ initial }}</span>
                <i class="avedit">{{ avBusy ? '上传中…' : '更换' }}</i>
              </button>
              <div class="avmeta">
                <b>头像</b>
                <p class="cb-faint">点左边的方块选图，自动裁成正方形，最大 2 MB</p>
                <button v-if="user?.avatar" class="cb-btn cb-btn-sm" type="button" @click="doRemoveAvatar">
                  移除头像
                </button>
              </div>
              <input ref="avInput" type="file" accept="image/png,image/jpeg,image/webp" hidden @change="onAvatarPick" />
            </div>
            <p v-if="avErr" class="errline">{{ avErr }}</p>

            <p class="cb-note">
              当前账号 <b>{{ user?.username }}</b>
              <span v-if="isAdmin"> · 管理员</span>
              <br />
              <sub class="cb-faint">用户名不可修改（云盘目录 users/{{ user?.username }} 与它绑定）</sub>
            </p>

            <label class="cb-field"><span>原密码</span>
              <input class="cb-input" type="password" v-model="pwd.old" autocomplete="current-password" placeholder="当前密码" />
            </label>
            <label class="cb-field"><span>新密码</span>
              <input class="cb-input" type="password" v-model="pwd.next" autocomplete="new-password" placeholder="至少 6 位" />
            </label>
            <label class="cb-field"><span>确认新密码</span>
              <input class="cb-input" type="password" v-model="pwd.again" autocomplete="new-password" placeholder="再输一次" />
            </label>

            <p v-if="pwdErr" class="errline">{{ pwdErr }}</p>

            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="closeAcct">取消</button>
              <button
                class="cb-btn cb-btn-sm cb-btn-ink"
                type="button"
                :disabled="pwdBusy || !pwd.old || pwd.next.length < 6"
                @click="doChangePwd"
              >{{ pwdBusy ? '保存中…' : '保存' }}</button>
            </div>
          </div>
        </div>
      </transition>

      <transition name="fade">
        <div v-if="moveOpen" class="cb-modal" @click.self="moveOpen = false">
          <div class="cb-modal-box">
            <h3><FolderInput :size="18" :stroke-width="2.2" />移动到文件夹</h3>
            <p class="cb-note">{{ selCount }} 项 → 选择一个目标</p>
            <div class="movetargets">
              <button
                v-for="t in moveTargets"
                :key="'mt-' + t.path"
                class="cb-btn cb-btn-sm movetarget"
                type="button"
                :disabled="batchBusy"
                @click="doMoveTo(t.path)"
              >
                <Folder :size="15" :stroke-width="2.2" />
                <span>{{ t.name }}</span>
              </button>
              <p v-if="!moveTargets.length" class="cb-faint">这里没有可选的文件夹。先建一个，或在文件夹里拖到目标上。</p>
            </div>
            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="moveOpen = false">取消</button>
            </div>
          </div>
        </div>
      </transition>

      <transition name="fade">
        <div v-if="batchDelOpen" class="cb-modal" @click.self="batchDelOpen = false">
          <div class="cb-modal-box">
            <h3><Trash2 :size="18" :stroke-width="2.2" />删除 {{ selCount }} 项</h3>
            <p class="cb-note">删除后从 WPan 回收站可恢复（保留 90 天）。</p>
            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="batchDelOpen = false">取消</button>
              <button class="cb-btn cb-btn-sm cb-btn-danger" type="button" :disabled="batchBusy" @click="batchDelete">
                {{ batchBusy ? '删除中…' : '删除' }}
              </button>
            </div>
          </div>
        </div>
      </transition>
      <transition name="fade">
        <div v-if="linkOpen" class="cb-modal" @click.self="linkOpen = false">
          <div class="cb-modal-box">
            <h3><Link2 :size="18" :stroke-width="2.2" />直链</h3>
            <p class="cb-note">浏览器没有授予剪贴板权限。点下面的输入框（已全选），按 Ctrl+C 复制。</p>
            <input class="cb-input mono" :value="linkValue" readonly @focus="$event.target.select()" />
            <div class="cb-modal-foot">
              <button class="cb-btn cb-btn-sm" type="button" @click="linkOpen = false">关闭</button>
              <button class="cb-btn cb-btn-sm cb-btn-ink" type="button" @click="copyText(linkValue).then(v => { if (v) { linkOpen = false; say('已复制') } })">再试一次</button>
            </div>
          </div>
        </div>
      </transition>
    </teleport>

    <transition name="fade">
      <div v-if="selCount" class="selbar">
        <b>已选 {{ selCount }} 项</b>
        <button class="cb-btn cb-btn-sm" type="button" @click="selectAll">全选</button>
        <button class="cb-btn cb-btn-sm" type="button" :disabled="batchBusy" @click="openMove">
          <FolderInput :size="14" :stroke-width="2.2" /><span>移动到…</span>
        </button>
        <button class="cb-btn cb-btn-sm" type="button" @click="batchDownload">
          <Download :size="14" :stroke-width="2.2" /><span>下载</span>
        </button>
        <button class="cb-btn cb-btn-sm cb-btn-danger" type="button" @click="batchDelOpen = true">
          <Trash2 :size="14" :stroke-width="2.2" /><span>删除</span>
        </button>
        <button class="cb-btn cb-btn-sm" type="button" @click="clearSel">取消</button>
      </div>
    </transition>
    <div class="cb-toast-wrap"><div v-if="toast" class="cb-toast"><i><Check :size="14" :stroke-width="3" /></i>{{ toast }}</div></div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { api, getUser, fmtSize } from '../api'
import Dock from '../components/Dock.vue'
import PillTabs from '../components/PillTabs.vue'
import Count from '../components/Count.vue'
import AnnounceBar from '../components/AnnounceBar.vue'
import GlassFolder from '../components/glass/GlassFolder.vue'
import ImageViewer from '../components/ImageViewer.vue'
import ContextMenu from '../components/ContextMenu.vue'
import ArtCanvas from '../components/glass/ArtCanvas.vue'
import { presetForName, hashString } from '../components/glass/art'
import {
  RefreshCw, FolderPlus, Upload, UploadCloud, Trash2, Link2, X, Download, Pencil, Share2,
  File, FileText, FileSpreadsheet, FileArchive, FileAudio, FileVideo, FileCode, Presentation,
  FolderInput, Eye, FolderOpen, ShieldCheck,
  LayoutGrid, List, Folder, Check,
  Zap, Cloud, Scale
} from 'lucide-vue-next'

const router = useRouter()
const route = useRoute()
const user = ref(getUser())
const isAdmin = computed(() => String(user.value?.role || '').toUpperCase() === 'ADMIN')
const initial = computed(() => String(user.value?.displayName || user.value?.username || '?').charAt(0).toUpperCase())

const updateInfo = ref(null)

// 启动后延迟查一次版本，失败就算了（国内访问 api.github.com 经常超时）
onMounted(() => {
  setTimeout(async () => {
    try { updateInfo.value = await api.checkVersion() } catch (e) { /* 静默 */ }
  }, 3000)
})

const view = ref(String(route.query.view || ''))
const asUser = ref(String(route.query.as || ''))
const tabKey = computed(() => (view.value === 'recent' ? 'recent' : 'files'))
const navTabs = [
  { id: 'files', label: '我的文件' },
  { id: 'recent', label: '最近上传' }
]
function onTab(id) {
  if (id === 'recent') router.push({ path: '/dashboard', query: { view: 'recent', ...(asUser.value ? { as: asUser.value } : {}) } })
  else router.push({ path: '/dashboard', query: asUser.value ? { as: asUser.value } : {} })
}
watch(() => route.query, (q) => {
  const nextView = String(q.view || '')
  const nextAs = String(q.as || '')
  let need = false
  if (nextView !== view.value) { view.value = nextView; need = true }
  if (nextAs !== asUser.value) { asUser.value = nextAs; path.value = ''; need = true }
  if (need) load()
})

const titleText = computed(() => (view.value === 'recent' ? '最近上传' : (asUser.value ? '浏览 ' + asUser.value : '我的文件')))
const titleChars = computed(() => [...titleText.value].map(c => (c === ' ' ? '\u00A0' : c)))
const subtitle = computed(() => view.value === 'recent'
  ? '按修改时间排序的最新文件'
  : (asUser.value ? '以管理员视角浏览其他用户的空间' : '云端直连 · 上传、预览、直链'))

function itemDir(it) {
  if (view.value === 'recent') return it.parent || ''
  return path.value || ''
}
const selKey = (it) => it.path || it.name

/* 分类 */
const CATS = [
  { id: 'all', name: '全部', ext: [] },
  { id: 'image', name: '图片', ext: ['jpg', 'jpeg', 'png', 'gif', 'webp', 'bmp', 'svg', 'ico', 'avif', 'heic', 'tiff'] },
  { id: 'doc', name: '文档', ext: ['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt', 'md', 'csv', 'rtf', 'odt', 'ods', 'odp', 'epub'] },
  { id: 'video', name: '视频', ext: ['mp4', 'mov', 'avi', 'mkv', 'webm', 'flv', 'wmv', 'm4v', 'mpeg', 'mpg', 'ts'] },
  { id: 'audio', name: '音频', ext: ['mp3', 'wav', 'flac', 'aac', 'ogg', 'm4a', 'wma', 'opus', 'aiff'] },
  { id: 'zip', name: '压缩包', ext: ['zip', 'rar', '7z', 'tar', 'gz', 'bz2', 'xz', 'tgz', 'iso'] },
  { id: 'other', name: '其他', ext: [] }
]
const cat = ref('all')

function extOf(name) {
  const i = String(name || '').lastIndexOf('.')
  return i > 0 ? String(name).substring(i + 1).toLowerCase() : ''
}
const IMG_EXT = ['jpg', 'jpeg', 'png', 'gif', 'webp', 'bmp', 'svg', 'ico', 'avif', 'heic', 'tiff']
// 可在线编辑的文档类型（与后端 OfficeController.EDITABLE 保持一致）
const OFFICE_EXT = ['doc', 'docx', 'odt', 'rtf', 'txt', 'xls', 'xlsx', 'ods', 'csv', 'ppt', 'pptx', 'odp']
function isImage(name) { return IMG_EXT.includes(extOf(name)) }
function isOffice(name) { return OFFICE_EXT.includes(extOf(name)) }
/** 跳到在线编辑页：把当前目录和文件名透传过去 */
function openOffice(it) {
  router.push({ path: '/office', query: { path: itemDir(it), name: it.name } })
}
function extLabel(name) {
  const e = extOf(name)
  return e ? e.toUpperCase().slice(0, 4) : 'FILE'
}
function onDragLeave(e) {
  if (!e.relatedTarget || !e.currentTarget.contains(e.relatedTarget)) dragging.value = false
}
function inCat(it, id) {
  if (id === 'all') return true
  if (it.dir) return false
  const e = extOf(it.name)
  if (id === 'other') return !CATS.some(c => c.ext.length && c.ext.includes(e))
  const c = CATS.find(x => x.id === id)
  return !!c && c.ext.includes(e)
}
function catCount(id) {
  if (view.value === 'recent' && recentStats.value) {
    const st = recentStats.value
    if (id === 'all') return st.fileCount || 0
    return (st.catCounts && st.catCounts[id]) || 0
  }
  return items.value.filter(it => inCat(it, id)).length
}

const shown = computed(() => {
  if (cat.value === 'all') return items.value
  const dirs = items.value.filter(it => it.dir)
  return [...dirs, ...items.value.filter(it => inCat(it, cat.value))]
})

/* 状态 */
const renameOpen = ref(false)
const renameTarget = ref(null)
const newName = ref('')
const renaming = ref(false)
const layout = ref(localStorage.getItem('wpan_layout') || 'grid')
const allUsers = ref([])
/* 只有存在「其他用户」时才显示右上角的用户切换下拉 */
const otherUsers = computed(() => allUsers.value.filter((u) => String(u.username) !== String(user.value?.username || '')))
const items = ref([])
const q = reactive({ quotaBytes: 0, usedBytes: 0, freeBytes: 0, percent: 0, unlimited: false })
const recentStats = ref(null)
const wpsCap = ref(null)
const wpsQuota = computed(() => {
  const cap = wpsCap.value
  if (!isAdmin.value || asUser.value || !cap) return null
  const o = cap.org
  if (o && o.spaceTotal) return { total: o.spaceTotal, used: o.spaceUsed || 0, label: o.category === 'education' ? '学校空间' : '企业空间' }
  const p = cap.personal
  if (p && p.total) return { total: p.total, used: p.used || 0, label: '个人空间' }
  return null
})
const ringPct = computed(() => wpsQuota.value ? Math.min(100, (wpsQuota.value.used || 0) * 100 / wpsQuota.value.total) : (q.unlimited ? 0 : Math.max(0, Math.min(100, q.percent || 0))))
const ringColor = computed(() => ringPct.value > 90 ? 'var(--cb-down)' : 'var(--cb-primary)')
const wps = reactive({ alive: true, reason: '' })
const path = ref('')
const folderTarget = ref('')
const linkOpen = ref(false)
const linkValue = ref('')
const loading = ref(false)
const uploading = ref(false)
const progress = ref(0)
const dragging = ref(false)
const error = ref('')
const toast = ref('')
const fi = ref(null)

const segments = computed(() => (path.value ? path.value.split('/').filter(Boolean) : []))
const isRecent = computed(() => view.value === 'recent' && !!recentStats.value)
const totalCount = computed(() => isRecent.value
  ? (recentStats.value.fileCount || 0)
  : items.value.length)
const fileCount = computed(() => isRecent.value ? (recentStats.value.fileCount || 0) : items.value.filter(i => !i.dir).length)
const dirCount = computed(() => isRecent.value ? (recentStats.value.dirCount || 0) : items.value.filter(i => i.dir).length)
const biggest = computed(() => {
  if (isRecent.value) return recentStats.value.biggest || null
  const files = items.value.filter(i => !i.dir)
  if (!files.length) return null
  return files.reduce((a, b) => ((b.size || 0) > (a.size || 0) ? b : a), files[0])
})
const ringDash = computed(() => {
  const p = ringPct.value
  return (p * 0.94).toFixed(1) + ' ' + (94 - p * 0.94).toFixed(1)
})
const miniRing = computed(() => {
  const p = Math.max(0, Math.min(100, q.percent || 0))
  return (p * 0.94).toFixed(1)
})

const monthStart = computed(() => {
  const d = new Date()
  return new Date(d.getFullYear(), d.getMonth(), 1).getTime() / 1000
})
const monthItems = computed(() => items.value.filter(i => !i.dir && i.mtime >= monthStart.value))
const monthCount = computed(() => isRecent.value ? (recentStats.value.monthCount || 0) : monthItems.value.length)
const monthSize = computed(() => isRecent.value
  ? fmtSize(recentStats.value.monthSize || 0)
  : fmtSize(monthItems.value.reduce((s, i) => s + (i.size || 0), 0)))
const recent30 = computed(() => {
  if (isRecent.value) return recentStats.value.recent30 || 0
  const cut = Date.now() / 1000 - 30 * 86400
  return items.value.filter(i => !i.dir && i.mtime >= cut).length
})

/* KPI 迷你图 */
const catMini = computed(() => {
  const counts = CATS.filter(c => c.id !== 'all').map(c => catCount(c.id))
  const sum = counts.reduce((a, b) => a + b, 0)
  if (!sum) return [34, 56, 42, 68, 50, 78]
  const max = Math.max(1, ...counts)
  const top = counts.slice(0, 6).map(v => Math.max(34, Math.round(Math.sqrt(v / max) * 100)))
  while (top.length < 6) top.push(20)
  return top
})
const monthMini = computed(() => {
  const vals = months.value.map(m => m.count)
  const sum = vals.reduce((a, b) => a + b, 0)
  if (!sum) return [26, 44, 34, 58, 42, 70]
  const max = Math.max(1, ...vals)
  const tail = vals.slice(-6).map(v => Math.max(32, Math.round(Math.sqrt(v / max) * 100)))
  while (tail.length < 6) tail.unshift(18)
  return tail
})
const eqMini = computed(() => {
  const files = items.value.filter(i => !i.dir).map(i => i.size || 0).sort((a, b) => b - a).slice(0, 9)
  const max = Math.max(1, ...files)
  const out = files.map(v => Math.max(30, Math.round(Math.sqrt(v / max) * 100)))
  const deco = [38, 62, 48, 74, 54, 82, 64, 90, 70]
  while (out.length < 9) out.push(deco[out.length])
  return out
})

/* 月份柱状 */
const months = computed(() => {
  const now = new Date()
  const arr = []
  for (let i = 11; i >= 0; i--) {
    const d = new Date(now.getFullYear(), now.getMonth() - i, 1)
    arr.push({ key: d.getFullYear() + '-' + (d.getMonth() + 1), label: (d.getMonth() + 1) + '月', count: 0, size: 0, isCurrent: i === 0 })
  }
  const idx = {}
  arr.forEach((m, i) => { idx[m.key] = i })
  if (isRecent.value && recentStats.value.months) {
    const mm = recentStats.value.months
    arr.forEach(it => {
      const v = mm[it.key]
      if (v) { it.count = v.count || 0; it.size = v.size || 0 }
    })
    return arr
  }
  items.value.forEach(it => {
    if (!it.mtime) return
    const d = new Date(it.mtime * 1000)
    const k = d.getFullYear() + '-' + (d.getMonth() + 1)
    if (k in idx) {
      arr[idx[k]].count += 1
      arr[idx[k]].size += it.size || 0
    }
  })
  return arr
})
const peak = computed(() => months.value.reduce((a, b) => (b.count > a.count ? b : a), months.value[0] || { count: 0, label: '-' }))
const peakLabel = computed(() => (peak.value.count ? peak.value.label + ' · ' + peak.value.count + ' 个' : '暂无数据'))
function barH(m) {
  const max = Math.max(1, ...months.value.map(x => x.count))
  return Math.max(m.count ? 8 : 2, Math.round((m.count / max) * 100))
}

/* 存储构成 */
const donutSegs = computed(() => {
  if (isRecent.value && recentStats.value.types) {
    const t = recentStats.value.types
    const list = CATS.filter(c => c.id !== 'all').map(c => ({ id: c.id, name: c.name, value: t[c.id] || 0 })).filter(x => x.value > 0)
    const total = list.reduce((s, x) => s + x.value, 0) || 1
    let acc = 0
    return list.map(x => {
      const len = (x.value / total) * 100
      const seg = { ...x, len, start: acc, pct: Math.round(len) }
      acc += len
      return seg
    })
  }
  const agg = {}
  items.value.filter(i => !i.dir && i.size).forEach(i => {
    const id = CATS.find(c => c.id !== 'all' && c.id !== 'other' && c.ext.includes(extOf(i.name)))?.id || 'other'
    agg[id] = (agg[id] || 0) + i.size
  })
  const list = CATS.filter(c => c.id !== 'all' && agg[c.id]).map(c => ({ id: c.id, name: c.name, value: agg[c.id] }))
  const total = list.reduce((s, x) => s + x.value, 0) || 1
  let acc = 0
  return list.map(s => {
    const len = (s.value / total) * 100
    const seg = { ...s, len, start: acc, pct: Math.round(len) }
    acc += len
    return seg
  })
})

const donutTotal = computed(() => isRecent.value ? (recentStats.value.totalSize || 0) : donutSegs.value.reduce((s, x) => s + x.value, 0))

/* ── 玻璃文件夹 ────────────────────────────────────────────── */
const openFolder = ref('')
const folderFiles = reactive({})
const folderBusy = reactive({})
const dirItems = computed(() => shown.value.filter(i => i.dir))
const fileItems = computed(() => shown.value.filter(i => !i.dir))

function childPath(name) { return path.value ? path.value + '/' + name : name }

function folderLabel(item) {
  const list = folderFiles[item.name]
  if (list) return list.length + ' 项'
  return folderBusy[item.name] ? '读取中…' : '点击展开'
}

async function loadFolderFiles(item) {
  folderBusy[item.name] = true
  try {
    const r = await api.list(childPath(item.name), asUser.value || undefined)
    folderFiles[item.name] = (r.items || []).map(x => ({
      name: x.name,
      meta: x.dir ? '文件夹' : fmtSize(x.size),
      image: (!x.dir && isImage(x.name)) ? thumb(x.view, 480) : '',
      art: x.dir ? presetForName(x.name) : undefined,
      dir: !!x.dir,
      full: x
    }))
  } catch (e) {
    folderFiles[item.name] = []
    error.value = e.message
  } finally {
    folderBusy[item.name] = false
  }
}

function toggleFolder(item, next) {
  if (next) {
    openFolder.value = item.name
    if (!folderFiles[item.name]) loadFolderFiles(item)
  } else if (openFolder.value === item.name) {
    openFolder.value = ''
  }
}
function onFolderMenu(item, choice) {
  if (choice.id === 'upload') uploadTo(item)
  else if (choice.id === 'rename') openRename(item)
  else if (choice.id === 'delete') del(item)
}
function onFolderPick(item, payload) {
  const f = payload.file
  if (!f) return
  if (f.dir) go(childPath(f.name))
  else if (f.full) download(f.full)
}
watch(dirItems, (list) => {
  list.forEach((d) => { if (!folderFiles[d.name] && !folderBusy[d.name]) loadFolderFiles(d) })
}, { immediate: true })

function uploadTo(item) {
  folderTarget.value = item.path
  fi.value && fi.value.click()
}
/* 交互 */
function say(msg) {
  toast.value = msg
  setTimeout(() => { if (toast.value === msg) toast.value = '' }, 2200)
}
async function load(silent) {
  if (!silent) loading.value = true
  if (!silent) error.value = ''
  try {
    let r
    if (view.value === 'recent') {
      r = await api.recent(30, asUser.value || undefined)
      items.value = r.items || []
      recentStats.value = r.stats || null
    } else {
      r = await api.list(path.value, asUser.value || undefined)
      items.value = r.items || []
      recentStats.value = null
    }
    if (r.quota) Object.assign(q, r.quota)
    return true
  } catch (e) {
    if (!silent) error.value = e.message
    return false
  } finally {
    if (!silent) {
      loading.value = false
      dataKey.value = path.value + '|' + view.value + '|' + (++loadTick)
    }
  }
}
async function loadWps() {
  try { Object.assign(wps, await api.wpsStatus()) } catch (e) { /* 忽略 */ }
}
function refresh() { load(); loadWps() }
function switchOwner() { path.value = ''; load() }
async function loadUsers() {
  if (!isAdmin.value) return
  try {
    const r = await api.adminUsers('', 0, 200)
    allUsers.value = r.items || []
  } catch (e) { /* 忽略 */ }
}
async function loadWpsCap() {
  if (!isAdmin.value) return
  try { wpsCap.value = await api.adminCapacity() } catch (e) { /* 忽略 */ }
}
const navDir = ref('fwd')
const chartsKey = ref(0)
const hoverSeg = ref(-1)

function playCharts() {
  chartsKey.value += 1
}
const dirTransition = computed(() => 'dir-' + navDir.value)
const dataKey = ref('')
let loadTick = 0

function go(p) {
  const next = p || ''
  const from = path.value ? path.value.split('/').filter(Boolean).length : 0
  const to = next ? next.split('/').filter(Boolean).length : 0
  navDir.value = to >= from ? 'fwd' : 'back'
  path.value = next
  load()
}
function pick() { fi.value && fi.value.click() }
function onPick(e) { const f = Array.from(e.target.files || []); e.target.value = ''; uploadAll(f) }
function onDrop(e) { dragging.value = false; folderTarget.value = ''; uploadAll(Array.from(e.dataTransfer.files || [])) }

async function uploadAll(files) {
  if (!files.length) return
  uploading.value = true
  progress.value = 0
  error.value = ''
  let ok = 0
  for (let i = 0; i < files.length; i++) {
    try {
      const r = await api.upload(folderTarget.value || path.value, files[i], asUser.value || undefined)
      if (r.quota) Object.assign(q, r.quota)
      ok++
    } catch (e) {
      error.value = files[i].name + ': ' + e.message
    }
    progress.value = Math.round(((i + 1) / files.length) * 100)
  }
  uploading.value = false
  say(ok + ' 个文件上传成功')
  await load()
}

const mkOpen = ref(false)
const mkName = ref('')
const mkBusy = ref(false)
const mkInput = ref(null)

function newFolder() {
  mkName.value = ''
  mkOpen.value = true
  /* 弹窗在 teleport + transition 里，等元素真正挂上再聚焦 */
  const focusIt = (n = 0) => {
    const el = document.querySelector('.cb-modal input')
    if (el) {
      el.focus()
      if (el.select) el.select()
      return
    }
    if (n < 12) setTimeout(() => focusIt(n + 1), 40)
  }
  setTimeout(focusIt, 30)
}

async function createFolder() {
  const name = mkName.value.trim()
  if (!name || mkBusy.value) return
  mkBusy.value = true
  try {
    await api.mkdir(path.value, name, asUser.value || undefined)
    mkOpen.value = false
    say('已创建文件夹「' + name + '」')
    load()
  } catch (e) {
    error.value = e.message
    say('创建失败：' + e.message)
  } finally {
    mkBusy.value = false
  }
}
const delTarget = ref(null)
const delBusy = ref(false)

function del(it) {
  delTarget.value = it
}

async function doDelete() {
  const it = delTarget.value
  if (!it || delBusy.value) return
  delBusy.value = true
  try {
    const r = await api.remove(itemDir(it), it.name, asUser.value || undefined)
    if (r.quota) Object.assign(q, r.quota)
    delTarget.value = null
    say('已删除「' + it.name + '」')
    load()
  } catch (e) {
    error.value = e.message
    say('删除失败：' + e.message)
  } finally {
    delBusy.value = false
  }
}

/* 给 /view 链接加宽度参数，让服务端返回缩略图（列表快很多） */
function thumb(url, w) {
  if (!url) return url
  return url + (url.includes('?') ? '&' : '?') + 'w=' + w
}
/* 缩略图失败：重试一次（带时间戳绕缓存），仍失败就压暗占位 */
function onImgError(e) {
  const el = e.target
  if (!el || el.dataset.retried) {
    if (el) el.classList.add('img-broken')
    return
  }
  el.dataset.retried = '1'
  const base = String(el.getAttribute('src') || '').split('&r=')[0]
  setTimeout(() => { el.src = base + '&r=' + Date.now() }, 350)
}
/* 复制文本：优先 Clipboard API，非安全上下文/被拒时回退到 execCommand */
async function copyText(text) {
  try {
    if (navigator.clipboard && window.isSecureContext) {
      await navigator.clipboard.writeText(text)
      return true
    }
  } catch { /* 落到回退方案 */ }
  try {
    const ta = document.createElement('textarea')
    ta.value = text
    ta.setAttribute('readonly', '')
    ta.style.cssText = 'position:fixed;left:-9999px;top:0;opacity:0'
    document.body.appendChild(ta)
    ta.select()
    ta.setSelectionRange(0, text.length)
    const ok = document.execCommand('copy')
    document.body.removeChild(ta)
    return ok
  } catch { return false }
}

/* ---------- 文件类型图标 ---------- */
const DOC_KINDS = {
  word: ['doc', 'docx', 'rtf', 'odt', 'wps', 'pages'],
  sheet: ['xls', 'xlsx', 'csv', 'ods', 'et', 'numbers'],
  slide: ['ppt', 'pptx', 'odp', 'dps', 'key'],
  pdf: ['pdf'],
  archive: ['zip', 'rar', '7z', 'tar', 'gz', 'bz2', 'xz'],
  audio: ['mp3', 'wav', 'flac', 'aac', 'm4a', 'ogg', 'wma'],
  video: ['mp4', 'mov', 'mkv', 'avi', 'webm', 'flv', 'wmv', 'm4v'],
  code: ['js', 'ts', 'jsx', 'tsx', 'java', 'py', 'go', 'rs', 'json', 'xml', 'html', 'css', 'yml', 'yaml', 'sql', 'sh', 'bat'],
  text: ['txt', 'md', 'log', 'ini', 'conf']
}

function docKind(name) {
  const e = extOf(name)
  for (const k in DOC_KINDS) if (DOC_KINDS[k].includes(e)) return k
  return 'file'
}

function docTone(name) { return 'tone-' + docKind(name) }

function docIcon(name) {
  switch (docKind(name)) {
    case 'word': return FileText
    case 'sheet': return FileSpreadsheet
    case 'slide': return Presentation
    case 'pdf': return FileText
    case 'archive': return FileArchive
    case 'audio': return FileAudio
    case 'video': return FileVideo
    case 'code': return FileCode
    case 'text': return FileText
    default: return File
  }
}
/* ---------- 分段渲染（首屏只建 20 个卡片，滚到底再加载） ---------- */
const renderLimit = ref(16)
const gridItems = computed(() => fileItems.value.slice(0, renderLimit.value))
const hasMore = computed(() => renderLimit.value < fileItems.value.length)
const sentinel = ref(null)
let sentinelIO = null

watch(dataKey, () => { renderLimit.value = 16 })

if (typeof window !== 'undefined' && 'IntersectionObserver' in window) {
  sentinelIO = new IntersectionObserver((entries) => {
    if (entries.some((e) => e.isIntersecting)) {
      renderLimit.value = Math.min(fileItems.value.length, renderLimit.value + 16)
    }
  }, { rootMargin: '500px' })
}
watch(sentinel, (el) => {
  if (!sentinelIO) return
  sentinelIO.disconnect()
  if (el) sentinelIO.observe(el)
})
onBeforeUnmount(() => { if (sentinelIO) sentinelIO.disconnect() })
/* ---------- 多选 / 拖拽移动 ---------- */
const selected = ref(new Set())
const lastSelPath = ref('')
const dropTarget = ref('')
const cardDragging = ref(false)
const moveOpen = ref(false)
const batchDelOpen = ref(false)
const batchBusy = ref(false)

const selCount = computed(() => selected.value.size)
const selItems = computed(() => {
  const set = selected.value
  return items.value.filter((i) => set.has(selKey(i)))
})

function isSel(it) { return selected.value.has(selKey(it)) }

function toggleSelect(it, range) {
  const s = new Set(selected.value)
  if (range && lastSelPath.value) {
    const list = fileItems.value
    const a = list.findIndex((x) => selKey(x) === lastSelPath.value)
    const b = list.findIndex((x) => selKey(x) === selKey(it))
    if (a >= 0 && b >= 0) {
      for (let m = Math.min(a, b); m <= Math.max(a, b); m++) s.add(selKey(list[m]))
      selected.value = s
      return
    }
  }
  if (s.has(selKey(it))) s.delete(selKey(it))
  else s.add(selKey(it))
  selected.value = s
  lastSelPath.value = selKey(it)
}

function clearSel() { selected.value = new Set(); lastSelPath.value = '' }
function selectAll() { selected.value = new Set(shown.value.map(selKey)) }

/* 有选中时点封面 = 切换选中；没有选中时点图片 = 看大图 */
function onCoverClick(it, ev) {
  if (selected.value.size || ev.ctrlKey || ev.metaKey || ev.shiftKey) {
    toggleSelect(it, ev.shiftKey)
    return
  }
  if (isImage(it.name)) openViewer(it)
}

/* 拖拽到文件夹 */
function selDragStart(it, ev) {
  if (!isSel(it)) selected.value = new Set([selKey(it)])
  cardDragging.value = true
  ev.dataTransfer.effectAllowed = 'move'
  try { ev.dataTransfer.setData('text/plain', it.path) } catch (e) { /* 忽略 */ }
}
function selDragEnd() { cardDragging.value = false; dropTarget.value = '' }
function selDragOver(name) { dropTarget.value = name }
function selDragLeave(name) { if (dropTarget.value === name) dropTarget.value = '' }
async function selDropTo(folderName) {
  dropTarget.value = ''
  const list = selItems.value
  if (!list.length) return
  await moveSelected(list, childPath(folderName))
}

/* 移动到…（面板里选目标） */
const rootDirs = ref([])

/* 在子目录里点「移动到…」时，把根目录的文件夹也列出来，否则目标里只有「根目录」可选 */
async function ensureRootDirs() {
  if (!path.value || rootDirs.value.length) return
  try {
    const r = await api.list('', asUser.value || undefined)
    rootDirs.value = (r.items || []).filter((i) => i.dir).map((d) => ({ name: d.name, path: d.name }))
  } catch (e) { /* 忽略 */ }
}

const moveTargets = computed(() => {
  const list = dirItems.value.map((d) => ({ name: d.name, path: childPath(d.name) }))
  if (path.value) {
    list.unshift({ name: '根目录', path: '' })
    for (const d of rootDirs.value) {
      if (d.path === path.value) continue
      if (list.some((x) => x.path === d.path)) continue
      list.push(d)
    }
  }
  return list
})

/* ---------- 账号设置（改自己的密码） ---------- */
const acctOpen = ref(false)
const pwd = reactive({ old: '', next: '', again: '' })
const pwdBusy = ref(false)
const pwdErr = ref('')

function closeAcct() {
  acctOpen.value = false
  pwd.old = ''
  pwd.next = ''
  pwd.again = ''
  pwdErr.value = ''
}

const avInput = ref(null)
const avBusy = ref(false)
const avErr = ref('')

function pickAvatar() {
  avErr.value = ''
  avInput.value?.click()
}

async function onAvatarPick(e) {
  const file = e.target?.files?.[0]
  e.target.value = ''
  if (!file) return
  if (file.size > 2 * 1024 * 1024) {
    avErr.value = '图片不能超过 2 MB'
    return
  }
  avBusy.value = true
  try {
    const r = await api.uploadAvatar(file)
    user.value = { ...user.value, avatar: r.avatar }
    localStorage.setItem('wpan_user', JSON.stringify(user.value))
    say('头像已更新')
  } catch (err) {
    avErr.value = err.message || '上传失败'
  } finally {
    avBusy.value = false
  }
}

async function doRemoveAvatar() {
  avBusy.value = true
  avErr.value = ''
  try {
    await api.removeAvatar()
    user.value = { ...user.value, avatar: null }
    localStorage.setItem('wpan_user', JSON.stringify(user.value))
    say('头像已移除')
  } catch (err) {
    avErr.value = err.message || '移除失败'
  } finally {
    avBusy.value = false
  }
}

async function doChangePwd() {
  pwdErr.value = ''
  if (pwd.next.length < 6) { pwdErr.value = '新密码至少 6 位'; return }
  if (pwd.next !== pwd.again) { pwdErr.value = '两次输入的新密码不一致'; return }
  pwdBusy.value = true
  try {
    await api.changePassword(pwd.old, pwd.next)
    closeAcct()
    say('密码已更新')
  } catch (e) {
    pwdErr.value = e.message || '修改失败'
  } finally {
    pwdBusy.value = false
  }
}

async function openMove() {
  await ensureRootDirs()
  moveOpen.value = true
}
async function doMoveTo(toPath) {
  moveOpen.value = false
  const list = selItems.value
  if (!list.length) return
  await moveSelected(list, toPath)
}

async function moveSelected(list, toPath) {
  batchBusy.value = true
  try {
    const groups = new Map()
    for (const it of list) {
      const d = itemDir(it)
      if (!groups.has(d)) groups.set(d, [])
      groups.get(d).push(it.name)
    }
    let moved = 0, failed = 0, missing = 0
    for (const [from, names] of groups) {
      const r = await api.move(from, names, toPath, asUser.value || undefined)
      moved += r.moved || 0
      failed += (r.failed || []).length
      missing += (r.missing || []).length
    }
    const tgt = toPath || '根目录'
    if (moved) say('已移动 ' + moved + ' 项到「' + tgt + '」')
    else if (failed) say('移动失败：' + failed + ' 项')
    if (missing) say('有 ' + missing + ' 项已不存在')
    clearSel()
    const keys = new Set(list.map(selKey))
    items.value = items.value.filter((i) => !keys.has(selKey(i)))
    setTimeout(() => load(true), 1500)
    Object.keys(folderFiles).forEach((k) => { delete folderFiles[k] })
    const tgtName = String(toPath || '').split('/').filter(Boolean).pop()
    if (tgtName) {
      const d = dirItems.value.find((x) => x.name === tgtName)
      if (d) loadFolderFiles(d)
    }
  } catch (e) {
    say('移动失败：' + e.message)
  } finally {
    batchBusy.value = false
  }
}

/* ---------- 右键菜单 ---------- */
const ctx = reactive({ open: false, x: 0, y: 0, items: [], target: null, kind: 'file' })

function openCtx(ev, target, kind) {
  ev.preventDefault()
  ev.stopPropagation()
  ctx.x = ev.clientX
  ctx.y = ev.clientY
  ctx.target = target
  ctx.kind = kind
  ctx.items = buildCtx(kind, target)
  ctx.open = true
}

function buildCtx(kind, target) {
  if (kind === 'folder') {
    return [
      { id: 'open', label: '打开', icon: FolderOpen, hint: 'Enter' },
      { id: 'upload', label: '上传到此处', icon: UploadCloud },
      { id: 'share', label: '分享文件夹', icon: Share2 },
      { id: 'rename', label: '重命名', icon: Pencil },
      { id: 'delete', label: '删除文件夹', icon: Trash2, danger: true }
    ]
  }
  if (selCount.value > 1 && target && isSel(target)) {
    return [
      { id: 'share-batch', label: '分享 ' + selCount.value + ' 项', icon: Share2 },
      { id: 'move', label: '移动 ' + selCount.value + ' 项到…', icon: FolderInput },
      { id: 'download', label: '下载 ' + selCount.value + ' 项', icon: Download },
      { id: 'delete', label: '删除 ' + selCount.value + ' 项', icon: Trash2, danger: true },
      { id: 'clear', label: '取消选择', icon: X }
    ]
  }
  const img = target ? isImage(target.name) : false
  const off = target ? isOffice(target.name) : false
  return [
    { id: 'edit', label: '在线编辑', icon: Pencil, disabled: !off },
    { id: 'preview', label: '查看大图', icon: Eye, disabled: !img },
    { id: 'download', label: '下载', icon: Download },
    { id: 'link', label: '复制直链', icon: Link2 },
    { id: 'share', label: '分享页面', icon: Share2 },
    { id: 'move', label: '移动到…', icon: FolderInput },
    { id: 'rename', label: '重命名', icon: Pencil },
    { id: 'delete', label: '删除', icon: Trash2, danger: true }
  ]
}

function onCtxPick(id) {
  const t = ctx.target
  const kind = ctx.kind
  ctx.open = false
  if (!t) return
  switch (id) {
    case 'open': go(childPath(t.name)); break
    case 'upload': uploadTo(t); break
    case 'edit': openOffice(t); break
    case 'preview': openViewer(t); break
    case 'download': download(t); break
    case 'link': copyWps(t); break
    case 'share': shareFile(t); break
    case 'rename': openRename(t); break
    case 'delete': del(t); break
    case 'clear': clearSel(); break
    case 'move':
      if (!isSel(t)) selected.value = new Set([t.name])
      moveOpen.value = true
      break
    default: break
  }
}
async function batchDownload() {
  const list = selItems.value.filter((i) => !i.dir)
  for (const it of list) {
    download(it)
    await new Promise((r) => setTimeout(r, 420))
  }
  say('开始下载 ' + list.length + ' 个文件')
}

async function batchDelete() {
  batchBusy.value = true
  const list = selItems.value.slice()
  let ok = 0
  for (const it of list) {
    try {
      const r = await api.remove(itemDir(it), it.name, asUser.value || undefined)
      if (r && r.quota) Object.assign(q, r.quota)
      ok++
    } catch (e) { /* 单个失败继续 */ }
  }
  batchBusy.value = false
  batchDelOpen.value = false
  clearSel()
  say('已删除 ' + ok + ' 项')
  load()
}
/* ---------- 大图查看 ---------- */
const viewerItems = computed(() => fileItems.value.filter((x) => !x.dir && isImage(x.name)))
const viewer = reactive({ open: false, index: 0 })

function openViewer(it) {
  const list = viewerItems.value
  if (!list.length) return
  let i = list.findIndex((x) => x.path === it.path)
  if (i < 0) i = list.findIndex((x) => x.name === it.name)
  viewer.index = Math.max(0, i)
  viewer.open = true
}
async function shareBatch() {
  const list = selItems.value
  if (!list.length) return
  try {
    const root = user.value?.rootDir || ('users/' + (user.value?.username || ''))
    const prefix = path.value ? path.value + '/' : ''
    const items = list.map(i => ({
      path: view.value === 'recent' ? i.path : (root + '/' + prefix + i.name),
      name: i.name,
      dir: !!i.dir
    }))
    const r = await api.batchShare(items)
    const url = location.origin + '/#' + r.share
    const ok = await copyText(url)
    if (ok) {
      say('已复制分享链接 · ' + r.count + ' 项')
    } else {
      linkValue.value = url
      linkOpen.value = true
      say('浏览器拦截了复制，请手动复制')
    }
  } catch (e) {
    say('生成批量分享失败：' + e.message)
  }
}
async function shareFile(it) {
  try {
    const r = await api.link(itemDir(it), it.name, asUser.value || undefined)
    let rel = r.share || ('/share?p=' + encodeURIComponent(r.objectPath) + '&t=wpan')
    // 文件夹带上标记，后端就不用猜了
    if (r.dir) rel += '&dir=1'
    const url = location.origin + '/#' + rel
    const ok = await copyText(url)
    if (ok) {
      say('分享链接已复制')
    } else {
      linkValue.value = url
      linkOpen.value = true
      say('浏览器拦截了复制，请手动复制')
    }
  } catch (e) {
    say('生成分享链接失败：' + e.message)
  }
}
async function copyWps(it) {
  try {
    const r = await api.link(itemDir(it), it.name, asUser.value || undefined)
    const ok = await copyText(r.url)
    if (ok) {
      say('直链已复制 · ' + (r.objectPath || it.name))
    } else {
      linkValue.value = r.url
      linkOpen.value = true
      say('浏览器拦截了自动复制，请手动复制')
    }
  } catch (e) {
    say('复制失败：' + e.message)
  }
}
function fmtTime(t) {
  if (!t) return ''
  const d = new Date(t * 1000)
  const p = n => String(n).padStart(2, '0')
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) + ' ' + p(d.getHours()) + ':' + p(d.getMinutes())
}
function download(it) {
  const a = document.createElement('a')
  a.href = location.origin + it.view
  a.download = it.name
  a.click()
}
function setLayout(m) { layout.value = m; localStorage.setItem('wpan_layout', m) }
function openRename(it) { renameTarget.value = it; newName.value = it.name; renameOpen.value = true }
async function doRename() {
  if (!renameTarget.value || !newName.value) return
  if (newName.value === renameTarget.value.name) { renameOpen.value = false; return }
  renaming.value = true
  try {
    await api.rename(itemDir(renameTarget.value), renameTarget.value.name, newName.value, asUser.value || undefined)
    renameOpen.value = false
    say('已重命名')
    load()
  } catch (e) {
    error.value = e.message
  } finally {
    renaming.value = false
  }
}

onMounted(() => { load(); loadWps(); loadUsers(); loadWpsCap() })
watch(dataKey, () => playCharts())
</script>

<style scoped>
.shell { min-height: 100vh; }
.wrap { padding-left: 90px; }
.grow { flex: 1; }

.brand { display: inline-flex; align-items: center; gap: 10px; padding: 0; border: 0; background: none; }
.brandmark { width: 38px; height: 38px; border-radius: 12px; object-fit: contain; }
.brandtext { display: grid; line-height: 1.15; text-align: left; }
.brandtext b { font-size: 16px; font-weight: 700; letter-spacing: -.02em; }
.brandtext small { font-size: 10.5px; color: var(--cb-faint); letter-spacing: .1em; text-transform: uppercase; }
.navtabs { margin-left: 6px; }

.livechip { display: inline-flex; align-items: center; gap: 7px; height: 30px; padding: 0 12px; border-radius: 999px; font-size: 12.5px; font-weight: 600; background: var(--cb-glass-2); box-shadow: inset 0 0 0 1px var(--cb-line); color: var(--cb-muted); }
.livechip i { width: 7px; height: 7px; border-radius: 50%; background: currentColor; }
.livechip.ok { color: var(--cb-up); }
.livechip.ok i { background: var(--cb-up); }
.livechip.bad { color: var(--cb-down); }

.usersel { width: auto; min-width: 170px; max-width: 230px; height: 34px; font-size: 12.5px; }

.quotachip { display: inline-flex; align-items: center; gap: 9px; height: 44px; padding: 0 14px 0 6px; border-radius: 999px; background: var(--cb-glass-2); box-shadow: inset 0 0 0 1px var(--cb-line); }
.qring { width: 32px; height: 32px; flex: none; }
.qtext { display: grid; line-height: 1.15; }
.qtext b { font-size: 12.5px; font-weight: 700; }
.qtext small { font-size: 10.5px; color: var(--cb-faint); }
.mebox { display: inline-grid; place-items: center; }

.headsubl { font-size: 13px; color: var(--cb-faint); }
.headactions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.viewseg button { padding: 0 10px; }
.spin { animation: spin 1s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

.kpis { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px; margin-bottom: 16px; }
.kpi { position: relative; padding: 16px 18px 15px; display: grid; gap: 6px; min-height: 132px; transition: transform .4s cubic-bezier(.22, 1, .36, 1); }
.kpi:hover { transform: translateY(-3px); }
.kpi h2 { font-size: 12.5px; font-weight: 600; }
.bignum { font-size: 27px; font-weight: 600; letter-spacing: -.03em; line-height: 1.1; white-space: nowrap; }
.bignum.small { font-size: 22px; }
.ksub { font-size: 12px; line-height: 1.3; }
.ell { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 88%; }
.minibars { position: absolute; right: 16px; bottom: 16px; display: flex; align-items: flex-end; gap: 3px; height: 38px; }
.minibars i { display: block; width: 5px; border-radius: 3px; background: var(--cb-c2); opacity: .9; animation: barGrow .78s cubic-bezier(.16, 1, .3, 1) both; }
.minibars i:last-child { background: var(--cb-primary); }
.minibars.thin i { width: 4px; }
.miniring { position: absolute; right: 14px; bottom: 14px; width: 46px; height: 46px; }
.miniring svg { width: 100%; height: 100%; }
.eqbars { position: absolute; right: 16px; bottom: 16px; display: flex; align-items: flex-end; gap: 3px; height: 40px; }
.eqbars i { display: block; width: 4px; border-radius: 2px; background: var(--cb-c4); opacity: .85; animation: barGrow .78s cubic-bezier(.16, 1, .3, 1) both; }
@keyframes barGrow { from { height: 0 } to { height: var(--h, 0%) } }
.eqbars i:last-child { background: #14202a; }

.charts { margin-bottom: 16px; }
.pane-pad { padding: 18px 20px; }
.pane-head { display: flex; align-items: center; gap: 10px; min-height: 30px; margin-bottom: 12px; }
.pane-head h2 { font-size: 14.5px; font-weight: 600; letter-spacing: -.01em; }
.pane-head .cb-faint { font-size: 12px; }
.pill-note { font-size: 11.5px; color: var(--cb-faint); }
.pill-note b { color: var(--cb-text); }

.bars { display: grid; grid-template-columns: repeat(12, minmax(0, 1fr)); gap: 6px; height: 178px; align-items: end; }
.barcol { position: relative; display: grid; grid-template-rows: 1fr auto; gap: 8px; height: 100%; }
.barwrap.hollow { background: transparent; }
.barwrap { position: relative; display: flex; align-items: flex-end; justify-content: center; border-radius: 8px; background: var(--cb-well); overflow: hidden; }
.barwrap i { display: block; width: 100%; border-radius: 8px; background: linear-gradient(180deg, var(--cb-primary-2), var(--cb-primary)); animation: barGrow .92s cubic-bezier(.16, 1, .3, 1) both; transition: filter .25s; }
.barcol:hover .barwrap i { filter: contrast(1.08) brightness(1.04); }
.btip { position: absolute; left: 50%; bottom: calc(100% + 9px); z-index: 5; display: grid; gap: 1px; padding: 6px 9px; border-radius: 10px; background: var(--cb-pill); color: var(--cb-on-pill); box-shadow: var(--cb-shadow-pop); font-size: 11px; font-weight: 600; white-space: nowrap; pointer-events: none; opacity: 0; translate: -50% 6px; transition: opacity .2s var(--ease), translate .28s var(--ease); }
.btip em { font-style: normal; font-weight: 500; opacity: .7; font-size: 10px; }
.barcol:hover .btip { opacity: 1; translate: -50% 0; }
.barwrap i.mid { background: linear-gradient(180deg, var(--cb-primary), var(--cb-primary-ink)); }
.barcol em { font-style: normal; font-size: 10.5px; text-align: center; color: var(--cb-faint); }
.avgline { font-size: 11.5px; margin-top: 8px; }

.donutwrap { display: grid; grid-template-columns: 152px minmax(0, 1fr); gap: 16px; align-items: center; }
.donut { position: relative; width: 152px; height: 152px; }
.donut svg { width: 100%; height: 100%; overflow: visible; }
.donut circle { transition: stroke-width .28s var(--ease), opacity .28s var(--ease); cursor: pointer; }
.donut circle.arc, .miniring circle:last-child { animation: arcGrow 1s cubic-bezier(.16, 1, .3, 1) both; }
@keyframes arcGrow { from { stroke-dasharray: 0 100 } to { stroke-dasharray: var(--d, 0 100) } }
@media (prefers-reduced-motion: reduce) {
  .barwrap i, .minibars i, .eqbars i { height: var(--h, 0%); }
  .donut circle.arc, .miniring circle:last-child { stroke-dasharray: var(--d, 0 100); }
}
.donut circle.on { stroke-width: 25; }
.donut circle.dim { opacity: .3; }
.donutcenter { position: absolute; inset: 0; display: grid; place-content: center; text-align: center; }
.donutcenter b { font-size: 16px; font-weight: 600; letter-spacing: -.02em; }
.donutcenter small { font-size: 11px; color: var(--cb-faint); }
.legend { list-style: none; display: grid; gap: 7px; margin: 0; padding: 0; min-width: 0; }
.legend li { display: flex; align-items: center; gap: 8px; font-size: 12.5px; min-width: 0; padding: 2px 4px; margin: 0 -4px; border-radius: 8px; transition: opacity .25s var(--ease), background-color .2s; }
.legend li.on { background: var(--cb-well); }
.legend li.dim { opacity: .42; }
.legend i { width: 9px; height: 9px; border-radius: 3px; flex: none; }
.legend span { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--cb-muted); }
.legend b { font-weight: 600; }
.legend em { font-style: normal; font-size: 11px; color: var(--cb-faint); width: 32px; text-align: right; }

.files { position: relative; padding: 16px 18px 20px; }
.progbar { position: absolute; left: 18px; right: 18px; top: 0; height: 3px; border-radius: 0 0 3px 3px; background: var(--cb-well); overflow: hidden; z-index: 5; }
.progbar i { display: block; height: 100%; border-radius: 3px; background: var(--cb-primary); transition: width .3s; }
.files-head { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 12px; }
.crumbs { display: flex; align-items: center; gap: 4px; font-size: 12.5px; flex-wrap: wrap; }
.cbtn { padding: 4px 9px; border-radius: 9px; font-weight: 600; color: var(--cb-muted); transition: background-color .16s, color .16s; }
.cbtn:hover { background: var(--cb-well); color: var(--cb-text); }
.sep { color: var(--cb-faint); }
.cats { flex-wrap: wrap; }
.cats button { height: 28px; font-size: 12px; padding: 0 11px; }

.emptybox { display: grid; place-items: center; gap: 7px; padding: 48px 20px; border-radius: 20px; text-align: center; cursor: pointer; color: var(--cb-muted); border: 1.5px dashed color-mix(in srgb, var(--cb-text) 22%, transparent); background: var(--cb-surface-2); transition: background-color .2s, border-color .2s, transform .25s var(--ease); }
.emptybox:hover { border-color: color-mix(in srgb, var(--cb-text) 42%, transparent); transform: translateY(-2px); }
.emptybox b { font-size: 13.5px; font-weight: 600; color: var(--cb-text); }
.emptybox small { font-size: 11.5px; color: var(--cb-faint); }
.dragveil { position: absolute; inset: 12px; z-index: 8; display: grid; place-items: center; align-content: center; gap: 8px; border-radius: 20px; border: 1.5px dashed color-mix(in srgb, var(--cb-text) 45%, transparent); background: color-mix(in srgb, var(--cb-float) 44%, transparent); -webkit-backdrop-filter: blur(9px) saturate(1.3); backdrop-filter: blur(9px) saturate(1.3); box-shadow: var(--cb-shadow-pop); color: var(--cb-text); font-size: 13.5px; font-weight: 600; pointer-events: none; }
.fade-enter-active, .fade-leave-active { transition: opacity .22s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
.iconbtn { display: inline-grid; place-items: center; width: 30px; height: 30px; border-radius: 10px; color: var(--cb-muted); transition: background-color .16s, color .16s; }
.iconbtn:hover { background: var(--cb-well); color: var(--cb-text); }
.iconbtn.del:hover { background: var(--cb-down-soft); color: var(--cb-down); }

.filebody { display: grid; gap: 0; }

/* 钻进文件夹 / 退回上一级：退场快而轻，入场慢一点、带轻微模糊 */
.dir-fwd-leave-active, .dir-back-leave-active { transition: opacity .18s ease, transform .3s var(--ease); }
.dir-fwd-enter-active, .dir-back-enter-active { transition: opacity .28s var(--ease), transform .46s var(--ease), filter .28s var(--ease); }
.dir-fwd-enter-from { opacity: 0; transform: translateX(46px) scale(.97); filter: blur(3px); }
.dir-fwd-leave-to { opacity: 0; transform: translateX(-22px) scale(.99); }
.dir-back-enter-from { opacity: 0; transform: translateX(-46px) scale(.97); filter: blur(3px); }
.dir-back-leave-to { opacity: 0; transform: translateX(22px) scale(.99); }

.errline { color: var(--cb-down); font-size: 12.5px; font-weight: 600; margin: 0 0 10px; }
.emptytip { font-size: 12.5px; padding: 14px 2px; }

.folders { position: relative; display: flex; flex-wrap: wrap; align-items: flex-start; gap: 18px; padding: 10px 4px 26px; }
.folders > * { position: relative; z-index: 1; }
.folders > *:hover, .folders > *:focus-within, .folders > *:has(.gf-root[data-open]) { z-index: 9; }
.fgrid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 16px; }
.gmore { display: grid; place-items: center; gap: 2px; margin-top: 14px; padding: 16px; border-radius: 16px; border: 1px dashed var(--cb-line-2); background: color-mix(in srgb, var(--cb-well) 60%, transparent); cursor: pointer; font-size: 12.5px; color: var(--cb-faint); }
.gmore b { font-weight: 600; color: var(--cb-text); }
.gmore:hover { background: var(--cb-well); }

/* 文件卡：与玻璃文件夹同一套语言 —— 封面 + 磨砂标签条 + 玻璃圆键 */
.fcard { position: relative; display: grid; gap: 7px; padding: 6px; border-radius: 22px; background: var(--cb-glass); box-shadow: inset 0 0 0 1px var(--cb-rim), var(--cb-shadow); transition: transform .45s var(--ease), box-shadow .35s var(--ease); content-visibility: auto; contain-intrinsic-size: auto 268px; }
.fcard:hover { transform: translateY(-4px); box-shadow: inset 0 0 0 1px var(--cb-rim), var(--cb-shadow-pop); }
.fcover { position: relative; aspect-ratio: 4 / 3.3; border-radius: 17px; overflow: hidden; background: var(--cb-well); }
.fcover.zoomable { cursor: zoom-in; }
.fpick {
  position: absolute;
  top: 9px;
  left: 9px;
  z-index: 6;
  width: 21px;
  height: 21px;
  display: grid;
  place-items: center;
  border-radius: 7px;
  border: 1.5px solid var(--cb-line-2);
  background: color-mix(in srgb, var(--cb-float) 88%, transparent);
  color: var(--cb-on-pill);
  opacity: 0;
  transition: opacity .16s var(--ease), background-color .16s, border-color .16s;
  cursor: pointer;
}
.fcard:hover .fpick { opacity: 1; }
.fcard:hover .ftag, .fcard.on .ftag { left: 38px; }
.fpick.on { opacity: 1; background: var(--cb-pill); border-color: transparent; }
.fcard.on { box-shadow: inset 0 0 0 2px var(--cb-pill), var(--cb-shadow); }
.folderwrap { position: relative; border-radius: 24px; transition: box-shadow .2s var(--ease), background-color .2s; }
.folderwrap.over { box-shadow: 0 0 0 2px var(--cb-pill); background: color-mix(in srgb, var(--cb-pill) 7%, transparent); }
.selbar {
  position: fixed;
  left: 50%;
  bottom: 26px;
  translate: -50% 0;
  z-index: 220;
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 8px 12px;
  border-radius: 999px;
  background: var(--cb-pill);
  color: var(--cb-on-pill);
  box-shadow: var(--cb-shadow-pop);
}
.selbar b { font-size: 12.5px; font-weight: 600; margin-right: 2px; }
.selbar .cb-btn { background: rgba(255, 255, 255, .16); color: inherit; }
.selbar .cb-btn:hover { background: rgba(255, 255, 255, .28); }
.movetargets { display: grid; gap: 6px; max-height: 38vh; overflow: auto; margin: 8px 0 2px; }
.movetarget { justify-content: flex-start; gap: 8px; }
.fcover.zoomable:active .fmain { transform: scale(.98); }
.lthumb { cursor: zoom-in; }
.fblur { position: absolute; inset: -10%; width: 120%; height: 120%; object-fit: cover; filter: blur(14px) saturate(1.2); opacity: .5; transition: transform .8s var(--ease); }
.fmain { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: contain; padding: 5px; }
.fcard:hover .fblur { transform: scale(1.06); }
.fcard:hover .fmain { transform: scale(1.03); transition: transform .6s var(--ease); }
.fmain.img-broken { opacity: .16; filter: grayscale(1); }
.fcover :deep(canvas.fart) { display: block; width: 100%; height: 100%; object-fit: cover; }
.fdoc {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  align-content: center;
  gap: 8px;
  background:
    linear-gradient(165deg, color-mix(in srgb, currentColor 9%, transparent), transparent 62%),
    var(--cb-well);
  color: var(--cb-muted);
}
.fdoc span { font-family: ui-monospace, "SF Mono", Consolas, monospace; font-size: 10px; letter-spacing: .14em; opacity: .75; }
.tone-word { color: #2b6cb0; }
.tone-sheet { color: #2f855a; }
.tone-slide { color: #c05621; }
.tone-pdf { color: #c53030; }
.tone-archive { color: #6b46c1; }
.tone-audio { color: #2c7a7b; }
.tone-video { color: #4a5568; }
.tone-code { color: #6b46c1; }
.tone-text { color: var(--cb-muted); }
.tone-file { color: var(--cb-muted); }
.fcard:hover .fcover > img { transform: scale(1.05); }
.ftag { position: absolute; top: 9px; left: 9px; z-index: 2; transition: left .18s var(--ease); padding: 2px 7px; border-radius: 999px; font-family: ui-monospace, 'SF Mono', Consolas, monospace; font-size: 9.5px; letter-spacing: .08em; color: #14202a; background: rgba(255, 255, 255, .88); box-shadow: inset 0 0 0 1px rgba(255, 255, 255, .6); }
.fveil { position: absolute; inset: auto 0 0 0; z-index: 1; padding: 24px 11px 9px; display: grid; gap: 1px; background: linear-gradient(180deg, transparent 0%, color-mix(in srgb, var(--cb-surface) 74%, transparent) 40%, color-mix(in srgb, var(--cb-surface) 96%, transparent) 100%); }
.fveil b { font-size: 12.5px; font-weight: 600; letter-spacing: -.01em; color: var(--cb-text); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.fveil small { font-family: ui-monospace, 'SF Mono', Consolas, monospace; font-size: 10px; letter-spacing: .02em; color: var(--cb-faint); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.frow { display: flex; align-items: center; gap: 4px; padding: 0 2px 1px; }
.fkey { display: inline-grid; place-items: center; width: 29px; height: 29px; border-radius: 50%; color: var(--cb-muted); background: var(--cb-glass-2); box-shadow: inset 0 0 0 1px var(--cb-line); transition: background-color .2s, color .2s, transform .3s var(--ease), box-shadow .2s; }
.fkey:hover { color: var(--cb-on-pill); background: var(--cb-pill); box-shadow: none; transform: translateY(-1px); }
.fkey:active { transform: scale(.94); }
.fkey.danger:hover { background: var(--cb-down); color: #fff; }

.flist { border-radius: 16px; overflow: hidden; }
.lname { display: flex; align-items: center; gap: 10px; min-width: 0; cursor: pointer; }
.lthumb { display: grid; place-items: center; width: 34px; height: 34px; border-radius: 10px; overflow: hidden; background: var(--cb-well); flex: none; }
.lthumb img { width: 100%; height: 100%; object-fit: cover; }
.lthumb.fold { background: var(--cb-primary-soft); color: var(--cb-primary-ink); }
.lname b { font-size: 12.5px; font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 460px; }
.rowacts { display: inline-flex; align-items: center; gap: 2px; }

.oldname { padding: 9px 12px; border-radius: 12px; background: var(--cb-well); font-size: 12.5px; }

.sheet-enter-active, .sheet-leave-active { transition: opacity .35s; }
.sheet-enter-active .cb-sheet, .sheet-leave-active .cb-sheet { transition: transform .5s cubic-bezier(.16, 1, .3, 1); }
.sheet-enter-from, .sheet-leave-to { opacity: 0; }
.sheet-enter-from .cb-sheet, .sheet-leave-to .cb-sheet { transform: translateX(105%); }

@media (max-width: 1279px) {
  .kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .donutwrap { grid-template-columns: 132px minmax(0, 1fr); }
  .donut { width: 132px; height: 132px; }
}
@media (max-width: 1023px) {
  .wrap { padding-left: 0; }
  .navtabs { display: none; }
  .usersel, .quotachip .qtext small { display: none; }
  .bars { height: 140px; }
  .fbars { height: 120px; }
}
@media (max-width: 640px) {
  .kpis { grid-template-columns: 1fr; }
  .donutwrap { grid-template-columns: 1fr; justify-items: center; }
}

/* ---------- 底部勋章 ---------- */
.sysfoot {
  margin: 24px 0 6px;
  display: flex; flex-direction: column; align-items: center; gap: 13px;
  padding: 20px 14px 26px;
}
.sfawards { display: flex; flex-wrap: wrap; gap: 9px; justify-content: center; }
.award {
  position: relative;
  display: inline-flex; align-items: center; gap: 7px;
  padding: 7px 14px 7px 11px;
  border-radius: 999px;
  font-size: 12.5px; font-weight: 500;
  color: var(--cb-dim, #64707f);
  background: linear-gradient(180deg, rgba(255, 255, 255, .97), rgba(243, 246, 251, .9));
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .95),
    inset 0 0 0 1px rgba(201, 210, 226, .55),
    0 2px 6px rgba(15, 23, 42, .05);
  transition: transform .16s ease, box-shadow .16s ease;
}
.award svg { color: #b9954e; flex: none; }
.award::after {
  content: ''; position: absolute; left: 14px; right: 14px; top: 0; height: 1px;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, .95), transparent);
}
.award:hover {
  transform: translateY(-2px);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .95),
    inset 0 0 0 1px rgba(184, 155, 82, .55),
    0 7px 16px rgba(15, 23, 42, .09);
}
.sfnote {
  display: flex; align-items: center; gap: 7px; flex-wrap: wrap; justify-content: center;
  margin: 0; font-size: 11.5px; color: var(--cb-faint, #98a0b0);
}
.sfmark { width: 15px; height: 15px; object-fit: contain; opacity: .85; }
.sfnote a {
  color: inherit; text-decoration: none;
  border-bottom: 1px dotted currentColor; padding-bottom: 1px;
}
.sfnote a:hover { color: var(--cb-accent, #4f6df5); border-bottom-style: solid; }

html[data-cb-theme="dark"] .award {
  color: #b6bfd0;
  background: linear-gradient(180deg, rgba(43, 49, 61, .93), rgba(29, 34, 44, .88));
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .07),
    inset 0 0 0 1px rgba(96, 108, 130, .42),
    0 2px 6px rgba(0, 0, 0, .25);
}
html[data-cb-theme="dark"] .award svg { color: #d4b877; }
html[data-cb-theme="dark"] .award::after {
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, .1), transparent);
}
html[data-cb-theme="dark"] .award:hover {
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .09),
    inset 0 0 0 1px rgba(196, 168, 100, .5),
    0 7px 16px rgba(0, 0, 0, .35);
}

@media (max-width: 640px) {
  .award { font-size: 11.5px; padding: 6px 12px 6px 10px; }
  .sysfoot { padding: 16px 8px 20px; }
}

/* ---------- 头像 ---------- */
.cb-av-img {
  width: 36px; height: 36px; border-radius: 50%; object-fit: cover;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, .35);
}
.avrow { display: flex; align-items: center; gap: 16px; margin: 6px 0 16px; }
.avbox {
  position: relative; flex: none; width: 76px; height: 76px; padding: 0;
  border: 0; border-radius: 20px; overflow: hidden; cursor: pointer;
  background: var(--cb-well, #eef2f7);
  box-shadow: inset 0 0 0 1px var(--cb-rim, #e6ebf2);
  transition: transform .14s ease, box-shadow .14s ease;
}
.avbox:hover { transform: translateY(-1px); box-shadow: inset 0 0 0 1px var(--cb-accent, #4f6df5); }
.avbox img { width: 100%; height: 100%; object-fit: cover; display: block; }
.avph {
  width: 100%; height: 100%; display: grid; place-items: center;
  font-size: 28px; font-weight: 700; color: var(--cb-faint, #98a0b0);
}
.avedit {
  position: absolute; left: 0; right: 0; bottom: 0;
  padding: 4px 0 5px; font-size: 11px; font-style: normal; text-align: center;
  color: #fff; background: rgba(15, 23, 42, .55);
  opacity: 0; transition: opacity .14s ease;
}
.avbox:hover .avedit { opacity: 1; }
.avmeta { min-width: 0; }
.avmeta b { display: block; font-size: 13px; margin-bottom: 3px; }
.avmeta p { margin: 0 0 8px; font-size: 11.5px; line-height: 1.55; }
.avmeta .cb-btn { font-size: 12px; }

html[data-cb-theme="dark"] .avbox { background: #232a35; box-shadow: inset 0 0 0 1px #2f3846; }
html[data-cb-theme="dark"] .avbox:hover { box-shadow: inset 0 0 0 1px #7d94ff; }
</style>
