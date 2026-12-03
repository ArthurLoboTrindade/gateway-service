package bes.ucsal.scmaf.gatewayservice.clientes;

import bes.ucsal.scmaf.gatewayservice.config.TokenInterno;
import bes.ucsal.scmaf.gatewayservice.config.TokenInternoInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * solicitacao-service (Felipe), com o token interno HS256. So as rotas /internal que o orquestrador
 * conduz; as rotas simples de /api/solicitacoes-* a Gateway repassa (RotasConfig).
 */
@Component
public class SolicitacaoClient {

    private static final ParameterizedTypeReference<Map<String, Object>> MAPA = new ParameterizedTypeReference<>() { };

    private final RestClient http;

    public SolicitacaoClient(@LoadBalanced RestClient.Builder builder,
                             @Value("${scmaf.servicos.solicitacao}") String servico,
                             TokenInterno tokenInterno) {
        this.http = builder.clone()
                .baseUrl("http://" + servico)
                .requestInterceptor(new TokenInternoInterceptor(tokenInterno))
                .build();
    }

    /** RN07 (possuiSolicitacoes) e QA-13 (possuiReservaFutura), antes de excluir ou inativar ponto. */
    public Vinculos vinculosDoPonto(Long pontoId) {
        return http.get().uri("/internal/solicitacoes/ponto/{id}/vinculos", pontoId)
                .retrieve().body(Vinculos.class);
    }

    public List<Map<String, Object>> avaliadasPor(Long avaliadorId) {
        return lista("/internal/solicitacoes/avaliadas-por/{id}", avaliadorId);
    }

    /** RF55: solicitacoes do usuario, em todos os status (SolicitacaoRelatorioLinha). */
    public List<Map<String, Object>> doSolicitante(Long solicitanteId) {
        return lista("/internal/solicitacoes/do-solicitante/{id}", solicitanteId);
    }

    private List<Map<String, Object>> lista(String caminho, Long id) {
        List<Map<String, Object>> linhas = http.get().uri(caminho, id)
                .retrieve().body(new ParameterizedTypeReference<List<Map<String, Object>>>() { });
        return linhas == null ? List.of() : linhas;
    }

    public ResponseEntity<String> criarUso(Map<String, Object> corpo) {
        return http.post().uri("/internal/solicitacoes-uso").body(corpo).retrieve().toEntity(String.class);
    }

    public ResponseEntity<String> editarUso(Long id, Map<String, Object> corpo) {
        return http.put().uri("/internal/solicitacoes-uso/{id}", id).body(corpo).retrieve().toEntity(String.class);
    }

    public Map<String, Object> iniciarAprovacao(Long id, String sagaId) {
        return http.post().uri("/internal/solicitacoes-uso/{id}/aprovacao/iniciar", id)
                .header("X-Saga-Id", sagaId).retrieve().body(MAPA);
    }

    public ResponseEntity<String> concluirAprovacao(Long id, String sagaId) {
        return http.post().uri("/internal/solicitacoes-uso/{id}/aprovacao/concluir", id)
                .header("X-Saga-Id", sagaId).retrieve().toEntity(String.class);
    }

    public void desfazerAprovacao(Long id, String sagaId) {
        http.post().uri("/internal/solicitacoes-uso/{id}/aprovacao/desfazer", id)
                .header("X-Saga-Id", sagaId).retrieve().toBodilessEntity();
    }

    public ResponseEntity<String> confirmarLiberacao(Long id, String sagaId) {
        return http.post().uri("/internal/solicitacoes-uso/{id}/liberacao/confirmar", id)
                .header("X-Saga-Id", sagaId).retrieve().toEntity(String.class);
    }

    public void desfazerLiberacao(Long id, String sagaId) {
        http.post().uri("/internal/solicitacoes-uso/{id}/liberacao/desfazer", id)
                .header("X-Saga-Id", sagaId).retrieve().toBodilessEntity();
    }

    public ResponseEntity<String> criarInstalacao(Map<String, Object> corpo) {
        return http.post().uri("/internal/solicitacoes-instalacao").body(corpo).retrieve().toEntity(String.class);
    }

    public ResponseEntity<String> editarInstalacao(Long id, Map<String, Object> corpo) {
        return http.put().uri("/internal/solicitacoes-instalacao/{id}", id).body(corpo)
                .retrieve().toEntity(String.class);
    }

    public List<Map<String, Object>> instalacoesPendentes() {
        return http.get().uri("/api/solicitacoes-instalacao/pendentes")
                .retrieve().body(new ParameterizedTypeReference<List<Map<String, Object>>>() { });
    }

    public ResponseEntity<Void> aprovarInstalacao(Long id, boolean pontoAtivo) {
        return http.post().uri("/internal/solicitacoes-instalacao/{id}/aprovar", id)
                .body(Map.of("pontoAtivo", pontoAtivo)).retrieve().toBodilessEntity();
    }

    public Map<String, Object> iniciarConclusao(Long id, Map<String, Object> corpo, String sagaId) {
        RestClient.RequestBodySpec pedido = http.post()
                .uri("/internal/solicitacoes-instalacao/{id}/conclusao/iniciar", id)
                .header("X-Saga-Id", sagaId);
        if (corpo != null) {
            pedido = pedido.body(corpo);
        }
        return pedido.retrieve().body(MAPA);
    }

    public ResponseEntity<String> concluirConclusao(Long id, String sagaId) {
        return http.post().uri("/internal/solicitacoes-instalacao/{id}/conclusao/concluir", id)
                .header("X-Saga-Id", sagaId).retrieve().toEntity(String.class);
    }

    public void desfazerConclusao(Long id, String sagaId) {
        http.post().uri("/internal/solicitacoes-instalacao/{id}/conclusao/desfazer", id)
                .header("X-Saga-Id", sagaId).retrieve().toBodilessEntity();
    }

    public record Vinculos(boolean possuiSolicitacoes, boolean possuiReservaFutura) {
    }
}
