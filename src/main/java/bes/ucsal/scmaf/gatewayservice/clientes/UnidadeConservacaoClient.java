package bes.ucsal.scmaf.gatewayservice.clientes;

import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.UnidadeConservacaoResumo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** unidade-conservacao-service (Joao). */
@Component
public class UnidadeConservacaoClient {

    private final RestClient http;

    public UnidadeConservacaoClient(@LoadBalanced RestClient.Builder builder,
                                    @Value("${scmaf.servicos.unidade-conservacao}") String servico) {
        this.http = builder.clone().baseUrl("http://" + servico).build();
    }

    public UnidadeConservacaoResumo buscar(Long id) {
        return http.get().uri("/api/unidades-conservacao/{id}", id)
                .retrieve().body(UnidadeConservacaoResumo.class);
    }

    public boolean existePorOrgaoGestor(Long oagId) {
        return Boolean.TRUE.equals(http.get().uri("/api/unidades-conservacao/existe?oagId={id}", oagId)
                .retrieve().body(Boolean.class));
    }
}
