// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 用户头像。不走云盘、不进数据库 —— 就是一个目录下按 userId 命名的 jpg。
 *
 * <p>这么做的理由：头像很小（限 200 KB，裁成 256×256），放进云盘要占配额、走一遍网络，
 * 放本地磁盘读取最快，也没凭据依赖（云端离线时头像照样显示）。
 *
 * <p>代价：多实例部署时头像不同步。真要同步，把这个目录挂到共享存储即可。
 */
@RestController
public class AvatarController {

    private static final long MAX_BYTES = 2L * 1024 * 1024;   // 原始上传上限 2 MB
    private static final int SIZE = 256;                       // 统一裁成 256×256

    private final JwtUtil jwt;

    @Value("${wps.avatar-dir:data/avatar}")
    private String avatarDir;

    public AvatarController(JwtUtil jwt) {
        this.jwt = jwt;
    }

    /** 上传 / 替换头像（自动居中裁成正方形） */
    @PostMapping("/api/auth/avatar")
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file, HttpServletRequest req) throws IOException {
        long uid = requireUser(req);
        if (file == null || file.isEmpty()) throw new WpsException("没有收到文件", 400);
        if (file.getSize() > MAX_BYTES) throw new WpsException("图片不能超过 2 MB", 413);

        byte[] raw = file.getBytes();
        BufferedImage src;
        try {
            src = ImageIO.read(new ByteArrayInputStream(raw));
        } catch (Exception e) {
            throw new WpsException("这不是一张能识别的图片", 400);
        }
        if (src == null) throw new WpsException("这不是一张能识别的图片", 400);

        BufferedImage out = square(src, SIZE);
        Path dir = Path.of(avatarDir);
        Files.createDirectories(dir);
        Path target = dir.resolve(uid + ".jpg");
        ImageIO.write(out, "jpg", target.toFile());

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("avatar", url(uid, target));
        m.put("size", Files.size(target));
        return m;
    }

    /** 删除头像，回退到首字母 */
    @DeleteMapping("/api/auth/avatar")
    public Map<String, Object> remove(HttpServletRequest req) throws IOException {
        long uid = requireUser(req);
        Files.deleteIfExists(Path.of(avatarDir).resolve(uid + ".jpg"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("avatar", null);
        return m;
    }

    /** 读头像。公开接口 —— 顶栏、分享页、关于面板都要用 */
    @GetMapping("/api/avatar/{userId}")
    public org.springframework.http.ResponseEntity<byte[]> get(@PathVariable long userId) throws IOException {
        Path p = Path.of(avatarDir).resolve(userId + ".jpg");
        if (!Files.exists(p)) throw new WpsException("没有头像", 404);
        byte[] data = Files.readAllBytes(p);
        return org.springframework.http.ResponseEntity.ok()
                .header("Content-Type", "image/jpeg")
                .header("Cache-Control", "public, max-age=300")
                .header("ETag", "\"" + Files.getLastModifiedTime(p).toMillis() + "\"")
                .body(data);
    }

    /** 头像文件在不在，给 view() 用 */
    public String url(long userId, Path p) {
        if (p == null || !Files.exists(p)) return null;
        try {
            return "/api/avatar/" + userId + "?v=" + Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return "/api/avatar/" + userId;
        }
    }

    private long requireUser(HttpServletRequest req) {
        long uid = jwt.verify(AuthController.extract(req));
        if (uid < 0) throw new WpsException("未登录", 401);
        return uid;
    }

    /** 居中裁剪成正方形再缩放，避免头像被拉变形 */
    private static BufferedImage square(BufferedImage src, int size) {
        int w = src.getWidth(), h = src.getHeight();
        int side = Math.min(w, h);
        BufferedImage crop = src.getSubimage((w - side) / 2, (h - side) / 2, side, side);
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(crop, 0, 0, size, size, null);
        g.dispose();
        return out;
    }
}
