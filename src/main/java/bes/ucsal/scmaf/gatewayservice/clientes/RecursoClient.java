package bes.ucsal.scmaf.gatewayservice.clientes;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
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

    public ResponseEntity<String> enviar(HttpMethod metodo, String servico, String caminho, Object corpo) {
        return http.method(metodo).uri("http://" + servico + caminho)
                .contentType(MediaType.APPLICATION_JSON)
                .body(corpo)
                .retrieve().toEntity(String.class);
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> todos(String servico, String caminho) {
        List<Map<String, Object>> todos = new ArrayList<>();
        for (int pagina = 0; ; pagina++) {
            String sep = caminho.contains("?") ? "&" : "?";
            Map<String, Object> resposta = buscar(servico, caminho + sep + "page=" + pagina + "&size=100");
            if (resposta == null) break;
            Object conteudo = resposta.get("conteudo");
            if (!(conteudo instanceof List<?> lista) || lista.isEmpty()) break;
            lista.forEach(item -> todos.add((Map<String, Object>) item));
            Object total = resposta.get("totalPaginas");
            if (!(total instanceof Number n) || pagina + 1 >= n.intValue()) break;
        }
        return todos;
    }

    public void excluir(String servico, String caminho) {
        http.delete().uri("http://" + servico + caminho).retrieve().toBodilessEntity();
    }

    public boolean existe(String servico, String caminhoComConsulta) {
        return Boolean.TRUE.equals(http.get().uri("http://" + servico + caminhoComConsulta)
                .retrieve().body(Boolean.class));
    }
}
