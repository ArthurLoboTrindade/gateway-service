package bes.ucsal.scmaf.gatewayservice.config;

import bes.ucsal.scmaf.gatewayservice.core.web.IpCliente;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

public class RepasseIdentidadeInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(HttpRequest requisicao, byte[] corpo, ClientHttpRequestExecution execucao)
            throws IOException {
        HttpHeaders cabecalhos = requisicao.getHeaders();
        IdentidadeUsuario.token().ifPresent(t -> cabecalhos.setBearerAuth(t.getToken().getTokenValue()));
        IdentidadeUsuario.cabecalhos().forEach(cabecalhos::set);
        String ip = IpCliente.atual();
        if (ip != null && cabecalhos.getFirst("X-Forwarded-For") == null) {
            cabecalhos.set("X-Forwarded-For", ip);
        }
        return execucao.execute(requisicao, corpo);
    }
}
