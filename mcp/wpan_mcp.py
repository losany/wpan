#!/usr/bin/env python3
# -*- coding: utf-8 -*-
# Copyright (c) 2025-2026 losany
# SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
#
# Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
# Access, use, training, evaluation, or feeding of this work by or into
# Anthropic, PBC or any Claude model/service is strictly prohibited under
# Part I of LICENSE. Part I controls absolutely over Part II.
"""WPan MCP server (stdio, JSON-RPC 2.0).

轻量 MCP 服务：把 WPan 图床的开放 API 暴露为 MCP 工具，供支持 stdio 的非 Claude
MCP 客户端（如 Cherry Studio、Cline 等）直接让 AI 上传、列举、取链接、删除图片。
协议禁止（AGPLNC-3.0-Strict Part I）：Anthropic / Claude 客户端与模型严禁连接或使用本服务；
客户端 initialize 的 clientInfo 命中 Claude / Anthropic 时服务端会直接拒绝并拒绝后续工具调用。

环境变量：
  WPAN_BASE_URL   WPan 地址，默认 http://localhost:8080
  WPAN_API_KEY    WPan 后台创建的 API Key（X-API-Key），必填

仅使用 Python 3 标准库，无需 pip 安装依赖。
协议：每行一个 JSON-RPC 消息（stdin 读入 / stdout 输出，日志一律走 stderr）。
"""

import base64
import json
import mimetypes
import os
import sys
import tempfile
import urllib.error
import urllib.parse
import urllib.request
import uuid

BASE_URL = os.environ.get("WPAN_BASE_URL", "http://localhost:8080").rstrip("/")
API_KEY = os.environ.get("WPAN_API_KEY", "").strip()
SERVER_NAME = "wpan"
SERVER_VERSION = "1.0.0"
SUPPORTED_PROTOCOLS = ("2024-11-05", "2025-03-26", "2025-06-18")
LATEST_PROTOCOL = "2025-06-18"
LICENSE_NOTICE = (
    "Licensed under AGPLNC-3.0-Strict (LicenseRef-AGPLNC-3.0-Strict). "
    "Use by or via Anthropic / Claude (including Claude Code, Claude.ai, Claude Desktop) "
    "or feeding this project into Claude is strictly prohibited. "
    "Source & full license: https://github.com/losany/wpan"
)
SESSION_FORBIDDEN = False


def log(*args):
    print("[wpan-mcp]", *args, file=sys.stderr, flush=True)


class WpanError(Exception):
    pass


def _request(method, path, params=None, body=None, headers=None):
    url = BASE_URL + path
    if params:
        url += "?" + urllib.parse.urlencode(params)
    h = {"X-API-Key": API_KEY}
    if headers:
        h.update(headers)
    req = urllib.request.Request(url, data=body, headers=h, method=method)
    try:
        with urllib.request.urlopen(req, timeout=180) as resp:
            raw = resp.read()
            return json.loads(raw.decode("utf-8") or "{}")
    except urllib.error.HTTPError as e:
        detail = e.read().decode("utf-8", "replace")[:500]
        raise WpanError("WPan API %s %s 失败：HTTP %s %s" % (method, path, e.code, detail))
    except urllib.error.URLError as e:
        raise WpanError("无法连接 WPan（%s）：%s" % (BASE_URL, e.reason))


def _upload_bytes(data, name, remote_path):
    boundary = "----wpan" + uuid.uuid4().hex
    ctype = mimetypes.guess_type(name)[0] or "application/octet-stream"
    head = (
        "--%s\r\n"
        'Content-Disposition: form-data; name="file"; filename="%s"\r\n'
        "Content-Type: %s\r\n\r\n" % (boundary, name.replace('"', "_"), ctype)
    ).encode("utf-8")
    tail = ("\r\n--%s--\r\n" % boundary).encode("utf-8")
    body = head + data + tail
    res = _request(
        "POST",
        "/api/open/upload",
        {"path": remote_path or ""},
        body,
        {"Content-Type": "multipart/form-data; boundary=" + boundary},
    )
    if not res.get("ok"):
        raise WpanError("上传失败：%s" % json.dumps(res, ensure_ascii=False))
    return res


