package bes.ucsal.scmaf.gatewayservice.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class IdentidadeUsuario {

    public static final List<String> CABECALHOS =
            List.of("X-Usuario-Id", "X-Usuario-Login", "X-Usuario-Perfis", "X-UC-Id");

    private IdentidadeUsuario() {
    }

    public static Optional<JwtAuthenticationToken> token() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth instanceof JwtAuthenticationToken t ? Optional.of(t) : Optional.empty();
    }

    public static Optional<Long> usuarioId() {
        return token().map(t -> Long.valueOf(t.getToken().getSubject()));
    }

    public static Map<String, String> cabecalhos() {
        Map<String, String> identidade = new LinkedHashMap<>();
        token().ifPresent(t -> {
            Jwt jwt = t.getToken();
            identidade.put("X-Usuario-Id", jwt.getSubject());
            identidade.put("X-Usuario-Login", jwt.getClaimAsString("login"));
            List<String> perfis = jwt.getClaimAsStringList("perfis");
            if (perfis != null) identidade.put("X-Usuario-Perfis", String.join(",", perfis));
            Object ucId = jwt.getClaim("ucId");
            if (ucId != null) identidade.put("X-UC-Id", ucId.toString());
        });
        return identidade;
    }
}
