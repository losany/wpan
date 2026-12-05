# Hutch

自建的对象存储 / 图床服务：把网盘当成 S3 用，带玻璃拟态管理界面。

> 后端 Spring Boot 3 + MyBatis + MySQL，前端 Vue 3 + Vite，单 jar 部署。

## 特性

- **文件管理**：网格 / 列表两种视图，文件夹玻璃卡片、悬停展开纸片预览
- **批量操作**：多选、全选、批量移动（走网盘批量任务接口，50 项一次请求约 0.5s）、批量下载、批量删除
- **交互**：拖拽移动、右键菜单、点击封面看大图（缩放 / 旋转 / 键盘切换）、分享页
- **性能**：列表用服务端缩略图（`/view?w=560`），内存 + 磁盘两级缓存，重启不丢；分段渲染 + 视口外跳过绘制
- **外观**：深浅两套主题、四套调色板（mono / pastel / ocean / sage）、一键「性能模式」（关掉所有 backdrop-filter）
- **开放接口**：`/api/open/*` 以 S3 风格操作，可用于脚本 / 第三方集成
- **运维**：管理后台（用户 / 审计 / 设置 / 公告 / 监控）、凭据探活与热加载

## 快速开始

### 1. 依赖

| 组件 | 版本 |
|---|---|
| JDK | 21+ |
| Maven | 3.9+ |
| Node | 18+ |
| MySQL | 8.0（库名默认 `wpsoss`） |
| Redis | 可选，默认关闭缓存 |

### 2. 配置

复制 `application-local.example.yml` 为**项目外**的 `application-local.yml`（与 jar 同级或上一级目录），填入自己的值：

```yaml
spring:
  datasource:
    password: 你的数据库密码

wps:
  group-id: "你的空间 ID"
  view-token: hutch
  jwt-secret: "换成一串足够长的随机字符串"
  admin-password: 你的管理员密码
```

`application.yml` 里所有敏感项都是环境变量占位，可直接被环境变量覆盖：

| 环境变量 | 说明 | 默认 |
|---|---|---|
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | MySQL 连接 | localhost:3306/wpsoss |
| `GROUP_ID` | 网盘空间 ID | 空 |
| `VIEW_TOKEN` | 图片预览 / 分享链接 token | `hutch` |
| `JWT_SECRET` | 登录签名密钥 | 占位值，必须改 |
| `ADMIN_PASSWORD` | 初始管理员密码 | `admin123` |

### 3. 网盘凭据

`wps_profile.real.json` **不在仓库里**，需要自己准备（含 cookie / csrf，属于私密文件，已被 `.gitignore` 排除）。格式见 `wps_profile.example.json`。

### 4. 构建 & 运行

```bash
# 前端
cd console && npm install && npm run build && cd ..

# 后端（前端产物会打进 jar）
mvn -DskipTests package
java -jar target/hutch.jar --server.port=8080
```

打开 http://localhost:8080 ，默认账号 `admin / admin123`（首次登录后请立刻改密码）。

Windows 下也可以双击 `start.bat`。

## 目录结构

```
console/                 Vue 3 前端（构建产物输出到 src/main/resources/static）
src/main/java/com/wps/imgbed/
  ApiController        /view 图片代理（支持 ?w= 缩略图）
  FileController       文件 CRUD / 移动 / 分享
  ShareController      分享页公开元信息
  ImageService         缓存（内存 + 磁盘）、缩略图、上传下载
  WpsClient            网盘 API 客户端
  WpsKeepAlive         凭据探活
  RedisCache           L2 缓存（不可用自动降级）
src/main/resources/
  application.yml      配置（敏感项全部为环境变量占位）
  static/              前端构建产物
```

## 安全说明

- 仓库内**不含**任何真实密钥、cookie、数据库密码；
- `wps_profile.real.json`、`application-local.yml`、`data/`、`.viewcache/` 全部被 `.gitignore` 排除；
- 生产部署请通过环境变量或项目外配置文件注入密钥。

## License

MIT
