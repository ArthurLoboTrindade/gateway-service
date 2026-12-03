package bes.ucsal.scmaf.gatewayservice.orquestracao.ponto;

import bes.ucsal.scmaf.gatewayservice.clientes.AuditoriaClient;
import bes.ucsal.scmaf.gatewayservice.clientes.EventoDoServico;
import bes.ucsal.scmaf.gatewayservice.clientes.PontoClient;
import bes.ucsal.scmaf.gatewayservice.clientes.SolicitacaoClient;
import bes.ucsal.scmaf.gatewayservice.clientes.UnidadeConservacaoClient;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.UnidadeConservacaoResumo;
import bes.ucsal.scmaf.gatewayservice.config.IdentidadeUsuario;
import bes.ucsal.scmaf.gatewayservice.core.exception.RegraNegocioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class PontoOrquestrador {

    private static final Logger log = LoggerFactory.getLogger(PontoOrquestrador.class);

    private final PontoClient pontos;
    private final SolicitacaoClient solicitacoes;
    private final UnidadeConservacaoClient ucs;
    private final AuditoriaClient auditoria;

    public PontoOrquestrador(PontoClient pontos, SolicitacaoClient solicitacoes,
                             UnidadeConservacaoClient ucs, AuditoriaClient auditoria) {
        this.pontos = pontos;
        this.solicitacoes = solicitacoes;
        this.ucs = ucs;
        this.auditoria = auditoria;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> listar(MultiValueMap<String, String> parametros) {
        Map<String, Object> pagina = mapa(pontos.listar(parametros));
        Object conteudo = pagina.get("conteudo");
        if (conteudo instanceof List<?> lista) {
            Map<Long, Optional<String>> siglas = new HashMap<>();
            List<Object> completos = new ArrayList<>(lista.size());
            for (Object item : lista) {
                completos.add(item instanceof Map<?, ?> ponto
                        ? completarSigla(new LinkedHashMap<>((Map<String, Object>) ponto), siglas)
                        : item);
            }
            pagina.put("conteudo", completos);
        }
        return pagina;
    }

    public Map<String, Object> buscar(Long id) {
        return completarSigla(mapa(pontos.buscar(id)), new HashMap<>());
    }


    public ResponseEntity<Map<String, Object>> criar(String corpo) {
        exigirUcDoFiscalAtiva();
        ResponseEntity<String> resposta = pontos.criar(corpo);
        auditar(resposta.getHeaders());
        return ResponseEntity.status(resposta.getStatusCode())
                .body(completarSigla(mapa(resposta.getBody()), new HashMap<>()));
    }

    public Map<String, Object> atualizar(Long id, String corpo) {
        ResponseEntity<String> resposta = pontos.atualizar(id, corpo);
        auditar(resposta.getHeaders());
        return completarSigla(mapa(resposta.getBody()), new HashMap<>());
    }

    public void inativar(Long id, String corpo) {
        if (solicitacoes.vinculosDoPonto(id).possuiReservaFutura()) {
            throw new RegraNegocioException(
                    "O ponto tem reservas aprovadas a partir de hoje e nao pode ser inativado agora (QA-13).");
        }
        auditar(pontos.inativar(id, corpo).getHeaders());
    }

    public void reativar(Long id) {
        auditar(pontos.reativar(id).getHeaders());
    }

    public void excluir(Long id) {
        if (solicitacoes.vinculosDoPonto(id).possuiSolicitacoes()) {
            throw new RegraNegocioException(
                    "O ponto possui solicitacoes vinculadas e nao pode ser excluido. Utilize a inativacao (RN07).");
        }
        auditar(pontos.excluir(id).getHeaders());
    }

    private void exigirUcDoFiscalAtiva() {
        Long ucId = IdentidadeUsuario.token()
                .map(t -> t.getToken().getClaim("ucId"))
                .map(Object::toString)
                .map(Long::valueOf)
                .orElse(null);
        if (ucId == null) return;
        UnidadeConservacaoResumo uc = ucs.buscar(ucId);
        if (!uc.ativa()) {
            throw new RegraNegocioException("A UC do fiscal esta inativa e nao pode receber novos pontos (RN20).");
        }
    }

    private void auditar(HttpHeaders cabecalhos) {
        EventoDoServico.de(cabecalhos).ifPresent(e -> e.registrarEm(auditoria));
    }

    private Map<String, Object> completarSigla(Map<String, Object> ponto, Map<Long, Optional<String>> cache) {
        Object ucId = ponto.get("unidadeConservacaoId");
        if (ucId == null) return ponto;
        Long id = Long.valueOf(ucId.toString());
        Optional<String> sigla = cache.computeIfAbsent(id, this::siglaDaUc);
        ponto.put("unidadeConservacaoSigla", sigla.orElse(null));
        return ponto;
    }

    private Optional<String> siglaDaUc(Long ucId) {
        try {
            return Optional.ofNullable(ucs.buscar(ucId)).map(UnidadeConservacaoResumo::sigla);
        } catch (RuntimeException e) {
            log.warn("Nao consegui a sigla da UC {}: {}", ucId, e.getMessage());
            return Optional.empty();
        }
    }

    private static Map<String, Object> mapa(String json) {
        return new LinkedHashMap<>(JsonParserFactory.getJsonParser().parseMap(json));
    }
}
