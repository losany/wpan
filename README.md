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

[Docker 部署](#docker-部署) · [本地运行](#本地运行) · [配置](#配置) · [接口](#接口速览) · [常见问题](#常见问题)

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

## 架构

```mermaid
flowchart LR
    B[浏览器] -->|/api 增删改查| A[WPan<br/>Spring Boot]
    B -->|/view?w=560 缩略图| A
    A --> M[(MySQL<br/>用户 / 审计 / 设置)]
    A --> C1[内存缓存<br/>LRU]
    A --> C2[磁盘缓存<br/>缩略图 512 MB]
    A -.->|凭据探活| K[KeepAlive]
    A -->|上传 / 下载 / 批量任务| S[网盘对象存储]
    C1 --> A
    C2 --> A

    style A fill:#1f2937,stroke:#60a5fa,color:#fff
    style S fill:#111827,stroke:#9ca3af,color:#fff
```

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

## 特性

| | 能力 | 说明 |
|:--|:--|:--|
| 🪟 | **玻璃界面** | 文件夹是拟态玻璃卡片，悬停展开纸片预览；深浅双主题 + 四套调色板 |
| ⚡ | **批量操作** | 多选 / 全选 / 拖拽移动 / 右键菜单，50 个文件一次请求约 0.5 秒 |
| 🖼 | **缩略图** | 服务端 `?w=` 缩放，内存 + 磁盘两级缓存，重启不丢，超限自动 LRU |
| 🔍 | **大图查看** | 渐进加载、缩放、旋转、键盘切换、原图直链 |
| 🔗 | **分享页** | 独立 `/share` 路由，可选带 token，访客无需账号 |
| 🔌 | **开放接口** | `/api/open/*` S3 风格，脚本和第三方可直接调用 |
| 🪶 | **性能模式** | 一键关闭所有 backdrop-filter，低端机 / 远程桌面也不掉帧 |
| 🛠 | **管理后台** | 用户、审计、设置、公告、监控、凭据探活与热加载 |

## Docker 部署

```bash
cp .env.example .env          # 改 JWT_SECRET / ADMIN_PASSWORD
docker compose up -d --build
```

打开 <http://localhost:8080>。MySQL 自动建库，表由应用启动时创建，**不需要 init.sql**。

| 项 | 说明 |
|:--|:--|
| 端口 | 默认 `8080`，改 `.env` 的 `APP_PORT` |
| 数据卷 | `db`（MySQL 数据）· `thumb`（缩略图缓存） |
| 网盘凭据 | 把 `wps_profile.real.json` 放项目根，取消 `docker-compose.yml` 里的挂载注释 |
| 健康检查 | 内置 `GET /api/health`，30 秒一次 |

```bash
docker compose logs -f app     # 日志
docker compose down            # 停止（数据保留）
docker compose down -v         # 停止并清空数据
```

镜像三段构建：Node 编前端 → Maven 打 jar → JRE 运行，基于 `temurin:21-jre-alpine`，非 root，`MaxRAMPercentage=75` 跟随容器内存。

## 本地运行

需要 **JDK 21+ · Maven 3.9+ · Node 18+ · MySQL 8**（库名 `wpsoss`）。

```bash
# 前端
cd console && npm install && npm run build && cd ..

# 打包（前端产物会打进 jar）
mvn -DskipTests package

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

网盘凭据放 `wps_profile.real.json`（格式见 `wps_profile.example.json`），里面是 cookie，已在 `.gitignore` 排除。

## 接口速览

| 方法 | 路径 | 说明 |
|:--|:--|:--|
| `GET` | `/view/{path}?w=560` | 图片代理 + 缩略图 |
| `GET` | `/api/health` | 健康检查（容器 probe 用） |
| `GET` | `/api/files?path=` | 列目录 |
| `POST` | `/api/files/move` | 批量移动（一次多个文件） |
| `GET` | `/api/share/info?p=&t=` | 分享页元信息 |
| `POST` | `/api/open/upload` | S3 风格上传 |

## 开发

```bash
# 后端热启动
mvn spring-boot:run

# 前端（Vite 代理到 8080）
cd console && npm run dev
```

前端构建产物输出到 `src/main/resources/static`，打包时会被一起塞进 jar。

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
| 自己部署、个人使用 | ✅ |
| 学习、研究、教学 | ✅ |
| 慈善 / 公益组织使用 | ✅ |
| 评估是否要买商业授权 | ✅ |
| 任何商业用途（含公司内部使用） | ❌ 需事先书面授权 |
| 打包进商业产品 / 对外售卖服务 | ❌ |

商业授权请开 Issue 或在 [GitHub](https://github.com/losany) 上联系作者。

> 这份协议不是 OSI 认可的开源许可（因为它限制商业使用），项目属于 **source-available**。

<div align="center">

**如果这个项目对你有用，点个 Star ⭐**

<sub>Made by <a href="https://github.com/losany">losany</a> · Spring Boot &amp; Vue · 用玻璃做的文件柜</sub>

</div>
