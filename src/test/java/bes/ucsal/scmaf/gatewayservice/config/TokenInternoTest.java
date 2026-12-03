package bes.ucsal.scmaf.gatewayservice.config;

import bes.ucsal.scmaf.gatewayservice.clientes.EventoDoServico;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * O token interno tem que ser aceito pelo MESMO decoder que o ponto-service e o solicitacao-service
 * usam (SecurityConfig do Felipe: NimbusJwtDecoder.withSecretKey(...).macAlgorithm(HS256)).
 */
class TokenInternoTest {

    private static final String SEGREDO = "segredo-de-teste-com-mais-de-32-caracteres!";

    private static JwtDecoder decoderDoFelipe(String segredo) {
        SecretKey chave = new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
    }

    private static Jwt original() {
        return Jwt.withTokenValue("rs256")
                .header("alg", "RS256")
                .issuer("scmaf-auth-service")
                .subject("7")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600))
                .claim("login", "fiscal@scmaf.local")
                .claim("nome", "Fiscal Teste")
                .claim("perfis", List.of("COLABORADOR"))
                .claim("ucId", 3L)
                .build();
    }

    @Test
    void reassinaComOsMesmosClaimsEOServicoDoFelipeAceita() {
        Jwt original = original();
        String token = new TokenInterno(SEGREDO).emitir(original);

        Jwt lido = decoderDoFelipe(SEGREDO).decode(token);

        assertEquals("7", lido.getSubject());
        assertEquals("Fiscal Teste", lido.getClaimAsString("nome"));
        assertEquals("fiscal@scmaf.local", lido.getClaimAsString("login"));
        assertEquals(List.of("COLABORADOR"), lido.getClaimAsStringList("perfis"));
        assertEquals(3L, ((Number) lido.getClaim("ucId")).longValue());
        assertEquals(TokenInterno.EMISSOR, lido.getClaimAsString("iss"));
        assertEquals(original.getExpiresAt().getEpochSecond(), lido.getExpiresAt().getEpochSecond());
    }

    @Test
    void segredoDiferenteERecusado() {
        String token = new TokenInterno(SEGREDO).emitir(original());
        assertThrows(RuntimeException.class,
                () -> decoderDoFelipe("outro-segredo-com-mais-de-32-caracteres!!").decode(token));
    }

    @Test
    void segredoCurtoNaoSobe() {
        assertThrows(IllegalStateException.class, () -> new TokenInterno("curto"));
    }

    @Test
    void semSegredoSobeMasNaoEmite() {
        TokenInterno semSegredo = new TokenInterno("");
        assertFalse(semSegredo.configurado());
        assertThrows(IllegalStateException.class, () -> semSegredo.emitir(original()));
    }

    @Test
    void leOEventoNoFormatoDoFelipe() {
        // mesmo formato de EventoAuditoria.paraCabecalho() do ponto-service
        String json = "{\"acao\":\"ALTERACAO\",\"entidade\":\"PontoMonitoramento\",\"identificador\":\"7\","
                + "\"anterior\":{\"nome\":\"Antigo\"},\"atual\":{\"nome\":\"Novo\"}}";
        String cabecalho = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));

        EventoDoServico evento = EventoDoServico.de(cabecalho).orElseThrow();

        assertEquals("ALTERACAO", evento.acao());
        assertEquals("PontoMonitoramento", evento.entidade());
        assertEquals("7", evento.identificador());
        assertEquals("Antigo", evento.anterior().get("nome"));
        assertEquals("Novo", evento.atual().get("nome"));
    }

    @Test
    void eventoComMapasVaziosViraNulo() {
        String json = "{\"acao\":\"CRIACAO\",\"entidade\":\"SolicitacaoUso\",\"identificador\":\"1\","
                + "\"anterior\":{},\"atual\":{\"status\":\"PENDENTE\"}}";
        String cabecalho = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));

        EventoDoServico evento = EventoDoServico.de(cabecalho).orElseThrow();

        assertNull(evento.anterior());
        assertEquals("PENDENTE", evento.atual().get("status"));
    }

    @Test
    void cabecalhoIlegivelEIgnorado() {
        assertTrue(EventoDoServico.de("isto nao e base64!").isEmpty());
        assertTrue(EventoDoServico.de((String) null).isEmpty());
    }
}
