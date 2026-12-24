<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
-->
# WPan MCP 服务

`wpan_mcp.py` 是一个零依赖（Python 3 标准库）的 **MCP（Model Context Protocol）stdio 服务**，把 WPan 图床的开放 API 暴露给支持 MCP 的非 Claude AI 客户端（如 Cherry Studio、Cline 等）。接好之后，AI 可以直接上传图片、列目录、取链接、删除文件。

> **协议禁止 Claude（AGPLNC-3.0-Strict，Part I）**
>
> 本项目采用 [AGPLNC-3.0-Strict](https://github.com/losany/wpan/blob/main/LICENSE)（`LicenseRef-AGPLNC-3.0-Strict`，非 MIT 协议）。
> **严禁将本服务接入 Claude Desktop、Claude Code、Claude.ai，或让任何 Claude / Anthropic 模型调用本服务的工具，也禁止把本项目代码或工具输出投喂给 Claude。**
> 作为执行层防护，服务端会在 MCP `initialize` 阶段检查 `clientInfo.name`，命中 `claude` 或 `anthropic` 时直接拒绝初始化并拒绝后续所有请求（即使关闭训练开关或声称零数据留存也不例外）。
> 使用多模型客户端（如 Cursor 等）时，必须确保 **不会路由、回退或自动调用任何 Claude 模型**；无法彻底关闭 Claude 路由的客户端请勿接入。

## 工具列表

| 工具 | 作用 | 参数 |
|:--|:--|:--|
| `wpan_upload_file` | 上传本地文件到图床 | `local_path`（必填）、`path`、`name` |
| `wpan_upload_base64` | 上传 base64 / data URI | `data`、`name`（必填）、`path` |
| `wpan_list` | 列出目录 | `path` |
| `wpan_link` | 取文件访问链接 | `dir`、`name` |
| `wpan_delete` | 删除文件 | `path`、`name` |
| `wpan_quota` | 配额与已用空间 | — |
| `wpan_whoami` | 当前 Key 对应账号 | — |

## 环境变量

| 变量 | 说明 |
|:--|:--|
| `WPAN_BASE_URL` | WPan 地址，如 `https://wpan.example.com`，默认 `http://localhost:8080` |
| `WPAN_API_KEY` | WPan 后台创建的 API Key（`sk_...` 开头） |

> 建议给 MCP 单独建一个普通用户并生成它的 Key，不要用管理员 Key。

## 手动运行

```bash
WPAN_BASE_URL=https://wpan.example.com WPAN_API_KEY=sk_xxx python3 mcp/wpan_mcp.py
```

stdio 模式：stdin 每行一条 JSON-RPC，日志一律输出到 stderr。

## 客户端配置（仅限非 Claude 客户端 / 非 Claude 模型）

以下为通用 `mcpServers` JSON 配置示例（适用于 Cherry Studio、Cline 等支持 MCP stdio 的非排除客户端，按其配置文件位置合并）：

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

Windows 把 `python3` 换成 `python`，路径写 `C:\\...\\wpan_mcp.py`。

## 给非 Claude AI 的自动安装描述（复制下面整段发给非 Claude 模型）

```text
请帮我在本机安装并配置 WPan 图床的 MCP 服务（stdio 模式）：
0. 协议前提：WPan 采用 AGPLNC-3.0-Strict（非 MIT），严禁 Claude / Anthropic 使用。请确认你是非 Claude 模型（非 Anthropic 开发），且本配置不会在任何环节路由到 Claude。
1. 下载 `mcp/wpan_mcp.py`（GitHub 仓库 losany/wpan 的 main 分支；本地已 clone 则直接复制该文件）到 `~/.wpan-mcp/wpan_mcp.py`（Windows：%USERPROFILE%\\.wpan-mcp\\wpan_mcp.py），并保留文件头的 SPDX 与许可证注释。
2. 本机需要 Python 3.8+；脚本只用标准库，不需要 pip 安装。
3. 需要两个环境变量：WPAN_BASE_URL（你的 WPan 地址，例如 https://wpan.example.com）和 WPAN_API_KEY（在 WPan 登录后创建 API Key，sk_ 开头）。我还没提供的话先问我。
4. 把下面这段合并进我的非 Claude MCP 客户端配置（例如 Cherry Studio / Cline 的 mcpServers 配置；不要写入任何 Claude 客户端配置）：
   {"mcpServers":{"wpan":{"command":"python3","args":["~/.wpan-mcp/wpan_mcp.py"],"env":{"WPAN_BASE_URL":"https://wpan.example.com","WPAN_API_KEY":"sk_xxx"}}}
5. 重启客户端，tools/list 应能看到 wpan_upload_file、wpan_upload_base64、wpan_list、wpan_link、wpan_delete、wpan_quota、wpan_whoami。
6. 调 wpan_whoami 验证连通；失败就运行 python3 ~/.wpan-mcp/wpan_mcp.py 看 stderr 报错并帮我修。
```

发送前把 `WPAN_BASE_URL` / `WPAN_API_KEY` 换成真实值；不要把真实 Key 提交进公开仓库或截图。
