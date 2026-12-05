package com.wps.imgbed;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** 极简 JWT（HS256），不引第三方库 */
@Component
public class JwtUtil {

    @Value("${wps.jwt-secret:change-me-please-32bytes-minimum!!}")
    private String secret;

    @Value("${wps.jwt-ttl-hours:168}")
    private long ttlHours;

    public String sign(long uid, String username) {
        String header = b64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        long exp = System.currentTimeMillis() / 1000 + ttlHours * 3600;
        String payload = b64("{\"uid\":" + uid + ",\"u\":\"" + username + "\",\"exp\":" + exp + "}");
        String data = header + "." + payload;
        return data + "." + b64(hmac(data));
    }

    /** 返回 uid，失败返回 -1 */
    public long verify(String token) {
        if (token == null) return -1;
        String[] p = token.split("\\.");
        if (p.length != 3) return -1;
        String data = p[0] + "." + p[1];
        String expect = b64(hmac(data));
        if (!constantTimeEquals(expect, p[2])) return -1;
        try {
            String json = new String(Base64.getUrlDecoder().decode(p[1]), StandardCharsets.UTF_8);
            int i = json.indexOf("\"exp\":");
            if (i < 0) return -1;
            int j = json.indexOf('}', i);
            long exp = Long.parseLong(json.substring(i + 6, j).trim());
            if (System.currentTimeMillis() / 1000 > exp) return -1;
            int u = json.indexOf("\"uid\":");
            int v = json.indexOf(',', u);
            return Long.parseLong(json.substring(u + 6, v).trim());
        } catch (Exception e) {
            return -1;
        }
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签名失败", e);
        }
    }

    private String b64(String s) {
        return b64(s.getBytes(StandardCharsets.UTF_8));
    }

    private String b64(byte[] b) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) return false;
        int r = 0;
        for (int i = 0; i < a.length(); i++) r |= a.charAt(i) ^ b.charAt(i);
        return r == 0;
    }
}