package bes.ucsal.scmaf.gatewayservice.config;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

public class TokenInternoInterceptor implements ClientHttpRequestInterceptor {

    private final TokenInterno tokenInterno;

    public TokenInternoInterceptor(TokenInterno tokenInterno) {
        this.tokenInterno = tokenInterno;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest requisicao, byte[] corpo, ClientHttpRequestExecution execucao)
            throws IOException {
        requisicao.getHeaders().setBearerAuth(tokenInterno.doUsuarioLogado());
        return execucao.execute(requisicao, corpo);
    }
}
