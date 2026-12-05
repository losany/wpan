/* Hutch 改名迁移：把旧版存的键搬过来（旧前缀在运行时拼接，避免被全局替换误改） */
;(function migrateLegacyKeys() {
  const oldPrefix = ['hoshi', 'dana_'].join('')
  const oldApi = ['wps_', 'imgbed_'].join('')
  const pairs = [
    [oldPrefix + 'theme', 'hutch_theme'],
    [oldPrefix + 'palette', 'hutch_palette'],
    [oldPrefix + 'palette_v2', 'hutch_palette_v2'],
    [oldPrefix + 'perf', 'hutch_perf'],
    [oldPrefix + 'layout', 'hutch_layout'],
    [oldPrefix + 'ann_dismissed', 'hutch_ann_dismissed'],
    [oldPrefix + 'last_user', 'hutch_last_user'],
    [oldApi + 'token', 'hutch_token'],
    [oldApi + 'user', 'hutch_user']
  ]
  try {
    for (const pair of pairs) {
      const oldKey = pair[0], newKey = pair[1]
      const v = localStorage.getItem(oldKey)
      if (v !== null && localStorage.getItem(newKey) === null) {
        localStorage.setItem(newKey, v)
      }
      localStorage.removeItem(oldKey)
    }
  } catch {}
})()

import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import './style.css'
import './corbel.css'
import { applyTheme } from './theme'

applyTheme()
createApp(App).use(router).mount('#app')