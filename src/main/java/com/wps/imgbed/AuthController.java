package com.wps.imgbed;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final JwtUtil jwt;

    public AuthController(AuthService auth, JwtUtil jwt) {
        this.auth = auth;
        this.jwt = jwt;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> body) {
        return auth.login(body.get("username"), body.get("password"));
    }

    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody Map<String, String> body) {
        return auth.register(body.get("username"), body.get("password"), body.get("displayName"));
    }

    @PostMapping("/password")
    public Map<String, Object> changePassword(@RequestBody Map<String, String> body, HttpServletRequest req) {
        long uid = jwt.verify(extract(req));
        if (uid < 0) throw new WpsException("未登录", 401);
        return auth.changePassword(uid, body.get("oldPassword"), body.get("newPassword"));
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpServletRequest req) {
        long uid = jwt.verify(extract(req));
        if (uid < 0) throw new WpsException("未登录", 401);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("user", auth.view(auth.require(uid)));
        return m;
    }

    static String extract(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        if (h != null && h.startsWith("Bearer ")) return h.substring(7);
        String q = req.getParameter("token");
        return q;
    }
}