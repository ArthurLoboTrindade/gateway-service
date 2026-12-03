package bes.ucsal.scmaf.gatewayservice.orquestracao.ponto;

import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/pontos")
public class PontoOrquestradorController {

    private final PontoOrquestrador orquestrador;

    public PontoOrquestradorController(PontoOrquestrador orquestrador) {
        this.orquestrador = orquestrador;
    }

    @GetMapping
    public Map<String, Object> listar(@RequestParam MultiValueMap<String, String> parametros) {
        return orquestrador.listar(parametros);
    }

    @GetMapping("/{id}")
    public Map<String, Object> buscar(@PathVariable Long id) {
        return orquestrador.buscar(id);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> criar(@RequestBody String corpo) {
        return orquestrador.criar(corpo);
    }

    @PutMapping("/{id}")
    public Map<String, Object> atualizar(@PathVariable Long id, @RequestBody String corpo) {
        return orquestrador.atualizar(id, corpo);
    }

    @PatchMapping("/{id}/inativar")
    public ResponseEntity<Void> inativar(@PathVariable Long id, @RequestBody(required = false) String corpo) {
        orquestrador.inativar(id, corpo);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable Long id) {
        orquestrador.reativar(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        orquestrador.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
