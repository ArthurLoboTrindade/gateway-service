package bes.ucsal.scmaf.gatewayservice.rotas;

import bes.ucsal.scmaf.gatewayservice.clientes.AuditoriaClient;
import bes.ucsal.scmaf.gatewayservice.clientes.RecursoClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

import static org.springframework.cloud.gateway.server.mvc.filter.AfterFilterFunctions.modifyResponseBody;

@Component
public class AuditoriaRotas {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaRotas.class);
    private static final String ATRIBUTO_ANTES = AuditoriaRotas.class.getName() + ".antes";

    private final RecursoClient recursos;
    private final AuditoriaClient auditoria;

    public AuditoriaRotas(RecursoClient recursos, AuditoriaClient auditoria) {
        this.recursos = recursos;
        this.auditoria = auditoria;
    }

    public Function<ServerRequest, ServerRequest> capturarAntes(String servico) {
        return requisicao -> {
            Alvo alvo = Alvo.de(requisicao);
            if (alvo != null && alvo.escrita() && alvo.id() != null) {
                try {
                    Map<String, Object> antes = recursos.buscar(servico, alvo.recurso() + "/" + alvo.id());
                    if (antes != null) requisicao.attributes().put(ATRIBUTO_ANTES, antes);
                } catch (RuntimeException e) {
                    log.warn("Nao consegui ler o estado anterior de {}{}: {}", servico, requisicao.path(), e.getMessage());
                }
            }
            return requisicao;
        };
    }

    public BiFunction<ServerRequest, ServerResponse, ServerResponse> registrarDepois(String servico, String entidade) {
        return modifyResponseBody(String.class, String.class, null, (requisicao, resposta, corpo) -> {
            try {
                Alvo alvo = Alvo.de(requisicao);
                if (alvo != null && alvo.escrita() && resposta.statusCode().is2xxSuccessful()) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> antes = (Map<String, Object>) requisicao.attributes().get(ATRIBUTO_ANTES);
                    Map<String, Object> depois = paraMapa(corpo);
                    String id = alvo.id();
                    if (id == null && depois != null && depois.get("id") != null) {
                        id = depois.get("id").toString();
                    }
                    if (depois == null && !"EXCLUSAO".equals(alvo.acao()) && id != null) {
                        depois = recursos.buscar(servico, alvo.recurso() + "/" + id);
                    }
                    auditoria.registrar(alvo.acao(), entidade, id, antes, depois);
                }
            } catch (RuntimeException e) {
                log.error("Falha ao montar a auditoria de {} {}", requisicao.method(), requisicao.path(), e);
            }
            return corpo;
        });
    }

    private static Map<String, Object> paraMapa(String corpo) {
        if (corpo == null || corpo.isBlank() || !corpo.trim().startsWith("{")) return null;
        return JsonParserFactory.getJsonParser().parseMap(corpo);
    }

    record Alvo(String recurso, String id, String acao, boolean escrita) {

        static Alvo de(ServerRequest requisicao) {
            String[] partes = requisicao.path().split("/");
            if (partes.length < 3) return null;
            String recurso = "/" + partes[1] + "/" + partes[2];
            String id = partes.length > 3 && partes[3].matches("\\d+") ? partes[3] : null;
            String sub = partes.length > 4 ? partes[4] : null;
            HttpMethod metodo = requisicao.method();
            String acao;
            if (HttpMethod.POST.equals(metodo) && id == null) acao = "CRIACAO";
            else if (HttpMethod.DELETE.equals(metodo)) acao = "EXCLUSAO";
            else if ("inativar".equals(sub)) acao = "INATIVACAO";
            else if ("reativar".equals(sub)) acao = "REATIVACAO";
            else acao = "ALTERACAO";
            boolean escrita = !HttpMethod.GET.equals(metodo) && !HttpMethod.HEAD.equals(metodo)
                    && !HttpMethod.OPTIONS.equals(metodo);
            return new Alvo(recurso, id, acao, escrita);
        }
    }
}
