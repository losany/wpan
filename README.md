# Hutch

自建图床 / 对象存储，把网盘当 S3 用，玻璃拟态界面。

Spring Boot 3 + MySQL + Vue 3，单 jar 部署。

## 运行

```bash
cd console && npm install && npm run build && cd ..
mvn -DskipTests package
java -jar target/hutch.jar
```

打开 http://localhost:8080 ，默认 `admin / admin123`，登录后请改密码。

Windows 可直接双击 `start.bat`。

## 配置

复制 `application-local.example.yml` 到项目外，改名 `application-local.yml`，填自己的值：

```yaml
spring:
  datasource:
    password: 数据库密码
wps:
  group-id: "空间 ID"
  jwt-secret: "一串长随机字符串"
  admin-password: 新密码
```

也可以直接用环境变量：`DB_PASSWORD`、`GROUP_ID`、`JWT_SECRET`、`ADMIN_PASSWORD`、`VIEW_TOKEN`、`DB_URL`、`DB_USER`。

网盘凭据放 `wps_profile.real.json`（格式见 `wps_profile.example.json`），该文件不进仓库。

## 说明

- 需要 JDK 21、Maven、Node 18+、MySQL 8（库名 `wpsoss`）
- 仓库不含任何密钥，敏感配置一律通过环境变量或项目外文件注入

MIT
