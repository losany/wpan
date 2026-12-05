<div align="center">

<img src="docs/logo-256.png" width="128" alt="WPan logo" />

# WPan

**WPS 云盘当存储，自建图床**

WPS 云空间当存储 · 单 jar 部署 · 深浅双主题

[![GitHub](https://img.shields.io/badge/losany%2Fwpan-181717?logo=github&logoColor=white)](https://github.com/losany/wpan)
[![Made by](https://img.shields.io/badge/made%20by-losany-569cd6)](https://github.com/losany)
[![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3-4FC08D?logo=vuedotjs&logoColor=white)](https://vuejs.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)](https://www.mysql.com/)
[![Docker](https://img.shields.io/badge/Docker-ready-2496ED?logo=docker&logoColor=white)](docker-compose.yml)
[![License](https://img.shields.io/badge/License-Noncommercial-orange)](LICENSE)

[快速开始](#docker-部署) · [首次初始化](#首次初始化) · [配置](#配置) · [开放平台](#开放平台) · [常见问题](#常见问题)

<br/>

<p align="center">
  <img src="docs/screenshot-light.png" width="49%" alt="WPan 浅色主题" />
  <img src="docs/screenshot-dark.png" width="49%" alt="WPan 深色主题" />
</p>

<p align="center"><sub>浅色 / 深色两套主题，同一份数据 · 示例照片来自 <a href="https://picsum.photos">Lorem Picsum</a> (Unsplash)</sub></p>

</div>

---

## 为什么做这个

网盘的 API 能存文件，但没有管理界面；对象存储有 SDK，但要花钱、要配 CDN、要写一堆上传逻辑。

WPan 把两头接起来：**底层用网盘当存储**，**上层给你一个像样的文件管理器**。一个 jar、一个 MySQL 就能跑，图片走服务端缩略图，几千张也不卡。

- 不想为图床单独买 OSS 的人
- 手上的网盘空间闲着，想拿来做图床 / 附件仓库
- 需要给团队一个能上传、能分享、能按目录整理的地方，但不想运维一套分布式存储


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
WPan 是给人用的成品。两者互补：你可以用它的网关给脚本用，用 WPan 给日常传图用。

## 特性

| 能力 | 说明 |
|:--|:--|
| 玻璃界面 | 文件夹是拟态玻璃卡片，悬停展开纸片预览；深浅双主题 + 四套调色板 |
| 批量操作 | 多选、全选、拖拽移动、右键菜单，50 个文件一次请求约 0.5 秒 |
| 缓存 | 原图走「内存 → Redis（可选）→ 云盘」，缩略图走「内存 → 磁盘」，超限自动 LRU |
| 大图查看 | 渐进加载、缩放、旋转、键盘切换、原图直链 |
| 分享页 | 独立 `/share` 路由，可选带 token，访客无需账号 |
| 开放接口 | `/api/open/*`，用 API Key 调用，脚本和第三方可直接接入 |
| 性能模式 | 一键关闭所有 backdrop-filter，低端机 / 远程桌面也不掉帧 |
| 管理后台 | 用户、审计、设置、公告、监控、凭据探活与热加载 |


## 基于 WPS 云盘

底层调的是 **WPS 云盘（金山文档）** 的开放接口——文件真实存在你自己的云盘里，WPan 只是一层界面。

| WPS 能力 | WPan 怎么用 |
|:--|:--|
| 分片上传 / 秒传 | 大文件走 multipart，内容已存在时直接复用 |
| 目录树 | 文件夹就是云盘目录，手机 / 电脑的 WPS 里能看到同一批文件 |
| 批量任务 `batch/task/move` | 一次请求移动几十个文件，50 个约 0.5 秒 |
| 直链与缩略 | `/view?w=` 服务端代理，不把 cookie 暴露给浏览器 |
| 空间配额 | 右上角实时显示云盘剩余空间 |
| 登录态 | `KeepAlive` 定时探活，cookie 失效会在页面顶部提示 |

好处很直接：**不用买 OSS、不用配 CDN、不用管备份**——空间是你自己的，数据也在你自己账号下。

<p align="center">
  <img src="docs/poster-900.jpg" width="470" alt="WPan 品牌形象" />
</p>

<p align="center"><sub>WPan 的品牌形象 · 一键上传，轻松管理</sub></p>


## 架构

<details>
<summary>展开分层架构图（点击）</summary>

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

### 一个请求怎么走

| 场景 | 链路 |
|:--|:--|
| 打开页面 | 请求 `/` → 返回打进 jar 的静态资源（Vue 打包产物） |
| 列目录 | `GET /api/files?path=` → 查 MySQL 拿账号 → 用账号 cookie 调 WPS 云盘列目录 |
| 看图片 | `GET /view/x.jpg?w=560` → 内存 → Redis（原图）或磁盘（缩略图）→ 都没有才回源云盘、缩放、回写 |
| 上传 | multipart 到 `/api/files/upload` → 转发云盘 → 累加配额与统计计数器 |
| 批量移动 | 一次请求带 N 个文件名 → 云盘 `batch/task/move`；返回 ok 但文件没真动时，自动退回「下载 → 上传 → 删除」 |
| 第三方调用 | `/api/open/*` + `X-API-Key`，绕过登录态，配额与审计照常记 |

### 为什么这么分层

- **单 jar**：前端构建产物直接进 `src/main/resources/static`，部署时只有 jar + MySQL，不需要单独跑 Node
- **分层缓存**：原图走「内存 → Redis → 云盘」，Redis 开着能让多个实例共享同一份热图；缩略图走「内存 → 磁盘」，磁盘那份重启后还在，避免冷启动时又回源一遍。原图**不落磁盘**，防止 12 MB 的大图把盘吃满
- **缓存只缓存缩略图**：同一张原图可能被要 160 / 480 / 560 / 1200 四种宽度，按宽度分开缓存，命中率高
- **KeepAlive 独立**：云盘 cookie 会过期，定时探活比等用户点开报错更早发现问题
- **统计落库**：上传统计写 `app_stat` 表，重启不清零（早期版本只在内存里，重启即归零）


## Docker 部署

### 前置条件

| 项 | 要求 |
|:--|:--|
| Docker | 24.0+ |
| Docker Compose | v2（`docker compose`，不是老的 `docker-compose`） |
| 内存 | 2 GB 以上（MySQL 约 400 MB，应用约 600 MB） |
| 磁盘 | 1 GB 起步，文件存在 WPS 云盘里不占本地 |

### 步骤

**1. 获取代码**

```bash
git clone https://github.com/losany/wpan.git
cd wpan
```

**2. 准备配置文件**

```bash
cp .env.example .env
```

打开 `.env`，至少改这三项：

```ini
JWT_SECRET=换成一串足够长的随机字符串
ADMIN_PASSWORD=你的管理员密码
DB_PASSWORD=数据库密码
```

其余可按需调整：

| 变量 | 作用 | 默认 |
|:--|:--|:--|
| `APP_PORT` | 对外端口 | `8080` |
| `MYSQL_ROOT_PASSWORD` | MySQL root 密码 | `root` |
| `DB_USER` / `DB_PASSWORD` | 应用连库账号 | `hutch` / `hutch` |
| `JWT_SECRET` | 登录令牌签名密钥 | 占位值，**必须改** |
| `ADMIN_PASSWORD` | 初始管理员密码 | `admin123` |
| `VIEW_TOKEN` | 图片预览与分享链接的 token | `hutch` |
| `GROUP_ID` | WPS 空间 ID，留空则读凭据文件 | 空 |

**3. 放网盘凭据**

把 `wps_profile.real.json` 放到项目根目录（和 `docker-compose.yml` 同级），然后编辑 `docker-compose.yml`，取消这一行的注释：

```yaml
    volumes:
      - thumb:/data/thumb
      - ./wps_profile.real.json:/data/wps_profile.json:ro   # ← 取消注释
```

这个文件含 cookie，`.gitignore` 已排除，不会进仓库。

**4. 启动**

```bash
docker compose up -d --build
```

首次会构建镜像（约 3–6 分钟）并初始化 MySQL 数据库。表结构由应用启动时自动创建，**不需要手动导入 SQL**。

**5. 验证**

```bash
docker compose ps                 # 两个容器都应是 running / healthy
docker compose logs -f app        # 看到 Started WpanApplication 就绪
curl http://localhost:8080/api/health
```

浏览器打开 `http://localhost:8080`，用 `admin` + 你在 `.env` 里设的 `ADMIN_PASSWORD` 登录。

### 数据卷

| 卷名 | 挂载点 | 内容 |
|:--|:--|:--|
| `db` | `/var/lib/mysql` | MySQL 数据（用户、审计、设置、统计） |
| `thumb` | `/data/thumb` | 缩略图缓存，512 MB 上限，删掉会自动重建 |

文件本体不在容器里 —— 它们在你自己的 WPS 云空间。

### 日常运维

```bash
docker compose logs -f app        # 实时日志
docker compose restart app        # 只重启应用
docker compose down               # 停止（数据保留）
docker compose down -v            # 停止并删除数据卷（不可恢复）
docker compose up -d --build      # 改完代码后重新构建
```

备份只需要备份 `db` 卷：

```bash
docker run --rm -v wpan_db:/data -v $(pwd):/backup alpine \
  tar czf /backup/wpan-db-$(date +%F).tar.gz -C /data .
```

### 反向代理（可选）

用 Nginx 挂域名时，注意两件事：**上传体积** 和 **长连接超时**。

```nginx
server {
    listen 80;
    server_name wpan.example.com;
    client_max_body_size 100m;          # 上传大图会用到

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 300s;        # 大文件上传 / 批量移动可能较慢
        proxy_send_timeout 300s;
    }
}
```

如果用 Nginx 直接缓存 `/view` 的图片，可以再加：

```nginx
location /view/ {
    proxy_pass http://127.0.0.1:8080;
    proxy_cache_valid 200 7d;
    expires 7d;
    add_header Cache-Control "public";
}
```

### 常见问题

**端口被占用** —— 改 `.env` 里的 `APP_PORT`，或先 `docker compose down` 掉旧的。

**app 一直重启** —— `docker compose logs app` 看报错。常见原因是 `DB_PASSWORD` 和 `MYSQL_ROOT_PASSWORD` 混淆了，或者 `db` 卷是旧的（换密码后旧库还在），此时 `docker compose down -v` 重建一次。

**健康检查一直 unhealthy** —— `/api/health` 依赖 WPS 凭据。凭据没挂上时接口仍会返回 200，但 `wpsAuth` 是 `fail`，页面右上角会提示「云端离线」。


## 首次初始化

部署好、服务能起来之后，打开 `http://localhost:8080`：

- **数据库里还没有任何账号** → 自动跳到 `/#/setup` 初始化向导
- **已经有账号** → 正常登录页

向导分三块：

| 步骤 | 内容 |
|:--|:--|
| 1. 运行环境 | 自动检测数据库连通性、云盘凭据状态（只读） |
| 2. WPS 云盘凭据 | 粘贴 cookie、csrf、空间 ID；可以跳过，之后在后台补 |
| 3. 超级管理员 | 设置用户名和密码，完成后直接登录 |

完成后会生成 `wps_profile.real.json`（内置 22 个接口模板 + 你填的凭据），并热加载，不用重启。

> **数据库和 Redis 地址不在向导里配**。它们是 Spring 启动时建立连接的，能打开这个页面就说明库已经连通；
> 要改地址请改 `application-local.yml` 或环境变量后重启。

向导只能用一次：`/api/setup/init` 在检测到已有账号后一律返回 `409`。


## 本地运行

需要 **JDK 21+ · Maven 3.9+ · Node 18+ · MySQL 8**（库名 `wpsoss`）。

```bash
# 前端
cd console && npm install && npm run build && cd ..

# 打包（前端产物会打进 jar）
mvn clean package -DskipTests

# 运行
java -jar target/wpan.jar
```

默认账号 `admin / admin123`，**登录后第一件事就是改密码**。

> Windows 可直接双击 `start.bat`：检查配置 → 按需构建 → 自动开浏览器。


## 配置

密钥不进仓库。复制 `application-local.example.yml` 到项目外，改名 `application-local.yml`：

```yaml
spring:
  datasource:
    password: 你的数据库密码

wps:
  group-id: "空间 ID"
  jwt-secret: "一串足够长的随机字符串"
  admin-password: 你的新密码
```

也可以用环境变量覆盖：

| 变量 | 作用 | 默认 |
|:--|:--|:--|
| `DB_URL` | MySQL 连接串 | `localhost:3306/wpsoss` |
| `DB_USER` / `DB_PASSWORD` | 数据库账号 | `wpsoss` / 空 |
| `GROUP_ID` | 网盘空间 ID | 空 |
| `VIEW_TOKEN` | 图片预览与分享 token | `wpan` |
| `JWT_SECRET` | 登录签名密钥 | 占位值，**必须改** |
| `ADMIN_PASSWORD` | 初始管理员密码 | `admin123` |
| `WPS_PROFILE` | 网盘凭据文件路径 | `wps_profile.real.json` |
| `THUMB_CACHE_DIR` | 缩略图缓存目录 | `.viewcache/thumb` |
| `REDIS_CACHE_ENABLED` | 是否启用 Redis 作为原图 L2 缓存 | `false` |
| `REDIS_HOST` / `REDIS_PORT` | Redis 地址 | `localhost` / `6379` |
| `REDIS_PASSWORD` / `REDIS_DB` | Redis 密码与库号 | 空 / `0` |

网盘凭据放 `wps_profile.real.json`（格式见 `wps_profile.example.json`），里面是 cookie，已在 `.gitignore` 排除。


## 开放平台

`/api/open/*` 是一组用 **API Key** 鉴权的接口，不依赖浏览器登录态，适合脚本、CI、第三方应用接入。

### 1. 创建 Key

Key 必须由已登录的账号创建。目前没有图形界面，用 curl 走两步：

```bash
# 第一步：登录换 JWT（有效期见 wps.jwt-hours，默认 7 天）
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

> `key` 字段**只在创建时返回一次**，数据库里只存哈希和前缀（`sk_9f2c...`），丢了只能删掉重建。

### 2. 调用方式

两种 header 都接受：

```bash
# 方式一
curl -H "X-API-Key: sk_9f2c..." http://localhost:8080/api/open/me

# 方式二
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

### 5. 一个完整的上传脚本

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
| `GET` | `/api/apikeys/stats` | 调用次数、最近的调用记录 |

### 7. 错误码

| 状态码 | 含义 |
|:--|:--|
| `401` | Key 缺失、无效或已禁用 |
| `403` | Key 对应的账号被禁用 |
| `404` | 文件不存在 |
| `413` | 超出配额 |
| `502` | 云端调用失败（凭据失效或网络问题） |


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
cd console && npm run build      # 产物输出到 src/main/resources/static
cd .. && mvn clean package -DskipTests # 前端产物一起打进 jar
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
| `OpenApiController` | API Key 管理与 `/api/open/*` |
| `StatService` | 上传统计（落 `app_stat` 表） |
| `console/src/views/Dashboard.vue` | 主界面：列表、多选、拖拽、右键菜单 |
| `console/src/views/Setup.vue` | 初始化向导界面 |

### 为什么必须 clean

`mvn package` 是增量构建，**不会删除** `target/classes` 里上一次的前端产物。
`static/assets` 下的 `index-*.js` 文件名带 hash，每次构建都变，不 clean 就会不断累积
（踩过一次：jar 里堆了 80 个历史 js，体积多出 7 MB）。

所以改完前端后统一用：

```bash
cd console && npm run build && cd ..
mvn clean package -DskipTests
```

### 调试技巧

- `GET /api/health` 一次看全：缓存命中数、凭据状态、上传计数、分组 ID
- 缩略图响应带 `X-Cache: HIT / DISK / MISS`，能看出走的是内存还是磁盘
- 前端外观存在 `localStorage`：`wpan_theme` / `wpan_palette` / `wpan_perf`
- 后端日志级别在 `application.yml` 的 `logging.level` 调整，mapper 默认是 WARN

## 常见问题

<details>
<summary><b>缩略图缓存在哪，会占多大？</b></summary>

默认 `.viewcache/thumb`，单张 25–60 KB，上限 512 MB，14 天过期，每次写入自动 LRU 清理。Docker 里挂在 `thumb` 卷。
</details>

<details>
<summary><b>批量移动为什么不是瞬时的？</b></summary>

先调网盘的批量任务接口（通常 0.5 秒内返回），返回后校验文件是否真的位移；如果没有，退回「下载 → 上传 → 删除」的兜底路径，大文件会慢一些。
</details>

<details>
<summary><b>能不能不用 MySQL？</b></summary>

可以。`application.yml` 里有 H2 的注释配置，切过去就是单文件数据库，适合单人使用。
</details>

<details>
<summary><b>忘记管理员密码怎么办？</b></summary>

用一次性启动参数重置：

```bash
java -jar wpan.jar --wps.admin-reset-password=你的新密码
```

启动日志出现「已按 wps.admin-reset-password 重置管理员密码」即可登录，之后**去掉这个参数再启动**，否则每次启动都会重置。
</details>


## 项目结构

<details>
<summary>展开</summary>

```
console/                 Vue 3 前端（构建到 src/main/resources/static）
src/main/java/com/wps/imgbed/
  ApiController        /view 图片代理与缩略图
  FileController       文件 CRUD / 移动 / 分享
  ShareController      分享页公开接口
  ImageService         两级缓存、缩略图、上传下载、批量搬运
  WpsClient            网盘 API 客户端
  WpsKeepAlive         凭据探活
src/main/resources/
  application.yml      配置（敏感项全是环境变量占位）
  static/              前端构建产物
Dockerfile             三段构建
docker-compose.yml     app + MySQL
```

</details>


## 贡献

Issue 和 PR 都欢迎。改前端请先 `npm run build`，改后端请保证 `mvn package` 通过——CI 会同时跑这两步。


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
      或者到 <a href="https://github.com/losany">GitHub</a> 找我。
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

