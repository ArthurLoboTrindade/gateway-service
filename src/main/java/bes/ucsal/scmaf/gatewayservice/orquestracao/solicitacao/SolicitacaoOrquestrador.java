package bes.ucsal.scmaf.gatewayservice.orquestracao.solicitacao;

import bes.ucsal.scmaf.gatewayservice.clientes.AuditoriaClient;
import bes.ucsal.scmaf.gatewayservice.clientes.EventoDoServico;
import bes.ucsal.scmaf.gatewayservice.clientes.PontoClient;
import bes.ucsal.scmaf.gatewayservice.clientes.PontoClient.PontoResumo;
import bes.ucsal.scmaf.gatewayservice.clientes.SolicitacaoClient;
import bes.ucsal.scmaf.gatewayservice.saga.SagaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Solicitacoes de uso e de instalacao (solicitacao-service + ponto-service, Felipe).
 * Segue as tabelas do README do solicitacao-service. Todos os passos sao idempotentes por
 * solicitacaoId, entao compensar depois de um erro de rede e seguro.
 *
 * Auditoria: nas sagas o evento (X-Auditoria-Evento) so e enviado se a saga termina bem;
 * se compensar, o evento e descartado.
 */
@Service
public class SolicitacaoOrquestrador {

    private static final Logger log = LoggerFactory.getLogger(SolicitacaoOrquestrador.class);

    private final SolicitacaoClient solicitacoes;
    private final PontoClient pontos;
    private final SagaService sagas;
    private final AuditoriaClient auditoria;

    public SolicitacaoOrquestrador(SolicitacaoClient solicitacoes, PontoClient pontos,
                                   SagaService sagas, AuditoriaClient auditoria) {
        this.solicitacoes = solicitacoes;
        this.pontos = pontos;
        this.sagas = sagas;
        this.auditoria = auditoria;
    }

    public ResponseEntity<String> criarUso(Map<String, Object> pedido) {
        return auditar(solicitacoes.criarUso(comPonto(pedido)));
    }

    public ResponseEntity<String> editarUso(Long id, Map<String, Object> pedido) {
        return auditar(solicitacoes.editarUso(id, comPonto(pedido)));
    }

    public ResponseEntity<String> criarInstalacao(Map<String, Object> pedido) {
        return auditar(solicitacoes.criarInstalacao(comPonto(pedido)));
    }

    public ResponseEntity<String> editarInstalacao(Long id, Map<String, Object> pedido) {
        return auditar(solicitacoes.editarInstalacao(id, comPonto(pedido)));
    }

    public void aprovarUso(Long id) {
        UUID saga = sagas.iniciar("APROVAR_USO");
        String sagaId = saga.toString();

        sagas.passo(saga, "INICIAR_APROVACAO");
        Long pontoId;
        try {
            pontoId = numero(solicitacoes.iniciarAprovacao(id, sagaId).get("pontoId"));
        } catch (RuntimeException e) {
            sagas.compensada(saga);   // nada mudou
            throw e;
        }

        sagas.passo(saga, "RESERVAR_PONTO");
        try {
            pontos.reservar(pontoId, id, sagaId);
        } catch (RuntimeException e) {
            compensar(saga, "DESFAZER_APROVACAO", () -> solicitacoes.desfazerAprovacao(id, sagaId));
            throw e;
        }

        sagas.passo(saga, "CONCLUIR_APROVACAO");
        ResponseEntity<String> concluida;
        try {
            concluida = solicitacoes.concluirAprovacao(id, sagaId);
        } catch (RuntimeException e) {
            compensar(saga, "DESFAZER_RESERVA_E_APROVACAO", () -> {
                pontos.desfazerReserva(pontoId, id, sagaId);
                solicitacoes.desfazerAprovacao(id, sagaId);
            });
            throw e;
        }

        sagas.concluir(saga);
        auditar(concluida);
    }

    public void confirmarLiberacao(Long id) {
        UUID saga = sagas.iniciar("CONFIRMAR_LIBERACAO");
        String sagaId = saga.toString();

        sagas.passo(saga, "CONFIRMAR_LIBERACAO");
        ResponseEntity<String> confirmada;
        Long pontoId;
        try {
            confirmada = solicitacoes.confirmarLiberacao(id, sagaId);
            pontoId = numero(json(confirmada.getBody()).get("pontoId"));
        } catch (RuntimeException e) {
            sagas.compensada(saga);
            throw e;
        }

        sagas.passo(saga, "LIBERAR_PONTO");
        try {
            pontos.liberar(pontoId, id, sagaId);
        } catch (RuntimeException e) {
            compensar(saga, "DESFAZER_LIBERACAO", () -> solicitacoes.desfazerLiberacao(id, sagaId));
            throw e;
        }

        sagas.concluir(saga);
        auditar(confirmada);
    }

