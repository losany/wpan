// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ImageService {

    private static final Logger log = LoggerFactory.getLogger(ImageService.class);
    private static final Pattern EXPIRES = Pattern.compile("Expires=\\d+");
    private static final String PERM_EXPIRES = "Expires=4102444800";

    private final WpsClient wps;
    private final WpsProperties props;
    private final RedisCache redis;

    private final Cache<String, byte[]> mem;
    private final Path diskDir;
    private final Path thumbDir;
    private final java.util.concurrent.atomic.AtomicLong thumbWrites = new java.util.concurrent.atomic.AtomicLong();
    /** 缩略图目录当前字节数（用于超限即时裁剪） */
    private final java.util.concurrent.atomic.AtomicLong thumbBytes = new java.util.concurrent.atomic.AtomicLong();
    private final Semaphore uploadSem;
    /** 同时向云端拉取的并发上限（缩略图生成也走这里） */
    private final Semaphore fetchSem = new Semaphore(4);
    /** 单个缓存条目上限：超过就不进内存缓存（大原图会挤掉缩略图） */
    private static final int CACHE_ITEM_MAX = 4 * 1024 * 1024;
    /** 等云端许可的最长秒数，超了直接 503，别把 Tomcat 线程吊死 */
    private static final int FETCH_WAIT_SECONDS = 15;

    /** 上传统计（落库，重启不丢） */
    private final StatService stat;

    public ImageService(WpsClient wps, WpsProperties props, RedisCache redis, StatService stat) {
        this.wps = wps;
        this.props = props;
        this.redis = redis;
        this.stat = stat;
        this.mem = Caffeine.<String, byte[]>newBuilder()
                .maximumWeight((long) props.getMemCacheMaxMb() * 1024 * 1024)
                .weigher((String k, byte[] v) -> v == null ? 0 : v.length)
                .expireAfterWrite(Duration.ofSeconds(props.getMemCacheTtl()))
                .build();
        this.diskDir = Path.of(props.getDiskCacheDir());
        try { Files.createDirectories(diskDir); } catch (IOException e) { log.warn("建磁盘缓存目录失败: {}", e.getMessage()); }
        this.thumbDir = Path.of(props.getThumbCacheDir());
        try { Files.createDirectories(thumbDir); } catch (IOException e) { log.warn("建缩略图缓存目录失败: {}", e.getMessage()); }
        try { trimThumbDir(true); } catch (Exception e) { log.warn("启动清理缩略图缓存失败: {}", e.getMessage()); }
        thumbBytes.set(thumbStats()[1]);
        this.uploadSem = new Semaphore(props.getUploadConcurrency());
    }

    /* ---------- 上传 ---------- */

    public Map<String, Object> upload(String dir, String name, byte[] data) {
        boolean acquired = false;
        try {
            acquired = uploadSem.tryAcquire();
            if (!acquired) {
                uploadSem.acquire();
                acquired = true;
            }
            String pid = wps.resolve(resolveDir(dir), true);
            if (pid == null) throw new WpsException("远程目录不可用", 502);

            FileItem old = wps.findChild(pid, name);
            if (old != null && !old.dir()) {
                try { wps.delete(old.id()); Thread.sleep(1500); } catch (Exception ignore) {}
            }
            FileItem it = wps.upload(pid, name, data);
            stat.recordOk(data.length);

            String key = ((dir == null ? "" : dir.trim()) + "/" + name).replaceAll("^/+", "");
            evict(key);   // 同名覆盖后必须让旧缓存失效
            String link = permanentLink(it.id());
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("ok", true);
            r.put("name", name);
            r.put("size", data.length);
            r.put("md5", md5hex(data));
            r.put("file_id", it.id());
            r.put("key", key);
            r.put("url", link);
            r.put("view", "/view/" + key + "?t=" + props.getViewToken());
            r.put("markdown", "![" + name + "](" + link + ")");
            r.put("html", "<img src=\"" + link + "\" alt=\"" + name + "\" referrerpolicy=\"no-referrer\">");
            return r;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stat.recordFail("上传被中断");
            throw new WpsException("上传被中断", 503);
        } catch (WpsException e) {
            stat.recordFail(e.getMessage());
            throw e;
        } catch (Exception e) {
            stat.recordFail(String.valueOf(e.getMessage()));
            throw new WpsException("上传失败: " + e.getMessage(), 502);
        } finally {
            if (acquired) uploadSem.release();
        }
    }

    /* ---------- 列表 ---------- */

    /** 相对路径是不是一个存在的目录（走 resolveDir，和 /api/files 同一套前缀逻辑） */
    public boolean isDir(String dir) {
        try {
            String pid = wps.resolve(resolveDir(dir), false);
            return pid != null;
        } catch (Exception e) {
            return false;
        }
    }

    public List<Map<String, Object>> list(String dir) {
        String pid = wps.resolve(resolveDir(dir), false);
        if (pid == null) return List.of();
        List<Map<String, Object>> out = new ArrayList<>();
        for (FileItem it : wps.listDir(pid)) {
            if (it.dir()) continue;
            String key = ((dir == null ? "" : dir.trim()) + "/" + it.name()).replaceAll("^/+", "");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", it.name());
            m.put("size", it.size());
            m.put("id", it.id());
            m.put("key", key);
            m.put("view", "/view/" + key + "?t=" + props.getViewToken());
            out.add(m);
        }
        return out;
    }

    public Map<String, Object> link(String dir, String name) {
        String pid = wps.resolve(resolveDir(dir), false);
        if (pid == null) throw new WpsException("目录不存在", 404);
        FileItem target = wps.findChild(pid, name);
        if (target == null) throw new WpsException("文件不存在", 404);
        String link = permanentLink(target.id());
        String key = ((dir == null ? "" : dir.trim()) + "/" + name).replaceAll("^/+", "");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("url", link);
        m.put("view", "/view/" + key + "?t=" + props.getViewToken());
        m.put("markdown", "![" + name + "](" + link + ")");
        m.put("html", "<img src=\"" + link + "\" alt=\"" + name + "\" referrerpolicy=\"no-referrer\">");
        return m;
    }

    /* ---------- 下载（带缓存） ---------- */

    public byte[] fetch(String key) {
        // L1: 内存
        byte[] hit = mem.getIfPresent(key);
        if (hit != null) return hit;

        // L2: Redis
        byte[] cached = props.isRedisCacheEnabled() ? redis.get(key) : null;
        if (cached != null) {
            mem.put(key, cached);
            return cached;
        }

        Path dk = diskDir.resolve(md5hex(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)) + ".bin");
        try {
            if (props.isDiskCacheEnabled() && Files.exists(dk)) {
                long age = System.currentTimeMillis() / 1000 - Files.getLastModifiedTime(dk).toMillis() / 1000;
                if (age < props.getDiskCacheTtl()) {
                    byte[] d = Files.readAllBytes(dk);
                    mem.put(key, d);
                    return d;
                }
            }
        } catch (IOException ignore) {}

        String[] parts = splitKey(key);
        String fullDir = resolveDir(parts[0]);
        String pid = wps.resolve(fullDir, false);
        if (pid == null) throw new WpsException("目录不存在: " + fullDir, 404);
        FileItem target = wps.findChild(pid, parts[1]);
        if (target == null) throw new WpsException("文件不存在: " + key, 404);

        byte[] data = guardedDownload(target.id());
        if (data == null || data.length == 0) throw new WpsException("下载为空", 404);
        /* 大文件不进内存缓存，免得把缩略图挤出去 */
        if (data.length <= CACHE_ITEM_MAX) mem.put(key, data);
        if (props.isRedisCacheEnabled()) {
            redis.put(key, data, Duration.ofSeconds(props.getMemCacheTtl()));
        }
        if (props.isDiskCacheEnabled()) {
            try { Files.write(dk, data); } catch (IOException ignore) {}
        }
        return data;
    }

    /**
     * 列表用的缩略图：按最长边缩到 maxEdge，统一输出 JPEG（白底）。
     * 缩不了（格式不支持、已经很小）就返回 null，调用方回落到原图。
     */
    public byte[] fetchThumbJpeg(String key, int maxEdge) {
        String ck = key + "#t" + maxEdge;
        byte[] hit = mem.getIfPresent(ck);
        if (hit != null) return hit;

        /* L2：磁盘缩略图（跨进程/重启有效） */
        Path tf = thumbFile(key, maxEdge);
        byte[] onDisk = readThumb(tf);
        if (onDisk != null) {
            mem.put(ck, onDisk);
            return onDisk;
        }
        byte[] src = mem.getIfPresent(key);          // 原图若恰好在缓存，直接用
        if (src == null) {
            try {
                src = downloadRaw(key);              // 拉原图但【不】写缓存，避免 12MB 原图把缓存挤爆
            } catch (RuntimeException e) {
                return null;
            }
        }
        byte[] out = shrinkToJpeg(src, maxEdge);
        if (out != null) {
            mem.put(ck, out);
            writeThumb(tf, out);
        }
        return out;
    }

    /* ---------- 缩略图磁盘缓存 ---------- */

    private Path thumbFile(String key, int maxEdge) {
        String name = md5hex((key + "|" + maxEdge).getBytes(java.nio.charset.StandardCharsets.UTF_8)) + "-" + maxEdge + ".jpg";
        return thumbDir.resolve(name);
    }

    private byte[] readThumb(Path f) {
        try {
            if (f == null || !Files.exists(f)) return null;
            long ageMs = System.currentTimeMillis() - Files.getLastModifiedTime(f).toMillis();
            if (ageMs > (long) props.getThumbCacheHours() * 3600_000L) {
                Files.deleteIfExists(f);
                return null;
            }
            byte[] d = Files.readAllBytes(f);
            /* 顺手刷新访问时间，供 LRU 清理使用 */
            try { Files.setLastModifiedTime(f, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis())); } catch (IOException ignore) {}
            return d.length > 0 ? d : null;
        } catch (IOException e) {
            return null;
        }
    }

    private void writeThumb(Path f, byte[] data) {
        try {
            boolean existed = Files.exists(f);
            Files.write(f, data);
            thumbWrites.incrementAndGet();
            long total = thumbBytes.addAndGet(data.length);
            long budget = (long) props.getThumbCacheMaxMb() * 1024 * 1024;
            /* 每次写完都看有没有超上限，超了立刻按最久未访问裁掉 */
            if (budget > 0 && total > budget) trimThumbDir(false);
        } catch (IOException ignore) {}
    }

    private void trimThumbDir(boolean purgeExpired) {
        long budget = (long) props.getThumbCacheMaxMb() * 1024 * 1024;
        long ttlMs = (long) props.getThumbCacheHours() * 3600_000L;
        try (var s = Files.list(thumbDir)) {
            List<Path> all = s.filter(Files::isRegularFile).collect(Collectors.toList());
            long total = 0;
            List<Path> withSize = new ArrayList<>();
            for (Path p : all) {
                try { total += Files.size(p); withSize.add(p); } catch (IOException ignore) {}
            }
            if (total <= budget) return;
            /* 启动时顺带清掉过期文件，避免长期不访问的图把目录撑住 */
            if (purgeExpired) {
                long now = System.currentTimeMillis();
                for (Path p : new ArrayList<>(withSize)) {
                    try {
                        if (now - Files.getLastModifiedTime(p).toMillis() > ttlMs) {
                            total -= Files.size(p);
                            withSize.remove(p);
                            Files.deleteIfExists(p);
                        }
                    } catch (IOException ignore) {}
                }
            }
            withSize.sort(Comparator.comparingLong(p -> {
                try { return Files.getLastModifiedTime(p).toMillis(); } catch (IOException e) { return 0L; }
            }));
            for (Path p : withSize) {
                if (total <= budget * 8 / 10) break;
                try {
                    long sz = Files.size(p);
                    Files.deleteIfExists(p);
                    total -= sz;
                } catch (IOException ignore) {}
            }
            thumbBytes.set(total);
            log.info("缩略图缓存清理完成，当前 {} MB / {} 个文件", total / 1024 / 1024, withSize.size());
        } catch (IOException ignore) {}
    }

    /** 物理占用（给监控看）：返回 [文件数, 字节数] */
    public long[] thumbStats() {
        long count = 0, bytes = 0;
        try (var s = Files.list(thumbDir)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                try { count++; bytes += Files.size(p); } catch (IOException ignore) {}
            }
        } catch (IOException ignore) {}
        return new long[]{count, bytes};
    }

    /** 文件内容变了：内存、Redis、磁盘缓存、缩略图一起失效，否则覆盖上传后看到的还是旧内容 */
    public void evict(String key) {
        if (key == null || key.isBlank()) return;
        String k = key.replaceAll("^/+", "");
        mem.invalidate(k);
        try { redis.evict(k); } catch (Exception ignore) {}
        try {
            Files.deleteIfExists(diskDir.resolve(md5hex(k.getBytes(java.nio.charset.StandardCharsets.UTF_8)) + ".bin"));
        } catch (Exception ignore) {}
        evictThumb(k);
    }

    /** 文件被改名/删除/覆盖时，清掉它的缩略图 */
    public void evictThumb(String key) {
        String prefix = md5hex((key + "|").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try (var s = Files.list(thumbDir)) {
            s.filter(p -> p.getFileName().toString().startsWith(prefix.substring(0, 8))).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignore) {}
            });
        } catch (IOException ignore) {}
    }

    /** 只下载、不写内存缓存（给缩略图用） */
    private byte[] downloadRaw(String key) {
        String[] parts = splitKey(key);
        String fullDir = resolveDir(parts[0]);
        String pid = wps.resolve(fullDir, false);
        if (pid == null) throw new WpsException("目录不存在: " + fullDir, 404);
        FileItem target = wps.findChild(pid, parts[1]);
        if (target == null) throw new WpsException("文件不存在: " + key, 404);
        return guardedDownload(target.id());
    }

    /** 受闸门保护的云端下载：并发超过 4 就排队，超过 15 秒返回 503 */
    private byte[] guardedDownload(String fileId) {
        boolean acquired = false;
        try {
            acquired = fetchSem.tryAcquire(FETCH_WAIT_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
            if (!acquired) {
                throw new WpsException("云端繁忙，请稍后重试", 503);
            }
            byte[] data = wps.download(fileId);
            if (data == null || data.length == 0) throw new WpsException("下载为空", 404);
            return data;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new WpsException("下载被中断", 500);
        } finally {
            if (acquired) fetchSem.release();
        }
    }
    /** 缩略图是否在内存（给 X-Cache 头用） */
    public boolean cachedThumb(String key, int maxEdge) {
        return mem.getIfPresent(key + "#t" + maxEdge) != null;
    }

    /** 缩略图是否在磁盘缓存（给 X-Cache 头用） */
    public boolean cachedThumbDisk(String key, int maxEdge) {
        try {
            Path f = thumbFile(key, maxEdge);
            if (f == null || !Files.exists(f)) return false;
            long age = System.currentTimeMillis() - Files.getLastModifiedTime(f).toMillis();
            return age < (long) props.getThumbCacheHours() * 3600_000L;
        } catch (IOException e) {
            return false;
        }
    }

    private static byte[] shrinkToJpeg(byte[] src, int maxEdge) {
        try (java.io.ByteArrayInputStream in = new java.io.ByteArrayInputStream(src)) {
            java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(in);
            if (img == null) return null;
            int w = img.getWidth();
            int h = img.getHeight();
            int longest = Math.max(w, h);
            if (longest <= maxEdge) return null;
            double scale = (double) maxEdge / longest;
            int nw = Math.max(1, (int) Math.round(w * scale));
            int nh = Math.max(1, (int) Math.round(h * scale));
            java.awt.image.BufferedImage out =
                    new java.awt.image.BufferedImage(nw, nh, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = out.createGraphics();
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, nw, nh);
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING,
                    java.awt.RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(img, 0, 0, nw, nh, null);
            g.dispose();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(out, "jpg", bos);
            return bos.toByteArray();
        } catch (Throwable e) {
            return null;
        }
    }
    public boolean cached(String key) { return mem.getIfPresent(key) != null; }

    /** 列出目录下全部条目（含子文件夹） */
    public List<Map<String, Object>> listAll(String dir) {
        String full = resolveDir(dir);
        String pid = wps.resolve(full, false);
        if (pid == null) return new ArrayList<>();
        List<Map<String, Object>> out = new ArrayList<>();
        for (FileItem it : wps.listDir(pid)) {
            String base = (dir == null ? "" : dir.trim());
            String rel = (base.isEmpty() ? it.name() : base + "/" + it.name());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", it.name());
            m.put("size", it.size());
            m.put("id", it.id());
            m.put("dir", it.dir());
            m.put("mtime", it.mtime());
            m.put("path", rel);
            if (!it.dir()) m.put("view", "/view/" + rel + "?t=" + props.getViewToken());
            out.add(m);
        }
        return out;
    }

    /** 按用户相对路径查单个文件（会自动补 root 前缀） */
    public FileItem stat(String dir, String name) {
        String full = resolveDir(dir);
        String pid = wps.resolve(full, false);
        if (pid == null) return null;
        return wps.findChild(pid, name);
    }


    /** 重命名：WPS 无 rename API，用「下载→重传→删除」实现 */
    public java.util.Map<String, Object> rename(String dir, String name, String newName) {
        java.util.Map<String, Object> out = new java.util.LinkedHashMap<>();
        String nn = newName == null ? "" : newName.trim();
        if (nn.isEmpty()) throw new WpsException("新名称不能为空", 400);
        if (nn.contains("/") || nn.contains("\\")) throw new WpsException("名称不能包含斜杠", 400);
        if (nn.length() > 200) throw new WpsException("名称过长", 400);
        if (nn.equals(name)) { out.put("ok", true); out.put("unchanged", true); return out; }

        String full = resolveDir(dir);
        String pid = wps.resolve(full, true);
        if (pid == null) throw new WpsException("目录不存在", 404);

        FileItem old = wps.findChild(pid, name);
        if (old == null) throw new WpsException("文件不存在", 404);
        if (old.dir()) throw new WpsException("目录重命名暂不支持", 400);

        FileItem exists = wps.findChild(pid, nn);
        if (exists != null) throw new WpsException("同名文件已存在", 409);

        byte[] data = wps.download(old.id());
        wps.upload(pid, nn, data);
        wps.delete(old.id());

        try { mem.invalidateAll(); } catch (Exception ignore) {}

        out.put("ok", true);
        out.put("oldName", name);
        out.put("newName", nn);
        out.put("size", data.length);
        return out;
    }

    /* ---------- 目录 / 删除 ---------- */

    /** 批量移动；接口不通时退化为「下载→上传→删除」 */
    public Map<String, Object> move(String fromDir, List<String> names, String toDir) {
        if (names == null || names.isEmpty()) throw new WpsException("没有选中文件", 400);
        String src = resolveDir(fromDir);
        String dst = resolveDir(toDir);
        if (src.equals(dst)) throw new WpsException("目标就是当前文件夹", 400);
        String srcId = wps.resolve(src, false);
        if (srcId == null) throw new WpsException("源目录不存在: " + src, 404);
        String dstId = wps.resolve(dst, true);

        List<String> ids = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String n : names) {
            FileItem it = wps.findChild(srcId, n);
            if (it == null) { missing.add(n); continue; }
            ids.add(it.id());
        }

        boolean viaApi = true;
        String detail = "";
        try {
            wps.batchMove(ids, srcId, dstId);
            /* 这个接口会返回 ok+taskid，但异步任务不一定真的搬 —— 校验一下再决定 */
            Thread.sleep(350);
            java.util.Set<String> left = new java.util.HashSet<>();
            for (FileItem f : wps.listDir(srcId)) left.add(f.name());
            int still = 0;
            for (String n : names) if (left.contains(n)) still++;
            if (!names.isEmpty() && still >= names.size()) {
                viaApi = false;
                detail = "批量接口返回任务但文件未移动";
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            viaApi = false;
            detail = "校验被中断";
        } catch (RuntimeException e) {
            viaApi = false;
            detail = String.valueOf(e.getMessage());
        }

        int moved = 0;
        List<String> failed = new ArrayList<>();
        if (viaApi) {
            moved = ids.size();
        } else {
            /* 官方 move 接口不可用，退回逐文件搬运；用 3 路并行，别一个个排队 */
            java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(3);
            List<java.util.concurrent.Future<String>> jobs = new ArrayList<>();
            final String srcDir = src;
            final String dstDir = dst;
            for (String n : names) {
                if (missing.contains(n)) continue;
                jobs.add(pool.submit(() -> {
                    try {
                        String key = srcDir + "/" + n;
                        byte[] data = fetch(key);
                        upload(dstDir, n, data);
                        remove(srcDir, n);
                        mem.invalidate(key);
                        evictThumb(key);
                        return null;              // null = 成功
                    } catch (RuntimeException e) {
                        return n;                 // 返回失败的文件名
                    }
                }));
            }
            pool.shutdown();
            for (var job : jobs) {
                try {
                    String bad = job.get();
                    if (bad == null) moved++; else failed.add(bad);
                } catch (Exception e) {
                    failed.add("(未知)");
                }
            }
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("moved", moved);
        m.put("viaApi", viaApi);
        m.put("detail", detail.length() > 240 ? detail.substring(0, 240) : detail);
        m.put("missing", missing);
        m.put("failed", failed);
        return m;
    }
    public void mkdir(String dir, String name) {
        String full = resolveDir(dir);
        String pid = wps.resolve(full, true);
        if (pid == null) throw new WpsException("目录不可用", 502);
        FileItem exist = wps.findChild(pid, name);
        if (exist != null) {
            if (exist.dir()) return;
            throw new WpsException("同名文件已存在", 409);
        }
        wps.mkdir(pid, name);
    }

    public void remove(String dir, String name) {
        String full = resolveDir(dir);
        String pid = wps.resolve(full, false);
        if (pid == null) throw new WpsException("目录不存在", 404);
        FileItem it = wps.findChild(pid, name);
        if (it == null) throw new WpsException("文件不存在", 404);
        wps.delete(it.id());
        evict(full + "/" + name);
    }

    public long sizeOf(String dir, String name) {
        String full = resolveDir(dir);
        String pid = wps.resolve(full, false);
        if (pid == null) return 0;
        FileItem it = wps.findChild(pid, name);
        return it == null ? 0 : it.size();
    }

    /* ---------- 健康 ---------- */

    public Map<String, Object> health() {
        long t0 = System.currentTimeMillis();
        boolean ok = true;
        String err = "";
        try {
            wps.listDir("0");
        } catch (Exception e) {
            ok = false;
            err = String.valueOf(e.getMessage());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", ok);
        m.put("wps_latency_ms", System.currentTimeMillis() - t0);
        m.put("error", err);
        boolean dead = wps.isCookieDead();
        m.put("wpsAuth", dead ? "expired" : "ok");
        m.put("wpsAuthMsg", dead ? wps.getCookieDeadReason() : "");
        m.put("wpsAuthAt", wps.getCookieDeadAt());
        m.put("keepAliveAt", wps.getLastKeepAliveAt());
        m.put("keepAliveResult", wps.getLastKeepAliveResult());
        m.put("mem_cache", mem.estimatedSize());
        // Redis 有三种状态：配置里没开 / 开了且连得上 / 开了但连不上
        String redisState = !props.isRedisCacheEnabled() ? "disabled"
                : (redis.isAvailable() ? "on" : "off");
        m.put("redis", redisState);
        m.put("redis_available", redis.isAvailable());
        if (props.isDiskCacheEnabled()) {
            try (var s = Files.list(diskDir)) {
                m.put("disk_cache", s.filter(p -> p.toString().endsWith(".bin")).count());
            } catch (IOException e) {
                m.put("disk_cache", -1);
            }
        } else {
            m.put("disk_cache", "off");
        }
        m.put("cache_policy", (props.isDiskCacheEnabled() ? "disk " : "no-disk ") +
                (props.isRedisCacheEnabled() ? "+redis " : "") + "+mem");
        m.put("upload", stat.snapshot());
        // group_id 属于部署内部信息，不对匿名 health 暴露
        return m;
    }

    /* ---------- 工具 ---------- */

    /** 折叠 "." / ".."：逃出根目录直接拒绝，避免 ../ 穿越到别人目录 */
    private static String squash(String p) {
        java.util.Deque<String> st = new java.util.ArrayDeque<>();
        for (String seg : p.split("/")) {
            if (seg.isEmpty() || ".".equals(seg)) continue;
            if ("..".equals(seg)) {
                if (st.isEmpty()) throw new WpsException("非法路径", 400);
                st.removeLast();
            } else {
                st.addLast(seg);
            }
        }
        return String.join("/", st);
    }

    private String resolveDir(String dir) {
        String root = props.getRoot() == null ? "" : props.getRoot().trim();
        String d = dir == null ? "" : squash(dir.trim());
        if (root.isEmpty()) return d;
        if (d.isEmpty()) return root;
        if (d.equals(root) || d.startsWith(root + "/")) return d;
        return root + "/" + d;
    }

    private String[] splitKey(String key) {
        int i = key.lastIndexOf('/');
        if (i < 0) return new String[]{"", key};
        return new String[]{key.substring(0, i), key.substring(i + 1)};
    }

    public String permanentLink(String fileId) {
        String raw = wps.downloadUrl(fileId);
        if (raw == null || raw.isEmpty()) return "";
        return EXPIRES.matcher(raw).replaceAll(PERM_EXPIRES);
    }

    public String md5hex(byte[] d) {
        try {
            byte[] h = MessageDigest.getInstance("MD5").digest(d);
            StringBuilder sb = new StringBuilder(h.length * 2);
            for (byte x : h) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}