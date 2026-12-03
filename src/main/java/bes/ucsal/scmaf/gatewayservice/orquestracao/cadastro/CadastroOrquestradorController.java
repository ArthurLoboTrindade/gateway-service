package bes.ucsal.scmaf.gatewayservice.orquestracao.cadastro;

import bes.ucsal.scmaf.gatewayservice.clientes.AuditoriaClient;
import bes.ucsal.scmaf.gatewayservice.clientes.RecursoClient;
import bes.ucsal.scmaf.gatewayservice.core.exception.RecursoNaoEncontradoException;
import bes.ucsal.scmaf.gatewayservice.core.exception.RegraNegocioException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Objects;

@RestController
public class CadastroOrquestradorController {

    private final RecursoClient recursos;
    private final AuditoriaClient auditoria;
    private final String servicoManejo;
    private final String servicoUc;
    private final String servicoOrgaoGestor;

    public CadastroOrquestradorController(RecursoClient recursos, AuditoriaClient auditoria,
                                          @Value("${scmaf.servicos.manejo}") String servicoManejo,
                                          @Value("${scmaf.servicos.unidade-conservacao}") String servicoUc,
                                          @Value("${scmaf.servicos.orgao-gestor}") String servicoOrgaoGestor) {
        this.recursos = recursos;
        this.auditoria = auditoria;
        this.servicoManejo = servicoManejo;
        this.servicoUc = servicoUc;
        this.servicoOrgaoGestor = servicoOrgaoGestor;
    }

    @PostMapping("/api/areas-manejo")
    public ResponseEntity<String> criarArea(@RequestBody Map<String, Object> corpo) {
        exigirUcAtiva(corpo.get("unidadeConservacaoId"));
        return repassar(HttpMethod.POST, servicoManejo, "/api/areas-manejo", corpo, "AreaManejo", null);
    }

    @PutMapping("/api/areas-manejo/{id}")
    public ResponseEntity<String> alterarArea(@PathVariable Long id, @RequestBody Map<String, Object> corpo) {
        exigirUcAtiva(corpo.get("unidadeConservacaoId"));
        String caminho = "/api/areas-manejo/" + id;
        return repassar(HttpMethod.PUT, servicoManejo, caminho, corpo, "AreaManejo",
                recursos.buscar(servicoManejo, caminho));
    }

    @PostMapping("/api/unidades-conservacao")
    public ResponseEntity<String> criarUc(@RequestBody Map<String, Object> corpo) {
        exigirOrgaoAtivo(corpo.get("orgaoGestorId"));
        return repassar(HttpMethod.POST, servicoUc, "/api/unidades-conservacao", corpo, "UnidadeConservacao", null);
    }

    @PutMapping("/api/unidades-conservacao/{id}")
    public ResponseEntity<String> alterarUc(@PathVariable Long id, @RequestBody Map<String, Object> corpo) {
        String caminho = "/api/unidades-conservacao/" + id;
        Map<String, Object> antes = recursos.buscar(servicoUc, caminho);
        if (antes == null) throw new RecursoNaoEncontradoException("Unidade de conservacao", id);
        boolean mudouOrgao = !Objects.equals(texto(antes.get("orgaoGestorId")), texto(corpo.get("orgaoGestorId")));
        if (mudouOrgao) exigirOrgaoAtivo(corpo.get("orgaoGestorId"));
        return repassar(HttpMethod.PUT, servicoUc, caminho, corpo, "UnidadeConservacao", antes);
    }

    private void exigirUcAtiva(Object ucId) {
        if (ucId == null) return;   // o @NotNull do servico responde 400
        Long id = Long.valueOf(ucId.toString().trim());
        Map<String, Object> uc = recursos.buscar(servicoUc, "/api/unidades-conservacao/" + id);
        if (uc == null) throw new RecursoNaoEncontradoException("Unidade de conservacao", id);
        if (!"ATIVO".equalsIgnoreCase(texto(uc.get("status")))) {
            throw new RegraNegocioException("Não é permitido vincular uma área a uma UC inativa.");
        }
    }

    private void exigirOrgaoAtivo(Object orgaoId) {
        if (orgaoId == null) return;
        Long id = Long.valueOf(orgaoId.toString().trim());
        Map<String, Object> oag = recursos.buscar(servicoOrgaoGestor, "/api/orgaos-gestores/" + id);
        if (oag == null) throw new RecursoNaoEncontradoException("Orgao gestor", id);
        if (!"ATIVO".equalsIgnoreCase(texto(oag.get("status")))) {
            throw new RegraNegocioException("Não é possível vincular a UC a um órgão gestor inativo.");
        }
    }

    private ResponseEntity<String> repassar(HttpMethod metodo, String servico, String caminho,
                                            Map<String, Object> corpo, String entidade, Map<String, Object> antes) {
        ResponseEntity<String> resposta = recursos.enviar(metodo, servico, caminho, corpo);
        String json = resposta.getBody();
        if (resposta.getStatusCode().is2xxSuccessful() && json != null && !json.isBlank()) {
            Map<String, Object> depois = JsonParserFactory.getJsonParser().parseMap(json);
            auditoria.registrar(antes == null ? "CRIACAO" : "ALTERACAO", entidade, depois.get("id"), antes, depois);
        }
        return ResponseEntity.status(resposta.getStatusCode()).contentType(MediaType.APPLICATION_JSON).body(json);
    }

    private static String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }
}
