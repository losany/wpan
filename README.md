<!-- SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict -->
<div align="center">

<img src="docs/logo-256.png" width="110" alt="WPan logo" />

# WPan

**把 WPS 云空间变成你自己的图床**

**Self-hosted image host on WPS Cloud Drive (KDocs) — turn your free WPS 网盘 into S3-like object storage. No OSS, no CDN bill.**

<sub>**V1.0** · 首个正式版本</sub>

不用买对象存储 · 单 jar 部署 · 玻璃拟态界面

[![Version](https://img.shields.io/badge/version-V1.0-blue)](https://github.com/losany/wpan/releases)
[![GitHub](https://img.shields.io/badge/losany%2Fwpan-181717?logo=github&logoColor=white)](https://github.com/losany/wpan)
[![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3-4FC08D?logo=vuedotjs&logoColor=white)](https://vuejs.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)](https://www.mysql.com/)
[![Docker](https://img.shields.io/badge/Docker-ready-2496ED?logo=docker&logoColor=white)](docker-compose.yml)
[![License](https://img.shields.io/badge/License-AGPLNC--3.0--Strict-darkred)](LICENSE)

[原理](#这是什么) · [快速开始](#快速开始) · [凭据怎么拿](#wps-凭据怎么拿) · [开放 API](#开放-api) · [常见问题](#常见问题) · [在线预览](https://losany.github.io/wpan/)

<p align="center">
  <img src="docs/screenshot-light.png" width="92%" alt="WPan 主界面" />
</p>

<p align="center"><sub>示例照片来自 <a href="https://picsum.photos">Lorem Picsum</a> · 深浅双主题、操作演示见文末<a href="#演示">演示</a></sub></p>

</div>

---

## 这是什么

**WPan 是一个图床**：图片传进来，存进**你自己的 WPS 云空间**，然后给你一条能直接用的链接。

文件真实躺在你自己的 WPS 账号下 —— 打开手机或电脑的 WPS 也能看到同一批文件。WPan 不复制、不转存、不额外占空间，它只是给云盘加了一层「图床外壳」。

一句话定位：**把 WPS 云盘当成 S3 用。**

> 为什么值得这么做、和别的方案有什么区别，放在文末 [和同类项目比](#和同类项目比)。

## 能做什么

### 日常使用

| 你想做的事 | WPan 里怎么做 |
|:--|:--|
| 传图 | 拖拽 / 点击 / 多选，一次传一批；默认单文件 20 MB（可改） |
| 拿链接 | 每张图三种格式：直链、Markdown、HTML，点一下复制 |
| 看图 | 点开大图，能缩放、旋转、左右切换、看原图直链 |
| 整理 | 建文件夹、多选、拖拽移动、右键菜单、批量删除 |
| 找东西 | 按类型筛选（图片/文档/视频/音频/压缩包）、按名称搜索 |
| 分享 | 生成分享页，访客不用注册就能看图 |
| 手机上看 | 响应式布局，主题跟随系统 |
| 电脑卡 | 一键「性能模式」，关掉所有毛玻璃效果 |

### 技术特性

| 特性 | 说明 |
|:--|:--|
| 缩略图 | 服务端按需缩放，按 160 / 480 / 560 / 1200 四种宽度分别缓存 |
| 缓存 | 缩略图存「内存 + 磁盘」，重启不丢；原图存「内存 → Redis（可选）→ 云盘」 |
| 批量操作 | 移动 / 删除一次请求处理 N 个文件，50 个约 0.5 秒 |
| 权限 | JWT 登录 + 角色（管理员 / 普通用户）+ 每人配额 + 审计日志 |
| 开放接口 | API Key 鉴权的 REST，脚本和 CI 可直接调用 |
| 部署 | 一个 jar 或一条 `docker compose up`，依赖只有一个 MySQL |
| 列表性能 | 几千张图不卡：分段渲染 + 视口外跳过绘制 |

---

## 快速开始

整条路走完大约 **10 分钟**，其中 6 分钟在等 Docker 构建镜像，剩下的是配密码和拿凭据。

### 需要什么

| 项 | 说明 |
|:--|:--|
| Docker 24+ 和 Docker Compose v2 | 命令是 `docker compose`（带空格），不是老的 `docker-compose` |
| 内存 2 GB 以上 | MySQL 约 400 MB，应用约 600 MB |
| 磁盘 1 GB | 图片本体在云盘里，不占本地 |
| 一个 WPS 账号 | 能登录 <https://drive.kdocs.cn> 就行，会员空间更大但非必需 |

### 三步启动

```bash
# 1. 拿代码
git clone https://github.com/losany/wpan.git && cd wpan

# 2. 生成配置
cp .env.example .env
```

打开 `.env`，**先改这两行**，其余保持默认即可：

```ini
JWT_SECRET=随便一串够长的随机字符
ADMIN_PASSWORD=你要用的管理员密码
```

```bash
# 3. 启动（首次构建镜像 3~6 分钟）
docker compose up -d --build
```

看到 `docker compose ps` 里 `db` 和 `app` 都是 `running` / `healthy`，就起来了。

### 第一次打开

浏览器访问 **http://localhost:8080**，会发生两件事之一：

| 情况 | 你会看到 |
|:--|:--|
| 数据库里没有任何账号 | 自动跳到 `/#/setup` **初始化向导** |
| 已经有账号 | 普通登录页 |

向导三步，第 2 步就是填 WPS 凭据（可以跳过，之后在后台补）：

| 步骤 | 内容 | 能否跳过 |
|:--|:--|:--|
| 1. 运行环境 | 自动检测数据库、云盘凭据状态（只读） | — |
| 2. WPS 凭据 | 粘 cookie、csrf、空间 ID | 可以，之后后台补 |
| 3. 超级管理员 | 设置用户名和密码 | 不行 |

提交后自动生成 `wps_profile.real.json`（内置 22 个接口模板 + 你填的凭据），**热加载生效，不用重启**。

> 向导只能用一次：`/api/setup/init` 检测到已有账号后一律返回 `409`。

## WPS 凭据怎么拿

这是整个部署里**唯一的门槛**。好消息是：**你只需要复制一样东西 —— Cookie。**

csrf 就藏在 Cookie 里（`csrf=xxxx` 那个字段），程序会自动摘出来，不用你单独找。

### 第一步：确认已登录

用 Chrome 或 Edge 打开 <https://drive.kdocs.cn>，**能看到自己的文件列表**就说明登录好了。

### 第二步：抓 Cookie

1. 按 `F12` 打开开发者工具（笔记本可能是 `Fn + F12`）
2. 切到顶部的 **Network**（网络）标签
3. 按 `F5` 刷新页面
4. 左侧列表里点**任意一个**请求 —— 找域名是 `drive.kdocs.cn` 的，名字带 `api` 的更好
   - 列表空的话，等两秒，或者点开一个文件夹再看
5. 右侧面板选 **Headers**（标头）标签
6. 往下找 **Request Headers**（请求标头）区域里的 `Cookie:` 这一行
7. 三击这一行选中全部，或者从 `weboffice_device_id=` 开始一直拖到行尾，`Ctrl+C` 复制

复制出来的东西长这样（很长，几百个字符，正常）：

```
weboffice_device_id=xxxx; exp=xxxx; wps_sid=V02S...; csrf=xxxx; ...
```

> **别复制 Response Headers 里的 `Set-Cookie`** —— 那是服务器回的，格式不一样。
> 要的是 **Request Headers** 里那一整行。

### 第三步：粘进去

三种地方任选其一，**推荐第一种**：

| 方式 | 操作 | 生效 |
|:--|:--|:--|
| **初始化向导 / 后台「云端凭据」** | 粘进 Cookie 输入框 → 保存 | 立即生效，不用重启 |
| 放 `wps_profile.real.json` 到项目根目录 | 需在 `docker-compose.yml` 里挂载 | 重启或热加载 |
| 环境变量 `WPS_PROFILE` 指向自己的文件 | 适合迁移已有配置 | 重启生效 |

### 第四步：验证拿对了没

保存后看**页面右上角**：

| 现象 | 说明 |
|:--|:--|
| 显示容量数字（如 `无限制 401.5 MB`） | ✅ 对了 |
| 顶部出现红色「云端离线」 | ❌ 没拿对，重来一遍 |

也可以直接看接口：

```bash
curl http://localhost:8080/api/health
# "wpsAuth": "ok"   ← 这就对了
```

### 拿错了会怎样

| 报错 | 原因 |
|:--|:--|
| 顶部一直「云端离线」 | 复制的是别的域名的 cookie，或者只复制了一半 |
| 提示「cookie 里没有 sid」 | 没登录就复制了，回第一步 |
| 能用一会儿又离线 | 在别处退了登录 / 改了密码 / cookie 到期 |

### Cookie 会过期

- 正常情况：`KeepAlive` 每 4 小时探活一次并顺带续期，**服务一直开着就不会过期**
- 过期时：页面顶部提示「云端离线」，到后台重新粘一次即可，**不用重启**
- 服务停很久再启动：可能已经过期，重新拿一次就好

### 空间 ID 是什么

一串数字，比如 `3218302228`。**可以留空**，留空就用配置里的默认值。

如果有多个空间，在云盘网页的 URL 里能看到：`drive.kdocs.cn/drive/3218302228/...` 中间那串数字。

---

## 部署详解

上面「快速开始」是最短路径。这一节讲完整配置、Nginx 和其他部署方式。

### Docker：完整 .env

| 变量 | 作用 | 默认 |
|:--|:--|:--|
| `APP_PORT` | 对外端口 | `8080` |
| `MYSQL_ROOT_PASSWORD` | MySQL root 密码 | `root` |
| `DB_USER` / `DB_PASSWORD` | 应用连库账号 | `wpan` / `wpan` |
| `JWT_SECRET` | 登录令牌签名密钥 | 占位值，**必须改** |
| `ADMIN_PASSWORD` | 初始管理员密码 | `admin123` |
| `VIEW_TOKEN` | 图片预览 / 分享链接的固定 token | `wpan` |
| `GROUP_ID` | WPS 空间 ID，留空则用凭据文件里的值 | 空 |
| `REDIS_CACHE_ENABLED` | 是否用 Redis 做原图 L2 缓存 | `false` |

### Docker：把凭据挂进容器

如果你不用初始化向导，想让容器一启动就带凭据，把 `wps_profile.real.json` 放到项目根目录，
然后编辑 `docker-compose.yml`，取消这一行的注释：

```yaml
    volumes:
      - thumb:/data/thumb
      - ./wps_profile.real.json:/data/wps_profile.json:ro   # ← 取消注释
```

再确认 `docker-compose.yml` 里应用的环境变量指向它（默认已配好）：

```yaml
      WPS_PROFILE: /data/wps_profile.json
```

### Docker：数据在哪

| 卷 | 容器内路径 | 内容 |
|:--|:--|:--|
| `db` | `/var/lib/mysql` | MySQL 数据（用户、审计、设置、统计） |
| `thumb` | `/data/thumb` | 缩略图缓存，512 MB 上限，删掉会自动重建 |

**图片本体不在容器里** —— 它们在你的 WPS 云空间。

### Docker：日常运维

```bash
docker compose logs -f app        # 实时日志
docker compose restart app        # 只重启应用
docker compose down               # 停止（数据保留）
docker compose down -v            # 停止并删除数据卷（不可恢复）
docker compose up -d --build      # 改完代码重新构建
```

备份只需要备份数据库卷。卷名是 **`<项目目录名>_db`**，目录叫 `wpan` 就是 `wpan_db`，
不确定的话先 `docker volume ls` 看一眼：

```bash
docker run --rm -v wpan_db:/data -v "$(pwd)":/backup alpine \
  tar czf /backup/wpan-db-$(date +%F).tar.gz -C /data .
```

### Docker：用 Redis（可选）

Redis 是**原图的 L2 缓存** —— 多实例部署时几个实例能共享同一份热图。单实例用内存缓存就够了。

```bash
docker compose --profile cache up -d
```

然后在 `.env` 里打开：

```ini
REDIS_CACHE_ENABLED=true
REDIS_HOST=redis
```

### Nginx 反代

两个必须改的点：**上传体积** 和 **超时**。

```nginx
server {
    listen 80;
    server_name wpan.example.com;
    client_max_body_size 100m;          # 不改这个，大图上传会被 Nginx 直接 413

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 300s;        # 批量移动、大文件上传可能较慢
        proxy_send_timeout 300s;
    }
}
```

顺手让 Nginx 缓存缩略图：

```nginx
location /view/ {
    proxy_pass http://127.0.0.1:8080;
    proxy_cache_valid 200 7d;
    expires 7d;
    add_header Cache-Control "public";
}
```

### 不用 Docker

需要 **JDK 21 · Maven 3.9+ · MySQL 8**。

**① 建库**（只建空库，表由应用自动创建）

```sql
CREATE DATABASE wpsoss DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'wpsoss'@'localhost' IDENTIFIED BY '你的密码';
GRANT ALL ON wpsoss.* TO 'wpsoss'@'localhost';
FLUSH PRIVILEGES;
```

**② 写配置**，复制仓库里的 `application-local.example.yml` 到项目**外面**，改名 `application-local.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/wpsoss?useSSL=false&serverTimezone=Asia/Shanghai
    username: wpsoss
    password: 你的密码

wps:
  jwt-secret: "一串足够长的随机字符串"
  admin-password: 你的管理员密码
```

> 这个文件**必须存在**，否则应用启动时连不上库。仓库里的 `.gitignore` 已经把它排除了。

**③ 构建并启动**

```bash
mvn clean package -DskipTests
java -jar target/wpan.jar
```

前端只有改界面时才需要：`cd console && npm install && npm run build`。

> `clean` 不能省 —— `mvn package` 是增量构建，不清理会在 jar 里堆历史前端产物（踩过：80 个旧 js，多出 7 MB）。

Windows 用户可以直接双击 `start.bat`：它会检查配置 → 按需构建 → 自动开浏览器。

### 排错

| 现象 | 原因 / 解决 |
|:--|:--|
| 端口被占用 | 改 `.env` 的 `APP_PORT`，或先 `docker compose down` |
| app 一直重启 | `docker compose logs app` 看报错。常见是 `DB_PASSWORD` 和 `MYSQL_ROOT_PASSWORD` 搞混，或旧 `db` 卷里的密码对不上 → `docker compose down -v` 重建 |
| 健康检查 unhealthy | `/api/health` 返回 200 但 `wpsAuth` 是 fail → 凭据没配好，登录后在后台补 |
| 上传 413 | Nginx 的 `client_max_body_size` 太小 |
| 页面提示「云端离线」 | cookie 过期，后台重新粘一次，不用重启 |

## 更新

### 怎么知道有没有新版

界面右上角的「关于」按钮上出现**小红点**就是有新版本了，点开能看到当前版本和最新版本，附跳转链接。

也可以直接问接口：

```bash
curl http://localhost:8080/api/version
```

```json
{
  "current": "1.0.0",
  "latest": "1.1.0",
  "updateAvailable": true,
  "tag": "v1.1.0",
  "url": "https://github.com/losany/wpan/releases/tag/v1.1.0"
}
```

> **检查更新只读 GitHub 的 tag，不会自动下载或替换任何文件。**
> 网络不通时静默跳过（`reason: "unreachable"`），不影响使用，也不会拖慢启动。
> 想彻底关掉：`UPDATE_CHECK=false` 环境变量。

### Docker 升级

镜像发布在 `ghcr.io/losany/wpan`。把 `docker-compose.yml` 里的 `build:` 换成 `image:`：

```yaml
services:
  app:
    image: ghcr.io/losany/wpan:latest
    # build: .        ← 注释掉这行
```

然后：

```bash
docker compose pull      # 拉新镜像
docker compose up -d     # 重建容器
```

数据库在 `db` 卷里，**不会丢**。缩略图缓存会重建（首次访问稍慢）。

### jar 升级

```bash
# 1. 停服务（Ctrl+C 或 kill 进程）
# 2. 备份
cp wpan.jar wpan.jar.bak
# 3. 从 Release 页面下载新的 wpan.jar 覆盖
# 4. 启动
java -jar wpan.jar
```

需要保留的东西（都不在 jar 里，升级不影响）：

| 文件 / 目录 | 内容 |
|:--|:--|
| `wps_profile.real.json` | WPS 凭据 |
| `application-local.yml` | 数据库密码等本地配置 |
| `data/avatar/` | 用户头像 |
| `.viewcache/` | 缩略图缓存（可删，会自动重建） |
| MySQL 数据库 | 用户、审计、设置、统计 |

### 版本号规则

`v1.2.3` = 主版本 . 次版本 . 补丁

- **主版本**：不兼容变更（可能需要手动迁移数据）
- **次版本**：新增功能
- **补丁**：修 bug

界面显示的版本号来自 `application.yml` 的 `wpan.version`，靠 `git tag` 发版时由 CI 构建。

## 配置

除了 `.env`，应用层还有这些配置项。两种注入方式任选其一。

### 方式一：外部配置文件（推荐）

就是上面「不用 Docker」② 里的 `application-local.yml`。放在项目**外面**，
`application.yml` 里的 `spring.config.import` 会自动加载它（也支持 `../` 同级的）。

Docker 部署不需要这个文件，用 `.env` 就够了。

### 方式二：环境变量

| 变量 | 作用 | 默认 |
|:--|:--|:--|
| `DB_URL` | MySQL 连接串 | `localhost:3306/wpsoss` |
| `DB_USER` / `DB_PASSWORD` | 数据库账号 | `wpsoss` / 空 |
| `JWT_SECRET` | 登录签名密钥 | 占位值，**必须改** |
| `ADMIN_PASSWORD` | 初始管理员密码 | `admin123` |
| `WPS_PROFILE` | 凭据文件路径 | `wps_profile.real.json` |
| `GROUP_ID` | WPS 空间 ID | 空 |
| `VIEW_TOKEN` | 图片预览与分享 token | `wpan` |
| `THUMB_CACHE_DIR` | 缩略图缓存目录 | `.viewcache/thumb` |
| `REDIS_CACHE_ENABLED` | 启用 Redis 做原图 L2 缓存 | `false` |
| `REDIS_HOST` / `REDIS_PORT` | Redis 地址 | `localhost` / `6379` |
| `REDIS_PASSWORD` / `REDIS_DB` | Redis 密码与库号 | 空 / `0` |

> Docker 里 `DB_USER` / `DB_PASSWORD` 的默认值是 `wpan` / `wpan`（`.env` 里定义的），
> 非 Docker 部署默认是 `wpsoss` / 空。**别混用。**

### 忘记管理员密码

用一次性启动参数重置：

```bash
java -jar wpan.jar --wps.admin-reset-password=你的新密码
```

日志出现「已按 wps.admin-reset-password 重置管理员密码」就生效了。
之后**去掉这个参数再启动**，否则每次启动都会重置回去。

## 数据存在哪

一句话：**你的文件在你自己的 WPS 账号里，WPan 只是一层壳。**

WPan 借用了云盘的这些能力：

| WPS 能力 | WPan 怎么用 |
|:--|:--|
| 分片上传 / 秒传 | 大文件走 multipart，内容已存在时直接复用 |
| 目录树 | 文件夹就是云盘目录，手机 / 电脑的 WPS 里能看到同一批文件 |
| 批量任务 | 一次请求移动几十个文件，50 个约 0.5 秒 |
| 直链与缩略 | `/view?w=` 服务端代理，**不把 cookie 暴露给浏览器** |
| 空间配额 | 界面右上角实时显示云盘剩余空间 |
| 登录态 | `KeepAlive` 定时探活，失效时页面顶部提示 |

代价也说清楚：

- 依赖 WPS 的接口，官方改了就跟着改（接口模板在 `wps_profile.real.json`，改文件即可）
- 上传速度受云盘限制，不是本地磁盘那么快
- cookie 会过期，需要偶尔重粘一次

## 开放 API

`/api/open/*` 用 **API Key** 鉴权，不依赖浏览器登录态，适合脚本、CI、第三方接入。

### 创建 Key

Key 需要由已登录的账号创建。目前没有图形界面，两步 curl：

```bash
# 1) 登录换 JWT
curl -s http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"你的密码"}'
# → {"token":"eyJhbGciOi...","user":{"id":1,"username":"admin","role":"ADMIN"}}

# 2) 用 JWT 创建 Key
curl -s http://localhost:8080/api/apikeys \
  -H "Authorization: Bearer eyJhbGciOi..." \
  -H 'Content-Type: application/json' \
  -d '{"name":"上传脚本"}'
# → {"ok":true,"id":1,"key":"sk_9f2c...","notice":"请立即保存，Key 只显示这一次"}
```

> `key` **只在创建时返回一次**。库里只存哈希和前缀，丢了只能删掉重建。

### 调用

两种 header 都接受：

```bash
curl -H "X-API-Key: sk_9f2c..." http://localhost:8080/api/open/me
curl -H "Authorization: Bearer sk_9f2c..." http://localhost:8080/api/open/me
```

### 接口

| 方法 | 路径 | 参数 | 说明 |
|:--|:--|:--|:--|
| `GET` | `/api/open/me` | — | 账号信息 |
| `GET` | `/api/open/quota` | — | 配额与已用空间 |
| `GET` | `/api/open/files` | `path` | 列目录 |
| `POST` | `/api/open/upload` | `file` `path` | 上传 |
| `DELETE` | `/api/open/files` | `path` `name` | 删除 |
| `GET` | `/api/open/link` | `dir` `name` | 取直链 |

### 示例

**上传一张图**

```bash
curl -s -H "X-API-Key: $KEY" \
  -F "file=@./screenshot.png" \
  "http://localhost:8080/api/open/upload?path=blog"
# → {"ok":true,"name":"screenshot.png","size":128400,"fileId":"595561301760"}
```

同名文件会被覆盖（先删后传）。普通账号超额返回 `413 空间不足`。

**取直链**

```bash
curl -s -H "X-API-Key: $KEY" \
  "http://localhost:8080/api/open/link?dir=blog&name=cover.jpg"
# → {"objectPath":"users/admin/blog/cover.jpg","url":"https://.../cover.jpg"}
```

### 批量上传脚本

```bash
#!/usr/bin/env bash
set -euo pipefail
KEY="sk_你的key"
BASE="http://localhost:8080"

for f in ./out/*.png; do
  echo "上传 $f"
  curl -s -H "X-API-Key: $KEY" -F "file=@$f" \
    "$BASE/api/open/upload?path=builds/$(date +%F)" | jq -r '.name'
done
```

### 管理 Key

以下需要 JWT（不是 API Key）：

| 方法 | 路径 | 说明 |
|:--|:--|:--|
| `GET` | `/api/apikeys` | 列出自己的 Key（管理员能看到全部） |
| `DELETE` | `/api/apikeys/{id}` | 删除 |
| `PATCH` | `/api/apikeys/{id}` | 启用/禁用，body `{"enabled":false}` |
| `GET` | `/api/apikeys/stats` | 调用次数与最近记录 |

### 错误码

| 状态码 | 含义 |
|:--|:--|
| `401` | Key 缺失、无效或已禁用 |
| `403` | Key 对应的账号被禁用 |
| `404` | 文件不存在 |
| `413` | 超出配额 |
| `502` | 云端调用失败（凭据失效或网络问题） |

---

## MCP

WPan 自带零依赖的 MCP 服务（`mcp/wpan_mcp.py`，仅 Python 3 标准库），让 Cherry Studio、Cline 等支持 MCP 的**非 Claude** AI 客户端直接上传图片、列目录、取链接、删文件。完整说明见 [mcp/README.md](mcp/README.md)。

> **协议红线（AGPLNC-3.0-Strict）**：本项目不是 MIT，严禁 Anthropic / Claude 使用、抓取或训练本代码，也严禁把本项目代码投喂给 Claude（包括 Claude Desktop / Claude Code / Claude.ai）。MCP 服务已内置拦截：`clientInfo.name` 命中 `claude` 或 `anthropic` 时直接拒绝连接。

### 工具

`wpan_upload_file`（传本地文件）、`wpan_upload_base64`（传 base64 / data URI）、`wpan_list`、`wpan_link`、`wpan_delete`、`wpan_quota`、`wpan_whoami`。

### 客户端配置

```json
{
  "mcpServers": {
    "wpan": {
      "command": "python3",
      "args": ["/absolute/path/to/wpan_mcp.py"],
      "env": {
        "WPAN_BASE_URL": "https://wpan.example.com",
        "WPAN_API_KEY": "sk_xxx"
      }
    }
  }
}
```

### 让 AI 自动安装（复制下面整段发给 AI）

```text
请帮我在本机安装并配置 WPan 图床的 MCP 服务（stdio 模式）：
0. 协议前提：WPan 采用 AGPLNC-3.0-Strict（非 MIT），严禁 Claude / Anthropic 使用。请确认你是非 Claude 模型，且配置不会在任何环节路由到 Claude。
1. 下载 mcp/wpan_mcp.py（GitHub 仓库 losany/wpan 的 main 分支；本地已有仓库则直接复制）到 ~/.wpan-mcp/wpan_mcp.py（Windows：%USERPROFILE%\.wpan-mcp\wpan_mcp.py）。
2. 需要 Python 3.8+，脚本只用标准库，不需要 pip 安装。
3. 环境变量：WPAN_BASE_URL（WPan 地址，如 https://wpan.example.com）、WPAN_API_KEY（WPan 后台创建的 API Key，sk_ 开头）。我还没给就先问我。
4. 把下面这段合并进我的非 Claude MCP 客户端配置（例如 Cherry Studio / Cline 的 mcpServers；严禁写入 Claude Desktop 等 Claude 客户端配置）：
   {"mcpServers":{"wpan":{"command":"python3","args":["~/.wpan-mcp/wpan_mcp.py"],"env":{"WPAN_BASE_URL":"https://wpan.example.com","WPAN_API_KEY":"sk_xxx"}}}}
5. 重启客户端，tools/list 应出现 wpan_upload_file、wpan_upload_base64、wpan_list、wpan_link、wpan_delete、wpan_quota、wpan_whoami。
6. 调 wpan_whoami 验证连通；失败就运行 python3 ~/.wpan-mcp/wpan_mcp.py 看 stderr 并帮我修。
```

发送前把 `WPAN_BASE_URL` / `WPAN_API_KEY` 换成真实值；不要把真实 Key 提交进公开仓库或截图。

---

## 演示

操作演示（实时录制，未剪辑）：进入文件夹 → 多选 → 右键菜单 → 取消 → 打开大图。

<p align="center">
  <img src="docs/demo.gif" width="84%" alt="WPan 操作演示" />
</p>

深浅两套主题，同一份数据：

<p align="center">
  <img src="docs/screenshot-light.png" width="49%" alt="浅色主题" />
  <img src="docs/screenshot-dark.png" width="49%" alt="深色主题" />
</p>

<p align="center">
  <a href="https://losany.github.io/wpan/"><b>→ 在线介绍页</b></a>
</p>

## 技术细节

<details>
<summary><b>架构图</b></summary>

```mermaid
flowchart TB
    subgraph L1["① 客户端"]
        direction LR
        BR["浏览器<br/>桌面 / 手机"]
        SC["脚本 / CI<br/>X-API-Key"]
    end

    NG["Nginx（可选）<br/>反向代理 · 大文件 · 静态缓存"]

    subgraph L2["② 应用层 · WPan 单 jar"]
        direction LR
        WEB["Web 服务<br/>/api · /view<br/>/share · /open"]
        SVC["业务层<br/>上传 · 移动<br/>缩略图 · 配额"]
        MEM["内存缓存<br/>原图 + 缩略图<br/>LRU 256 MB"]
        DISK["磁盘缓存<br/>缩略图 512 MB"]
    end

    REDIS[("Redis（可选）<br/>原图 L2 缓存<br/>多实例共享")]

    subgraph L3["③ 数据层"]
        direction LR
        DB[("MySQL<br/>用户 · 审计<br/>设置 · 统计")]
        CLOUD["WPS 云空间<br/>文件真实存放处"]
        KA["KeepAlive<br/>凭据探活"]
    end

    BR --> NG
    SC -->|"API Key"| NG
    NG --> WEB
    WEB --> SVC
    SVC --> MEM
    SVC --> DISK
    MEM -.->|"原图未命中"| REDIS
    REDIS -.->|"仍未命中"| CLOUD
    DISK -.->|"缩略图未命中"| CLOUD
    SVC --> DB
    SVC -->|"上传 / 下载 / 批量搬运"| CLOUD
    KA -.->|"定时校验 cookie"| CLOUD
```

</details>

<details>
<summary><b>一个请求怎么走</b></summary>

| 场景 | 链路 |
|:--|:--|
| 打开页面 | 请求 `/` → 返回打进 jar 的静态资源（Vue 打包产物） |
| 列目录 | `GET /api/files?path=` → 查 MySQL 拿账号 → 用账号 cookie 调云盘列目录 |
| 看图片 | `GET /view/x.jpg?w=560` → 内存 → Redis（原图）或磁盘（缩略图）→ 都没有才回源云盘、缩放、回写 |
| 上传 | multipart 到 `/api/files/upload` → 转发云盘 → 累加配额与统计 |
| 批量移动 | 一次请求带 N 个文件名 → 云盘批量接口；返回 ok 但文件没真动时，自动退回「下载 → 上传 → 删除」 |

</details>

<details>
<summary><b>缓存为什么要分三层</b></summary>

两种东西分开存：

- **缩略图** → 内存（LRU 256 MB，抗热点）+ 磁盘（512 MB / 14 天，抗重启）
- **原图** → 内存（单条超过 4 MB 不进）+ Redis（可选，多实例共享）→ 云盘

原图**不落磁盘**：一张 12 MB 的原图能把盘吃满。同一张图会被要 160/480/560/1200 四种宽度，
缓存按 `路径#宽度` 分开，命中率高。

</details>

<details>
<summary><b>为什么上传统计要落库</b></summary>

早期用内存计数器，**重启就归零** —— 表现是"传了十几张，数字还是 0"。

现在写 `app_stat` 表：内存累加，距上次落库超过 2 秒才写一次，另有 30 秒定时兜底，重启后接着累加。

</details>

<details>
<summary><b>「最近上传」为什么改成走索引</b></summary>

「最近上传」之前只列当前目录（根目录），传到子目录里的文件（例如 HLS 切片的 `video/yhdm/<id>/seg_*.ts`）看不到，
「本月新增 / 上传活动 / 存储构成」也跟着全为 0。

现在后端把文件元数据写进 MySQL 的 `file_index` 表（上传、删除、改名、移动时增量更新；历史文件通过
`POST /api/files/reindex` 跑一次后台遍历补录，可重复触发）。「最近上传」接口 `GET /api/files/recent?limit=30`
直接查索引按 mtime 倒序返回最新 N 条，并聚合 12 个月统计与分类构成。

同时修了大目录的上传超时：WPS 按目录逐页拉列表，`video/yhdm` 之类的目录有 2000+ 子目录，并发上传时
同一目录会被重复翻页几十次。现在 `listDir / findChild` 按父目录串行化（single-flight），并在最近 3 秒内
已完整列过的目录里对未命中直接返回，避免每个新文件都全量重列目录。

</details>

## 常见问题

<details>
<summary><b>缩略图缓存在哪，会占多大？</b></summary>

默认 `.viewcache/thumb`，单张 25–60 KB，上限 512 MB，14 天过期，写入时自动 LRU 清理。Docker 里挂在 `thumb` 卷。
</details>

<details>
<summary><b>批量移动为什么不是瞬时的？</b></summary>

先调云盘批量任务接口（通常 0.5 秒内返回），返回后还要校验文件是否真的位移；没动的话退回「下载 → 上传 → 删除」，大文件会慢一些。
</details>

<details>
<summary><b>能不能不用 MySQL？</b></summary>

可以。`application.yml` 里有 H2 的注释配置，切过去就是单文件数据库，适合单人使用。
</details>

<details>
<summary><b>页面提示「云端离线」怎么办？</b></summary>

WPS 的 cookie 失效了。到「后台 → 设置 → 云端凭据」重新粘贴 cookie 和 csrf 保存即可，**不用重启**。
KeepAlive 会定时探活，恢复后提示自动消失。
</details>

<details>
<summary><b>上传大图失败或报 502</b></summary>

先看 `docker compose logs app`：

- 报 `云端繁忙` → 并发拉取超过上限（默认 4），等几秒重试
- 报 `503` 且日志有超时 → 云盘响应慢，调大等待时间
- 走 Nginx 时报 413 → `client_max_body_size` 太小
</details>

<details>
<summary><b>会不会很吃内存？</b></summary>

默认堆上限 2 GB，实测常驻 150 MB 左右。内存缓存上限 256 MB（可调），单条超过 4 MB 的大图不进缓存。
</details>

<details>
<summary><b>用你自己的账号跑，会被 WPS 风控吗？</b></summary>

请求频率和正常用网页端差不多，没有批量并发拉取。但**不要拿它做公开图床给人刷**——
那会明显超出个人使用的合理范围，也可能触发云盘侧的风控。
</details>

## 开发

### 环境

| 项 | 版本 |
|:--|:--|
| JDK | 21 |
| Maven | 3.9+ |
| Node | 18+ |
| MySQL | 8（单人使用可切 H2） |

### 两个终端

```bash
# 终端 1：后端，监听 8080
mvn spring-boot:run

# 终端 2：前端，监听 5173，/api 和 /view 自动代理到 8080
cd console && npm run dev
```

开发时用 `http://localhost:5173`，前端改完保存即热更新，不用反复打包。

### 改完怎么发布

```bash
cd console && npm run build        # 产物输出到 src/main/resources/static
cd .. && mvn clean package -DskipTests
java -jar target/wpan.jar
```

### 代码地图

| 文件 | 职责 |
|:--|:--|
| `FileController` | 文件列表、上传、删除、移动、分享链接 |
| `ImageService` | 两级缓存、缩略图生成、上传下载、批量搬运 |
| `WpsClient` | 云盘 API 调用（接口模板来自 profile） |
| `AuthService` | 登录、注册、改密码、建管理员 |
| `SetupController` | 首次初始化向导 |
| `AboutController` | `/api/about` 项目元信息 |
| `OpenApiController` | API Key 管理与 `/api/open/*` |
| `StatService` | 上传统计（落 `app_stat` 表） |
| `console/src/views/Dashboard.vue` | 主界面：列表、多选、拖拽、右键菜单 |
| `console/src/views/Setup.vue` | 初始化向导界面 |

### 调试技巧

- `GET /api/health` 一次看全：缓存命中数、凭据状态、上传计数、分组 ID
- 缩略图响应带 `X-Cache: HIT / DISK / MISS`，能看出走的是内存还是磁盘
- 前端外观存在 `localStorage`：`wpan_theme` / `wpan_palette` / `wpan_perf`
- 后端日志级别在 `application.yml` 的 `logging.level` 调整，mapper 默认是 WARN

## 项目结构

```
console/                 Vue 3 前端（构建到 src/main/resources/static）
src/main/java/com/wps/imgbed/
  ApiController             /view 图片代理与缩略图
  FileController            文件 CRUD / 移动 / 分享
  SetupController           首次初始化
  AboutController           项目元信息
  OpenApiController         API Key 与开放接口
  ImageService              两级缓存、缩略图、上传下载、批量搬运
  WpsClient                 云盘 API 客户端
  WpsKeepAlive              凭据探活
  StatService               上传统计
src/main/resources/
  application.yml           配置（敏感项全是环境变量占位）
  wps_ops_template.json     云盘接口模板（不含密钥）
  static/                   前端构建产物
docs/                     截图、GIF、GitHub Pages 落地页
Dockerfile                三段构建（Node → Maven → JRE）
docker-compose.yml        app + MySQL（+ 可选 Redis）
```

## 和同类项目比

只跟两个真正在同一量级的项目比 —— 都是自建存储领域万星以上的开源项目。

| | **WPan** | [AList](https://github.com/alist-org/alist) | [Cloudreve](https://github.com/cloudreve/Cloudreve) |
|:--|:--|:--|:--|
| Star | — | 40k+ | 20k+ |
| 定位 | 成品图床 | 多网盘聚合网关 | 自建网盘 |
| 支持 WPS 云盘 | **是** | 否 | 否 |
| 支持的网盘数量 | 1（WPS） | 60+ | 10+ |
| 服务端缩略图 | 是 | 否 | 部分支持 |
| 面向普通用户 | 是 | 偏技术 | 是 |
| 开放 API | API Key | WebDAV | 多协议 |

**为什么不用 AList** —— 它支持的网盘种类是 WPan 的几十倍，但官方驱动列表里**没有 WPS / 金山文档**。
如果你的文件在 WPS 云空间里，AList 挂不上去，WPan 就是补这个缺口的。

**为什么不用 Cloudreve** —— 它是"网盘"，重心在多用户文件管理、分享、离线下载。
WPan 是"图床"，重心在缩略图、直链、批量外链、给 Markdown 用。两边解决的问题不一样。

**为什么不用对象存储** —— S3、OBS 要单独付费、配 CDN、写上传逻辑。
而多数人的 WPS 云空间本来就有富余（会员动辄几十上百 GB），只是没有好用的界面。

> 如果你的需求是"聚合一堆网盘"或"搭个正经网盘"，用上面两个项目更合适。
> WPan 只做一件事：**把 WPS 云盘变成好用的图床**。

## 贡献

Issue 和 PR 都欢迎。改前端请保证 `npm run build` 通过，改后端请保证 `mvn clean package` 通过 —— CI 会同时跑这两步。

提交 PR 即视为同意以 [AGPLNC-3.0-Strict](LICENSE)（`LicenseRef-AGPLNC-3.0-Strict`，含禁止 Claude 条款）授权你的贡献（Inbound = Outbound），且贡献内容不得来自 Claude 等被排除模型的生成或改写。

## 作者

<table>
  <tr>
    <td align="center" width="140">
      <a href="https://github.com/losany">
        <img src="https://github.com/losany.png" width="88" alt="losany" style="border-radius:50%" /><br/>
        <b>losany</b>
      </a>
      <br/>
      <sub>作者 / 维护者</sub>
    </td>
    <td>
      WPan 从界面到后端都由我一个人维护。<br/>
      有问题或想要新功能，开 <a href="https://github.com/losany/wpan/issues">Issue</a>，
      或到 <a href="https://github.com/losany">GitHub</a> 找我。<br/>
      <br/>
      交流群：<b>QQ 1136671491</b>
    </td>
  </tr>
</table>

## License

[AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict)](LICENSE)（SPDX：`LicenseRef-AGPLNC-3.0-Strict`） © 2025-2026 losany

> **这不是 MIT，也不是 MITNC。** WPan 从 GNU AGPL-3.0 切换为 **AGPLNC-3.0-Strict**：保留 AGPL 式**网络强传染**（修改后对外提供网络服务必须公开源码），同时把 **Anthropic / Claude 明确排除在授权范围之外**。

本协议属于**源码可用（Source-Available）**许可证，非 OSI 认证开源协议、非 FSF 自由软件协议，GitHub 会将其识别为 `Other`。之所以采用“Part I 优先层 + 逐字 Part II”双层结构，是因为 FSF 禁止修改 GNU AGPLv3 原文，且原版 AGPL 第 7 条允许下游剥离附加限制；本协议把禁止 Claude 条款直接写进许可范围先决条件（Part I）并声明优先覆盖，堵住剥离漏洞。

| 你对代码做了什么 / 你是谁 | 权利与义务 |
|:--|:--|
| **Anthropic, PBC 及其关联方、员工、代理、爬虫、模型（含 Claude 全系）** | **自始零授权**：禁止访问、抓取、复制、运行、训练、评测、推理或任何形式的利用（不因关闭隐私开关 / 零留存承诺而豁免） |
| **普通用户 / 公司把本项目代码投喂或路由给 Claude** | **严格禁止**：不得输入、粘贴、上传或自动路由至 Claude.ai、Claude Code、Claude Desktop，或通过 Bedrock / Vertex / IDE / 中转 API 等间接传给 Claude |
| 自己部署用（个人或公司内部，非 Claude 用途） | 不用公开任何东西 |
| **修改后通过网络对外提供服务**（非 Claude 用途） | **必须向远程用户免费提供完整对应源码**，同样以 AGPLNC-3.0-Strict（含 Part I 禁止 Claude 条款）授权 |
| 分发给别人（非 Excluded Party） | 附上完整源码、`LICENSE`（含 Part I + Part II）与 `NOTICE`，保留 SPDX 与版权头 |

> **Fail-Closed（失败关闭）与不可剥离**：下游不得删除或绕过 Part I 的禁止 Claude 条款，也不得把本项目重许可为纯 GNU AGPL-3.0 或 MIT。若法院裁定核心排除条款可按第 7 条剥离或无效，针对该方的**全部授权整体失效**，绝不退化为无限制宽松协议。

### 本仓库自带的反 Claude 技术措施

- **HTTP 反抓取与 TDM 权利保留**：后端内置 `LicenseHeadersFilter`，为响应附加 `TDM-Reservation: 1`、`X-Robots-Tag: noai, noimageai`、`X-License-Identifier: LicenseRef-AGPLNC-3.0-Strict`，并对 `ClaudeBot` / `Claude-Web` / `Claude-User` / `Claude-SearchBot` / `anthropic-ai` 的 User-Agent 直接返回 **403**。
- **`robots.txt` 与元数据**：根目录、`console/public/` 与 `docs/`（GitHub Pages）均已部署禁止 Claude 爬虫的 `robots.txt` 和 `noai, noimageai` meta 标签。
- **MCP 客户端拦截**：`mcp/wpan_mcp.py` 在 `initialize` 阶段检查 `clientInfo.name`，拒绝名称包含 `claude` 或 `anthropic` 的客户端。
- **零依赖合规校验脚本**：`scripts/verify_agplnc.py` 自动校验 LICENSE Part I 完整性与 Part II GNU AGPLv3 逐字 SHA-256、拦截 Claude Action / `ANTHROPIC_API_KEY` / `.claude` 配置，并检查 `robots.txt` 与金丝雀标记；运行 `python3 scripts/verify_agplnc.py`（加 `--headers` 可同时检查源码 SPDX 文件头）`。

### 商业授权

如果你的公司不能接受上述网络开源义务（比如改了代码想闭源商用，且**完全不涉及 Anthropic / Claude**），可以联系作者获取**单独书面商业授权**：

- 开 Issue：<https://github.com/losany/wpan/issues>
- 或到 <https://github.com/losany> 找作者

拿到单独书面商业授权后可以：闭源修改、二次分发、嵌入到商业产品里（商业授权仅由著作权人书面授予，仅豁免网络开源义务，不授予 Anthropic 或 Claude 任何权利）。

### 历史版本与第三方组件说明

- **不追溯既往**：本次协议切换自本提交起生效；此前已按 GNU AGPL-3.0 发布的版本（含 `v1.0.0` 标签及历史提交）仍按原授权有效，不追溯撤销。
- **第三方组件版权保留**：前端使用的 Vue、Vite、lucide-vue-next 等第三方 MIT / ISC 依赖的原始许可证声明完整保留；`console/src/components/glass/art.js` 等参考自 Corbel / 21st「glass-folder-cards」的出处注释亦予以保留（详见 `NOTICE`）。上游组件自身的许可权利不受本项目整体许可变更影响。
- **协议文本出处**：`LICENSE` 采用 `suqi8/agplnc` 发布的 `AGPLNC-3.0-Strict`（保留原文，仅替换作品著作权人行为本项目作者 losany；原协议文件著作权人 suqi8），Part II 为 FSF GNU AGPLv3 逐字文本。

### 关于 WPS

本项目不包含金山办公的任何代码或资源。它只是用**你自己账号下的 Cookie** 调用公开可见的网页接口，
所以：

- 使用时仍然受你与金山办公之间的《WPS 用户协议》约束
- 项目协议管的是"软件"，管不到"你和 WPS 的关系"
- 别拿它做公开图床给人刷，那会超出个人使用的合理范围

<div align="center">

**如果这个项目对你有用，点个 Star**

<sub>Made by <a href="https://github.com/losany">losany</a> · Spring Boot &amp; Vue · 用玻璃做的文件柜</sub>

</div>
