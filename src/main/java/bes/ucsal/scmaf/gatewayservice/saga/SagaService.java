package bes.ucsal.scmaf.gatewayservice.saga;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Grava cada passo da saga. Cada metodo e uma transacao curta e propria:
 * o estado fica salvo mesmo que o passo seguinte falhe.
 * O id da saga vai no cabecalho X-Saga-Id de todas as chamadas dela.
 */
@Service
public class SagaService {

    private final SagaRepository sagas;

    public SagaService(SagaRepository sagas) {
        this.sagas = sagas;
    }

    @Transactional
    public UUID iniciar(String tipo) {
        return sagas.save(new Saga(tipo)).getId();
    }

    @Transactional
    public void passo(UUID id, String passo) {
        mudar(id, passo, Saga.Status.EM_ANDAMENTO);
    }

    @Transactional
    public void concluir(UUID id) {
        mudar(id, "FIM", Saga.Status.CONCLUIDA);
    }

    @Transactional
    public void compensando(UUID id, String passo) {
        mudar(id, passo, Saga.Status.COMPENSANDO);
    }

    @Transactional
    public void compensada(UUID id) {
        mudar(id, "COMPENSADA", Saga.Status.COMPENSADA);
    }

    /** A compensacao tambem falhou: precisa de correcao manual (o registro mostra onde parou). */
    @Transactional
    public void falhou(UUID id, String passo) {
        mudar(id, passo, Saga.Status.FALHOU);
    }

    private void mudar(UUID id, String passo, Saga.Status status) {
        sagas.findById(id).ifPresent(s -> s.mudar(passo, status));
    }
}
