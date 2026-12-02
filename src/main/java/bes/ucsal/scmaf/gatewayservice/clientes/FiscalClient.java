package bes.ucsal.scmaf.gatewayservice.clientes;

import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.FiscalServicoRequest;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.FiscalServicoResponse;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.Pagina;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/** fiscal-service (Joao). */
@Component
public class FiscalClient {

    private final RestClient http;

    public FiscalClient(@LoadBalanced RestClient.Builder builder,
                        @Value("${scmaf.servicos.fiscal}") String servico) {
        this.http = builder.clone().baseUrl("http://" + servico).build();
    }

    public Optional<FiscalServicoResponse> porUsuario(Long usuarioId) {
        try {
            return Optional.ofNullable(http.get().uri("/api/fiscais/por-usuario/{id}", usuarioId)
                    .retrieve().body(FiscalServicoResponse.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    public FiscalServicoResponse buscar(Long id) {
        return http.get().uri("/api/fiscais/{id}", id).retrieve().body(FiscalServicoResponse.class);
    }

    public Pagina<FiscalServicoResponse> listar(MultiValueMap<String, String> parametros) {
        return http.get().uri(u -> u.path("/api/fiscais").queryParams(parametros).build())
                .retrieve().body(new ParameterizedTypeReference<Pagina<FiscalServicoResponse>>() { });
    }

    public FiscalServicoResponse criar(FiscalServicoRequest pedido, String sagaId) {
        return http.post().uri("/api/fiscais")
                .header("X-Saga-Id", sagaId)
                .body(pedido)
                .retrieve().body(FiscalServicoResponse.class);
    }

    public FiscalServicoResponse atualizar(Long id, FiscalServicoRequest pedido) {
        return http.put().uri("/api/fiscais/{id}", id).body(pedido).retrieve().body(FiscalServicoResponse.class);
    }

    public boolean existePorUc(Long ucId) {
        return Boolean.TRUE.equals(http.get().uri("/api/fiscais/existe?ucId={id}", ucId)
                .retrieve().body(Boolean.class));
    }
}
