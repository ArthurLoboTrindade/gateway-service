package bes.ucsal.scmaf.gatewayservice.orquestracao.solicitacao;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * As rotas de solicitacao que dependem do ponto-service, com o contrato do monolito.
 * So e alcancado com ROTA_SOLICITACAO=true (ver RotasConfig). As demais rotas
 * (listas, filas, cancelar, reprovar) a Gateway repassa direto ao solicitacao-service.
 * Perfis: SecurityConfig, igual ao @PreAuthorize do monolito.
 */
@RestController
public class SolicitacaoOrquestradorController {

    private final SolicitacaoOrquestrador orquestrador;

    public SolicitacaoOrquestradorController(SolicitacaoOrquestrador orquestrador) {
        this.orquestrador = orquestrador;
    }

    @PostMapping("/api/solicitacoes-uso")
    public ResponseEntity<String> criarUso(@RequestBody Map<String, Object> pedido) {
        return json(orquestrador.criarUso(pedido));
    }

    @PutMapping("/api/solicitacoes-uso/{id}")
    public ResponseEntity<String> editarUso(@PathVariable Long id, @RequestBody Map<String, Object> pedido) {
        return json(orquestrador.editarUso(id, pedido));
    }

    @PatchMapping("/api/solicitacoes-uso/{id}/aprovar")
    public ResponseEntity<Void> aprovarUso(@PathVariable Long id) {
        orquestrador.aprovarUso(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/api/solicitacoes-uso/{id}/confirmar-liberacao")
    public ResponseEntity<Void> confirmarLiberacao(@PathVariable Long id) {
        orquestrador.confirmarLiberacao(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/solicitacoes-instalacao")
    public ResponseEntity<String> criarInstalacao(@RequestBody Map<String, Object> pedido) {
        return json(orquestrador.criarInstalacao(pedido));
    }

    @PutMapping("/api/solicitacoes-instalacao/{id}")
    public ResponseEntity<String> editarInstalacao(@PathVariable Long id, @RequestBody Map<String, Object> pedido) {
        return json(orquestrador.editarInstalacao(id, pedido));
    }

    @PatchMapping("/api/solicitacoes-instalacao/{id}/aprovar")
    public ResponseEntity<Void> aprovarInstalacao(@PathVariable Long id) {
        orquestrador.aprovarInstalacao(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/api/solicitacoes-instalacao/{id}/concluir")
    public ResponseEntity<Void> concluirInstalacao(@PathVariable Long id,
                                                   @RequestBody(required = false) Map<String, Object> corpo) {
        orquestrador.concluirInstalacao(id, corpo);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<String> json(ResponseEntity<String> doServico) {
        return ResponseEntity.status(doServico.getStatusCode())
                .contentType(MediaType.APPLICATION_JSON)
                .body(doServico.getBody());
    }
}
