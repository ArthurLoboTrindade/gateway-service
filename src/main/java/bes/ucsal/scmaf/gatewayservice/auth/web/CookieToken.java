package bes.ucsal.scmaf.gatewayservice.auth.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class CookieToken {

    private final String nome;
    private final boolean seguro;

    public CookieToken(@Value("${scmaf.cookie-token}") String nome,
                       @Value("${scmaf.cookie-seguro}") boolean seguro) {
        this.nome = nome;
        this.seguro = seguro;
    }

    public ResponseCookie criar(String token, Instant expiraEm) {
        Duration validade = Duration.between(Instant.now(), expiraEm);
        return base(token).maxAge(validade.isNegative() ? Duration.ZERO : validade).build();
    }

    public ResponseCookie apagar() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String valor) {
        return ResponseCookie.from(nome, valor)
                .httpOnly(true)
                .secure(seguro)
                .sameSite("Strict")
                .path("/");
    }
}
