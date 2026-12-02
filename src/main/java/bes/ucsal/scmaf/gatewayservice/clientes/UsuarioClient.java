package bes.ucsal.scmaf.gatewayservice.clientes;

import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class UsuarioClient {

    private final RestClient http;

    public UsuarioClient(@LoadBalanced RestClient.Builder builder,
                         @Value("${scmaf.servicos.usuario}") String servico) {
        this.http = builder.clone().baseUrl("http://" + servico).build();
    }

    public Optional<CredencialResponse> verificarCredenciais(String login, String senha) {
        try {
            return Optional.ofNullable(http.post().uri("/internal/usuarios/verificar-credenciais")
                    .body(new CredenciaisRequest(login, senha))
                    .retrieve().body(CredencialResponse.class));
        } catch (HttpClientErrorException.Unauthorized e) {
            return Optional.empty();
        }
    }

    public UsuarioServicoResponse criar(NovoUsuarioRequest pedido, String sagaId) {
        return http.post().uri("/internal/usuarios")
                .header("X-Saga-Id", sagaId)
                .body(pedido)
                .retrieve().body(UsuarioServicoResponse.class);
    }

    public void excluir(Long id, String sagaId) {
        http.delete().uri("/internal/usuarios/{id}", id)
                .header("X-Saga-Id", sagaId)
                .retrieve().toBodilessEntity();
    }

    public UsuarioServicoResponse atualizar(Long id, String nome, String telefone) {
        return http.put().uri("/internal/usuarios/{id}", id)
                .body(new AtualizarUsuarioRequest(nome, telefone))
                .retrieve().body(UsuarioServicoResponse.class);
    }

    public List<UsuarioServicoResponse> buscarPorIds(Collection<Long> ids) {
        if (ids.isEmpty()) return List.of();
        String lista = ids.stream().distinct().map(String::valueOf).collect(Collectors.joining(","));
        List<UsuarioServicoResponse> usuarios = http.get().uri("/internal/usuarios?ids={ids}", lista)
                .retrieve().body(new ParameterizedTypeReference<List<UsuarioServicoResponse>>() { });
        return usuarios == null ? List.of() : usuarios;
    }
}