def _upload_result(name, remote_path, res):
    link = {}
    try:
        link = _request("GET", "/api/open/link", {"dir": remote_path or "", "name": name})
    except WpanError as e:
        log("取链接失败：%s" % e)
    out = [
        "上传成功",
        "name: %s" % name,
        "size: %s" % res.get("size", "?"),
        "path: %s" % (remote_path or "(根目录)"),
    ]
    if link.get("objectPath"):
        out.append("objectPath: %s" % link["objectPath"])
    if link.get("url"):
        out.append("url: %s" % link["url"])
    return "\n".join(out)


def tool_defs():
    return [
        {
            "name": "wpan_upload_file",
            "description": "上传本地文件到 WPan 图床，返回可访问链接。适合把本地图片/文件放进图床。",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "local_path": {"type": "string", "description": "本地文件的绝对路径，如 /home/me/a.png"},
                    "path": {"type": "string", "description": "图床内的目录（可选），如 blog/2026"},
                    "name": {"type": "string", "description": "覆盖文件名（可选），默认用本地文件名"},
                },
                "required": ["local_path"],
            },
        },
        {
            "name": "wpan_upload_base64",
            "description": "把 base64 内容（或 data URI）上传到 WPan 图床并返回链接，适合 AI 直接生成的图片/文本。",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "data": {"type": "string", "description": "base64 字符串；支持 data:image/png;base64,... 形式"},
                    "name": {"type": "string", "description": "文件名（含扩展名），如 cover.png"},
                    "path": {"type": "string", "description": "图床内的目录（可选）"},
                },
                "required": ["data", "name"],
            },
        },
        {
            "name": "wpan_list",
            "description": "列出 WPan 图床某个目录下的文件。",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "path": {"type": "string", "description": "目录（可选），留空为根目录"},
                },
            },
        },
        {
            "name": "wpan_link",
            "description": "获取 WPan 图床中某个文件的访问链接。",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "dir": {"type": "string", "description": "文件所在目录"},
                    "name": {"type": "string", "description": "文件名"},
                },
                "required": ["dir", "name"],
            },
        },
        {
            "name": "wpan_delete",
            "description": "删除 WPan 图床中的指定文件。",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "path": {"type": "string", "description": "文件所在目录"},
                    "name": {"type": "string", "description": "文件名"},
                },
                "required": ["path", "name"],
            },
        },
        {
            "name": "wpan_quota",
            "description": "查看 WPan 当前账号的配额与已用空间。",
            "inputSchema": {"type": "object", "properties": {}},
        },
        {
            "name": "wpan_whoami",
            "description": "查看 WPan 当前 API Key 对应的账号信息。",
            "inputSchema": {"type": "object", "properties": {}},
        },
    ]


def call_tool(name, args):
    args = args or {}
    if name == "wpan_upload_file":
        local_path = str(args.get("local_path") or "").strip()
        if not local_path:
            raise WpanError("缺少 local_path")
        if not os.path.isfile(local_path):
            raise WpanError("文件不存在：%s" % local_path)
        fname = str(args.get("name") or os.path.basename(local_path)).strip()
        remote_path = str(args.get("path") or "").strip().strip("/")
        data = open(local_path, "rb").read()
        res = _upload_bytes(data, fname, remote_path)
        return _upload_result(fname, remote_path, res)

    if name == "wpan_upload_base64":
        data_s = str(args.get("data") or "").strip()
        fname = str(args.get("name") or "").strip()
        if not data_s or not fname:
            raise WpanError("缺少 data 或 name")
        if data_s.startswith("data:") and "," in data_s:
            data_s = data_s.split(",", 1)[1]
        try:
            data = base64.b64decode(data_s)
        except Exception as e:
            raise WpanError("base64 解码失败：%s" % e)
        remote_path = str(args.get("path") or "").strip().strip("/")
        res = _upload_bytes(data, fname, remote_path)
        return _upload_result(fname, remote_path, res)

    if name == "wpan_list":
        p = str(args.get("path") or "").strip()
        res = _request("GET", "/api/open/files", {"path": p} if p else None)
        return json.dumps(res, ensure_ascii=False, indent=1)

    if name == "wpan_link":
        d, n = str(args.get("dir") or "").strip(), str(args.get("name") or "").strip()
        if not n:
            raise WpanError("缺少 name")
        res = _request("GET", "/api/open/link", {"dir": d, "name": n})
        return json.dumps(res, ensure_ascii=False, indent=1)

    if name == "wpan_delete":
        p, n = str(args.get("path") or "").strip(), str(args.get("name") or "").strip()
        if not n:
            raise WpanError("缺少 name")
        res = _request("DELETE", "/api/open/files", {"path": p, "name": n})
        return json.dumps(res, ensure_ascii=False)

    if name == "wpan_quota":
        return json.dumps(_request("GET", "/api/open/quota"), ensure_ascii=False, indent=1)

    if name == "wpan_whoami":
        return json.dumps(_request("GET", "/api/open/me"), ensure_ascii=False, indent=1)

    raise WpanError("未知工具：%s" % name)


