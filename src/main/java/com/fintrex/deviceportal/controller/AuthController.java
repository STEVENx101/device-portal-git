package com.fintrex.deviceportal.controller;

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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Controller
public class AuthController {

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
            HttpSession session) {

        Map<String, Object> response = new HashMap<>();
        User user;

        if ("ad".equalsIgnoreCase(authMode)) {
            ActiveDirectoryAuthenticator.AuthResult adResult = adAuthenticator.authenticate(username, password);
            if (!adResult.success()) {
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
                response.put("success", false);
                response.put("message", "AD login succeeded, but user '" + shortUser + "' is not registered in this portal.");
                return ResponseEntity.status(403).body(response);
            }
        } else {
            user = userService.validateUser(username, password);
        }

        if (user != null) {
            session.removeAttribute("loggedOut"); // Clear logged out flag if set
            session.setAttribute("currentUser", user);
            session.setAttribute("permittedScreens", userService.getPermittedScreens(user.getUserTypeId()));

            response.put("success", true);
            response.put("message", "Login successful!");
            return ResponseEntity.ok(response);
        } else {
            response.put("success", false);
            response.put("message", "Invalid username or password.");
            return ResponseEntity.badRequest().body(response);
        }
    }

    @PostMapping("/api/login-callback")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> loginCallback(@RequestBody Map<String, Object> payload, HttpSession session) {
        Map<String, Object> response = new HashMap<>();
        String email = payload.get("email") != null ? String.valueOf(payload.get("email")) : "";
        String name = payload.get("name") != null ? String.valueOf(payload.get("name")) : "";
        
        email = email.trim();
        
        User user = null;
        if (!email.isEmpty()) {
            user = userService.getUserByEmail(email);
        }
        
        if (user == null) {
            // Try deriving username (e.g. janudav from janudav@fintrex.lk)
            String derivedUsername = email;
            int at = email.indexOf('@');
            if (at > 0) {
                derivedUsername = email.substring(0, at);
            }
            derivedUsername = derivedUsername.toLowerCase().trim();
            if (!derivedUsername.isEmpty()) {
                user = userService.getUserByUsername(derivedUsername);
            }
        }

        if (user != null) {
            session.removeAttribute("loggedOut");
            session.setAttribute("currentUser", user);
            session.setAttribute("permittedScreens", userService.getPermittedScreens(user.getUserTypeId()));
            
            response.put("success", true);
            response.put("message", "SSO Login successful!");
            return ResponseEntity.ok(response);
        } else {
            response.put("success", false);
            response.put("message", "User with email " + email + " is not authorized for this application.");
            return ResponseEntity.status(401).body(response);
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
