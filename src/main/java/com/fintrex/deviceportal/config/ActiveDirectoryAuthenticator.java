package com.fintrex.deviceportal.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.naming.AuthenticationException;
import javax.naming.CommunicationException;
import javax.naming.Context;
import javax.naming.NamingException;
import javax.naming.ServiceUnavailableException;
import javax.naming.directory.InitialDirContext;
import java.util.Hashtable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Verifies a username/password by binding directly to Active Directory as <username>@<domain> (UPN).
 */
@Component
public class ActiveDirectoryAuthenticator {

    private static final Logger log = LoggerFactory.getLogger(ActiveDirectoryAuthenticator.class);
    private static final Pattern AD_SUB_CODE = Pattern.compile("data ([0-9a-fA-F]{3,4})");

    public record AuthResult(boolean success, String message) {}

    private final String url;
    private final String domain;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;

    public ActiveDirectoryAuthenticator(
            @Value("${app.ad.url:ldap://ad1.fintrex.lk:389}") String url,
            @Value("${app.ad.domain:fintrexfinance.com}") String domain,
            @Value("${app.ad.connect-timeout-ms:5000}") int connectTimeoutMs,
            @Value("${app.ad.read-timeout-ms:5000}") int readTimeoutMs) {
        this.url = url;
        this.domain = domain;
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
    }

    public AuthResult authenticate(String rawUsername, String password) {
        if (rawUsername == null || rawUsername.isBlank() || password == null || password.isEmpty()) {
            return new AuthResult(false, "Username and password are required.");
        }

        String username = rawUsername.trim();
        int atIdx = username.indexOf('@');
        if (atIdx > 0) {
            username = username.substring(0, atIdx).trim();
        }
        int slashIdx = username.lastIndexOf('\\');
        if (slashIdx >= 0) {
            username = username.substring(slashIdx + 1).trim();
        }

        Hashtable<String, String> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
        env.put(Context.PROVIDER_URL, url);
        env.put(Context.SECURITY_AUTHENTICATION, "simple");
        env.put(Context.SECURITY_PRINCIPAL, username + "@" + domain);
        env.put(Context.SECURITY_CREDENTIALS, password);
        env.put(Context.REFERRAL, "ignore");
        env.put("com.sun.jndi.ldap.connect.timeout", String.valueOf(connectTimeoutMs));
        env.put("com.sun.jndi.ldap.read.timeout", String.valueOf(readTimeoutMs));
        env.put("com.sun.jndi.ldap.connect.pool", "false");

        try {
            new InitialDirContext(env).close();
            return new AuthResult(true, "AD authentication successful.");
        } catch (AuthenticationException ex) {
            log.info("AD rejected login for '{}' (AD code {})", username, adSubCode(ex));
            return new AuthResult(false, "Invalid Active Directory username or password.");
        } catch (CommunicationException | ServiceUnavailableException ex) {
            log.error("Active Directory unreachable at {}: {}", url, rootCause(ex));
            return new AuthResult(false, "Active Directory server is unreachable. Please try again later.");
        } catch (NamingException ex) {
            log.error("Unexpected Active Directory error at {} for '{}': {}", url, username, rootCause(ex));
            return new AuthResult(false, "Authentication service error. Please contact IT.");
        } finally {
            env.remove(Context.SECURITY_CREDENTIALS);
        }
    }

    private static String adSubCode(NamingException ex) {
        Matcher m = AD_SUB_CODE.matcher(String.valueOf(ex.getExplanation()));
        return m.find() ? m.group(1) : "unknown";
    }

    private static String rootCause(Throwable ex) {
        Throwable t = ex;
        while (t.getCause() != null && t.getCause() != t) t = t.getCause();
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }
}
