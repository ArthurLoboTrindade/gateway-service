package bes.ucsal.scmaf.gatewayservice.config;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

/**
 * Token HS256 para o ponto-service e o solicitacao-service (Felipe), que validam o JWT com o
 * segredo compartilhado SCMAF_JWT_SECRET em vez do JWKS do auth-service.
 *
 * Nao e um login novo: a Gateway so reassina os claims do token RS256 que ela ja validou
 * (sub, login, nome, perfis, ucId) com a mesma expiracao. Os demais servicos continuam
 * recebendo o token original.
 */
@Component
public class TokenInterno {

    public static final String EMISSOR = "scmaf-gateway";

    private final byte[] segredo;

    public TokenInterno(@Value("${scmaf.jwt.segredo-interno:}") String segredo) {
        this.segredo = segredo == null ? new byte[0] : segredo.getBytes(StandardCharsets.UTF_8);
        if (this.segredo.length > 0 && this.segredo.length < 32) {
            throw new IllegalStateException(
                    "SCMAF_JWT_SECRET precisa ter pelo menos 32 caracteres (HS256).");
        }
    }

    public boolean configurado() {
        return segredo.length > 0;
    }

    public String doUsuarioLogado() {
        Jwt original = IdentidadeUsuario.token()
                .orElseThrow(() -> new IllegalStateException("Nao ha usuario autenticado para gerar o token interno."))
                .getToken();
        return emitir(original);
    }

    public String emitir(Jwt original) {
        if (!configurado()) {
            throw new IllegalStateException(
                    "SCMAF_JWT_SECRET nao definido: a Gateway nao consegue falar com o ponto-service e o solicitacao-service.");
        }
        Instant agora = Instant.now();
        Instant expira = original.getExpiresAt() != null ? original.getExpiresAt() : agora.plusSeconds(300);

        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(EMISSOR)
                .subject(original.getSubject())
                .issueTime(Date.from(agora))
                .expirationTime(Date.from(expira));
        copiarTexto(original, claims, "login");
        copiarTexto(original, claims, "nome");
        List<String> perfis = original.getClaimAsStringList("perfis");
        if (perfis != null) {
            claims.claim("perfis", perfis);
        }
        Object ucId = original.getClaim("ucId");
        if (ucId != null) {
            claims.claim("ucId", ucId);
        }

        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
            jwt.sign(new MACSigner(segredo));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Falha ao assinar o token interno.", e);
        }
    }

    private static void copiarTexto(Jwt original, JWTClaimsSet.Builder claims, String nome) {
        String valor = original.getClaimAsString(nome);
        if (valor != null) {
            claims.claim(nome, valor);
        }
    }
}
