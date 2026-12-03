package bes.ucsal.scmaf.gatewayservice.clientes;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.HttpHeaders;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

/**
 * Evento de auditoria que o ponto-service e o solicitacao-service devolvem no cabecalho
 * X-Auditoria-Evento (JSON em Base64): acao, entidade, identificador, anterior, atual.
 */
public record EventoDoServico(String acao, String entidade, String identificador,
                              Map<String, Object> anterior, Map<String, Object> atual) {

    public static final String CABECALHO = "X-Auditoria-Evento";

    private static final Logger log = LoggerFactory.getLogger(EventoDoServico.class);

    public static Optional<EventoDoServico> de(HttpHeaders cabecalhos) {
        return cabecalhos == null ? Optional.empty() : de(cabecalhos.getFirst(CABECALHO));
    }

    @SuppressWarnings("unchecked")
    public static Optional<EventoDoServico> de(String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }
        try {
            String json = new String(Base64.getDecoder().decode(valor.trim()), StandardCharsets.UTF_8);
            Map<String, Object> mapa = JsonParserFactory.getJsonParser().parseMap(json);
            return Optional.of(new EventoDoServico(
                    texto(mapa.get("acao")),
                    texto(mapa.get("entidade")),
                    texto(mapa.get("identificador")),
                    vazioViraNulo((Map<String, Object>) mapa.get("anterior")),
                    vazioViraNulo((Map<String, Object>) mapa.get("atual"))));
        } catch (RuntimeException e) {
            log.warn("Cabecalho {} ilegivel; evento ignorado: {}", CABECALHO, e.getMessage());
            return Optional.empty();
        }
    }

    public void registrarEm(AuditoriaClient auditoria) {
        auditoria.registrar(acao, entidade, identificador, anterior, atual);
    }

    private static String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }

    private static Map<String, Object> vazioViraNulo(Map<String, Object> mapa) {
        return mapa == null || mapa.isEmpty() ? null : mapa;
    }
}
