<div align="center">

# Hutch

**自建图床 / 对象存储，界面是玻璃的。**

把网盘当 S3 用 · 单 jar 部署 · 深浅双主题

[![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3-4FC08D?logo=vuedotjs&logoColor=white)](https://vuejs.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)](https://www.mysql.com/)
[![License](https://img.shields.io/badge/License-MIT-8A2BE2)](LICENSE)
[![PRs](https://img.shields.io/badge/PRs-welcome-ff69b4)](#)

</div>

---

## 这是什么

一个把网盘（WPS 云盘）当成对象存储来用的自建服务：上传、预览、分享、批量整理都在浏览器里完成，图片走服务端缩略图，列表再长也不卡。

不用买 OSS，不用配 CDN，一个 jar + 一个 MySQL 就能跑。

## 特性

| | |
|---|---|
| **玻璃界面** | 文件夹是拟态玻璃卡片，悬停展开纸片预览；深浅双主题、四套调色板 |
| **批量操作** | 多选 / 全选 / 拖拽移动 / 右键菜单，50 个文件一次请求约 0.5 秒 |
| **缩略图** | 服务端 `?w=` 缩放，内存 + 磁盘两级缓存，重启不丢，512 MB 上限自动 LRU |
| **大图查看** | 渐进加载、缩放、旋转、键盘切换、原图直链 |
| **分享页** | 独立 `/share` 路由，可选带 token，访客不需要账号 |
| **开放接口** | `/api/open/*` S3 风格，脚本和第三方可直接调用 |
| **性能模式** | 一键关掉所有 backdrop-filter，低端机 / 远程桌面也不掉帧 |
| **管理后台** | 用户、审计、设置、公告、监控、凭据探活与热加载 |

## 快速开始

```bash
# 1. 前端
cd console && npm install && npm run build && cd ..

# 2. 打包（前端产物会打进 jar）
mvn -DskipTests package

# 3. 运行
java -jar target/hutch.jar
```

打开 <http://localhost:8080>，默认账号 `admin / admin123`，**登录后第一件事就是改密码**。

> Windows 用户可以直接双击 `start.bat`，它会检查配置、按需构建、自动开浏览器。

**环境要求**：JDK 21+ · Maven 3.9+ · Node 18+ · MySQL 8（库名 `wpsoss`）

## 快速开始 · Docker

```bash
cp .env.example .env      # 改一下 JWT_SECRET / ADMIN_PASSWORD
docker compose up -d --build
```

打开 <http://localhost:8080>。MySQL 会自动建库，表在应用启动时自动创建。

| 项 | 说明 |
|:--|:--|
| 端口 | 默认 `8080`，改 `.env` 里的 `APP_PORT` |
| 数据卷 | `db`（MySQL 数据）、`thumb`（缩略图缓存） |
| 网盘凭据 | 把 `wps_profile.real.json` 放项目根，取消 `docker-compose.yml` 里那行挂载的注释 |
| 健康检查 | 容器内置 `GET /api/health`，30 秒一次 |

常用命令：

```bash
docker compose logs -f app     # 看日志
docker compose pull            # 拉新镜像（自己构建的话跳过）
docker compose down            # 停止（数据卷保留）
docker compose down -v         # 停止并删除数据
```

镜像分三段构建：Node 编前端 → Maven 打 jar → JRE 跑，最终镜像基于 `temurin:21-jre-alpine`，非 root 用户运行，`MaxRAMPercentage=75` 自动跟随容器内存限制。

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

也可以用环境变量直接覆盖：

| 变量 | 作用 | 默认 |
|:--|:--|:--|
| `DB_URL` | MySQL 连接串 | `localhost:3306/wpsoss` |
| `DB_USER` / `DB_PASSWORD` | 数据库账号 | `wpsoss` / 空 |
| `GROUP_ID` | 网盘空间 ID | 空 |
| `VIEW_TOKEN` | 图片预览与分享 token | `hutch` |
| `JWT_SECRET` | 登录签名密钥 | 占位值，**必须改** |
| `ADMIN_PASSWORD` | 初始管理员密码 | `admin123` |

网盘凭据放在 `wps_profile.real.json`（格式见 `wps_profile.example.json`）。这个文件含 cookie，已在 `.gitignore` 中排除。

## 接口速览

| 方法 | 路径 | 说明 |
|:--|:--|:--|
| `GET` | `/view/{path}?w=560` | 图片代理 + 缩略图 |
| `GET` | `/api/files?path=` | 列目录 |
| `POST` | `/api/files/move` | 批量移动（一次请求多个文件） |
| `GET` | `/api/share/info?p=&t=` | 分享页元信息 |
| `POST` | `/api/open/upload` | S3 风格上传 |

## 项目结构

<details>
<summary>展开</summary>

```
console/                Vue 3 前端（构建到 src/main/resources/static）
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
```

</details>

## 说明

- 仓库内**不含**任何真实密钥、cookie 或数据库密码
- 敏感配置一律通过环境变量或项目外文件注入
- 生产部署请自行替换 `JWT_SECRET` 与 `ADMIN_PASSWORD`

## License

[MIT](LICENSE) © Hutch contributors

<div align="center">

**如果这个项目对你有用，点个 Star ⭐**

</div>