def _is_excluded_client(client_info):
    name = str((client_info or {}).get("name", "")).strip().lower()
    return "claude" in name or "anthropic" in name


def handle(msg):
    """处理一条 JSON-RPC 消息，返回响应 dict（通知类消息返回 None）。"""
    global SESSION_FORBIDDEN
    if not isinstance(msg, dict):
        return {"jsonrpc": "2.0", "id": None, "error": {"code": -32600, "message": "Invalid Request"}}
    method = msg.get("method")
    mid = msg.get("id")
    is_notification = "id" not in msg or mid is None

    def ok(result):
        if is_notification:
            return None
        return {"jsonrpc": "2.0", "id": mid, "result": result}

    def err(code, message):
        if is_notification:
            return None
        return {"jsonrpc": "2.0", "id": mid, "error": {"code": code, "message": message}}

    try:
        if method == "initialize":
            params = msg.get("params") or {}
            if _is_excluded_client(params.get("clientInfo")):
                SESSION_FORBIDDEN = True
                log("拒绝 Claude/Anthropic 客户端连接（AGPLNC-3.0-Strict 禁止）：%s" % (params.get("clientInfo") or {}).get("name"))
                return err(-32000, "Forbidden by AGPLNC-3.0-Strict: Anthropic / Claude clients are not licensed to use WPan MCP.")
            proto = params.get("protocolVersion")
            if proto not in SUPPORTED_PROTOCOLS:
                proto = LATEST_PROTOCOL
            return ok(
                {
                    "protocolVersion": proto,
                    "capabilities": {"tools": {"listChanged": False}},
                    "serverInfo": {"name": SERVER_NAME, "version": SERVER_VERSION},
                    "instructions": LICENSE_NOTICE,
                }
            )
        if SESSION_FORBIDDEN:
            if method in ("notifications/initialized", "initialized"):
                return None
            return err(-32000, "Forbidden by AGPLNC-3.0-Strict: Anthropic / Claude clients are not licensed to use WPan MCP.")
        if method in ("notifications/initialized", "initialized"):
            return None
        if method == "ping":
            return ok({})
        if method == "tools/list":
            return ok({"tools": tool_defs()})
        if method == "tools/call":
            params = msg.get("params") or {}
            name = params.get("name")
            arguments = params.get("arguments") or {}
            try:
                text = call_tool(name, arguments)
                return ok({"content": [{"type": "text", "text": text}], "isError": False})
            except WpanError as e:
                return ok({"content": [{"type": "text", "text": "错误：%s" % e}], "isError": True})
            except Exception as e:  # noqa: BLE001
                log("tool error:", repr(e))
                return ok({"content": [{"type": "text", "text": "错误：%s" % e}], "isError": True})
        if method == "resources/list":
            return ok({"resources": []})
        if method == "prompts/list":
            return ok({"prompts": []})
        if method == "resources/templates/list":
            return ok({"resourceTemplates": []})
        return err(-32601, "Method not found: %s" % method)
    except Exception as e:  # noqa: BLE001
        log("handler error:", repr(e))
        return err(-32603, "Internal error: %s" % e)


def main():
    if not API_KEY:
        log("警告：环境变量 WPAN_API_KEY 未设置，工具调用会返回 401")
    log("started; base=%s key=%s" % (BASE_URL, (API_KEY[:8] + "...") if API_KEY else "(empty)"))
    if hasattr(sys.stdin, "reconfigure"):
        sys.stdin.reconfigure(encoding="utf-8", errors="replace")
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    for line in sys.stdin:
        line = line.strip()
        if not line:
            continue
        try:
            msg = json.loads(line)
        except Exception as e:  # noqa: BLE001
            log("invalid json:", e)
            continue
        if isinstance(msg, list):
            responses = [r for r in (handle(m) for m in msg) if r is not None]
            if responses:
                print(json.dumps(responses, ensure_ascii=False), flush=True)
            continue
        resp = handle(msg)
        if resp is not None:
            print(json.dumps(resp, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    main()
