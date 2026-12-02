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

import static bes.ucsal.scmaf.gatewayservice.config.IdentidadeUsuario.CABECALHOS;

/** Apaga a identidade enviada pelo cliente e põe a do JWT validado. */
public class IdentidadeFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Map<String, String> identidade = IdentidadeUsuario.cabecalhos();
        chain.doFilter(new HttpServletRequestWrapper(req) {
            private boolean nosso(String nome) {
                return CABECALHOS.stream().anyMatch(c -> c.equalsIgnoreCase(nome));
            }
            private String chave(String nome) {
                return CABECALHOS.stream().filter(c -> c.equalsIgnoreCase(nome)).findFirst().orElse(nome);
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
        }, res);
    }
}