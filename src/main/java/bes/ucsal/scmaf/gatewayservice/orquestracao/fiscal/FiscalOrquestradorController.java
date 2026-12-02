package bes.ucsal.scmaf.gatewayservice.orquestracao.fiscal;

import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.Pagina;
import bes.ucsal.scmaf.gatewayservice.orquestracao.fiscal.FiscalDtos.FiscalRequest;
import bes.ucsal.scmaf.gatewayservice.orquestracao.fiscal.FiscalDtos.FiscalResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

/**
 * GET (lista e detalhe), POST e PUT de /api/fiscais. So recebe requisicoes quando
 * scmaf.rotas.fiscal=true; antes disso, a rota do monolito atende esses caminhos.
 * Inativar, reativar, historico e exclusao sao repassados direto ao fiscal-service.
 */
@RestController
@RequestMapping("/api/fiscais")
public class FiscalOrquestradorController {

    private final FiscalOrquestrador orquestrador;

    public FiscalOrquestradorController(FiscalOrquestrador orquestrador) {
        this.orquestrador = orquestrador;
    }

    @GetMapping
    public Pagina<FiscalResponse> listar(@RequestParam MultiValueMap<String, String> parametros) {
        return orquestrador.listar(parametros);
    }

    @GetMapping("/{id}")
    public FiscalResponse buscar(@PathVariable Long id) {
        return orquestrador.buscar(id);
    }

    @PostMapping
    public ResponseEntity<FiscalResponse> cadastrar(@Valid @RequestBody FiscalRequest dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orquestrador.cadastrar(dados));
    }

    @PutMapping("/{id}")
    public FiscalResponse atualizar(@PathVariable Long id, @Valid @RequestBody FiscalRequest dados) {
        return orquestrador.atualizar(id, dados);
    }
}