    public void aprovarInstalacao(Long id) {
        Optional<Long> pontoId = solicitacoes.instalacoesPendentes().stream()
                .filter(s -> Objects.equals(numero(s.get("id")), id))
                .findFirst()
                .map(s -> numero(s.get("pontoId")));
        boolean pontoAtivo = pontoId.map(p -> pontos.resumo(p).ativo()).orElse(true);
        auditar(solicitacoes.aprovarInstalacao(id, pontoAtivo).getHeaders());
    }

    public void concluirInstalacao(Long id, Map<String, Object> corpo) {
        UUID saga = sagas.iniciar("CONCLUIR_INSTALACAO");
        String sagaId = saga.toString();

        sagas.passo(saga, "INICIAR_CONCLUSAO");
        Map<String, Object> itens;
        Long pontoId;
        try {
            itens = solicitacoes.iniciarConclusao(id, corpo, sagaId);
            pontoId = numero(itens.get("pontoId"));
        } catch (RuntimeException e) {
            sagas.compensada(saga);
            throw e;
        }

        sagas.passo(saga, "ADICIONAR_ITENS_NO_PONTO");
        Map<String, Object> paraOPonto = new LinkedHashMap<>();
        paraOPonto.put("solicitacaoId", itens.get("solicitacaoId"));
        paraOPonto.put("equipamentos", itens.get("equipamentos"));
        paraOPonto.put("softwares", itens.get("softwares"));
        try {
            pontos.adicionarItens(pontoId, paraOPonto, sagaId);
        } catch (RuntimeException e) {
            compensar(saga, "DESFAZER_CONCLUSAO", () -> solicitacoes.desfazerConclusao(id, sagaId));
            throw e;
        }

        sagas.passo(saga, "CONCLUIR_CONCLUSAO");
        ResponseEntity<String> concluida;
        try {
            concluida = solicitacoes.concluirConclusao(id, sagaId);
        } catch (RuntimeException e) {
            compensar(saga, "REMOVER_ITENS_E_DESFAZER_CONCLUSAO", () -> {
                pontos.removerItens(pontoId, id, sagaId);
                solicitacoes.desfazerConclusao(id, sagaId);
            });
            throw e;
        }

        sagas.concluir(saga);
        auditar(concluida);
    }

    private Map<String, Object> comPonto(Map<String, Object> pedido) {
        Map<String, Object> corpo = new LinkedHashMap<>(pedido);
        Object bruto = corpo.remove("pontoId");
        if (bruto == null) {
            // sem ponto: o @NotNull do PontoSnapshot devolve 400 com o campo
            return corpo;
        }
        PontoResumo ponto = pontos.resumo(numero(bruto));
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", ponto.id());
        snapshot.put("sigla", ponto.sigla());
        snapshot.put("nome", ponto.nome());
        snapshot.put("ucId", ponto.unidadeConservacaoId());
        snapshot.put("ativo", ponto.ativo());
        corpo.put("ponto", snapshot);
        return corpo;
    }

    private ResponseEntity<String> auditar(ResponseEntity<String> resposta) {
        auditar(resposta.getHeaders());
        return resposta;
    }

    private void auditar(org.springframework.http.HttpHeaders cabecalhos) {
        EventoDoServico.de(cabecalhos).ifPresent(e -> e.registrarEm(auditoria));
    }

    private void compensar(UUID saga, String passo, Runnable compensacao) {
        sagas.compensando(saga, passo);
        try {
            compensacao.run();
            sagas.compensada(saga);
        } catch (RuntimeException falha) {
            sagas.falhou(saga, passo);
            log.error("Compensacao {} da saga {} falhou; corrigir manualmente", passo, saga, falha);
        }
    }

    private static Map<String, Object> json(String corpo) {
        return org.springframework.boot.json.JsonParserFactory.getJsonParser().parseMap(corpo);
    }

    private static Long numero(Object valor) {
        if (valor == null) return null;
        if (valor instanceof Number n) return n.longValue();
        return Long.valueOf(valor.toString().trim());
    }
}
