package bes.ucsal.scmaf.gatewayservice.config;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;

import java.util.Arrays;

public class CookieTokenResolver implements BearerTokenResolver {
    private final String nomeCookie;
    public CookieTokenResolver(String nomeCookie) { this.nomeCookie = nomeCookie; }

    @Override
    public String resolve(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        return Arrays.stream(cookies)
                .filter(c -> nomeCookie.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst().orElse(null);
    }
}