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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.math.BigInteger;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.io.InputStream;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Controller
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    public static final String LOGIN_CSRF_ATTR = "LOGIN_CSRF_TOKEN";

    private static final int MAX_LOGIN_ATTEMPTS = 10;
    private static final long RATE_LIMIT_WINDOW_MS = 5 * 60_000L; // 5 minutes
    private static final long JWKS_CACHE_TTL_MS = 60 * 60_000L;   // 1 hour

    private record AttemptWindow(int count, long windowStartMs) {}
    private final ConcurrentHashMap<String, AttemptWindow> failedLoginAttempts = new ConcurrentHashMap<>();

    private final Object jwksLock = new Object();
    private volatile PublicKey bundledPublicKey;
    private volatile boolean bundledKeyLoaded = false;
    private volatile Map<String, PublicKey> jwksCache = Map.of();
    private volatile long jwksCachedAt = 0L;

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

    private String absoluteUrl(HttpServletRequest req, String pathAndQuery) {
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

        // 3. Enforce per-session CSRF token issued when /login rendered
        String expectedCsrf = session != null ? (String) session.getAttribute(LOGIN_CSRF_ATTR) : null;
        String providedCsrf = request.getHeader("X-CSRF-Token");
        if (expectedCsrf == null || providedCsrf == null || !constantTimeEquals(expectedCsrf, providedCsrf)) {
            log.warn("Rejected /api/login-callback with missing/invalid CSRF token from IP={}", clientIp);
            response.put("success", false);
            response.put("message", "Invalid or missing CSRF token.");
            return ResponseEntity.status(403).body(response);
        }

        // 4. Cryptographically verify the RS256 JWT signed by auth.fintrexfinance.com:2083 via /.well-known/jwks.json
        Map<String, Object> safePayload = payload != null ? payload : Map.of();
        String token = extractToken(request, safePayload);
        String verifiedEmail = verifySignedSsoJwt(token);
        if (verifiedEmail == null || verifiedEmail.isBlank()) {
            log.warn("Rejected unverified /api/login-callback (invalid/missing RS256 SSO JWT) from IP={}", clientIp);
            response.put("success", false);
            response.put("message", "SSO token could not be verified. Please sign in again.");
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

    /**
     * Verifies an RS256 JWT signed by authServer using its public key from /.well-known/jwks.json.
     * Validates algorithm (RS256), RSA signature, issuer (iss), and expiration (exp).
     * Returns the verified email claim, or null if verification fails.
     */
    private String verifySignedSsoJwt(String jwt) {
        if (jwt == null || jwt.isBlank()) return null;
        String[] parts = jwt.split("\\.");
        if (parts.length != 3) return null;

        try {
            Base64.Decoder urlDecoder = Base64.getUrlDecoder();
            Map<String, Object> header = OBJECT_MAPPER.readValue(
                    urlDecoder.decode(parts[0]), new TypeReference<Map<String, Object>>() {});
            if (!"RS256".equals(header.get("alg"))) {
                log.warn("Rejected SSO JWT with unsupported alg={}", header.get("alg"));
                return null;
            }
            String kid = header.get("kid") != null ? String.valueOf(header.get("kid")) : null;

            PublicKey publicKey = resolveJwksKey(kid);
            if (publicKey == null) {
                log.warn("No matching public key found in {}/.well-known/jwks.json for kid={}", authServer, kid);
                return null;
            }

            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(publicKey);
            sig.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8));
            byte[] sigBytes = urlDecoder.decode(parts[2]);
            if (!sig.verify(sigBytes)) {
                log.warn("SSO JWT RS256 signature verification failed");
                return null;
            }

            Map<String, Object> claims = OBJECT_MAPPER.readValue(
                    urlDecoder.decode(parts[1]), new TypeReference<Map<String, Object>>() {});

            // Verify issuer
            String iss = claims.get("iss") != null ? String.valueOf(claims.get("iss")).trim() : "";
            String expectedIss = authServer.replaceAll("/+$", "");
            if (!iss.replaceAll("/+$", "").equalsIgnoreCase(expectedIss)) {
                log.warn("SSO JWT issuer mismatch: got='{}' expected='{}'", iss, expectedIss);
                return null;
            }

            // Verify expiration (30s clock skew tolerance)
            Object expObj = claims.get("exp");
            if (!(expObj instanceof Number expNum)) {
                return null;
            }
            long nowSec = System.currentTimeMillis() / 1000L;
            if (expNum.longValue() + 30L < nowSec) {
                log.warn("SSO JWT expired at {}", expNum.longValue());
                return null;
            }

            Object emailObj = claims.get("email");
            return emailObj != null ? String.valueOf(emailObj).trim() : null;
        } catch (Exception e) {
            log.warn("SSO JWT verification error: {}", e.getMessage());
            return null;
        }
    }

    private PublicKey resolveJwksKey(String kid) {
        // 1. Prefer bundled local RSA public key (zero outbound HTTP / zero Cloudflare dependency)
        PublicKey local = getBundledPublicKey();
        if (local != null) {
            return local;
        }
        // 2. Fallback to remote JWKS endpoint
        Map<String, PublicKey> keys = getJwksKeys(false);
        PublicKey key = pickKey(keys, kid);
        if (key == null) {
            keys = getJwksKeys(true);
            key = pickKey(keys, kid);
        }
        return key;
    }

    private PublicKey getBundledPublicKey() {
        if (bundledKeyLoaded) return bundledPublicKey;
        synchronized (jwksLock) {
            if (bundledKeyLoaded) return bundledPublicKey;
            try (InputStream is = getClass().getClassLoader().getResourceAsStream("certs/sso-public.pem")) {
                if (is != null) {
                    String pem = new String(is.readAllBytes(), StandardCharsets.UTF_8)
                            .replace("-----BEGIN PUBLIC KEY-----", "")
                            .replace("-----END PUBLIC KEY-----", "")
                            .replaceAll("\\s+", "");
                    byte[] der = Base64.getDecoder().decode(pem);
                    bundledPublicKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
                    log.info("Loaded bundled SSO RSA public key from classpath:certs/sso-public.pem");
                }
            } catch (Exception e) {
                log.warn("Unable to load classpath:certs/sso-public.pem: {}", e.getMessage());
            }
            bundledKeyLoaded = true;
            return bundledPublicKey;
        }
    }

    private PublicKey pickKey(Map<String, PublicKey> keys, String kid) {
        if (keys == null || keys.isEmpty()) return null;
        if (kid != null && keys.containsKey(kid)) return keys.get(kid);
        return keys.values().iterator().next();
    }

    @SuppressWarnings("unchecked")
    private Map<String, PublicKey> getJwksKeys(boolean forceRefresh) {
        long now = System.currentTimeMillis();
        if (!forceRefresh && !jwksCache.isEmpty() && (now - jwksCachedAt) < JWKS_CACHE_TTL_MS) {
            return jwksCache;
        }
        synchronized (jwksLock) {
            now = System.currentTimeMillis();
            if (!forceRefresh && !jwksCache.isEmpty() && (now - jwksCachedAt) < JWKS_CACHE_TTL_MS) {
                return jwksCache;
            }
            try {
                String jwksUrl = authServer.replaceAll("/+$", "") + "/.well-known/jwks.json";
                HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(jwksUrl))
                        .timeout(Duration.ofSeconds(5))
                        .header("Accept", "application/json")
                        .GET()
                        .build();
                HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() != 200 || resp.body() == null) {
                    log.warn("Failed to fetch JWKS from {}: HTTP {}", jwksUrl, resp.statusCode());
                    return jwksCache;
                }
                Map<String, Object> doc = OBJECT_MAPPER.readValue(resp.body(), new TypeReference<Map<String, Object>>() {});
                Object keysObj = doc.get("keys");
                if (!(keysObj instanceof List<?> keyList)) {
                    return jwksCache;
                }
                Base64.Decoder urlDecoder = Base64.getUrlDecoder();
                KeyFactory kf = KeyFactory.getInstance("RSA");
                Map<String, PublicKey> loaded = new HashMap<>();
                for (Object item : keyList) {
                    if (!(item instanceof Map<?, ?> jwk)) continue;
                    if (!"RSA".equals(jwk.get("kty"))) continue;
                    String nStr = jwk.get("n") != null ? String.valueOf(jwk.get("n")) : null;
                    String eStr = jwk.get("e") != null ? String.valueOf(jwk.get("e")) : null;
                    if (nStr == null || eStr == null) continue;
                    BigInteger modulus = new BigInteger(1, urlDecoder.decode(nStr));
                    BigInteger exponent = new BigInteger(1, urlDecoder.decode(eStr));
                    PublicKey pk = kf.generatePublic(new RSAPublicKeySpec(modulus, exponent));
                    String kId = jwk.get("kid") != null ? String.valueOf(jwk.get("kid")) : "default";
                    loaded.put(kId, pk);
                }
                if (!loaded.isEmpty()) {
                    jwksCache = Map.copyOf(loaded);
                    jwksCachedAt = System.currentTimeMillis();
                    log.info("Loaded {} RSA public key(s) from {}", loaded.size(), jwksUrl);
                }
            } catch (Exception e) {
                log.warn("Unable to load JWKS from {}: {}", authServer, e.getMessage());
            }
            return jwksCache;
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

    @GetMapping("/sso-logout")
    public String ssoLogout(HttpServletRequest request) {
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
    public ResponseEntity<Map<String, Object>> keepAlive(HttpServletRequest request) {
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
