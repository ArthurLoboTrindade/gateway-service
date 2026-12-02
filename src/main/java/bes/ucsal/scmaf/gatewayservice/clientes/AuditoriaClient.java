package bes.ucsal.scmaf.gatewayservice.clientes;

import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.RegistroAuditoria;
import bes.ucsal.scmaf.gatewayservice.config.IdentidadeUsuario;
import bes.ucsal.scmaf.gatewayservice.core.web.IpCliente;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class AuditoriaClient {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaClient.class);

    private final RestClient http;
    private final boolean habilitada;
    private final String caminho;

    public AuditoriaClient(@LoadBalanced RestClient.Builder builder,
                           @Value("${scmaf.servicos.auditoria}") String servico,
                           @Value("${scmaf.auditoria.habilitada}") boolean habilitada,
                           @Value("${scmaf.auditoria.caminho}") String caminho) {
        this.http = builder.clone().baseUrl("http://" + servico).build();
        this.habilitada = habilitada;
        this.caminho = caminho;
    }

    public void registrar(String acao, String entidade, Object entidadeId,
                          Map<String, Object> antes, Map<String, Object> depois) {
        enviar(new RegistroAuditoria(acao, entidade, entidadeId == null ? null : entidadeId.toString(),
                antes, depois, IdentidadeUsuario.usuarioId().orElse(null), IpCliente.atual()));
    }

    public void registrarLogin(boolean sucesso, String login, Long usuarioId) {
        enviar(new RegistroAuditoria(sucesso ? "LOGIN" : "LOGIN_FALHA", "Usuario",
                usuarioId == null ? null : usuarioId.toString(),
                null, Map.of("login", login), usuarioId, IpCliente.atual()));
    }

    public void registrarLogout(Long usuarioId) {
        enviar(new RegistroAuditoria("LOGOUT", "Usuario", usuarioId.toString(),
                null, null, usuarioId, IpCliente.atual()));
    }

    private void enviar(RegistroAuditoria registro) {
        if (!habilitada) {
            log.info("Auditoria (desligada, so log): {} {} {} por usuario {} de {}",
                    registro.acao(), registro.entidade(), registro.entidadeId(), registro.usuarioId(), registro.ip());
            return;
        }
        try {
            http.post().uri(caminho).body(registro).retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.error("Falha ao auditar {} {} {}", registro.acao(), registro.entidade(), registro.entidadeId(), e);
        }
    }
}
