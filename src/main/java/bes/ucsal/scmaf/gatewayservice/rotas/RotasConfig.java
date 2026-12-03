package bes.ucsal.scmaf.gatewayservice.rotas;

import bes.ucsal.scmaf.gatewayservice.config.TokenInterno;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.servlet.function.RequestPredicate;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.filter.LoadBalancerFilterFunctions.lb;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.web.servlet.function.RequestPredicates.*;
@Configuration
public class RotasConfig {

    private final AuditoriaRotas auditoria;
    private final RequestPredicate orquestradas;
    private final TokenInternoRotas tokenInterno;


    public RotasConfig(AuditoriaRotas auditoria,
                        TokenInternoRotas tokenInterno,
                       @Value("${scmaf.rotas.fiscal}") boolean fiscal,
                       @Value("${scmaf.rotas.unidade-conservacao}") boolean unidadeConservacao,
                       @Value("${scmaf.rotas.orgao-gestor}") boolean orgaoGestor,
                       @Value("${scmaf.rotas.manejo}") boolean manejo,
                       @Value("${scmaf.rotas.ponto}") boolean ponto,
                       @Value("${scmaf.rotas.solicitacao}") boolean solicitacao) {
        this.auditoria = auditoria;
        this.tokenInterno = tokenInterno;
        RequestPredicate p = path("/api/auth/**");
        if (fiscal) {
            p = p.or(GET("/api/fiscais")).or(GET("/api/fiscais/{id}"))
                    .or(POST("/api/fiscais")).or(PUT("/api/fiscais/{id}"));
        }
        if (unidadeConservacao) {
            p = p.or(DELETE("/api/unidades-conservacao/{id}"));   // checagem de vinculo
        }
        if (orgaoGestor) {
            p = p.or(DELETE("/api/orgaos-gestores/{id}"));        // checagem de vinculo
        }
        if (manejo) {
            p = p.or(POST("/api/areas-manejo")).or(PUT("/api/areas-manejo/{id}"));
        }
        if (unidadeConservacao && orgaoGestor) {
            p = p.or(POST("/api/unidades-conservacao")).or(PUT("/api/unidades-conservacao/{id}"));
        }
        if (ponto) {
            p = p.or(path("/api/pontos/**"));
        }
        if (solicitacao) {
            p = p.or(POST("/api/solicitacoes-uso")).or(PUT("/api/solicitacoes-uso/{id}"))
                    .or(PATCH("/api/solicitacoes-uso/{id}/aprovar"))
                    .or(PATCH("/api/solicitacoes-uso/{id}/confirmar-liberacao"))
                    .or(POST("/api/solicitacoes-instalacao")).or(PUT("/api/solicitacoes-instalacao/{id}"))
                    .or(PATCH("/api/solicitacoes-instalacao/{id}/aprovar"))
                    .or(PATCH("/api/solicitacoes-instalacao/{id}/concluir"));
        }
        this.orquestradas = p;
    }

    private RequestPredicate repassavel(String caminho) {
        return path(caminho).and(orquestradas.negate());
    }

    private RouterFunction<ServerResponse> rota(String id, String servico, String entidade, String... caminhos) {
        RequestPredicate predicado = repassavel(caminhos[0]);
        for (int i = 1; i < caminhos.length; i++) predicado = predicado.or(repassavel(caminhos[i]));
        return route(id)
                .route(predicado, http())
                .before(auditoria.capturarAntes(servico))
                .after(auditoria.registrarDepois(servico, entidade))
                .filter(lb(servico))
                .build();
    }

    @Bean @Order(10)
    @ConditionalOnProperty(name = "scmaf.rotas.usuario", havingValue = "true")
    RouterFunction<ServerResponse> rotaUsuarios(@Value("${scmaf.servicos.usuario}") String servico) {
        return rota("usuarios", servico, "Usuario", "/api/usuarios/**");
    }

    @Bean @Order(10)
    @ConditionalOnProperty(name = "scmaf.rotas.fiscal", havingValue = "true")
    RouterFunction<ServerResponse> rotaFiscais(@Value("${scmaf.servicos.fiscal}") String servico) {
        // so o que nao e orquestrado: inativar, reativar, historico, exclusao
        return rota("fiscais", servico, "Fiscal", "/api/fiscais/**");
    }

    @Bean @Order(10)
    @ConditionalOnProperty(name = "scmaf.rotas.unidade-conservacao", havingValue = "true")
    RouterFunction<ServerResponse> rotaUnidadesConservacao(
            @Value("${scmaf.servicos.unidade-conservacao}") String servico) {
        return rota("unidades-conservacao", servico, "UnidadeConservacao", "/api/unidades-conservacao/**");
    }

    @Bean @Order(10)
    @ConditionalOnProperty(name = "scmaf.rotas.orgao-gestor", havingValue = "true")
    RouterFunction<ServerResponse> rotaOrgaosGestores(@Value("${scmaf.servicos.orgao-gestor}") String servico) {
        return rota("orgaos-gestores", servico, "OrgaoGestor", "/api/orgaos-gestores/**");
    }

    @Bean @Order(10)
    @ConditionalOnProperty(name = "scmaf.rotas.manejo", havingValue = "true")
    RouterFunction<ServerResponse> rotaManejo(@Value("${scmaf.servicos.manejo}") String servico) {
        return rota("areas-manejo", servico, "AreaManejo", "/api/areas-manejo/**");
    }

    @Bean @Order(10)
    @ConditionalOnProperty(name = "scmaf.rotas.manejo", havingValue = "true")
    RouterFunction<ServerResponse> rotaTiposManejo(@Value("${scmaf.servicos.manejo}") String servico) {
        return rota("tipos-manejo", servico, "TipoManejo", "/api/tipos-manejo/**");
    }

    @Bean @Order(10)
    @ConditionalOnProperty(name = "scmaf.rotas.solicitacao", havingValue = "true")
    RouterFunction<ServerResponse> rotaSolicitacoes(@Value("${scmaf.servicos.solicitacao}") String servico) {
        return route("solicitacoes")
                .route(repassavel("/api/solicitacoes-uso/**").or(repassavel("/api/solicitacoes-instalacao/**")), http())
                .before(tokenInterno.trocarToken())
                .after(tokenInterno.auditarPeloCabecalho())
                .filter(lb(servico))
                .build();
    }

    /** A auditoria so e consultada pelo front (GET); o registro e interno. */
    @Bean @Order(10)
    @ConditionalOnProperty(name = "scmaf.rotas.auditoria", havingValue = "true")
    RouterFunction<ServerResponse> rotaAuditoria(@Value("${scmaf.servicos.auditoria}") String servico) {
        return route("auditoria")
                .route(GET("/api/auditoria").or(GET("/api/auditoria/**")), http())
                .filter(lb(servico))
                .build();
    }
}