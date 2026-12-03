package bes.ucsal.scmaf.gatewayservice.orquestracao.fiscal;

import bes.ucsal.scmaf.gatewayservice.clientes.AuditoriaClient;
import bes.ucsal.scmaf.gatewayservice.clientes.FiscalClient;
import bes.ucsal.scmaf.gatewayservice.clientes.UnidadeConservacaoClient;
import bes.ucsal.scmaf.gatewayservice.clientes.UsuarioClient;
import bes.ucsal.scmaf.gatewayservice.clientes.dto.ContratosServicos.*;
import bes.ucsal.scmaf.gatewayservice.core.exception.RecursoNaoEncontradoException;
import bes.ucsal.scmaf.gatewayservice.core.exception.RegraNegocioException;
import bes.ucsal.scmaf.gatewayservice.orquestracao.fiscal.FiscalDtos.FiscalRequest;
import bes.ucsal.scmaf.gatewayservice.orquestracao.fiscal.FiscalDtos.FiscalResponse;
import bes.ucsal.scmaf.gatewayservice.saga.SagaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Fluxos de fiscal. A Gateway so coordena: as regras ficam nos servicos donos
 * (login repetido no usuario-service, matricula repetida no fiscal-service).
 * Nome, e-mail (login) e telefone ficam no usuario-service; o resto no fiscal-service.
 */
@Service
public class FiscalOrquestrador {

    private static final Logger log = LoggerFactory.getLogger(FiscalOrquestrador.class);

    private final FiscalClient fiscais;
    private final UsuarioClient usuarios;
    private final UnidadeConservacaoClient ucs;
    private final SagaService sagas;
    private final AuditoriaClient auditoria;

    public FiscalOrquestrador(FiscalClient fiscais, UsuarioClient usuarios, UnidadeConservacaoClient ucs,
                              SagaService sagas, AuditoriaClient auditoria) {
        this.fiscais = fiscais;
        this.usuarios = usuarios;
        this.ucs = ucs;
        this.sagas = sagas;
        this.auditoria = auditoria;
    }


    public Pagina<FiscalResponse> listar(MultiValueMap<String, String> parametros) {
        Pagina<FiscalServicoResponse> pagina = fiscais.listar(parametros);
        Map<Long, UsuarioServicoResponse> porId = usuarios.buscarPorIds(
                        pagina.conteudo().stream().map(FiscalServicoResponse::usuarioId).toList())
                .stream().collect(Collectors.toMap(UsuarioServicoResponse::id, Function.identity(), (a, b) -> a));
        List<FiscalResponse> conteudo = pagina.conteudo().stream()
                .map(f -> compor(f, porId.get(f.usuarioId())))
                .toList();
        return new Pagina<>(conteudo, pagina.pagina(), pagina.tamanho(),
                pagina.totalElementos(), pagina.totalPaginas());
    }

    public FiscalResponse buscar(Long id) {
        FiscalServicoResponse fiscal = fiscais.buscar(id);
        return compor(fiscal, usuarioDe(fiscal.usuarioId()));
    }


    public FiscalResponse cadastrar(FiscalRequest r) {
        exigirUcAtiva(r.unidadeConservacaoId());

        UUID saga = sagas.iniciar("CADASTRAR_FISCAL");
        String sagaId = saga.toString();

        sagas.passo(saga, "CRIAR_USUARIO");
        UsuarioServicoResponse usuario;
        try {
            usuario = usuarios.criar(new NovoUsuarioRequest(r.nome().trim(), r.email().trim(), r.telefone(),
                    r.senhaInicial(), Set.of("COLABORADOR")), sagaId);   // QA-12: fiscal e sempre COLABORADOR
        } catch (RuntimeException e) {
            sagas.compensada(saga);   // nada foi criado
            throw e;
        }

        sagas.passo(saga, "CRIAR_FISCAL");
        FiscalServicoResponse fiscal;
        try {
            fiscal = fiscais.criar(new FiscalServicoRequest(usuario.id(), r.matricula().trim(),
                    r.unidadeConservacaoId()), sagaId);
        } catch (RuntimeException e) {
            compensar(saga, "EXCLUIR_USUARIO", () -> usuarios.excluir(usuario.id(), sagaId));
            throw e;
        }

        sagas.concluir(saga);
        FiscalResponse resposta = compor(fiscal, usuario);
        auditoria.registrar("CRIACAO", "Fiscal", resposta.id(), null, mapa(resposta));
        return resposta;
    }


