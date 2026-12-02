package bes.ucsal.scmaf.gatewayservice.orquestracao.exclusao;

import bes.ucsal.scmaf.gatewayservice.clientes.AuditoriaClient;
import bes.ucsal.scmaf.gatewayservice.clientes.FiscalClient;
import bes.ucsal.scmaf.gatewayservice.clientes.RecursoClient;
import bes.ucsal.scmaf.gatewayservice.clientes.UnidadeConservacaoClient;
import bes.ucsal.scmaf.gatewayservice.core.web.dto.ErroResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Sem as FKs entre servicos, a Gateway faz a checagem que o banco fazia (RN07):
 * antes de excluir, pergunta aos servicos dependentes. Havendo vinculo, responde
 * 409 com a mesma mensagem do monolito e nao exclui.
 */
@RestController
public class ExclusaoController {

    private static final String MENSAGEM_VINCULO =
            "Existe vinculo com outro registro, por isso a operacao foi recusada.";

    private final FiscalClient fiscais;
    private final UnidadeConservacaoClient ucs;
    private final RecursoClient recursos;
    private final AuditoriaClient auditoria;
    private final String servicoUc;
    private final String servicoOrgaoGestor;
    private final String servicoPonto;
    private final String servicoManejo;
    private final boolean verificarPonto;
    private final boolean verificarManejo;

    public ExclusaoController(FiscalClient fiscais, UnidadeConservacaoClient ucs, RecursoClient recursos,
                              AuditoriaClient auditoria,
                              @Value("${scmaf.servicos.unidade-conservacao}") String servicoUc,
                              @Value("${scmaf.servicos.orgao-gestor}") String servicoOrgaoGestor,
                              @Value("${scmaf.servicos.ponto}") String servicoPonto,
                              @Value("${scmaf.servicos.manejo}") String servicoManejo,
                              @Value("${scmaf.vinculos.verificar-ponto}") boolean verificarPonto,
                              @Value("${scmaf.vinculos.verificar-manejo}") boolean verificarManejo) {
        this.fiscais = fiscais;
        this.ucs = ucs;
        this.recursos = recursos;
        this.auditoria = auditoria;
        this.servicoUc = servicoUc;
        this.servicoOrgaoGestor = servicoOrgaoGestor;
        this.servicoPonto = servicoPonto;
        this.servicoManejo = servicoManejo;
        this.verificarPonto = verificarPonto;
        this.verificarManejo = verificarManejo;
    }

    @DeleteMapping("/api/unidades-conservacao/{id}")
    public ResponseEntity<?> excluirUnidadeConservacao(@PathVariable Long id, HttpServletRequest requisicao) {
        boolean vinculo = fiscais.existePorUc(id)
                || (verificarPonto && recursos.existe(servicoPonto, "/api/pontos/existe?ucId=" + id))
                || (verificarManejo && recursos.existe(servicoManejo, "/api/areas-manejo/existe?ucId=" + id));
        if (vinculo) return conflito(requisicao);
        return excluir(servicoUc, "/api/unidades-conservacao/" + id, "UnidadeConservacao", id);
    }

    @DeleteMapping("/api/orgaos-gestores/{id}")
    public ResponseEntity<?> excluirOrgaoGestor(@PathVariable Long id, HttpServletRequest requisicao) {
        if (ucs.existePorOrgaoGestor(id)) return conflito(requisicao);
        return excluir(servicoOrgaoGestor, "/api/orgaos-gestores/" + id, "OrgaoGestor", id);
    }

    private ResponseEntity<Void> excluir(String servico, String caminho, String entidade, Long id) {
        Map<String, Object> antes = recursos.buscar(servico, caminho);
        recursos.excluir(servico, caminho);   // 404 e outros erros do dono voltam como vieram
        auditoria.registrar("EXCLUSAO", entidade, id, antes, null);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<ErroResponse> conflito(HttpServletRequest requisicao) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErroResponse.de(
                HttpStatus.CONFLICT.value(), "Conflito", MENSAGEM_VINCULO, requisicao.getRequestURI()));
    }
}
