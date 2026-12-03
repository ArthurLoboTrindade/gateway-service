package bes.ucsal.scmaf.gatewayservice.orquestracao.relatorio;

import bes.ucsal.scmaf.gatewayservice.core.web.dto.ErroResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/relatorios")
public class RelatorioController {

    private final RelatorioOrquestrador relatorios;

    public RelatorioController(RelatorioOrquestrador relatorios) {
        this.relatorios = relatorios;
    }

    @GetMapping("/colaborador/pontos")
    public Map<String, Object> pontosDoColaborador() {
        return relatorios.pontosDoColaborador();
    }

    @GetMapping("/colaborador/solicitacoes")
    public Map<String, Object> solicitacoesAvaliadas() {
        return relatorios.solicitacoesAvaliadas();
    }

    @GetMapping("/usuario/solicitacoes")
    public Map<String, Object> solicitacoesDoUsuario() {
        return relatorios.solicitacoesDoUsuario();
    }

    @GetMapping("/administrador/fiscais")
    public Map<String, Object> fiscais() {
        return relatorios.fiscais();
    }

    @GetMapping("/administrador/hierarquia")
    public ResponseEntity<?> hierarquia(HttpServletRequest requisicao) {
        try {
            return ResponseEntity.ok(relatorios.hierarquia());
        } catch (RelatorioOrquestrador.ServicoIndisponivelException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ErroResponse.comCodigo(
                    HttpStatus.SERVICE_UNAVAILABLE.value(), "Servico indisponivel", e.getMessage(),
                    requisicao.getRequestURI(), "RELATORIO_HIERARQUIA_INDISPONIVEL"));
        }
    }
}
