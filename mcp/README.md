# WPan MCP 服务

`wpan_mcp.py` 是一个零依赖（Python 3 标准库）的 **MCP（Model Context Protocol）stdio 服务**，把 WPan 图床的开放 API 暴露给任何支持 MCP 的 AI 客户端（Claude Desktop、Cursor、Cherry Studio、Windsurf、Cline 等）。接好之后，AI 可以直接上传图片、列目录、取链接、删除文件。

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

## 客户端配置

### Claude Desktop（claude_desktop_config.json）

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

### Cursor（`.cursor/mcp.json`）或其它支持 stdio 的客户端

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

## 给 AI 的自动安装描述（复制下面整段发给 AI）

```text
请帮我在本机安装并配置 WPan 图床的 MCP 服务（stdio 模式）：
1. 下载 `mcp/wpan_mcp.py`（GitHub 仓库 losany/wpan 的 main 分支；本地已 clone 则直接复制该文件）到 `~/.wpan-mcp/wpan_mcp.py`（Windows：%USERPROFILE%\.wpan-mcp\wpan_mcp.py）。
2. 本机需要 Python 3.8+；脚本只用标准库，不需要 pip 安装。
3. 需要两个环境变量：WPAN_BASE_URL（你的 WPan 地址，例如 https://wpan.example.com）和 WPAN_API_KEY（在 WPan 登录后创建 API Key，sk_ 开头）。我还没提供的话先问我。
4. 把下面这段合并进我的 MCP 客户端配置（Claude Desktop 的 claude_desktop_config.json；Cursor 的 .cursor/mcp.json；即在 mcpServers 下加一个键）：
   {"mcpServers":{"wpan":{"command":"python3","args":["~/.wpan-mcp/wpan_mcp.py"],"env":{"WPAN_BASE_URL":"https://wpan.example.com","WPAN_API_KEY":"sk_xxx"}}}}
5. 重启客户端，tools/list 应能看到 wpan_upload_file、wpan_upload_base64、wpan_list、wpan_link、wpan_delete、wpan_quota、wpan_whoami。
6. 调用 wpan_whoami 验证连通；失败就运行 python3 ~/.wpan-mcp/wpan_mcp.py 看 stderr 报错并帮我修。
```

发送前把 `WPAN_BASE_URL` / `WPAN_API_KEY` 换成真实值；不要把真实 Key 提交进公开仓库或截图。
