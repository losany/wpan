<div align="center">

<img src="docs/logo-256.png" width="120" alt="WPan logo" />

# WPan

**把 WPS 云空间变成你自己的图床**

不用买对象存储 · 单 jar 部署 · 玻璃拟态界面

[![GitHub](https://img.shields.io/badge/losany%2Fwpan-181717?logo=github&logoColor=white)](https://github.com/losany/wpan)
[![Made by](https://img.shields.io/badge/made%20by-losany-569cd6)](https://github.com/losany)
[![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3-4FC08D?logo=vuedotjs&logoColor=white)](https://vuejs.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)](https://www.mysql.com/)
[![Docker](https://img.shields.io/badge/Docker-ready-2496ED?logo=docker&logoColor=white)](docker-compose.yml)
[![License](https://img.shields.io/badge/License-Noncommercial-orange)](LICENSE)

[在线预览](https://losany.github.io/wpan/) · [3 分钟跑起来](#3-分钟跑起来) · [部署](#部署详解) · [配置](#配置) · [开放 API](#开放-api) · [常见问题](#常见问题)

<br/>

<p align="center">
  <img src="docs/screenshot-light.png" width="49%" alt="浅色主题" />
  <img src="docs/screenshot-dark.png" width="49%" alt="深色主题" />
</p>

<p align="center"><sub>浅色 / 深色两套主题，同一份数据 · 示例照片来自 <a href="https://picsum.photos">Lorem Picsum</a></sub></p>

<br/>

<p align="center">
  <img src="docs/demo.gif" width="82%" alt="WPan 操作演示：进入文件夹、多选、右键菜单、查看大图" />
</p>

<p align="center"><sub>进入文件夹 → 多选两张 → 右键菜单 → 取消选择 → 打开大图（实时录制，未剪辑）</sub></p>

<p align="center">
  <a href="https://losany.github.io/wpan/"><b>→ 打开在线介绍页</b></a>
</p>

</div>

---

## 这是什么

**WPan 是一个图床**：图片（或任何文件）传进来，存在**你自己的 WPS 云空间**里，然后给你一条能直接用的链接。

它填的是一个具体的空档：

- WPS 会员送的几十上百 GB 云空间，平时只拿来放文档，基本闲置
- 买对象存储（阿里云 OSS、腾讯 COS）要花钱、要配 CDN、还要自己写上传逻辑
- 现成的开源图床（Lsky Pro、Chevereto）都要求 **S3 或本地磁盘**，挂不上网盘

所以 WPan 的做法是：**把 WPS 云盘当成 S3 用**，外面套一层能用的界面。

> 文件真实存在你自己的 WPS 账号下，打开手机或电脑的 WPS 也能看到同一批文件。
> WPan 不复制、不转存、不占用额外空间，它只是给云盘加了个"图床外壳"。

## 能做什么

### 日常使用

| 你想做的事 | WPan 里怎么做 |
|:--|:--|
| 传图 | 拖拽 / 点击选择 / 多选，一次传一批；默认单文件 20 MB（可改） |
| 拿链接 | 每张图有三种格式：直链、Markdown、HTML，点一下复制 |
| 看图 | 点开大图，能缩放、旋转、左右切换、看原图直链 |
| 整理文件 | 建文件夹、多选、拖拽移动、右键菜单、批量删除 |
| 找东西 | 按类型筛选（图片/文档/视频/音频/压缩包）、按名称搜索 |
| 分享 | 生成分享页，访客不用注册就能看图 |
| 手机上看 | 响应式布局，浅色深色跟随系统 |
| 电脑卡 | 点一下「性能模式」，关掉所有毛玻璃效果，低端机也流畅 |

### 技术特性

| 特性 | 说明 |
|:--|:--|
| 缩略图 | 服务端按需缩放，同一张图要 160 / 480 / 560 / 1200 四种宽度就存四份 |
| 缓存 | 缩略图存「内存 + 磁盘」，重启不丢；原图存「内存 → Redis（可选）→ 云盘」 |
| 批量操作 | 移动 / 删除一次请求处理 N 个文件，50 个约 0.5 秒 |
| 权限 | JWT 登录 + 角色（管理员 / 普通用户）+ 每人配额 + 审计日志 |
| 开放接口 | API Key 鉴权的 REST，脚本和第三方可直接调用 |
| 部署 | 一个 jar 或一条 `docker compose up`，依赖只有一个 MySQL |
| 界面上限 | 几千张图的目录也不卡：分段渲染 + 视口外跳过绘制 |

## 3 分钟跑起来

前提：装好 **Docker** 和 **Docker Compose v2**。

```bash
# 1. 拿代码
git clone https://github.com/losany/wpan.git && cd wpan

# 2. 生成配置
cp .env.example .env
```

打开 `.env`，**至少改这两行**（其余可以先不动）：

```ini
JWT_SECRET=随便一串够长的随机字符
ADMIN_PASSWORD=你要用的管理员密码
```

```bash
# 3. 启动（第一次会构建镜像，3~6 分钟）
docker compose up -d --build
```

浏览器打开 **http://localhost:8080**，用 `admin` + 你刚设的密码登录。

> **没有 WPS 凭据也能先跑起来** —— 界面可以浏览，只是传图会失败。
> 凭据在登录后的「后台 → 设置 → 云端凭据」里填，或者初始化向导第二步就填。

怎么拿到 WPS 凭据：浏览器登录 <https://drive.kdocs.cn> → F12 → Network → 随便点一个请求 → 复制整个 `Cookie` 请求头，以及页面里的 `csrf` 值。

## 首次打开

服务起来后，打开 `http://localhost:8080`：

- **数据库里还没有账号** → 自动跳到 `/#/setup` 初始化向导
- **已经有账号** → 正常的登录页

向导分三步：

| 步骤 | 内容 | 能否跳过 |
|:--|:--|:--|
| 1. 运行环境 | 自动检测数据库连通性、云盘凭据状态（只读展示） | — |
| 2. WPS 凭据 | 粘 cookie、csrf、空间 ID | 可以，之后在后台补 |
| 3. 超级管理员 | 设置用户名和密码 | 不行 |

提交后会自动生成 `wps_profile.real.json`（内置的 22 个接口模板 + 你填的 4 项凭据），
然后**热加载生效，不用重启**。

> 向导只能用一次：`/api/setup/init` 检测到已有账号后一律返回 `409`。

## 部署详解

### Docker（推荐）

#### 前置条件

| 项 | 要求 |
|:--|:--|
| Docker | 24.0+ |
| Docker Compose | v2（命令是 `docker compose`，不是老的 `docker-compose`） |
| 内存 | 2 GB 以上（MySQL 约 400 MB，应用约 600 MB） |
| 磁盘 | 1 GB 起，文件存在云盘里不占本地 |

#### 完整步骤

**① 获取代码**

```bash
git clone https://github.com/losany/wpan.git
cd wpan
```

**② 准备配置**

```bash
cp .env.example .env
```

`.env` 里所有变量：

| 变量 | 作用 | 默认 |
|:--|:--|:--|
| `APP_PORT` | 对外端口 | `8080` |
| `MYSQL_ROOT_PASSWORD` | MySQL root 密码 | `root` |
| `DB_USER` / `DB_PASSWORD` | 应用连库用的账号 | `wpan` / `wpan` |
| `JWT_SECRET` | 登录令牌签名密钥 | 占位值，**必须改** |
| `ADMIN_PASSWORD` | 初始管理员密码 | `admin123` |
| `VIEW_TOKEN` | 图片预览 / 分享链接的固定 token | `wpan` |
| `GROUP_ID` | WPS 空间 ID，留空则读凭据文件 | 空 |
| `REDIS_CACHE_ENABLED` | 是否用 Redis 做原图缓存 | `false` |

**③ 放网盘凭据（可选）**

把 `wps_profile.real.json` 放到项目根目录，然后编辑 `docker-compose.yml`，取消这行注释：

```yaml
    volumes:
      - thumb:/data/thumb
      - ./wps_profile.real.json:/data/wps_profile.json:ro   # ← 取消注释
```

没有这个文件也能启动，只是传图会失败；登录后可以在后台补。

**④ 启动**

```bash
docker compose up -d --build
```

首次会构建镜像（3~6 分钟）并初始化 MySQL。**表结构由应用自动创建，不需要导入 SQL。**

**⑤ 验证**

```bash
docker compose ps                  # db 和 app 都应是 running / healthy
docker compose logs -f app         # 看到 Started WpanApplication 就绪
curl http://localhost:8080/api/health
```

#### 数据在哪

| 卷 | 挂载点 | 内容 |
|:--|:--|:--|
| `db` | `/var/lib/mysql` | MySQL 数据（用户、审计、设置、统计） |
| `thumb` | `/data/thumb` | 缩略图缓存，512 MB 上限，删掉会自动重建 |

**图片本体不在容器里** —— 它们在你的 WPS 云空间。

#### 日常运维

```bash
docker compose logs -f app        # 实时日志
docker compose restart app        # 只重启应用
docker compose down               # 停止（数据保留）
docker compose down -v            # 停止并删除数据卷（不可恢复）
docker compose up -d --build      # 改完代码重新构建
```

备份只需要备份 `db` 卷：

```bash
docker run --rm -v wpan_db:/data -v $(pwd):/backup alpine \
  tar czf /backup/wpan-db-$(date +%F).tar.gz -C /data .
```

#### 用 Redis（可选）

Redis 的作用是**原图的 L2 缓存** —— 多实例部署时，几个实例能共享同一份热图。

```bash
docker compose --profile cache up -d
```

然后在 `.env` 里打开：

```ini
REDIS_CACHE_ENABLED=true
REDIS_HOST=redis
```

默认不启用，单实例部署用内存缓存就够。

#### 挂域名（Nginx）

两个容易踩的点：**上传体积** 和 **超时时间**。

```nginx
server {
    listen 80;
    server_name wpan.example.com;
    client_max_body_size 100m;          # 不设这个，大图上传会被 Nginx 直接 413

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

想让 Nginx 帮忙缓存缩略图：

```nginx
location /view/ {
    proxy_pass http://127.0.0.1:8080;
    proxy_cache_valid 200 7d;
    expires 7d;
    add_header Cache-Control "public";
}
```

#### 排错

| 现象 | 原因 / 解决 |
|:--|:--|
| 端口被占用 | 改 `.env` 的 `APP_PORT`，或先 `docker compose down` |
| app 一直重启 | `docker compose logs app` 看报错。常见是 `DB_PASSWORD` 和 `MYSQL_ROOT_PASSWORD` 搞混，或旧 `db` 卷里的密码不匹配 → `docker compose down -v` 重建 |
| 健康检查 unhealthy | `/api/health` 能返回 200 但 `wpsAuth` 是 fail → 凭据没挂上，登录后在后台补 |
| 上传 413 | Nginx 的 `client_max_body_size` 太小 |

### 不用 Docker（本地运行）

需要 **JDK 21 · Maven 3.9+ · Node 18+ · MySQL 8**（库名 `wpsoss`）。

```bash
# 后端
mvn clean package -DskipTests
java -jar target/wpan.jar

# 前端（改界面时才需要）
cd console && npm install && npm run build && cd ..
```

`clean` 不能省，原因见 [开发](#开发) 章节。

Windows 上可以直接双击 `start.bat`：它会检查配置 → 按需构建 → 自动开浏览器。

## 配置

密钥不进仓库。两种注入方式，任选其一。

### 方式一：项目外配置文件

复制 `application-local.example.yml` 到项目**外面**，改名 `application-local.yml`：

```yaml
spring:
  datasource:
    password: 你的数据库密码

wps:
  group-id: "空间 ID"
  jwt-secret: "一串足够长的随机字符串"
  admin-password: 你的新密码
```

应用启动时会自动加载（`application.yml` 里的 `spring.config.import` 指向了它）。

### 方式二：环境变量

| 变量 | 作用 | 默认 |
|:--|:--|:--|
| `DB_URL` | MySQL 连接串 | `localhost:3306/wpsoss` |
| `DB_USER` / `DB_PASSWORD` | 数据库账号 | `wpsoss` / 空 |
| `GROUP_ID` | WPS 空间 ID | 空 |
| `VIEW_TOKEN` | 图片预览与分享 token | `wpan` |
| `JWT_SECRET` | 登录签名密钥 | 占位值，**必须改** |
| `ADMIN_PASSWORD` | 初始管理员密码 | `admin123` |
| `WPS_PROFILE` | 凭据文件路径 | `wps_profile.real.json` |
| `THUMB_CACHE_DIR` | 缩略图缓存目录 | `.viewcache/thumb` |
| `REDIS_CACHE_ENABLED` | 启用 Redis 做原图 L2 缓存 | `false` |
| `REDIS_HOST` / `REDIS_PORT` | Redis 地址 | `localhost` / `6379` |
| `REDIS_PASSWORD` / `REDIS_DB` | Redis 密码与库号 | 空 / `0` |

### 忘记管理员密码

用一次性启动参数重置：

```bash
java -jar wpan.jar --wps.admin-reset-password=你的新密码
```

日志出现「已按 wps.admin-reset-password 重置管理员密码」就生效了，
之后**去掉这个参数再启动**，否则每次启动都会重置回去。

## 数据存在哪

一句话：**你的文件在你自己的 WPS 账号里，WPan 只是一层壳。**

具体来说，WPan 借用了 WPS 云盘的这些能力：

| WPS 能力 | WPan 怎么用 |
|:--|:--|
| 分片上传 / 秒传 | 大文件走 multipart，内容已存在时直接复用 |
| 目录树 | 文件夹就是云盘目录，手机 / 电脑的 WPS 里能看到同一批文件 |
| 批量任务 | 一次请求移动几十个文件，50 个约 0.5 秒 |
| 直链与缩略 | `/view?w=` 服务端代理，不把 cookie 暴露给浏览器 |
| 空间配额 | 界面右上角实时显示云盘剩余空间 |
| 登录态 | `KeepAlive` 定时探活，cookie 失效时页面顶部会提示 |

**所以：不用买 OSS、不用配 CDN、不用管备份** —— 空间是你自己的，数据也在你自己账号下。

代价也说清楚：

- 依赖 WPS 的接口，官方改了就跟着改（凭据和接口模板都放在 `wps_profile.real.json` 里，改文件即可）
- 上传速度受云盘限制，不是本地磁盘那么快
- cookie 会过期，过期后需要重新粘一次

## 开放 API

`/api/open/*` 是一组用 **API Key** 鉴权的接口，不依赖浏览器登录态，适合脚本、CI、第三方接入。

### 1. 创建 Key

Key 必须由已登录的账号创建。目前没有图形界面，用 curl 走两步：

```bash
# 第一步：登录换 JWT
curl -s http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"你的密码"}'
```

```json
{ "token": "eyJhbGciOi...", "user": { "id": 1, "username": "admin", "role": "ADMIN" } }
```

```bash
# 第二步：用 JWT 创建 Key
curl -s http://localhost:8080/api/apikeys \
  -H "Authorization: Bearer eyJhbGciOi..." \
  -H 'Content-Type: application/json' \
  -d '{"name":"上传脚本"}'
```

```json
{
  "ok": true,
  "id": 1,
  "name": "上传脚本",
  "key": "sk_9f2c...（40 位）",
  "notice": "请立即保存，Key 只显示这一次"
}
```

> `key` 字段**只在创建时返回一次**。数据库里只存哈希和前缀（`sk_9f2c...`），丢了只能删掉重建。

### 2. 调用方式

两种 header 都接受：

```bash
curl -H "X-API-Key: sk_9f2c..." http://localhost:8080/api/open/me
curl -H "Authorization: Bearer sk_9f2c..." http://localhost:8080/api/open/me
```

### 3. 接口一览

| 方法 | 路径 | 参数 | 说明 |
|:--|:--|:--|:--|
| `GET` | `/api/open/me` | — | 当前 Key 对应的账号信息 |
| `GET` | `/api/open/quota` | — | 配额与已用空间 |
| `GET` | `/api/open/files` | `path` | 列出目录（递归，含子目录） |
| `POST` | `/api/open/upload` | `file`(multipart) `path` | 上传文件 |
| `DELETE` | `/api/open/files` | `path` `name` | 删除文件 |
| `GET` | `/api/open/link` | `dir` `name` | 取直链 |

### 4. 示例

**查账号**

```bash
curl -s -H "X-API-Key: $KEY" http://localhost:8080/api/open/me
```

```json
{
  "id": 1, "username": "admin", "displayName": "管理员",
  "role": "ADMIN", "quotaBytes": 10737418240, "usedBytes": 421000000,
  "unlimited": true, "rootDir": "users/admin"
}
```

**查配额**

```bash
curl -s -H "X-API-Key: $KEY" http://localhost:8080/api/open/quota
```

```json
{ "unlimited": false, "quotaBytes": 536870912, "usedBytes": 42100000, "freeBytes": 494770912 }
```

`unlimited: true` 表示管理员账号，没有配额上限。

**列目录**

```bash
curl -s -H "X-API-Key: $KEY" "http://localhost:8080/api/open/files?path=blog"
```

```json
{
  "path": "blog",
  "count": 2,
  "items": [
    { "name": "cover.jpg", "size": 812345, "dir": false, "mtime": 1764800000 },
    { "name": "2025", "size": 0, "dir": true, "mtime": 1764700000 }
  ]
}
```

`path` 相对于账号根目录，留空就是根。

**上传**

```bash
curl -s -H "X-API-Key: $KEY" \
  -F "file=@./screenshot.png" \
  "http://localhost:8080/api/open/upload?path=blog"
```

```json
{ "ok": true, "name": "screenshot.png", "size": 128400, "fileId": "595561301760" }
```

同名文件会被覆盖（先删后传）。普通账号超额会返回 `413 空间不足`。

**删除**

```bash
curl -s -X DELETE -H "X-API-Key: $KEY" \
  "http://localhost:8080/api/open/files?path=blog&name=old.png"
```

```json
{ "ok": true, "freed": 812345 }
```

**取直链**

```bash
curl -s -H "X-API-Key: $KEY" \
  "http://localhost:8080/api/open/link?dir=blog&name=cover.jpg"
```

```json
{
  "name": "cover.jpg", "size": 812345,
  "objectPath": "users/admin/blog/cover.jpg",
  "url": "https://.../cover.jpg"
}
```

### 5. 一个能用的批量上传脚本

```bash
#!/usr/bin/env bash
set -euo pipefail
KEY="sk_你的key"
BASE="http://localhost:8080"

for f in ./out/*.png; do
  echo "上传 $f"
  curl -s -H "X-API-Key: $KEY" \
    -F "file=@$f" \
    "$BASE/api/open/upload?path=builds/$(date +%F)" | jq -r '.name'
done
```

### 6. 管理 Key

以下需要 JWT（不是 API Key）：

| 方法 | 路径 | 说明 |
|:--|:--|:--|
| `GET` | `/api/apikeys` | 列出自己的 Key（管理员能看到全部） |
| `DELETE` | `/api/apikeys/{id}` | 删除 |
| `PATCH` | `/api/apikeys/{id}` | 启用/禁用，body `{"enabled":false}` |
| `GET` | `/api/apikeys/stats` | 调用次数、最近调用记录 |

### 7. 错误码

| 状态码 | 含义 |
|:--|:--|
| `401` | Key 缺失、无效或已禁用 |
| `403` | Key 对应的账号被禁用 |
| `404` | 文件不存在 |
| `413` | 超出配额 |
| `502` | 云端调用失败（凭据失效或网络问题） |

## 技术细节

<details>
<summary><b>架构图（点击展开）</b></summary>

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
| 第三方调用 | `/api/open/*` + `X-API-Key`，绕过登录态，配额与审计照常记 |

</details>

<details>
<summary><b>缓存策略：为什么要两级</b></summary>

缩略图分两种存法：

- **内存（LRU，256 MB）**—— 抗热点，最常用的那几张一直在内存里
- **磁盘（512 MB，14 天）**—— 抗重启，服务重启后不用重新生成

原图**不落磁盘**，因为一张 12 MB 的原图会把盘子吃满；原图只走内存（单条超过 4 MB 就不进内存）和可选的 Redis。

同一张图会被要 160 / 480 / 560 / 1200 四种宽度，所以缓存按 `路径#宽度` 分开，命中率高。

</details>

<details>
<summary><b>为什么上传统计要落库</b></summary>

早期版本用内存里的计数器，**重启就归零** —— 表现是"传了十几张，数字还是 0"。

现在写到 `app_stat` 表：内存里累加，距上次落库超过 2 秒才写一次，另有 30 秒定时兜底，重启后接着累加。

</details>

## 常见问题

<details>
<summary><b>缩略图缓存在哪，会占多大？</b></summary>

默认 `.viewcache/thumb`，单张 25–60 KB，上限 512 MB，14 天过期，每次写入自动 LRU 清理。Docker 里挂在 `thumb` 卷。
</details>

<details>
<summary><b>批量移动为什么不是瞬时的？</b></summary>

先调云盘的批量任务接口（通常 0.5 秒内返回），返回后校验文件是否真的位移；如果没有，退回「下载 → 上传 → 删除」的兜底路径，大文件会慢一些。
</details>

<details>
<summary><b>能不能不用 MySQL？</b></summary>

可以。`application.yml` 里有 H2 的注释配置，切过去就是单文件数据库，适合单人使用。
</details>

<details>
<summary><b>页面右上角提示「云端离线」</b></summary>

说明 WPS 的 cookie 失效了。到「后台 → 设置 → 云端凭据」重新粘贴 cookie 和 csrf 保存即可，不用重启。
KeepAlive 会定时探活，恢复后提示自动消失。
</details>

<details>
<summary><b>上传大图失败或报 502</b></summary>

先看 `docker compose logs app` 或后端日志：

- 报 `云端繁忙` → 并发拉取超过上限（默认 4），等几秒重试
- 报 `503` 且日志有超时 → 云盘响应慢，调大等待时间
- 走 Nginx 时先确认 `client_max_body_size` 够大，否则是 Nginx 直接扔 413
</details>

<details>
<summary><b>这东西会不会很吃内存？</b></summary>

默认堆上限 2 GB，实测跑起来常驻 150 MB 左右。内存缓存上限 256 MB（可调），单条超过 4 MB 的大图不进缓存。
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
cd console && npm run build       # 产物输出到 src/main/resources/static
cd .. && mvn clean package -DskipTests
java -jar target/wpan.jar
```

### 为什么必须 clean

`mvn package` 是增量构建，**不会删除** `target/classes` 里上一次的前端产物。
`static/assets` 下的 `index-*.js` 文件名带 hash，每次构建都变，不 clean 就会不断累积
（踩过一次：jar 里堆了 80 个历史 js，体积多出 7 MB）。

### 代码地图

| 文件 | 职责 |
|:--|:--|
| `FileController` | 文件列表、上传、删除、移动、分享链接 |
| `ImageService` | 两级缓存、缩略图生成、上传下载、批量搬运 |
| `WpsClient` | 云盘 API 调用（接口模板来自 profile） |
| `AuthService` | 登录、注册、改密码、建管理员 |
| `SetupController` | 首次初始化向导 |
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
  OpenApiController         API Key 与开放接口
  ImageService              两级缓存、缩略图、上传下载、批量搬运
  WpsClient                 云盘 API 客户端
  WpsKeepAlive              凭据探活
  StatService               上传统计
src/main/resources/
  application.yml           配置（敏感项全是环境变量占位）
  wps_ops_template.json     云盘接口模板（不含密钥）
  static/                   前端构建产物
docs/                     截图与 logo
Dockerfile                三段构建
docker-compose.yml        app + MySQL（+ 可选 Redis）
```

## 和同类项目比

| | **WPan** | AList | Lsky Pro | wps365-drive-gateway |
|:--|:--|:--|:--|:--|
| 支持 WPS 云盘 | 是 | 否 | 否 | 是 |
| 图形界面 | 玻璃拟态 · 深浅双主题 | 文件列表 | 图床面板 | 无 |
| 服务端缩略图 | 是（两级缓存） | 否 | 部分支持 | 无 |
| 批量移动 | 是（一次请求搬 N 个） | 是 | 否 | 无 |
| 开放 API | API Key | WebDAV | 部分 | S3 协议 |
| 形态 | 成品图床 | 网盘聚合 | 成品图床 | 协议网关 |

**为什么不用 AList** —— 它支持 50+ 种网盘（阿里云盘、115、OneDrive、天翼、夸克、百度……），
但官方驱动列表里**没有 WPS / 金山文档**。如果你的文件在 WPS 云空间里，挂不上去。

**为什么不直接用对象存储** —— S3、OBS 这类要单独付费、配 CDN、写上传逻辑。
而多数人的 WPS 云空间本来就有富余（会员账号动辄几十上百 GB），只是没有好用的界面。
WPan 就是把这块闲置空间变成能用的图床。

**和 wps365-drive-gateway 的关系** —— 那个项目把 WPS 云盘包装成 S3 协议，给 rclone / boto3 用；
WPan 是给人用的成品。两者互补。

## 贡献

Issue 和 PR 都欢迎。改前端请先 `npm run build`，改后端请保证 `mvn clean package` 通过 —— CI 会同时跑这两步。

提交 PR 即视为同意以 [PolyForm Noncommercial 1.0.0](LICENSE) 授权你的贡献。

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
      WPan 从界面到后端都由我一个人在维护。<br/>
      用着有问题、想要新功能，直接开 <a href="https://github.com/losany/wpan/issues">Issue</a>，
      或者到 <a href="https://github.com/losany">GitHub</a> 找我。<br/>
      <br/>
      交流群：<b>QQ 1136671491</b>（部署踩坑、功能讨论都在这儿）
    </td>
  </tr>
</table>

## License

[PolyForm Noncommercial 1.0.0](LICENSE) © losany

| 用途 | 是否允许 |
|:--|:--|
| 自己部署、个人使用 | 允许 |
| 学习、研究、教学 | 允许 |
| 慈善 / 公益组织使用 | 允许 |
| 评估是否要买商业授权 | 允许 |
| 任何商业用途（含公司内部使用） | 不允许，需事先书面授权 |
| 打包进商业产品 / 对外售卖服务 | 不允许 |

商业授权请开 Issue 或在 [GitHub](https://github.com/losany) 上联系作者。

> 这份协议不是 OSI 认可的开源许可（因为它限制商业使用），项目属于 **source-available**。

<div align="center">

**如果这个项目对你有用，点个 Star ⭐**

<sub>Made by <a href="https://github.com/losany">losany</a> · Spring Boot &amp; Vue · 用玻璃做的文件柜</sub>

</div>
