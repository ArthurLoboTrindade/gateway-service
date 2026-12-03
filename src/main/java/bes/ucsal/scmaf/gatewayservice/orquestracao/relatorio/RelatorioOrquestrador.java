package bes.ucsal.scmaf.gatewayservice.orquestracao.relatorio;

import bes.ucsal.scmaf.gatewayservice.clientes.FiscalClient;
import bes.ucsal.scmaf.gatewayservice.clientes.PontoClient;
import bes.ucsal.scmaf.gatewayservice.clientes.SolicitacaoClient;
import bes.ucsal.scmaf.gatewayservice.clientes.UnidadeConservacaoClient;
import bes.ucsal.scmaf.gatewayservice.clientes.UsuarioClient;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.FiscalServicoResponse;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.Pagina;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.UnidadeConservacaoResumo;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.UsuarioServicoResponse;
import bes.ucsal.scmaf.gatewayservice.config.IdentidadeUsuario;
import bes.ucsal.scmaf.gatewayservice.core.exception.RegraNegocioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RelatorioOrquestrador {

    private static final Logger log = LoggerFactory.getLogger(RelatorioOrquestrador.class);
    private static final int TAMANHO_PAGINA = 100;

    private final PontoClient pontos;
    private final SolicitacaoClient solicitacoes;
    private final FiscalClient fiscais;
    private final UsuarioClient usuarios;
    private final UnidadeConservacaoClient ucs;

    public RelatorioOrquestrador(PontoClient pontos, SolicitacaoClient solicitacoes, FiscalClient fiscais,
                                 UsuarioClient usuarios, UnidadeConservacaoClient ucs) {
        this.pontos = pontos;
        this.solicitacoes = solicitacoes;
        this.fiscais = fiscais;
        this.usuarios = usuarios;
        this.ucs = ucs;
    }

    public Map<String, Object> pontosDoColaborador() {
        Long ucId = claimLong("ucId");
        if (ucId == null) {
            throw new RegraNegocioException("Somente um fiscal vinculado a uma UC tem relatorio de pontos (RN17).");
        }
        String sigla = sigla(ucId);
        List<Map<String, Object>> lista = pontos.daUc(ucId).stream()
                .map(p -> {
                    Map<String, Object> ponto = new LinkedHashMap<>(p);
                    ponto.put("unidadeConservacaoSigla", sigla);
                    return ponto;
                })
                .toList();
        return relatorio("pontos", lista);
    }

    public Map<String, Object> solicitacoesAvaliadas() {
        return relatorio("solicitacoes", solicitacoes.avaliadasPor(usuarioId()));
    }

    /** RF55 + RN18: solicitacoes do usuario logado, em todos os status. */
    public Map<String, Object> solicitacoesDoUsuario() {
        return relatorio("solicitacoes", solicitacoes.doSolicitante(usuarioId()));
    }

    public Map<String, Object> fiscais() {
        List<FiscalServicoResponse> todos = todosOsFiscais();

        Map<Long, String> nomes = todos.isEmpty() ? Map.of()
                : usuarios.buscarPorIds(todos.stream().map(FiscalServicoResponse::usuarioId)
                        .filter(Objects::nonNull).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(UsuarioServicoResponse::id, UsuarioServicoResponse::nome, (a, b) -> a));

        Map<Long, Optional<UnidadeConservacaoResumo>> cacheUc = new HashMap<>();
        Function<Long, Optional<UnidadeConservacaoResumo>> uc = id -> id == null ? Optional.empty()
                : cacheUc.computeIfAbsent(id, this::ucOuVazio);

        List<Map<String, Object>> linhas = todos.stream()
                .map(f -> {
                    Optional<UnidadeConservacaoResumo> u = uc.apply(f.unidadeConservacaoId());
                    Map<String, Object> linha = new LinkedHashMap<>();
                    linha.put("nome", nomes.get(f.usuarioId()));
                    linha.put("matricula", f.matricula());
                    linha.put("status", f.statusEfetivo());
                    linha.put("ucSigla", u.map(UnidadeConservacaoResumo::sigla).orElse(null));
                    linha.put("ucNome", u.map(UnidadeConservacaoResumo::nome).orElse(null));
                    return linha;
                })
                .sorted(Comparator.comparing((Map<String, Object> l) -> texto(l.get("ucSigla")), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(l -> texto(l.get("nome")), String.CASE_INSENSITIVE_ORDER))
                .toList();
        return relatorio("fiscais", linhas);
    }


    private List<FiscalServicoResponse> todosOsFiscais() {
        List<FiscalServicoResponse> todos = new ArrayList<>();
        int pagina = 0;
        while (true) {
            MultiValueMap<String, String> parametros = new LinkedMultiValueMap<>();
            parametros.add("page", String.valueOf(pagina));
            parametros.add("size", String.valueOf(TAMANHO_PAGINA));
            Pagina<FiscalServicoResponse> resultado = fiscais.listar(parametros);
            if (resultado == null || resultado.conteudo() == null) break;
            todos.addAll(resultado.conteudo());
            if (++pagina >= resultado.totalPaginas() || resultado.conteudo().isEmpty()) break;
        }
        return todos;
    }

    private Map<String, Object> relatorio(String chave, List<?> itens) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("emitidoPor", jwt().getClaimAsString("nome"));
        r.put("emitidoEm", LocalDateTime.now());
        r.put(chave, itens);
        return r;
    }

    private String sigla(Long ucId) {
        return ucOuVazio(ucId).map(UnidadeConservacaoResumo::sigla).orElse(null);
    }

    private Optional<UnidadeConservacaoResumo> ucOuVazio(Long ucId) {
        try {
            return Optional.ofNullable(ucs.buscar(ucId));
        } catch (RuntimeException e) {
            log.warn("Nao consegui a UC {} para o relatorio: {}", ucId, e.getMessage());
            return Optional.empty();
        }
    }

    private static Jwt jwt() {
        return IdentidadeUsuario.token()
                .orElseThrow(() -> new IllegalStateException("Relatorio sem usuario autenticado."))
                .getToken();
    }

    private static Long usuarioId() {
        return Long.valueOf(jwt().getSubject());
    }

    private static Long claimLong(String nome) {
        Object valor = jwt().getClaim(nome);
        return valor == null ? null : Long.valueOf(valor.toString());
    }

    private static String texto(Object valor) {
        return valor == null ? "" : valor.toString();
    }
}
