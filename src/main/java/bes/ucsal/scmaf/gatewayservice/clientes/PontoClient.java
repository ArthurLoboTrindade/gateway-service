package bes.ucsal.scmaf.gatewayservice.clientes;

import bes.ucsal.scmaf.gatewayservice.config.TokenInterno;
import bes.ucsal.scmaf.gatewayservice.config.TokenInternoInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * ponto-service (Felipe), com o token interno HS256.
 * /api/pontos: mesmo contrato do monolito (o corpo vai e volta como texto JSON).
 * /internal/pontos: consultas e passos das sagas, todos idempotentes por solicitacaoId.
 */
@Component
public class PontoClient {

    private final RestClient http;

    public PontoClient(@LoadBalanced RestClient.Builder builder,
                       @Value("${scmaf.servicos.ponto}") String servico,
                       TokenInterno tokenInterno) {
        this.http = builder.clone()
                .baseUrl("http://" + servico)
                .requestInterceptor(new TokenInternoInterceptor(tokenInterno))
                .build();
    }

    public String listar(MultiValueMap<String, String> parametros) {
        return http.get().uri(u -> u.path("/api/pontos").queryParams(parametros).build())
                .retrieve().body(String.class);
    }

    public String buscar(Long id) {
        return http.get().uri("/api/pontos/{id}", id).retrieve().body(String.class);
    }

    public ResponseEntity<String> criar(String corpo) {
        return http.post().uri("/api/pontos").contentType(MediaType.APPLICATION_JSON).body(corpo)
                .retrieve().toEntity(String.class);
    }

    public ResponseEntity<String> atualizar(Long id, String corpo) {
        return http.put().uri("/api/pontos/{id}", id).contentType(MediaType.APPLICATION_JSON).body(corpo)
                .retrieve().toEntity(String.class);
    }

    public ResponseEntity<Void> inativar(Long id, String corpo) {
        RestClient.RequestBodySpec pedido = http.patch().uri("/api/pontos/{id}/inativar", id);
        if (corpo != null && !corpo.isBlank()) {
            pedido = pedido.contentType(MediaType.APPLICATION_JSON).body(corpo);
        }
        return pedido.retrieve().toBodilessEntity();
    }

    public ResponseEntity<Void> reativar(Long id) {
        return http.patch().uri("/api/pontos/{id}/reativar", id).retrieve().toBodilessEntity();
    }

    public ResponseEntity<Void> excluir(Long id) {
        return http.delete().uri("/api/pontos/{id}", id).retrieve().toBodilessEntity();
    }

    public PontoResumo resumo(Long id) {
        return http.get().uri("/internal/pontos/{id}", id).retrieve().body(PontoResumo.class);
    }

    public List<Map<String, Object>> daUc(Long ucId) {
        List<Map<String, Object>> pontos = http.get().uri("/internal/pontos/uc/{ucId}", ucId)
                .retrieve().body(new ParameterizedTypeReference<List<Map<String, Object>>>() { });
        return pontos == null ? List.of() : pontos;
    }

    public boolean existePorUc(Long ucId) {
        List<Map<String, Object>> pontos = http.get().uri("/internal/pontos/uc/{ucId}", ucId)
                .retrieve().body(new ParameterizedTypeReference<List<Map<String, Object>>>() { });
        return pontos != null && !pontos.isEmpty();
    }

    public void reservar(Long pontoId, Long solicitacaoId, String sagaId) {
        http.post().uri("/internal/pontos/{id}/reserva", pontoId)
                .header("X-Saga-Id", sagaId)
                .body(Map.of("solicitacaoId", solicitacaoId))
                .retrieve().toBodilessEntity();
    }

    public void desfazerReserva(Long pontoId, Long solicitacaoId, String sagaId) {
        http.delete().uri("/internal/pontos/{id}/reserva?solicitacaoId={s}", pontoId, solicitacaoId)
                .header("X-Saga-Id", sagaId)
                .retrieve().toBodilessEntity();
    }

    public void liberar(Long pontoId, Long solicitacaoId, String sagaId) {
        http.post().uri("/internal/pontos/{id}/liberacao", pontoId)
                .header("X-Saga-Id", sagaId)
                .body(Map.of("solicitacaoId", solicitacaoId))
                .retrieve().toBodilessEntity();
    }

    public void adicionarItens(Long pontoId, Map<String, Object> itens, String sagaId) {
        http.post().uri("/internal/pontos/{id}/itens", pontoId)
                .header("X-Saga-Id", sagaId)
                .body(itens)
                .retrieve().toBodilessEntity();
    }

    public void removerItens(Long pontoId, Long solicitacaoId, String sagaId) {
        http.delete().uri("/internal/pontos/{id}/itens?solicitacaoId={s}", pontoId, solicitacaoId)
                .header("X-Saga-Id", sagaId)
                .retrieve().toBodilessEntity();
    }

    public record PontoResumo(Long id, String sigla, String nome, String tipo, Long unidadeConservacaoId,
                              String status, String disponibilidade, Long reservaSolicitacaoId) {
        public boolean ativo() {
            return "ATIVO".equalsIgnoreCase(status);
        }
    }
}
