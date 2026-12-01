package bes.ucsal.scmaf.gatewayservice.auth.web;

import bes.ucsal.scmaf.gatewayservice.auth.dto.UsuarioLogadoResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/auth")
public class AutenticacaoController {

    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken token) {
        token.getToken();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UsuarioLogadoResponse me(JwtAuthenticationToken autenticacao) {
        Jwt jwt = autenticacao.getToken();
        List<String> perfis = jwt.getClaimAsStringList("perfis");
        return new UsuarioLogadoResponse(
                Long.valueOf(jwt.getSubject()),
                jwt.getClaimAsString("login"),
                jwt.getClaimAsString("nome"),
                perfis == null ? Set.of() : Set.copyOf(perfis));
    }
}
