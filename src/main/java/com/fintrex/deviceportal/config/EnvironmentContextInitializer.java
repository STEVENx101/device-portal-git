package com.fintrex.deviceportal.config;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.ServletContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Exposes active environment (UAT vs PROD) and auth mode (ad vs sso) to all JSP views.
 */
@Component
public class EnvironmentContextInitializer {

    private final ServletContext servletContext;
    private final Environment environment;

    @Value("${app.env:PROD}")
    private String appEnv;

    @Value("${app.auth.mode:sso}")
    private String authMode;

    public EnvironmentContextInitializer(ServletContext servletContext, Environment environment) {
        this.servletContext = servletContext;
        this.environment = environment;
    }

    @PostConstruct
    public void init() {
        boolean uatProfile = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> "uat".equalsIgnoreCase(p));
        boolean isUat = uatProfile || "UAT".equalsIgnoreCase(appEnv);
        servletContext.setAttribute("isUatEnv", isUat);
        servletContext.setAttribute("appEnv", isUat ? "UAT" : appEnv.toUpperCase());
        servletContext.setAttribute("authMode", authMode != null ? authMode.trim().toLowerCase() : "sso");
    }
}
