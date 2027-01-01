package com.fintrex.deviceportal.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintrex.deviceportal.config.ActiveDirectoryAuthenticator;
import com.fintrex.deviceportal.dto.User;
import com.fintrex.deviceportal.service.UserService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.RequestBody;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Controller
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    public static final String LOGIN_CSRF_ATTR = "LOGIN_CSRF_TOKEN";
    private static final int MAX_LOGIN_ATTEMPTS = 10;
    private static final long RATE_LIMIT_WINDOW_MS = 5 * 60_000L; // 5 minutes

    private record AttemptWindow(int count, long windowStartMs) {}
    private final ConcurrentHashMap<String, AttemptWindow> failedLoginAttempts = new ConcurrentHashMap<>();

    private final UserService userService;
    private final ActiveDirectoryAuthenticator adAuthenticator;

    @Value("${app.auth.server:https://auth.fintrexfinance.com:2083}")
    private String authServer;

    @Value("${app.auth.mode:sso}")
    private String authMode;

    public AuthController(UserService userService, ActiveDirectoryAuthenticator adAuthenticator) {
        this.userService = userService;
        this.adAuthenticator = adAuthenticator;
    }

    private String absoluteUrl(jakarta.servlet.http.HttpServletRequest req, String pathAndQuery) {
        String scheme = req.getScheme();
        String host = req.getServerName();
        int port = req.getServerPort();
        String ctx = req.getContextPath();
        boolean isStd = ("http".equalsIgnoreCase(scheme) && port == 80)
                || ("https".equalsIgnoreCase(scheme) && port == 443);
        if (!pathAndQuery.startsWith("/")) {
            pathAndQuery = "/" + pathAndQuery;
        }
        return scheme + "://" + host + (isStd ? "" : ":" + port) + ctx + pathAndQuery;
    }
    

    private String urlEncode(String v) {
        try {
            return URLEncoder.encode(v, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return v;
        }
    }

    @PostMapping("/login")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> login(
            @RequestParam("username") String username,
            @RequestParam("password") String password,
            HttpServletRequest request,
            HttpSession session) {

        Map<String, Object> response = new HashMap<>();
        String clientIp = extractClientIp(request);
        String rateKey = clientIp + "|" + (username != null ? username.trim().toLowerCase() : "");
        if (isRateLimited(rateKey)) {
            log.warn("Rate-limited login attempt for '{}' from {}", username, clientIp);
            response.put("success", false);
            response.put("message", "Too many failed login attempts. Please wait 5 minutes and try again.");
            return ResponseEntity.status(429).body(response);
        }

        User user;

        if ("ad".equalsIgnoreCase(authMode)) {
            ActiveDirectoryAuthenticator.AuthResult adResult = adAuthenticator.authenticate(username, password);
            if (!adResult.success()) {
                recordFailedAttempt(rateKey);
                response.put("success", false);
                response.put("message", adResult.message());
                return ResponseEntity.status(401).body(response);
            }

            String clean = username != null ? username.trim() : "";
            int at = clean.indexOf('@');
            String shortUser = (at > 0 ? clean.substring(0, at) : clean).toLowerCase().trim();
            int slash = shortUser.lastIndexOf('\\');
            if (slash >= 0) shortUser = shortUser.substring(slash + 1).trim();

            user = userService.getUserByUsername(shortUser);
            if (user == null && clean.contains("@")) {
                user = userService.getUserByEmail(clean);
            }
            if (user == null) {
                user = userService.getUserByEmail(shortUser + "@fintrex.lk");
            }
            if (user == null) {
                user = userService.getUserByEmail(shortUser + "@fintrexfinance.com");
            }
            if (user == null) {
                recordFailedAttempt(rateKey);
                response.put("success", false);
                response.put("message", "AD login succeeded, but user '" + shortUser + "' is not registered in this portal.");
                return ResponseEntity.status(403).body(response);
            }
        } else {
            user = userService.validateUser(username, password);
        }

        if (user != null) {
            failedLoginAttempts.remove(rateKey);
            // Rotate JSESSIONID on authentication to prevent session fixation attacks
            request.changeSessionId();
            session.removeAttribute("loggedOut");
            session.setAttribute("currentUser", user);
            session.setAttribute("permittedScreens", userService.getPermittedScreens(user.getUserTypeId()));

            response.put("success", true);
            response.put("message", "Login successful!");
            return ResponseEntity.ok(response);
        } else {
            recordFailedAttempt(rateKey);
            response.put("success", false);
            response.put("message", "Invalid username or password.");
            return ResponseEntity.badRequest().body(response);
        }
    }

    @PostMapping("/api/login-callback")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> loginCallback(
            @RequestBody(required = false) Map<String, Object> payload,
            HttpServletRequest request,
            HttpSession session) {

        Map<String, Object> response = new HashMap<>();
        String clientIp = extractClientIp(request);

        // 1. Disable SSO callback completely in AD-only environments (e.g. UAT)
        if (!"sso".equalsIgnoreCase(authMode)) {
            response.put("success", false);
            response.put("message", "SSO login callback is disabled in this environment.");
            return ResponseEntity.status(403).body(response);
        }

        // 2. Enforce same-origin Origin/Referer header
        if (!isSameOriginRequest(request)) {
            log.warn("Rejected cross-origin /api/login-callback from IP={}", clientIp);
            response.put("success", false);
            response.put("message", "Forbidden request origin.");
            return ResponseEntity.status(403).body(response);
        }

        // 3. Enforce per-session CSRF token issued when /login was rendered
        String expectedCsrf = session != null ? (String) session.getAttribute(LOGIN_CSRF_ATTR) : null;
        String providedCsrf = request.getHeader("X-CSRF-Token");
        if (expectedCsrf == null || providedCsrf == null || !constantTimeEquals(expectedCsrf, providedCsrf)) {
            log.warn("Rejected /api/login-callback with missing/invalid CSRF token from IP={}", clientIp);
            response.put("success", false);
            response.put("message", "Invalid or missing CSRF token.");
            return ResponseEntity.status(403).body(response);
        }

        // 4. MANDATORY server-side SSO verification against authServer/me (never trust client-supplied email!)
        Map<String, Object> safePayload = payload != null ? payload : Map.of();
        String verifiedEmail = verifySsoIdentityServerSide(request, safePayload);
        if (verifiedEmail == null || verifiedEmail.isBlank()) {
            log.warn("Rejected unverified /api/login-callback (PT-2026_002 protection) from IP={}", clientIp);
            response.put("success", false);
            response.put("message", "SSO session could not be verified with the authentication server.");
            return ResponseEntity.status(401).body(response);
        }

        // If client also supplied an email, ensure it matches the server-verified identity
        String assertedEmail = safePayload.get("email") != null ? String.valueOf(safePayload.get("email")).trim() : "";
        if (!assertedEmail.isEmpty() && !assertedEmail.equalsIgnoreCase(verifiedEmail)) {
            log.warn("SSO identity mismatch on /api/login-callback: asserted='{}' verified='{}' IP={}",
                    assertedEmail, verifiedEmail, clientIp);
            response.put("success", false);
            response.put("message", "SSO identity mismatch.");
            return ResponseEntity.status(401).body(response);
        }

        User user = userService.getUserByEmail(verifiedEmail);
        if (user == null) {
            String derivedUsername = verifiedEmail;
            int at = verifiedEmail.indexOf('@');
            if (at > 0) {
                derivedUsername = verifiedEmail.substring(0, at);
            }
            derivedUsername = derivedUsername.toLowerCase().trim();
            if (!derivedUsername.isEmpty()) {
                user = userService.getUserByUsername(derivedUsername);
            }
        }

        if (user != null) {
            // Rotate JSESSIONID on authentication & consume one-time CSRF nonce
            request.changeSessionId();
            session.removeAttribute(LOGIN_CSRF_ATTR);
            session.removeAttribute("loggedOut");
            session.setAttribute("currentUser", user);
            session.setAttribute("permittedScreens", userService.getPermittedScreens(user.getUserTypeId()));

            response.put("success", true);
            response.put("message", "SSO Login successful!");
            return ResponseEntity.ok(response);
        } else {
            response.put("success", false);
            response.put("message", "User is not authorized for this application.");
            return ResponseEntity.status(401).body(response);
        }
    }

    public static String generateCsrfToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }

    private boolean isRateLimited(String key) {
        AttemptWindow win = failedLoginAttempts.get(key);
        if (win == null) return false;
        if (System.currentTimeMillis() - win.windowStartMs() > RATE_LIMIT_WINDOW_MS) {
            failedLoginAttempts.remove(key);
            return false;
        }
        return win.count() >= MAX_LOGIN_ATTEMPTS;
    }

    private void recordFailedAttempt(String key) {
        long now = System.currentTimeMillis();
        failedLoginAttempts.compute(key, (k, existing) -> {
            if (existing == null || (now - existing.windowStartMs()) > RATE_LIMIT_WINDOW_MS) {
                return new AttemptWindow(1, now);
            }
            return new AttemptWindow(existing.count() + 1, existing.windowStartMs());
        });
    }

    private String extractClientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }

    private boolean isSameOriginRequest(HttpServletRequest req) {
        String origin = req.getHeader("Origin");
        String referer = req.getHeader("Referer");
        String candidate = (origin != null && !origin.isBlank()) ? origin : referer;
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(candidate);
            String reqHost = uri.getHost();
            if (reqHost == null || reqHost.isBlank()) return false;

            if (reqHost.equalsIgnoreCase(req.getServerName())) return true;

            String xfh = req.getHeader("X-Forwarded-Host");
            if (xfh != null && !xfh.isBlank()) {
                String forwardedHost = xfh.split(",")[0].trim().replaceFirst(":\\d+$", "");
                if (reqHost.equalsIgnoreCase(forwardedHost)) return true;
            }
            String hostHeader = req.getHeader("Host");
            if (hostHeader != null && !hostHeader.isBlank()) {
                String h = hostHeader.trim().replaceFirst(":\\d+$", "");
                if (reqHost.equalsIgnoreCase(h)) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private String extractToken(HttpServletRequest req, Map<String, Object> payload) {
        String authHeader = req.getHeader("Authorization");
        if (authHeader != null && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String t = authHeader.substring(7).trim();
            if (!t.isEmpty()) return t;
        }
        for (String key : new String[]{"token", "accessToken", "access_token", "jwt", "idToken", "id_token"}) {
            Object v = payload.get(key);
            if (v != null && !String.valueOf(v).isBlank()) {
                return String.valueOf(v).trim();
            }
        }
        return null;
    }

    private String extractForwardableSsoCookies(HttpServletRequest req) {
        String rawCookie = req.getHeader("Cookie");
        if (rawCookie == null || rawCookie.isBlank()) return null;
        StringBuilder sb = new StringBuilder();
        for (String part : rawCookie.split(";")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;
            // Do not forward the portal's own JSESSIONID to the SSO auth server
            if (trimmed.regionMatches(true, 0, "JSESSIONID=", 0, 11)) continue;
            if (sb.length() > 0) sb.append("; ");
            sb.append(trimmed);
        }
        return sb.length() > 0 ? sb.toString() : null;
    }

    /**
     * Verifies the caller's SSO session directly with authServer/me using either a Bearer token
     * or forwarded parent-domain SSO cookies. Returns the server-verified email, or null if invalid.
     */
    private String verifySsoIdentityServerSide(HttpServletRequest req, Map<String, Object> payload) {
        String token = extractToken(req, payload);
        String ssoCookies = extractForwardableSsoCookies(req);
        if (token == null && ssoCookies == null) {
            return null;
        }
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            HttpRequest.Builder rb = HttpRequest.newBuilder()
                    .uri(URI.create(authServer + "/me"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/json")
                    .GET();
            if (token != null) {
                rb.header("Authorization", "Bearer " + token);
            }
            if (ssoCookies != null) {
                rb.header("Cookie", ssoCookies);
            }
            HttpResponse<String> resp = client.send(rb.build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200 || resp.body() == null || resp.body().isBlank()) {
                log.warn("SSO verification {}/me returned HTTP {}", authServer, resp.statusCode());
                return null;
            }
            Map<String, Object> verified = OBJECT_MAPPER.readValue(
                    resp.body(), new TypeReference<Map<String, Object>>() {});
            Object emailObj = verified.get("email");
            if (emailObj == null && verified.get("user") instanceof Map<?, ?> u) {
                emailObj = u.get("email");
            }
            if (emailObj == null && verified.get("data") instanceof Map<?, ?> d) {
                emailObj = d.get("email");
            }
            return emailObj != null ? String.valueOf(emailObj).trim() : null;
        } catch (Exception e) {
            log.warn("Server-side SSO verification against {}/me failed: {}", authServer, e.getMessage());
            return null;
        }
    }
    

    @GetMapping("/sso-logout")
    public String ssoLogout(jakarta.servlet.http.HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        HttpSession newSession = request.getSession(true);
        newSession.setAttribute("loggedOut", true);
        
        String backToLogin = absoluteUrl(request, "/login");
        
        return "redirect:" + authServer + "/auth/sso-logout?client_redirect_uri=" + urlEncode(backToLogin);
    }

    @GetMapping("/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        expireSessionCookies(request, response);
        return "redirect:/login";
    }

    @GetMapping("/api/logout")
    @ResponseBody
    public ResponseEntity<Void> apiLogout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        expireSessionCookies(request, response);
        return ResponseEntity.ok().build();
    }

    private void expireSessionCookies(HttpServletRequest req, HttpServletResponse resp) {
        killCookie(resp, "JSESSIONID", "/", req.isSecure());
        String ctx = req.getContextPath();
        if (ctx != null && !ctx.isBlank() && !"/".equals(ctx)) {
            killCookie(resp, "JSESSIONID", ctx, req.isSecure());
        }
    }

    private static void killCookie(HttpServletResponse resp, String name, String path, boolean secure) {
        Cookie c = new Cookie(name, "");
        c.setHttpOnly(true);
        c.setSecure(secure);
        c.setPath(path);
        c.setMaxAge(0);
        resp.addCookie(c);
    }

    
    @GetMapping("/api/keep-alive")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> keepAlive(jakarta.servlet.http.HttpServletRequest request) {
        Map<String, Object> response = new HashMap<>();
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute("currentUser") != null) {
            User user = (User) session.getAttribute("currentUser");
            int maxInactiveInterval = session.getMaxInactiveInterval();
            response.put("success", true);
            response.put("message", "Session extended successfully.");
            response.put("username", user.getUsername());
            response.put("maxInactiveInterval", maxInactiveInterval);
            return ResponseEntity.ok(response);
        } else {
            response.put("success", false);
            response.put("message", "Session expired or invalid.");
            return ResponseEntity.status(401).body(response);
        }
    }
}
