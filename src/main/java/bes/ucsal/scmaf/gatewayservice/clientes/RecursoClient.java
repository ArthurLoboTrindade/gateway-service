package bes.ucsal.scmaf.gatewayservice.clientes;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class RecursoClient {

    private final RestClient http;

    public RecursoClient(@LoadBalanced RestClient.Builder builder) {
        this.http = builder.clone().build();
    }

    public Map<String, Object> buscar(String servico, String caminho) {
        try {
            return http.get().uri("http://" + servico + caminho)
                    .retrieve().body(new ParameterizedTypeReference<Map<String, Object>>() { });
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    public void excluir(String servico, String caminho) {
        http.delete().uri("http://" + servico + caminho).retrieve().toBodilessEntity();
    }

    public boolean existe(String servico, String caminhoComConsulta) {
        return Boolean.TRUE.equals(http.get().uri("http://" + servico + caminhoComConsulta)
                .retrieve().body(Boolean.class));
    }
}
