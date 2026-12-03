package bes.ucsal.scmaf.gatewayservice.rotas;

import bes.ucsal.scmaf.gatewayservice.clientes.AuditoriaClient;
import bes.ucsal.scmaf.gatewayservice.clientes.EventoDoServico;
import bes.ucsal.scmaf.gatewayservice.config.TokenInterno;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import java.util.function.BiFunction;
import java.util.function.Function;

@Component
public class TokenInternoRotas {

    private static final Logger log = LoggerFactory.getLogger(TokenInternoRotas.class);

    private final TokenInterno tokenInterno;
    private final AuditoriaClient auditoria;

    public TokenInternoRotas(TokenInterno tokenInterno, AuditoriaClient auditoria) {
        this.tokenInterno = tokenInterno;
        this.auditoria = auditoria;
    }

    public Function<ServerRequest, ServerRequest> trocarToken() {
        return requisicao -> ServerRequest.from(requisicao)
                .headers(h -> h.setBearerAuth(tokenInterno.doUsuarioLogado()))
                .build();
    }

    public BiFunction<ServerRequest, ServerResponse, ServerResponse> auditarPeloCabecalho() {
        return (requisicao, resposta) -> {
            try {
                if (resposta.statusCode().is2xxSuccessful()) {
                    EventoDoServico.de(resposta.headers()).ifPresent(e -> e.registrarEm(auditoria));
                }
            } catch (RuntimeException e) {
                log.error("Falha ao auditar {} {}", requisicao.method(), requisicao.path(), e);
            }
            resposta.headers().remove(EventoDoServico.CABECALHO);
            return resposta;
        };
    }
}
