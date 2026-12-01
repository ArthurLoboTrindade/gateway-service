package bes.ucsal.scmaf.gatewayservice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.*;

/** Apaga a identidade enviada pelo cliente e põe a do JWT validado. */
public class IdentidadeFilter extends OncePerRequestFilter {

    static final List<String> CABECALHOS =
            List.of("X-Usuario-Id", "X-Usuario-Login", "X-Usuario-Perfis", "X-UC-Id");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Map<String, String> identidade = new LinkedHashMap<>();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            Jwt jwt = token.getToken();
            identidade.put("X-Usuario-Id", jwt.getSubject());
            identidade.put("X-Usuario-Login", jwt.getClaimAsString("login"));
            List<String> perfis = jwt.getClaimAsStringList("perfis");
            if (perfis != null) identidade.put("X-Usuario-Perfis", String.join(",", perfis));
            Object ucId = jwt.getClaim("ucId");
            if (ucId != null) identidade.put("X-UC-Id", ucId.toString());
        }
        chain.doFilter(new HttpServletRequestWrapper(req) {
            private boolean nosso(String nome) {
                return CABECALHOS.stream().anyMatch(c -> c.equalsIgnoreCase(nome));
            }
            @Override public String getHeader(String nome) {
                return nosso(nome) ? identidade.get(chave(nome)) : super.getHeader(nome);
            }
            @Override public Enumeration<String> getHeaders(String nome) {
                if (!nosso(nome)) return super.getHeaders(nome);
                String v = identidade.get(chave(nome));
                return Collections.enumeration(v == null ? List.of() : List.of(v));
            }
            @Override public Enumeration<String> getHeaderNames() {
                List<String> nomes = new ArrayList<>();
                for (String n : Collections.list(super.getHeaderNames())) if (!nosso(n)) nomes.add(n);
                nomes.addAll(identidade.keySet());
                return Collections.enumeration(nomes);
            }
            private String chave(String nome) {
                return CABECALHOS.stream().filter(c -> c.equalsIgnoreCase(nome)).findFirst().orElse(nome);
            }
        }, res);
    }
}