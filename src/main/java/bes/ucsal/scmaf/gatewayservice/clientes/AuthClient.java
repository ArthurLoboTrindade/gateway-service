package bes.ucsal.scmaf.gatewayservice.clientes;

import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.TokenRequest;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.TokenResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AuthClient {

    private final RestClient http;

    public AuthClient(@LoadBalanced RestClient.Builder builder,
                      @Value("${scmaf.servicos.auth}") String servico) {
        this.http = builder.clone().baseUrl("http://" + servico).build();
    }

    public TokenResponse emitir(TokenRequest pedido) {
        return http.post().uri("/auth/tokens").body(pedido).retrieve().body(TokenResponse.class);
    }
}