    public FiscalResponse atualizar(Long id, FiscalRequest r) {
        FiscalServicoResponse fiscalAntes = fiscais.buscar(id);
        UsuarioServicoResponse usuarioAntes = usuarioDe(fiscalAntes.usuarioId());
        FiscalResponse antes = compor(fiscalAntes, usuarioAntes);

        boolean trocouUc = !Objects.equals(fiscalAntes.unidadeConservacaoId(), r.unidadeConservacaoId());
        boolean mudouFiscal = trocouUc || !Objects.equals(fiscalAntes.matricula(), r.matricula().trim());
        if (trocouUc) {
            exigirUcAtiva(r.unidadeConservacaoId());
        }

        UUID saga = sagas.iniciar("EDITAR_FISCAL");

        sagas.passo(saga, "ATUALIZAR_USUARIO");
        UsuarioServicoResponse usuarioDepois;
        try {
            usuarioDepois = usuarios.atualizar(usuarioAntes.id(), r.nome().trim(), r.telefone());
        } catch (RuntimeException e) {
            sagas.compensada(saga);
            throw e;
        }

        FiscalServicoResponse fiscalDepois = fiscalAntes;
        if (mudouFiscal) {
            sagas.passo(saga, "ATUALIZAR_FISCAL");
            try {
                fiscalDepois = fiscais.atualizar(id, new FiscalServicoRequest(usuarioAntes.id(),
                        r.matricula().trim(), r.unidadeConservacaoId()));
            } catch (RuntimeException e) {
                compensar(saga, "RESTAURAR_USUARIO",
                        () -> usuarios.atualizar(usuarioAntes.id(), usuarioAntes.nome(), usuarioAntes.telefone()));
                throw e;
            }
        }

        sagas.concluir(saga);
        FiscalResponse depois = compor(fiscalDepois, usuarioDepois);
        auditoria.registrar("ALTERACAO", "Fiscal", id, mapa(antes), mapa(depois));
        return depois;
    }

    private void exigirUcAtiva(Long ucId) {
        UnidadeConservacaoResumo uc = ucs.buscar(ucId);   // 404 volta ao front como veio
        if (!uc.ativa()) {
            throw new RegraNegocioException("A unidade de conservacao " + uc.sigla()
                    + " esta inativa e nao recebe fiscal.", "UC_INATIVA");
        }
    }

    private void compensar(UUID saga, String passo, Runnable compensacao) {
        sagas.compensando(saga, passo);
        try {
            compensacao.run();
            sagas.compensada(saga);
        } catch (RuntimeException falha) {
            sagas.falhou(saga, passo);
            log.error("Compensacao {} da saga {} falhou; corrigir manualmente", passo, saga, falha);
        }
    }

    private UsuarioServicoResponse usuarioDe(Long usuarioId) {
        return usuarios.buscarPorIds(List.of(usuarioId)).stream().findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuario", usuarioId));
    }

    private static FiscalResponse compor(FiscalServicoResponse f, UsuarioServicoResponse u) {
        return new FiscalResponse(f.id(), f.matricula(),
                u == null ? null : u.nome(),
                u == null ? null : u.login(),
                u == null ? null : u.telefone(),
                f.unidadeConservacaoId(), f.usuarioId(), f.dataCadastro(), f.statusEfetivo());
    }

    private static Map<String, Object> mapa(FiscalResponse r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id());
        m.put("matricula", r.matricula());
        m.put("nome", r.nome());
        m.put("email", r.email());
        m.put("telefone", r.telefone());
        m.put("unidadeConservacaoId", r.unidadeConservacaoId());
        m.put("usuarioId", r.usuarioId());
        m.put("status", r.status());
        return m;
    }
}
