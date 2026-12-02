package bes.ucsal.scmaf.gatewayservice.auth.web;

import bes.ucsal.scmaf.gatewayservice.auth.dto.LoginRequest;
import bes.ucsal.scmaf.gatewayservice.auth.dto.UsuarioLogadoResponse;
import bes.ucsal.scmaf.gatewayservice.auth.service.LoginService;
import bes.ucsal.scmaf.gatewayservice.clientes.AuditoriaClient;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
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

    private final LoginService loginService;
    private final CookieToken cookie;
    private final AuditoriaClient auditoria;

    public AutenticacaoController(LoginService loginService, CookieToken cookie, AuditoriaClient auditoria) {
        this.loginService = loginService;
        this.cookie = cookie;
        this.auditoria = auditoria;
    }

    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken token) {
        token.getToken();
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login")
    public ResponseEntity<UsuarioLogadoResponse> login(@Valid @RequestBody LoginRequest dados) {
        ContratosServicos.TokenResponse token = loginService.autenticar(dados);
        ContratosServicos.UsuarioLogado u = token.usuario();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.criar(token.token(), token.expiraEm()).toString())
                .body(new UsuarioLogadoResponse(u.id(), u.login(), u.nome(), u.perfis()));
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

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(JwtAuthenticationToken autenticacao) {
        auditoria.registrarLogout(Long.valueOf(autenticacao.getToken().getSubject()));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.apagar().toString())
                .build();
    }
}
