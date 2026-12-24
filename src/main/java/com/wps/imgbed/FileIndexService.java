// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import com.wps.imgbed.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 用户文件索引: WPS 列表只能按目录逐页拉, 实时遍历大目录太慢. */
@Service
public class FileIndexService {

    private static final Logger log = LoggerFactory.getLogger(FileIndexService.class);

    private static final Set<String> IMAGE = Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "ico", "avif", "heic", "tiff");
    private static final Set<String> DOC = Set.of("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf", "odt", "ods", "odp", "epub");
    private static final Set<String> VIDEO = Set.of("mp4", "mov", "avi", "mkv", "webm", "flv", "wmv", "m4v", "mpeg", "mpg", "ts");
    private static final Set<String> AUDIO = Set.of("mp3", "wav", "flac", "aac", "ogg", "m4a", "wma", "opus", "aiff");
    private static final Set<String> ZIP = Set.of("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "iso");

    private final JdbcTemplate jdbc;
    private final ImageService svc;
    private final WpsProperties props;
    private final UserMapper users;
    private final Map<Long, Boolean> running = new ConcurrentHashMap<>();
    private final Map<Long, long[]> progress = new ConcurrentHashMap<>();

    public FileIndexService(JdbcTemplate jdbc, ImageService svc, WpsProperties props, UserMapper users) {
        this.jdbc = jdbc;
        this.svc = svc;
        this.props = props;
        this.users = users;
        init();
    }

    private void init() {
        try {
            jdbc.execute("create table if not exists file_index ("
                    + "id bigint auto_increment primary key, "
                    + "user_id bigint not null, "
                    + "rel varchar(700) not null, "
                    + "dir varchar(500) not null default '', "
                    + "name varchar(255) not null, "
                    + "is_dir tinyint(1) not null default 0, "
                    + "size bigint not null default 0, "
                    + "mtime double not null default 0, "
                    + "indexed_at datetime not null, "
                    + "unique key uk_user_rel (user_id, rel), "
                    + "key idx_user_mtime (user_id, is_dir, mtime)"
                    + ") engine=InnoDB default charset=utf8mb4");
        } catch (Exception e) {
            log.warn("file_index 建表失败: {}", e.getMessage());
        }
    }

    public static String normDir(String dir) {
        String d = dir == null ? "" : dir.trim();
        while (d.startsWith("/")) d = d.substring(1);
        while (d.endsWith("/")) d = d.substring(0, d.length() - 1);
        return d;
    }

    public static String rel(String dir, String name) {
        String d = normDir(dir);
        return d.isEmpty() ? name : d + "/" + name;
    }

    public static String rootDir(User u) {
        String r = u.getRootDir();
        if (r == null || r.isBlank()) r = "users/" + u.getUsername();
        while (r.startsWith("/")) r = r.substring(1);
        while (r.endsWith("/")) r = r.substring(0, r.length() - 1);
        return r;
    }

    private static String likePrefix(String rel) {
        String esc = rel.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return esc + "/%";
    }

    private static long num(Object o) {
        return o instanceof Number n ? n.longValue() : 0L;
    }

    public static String catOf(String name) {
        String e = ext(name);
        if (IMAGE.contains(e)) return "image";
        if (DOC.contains(e)) return "doc";
        if (VIDEO.contains(e)) return "video";
        if (AUDIO.contains(e)) return "audio";
        if (ZIP.contains(e)) return "zip";
        return "other";
    }

    private static String ext(String name) {
        if (name == null) return "";
        int i = name.lastIndexOf('.');
        return i > 0 ? name.substring(i + 1).toLowerCase() : "";
    }

    public void upsert(long userId, String dir, String name, boolean isDir, long size, double mtime) {
        try {
            String d = normDir(dir);
            if (name == null || name.isBlank()) return;
            jdbc.update("insert into file_index(user_id, rel, dir, name, is_dir, size, mtime, indexed_at) "
                            + "values(?,?,?,?,?,?,?,now()) "
                            + "on duplicate key update dir=values(dir), name=values(name), is_dir=values(is_dir), "
                            + "size=values(size), mtime=values(mtime), indexed_at=now()",
                    userId, rel(d, name), d, name, isDir ? 1 : 0, Math.max(0, size), mtime);
        } catch (Exception e) {
            log.warn("file_index upsert 失败 user={} dir={} name={}: {}", userId, dir, name, e.getMessage());
        }
    }

    public void remove(long userId, String dir, String name) {
        try {
            String r = rel(dir, name);
            jdbc.update("delete from file_index where user_id=? and (rel=? or rel like ?)", userId, r, likePrefix(r));
        } catch (Exception e) {
            log.warn("file_index remove 失败: {}", e.getMessage());
        }
    }

    public void rename(long userId, String dir, String oldName, String newName) {
        try {
            String d = normDir(dir);
            String oldRel = rel(d, oldName);
            String newRel = rel(d, newName);
            jdbc.update("update file_index set rel=?, name=?, indexed_at=now() where user_id=? and rel=?", newRel, newName, userId, oldRel);
            jdbc.update("update file_index set rel=concat(?, substring(rel, ?)), dir=concat(?, substring(dir, ?)), indexed_at=now() "
                            + "where user_id=? and rel like ?",
                    newRel, oldRel.length() + 1, newRel, oldRel.length() + 1, userId, likePrefix(oldRel));
        } catch (Exception e) {
            log.warn("file_index rename 失败: {}", e.getMessage());
        }
    }

    public void move(long userId, String fromDir, String name, String toDir) {
        try {
            String from = rel(fromDir, name);
            String to = rel(toDir, name);
            String newDir = normDir(toDir);
            jdbc.update("update file_index set rel=?, dir=?, indexed_at=now() where user_id=? and rel=?", to, newDir, userId, from);
            jdbc.update("update file_index set rel=concat(?, substring(rel, ?)), dir=concat(?, substring(dir, ?)), indexed_at=now() "
                            + "where user_id=? and rel like ?",
                    to, from.length() + 1, to, from.length() + 1, userId, likePrefix(from));
        } catch (Exception e) {
            log.warn("file_index move 失败: {}", e.getMessage());
        }
    }

    public boolean isEmpty(long userId) {
        try {
            Long n = jdbc.queryForObject("select count(*) from file_index where user_id=?", Long.class, userId);
            return n == null || n == 0;
        } catch (Exception e) {
            return true;
        }
    }

    public boolean isRunning(long userId) {
        return Boolean.TRUE.equals(running.get(userId));
    }

    public List<Map<String, Object>> recent(User u, int limit) {
        String root = rootDir(u);
        String token = props.getViewToken();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select rel, dir, name, size, mtime from file_index "
                        + "where user_id=? and is_dir=0 order by mtime desc limit ?", u.getId(), limit);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String r = String.valueOf(row.get("rel"));
            String d = String.valueOf(row.get("dir"));
            String full = root + "/" + r;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", row.get("name"));
            m.put("size", row.get("size"));
            m.put("id", "ix-" + r);
            m.put("dir", false);
            m.put("mtime", row.get("mtime"));
            m.put("path", full);
            m.put("parent", d);
            m.put("view", "/view/" + full + "?t=" + token);
            items.add(m);
        }
        return items;
    }

    public Map<String, Object> stats(User u) {
        long uid = u.getId();
        Map<String, Object> st = new LinkedHashMap<>();
        long fileCount = 0, dirCount = 0, totalSize = 0;
        try {
            Map<String, Object> agg = jdbc.queryForMap(
                    "select count(*) files, coalesce(sum(size),0) total from file_index where user_id=? and is_dir=0", uid);
            fileCount = num(agg.get("files"));
            totalSize = num(agg.get("total"));
            Long d = jdbc.queryForObject("select count(*) from file_index where user_id=? and is_dir=1", Long.class, uid);
            dirCount = d == null ? 0 : d;
        } catch (Exception e) {
            log.debug("stats agg 失败: {}", e.getMessage());
        }
        st.put("fileCount", fileCount);
        st.put("dirCount", dirCount);
        st.put("totalSize", totalSize);

        Map<String, Object> months = new LinkedHashMap<>();
        long mc = 0, ms = 0;
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select concat(year(from_unixtime(mtime)), '-', month(from_unixtime(mtime))) k, "
                            + "count(*) c, coalesce(sum(size),0) s from file_index "
                            + "where user_id=? and is_dir=0 and mtime>0 group by k", uid);
            for (Map<String, Object> r : rows) {
                Map<String, Object> v = new LinkedHashMap<>();
                v.put("count", num(r.get("c")));
                v.put("size", num(r.get("s")));
                months.put(String.valueOf(r.get("k")), v);
            }
        } catch (Exception e) {
            log.debug("stats months 失败: {}", e.getMessage());
        }
        java.time.LocalDate now = java.time.LocalDate.now();
        String curKey = now.getYear() + "-" + now.getMonthValue();
        Object cur = months.get(curKey);
        if (cur instanceof Map<?, ?> cm) {
            mc = num(cm.get("count"));
            ms = num(cm.get("size"));
        }
        st.put("monthCount", mc);
        st.put("monthSize", ms);
        st.put("months", months);

        long cut = System.currentTimeMillis() / 1000 - 30L * 86400;
        long recent30 = 0;
        try {
            Long rc = jdbc.queryForObject("select count(*) from file_index where user_id=? and is_dir=0 and mtime>=?",
                    Long.class, uid, (double) cut);
            recent30 = rc == null ? 0 : rc;
        } catch (Exception e) {
            log.debug("stats recent30 失败: {}", e.getMessage());
        }
        st.put("recent30", recent30);

        Map<String, Long> types = new LinkedHashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String id : List.of("image", "doc", "video", "audio", "zip", "other")) { types.put(id, 0L); counts.put(id, 0L); }
        String biggestName = null, biggestPath = null;
        long biggestSize = -1;
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select rel, name, size from file_index where user_id=? and is_dir=0", uid);
            for (Map<String, Object> r : rows) {
                String name = String.valueOf(r.get("name"));
                long size = num(r.get("size"));
                String id = catOf(name);
                types.put(id, types.get(id) + size);
                counts.put(id, counts.get(id) + 1);
                if (size > biggestSize) {
                    biggestSize = size;
                    biggestName = name;
                    biggestPath = rootDir(u) + "/" + r.get("rel");
                }
            }
        } catch (Exception e) {
            log.debug("stats 分类失败: {}", e.getMessage());
        }
        st.put("types", types);
        st.put("catCounts", counts);
        if (biggestName != null) {
            Map<String, Object> b = new LinkedHashMap<>();
            b.put("name", biggestName);
            b.put("size", biggestSize);
            b.put("path", biggestPath);
            st.put("biggest", b);
        } else {
            st.put("biggest", null);
        }
        return st;
    }

    public boolean startReindex(User u) {
        long uid = u.getId();
        if (running.putIfAbsent(uid, Boolean.TRUE) != null) return false;
        progress.put(uid, new long[]{0, 0, 0});
        Thread t = new Thread(() -> {
            try {
                doReindex(u);
            } catch (Throwable e) {
                log.warn("reindex user={} 异常: {}", u.getUsername(), e.toString());
            } finally {
                running.remove(uid);
            }
        }, "reindex-" + u.getUsername());
        t.setDaemon(true);
        t.start();
        return true;
    }

    public long[] reindexProgress(long uid) {
        return progress.getOrDefault(uid, new long[]{0, 0, 0});
    }

    private void doReindex(User u) {
        long uid = u.getId();
        String root = rootDir(u);
        long t0 = System.currentTimeMillis();
        Timestamp startSql = new Timestamp((t0 / 1000 - 2) * 1000L);
        Deque<String> q = new ArrayDeque<>();
        q.add("");
        long dirs = 0, files = 0, failed = 0;
        log.info("reindex start user={} root={}", u.getUsername(), root);
        while (!q.isEmpty()) {
            String p = q.poll();
            List<Map<String, Object>> list;
            try {
                list = svc.listAll(p.isEmpty() ? root : root + "/" + p);
            } catch (Exception e) {
                failed++;
                log.warn("reindex list 失败 path={}: {}", p, e.getMessage());
                continue;
            }
            for (Map<String, Object> it : list) {
                String name = String.valueOf(it.get("name"));
                boolean dir = Boolean.TRUE.equals(it.get("dir"));
                long size = num(it.get("size"));
                double mtime = it.get("mtime") instanceof Number n ? n.doubleValue() : 0;
                upsert(uid, p, name, dir, size, mtime);
                if (dir) q.add(p.isEmpty() ? name : p + "/" + name);
                else files++;
            }
            dirs++;
            progress.put(uid, new long[]{dirs, files, q.size()});
            if (dirs % 100 == 0) {
                log.info("reindex user={} dirs={} files={} queue={}", u.getUsername(), dirs, files, q.size());
            }
        }
        try {
            jdbc.update("delete from file_index where user_id=? and indexed_at < ?", uid, startSql);
        } catch (Exception e) {
            log.warn("reindex 清理旧行失败: {}", e.getMessage());
        }
        if (failed == 0) {
            try {
                Long sum = jdbc.queryForObject("select coalesce(sum(size),0) from file_index where user_id=? and is_dir=0", Long.class, uid);
                users.updateUsed(uid, sum == null ? 0 : sum);
            } catch (Exception e) {
                log.warn("reindex 校准 used_bytes 失败: {}", e.getMessage());
            }
        }
        progress.put(uid, new long[]{dirs, files, 0});
        log.info("reindex done user={} dirs={} files={} failed={} ms={}", u.getUsername(), dirs, files, failed, System.currentTimeMillis() - t0);
    }
}
