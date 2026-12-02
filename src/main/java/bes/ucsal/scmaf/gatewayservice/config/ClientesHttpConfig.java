package bes.ucsal.scmaf.gatewayservice.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

@Configuration
public class ClientesHttpConfig {
    @Bean
    @Primary
    RestClient.Builder restClientBuilder() { return RestClient.builder(); }

    @Bean
    @LoadBalanced
    RestClient.Builder servicosrestClientBuilder() { return RestClient.builder().requestInterceptor(new RepasseIdentidadeInterceptor()); }

    /** Só para o JwtDecoder buscar o JWKS pelo nome auth-service. */
    @Bean
    @LoadBalanced
    RestTemplate restTemplateJwks() { return new RestTemplate(); }
}
