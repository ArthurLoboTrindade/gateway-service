package bes.ucsal.scmaf.gatewayservice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.*;

public class TokenDoCookieFilter extends OncePerRequestFilter {

    private final String nomeCookie;

    public TokenDoCookieFilter(String nomeCookie) { this.nomeCookie = nomeCookie; }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String token = lerCookie(req);
        if (token == null || req.getHeader(HttpHeaders.AUTHORIZATION) != null) {
            chain.doFilter(req, res);
            return;
        }
        String valor = "Bearer " + token;
        chain.doFilter(new HttpServletRequestWrapper(req) {
            @Override public String getHeader(String nome) {
                return HttpHeaders.AUTHORIZATION.equalsIgnoreCase(nome) ? valor : super.getHeader(nome);
            }
            @Override public Enumeration<String> getHeaders(String nome) {
                return HttpHeaders.AUTHORIZATION.equalsIgnoreCase(nome)
                        ? Collections.enumeration(List.of(valor)) : super.getHeaders(nome);
            }
            @Override public Enumeration<String> getHeaderNames() {
                List<String> nomes = Collections.list(super.getHeaderNames());
                nomes.add(HttpHeaders.AUTHORIZATION);
                return Collections.enumeration(nomes);
            }
        }, res);
    }

    private String lerCookie(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies();
        if (cookies == null) return null;
        return Arrays.stream(cookies).filter(c -> nomeCookie.equals(c.getName()))
                .map(Cookie::getValue).findFirst().orElse(null);
    }
}
